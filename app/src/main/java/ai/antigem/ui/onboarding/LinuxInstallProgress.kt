package ai.antigem.ui.onboarding

import ai.antigem.data.local.LocalEnvironmentManager
import ai.antigem.data.local.LocalInstallerState
import ai.antigem.i18n.L
import ai.antigem.theme.AppColors
import ai.antigem.theme.ArqonTitle
import ai.antigem.theme.arqonGlass
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun LinuxTerminalMark() {
    val accent = MaterialTheme.colorScheme.primary
    Box(Modifier.padding(top = 12.dp).size(92.dp, 70.dp)
        .arqonGlass(RoundedCornerShape(19.dp), raised = true).staggerIn(0)) {
        Canvas(Modifier.fillMaxSize().padding(14.dp)) {
            val w = size.width
            val h = size.height
            val stroke = 3.dp.toPx()
            repeat(3) { i ->
                drawCircle(accent.copy(alpha = 1f - i * 0.33f), 2.dp.toPx(), Offset(i * 8.dp.toPx() + stroke, stroke))
            }
            drawLine(accent, Offset(w * .12f, h * .42f), Offset(w * .32f, h * .65f), stroke, StrokeCap.Round)
            drawLine(accent, Offset(w * .32f, h * .65f), Offset(w * .12f, h * .88f), stroke, StrokeCap.Round)
            drawLine(accent, Offset(w * .45f, h * .88f), Offset(w * .76f, h * .88f), stroke, StrokeCap.Round)
        }
    }
}

// Percentages describe the current operation. The installer's notification can reserve
// part of its bar for later work, so use real byte counts for the transfer itself.
internal fun transferFraction(bytes: Long, total: Long): Float? =
    if (total <= 0L) null else (bytes.toDouble() / total).coerceIn(0.0, 1.0).toFloat()

@Composable
private fun stageLabels() = listOf(
    L.common.download,
    L.settings.fullScreenLocalToolsInstaller.unpackFiles,
    L.settings.fullScreenLocalToolsInstaller.configureShell,
    L.settings.fullScreenLocalToolsInstaller.verify
)

@Composable
internal fun LinuxInstallProgress(state: LocalInstallerState, logs: List<String>) {
    val stage: Int
    val fraction: Float?
    val detail: String
    when (state) {
        is LocalInstallerState.Downloading -> {
            stage = 0
            fraction = transferFraction(state.bytesDownloaded, state.totalBytes)
            val received = LocalEnvironmentManager.formatFileSize(state.bytesDownloaded)
            detail = if (state.totalBytes > 0) "$received / ${LocalEnvironmentManager.formatFileSize(state.totalBytes)}" else received
        }
        is LocalInstallerState.Extracting -> {
            stage = 1
            fraction = state.progressFraction.coerceIn(0f, 1f)
            detail = state.currentFileName
        }
        is LocalInstallerState.Configuring -> {
            stage = 2
            fraction = state.progressFraction.coerceIn(0f, 1f)
            detail = state.stepDescription
        }
        is LocalInstallerState.Verifying -> {
            stage = 3
            fraction = null
            detail = L.settings.fullScreenLocalToolsInstaller.runningTestname(state.testName)
        }
        else -> return
    }
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.widthIn(max = SetupMaxWidth).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            ArqonTitle(L.settings.fullScreenLocalToolsInstaller.installing, size = 30, center = false)
            Spacer(Modifier.height(20.dp))
            // Keep the dial in place. The first log and a new stage can arrive in one frame.
            TransferDial(stage, fraction)
            Column(Modifier.fillMaxWidth().arqonGlass(RoundedCornerShape(24.dp), raised = true)
                .padding(horizontal = 17.dp, vertical = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stageLabels()[stage], Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                        fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 25.sp, color = colors.onSurface)
                    Text("0${stage + 1} / 04", color = colors.primary, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                }
                if (detail.isNotBlank()) {
                    Text(detail, Modifier.padding(top = 7.dp), fontFamily = FontFamily.Monospace,
                        color = colors.onSurfaceVariant, fontSize = 13.sp, lineHeight = 19.sp,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                if (state is LocalInstallerState.Downloading && state.speedText.isNotBlank()) {
                    Text(state.speedText, Modifier.padding(top = 4.dp), color = colors.primary, fontSize = 14.sp)
                }
                HorizontalDivider(Modifier.padding(vertical = 16.dp), color = colors.outlineVariant)
                InstallMilestones(stage)
            }
            Text(L.onboarding.linuxSetup.installingSubtitle, Modifier.padding(horizontal = 6.dp, vertical = 18.dp),
                fontSize = 13.sp, lineHeight = 19.sp, textAlign = TextAlign.Center, color = colors.onSurfaceVariant)
            Box(Modifier.fillMaxWidth()) {
                if (logs.isNotEmpty()) InstallerLog(logs)
            }
        }
    }
}

