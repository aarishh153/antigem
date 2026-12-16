package ai.antigem.ui.components

import ai.antigem.AppViewMode
import ai.antigem.data.daemon.IdeDaemonManager
import ai.antigem.data.files.ExplorerPrefs
import ai.antigem.data.local.LocalTerminalManager
import ai.antigem.data.notes.NotesRepository
import ai.antigem.data.run.RunManager
import ai.antigem.data.run.RunStatus
import ai.antigem.domain.model.Conversation
import ai.antigem.theme.AppColors
import ai.antigem.theme.arqonGlass
import ai.antigem.theme.arqonSky
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.IntOffset
import ai.antigem.ui.browser.BrowserSessionManager
import android.app.Activity
import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.PixelCopy
import android.view.inputmethod.InputMethodManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.zIndex
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ai.antigem.i18n.L

/** Two offset sheets and a folded corner. Shared by the default handle, its Settings preview and Pages. */
val PageOverviewPillIcon: ImageVector by lazy {
    ImageVector.Builder("ArqonPages", 24.dp, 24.dp, 24f, 24f).apply {
        path(stroke = SolidColor(Color.Black), strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round) {
            moveTo(4f, 16f)
            lineTo(2.8f, 7.4f)
            curveTo(2.6f, 6f, 3.3f, 5.2f, 4.6f, 5f)
            lineTo(13.4f, 3.4f)
            moveTo(9f, 7.2f)
            lineTo(19f, 7.2f)
            curveTo(20.2f, 7.2f, 21f, 8f, 21f, 9.2f)
            lineTo(21f, 15.2f)
            lineTo(15.6f, 20.6f)
            lineTo(9f, 20.6f)
            curveTo(7.8f, 20.6f, 7f, 19.8f, 7f, 18.6f)
            lineTo(7f, 9.2f)
            curveTo(7f, 8f, 7.8f, 7.2f, 9f, 7.2f)
            close()
            moveTo(15.6f, 20.6f)
            lineTo(15.6f, 17.2f)
            curveTo(15.6f, 16f, 16.4f, 15.2f, 17.6f, 15.2f)
            lineTo(21f, 15.2f)
        }
    }.build()
}

/**
 * Pictures of the pages for the page overview. Hidden pages aren't drawn at all (they sit off screen), so a page is
 * pictured as it is left, and the shown one when the overview opens: "how it looked when you left", never live.
 * Each page's own drawing is recorded ([pageSnapshotSource]) and pictured from that, so the floating pills, the
 * switcher's panel and the overview, drawn over the pages, are never in it. Memory only, at a third of the screen size
 * (about 1 MB each).
 */
object PageSnapshots {
    private const val DOWNSCALE = 3
    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    val shots = mutableStateMapOf<AppViewMode, ImageBitmap>()

    /** Each composed page's recorded drawing (see [pageSnapshotSource]). */
    internal val sources = HashMap<AppViewMode, GraphicsLayer>()

    fun capture(activity: Activity, mode: AppViewMode) {
        // never pictured: its card shows just its icon and whether it is locked
        if (mode == AppViewMode.PRIVATE_SPACE) return
        val layer = sources[mode]?.takeIf { !it.isReleased && it.size.width > 0 && it.size.height > 0 }
        if (layer == null) {
            // the page hasn't been recorded yet (the overview was just turned on): a copy of the screen instead
            captureWindow(activity, mode)
            return
        }
        // Undispatched: the picture is taken now, before the page change is drawn (a hidden page may draw differently)
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                val full = layer.toImageBitmap().asAndroidBitmap()
                val small = withContext(Dispatchers.Default) { downscale(full) }
                shots[mode] = small.asImageBitmap()
            } catch (e: Throwable) {
                // the card keeps its old picture
            }
        }
    }

    /** The picture comes back at full size (and on Android 8+ in GPU memory): a third of it, in normal memory. */
    private fun downscale(source: Bitmap): Bitmap {
        val readable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && source.config == Bitmap.Config.HARDWARE) {
            source.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            source
        }
        val small = Bitmap.createScaledBitmap(
            readable,
            (readable.width / DOWNSCALE).coerceAtLeast(1),
            (readable.height / DOWNSCALE).coerceAtLeast(1),
            true
        )
        if (readable !== source && readable !== small) readable.recycle()
        return small
    }

    /** Fallback: a copy of the whole screen (with the pills on it). Android 8+. */
    private fun captureWindow(activity: Activity, mode: AppViewMode) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val window = activity.window ?: return
        val decor = window.peekDecorView() ?: return
        val w = decor.width / DOWNSCALE
        val h = decor.height / DOWNSCALE
        if (w <= 0 || h <= 0 || !decor.isAttachedToWindow) return
        val bitmap = try {
            Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        } catch (e: OutOfMemoryError) {
            return
        }
        try {
            // Copies the frame on screen now (the page change isn't drawn yet), scaled down into the bitmap
            PixelCopy.request(window, bitmap, { result ->
                if (result == PixelCopy.SUCCESS) shots[mode] = bitmap.asImageBitmap()
            }, mainHandler)
        } catch (e: Exception) {
            // the window has no surface yet: the card keeps its old picture
        }
    }
}

