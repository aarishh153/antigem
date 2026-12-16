package ai.antigem.ui.chat

import ai.antigem.i18n.L
import ai.antigem.theme.arqonGlass
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import ai.antigem.ui.components.LocalTalkBackOn
import ai.antigem.ui.components.a11yMinTouchTarget

/**
 * A jump to a prompt pauses "follow the reply" for its chat list ([FollowTail] checks it), so a reply that is still
 * streaming doesn't pull the chat back to the end. Released when the list is back at its end (the user scrolled
 * there, sent a message, or the jump itself landed there), when the next jump starts, or when the chat closes.
 */
internal object PromptJumpHold {
    private var held by mutableStateOf<LazyListState?>(null)

    fun holds(list: LazyListState): Boolean = held === list

    fun hold(list: LazyListState) {
        held = list
    }

    fun release(list: LazyListState) {
        if (held === list) held = null
    }
}

/**
 * The navigator's state, shared with the Prompts chip in the agents' chip rows ([PromptsChip]: they don't have the
 * chat's list). [PromptNavigator] sets [available] and resets it all when the chat changes or closes.
 */
internal object PromptNav {
    /** The chat on screen has rows: the chip shows only then. */
    var available by mutableStateOf(false)
    var listOpen by mutableStateOf(false)
    var arrowsOn by mutableStateOf(false)

    fun reset() {
        available = false
        listOpen = false
        arrowsOn = false
    }
}

/** Same rule as the chat's own "at bottom": the last row (or the working row after it) is on screen. */
private fun isAtEnd(list: LazyListState): Boolean {
    val info = list.layoutInfo
    val total = info.totalItemsCount
    if (total <= 1) return true
    val last = info.visibleItemsInfo.lastOrNull() ?: return false
    return last.index >= total - 2
}

/** The row positions of the prompts in a chat's rows, worked out again only when the rows are a new list. */
private class PromptRows {
    private var rows: List<ChatFeedItem>? = null
    private var positions = IntArray(0)

    fun of(current: List<ChatFeedItem>): IntArray {
        if (current !== rows) {
            var n = 0
            for (r in current) if (r is ChatFeedItem.User) n++
            val out = IntArray(n)
            var j = 0
            current.forEachIndexed { i, r -> if (r is ChatFeedItem.User) out[j++] = i }
            rows = current
            positions = out
        }
        return positions
    }
}

/** Where the top of the chat is among its prompts: the prompt being read ([current], 1-based, 0 = before the first). */
@Immutable
private data class PromptPosition(val current: Int, val total: Int, val previousRow: Int, val nextRow: Int)

private fun positionOf(prompts: IntArray, topIndex: Int, topOffset: Int): PromptPosition {
    val found = java.util.Arrays.binarySearch(prompts, topIndex)
    // prompts at or above the top row
    val atOrAbove = if (found >= 0) found + 1 else -(found + 1)
    val previousRow = when {
        // a prompt is the top row but scrolled partly away: "previous" brings back its start
        found >= 0 && topOffset > 0 -> prompts[found]
        found >= 0 -> if (found > 0) prompts[found - 1] else -1
        else -> if (atOrAbove > 0) prompts[atOrAbove - 1] else -1
    }
    val nextRow = if (atOrAbove < prompts.size) prompts[atOrAbove] else -1
    return PromptPosition(atOrAbove, prompts.size, previousRow, nextRow)
}

/** One prompt in the list sheet. */
@Immutable
private class PromptEntry(val key: String, val number: Int, val text: String, val time: String)

private val WHITESPACE = Regex("\\s+")

private fun entriesOf(rows: List<ChatFeedItem>): List<PromptEntry> {
    val now = System.currentTimeMillis()
    val out = ArrayList<PromptEntry>()
    for (r in rows) {
        if (r !is ChatFeedItem.User) continue
        val msg = r.message
        // only the start is shown: a long pasted prompt is never scanned whole
        val text = msg.content.take(300).trim().replace(WHITESPACE, " ")
            .ifEmpty { if (msg.attachments.isNotEmpty()) "📎 " + L.chat.promptNav.attachmentOnly else "" }
        val time = if (msg.createdAt > 0) {
            android.text.format.DateUtils.formatSameDayTime(msg.createdAt, now, java.text.DateFormat.SHORT, java.text.DateFormat.SHORT).toString()
        } else ""
        out.add(PromptEntry(r.key, out.size + 1, text, time))
    }
    return out
}

