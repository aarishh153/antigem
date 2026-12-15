package ai.antigem.ui.onboarding

import ai.antigem.theme.*
import ai.antigem.R
import androidx.compose.foundation.selection.toggleable
import ai.antigem.data.preferences.TerminalLauncherManager
import ai.antigem.data.updater.AppUpdateInfo
import ai.antigem.domain.model.AgentKind
import ai.antigem.i18n.L
import ai.antigem.i18n.LanguageManager
import ai.antigem.i18n.LanguageRepo
import ai.antigem.theme.AppColors
import ai.antigem.ui.agents.AgentMark
import ai.antigem.ui.agents.AgentSelector
import ai.antigem.ui.components.AppPermissionsCard
import ai.antigem.ui.components.label
import ai.antigem.ui.components.rememberAppPermissionsState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ------------------------------------------------------------------ welcome

/**
 * The first page: what AntiGem is, the language button (top corner; opens [onOpenLanguage]), a suggestion to use the
 * phone's own language when the community has translated the app into it, and a newer app version when there is one.
 */
@Composable
internal fun WelcomeStep(updateInfo: AppUpdateInfo?, onOpenUpdate: () -> Unit, onOpenLanguage: () -> Unit, onNext: () -> Unit) {
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { runCatching { LanguageManager.refreshList() } } }
    val currentLabel = LanguageManager.languages.firstOrNull { it.id == LanguageManager.currentId }?.label ?: "English"

    // the phone speaks another language: is the app translated into it? (only then is the list fetched)
    val phoneLanguage = remember { java.util.Locale.getDefault().language.lowercase() }
    LaunchedEffect(phoneLanguage) {
        if (phoneLanguage.isNotEmpty() && phoneLanguage != LanguageManager.ENGLISH) LanguageRepo.refresh(maxAgeMs = 10 * 60_000L)
    }
    val suggestion = if (phoneLanguage.isEmpty() || phoneLanguage == LanguageManager.ENGLISH || LanguageManager.currentId != LanguageManager.ENGLISH) null
    else LanguageRepo.packs.filter { it.code.substringBefore('-').substringBefore('_').lowercase() == phoneLanguage }.maxByOrNull { it.percent }
    var switching by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        // Keep the language action available even without a suggested translation.
        Row(Modifier.widthIn(max = SetupMaxWidth).fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ArqonBrand(Modifier.weight(1f))
            Surface(
                onClick = onOpenLanguage,
                shape = RoundedCornerShape(50),
                color = AppColors.card,
                border = BorderStroke(1.dp, AppColors.border.copy(alpha = 0.6f)),
                modifier = Modifier.semantics { contentDescription = "${L.common.language}: $currentLabel" }.staggerIn(6)
            ) {
                Row(Modifier.padding(start = 12.dp, end = 8.dp, top = 7.dp, bottom = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Translate, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(currentLabel, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = AppColors.onBackground, maxLines = 1)
                    Icon(Icons.Default.ExpandMore, contentDescription = null, tint = AppColors.textSecondary, modifier = Modifier.size(18.dp))
                }
            }
        }
        Column(
            Modifier.weight(1f).widthIn(max = SetupMaxWidth).fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(22.dp))
            ArqonTitle(L.onboarding.steps.welcomeTitle, Modifier.staggerIn(0), size = 39)
            Spacer(Modifier.height(12.dp))
            Eclipse()
            Text(L.onboarding.steps.welcomeSubtitle, Modifier.padding(horizontal = 24.dp, vertical = 10.dp),
                color = AppColors.onBackground, textAlign = TextAlign.Center, fontSize = 15.sp, lineHeight = 22.sp)
            AnimatedVisibility(visible = suggestion != null, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                val pack = suggestion
                if (pack != null) {
                    SetupCard(Modifier.padding(top = 12.dp), tint = MaterialTheme.colorScheme.primary) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RowIcon(Icons.Outlined.Translate)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(L.onboarding.steps.languageSuggest(pack.label), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = AppColors.onBackground)
                                Text(L.onboarding.steps.languageSuggestPercent(pack.percent), fontSize = 12.sp, color = AppColors.textSecondary)
                            }
                            Spacer(Modifier.width(8.dp))
                            if (switching) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            else TextButton(onClick = {
                                switching = true
                                scope.launch { useLanguagePack(pack); switching = false }
                            }) { Text(L.onboarding.steps.useLanguage, fontWeight = FontWeight.SemiBold) }
                        }
                    }
                }
            }
            if (updateInfo != null) {
                SetupCard(Modifier.padding(top = 12.dp).staggerIn(3), tint = AppColors.info) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RowIcon(Icons.Outlined.SystemUpdate, AppColors.info)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(L.onboarding.steps.updateAvailable(updateInfo.versionName), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = AppColors.onBackground)
                            Text(L.onboarding.steps.updateFirst, fontSize = 12.sp, color = AppColors.textSecondary)
                        }
                        Spacer(Modifier.width(8.dp))
                        TextButton(onClick = onOpenUpdate) { Text(L.common.update, fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
        Column(Modifier.widthIn(max = SetupMaxWidth).fillMaxWidth().padding(horizontal = 22.dp, vertical = 12.dp)) {
            SetupPrimaryButton(L.settings.fullScreenLocalToolsInstaller.getStarted, onNext, icon = Icons.AutoMirrored.Filled.ArrowForward)
        }
    }
}

