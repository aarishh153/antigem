package ai.antigem.ui.chat

import ai.antigem.domain.model.AgentKind
import ai.antigem.i18n.L
import ai.antigem.theme.arqonGlass
import ai.antigem.theme.arqonSky
import ai.antigem.ui.components.AgentLogo
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Reserve wide labels first, then split the rest evenly. Overflow stays scrollable. */
internal fun toolCellWidths(available: Int, minimums: IntArray): IntArray {
    val widths = IntArray(minimums.size)
    var remaining = available
    var count = minimums.size
    for (index in minimums.indices.sortedByDescending { minimums[it] }) {
        val width = maxOf(minimums[index], remaining / count)
        widths[index] = width
        remaining -= width
        count--
    }
    return widths
}

internal fun meterFill(used: Int, limit: Int): Float =
    if (limit <= 0) 0f else (used.toFloat() / limit).coerceIn(0f, 1f)

@Composable
internal fun ArqonToolRail(modifier: Modifier, content: @Composable () -> Unit) {
    Layout(
        content = content,
        modifier = modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 5.dp)
            .arqonGlass(RoundedCornerShape(18.dp)).horizontalScroll(rememberScrollState())
            .padding(horizontal = 3.dp, vertical = 2.dp)
    ) { items, constraints ->
        val widths = toolCellWidths(constraints.minWidth, IntArray(items.size) {
            items[it].maxIntrinsicWidth(Constraints.Infinity).coerceAtLeast(48.dp.roundToPx())
        })
        val cells = items.mapIndexed { i, item -> item.measure(Constraints.fixedWidth(widths[i])) }
        val height = cells.maxOfOrNull { it.height } ?: 0
        layout(maxOf(constraints.minWidth, widths.sum()), height) {
            var x = 0
            cells.forEach { cell ->
                cell.placeRelative(x, (height - cell.height) / 2)
                x += cell.width
            }
        }
    }
}

@Composable
internal fun ArqonTool(
    label: String,
    onClick: () -> Unit,
    description: String = label,
    onLongClickLabel: String? = null,
    onLongClick: (() -> Unit)? = null,
    symbol: @Composable RowScope.() -> Unit
) {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val scale = animateFloatAsState(if (pressed) 0.92f else 1f, tween(120), label = "Tool press")
    Column(
        Modifier.clip(RoundedCornerShape(15.dp))
            .combinedClickable(interactionSource = interactions, indication = ripple(), role = Role.Button,
                onLongClickLabel = onLongClickLabel, onLongClick = onLongClick, onClick = onClick)
            .heightIn(min = 50.dp).padding(horizontal = 5.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
    ) {
        Row(Modifier.heightIn(min = 21.dp).graphicsLayer { scaleX = scale.value; scaleY = scale.value }
            .clearAndSetSemantics { }, horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically, content = symbol)
        Text(label, fontSize = 11.5.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium,
            maxLines = 1, color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.clearAndSetSemantics { contentDescription = description })
    }
}

/** Open directly at the choices, even when the sheet is taller than half the screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ArqonChatSheet(
    title: String,
    onDismiss: () -> Unit,
    detail: String? = null,
    count: Int? = null,
    scrollBody: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = colors.background,
        tonalElevation = 0.dp,
        dragHandle = null
    ) {
        Column(Modifier.fillMaxWidth().arqonSky().padding(horizontal = 16.dp)) {
            Box(Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp, bottom = 6.dp)
                .size(36.dp, 4.dp).clip(CircleShape).background(colors.onSurfaceVariant.copy(alpha = 0.44f)))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(start = 3.dp)) {
                    if (count == null) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AgentLogo(AgentKind.AGY, Modifier.size(15.dp))
                            Text(L.common.antigravity, fontSize = 12.sp, lineHeight = 16.sp, color = colors.onSurfaceVariant)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(title, modifier = Modifier.weight(1f, fill = false).semantics { heading() },
                            fontSize = 21.sp, lineHeight = 26.sp, letterSpacing = (-0.5).sp,
                            fontWeight = FontWeight.Bold, color = colors.onSurface)
                        if (count != null) {
                            Text(count.toString(), color = colors.primary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp,
                                modifier = Modifier.padding(start = 9.dp).background(colors.primary.copy(alpha = 0.12f), CircleShape)
                                    .padding(horizontal = 9.dp, vertical = 3.dp))
                        }
                    }
                }
                IconButton(onClick = onDismiss) {
                    Box(Modifier.size(32.dp).arqonGlass(CircleShape, raised = true), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Close, L.common.close, Modifier.size(18.dp), tint = colors.onSurfaceVariant)
                    }
                }
            }
            if (!detail.isNullOrBlank()) {
                Text(detail, color = colors.onSurfaceVariant, fontSize = 13.sp, lineHeight = 18.sp,
                    modifier = Modifier.padding(start = 3.dp, top = 5.dp))
            }
            Spacer(Modifier.height(16.dp))
            if (scrollBody) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
            } else content()
        }
    }
}

@Composable
internal fun ArqonChoice(
    title: String,
    description: String,
    chosen: Boolean,
    onClick: () -> Unit,
    symbol: @Composable (Color) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val emphasis = if (chosen) colors.primary else colors.onSurfaceVariant
    val shape = RoundedCornerShape(15.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape)
            .then(if (chosen) Modifier.background(colors.primary.copy(alpha = 0.10f))
                .border(1.dp, colors.primary.copy(alpha = 0.52f), shape) else Modifier)
            .selectable(selected = chosen, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 62.dp).padding(horizontal = 11.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) { symbol(emphasis) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = if (chosen) emphasis else colors.onSurface,
                fontSize = 15.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold)
            if (description.isNotBlank() && description != title) {
                Text(description, color = colors.onSurfaceVariant, fontSize = 12.5.sp, lineHeight = 17.sp)
            }
        }
        Box(Modifier.size(19.dp).then(if (chosen) Modifier.background(colors.primary, CircleShape)
            else Modifier.border(1.5.dp, colors.outline, CircleShape)), contentAlignment = Alignment.Center) {
            if (chosen) Icon(Icons.Outlined.Check, null, Modifier.size(14.dp), tint = colors.onPrimary)
        }
    }
}