/** A 270-degree dial with a fixed scale. Only the arc redraws as the transfer advances. */
@Composable
private fun TransferDial(stage: Int, fraction: Float?) {
    val colors = MaterialTheme.colorScheme
    val accent = colors.primary
    val track = colors.onSurface.copy(alpha = .12f)
    // Reset only the animation, never the layout node or its siblings.
    val progress = remember(stage, fraction != null) { Animatable(fraction ?: 0f) }
    LaunchedEffect(progress, fraction) {
        if (fraction != null && progress.value != fraction) progress.animateTo(fraction, tween(240))
    }
    val fontScale = LocalDensity.current.fontScale
    Box(Modifier.widthIn(max = 214.dp).fillMaxWidth().aspectRatio(1f)
        .then(if (fraction != null) Modifier.progressSemantics(fraction) else Modifier.progressSemantics()),
        contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(7.dp)) {
            val stroke = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
            drawArc(track, 135f, 270f, false, style = stroke)
            if (fraction != null && progress.value > 0f) {
                drawArc(accent, 135f, 270f * progress.value, false, style = stroke)
            }
            for (i in 0..40) {
                rotate(-135f + 6.75f * i) {
                    val major = i % 5 == 0
                    drawLine(if (major) accent.copy(alpha = .65f) else track,
                        Offset(center.x, 12.dp.toPx()), Offset(center.x, (if (major) 21.dp else 16.dp).toPx()),
                        strokeWidth = 1.5.dp.toPx(), cap = StrokeCap.Round)
                }
            }
        }
        if (fraction != null) {
            Text("${(fraction * 100).toInt()}%", modifier = Modifier.clearAndSetSemantics { },
                fontSize = (40f / fontScale.coerceAtLeast(1f)).sp, fontWeight = FontWeight.Bold,
                letterSpacing = (-1.5).sp, color = colors.onSurface, maxLines = 1)
        } else {
            CircularProgressIndicator(Modifier.size(46.dp).clearAndSetSemantics { }, color = accent)
        }
    }
}

@Composable
internal fun InstallMilestones(completed: Int) {
    val colors = MaterialTheme.colorScheme
    val icons = listOf(Icons.Outlined.CloudDownload, Icons.Outlined.FolderOpen, Icons.Outlined.Terminal, Icons.Outlined.Shield)
    val labels = stageLabels()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (row in 0..1) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (i in row * 2..row * 2 + 1) {
                    val done = i < completed
                    val active = i == completed
                    val ink by animateColorAsState(when {
                        done -> AppColors.success
                        active -> colors.primary
                        else -> colors.onSurfaceVariant
                    }, label = "Install stage")
                    Row(Modifier.weight(1f).semantics(mergeDescendants = true) { selected = done || active },
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Box(Modifier.size(28.dp).background(ink.copy(alpha = if (active) .18f else .09f), CircleShape),
                            contentAlignment = Alignment.Center) {
                            Icon(if (done) Icons.Default.Check else icons[i], null, Modifier.size(16.dp), tint = ink)
                        }
                        Text(labels[i], Modifier.weight(1f), fontSize = 12.sp, lineHeight = 16.sp, color = ink,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                    }
                }
            }
        }
    }
}