@Composable
internal fun PermissionsStep(onNext: () -> Unit) {
    val state = rememberAppPermissionsState()
    SetupPage(
        icon = null,
        illustration = R.drawable.arqon_lock,
        title = L.onboarding.steps.permsTitle,
        subtitle = L.onboarding.steps.permsSubtitle,
        bottom = {
            // one button: asks for notifications first, then goes on
            SetupPrimaryButton(
                text = if (state.notification) L.common.continueText else L.onboarding.steps.allowNotifications,
                onClick = { if (state.notification) onNext() else state.requestNotification() },
                icon = if (state.notification) Icons.AutoMirrored.Filled.ArrowForward else Icons.Outlined.NotificationsActive
            )
        }
    ) {
        AppPermissionsCard(state, Modifier.staggerIn(2))
        Spacer(Modifier.height(12.dp))
        Text(
            L.components.appPermissions.youCanChangeTheseAnytimeIn,
            fontSize = 12.sp,
            color = AppColors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.staggerIn(3)
        )
    }
}

// ------------------------------------------------------------------ agents

/** Step 3: which agents the app runs (the same cards as Settings → Agents). Applied when the setup finishes. */
@Composable
internal fun AgentsStep(selected: Set<AgentKind>, onSelect: (Set<AgentKind>) -> Unit, waitingForPlace: Boolean, onNext: () -> Unit) {
    SetupPage(
        icon = null,
        illustration = R.drawable.arqon_knot,
        title = L.agents.setupUi.chooseYourAgents,
        subtitle = L.agents.setupUi.tickTheCodingAgentsYouWant,
        bottom = {
            SetupPrimaryButton(
                text = when (selected.size) {
                    0 -> L.agents.setupUi.pickAtLeastOneAgent
                    1 -> L.agents.setupUi.continueWithValue(selected.first().label())
                    else -> L.agents.setupUi.continueWithSelectedcountAgents(selected.size)
                },
                enabled = selected.isNotEmpty(),
                onClick = onNext
            )
        }
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AgentKind.entries.forEach { agent ->
                val checked = agent in selected
                val shape = RoundedCornerShape(21.dp)
                Column(Modifier.weight(1f).clip(shape)
                    .background(if (checked) MaterialTheme.colorScheme.primaryContainer else AppColors.card)
                    .border(1.dp, if (checked) AppColors.primary else AppColors.border, shape)
                    .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onSelect(if (it) selected + agent else selected - agent) })
                    .padding(vertical = 15.dp, horizontal = 3.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    val focus = androidx.compose.animation.core.animateFloatAsState(
                        targetValue = if (checked) 1f else .91f,
                        animationSpec = androidx.compose.animation.core.tween(155, easing = EnterEasing),
                        label = "agent selection"
                    )
                    AgentMark(agent, Modifier.graphicsLayer { scaleX = focus.value; scaleY = scaleX }, size = 38.dp)
                    Text(agent.label(), Modifier.padding(top = 10.dp), textAlign = TextAlign.Center,
                        fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold,
                        color = if (checked) MaterialTheme.colorScheme.onPrimaryContainer else AppColors.onBackground)
                    if (checked) Icon(Icons.Default.Check, null, Modifier.size(18.dp), tint = AppColors.primary)
                    else Spacer(Modifier.size(18.dp))
                }
            }
        }
        if (waitingForPlace) {
            Spacer(Modifier.height(12.dp))
            Text(L.onboarding.steps.agentsLater, fontSize = 12.sp, lineHeight = 17.sp, color = AppColors.textSecondary, textAlign = TextAlign.Center)
        }
    }
}