/**
 * On a page's root (inside its show/hide layer): records the page's drawing for its picture in the page overview,
 * only while the overview is in use ([enabled]); otherwise it draws as before.
 */
@Composable
fun Modifier.pageSnapshotSource(mode: AppViewMode, enabled: Boolean): Modifier {
    val layer = rememberGraphicsLayer()
    DisposableEffect(mode, layer) {
        PageSnapshots.sources[mode] = layer
        onDispose { if (PageSnapshots.sources[mode] === layer) PageSnapshots.sources.remove(mode) }
    }
    if (!enabled) return this
    return this.drawWithContent {
        layer.record { this@drawWithContent.drawContent() }
        drawLayer(layer)
    }
}

/**
 * The shown page as Compose state that tells [onLeave] which page is being left, before the change is drawn.
 * Every page change in MainActivity goes through it, however it was asked for.
 */
class PageChangeState(initial: AppViewMode, private val onLeave: (AppViewMode) -> Unit) : MutableState<AppViewMode> {
    private val state = mutableStateOf(initial)

    init {
        // the pages shown before a crash, for the crash report
        ai.antigem.crash.CrashBreadcrumbs.add("page ${initial.name}")
    }

    override var value: AppViewMode
        get() = state.value
        set(newValue) {
            val old = state.value
            if (newValue != old) {
                ai.antigem.crash.CrashBreadcrumbs.add("page ${old.name} -> ${newValue.name}")
                onLeave(old)
            }
            state.value = newValue
        }

    override fun component1(): AppViewMode = value
    override fun component2(): (AppViewMode) -> Unit = { value = it }
}

private data class OverviewPage(val id: String, val mode: AppViewMode, val label: String, val icon: ImageVector)

private fun overviewPage(id: String): OverviewPage? = when (id.lowercase()) {
    "chat" -> OverviewPage("chat", AppViewMode.CHAT, L.common.chat, Icons.Outlined.ChatBubbleOutline)
    "ide" -> OverviewPage("ide", AppViewMode.IDE, "IDE", Icons.Outlined.Code)
    "terminal" -> OverviewPage("terminal", AppViewMode.TERMINAL, L.common.terminal, Icons.Outlined.Terminal)
    "browser" -> OverviewPage("browser", AppViewMode.BROWSER, L.common.browser, Icons.Outlined.Language)
    "notes" -> OverviewPage("notes", AppViewMode.NOTES, L.common.notes, Icons.Outlined.EditNote)
    "files" -> OverviewPage("files", AppViewMode.FILES, L.common.files, Icons.Outlined.FolderOpen)
    "run" -> OverviewPage("run", AppViewMode.RUN, L.common.run, Icons.Outlined.PlayCircle)
    "private" -> OverviewPage("private", AppViewMode.PRIVATE_SPACE, L.privateSpace.title, Icons.Outlined.Shield)
    "teams" -> OverviewPage("teams", AppViewMode.TEAMS, L.common.teams, Icons.Outlined.Groups)
    else -> null
}

private data class PageStatus(val text: String, val live: Boolean = false)

/** The overview's layouts (the header's switch and Settings → Appearance): id, name, icon. The first is the default. */
private val OverviewLayouts: List<Triple<String, String, ImageVector>> get() = listOf(
    Triple("LARGE", L.components.pageOverview.largeCards, Icons.Outlined.GridView),
    Triple("FIT", L.components.pageOverview.fitScreen, Icons.Outlined.Apps),
    Triple("LIST", L.common.list, Icons.AutoMirrored.Outlined.ViewList)
)

private fun knownOverviewLayout(layout: String): String =
    OverviewLayouts.firstOrNull { it.first == layout }?.first ?: OverviewLayouts.first().first