/** Codex loads the newest part of a long chat: whether the chat on screen has older prompts not loaded. */
private fun olderPromptsNotLoaded(): Boolean {
    // the screen has no rows yet for the chat's older messages (they come as the list is scrolled up)
    if (FeedWindow.current?.hasAbove == true) return true
    val vm = ChatViewModelHolder.peek() ?: return false
    val conv = vm.currentConversation.value ?: return false
    return when (conv.agent) {
        ai.antigem.domain.model.AgentKind.CODEX -> vm.codexBackend.hasOlderHistory(conv.id)
        else -> false
    }
}

/**
 * The chat's prompt navigator, for every agent (they all draw prompts as [ChatFeedItem.User] rows): the list of the
 * user's prompts and the previous / next arrows' pill. [PromptsChip] in the agents' chip rows opens them (tap: the
 * list, long press: the arrows).
 *
 * Costs nothing until used: the prompts are found only when the sheet opens or the arrows are on screen, from the rows
 * already in memory. Its state is its own and [PromptNav]'s (ChatScreen's content lambda is at its capture limit).
 */
@Composable
fun PromptNavigator(
    listState: LazyListState,
    rows: List<ChatFeedItem>,
    arrowsModifier: Modifier
) {
    // the rows as they are now, read on a tap (this composable takes every new list, its parts don't)
    val latestRows = rememberUpdatedState(rows)
    val hasRows = rows.isNotEmpty()
    val cache = remember(listState) { PromptRows() }
    val scope = rememberCoroutineScope()
    val jumpJob = remember(listState) { arrayOfNulls<Job>(1) }

    // leaving the chat (or a new list for it): its list must not stay held, the sheet and arrows close
    DisposableEffect(listState) {
        onDispose {
            PromptJumpHold.release(listState)
            PromptNav.reset()
        }
    }
    // the Prompts chip shows while the chat has rows (runs only when that changes, after the reset above)
    LaunchedEffect(listState, hasRows) { PromptNav.available = hasRows }

    val jumpToRow: (Int) -> Unit = remember(listState) {
        { row: Int ->
            jumpJob[0]?.cancel()
            jumpJob[0] = scope.launch {
                PromptJumpHold.hold(listState)
                listState.scrollToItem(row)
                // after the jump is laid out: at the end already, or wait until the user gets back there
                withFrameNanos { }
                if (!isAtEnd(listState)) snapshotFlow { isAtEnd(listState) }.first { it }
                PromptJumpHold.release(listState)
            }
        }
    }

    // the arrows close once the user is back at the end of the chat (after having left it)
    if (PromptNav.arrowsOn) {
        LaunchedEffect(listState) {
            snapshotFlow { isAtEnd(listState) }.dropWhile { it }.first { it }
            PromptNav.arrowsOn = false
        }
    }

    if (PromptNav.arrowsOn && hasRows) {
        PromptArrows(
            listState = listState,
            rows = latestRows,
            cache = cache,
            modifier = arrowsModifier,
            onJump = jumpToRow,
            onOpenList = { PromptNav.listOpen = true },
            onClose = { PromptNav.arrowsOn = false }
        )
    }

    if (PromptNav.listOpen) {
        PromptListSheet(
            listState = listState,
            rows = latestRows,
            cache = cache,
            onPick = { key ->
                PromptNav.listOpen = false
                // found by key in the rows as they are now (a row may have moved while the sheet was open)
                val row = latestRows.value.indexOfFirst { it.key == key }
                if (row >= 0) {
                    jumpToRow(row)
                    PromptNav.arrowsOn = true
                }
            },
            onDismiss = { PromptNav.listOpen = false }
        )
    }
}

/**
 * Tap for a list of prompts, long press for previous / next. Available while the chat has rows.
 */