// ------------------------------------------------------------------ look

/**
 * Step 4: light / dark / auto and the separate Terminal icon.
 */
@Composable
internal fun LookStep(
    themeMode: String,
    onThemeMode: (String) -> Unit,
    terminalIcon: Boolean,
    terminalStyle: String,
    onTerminal: (Boolean, String) -> Unit,
    onNext: () -> Unit
) {
    SetupPage(
        icon = null,
        illustration = R.drawable.arqon_orbit,
        title = L.onboarding.steps.lookTitle,
        subtitle = L.onboarding.steps.lookSubtitle,
        bottom = { SetupPrimaryButton(L.common.continueText, onNext, icon = Icons.AutoMirrored.Filled.ArrowForward) }
    ) {
        Row(Modifier.fillMaxWidth().selectableGroup().staggerIn(2),
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf("SYSTEM" to L.common.auto, "LIGHT" to L.settings.dialog.light, "DARK" to L.settings.dialog.dark).forEach { (mode, label) ->
                val on = themeMode == mode
                val shape = RoundedCornerShape(16.dp)
                Column(Modifier.weight(1f).clip(shape)
                    .selectable(selected = on, role = Role.RadioButton) { onThemeMode(mode) }
                    .border(if (on) 2.dp else 1.dp, if (on) AppColors.primary else AppColors.border, shape)
                    .padding(5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    ThemeSample(mode)
                    Text(label, Modifier.padding(vertical = 6.dp), fontSize = 13.sp,
                        textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold,
                        color = if (on) AppColors.primary else AppColors.onBackground)
                }
            }
        }

        // the separate Terminal icon
        SetupSectionTitle(L.onboarding.steps.lookExtras, Modifier.padding(top = 10.dp).staggerIn(3))
        SetupCard(Modifier.staggerIn(3)) {
            SetupSwitchRow(
                title = L.onboarding.terminalLauncherOnboarding.standaloneTerminalAppIcon,
                subtitle = L.onboarding.terminalLauncherOnboarding.placesADedicatedIconInYour,
                checked = terminalIcon,
                onChange = { onTerminal(it, terminalStyle) },
                leading = { RowIcon(Icons.Outlined.Terminal) }
            )
            AnimatedVisibility(visible = terminalIcon, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Row(Modifier.fillMaxWidth().padding(top = 12.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        TerminalLauncherManager.STYLE_ANTITERM to "Open Arqon Terminal",
                        TerminalLauncherManager.STYLE_TERMUX to L.common.termux
                    ).forEach { (style, name) ->
                        val on = terminalStyle == style
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (on) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent,
                            border = BorderStroke(if (on) 1.5.dp else 1.dp, if (on) MaterialTheme.colorScheme.primary else AppColors.border.copy(alpha = 0.6f)),
                            modifier = Modifier.weight(1f).selectable(selected = on, role = Role.RadioButton) { onTerminal(true, style) }
                        ) {
                            Text(
                                name,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                color = if (on) MaterialTheme.colorScheme.primary else AppColors.onBackground,
                                modifier = Modifier.padding(vertical = 10.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ safety (already done)

/** Step 5 when the check was already answered (Back from the last page, or the setup opened again): its result. */
@Composable
internal fun SafetyDoneStep(result: FirstSetup.Safety, onNext: () -> Unit, onRetake: () -> Unit) {
    val passed = result == FirstSetup.Safety.PASSED
    SetupPage(
        icon = if (passed) Icons.Outlined.VerifiedUser else Icons.Outlined.Shield,
        tint = if (passed) AppColors.success else AppColors.warning,
        title = if (passed) L.onboarding.securityReview.passedTitle else L.onboarding.steps.safetySkippedTitle,
        subtitle = L.onboarding.steps.safetyDoneText,
        bottom = {
            SetupPrimaryButton(L.common.continueText, onNext, icon = Icons.AutoMirrored.Filled.ArrowForward)
            SetupTextButton(L.onboarding.steps.takeAgain, onRetake)
        }
    ) {}
}

// ------------------------------------------------------------------ done

/**
 * The last page: a check drawn in, one burst of confetti, a short vibration, and what was set up, row by row. The
 * only place that says "You're all set". [onFinish] opens the app (or Settings on the server / PC page).
 */
@Composable
internal fun DoneStep(
    linux: FirstSetup.Linux?,
    agents: Set<AgentKind>,
    terminalIcon: Boolean,
    safety: FirstSetup.Safety?,
    finishing: Boolean,
    onFinish: () -> Unit
) {
    val view = LocalView.current
    LaunchedEffect(Unit) {
        delay(620)
        confirmHaptic(view)
    }
    Box(Modifier.fillMaxSize()) {
        SetupPage(
            icon = null,
            tint = AppColors.success,
            hero = { ArqonBrand() },
            title = L.settings.fullScreenLocalToolsInstaller.youreAllSet,
            subtitle = L.onboarding.steps.doneSubtitle,
            bottom = {
                SetupPrimaryButton(
                    text = when (linux) {
                        FirstSetup.Linux.SERVER -> L.onboarding.steps.setUpServerMode
                        FirstSetup.Linux.PC -> L.settings.dialog.connectToPc
                        else -> L.onboarding.steps.startUsing
                    },
                    enabled = !finishing,
                    icon = Icons.AutoMirrored.Filled.ArrowForward,
                    onClick = onFinish
                )
            }
        ) {
            ArqonArt(R.drawable.arqon_eclipse, Modifier.fillMaxWidth().height(225.dp).clip(RoundedCornerShape(20.dp)), panorama = true)
            SetupCard(Modifier.staggerIn(2)) {
                val rows = buildList {
                    add(
                        Triple(
                            L.onboarding.steps.sumLinux,
                            when (linux) {
                                FirstSetup.Linux.INSTALLED -> L.onboarding.steps.sumLinuxInstalled
                                FirstSetup.Linux.CHROOT -> L.common.ubuntuChroot
                                FirstSetup.Linux.SERVER -> L.onboarding.steps.sumLinuxServer
                                FirstSetup.Linux.PC -> L.onboarding.steps.sumLinuxPc
                                FirstSetup.Linux.SKIPPED, null -> L.onboarding.steps.sumLinuxSkipped
                            },
                            linux == FirstSetup.Linux.INSTALLED || linux == FirstSetup.Linux.CHROOT
                        )
                    )
                    add(Triple(L.settings.dialog.agents, agents.joinToString(", ") { it.label() }, true))
                    add(Triple(L.onboarding.steps.sumTerminalIcon, if (terminalIcon) L.common.on else L.common.off, true))
                    add(
                        Triple(
                            L.onboarding.steps.sumSafety,
                            if (safety == FirstSetup.Safety.PASSED) L.onboarding.steps.passed else L.onboarding.steps.skipped,
                            safety == FirstSetup.Safety.PASSED
                        )
                    )
                }
                rows.forEachIndexed { i, (label, value, ok) ->
                    if (i > 0) HorizontalDivider(Modifier.padding(vertical = 2.dp), color = AppColors.border.copy(alpha = 0.4f))
                    SummaryRow(label, value, ok, Modifier.staggerIn(3 + i))
                }
            }
            if (linux == FirstSetup.Linux.SERVER || linux == FirstSetup.Linux.PC) {
                Spacer(Modifier.height(12.dp))
                Text(
                    if (linux == FirstSetup.Linux.SERVER) L.onboarding.steps.doneNextServer else L.onboarding.steps.doneNextPc,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    color = AppColors.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.staggerIn(10)
                )
            }
        }
    }
}

/** One line of the summary: a check (or "!" for something left to do), what, and what was picked. */
@Composable
private fun SummaryRow(label: String, value: String, ok: Boolean, modifier: Modifier = Modifier) {
    val tint = if (ok) AppColors.success else AppColors.warning
    Row(modifier.fillMaxWidth().padding(vertical = 8.dp).semantics(mergeDescendants = true) { }, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(24.dp).clip(CircleShape).background(tint.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            if (ok) Icon(Icons.Default.Check, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
            else Text("!", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = tint)
        }
        Spacer(Modifier.width(12.dp))
        Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = AppColors.onBackground, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Text(
            value,
            fontSize = 13.sp,
            color = AppColors.textSecondary,
            textAlign = TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 200.dp)
        )
    }
}

/** A real light/dark palette sample, with both halves visible in system mode. */
@Composable
private fun ThemeSample(mode: String) {
    val light = BuiltInThemes.default(false).colors
    val dark = BuiltInThemes.default(true).colors
    Box(Modifier.fillMaxWidth().height(108.dp).clip(RoundedCornerShape(12.dp))) {
        // Clip a complete miniature per palette, including its ink, so Auto stays readable on both halves.
        if (mode != "DARK") {
            ThemeMiniature(light, Modifier.fillMaxSize().drawWithContent {
                clipRect(right = if (mode == "SYSTEM") size.width / 2f else size.width) { this@drawWithContent.drawContent() }
            })
        }
        if (mode != "LIGHT") {
            ThemeMiniature(dark, Modifier.fillMaxSize().drawWithContent {
                clipRect(left = if (mode == "SYSTEM") size.width / 2f else 0f) { this@drawWithContent.drawContent() }
            })
        }
    }
}

@Composable
private fun ThemeMiniature(palette: Map<String, Long>, modifier: Modifier) {
    Box(modifier.background(Color(palette.getValue("background").toInt()))) {
        val muted = Color(palette.getValue("text_secondary").toInt())
        val ink = Color(palette.getValue("on_background").toInt())
        val accent = Color(palette.getValue("primary").toInt())
        Box(Modifier.align(Alignment.TopCenter).padding(top = 11.dp).fillMaxWidth(.45f)
            .height(3.dp).background(muted, CircleShape))
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth(.6f).height(4.dp).background(ink, CircleShape))
            Spacer(Modifier.height(4.dp))
            Box(Modifier.fillMaxWidth(.4f).height(4.dp).background(accent, CircleShape))
        }
        Box(Modifier.align(Alignment.BottomCenter).padding(5.dp).fillMaxWidth()
            .height(19.dp).background(muted.copy(alpha = .24f), RoundedCornerShape(6.dp))) {
            Box(Modifier.align(Alignment.CenterEnd).padding(end = 4.dp).size(10.dp)
                .background(accent, RoundedCornerShape(3.dp)))
        }
    }
}