/**
 * Full-screen overview of the pages: a tile per page (the switcher's pages, in its order) with the page's last
 * picture and a live status line. Tap a tile to open that page; hold and drag it to move it (saved as the switcher's
 * order). Drawn over the pages and below the floating pills, so tapping a pill again closes it. [layout]: "LARGE" big
 * cards that scroll (default), "FIT" every page at once, "LIST" names and status only; the header switches it too.
 */
@Composable
fun PageOverview(
    visible: Boolean,
    currentViewMode: AppViewMode,
    items: List<String>,
    layout: String,
    chatWorking: StateFlow<Boolean>,
    chatConversation: StateFlow<Conversation?>,
    onOpenPage: (String) -> Unit,
    onLayoutChange: (String) -> Unit,
    onReorder: (List<String>) -> Unit,
    onDismiss: () -> Unit,
    keepScroll: Boolean = true
) {
    // Where the cards and the list were scrolled: kept while the overview is closed, so it opens where it was left
    // ([keepScroll], Settings → Appearance; off: made new each time it opens, so at the top)
    val keptCardsScroll = rememberScrollState()
    val keptListScroll = rememberScrollState()
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(145)) + scaleIn(initialScale = 0.975f, animationSpec = tween(230)),
        exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.98f, animationSpec = tween(120)),
        modifier = Modifier
            .fillMaxSize()
            .zIndex(998f)
    ) {
        BackHandler(enabled = visible, onBack = onDismiss)
        val cardsScroll = if (keepScroll) keptCardsScroll else rememberScrollState()
        val listScroll = if (keepScroll) keptListScroll else rememberScrollState()
        // The keyboard would keep typing into the hidden page (also the terminal's own View, so not Compose's controller)
        val view = LocalView.current
        LaunchedEffect(Unit) {
            view.context.getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(view.windowToken, 0)
        }
        val pagesById = remember(items) { items.mapNotNull { overviewPage(it) }.associateBy { it.id } }
        val reorder = remember { OverviewReorder(pagesById.keys.toList()) }
        LaunchedEffect(pagesById) { reorder.sync(pagesById.keys.toList()) }
        val haptic = LocalHapticFeedback.current
        reorder.onLift = { haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
        reorder.onDropped = onReorder
        AutoScrollWhileDragging(reorder)
        // The header's switch shows the new layout at once; the saved setting follows
        var shownLayout by remember(layout) { mutableStateOf(knownOverviewLayout(layout)) }

        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .arqonSky()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                val colors = MaterialTheme.colorScheme
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(PageOverviewPillIcon, null, Modifier.size(26.dp), tint = colors.primary)
                    Spacer(Modifier.width(9.dp))
                    Text(L.components.pageOverview.pages, modifier = Modifier.weight(1f).semantics { heading() },
                        color = colors.onSurface, fontSize = 23.sp, letterSpacing = (-0.6).sp,
                        fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    LayoutSwitch(shownLayout) { chosen ->
                        shownLayout = chosen
                        onLayoutChange(chosen)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, L.components.pageOverview.closePageOverview, tint = colors.onSurfaceVariant)
                    }
                }
                Text(L.components.pageOverview.tapToOpenHoldAndDrag, fontSize = 12.sp, lineHeight = 16.sp,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(start = 17.dp, end = 14.dp, bottom = 9.dp, top = 3.dp))
                val pages = reorder.order.mapNotNull { pagesById[it] }
                val openOrClose: (OverviewPage) -> Unit = { page ->
                    // the release of a hold-and-drag is no tap
                    if (reorder.clickAllowed()) {
                        if (page.mode == currentViewMode) onDismiss() else onOpenPage(page.id)
                    }
                }
                when (shownLayout) {
                    "FIT" -> FitPages(pages, reorder) { page, modifier ->
                        FitPageCard(
                            page = page,
                            isCurrent = page.mode == currentViewMode,
                            status = pageStatus(page.id, chatWorking, chatConversation),
                            onClick = { openOrClose(page) },
                            modifier = modifier
                        )
                    }
                    "LIST" -> PageTiles(pages, reorder, columns = 1, gap = 8.dp, scrollState = listScroll) { page, modifier ->
                        PageRow(
                            page = page,
                            isCurrent = page.mode == currentViewMode,
                            status = pageStatus(page.id, chatWorking, chatConversation),
                            onClick = { openOrClose(page) },
                            modifier = modifier
                        )
                    }
                    else -> BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        // 2 cards a row on a phone, more on wider screens (cards at least 150dp wide)
                        val gap = 10.dp
                        val columns = ((maxWidth - 24.dp + gap) / (150.dp + gap)).toInt().coerceAtLeast(1)
                        PageTiles(pages, reorder, columns = columns, gap = gap, scrollState = cardsScroll) { page, modifier ->
                            PageCard(
                                page = page,
                                isCurrent = page.mode == currentViewMode,
                                status = pageStatus(page.id, chatWorking, chatConversation),
                                onClick = { openOrClose(page) },
                                modifier = modifier
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The header's layout switch: Large cards, Fit screen, List. */
@Composable
private fun LayoutSwitch(selected: String, onSelect: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val layouts = OverviewLayouts
    val cell = if (rememberTalkBackOn()) 48.dp else 40.dp
    val offset = animateDpAsState(cell * layouts.indexOfFirst { it.first == selected }.coerceAtLeast(0),
        tween(190), label = "Selected page layout")
    Box(Modifier.arqonGlass(RoundedCornerShape(16.dp)).padding(3.dp)) {
        Box(Modifier.offset { IntOffset(offset.value.roundToPx(), 0) }.size(cell)
            .background(colors.primary.copy(alpha = 0.17f), RoundedCornerShape(13.dp)))
        Row(Modifier.selectableGroup()) {
            layouts.forEach { (id, label, icon) ->
                val active = id == selected
                Box(
                    modifier = Modifier.size(cell).clip(RoundedCornerShape(13.dp))
                        .selectable(active, role = Role.RadioButton) { if (!active) onSelect(id) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, label, Modifier.size(20.dp), tint = if (active) colors.primary else colors.onSurfaceVariant)
                }
            }
        }
    }
}

/**
 * Hold-and-drag reordering of the overview's tiles. The dragged tile follows the finger and takes the place of the
 * tile under it; on release the new order is handed to [onDropped] (the switcher's order). Positions are root px.
 */
private class OverviewReorder(initial: List<String>) {
    val order = mutableStateListOf<String>().apply { addAll(initial) }
    var draggedId by mutableStateOf<String?>(null)
        private set
    var finger by mutableStateOf(Offset.Zero)
        private set
    var viewport: Rect? = null
    var scroll: ScrollState? = null
    var onLift: () -> Unit = {}
    var onDropped: (List<String>) -> Unit = {}

    private var grab = Offset.Zero
    // where each tile is laid out (without the dragged tile's lift), unclipped
    private val tilePos = mutableStateMapOf<String, Offset>()
    private val tileSize = HashMap<String, IntSize>()
    private val tileCoords = HashMap<String, LayoutCoordinates>()
    private var orderAtStart: List<String> = emptyList()
    private var endedAt = 0L

    /** A new saved order (Settings, or this overview's own drop) when nothing is being dragged. */
    fun sync(ids: List<String>) {
        if (draggedId == null && order.toList() != ids) {
            order.clear()
            order.addAll(ids)
        }
    }

    fun placed(id: String, coords: LayoutCoordinates) {
        tileCoords[id] = coords
        tileSize[id] = coords.size
        val pos = coords.positionInRoot()
        if (tilePos[id] != pos) tilePos[id] = pos
    }

    fun start(id: String, at: Offset) {
        val coords = tileCoords[id]?.takeIf { it.isAttached } ?: return
        orderAtStart = order.toList()
        grab = at
        finger = coords.localToRoot(at)
        draggedId = id
        onLift()
    }

    fun move(id: String, at: Offset) {
        if (draggedId != id) return
        val coords = tileCoords[id]?.takeIf { it.isAttached } ?: return
        finger = coords.localToRoot(at)
        retarget()
    }

    /** Puts the dragged tile in the place of the tile under the finger (only tiles on screen). */
    fun retarget() {
        val id = draggedId ?: return
        if (viewport?.contains(finger) == false) return
        val target = order.firstOrNull { other ->
            if (other == id) return@firstOrNull false
            val pos = tilePos[other] ?: return@firstOrNull false
            val size = tileSize[other] ?: return@firstOrNull false
            Rect(pos, size.toSize()).contains(finger)
        } ?: return
        val from = order.indexOf(id)
        val to = order.indexOf(target)
        if (from < 0 || to < 0) return
        order.removeAt(from)
        order.add(to, id)
    }

    fun end() {
        if (draggedId == null) return
        draggedId = null
        endedAt = SystemClock.uptimeMillis()
        val now = order.toList()
        if (now != orderAtStart) onDropped(now)
    }

    /** TalkBack's "Move earlier / later": the tile swaps places with its neighbour, saved like a drop. */
    fun step(id: String, by: Int): Boolean {
        if (draggedId != null) return false
        val from = order.indexOf(id)
        val to = from + by
        if (from < 0 || to !in order.indices) return false
        order.removeAt(from)
        order.add(to, id)
        onDropped(order.toList())
        return true
    }

    /** A hold that ended without moving still releases like a tap: that one doesn't open the page. */
    fun clickAllowed(): Boolean = draggedId == null && SystemClock.uptimeMillis() - endedAt > 300

    /** How far the dragged tile is moved from its place, to stay under the finger. */
    fun liftOffset(id: String): Offset = tilePos[id]?.let { finger - grab - it } ?: Offset.Zero
}

/** A tile that can be held and dragged to a new place (see [OverviewReorder]). */
private fun Modifier.reorderTile(id: String, reorder: OverviewReorder): Modifier = this
    .zIndex(if (reorder.draggedId == id) 1f else 0f)
    // before the lift below: the tile's own place, not where it is dragged to
    .onGloballyPositioned { reorder.placed(id, it) }
    // hold-and-drag is touch only: TalkBack gets "Move earlier" / "Move later" in its actions menu
    .semantics {
        val i = reorder.order.indexOf(id)
        customActions = buildList {
            if (i > 0) add(CustomAccessibilityAction(L.components.a11y.moveEarlier) { reorder.step(id, -1) })
            if (i >= 0 && i < reorder.order.lastIndex) add(CustomAccessibilityAction(L.components.a11y.moveLater) { reorder.step(id, 1) })
        }
    }
    .pointerInput(id, reorder) {
        detectDragGesturesAfterLongPress(
            onDragStart = { at -> reorder.start(id, at) },
            onDrag = { change, _ ->
                change.consume()
                reorder.move(id, change.position)
            },
            onDragEnd = { reorder.end() },
            onDragCancel = { reorder.end() }
        )
    }
    .graphicsLayer {
        if (reorder.draggedId == id) {
            val lift = reorder.liftOffset(id)
            translationX = lift.x
            translationY = lift.y
            scaleX = 1.05f
            scaleY = 1.05f
            shadowElevation = 12.dp.toPx()
            shape = RoundedCornerShape(12.dp)
        }
    }

/** While a tile is dragged near the top or bottom edge of a scrolling overview, scroll it (faster nearer the edge). */
@Composable
private fun AutoScrollWhileDragging(reorder: OverviewReorder) {
    val density = LocalDensity.current
    val dragging = reorder.draggedId != null
    LaunchedEffect(dragging) {
        if (!dragging) return@LaunchedEffect
        val edge = with(density) { 64.dp.toPx() }
        val maxStep = with(density) { 10.dp.toPx() }
        while (reorder.draggedId != null) {
            withFrameNanos { }
            val scroll = reorder.scroll
            val box = reorder.viewport
            if (scroll != null && box != null) {
                val y = reorder.finger.y
                val step = when {
                    y < box.top + edge -> -maxStep * ((box.top + edge - y) / edge).coerceIn(0f, 1f)
                    y > box.bottom - edge -> maxStep * ((y - (box.bottom - edge)) / edge).coerceIn(0f, 1f)
                    else -> 0f
                }
                if (step != 0f) scroll.scrollBy(step)
            }
            // tiles moved under a still finger (scrolling, or the last move's new places)
            reorder.retarget()
        }
    }
}

/**
 * The overview's tiles, [columns] a row, in [reorder]'s order. All tiles are children of one layout, so a dragged
 * tile keeps its gesture when it moves to another row. [fillHeight]: the rows share the height (no scrolling);
 * [tileHeight]: every tile that tall; otherwise each row is as tall as its tallest tile.
 */
@Composable
private fun PageTiles(
    pages: List<OverviewPage>,
    reorder: OverviewReorder,
    columns: Int,
    gap: Dp,
    fillHeight: Boolean = false,
    tileHeight: Dp? = null,
    bottomPadding: Dp = 24.dp,
    scrollState: ScrollState = rememberScrollState(),
    tile: @Composable (page: OverviewPage, modifier: Modifier) -> Unit
) {
    // One short entrance per layout. Reordering keeps the same timeline and gesture nodes.
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(entrance) { entrance.animateTo(1f, tween(290, easing = androidx.compose.animation.core.LinearEasing)) }
    SideEffect { reorder.scroll = if (fillHeight) null else scrollState }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { reorder.viewport = it.boundsInRoot() }
            .then(if (fillHeight) Modifier else Modifier.verticalScroll(scrollState))
            .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = bottomPadding)
    ) {
        Layout(
            content = {
                pages.forEachIndexed { index, page ->
                    key(page.id) {
                        val delay = index.coerceAtMost(5) * 0.06f
                        tile(page, Modifier.reorderTile(page.id, reorder).graphicsLayer {
                            val progress = FastOutSlowInEasing.transform(((entrance.value - delay) / 0.70f).coerceIn(0f, 1f))
                            alpha = progress
                            translationY = (1f - progress) * 14.dp.toPx()
                        })
                    }
                }
            },
            modifier = if (fillHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth()
        ) { measurables, constraints ->
            val cols = columns.coerceAtLeast(1)
            val gapPx = gap.roundToPx()
            val width = constraints.maxWidth
            val tileW = ((width - gapPx * (cols - 1)) / cols).coerceAtLeast(0)
            val rows = (measurables.size + cols - 1) / cols
            val fixedH = tileHeight?.roundToPx()
                ?: if (fillHeight && rows > 0) ((constraints.maxHeight - gapPx * (rows - 1)) / rows).coerceAtLeast(0)
                else null
            val placeables = measurables.map {
                it.measure(
                    if (fixedH != null) Constraints.fixed(tileW, fixedH)
                    else Constraints(minWidth = tileW, maxWidth = tileW)
                )
            }
            val rowHeights = (0 until rows).map { r ->
                (r * cols until minOf((r + 1) * cols, placeables.size)).maxOf { placeables[it].height }
            }
            val contentHeight = rowHeights.sum() + gapPx * (rows - 1).coerceAtLeast(0)
            layout(width, if (fillHeight) constraints.maxHeight else contentHeight) {
                var y = 0
                rowHeights.forEachIndexed { r, rowHeight ->
                    for (i in r * cols until minOf((r + 1) * cols, placeables.size)) {
                        placeables[i].place((i % cols) * (tileW + gapPx), y)
                    }
                    y += rowHeight + gapPx
                }
            }
        }
    }
}

/** Keep actions and focused-page semantics consistent in all three layouts. */
@Composable
private fun Modifier.pageTile(page: OverviewPage, current: Boolean, onClick: () -> Unit): Modifier {
    val shape = RoundedCornerShape(19.dp)
    val edge = MaterialTheme.colorScheme.primary
    return this.fillMaxWidth().arqonGlass(shape, raised = current)
        .then(if (current) Modifier.border(1.5.dp, edge, shape) else Modifier)
        .semantics { if (current) stateDescription = L.components.a11y.currentPage }
        .clickable(role = Role.Button,
            onClickLabel = if (current) L.components.pageOverview.closePageOverview else L.components.pageOverview.openLabel(page.label),
            onClick = onClick)
}

@Composable
private fun PageMark(current: Boolean) {
    val colors = MaterialTheme.colorScheme
    if (current) {
        Box(Modifier.size(19.dp).background(colors.primary, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Check, null, Modifier.size(14.dp), tint = colors.onPrimary)
        }
    } else {
        Icon(Icons.Outlined.DragIndicator, null, Modifier.size(18.dp), tint = colors.onSurfaceVariant.copy(alpha = 0.65f))
    }
}

/** Only real in-memory page snapshots are shown. Unvisited pages use their own symbol on a drafting grid. */
@Composable
private fun PageArtwork(page: OverviewPage, current: Boolean, modifier: Modifier, compact: Boolean = false) {
    val shot = PageSnapshots.shots[page.mode]
    if (shot != null) {
        Image(bitmap = shot, contentDescription = null, contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter, modifier = modifier)
        return
    }
    val colors = MaterialTheme.colorScheme
    val tint = when {
        current -> colors.primary
        page.mode == AppViewMode.TERMINAL || page.mode == AppViewMode.RUN -> AppColors.success
        page.mode == AppViewMode.IDE || page.mode == AppViewMode.BROWSER -> AppColors.info
        else -> colors.onSurfaceVariant
    }
    val base = colors.background
    Box(
        modifier.drawWithCache {
            val interval = 15.dp.toPx()
            val ink = tint.copy(alpha = 0.075f)
            val shade = Brush.radialGradient(listOf(tint.copy(alpha = 0.16f), Color.Transparent), radius = size.maxDimension.coerceAtLeast(1f) * 0.65f)
            val stroke = Stroke(width = 1.dp.toPx())
            onDrawBehind {
                drawRect(base)
                drawRect(shade)
                var x = center.x % interval
                while (x < size.width) {
                    drawLine(ink, Offset(x, 0f), Offset(x, size.height))
                    x += interval
                }
                var y = center.y % interval
                while (y < size.height) {
                    drawLine(ink, Offset(0f, y), Offset(size.width, y))
                    y += interval
                }
                drawCircle(tint.copy(alpha = 0.15f), size.minDimension * 0.32f, style = stroke)
            }
        },
        contentAlignment = Alignment.Center
    ) {
        Icon(page.icon, null, Modifier.size(if (compact) 27.dp else 37.dp), tint = tint)
    }
}

@Composable
private fun PageCard(
    page: OverviewPage,
    isCurrent: Boolean,
    status: PageStatus,
    onClick: () -> Unit,
    modifier: Modifier
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.pageTile(page, isCurrent, onClick).padding(7.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 5.dp, end = 3.dp, top = 4.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Icon(page.icon, null, Modifier.size(17.dp), tint = if (isCurrent) colors.primary else colors.onSurfaceVariant)
            Text(page.label, modifier = Modifier.weight(1f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            PageMark(isCurrent)
        }
        PageArtwork(page, isCurrent, Modifier.fillMaxWidth().aspectRatio(1.14f).clip(RoundedCornerShape(13.dp)))
        StatusLine(status, 11.5.sp, colors.onSurfaceVariant,
            Modifier.padding(start = 5.dp, end = 4.dp, top = 9.dp, bottom = 4.dp))
    }
}

/**
 * Every page at once, without scrolling: picks the column count whose tiles would hold the biggest picture of a whole
 * page (the screen's shape) and keeps the label and status below the picture. Scrolls only if tiles would get too small.
 */
@Composable
private fun FitPages(
    pages: List<OverviewPage>,
    reorder: OverviewReorder,
    tile: @Composable (page: OverviewPage, modifier: Modifier) -> Unit
) {
    if (pages.isEmpty()) return
    val configuration = LocalConfiguration.current
    val screenW = configuration.screenWidthDp.coerceAtLeast(1).toFloat()
    val screenH = configuration.screenHeightDp.coerceAtLeast(1).toFloat()
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val gap = 8.dp
        // the space PageTiles leaves inside its padding
        val spaceW = maxWidth - 24.dp
        val spaceH = maxHeight - 18.dp
        val count = pages.size
        val columns = (1..count).maxByOrNull { c ->
            val rows = (count + c - 1) / c
            val tileW = (spaceW - gap * (c - 1)) / c
            val tileH = (spaceH - gap * (rows - 1)) / rows
            minOf(tileW.value / screenW, tileH.value / screenH)
        } ?: 1
        val rows = (count + columns - 1) / columns
        val minHeight = MIN_FIT_TILE_HEIGHT + 40.dp * (LocalDensity.current.fontScale - 1f).coerceAtLeast(0f)
        val tooSmall = (spaceH - gap * (rows - 1)) / rows < minHeight
        PageTiles(
            pages = pages,
            reorder = reorder,
            columns = columns,
            gap = gap,
            fillHeight = !tooSmall,
            tileHeight = if (tooSmall) minHeight else null,
            bottomPadding = 12.dp,
            tile = tile
        )
    }
}

private val MIN_FIT_TILE_HEIGHT = 96.dp

@Composable
private fun FitPageCard(
    page: OverviewPage,
    isCurrent: Boolean,
    status: PageStatus,
    onClick: () -> Unit,
    modifier: Modifier
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.pageTile(page, isCurrent, onClick).fillMaxSize().padding(6.dp)) {
        Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(13.dp))) {
            PageArtwork(page, isCurrent, Modifier.fillMaxSize(), compact = true)
            if (isCurrent) Box(Modifier.align(Alignment.TopEnd).padding(5.dp)) { PageMark(true) }
        }
        Text(page.label, fontSize = 12.5.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (isCurrent) colors.primary else colors.onSurface,
            modifier = Modifier.padding(start = 3.dp, top = 6.dp))
        StatusLine(status, 10.5.sp, colors.onSurfaceVariant, Modifier.padding(start = 3.dp, bottom = 3.dp))
    }
}

