package ai.antigem.ui.chat

import ai.antigem.data.remote.AgyHubClient
import ai.antigem.domain.model.AiModel
import ai.antigem.i18n.L
import ai.antigem.theme.arqonGlass
import ai.antigem.ui.claude.usageColor
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import exa.language_server_pb.ContextWindowUsage

/** Antigravity's command permission presets, as Settings → Commands & Permissions sets them. */
private enum class AgyPreset { DEFAULT, FULL_MACHINE, TURBO, CUSTOM }

private fun presetOf(s: AgyHubClient.GlobalUserSettings): AgyPreset {
    val exec = s.autoExecutionPolicy
    val files = s.nonWorkspaceFileAccessPolicy
    return when {
        exec.contains("OFF", ignoreCase = true) && files.contains("ASK", ignoreCase = true) -> AgyPreset.DEFAULT
        exec.contains("OFF", ignoreCase = true) && files.contains("ALLOW", ignoreCase = true) -> AgyPreset.FULL_MACHINE
        exec.contains("EAGER", ignoreCase = true) && files.contains("ALLOW", ignoreCase = true) -> AgyPreset.TURBO
        else -> AgyPreset.CUSTOM
    }
}

private fun presetLabel(p: AgyPreset): String = when (p) {
    AgyPreset.DEFAULT -> L.common.default
    AgyPreset.FULL_MACHINE -> L.chat.agyChatControls.fullMachine
    AgyPreset.TURBO -> L.chat.agyChatControls.turbo
    AgyPreset.CUSTOM -> L.settings.dialog.custom
}

private fun presetDescription(p: AgyPreset): String = when (p) {
    AgyPreset.DEFAULT -> L.settings.dialog.terminalCommandsRequireConfirmationFiles
    AgyPreset.FULL_MACHINE -> L.settings.dialog.terminalCommandsRequireConfirmationFull
    AgyPreset.TURBO -> L.settings.dialog.fullAutoRunTerminalCommandsExecute
    AgyPreset.CUSTOM -> L.settings.dialog.configureTerminalCommandExecutionAnd
}

private fun presetIcon(p: AgyPreset): ImageVector = when (p) {
    AgyPreset.DEFAULT -> Icons.Outlined.Shield
    AgyPreset.FULL_MACHINE -> Icons.Outlined.FolderOpen
    AgyPreset.TURBO -> Icons.Outlined.Bolt
    AgyPreset.CUSTOM -> Icons.Outlined.Tune
}

/** (auto-execution policy, file access policy) of a preset, the values Settings writes. */
private fun presetValues(p: AgyPreset): Pair<String, String>? = when (p) {
    AgyPreset.DEFAULT -> "CASCADE_COMMANDS_AUTO_EXECUTION_OFF" to "AGENT_SETTING_POLICY_ASK"
    AgyPreset.FULL_MACHINE -> "CASCADE_COMMANDS_AUTO_EXECUTION_OFF" to "AGENT_SETTING_POLICY_ALLOW"
    AgyPreset.TURBO -> "CASCADE_COMMANDS_AUTO_EXECUTION_EAGER" to "AGENT_SETTING_POLICY_ALLOW"
    AgyPreset.CUSTOM -> null
}

// thinking levels low to high; one the app doesn't know goes last
private fun levelRank(m: AiModel): Int = when (m.levelKey.lowercase()) {
    "minimal" -> 0
    "low" -> 1
    "medium", "med" -> 2
    "high" -> 3
    "xhigh" -> 4
    "max" -> 5
    else -> 6
}

private fun tokens(n: Int): String = when {
    n >= 1_000_000 -> String.format(java.util.Locale.US, "%.1fM", n / 1_000_000.0)
    n >= 1000 -> "${n / 1000}k"
    else -> n.toString()
}