@Composable
fun PromptsChip(inRail: Boolean = false) {
    if (!PromptNav.available) return
    val haptics = LocalHapticFeedback.current
    val open = { PromptNav.listOpen = true }
    val arrows = {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        PromptNav.arrowsOn = true
    }
    if (inRail) {
        ArqonTool(L.chat.promptNav.prompts, onClick = open, onLongClickLabel = L.chat.promptNav.showArrows,
            onLongClick = arrows) {
            Icon(Icons.Filled.FormatListNumbered, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    } else {
        ai.antigem.ui.claude.ControlChip(
            text = L.chat.promptNav.prompts, icon = Icons.Filled.FormatListNumbered,
            onClick = open, onLongClickLabel = L.chat.promptNav.showArrows, onLongClick = arrows
        )
    }
}

@Composable
private fun PromptArrows(
    listState: LazyListState,
    rows: State<List<ChatFeedItem>>,
    cache: PromptRows,
    modifier: Modifier,
    onJump: (Int) -> Unit,
    onOpenList: () -> Unit,
    onClose: () -> Unit
) {
    // read while the pill is on screen only: a binary search over the prompts' rows, redrawn when the result changes
    val position by remember(listState) {
        derivedStateOf { positionOf(cache.of(rows.value), listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset) }
    }
    val p = position
    Surface(
        modifier = modifier,
        shape = CircleShape,
        shadowElevation = 6.dp
    ) {
        Row(verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.arqonGlass(CircleShape, raised = true).padding(horizontal = 2.dp)) {
            ArrowButton(Icons.Filled.KeyboardArrowUp, L.chat.promptNav.previousPrompt, enabled = p.previousRow >= 0) { onJump(p.previousRow) }
            // above the first prompt counts as the first (a date row can sit before it)
            val shown = if (p.total == 0) 0 else p.current.coerceAtLeast(1)
            val label = L.chat.promptNav.promptOf(shown, p.total)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .a11yMinTouchTarget(LocalTalkBackOn.current)
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClickLabel = L.chat.promptNav.yourPrompts, onClick = onOpenList)
                    .semantics { contentDescription = label }
            ) {
                val accent = MaterialTheme.colorScheme.primary
                Text("$shown/${p.total}", fontFamily = FontFamily.Monospace, fontSize = 13.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.SemiBold, color = accent,
                    modifier = Modifier.background(accent.copy(alpha = 0.12f), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 5.dp))
            }
            ArrowButton(Icons.Filled.KeyboardArrowDown, L.chat.promptNav.nextPrompt, enabled = p.nextRow >= 0) { onJump(p.nextRow) }
            ArrowButton(Icons.Filled.Close, L.chat.promptNav.closeArrows, enabled = true, iconSize = 16, onClick = onClose)
        }
    }
}

@Composable
private fun ArrowButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    enabled: Boolean,
    iconSize: Int = 22,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .a11yMinTouchTarget(LocalTalkBackOn.current)
            .size(48.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
            modifier = Modifier.size(iconSize.dp)
        )
    }
}

@Composable
private fun PromptListSheet(
    listState: LazyListState,
    rows: State<List<ChatFeedItem>>,
    cache: PromptRows,
    onPick: (key: String) -> Unit,
    onDismiss: () -> Unit
) {
    // made once when the sheet opens, from the rows in memory (nothing is fetched)
    val entries = remember { entriesOf(rows.value) }
    val current = remember {
        positionOf(cache.of(rows.value), listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset).current
    }
    val olderNotLoaded = remember { olderPromptsNotLoaded() }
    val sheetList = rememberLazyListState(initialFirstVisibleItemIndex = (current - 3).coerceIn(0, maxOf(0, entries.size - 1)))

    val colors = MaterialTheme.colorScheme
    ArqonChatSheet(L.chat.promptNav.yourPrompts, onDismiss,
        detail = if (olderNotLoaded) L.chat.promptNav.olderNotLoaded else null,
        count = entries.size, scrollBody = false) {
        LazyColumn(
            state = sheetList,
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().weight(1f, fill = false)
        ) {
            itemsIndexed(entries, key = { _, e -> e.key }, contentType = { _, _ -> "prompt" }) { _, e ->
                val isCurrent = e.number == current
                val tint = if (isCurrent) colors.primary else colors.onSurfaceVariant
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth().arqonGlass(RoundedCornerShape(16.dp), raised = isCurrent)
                        .clickable(role = Role.Button) { onPick(e.key) }
                        .semantics { selected = isCurrent }
                        .heightIn(min = 64.dp).padding(horizontal = 13.dp, vertical = 12.dp)
                ) {
                    Text(e.number.toString().padStart(2, '0'), color = tint,
                        fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.size(2.dp, 28.dp).background(tint.copy(alpha = if (isCurrent) 1f else 0.22f), CircleShape))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(e.text, fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.Medium,
                            maxLines = 3, overflow = TextOverflow.Ellipsis, color = colors.onSurface)
                        if (e.time.isNotEmpty()) Text(e.time, fontSize = 12.sp, color = colors.onSurfaceVariant)
                    }
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(18.dp), tint = tint)
                }
            }
        }
    }
}