@Composable
private fun PageRow(
    page: OverviewPage,
    isCurrent: Boolean,
    status: PageStatus,
    onClick: () -> Unit,
    modifier: Modifier
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier.pageTile(page, isCurrent, onClick).padding(horizontal = 13.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        val tint = if (isCurrent) colors.primary else colors.onSurfaceVariant
        Box(Modifier.size(40.dp).background(tint.copy(alpha = 0.10f), RoundedCornerShape(13.dp)),
            contentAlignment = Alignment.Center) {
            Icon(page.icon, null, Modifier.size(22.dp), tint = tint)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(page.label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            StatusLine(status, 12.sp, colors.onSurfaceVariant)
        }
        PageMark(isCurrent)
    }
}

/** A page's status text, green with a dot while it is working / running. */
@Composable
private fun StatusLine(status: PageStatus, fontSize: TextUnit, normalColor: Color, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        if (status.live) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(AppColors.success)
            )
            Spacer(modifier = Modifier.width(5.dp))
        }
        Text(
            text = status.text,
            fontSize = fontSize,
            color = if (status.live) AppColors.success else normalColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** The card's status line: what the page is doing now (live, unlike its picture). */
@Composable
private fun pageStatus(
    id: String,
    chatWorking: StateFlow<Boolean>,
    chatConversation: StateFlow<Conversation?>
): PageStatus = when (id) {
    "chat" -> {
        val working by chatWorking.collectAsState()
        val conversation by chatConversation.collectAsState()
        if (working) PageStatus(L.common.working, live = true)
        else PageStatus(conversation?.title?.takeIf { it.isNotBlank() } ?: L.components.pageOverview.newChat)
    }
    "ide" -> {
        val tabPath by IdeDaemonManager.activeTabPath.collectAsState()
        val project by IdeDaemonManager.activeProject.collectAsState()
        PageStatus(
            tabPath?.trimEnd('/')?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
                ?: project?.name?.takeIf { it.isNotBlank() }
                ?: L.components.pageOverview.noFileOpen
        )
    }
    "terminal" -> {
        val sessions by LocalTerminalManager.sessions.collectAsState()
        PageStatus(
            when (sessions.size) {
                0 -> L.components.pageOverview.noSessions
                else -> L.components.pageOverview.countSessions(sessions.size)
            }
        )
    }
    "browser" -> {
        val manager = BrowserSessionManager.instance
        val tab = manager.getActiveTab()
        val name = tab?.title?.takeIf { it.isNotBlank() && it != "New Tab" }
            ?: tab?.url?.takeIf { it.isNotBlank() }?.substringAfter("://")?.substringBefore('/')
        val count = manager.tabs.size
        PageStatus(
            listOfNotNull(name, if (count > 1) L.components.pageOverview.countTabs(count) else null).joinToString(" · ").ifEmpty { L.common.newTab }
        )
    }
    "notes" -> {
        val notes by NotesRepository.notes.collectAsState()
        PageStatus(
            when (notes.size) {
                0 -> L.components.pageOverview.noNotes
                1 -> "1 note"
                else -> "${notes.size} notes"
            }
        )
    }
    "files" -> {
        val path = ExplorerPrefs.lastPath("screen")?.trimEnd('/')
        PageStatus(
            when {
                path == null || path == "~" -> L.common.home
                path.isEmpty() -> "/"
                else -> path.substringAfterLast('/')
            }
        )
    }
    "run" -> {
        val runs by RunManager.runs.collectAsState()
        val running = runs.count { it.status == RunStatus.RUNNING }
        val last = runs.maxByOrNull { it.startedAt }
        when {
            running > 0 -> PageStatus("$running running", live = true)
            last != null -> PageStatus(
                "${last.name} · " + when (last.status) {
                    RunStatus.SUCCEEDED -> "done"
                    RunStatus.FAILED -> "failed"
                    RunStatus.STOPPED -> "stopped"
                    RunStatus.RUNNING -> "running"
                }
            )
            else -> PageStatus(L.components.pageOverview.nothingRunning)
        }
    }
    "private" -> {
        // read before the page was ever opened: whether a space exists comes from its file
        val ctx = androidx.compose.ui.platform.LocalContext.current
        remember { ai.antigem.data.privatespace.PrivateSpace.init(ctx) }
        val status by ai.antigem.data.privatespace.PrivateSpace.status.collectAsState()
        PageStatus(
            when (status) {
                ai.antigem.data.privatespace.SpaceStatus.UNLOCKED -> L.privateSpace.overview.open
                ai.antigem.data.privatespace.SpaceStatus.LOCKED -> L.privateSpace.overview.locked
                ai.antigem.data.privatespace.SpaceStatus.NOT_SET_UP -> L.privateSpace.overview.notSetUp
            }
        )
    }
    else -> PageStatus("")
}
