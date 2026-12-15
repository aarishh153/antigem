package ai.antigem.ui.components

import ai.antigem.AppViewMode
import ai.antigem.i18n.L
import ai.antigem.theme.arqonGlass
import ai.antigem.theme.arqonSky
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun showArqonDock(): Boolean =
    LocalConfiguration.current.screenHeightDp >= 480 && !WindowInsets.isImeVisible

internal val dockHeight = 68.dp

@Composable
private fun RowScope.DockItem(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    val emphasis = animateFloatAsState(if (selected) 1f else 0f, tween(145), label = "dock selection")
    val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Box(Modifier.weight(1f).height(48.dp).selectable(selected, role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center) {
        Box(Modifier.matchParentSize().graphicsLayer { alpha = emphasis.value }
            .arqonGlass(RoundedCornerShape(50), raised = true))
        Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, null, Modifier.size(18.dp).graphicsLayer {
                scaleX = .95f + emphasis.value * .05f
                scaleY = scaleX
            }, tint = tint)
            Text(label, color = tint, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Reuse the overview's routing, including the local/remote shell and install checks. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ArqonDock(mode: AppViewMode, items: List<String>, onOpen: (String) -> Unit, modifier: Modifier) {
    var tools by remember(mode) { mutableStateOf(false) }
    Box(modifier.navigationBarsPadding().height(dockHeight).fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(Modifier.padding(horizontal = 20.dp).widthIn(max = 408.dp).fillMaxWidth()
            .arqonGlass(RoundedCornerShape(50)).padding(3.dp).selectableGroup()) {
            DockItem(L.common.chat, Icons.Outlined.ChatBubbleOutline, mode == AppViewMode.CHAT && !tools) { onOpen("chat") }
            DockItem(L.common.code, Icons.Outlined.Code, mode == AppViewMode.IDE && !tools) { onOpen("ide") }
            DockItem(L.settings.developer.tools, Icons.Outlined.Widgets,
                tools || (mode != AppViewMode.CHAT && mode != AppViewMode.IDE)) { tools = true }
        }
    }
    if (tools) {
        ModalBottomSheet(onDismissRequest = { tools = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Column(Modifier.fillMaxWidth().arqonSky().verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp)) {
                Text(L.settings.developer.tools, fontSize = 30.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(vertical = 14.dp))
                val order = (items + listOf("terminal", "run", "browser", "files", "notes")).distinct()
                order.forEach { id ->
                    val (label, icon) = when (id) {
                        "terminal" -> L.common.terminal to Icons.Outlined.Terminal
                        "run" -> L.common.run to Icons.Outlined.PlayCircle
                        "browser" -> L.common.browser to Icons.Outlined.Language
                        "files" -> L.common.files to Icons.Outlined.FolderOpen
                        "notes" -> L.common.notes to Icons.Outlined.EditNote
                        "private" -> L.privateSpace.title to Icons.Outlined.Shield
                        "teams" -> L.common.teams to Icons.Outlined.Groups
                        else -> return@forEach
                    }
                    Row(Modifier.padding(vertical = 4.dp).fillMaxWidth().arqonGlass(RoundedCornerShape(17.dp), id == "terminal")
                        .clickable(role = Role.Button) { tools = false; onOpen(id) }
                        .padding(horizontal = 18.dp, vertical = 17.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(icon, null, Modifier.size(21.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(label, Modifier.weight(1f).padding(horizontal = 14.dp), fontWeight = FontWeight.SemiBold)
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