/** Hide unsupported tools. Only the hub's actual preset, model and usage are shown. */
@Composable
fun AgyControlsStrip(
    viewModel: ChatViewModel,
    isCloud: Boolean,
    hubOnline: Boolean,
    onOpenPermissionSettings: () -> Unit,
    onCompact: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val security by viewModel.globalSecuritySettings.collectAsState()
    val projects by viewModel.projectsList.collectAsState()
    val models by viewModel.enabledModels.collectAsState()
    val selectedId by viewModel.selectedModelId.collectAsState()
    val isRunning by viewModel.isCurrentChatActivelyRunning.collectAsState()
    val androidContext = androidx.compose.ui.platform.LocalContext.current
    val context by viewModel.agyBackend.contextUsage.collectAsState()
    // the presets are the hub's settings: read here once the hub answers (the Settings page reads them again when it
    // opens). A hub that just started can miss the first read, so it is tried a few times.
    LaunchedEffect(hubOnline) {
        if (!hubOnline) return@LaunchedEffect
        repeat(3) {
            if (viewModel.globalSecuritySettings.value != null) return@LaunchedEffect
            viewModel.loadSecurityAndProjectSettings()
            kotlinx.coroutines.delay(10_000)
        }
    }
    var presetSheet by remember { mutableStateOf(false) }
    var levelSheet by remember { mutableStateOf(false) }
    var contextDialog by remember { mutableStateOf(false) }
    var browserDialog by remember { mutableStateOf(false) }

    val model = models.firstOrNull { it.id == selectedId }
    val levels = remember(models, model?.groupKey) {
        model?.groupKey?.takeIf { it.isNotBlank() }?.let { g -> models.filter { it.groupKey == g }.sortedBy(::levelRank) }.orEmpty()
    }
    val preset = if (isCloud) null else security?.let(::presetOf)
    val usage = context?.usage?.takeIf { it.max_context_tokens > 0 }
    // the chosen model's own limit: switching models changes it at once (the hub's reading follows with the next reply)
    val maxTokens = model?.contextLimit?.takeIf { it > 0 } ?: usage?.max_context_tokens ?: 0
    // an agy older than AntiGem needs: asks to update it (Settings → Account & CLI), before the strip may leave early
    ai.antigem.ui.agents.AgyUpdateDialog(hubOnline) { viewModel.requestSettingsSection("AGY_CLI") }
    // Browser chip: agy's own web page for local chats (a cloud chat runs in Google's cloud)
    val browserChip = !isCloud
    if (preset == null && (model == null || levels.size < 2) && usage == null && !browserChip && !PromptNav.available) return

    val colors = MaterialTheme.colorScheme
    ArqonToolRail(modifier) {
        preset?.let { p ->
            ArqonTool(label = presetLabel(p), onClick = { presetSheet = true }) {
                Icon(presetIcon(p), null, Modifier.size(21.dp),
                    tint = if (p == AgyPreset.DEFAULT) colors.onSurfaceVariant else colors.primary)
            }
        }
        if (model != null && levels.size > 1) {
            val level = model.tier?.ifBlank { null } ?: model.levelKey
            ArqonTool(label = L.common.thinking, description = L.chat.agyChatControls.thinkingLevel(level),
                onClick = { levelSheet = true }) {
                LevelBars(levels.indexOfFirst { it.id == selectedId } + 1, levels.size, colors.primary, compact = true)
                Text(level, color = colors.primary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
        usage?.let { u ->
            val fraction = u.estimated_tokens_used.toDouble() / maxTokens
            val percent = (fraction * 100).toInt()
            ArqonTool(label = L.chat.agyChatControls.contextLabel,
                description = L.chat.agyChatControls.contextPercent(percent), onClick = { contextDialog = true }) {
                ContextRing(u.estimated_tokens_used, maxTokens, Modifier.size(16.dp))
                Text("$percent%", color = colors.onSurface, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        if (browserChip) {
            ArqonTool(label = L.chat.agyChatControls.browser, onClick = { browserDialog = true }) {
                Icon(Icons.Outlined.Language, null, Modifier.size(20.dp), tint = colors.onSurfaceVariant)
            }
        }
        PromptsChip(inRail = true)
    }

    if (presetSheet) {
        val current = preset ?: AgyPreset.DEFAULT
        ArqonChatSheet(L.settings.dialog.commandsPermissions, { presetSheet = false },
            detail = L.chat.agyChatControls.commandsAndFilesOutsideTheProject) {
            Column(Modifier.arqonGlass().padding(5.dp).selectableGroup()) {
                AgyPreset.entries.forEach { p ->
                    ArqonChoice(presetLabel(p), presetDescription(p), p == current, onClick = {
                        presetSheet = false
                        val values = presetValues(p)
                        if (values != null) viewModel.updateGlobalSecurityPreset(values.first, values.second) else onOpenPermissionSettings()
                    }) { tint -> Icon(presetIcon(p), null, Modifier.size(22.dp), tint = tint) }
                }
            }
            val note = if (projects.any { !it.isInheritingGlobal }) L.chat.agyChatControls.forEveryAntigravityChatProjectsWith else L.chat.agyChatControls.forEveryAntigravityChat
            Row(Modifier.padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Info, null, Modifier.size(16.dp), tint = colors.onSurfaceVariant)
                Text(note, fontSize = 12.sp, lineHeight = 17.sp, color = colors.onSurfaceVariant)
            }
        }
    }

    if (levelSheet && model != null) {
        ArqonChatSheet(L.common.thinking, { levelSheet = false },
            detail = L.chat.agyChatControls.howLongBasenameThinks(model.baseName.ifBlank { model.displayName })) {
            Column(Modifier.arqonGlass().padding(5.dp).selectableGroup()) {
                levels.forEachIndexed { index, m ->
                    ArqonChoice(
                        title = m.tier?.ifBlank { null } ?: m.levelKey,
                        description = m.description.ifBlank { m.displayName },
                        chosen = m.id == selectedId,
                        onClick = {
                            if (isRunning) {
                                android.widget.Toast.makeText(
                                    androidContext,
                                    "Wait for the reply to finish or stop it to switch models",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                levelSheet = false
                                viewModel.selectModel(m.id)
                            }
                        }
                    ) { tint -> LevelBars(index + 1, levels.size, tint) }
                }
            }
        }
    }

    if (contextDialog) AgyContextDialog(usage, maxTokens, onCompact) { contextDialog = false }

    if (browserDialog) {
        // a chat the hub knows (one with messages) opens at /c/<id>; a new one at the web page's home
        val cascadeId = viewModel.currentConversation.value?.id?.takeIf { viewModel.messages.value.isNotEmpty() }
        AgyBrowserDialog(cascadeId) { browserDialog = false }
    }
}

@Composable
private fun LevelBars(filled: Int, total: Int, color: Color, compact: Boolean = false) {
    val width = if (compact) 16.dp else 25.dp
    Spacer(Modifier.size(width, if (compact) 14.dp else 21.dp).drawBehind {
        val step = size.width / total.coerceAtLeast(1)
        for (i in 0 until total) {
            val x = (i + 0.5f) * step
            val halfStroke = step * 0.29f
            val h = (size.height - 2 * halfStroke) * (0.28f + 0.72f * (i + 1) / total)
            drawLine(if (i < filled) color else color.copy(alpha = 0.22f),
                Offset(x, size.height - halfStroke), Offset(x, size.height - halfStroke - h),
                strokeWidth = 2 * halfStroke, cap = StrokeCap.Round)
        }
    })
}

@Composable
private fun ContextRing(used: Int, limit: Int, modifier: Modifier) {
    val fill = animateFloatAsState(meterFill(used, limit), tween(260), label = "Context usage")
    val tint = usageColor(used.toDouble() / limit.coerceAtLeast(1))
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.17f)
    Spacer(modifier.drawBehind {
        val diameter = size.minDimension
        val thickness = (diameter * 0.09f).coerceAtLeast(2.dp.toPx())
        val inset = Offset(thickness / 2, thickness / 2)
        val bounds = Size(diameter - thickness, diameter - thickness)
        val stroke = Stroke(width = thickness, cap = StrokeCap.Round)
        drawCircle(track, radius = (diameter - thickness) / 2, style = stroke)
        if (fill.value > 0f) drawArc(tint, -90f, fill.value * 360f, false, inset, bounds, style = stroke)
    })
}

/**
 * The Antigravity chat's context window (`/context`, the context chip): tokens used of the model's window and what
 * fills it, as the hub last reported. [modelLimit]: the chosen model's window when known (0: the hub's), so a model
 * switch shows its window before its first reply. [onCompact]: a button that sends `/compact`, after a confirmation
 * (an accidental tap would summarize the chat).
 */
@Composable
fun AgyContextDialog(usage: ContextWindowUsage?, modelLimit: Int, onCompact: (() -> Unit)?, onDismiss: () -> Unit) {
    var confirmCompact by remember { mutableStateOf(false) }
    if (confirmCompact && onCompact != null) {
        AlertDialog(
            onDismissRequest = { confirmCompact = false },
            title = { Text(L.chat.agyChatControls.compactThisChat, fontWeight = FontWeight.Bold) },
            text = { Text(L.chat.agyChatControls.antigravitySummarizesTheConversationSo, fontSize = 13.sp) },
            confirmButton = { TextButton(onClick = { onDismiss(); onCompact() }) { Text(L.chat.agyChatControls.compact) } },
            dismissButton = { TextButton(onClick = { confirmCompact = false }) { Text(L.common.cancel) } }
        )
        return
    }
    val colors = MaterialTheme.colorScheme
    ArqonChatSheet(L.claude.chatControls.contextWindow, onDismiss) {
        if (usage == null || usage.max_context_tokens <= 0) {
            Text(L.claude.chatControls.contextUsageShowsOnceThisChat, color = colors.onSurfaceVariant, fontSize = 14.sp)
        } else {
            val max = modelLimit.takeIf { it > 0 } ?: usage.max_context_tokens
            val used = usage.estimated_tokens_used
            val percent = (used.toDouble() / max * 100).toInt()
            val groups = remember(usage) { usage.token_groups.filter { it.num_tokens > 0 }.sortedByDescending { it.num_tokens } }
            Column(Modifier.fillMaxWidth().arqonGlass().padding(16.dp)) {
                val summary = L.claude.chatControls.compacttokensOfCompacttokens2TokensUsed(tokens(used), tokens(max), percent)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(15.dp),
                    modifier = Modifier.clearAndSetSemantics { contentDescription = summary }) {
                    val ringSize = 76.dp * androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceIn(1f, 1.4f)
                    Box(Modifier.size(ringSize), contentAlignment = Alignment.Center) {
                        ContextRing(used, max, Modifier.matchParentSize())
                        Text("$percent%", color = colors.onSurface, fontWeight = FontWeight.Bold,
                            fontSize = if (percent >= 100) 13.sp else 16.sp)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(L.chat.agyChatControls.tokensUsed, color = colors.onSurfaceVariant, fontSize = 12.sp)
                        Text("${tokens(used)} / ${tokens(max)}", color = colors.onSurface,
                            fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 25.sp)
                    }
                }
                if (usage.estimated_after_compaction) {
                    Text(L.chat.agyChatControls.estimatedAfterTheLastCompactionExact, modifier = Modifier.padding(top = 8.dp),
                        fontSize = 12.sp, lineHeight = 17.sp, color = colors.onSurfaceVariant)
                }
                if (groups.isNotEmpty()) HorizontalDivider(Modifier.padding(vertical = 12.dp), color = colors.outlineVariant)
                groups.forEach { g ->
                    TokenRow(g.name, g.num_tokens, used, nested = false)
                    g.children.filter { it.num_tokens > 0 }.sortedByDescending { it.num_tokens }.forEach { child ->
                        TokenRow(child.name, child.num_tokens, used, nested = true)
                    }
                }
            }
            if (onCompact != null) {
                Text(L.claude.chatControls.sendCompactToSummarizeTheConversation,
                    fontSize = 12.5.sp, lineHeight = 18.sp, color = colors.onSurfaceVariant)
                Button(onClick = { confirmCompact = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = RoundedCornerShape(15.dp)) { Text(L.chat.agyChatControls.compactNow) }
            }
        }
    }
}

@Composable
private fun TokenRow(name: String, count: Int, used: Int, nested: Boolean) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(start = if (nested) 16.dp else 0.dp)
        .padding(vertical = 5.dp).semantics(mergeDescendants = true) {}) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(name, modifier = Modifier.weight(1f), fontSize = if (nested) 12.sp else 13.sp,
                color = if (nested) colors.onSurfaceVariant else colors.onSurface)
            Text(tokens(count), fontSize = 12.sp, color = colors.onSurfaceVariant, fontFamily = FontFamily.Monospace)
        }
        if (!nested) {
            Box(Modifier.padding(top = 5.dp).fillMaxWidth().height(3.dp).clip(CircleShape)
                .background(colors.onSurface.copy(alpha = 0.09f))) {
                Spacer(Modifier.fillMaxWidth(meterFill(count, used)).fillMaxHeight().background(colors.primary, CircleShape))
            }
        }
    }
}
