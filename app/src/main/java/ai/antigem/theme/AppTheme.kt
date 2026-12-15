package ai.antigem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import ai.antigem.i18n.L

/**
 * One app theme: an id, name, whether it is dark, and its colors by token (see [ThemeTokens]).
 */
data class AppTheme(
    val id: String,
    val name: String,
    val dark: Boolean,
    val about: String = "",
    val builtIn: Boolean = true,
    /** Token → ARGB. */
    val colors: Map<String, Long> = emptyMap()
)

/** Every color a theme can set, with what it is used for. */
object ThemeTokens {
    class Token(val key: String, val group: String, val about: String)

    /** Material color slots (the whole UI reads these). */
    val material = listOf(
        Token("primary", "accent", L.theme.appTheme.mainAccentButtonsSelectedItemsLinks),
        Token("on_primary", "accent", L.theme.appTheme.textAndIconsOnPrimary),
        Token("primary_container", "accent", L.theme.appTheme.softAccentFillSelectedChipsHighlighted),
        Token("on_primary_container", "accent", L.theme.appTheme.textOnPrimaryContainer),
        Token("secondary", "accent", L.theme.appTheme.secondAccentPressedDarkerAccentSecondary),
        Token("on_secondary", "accent", L.theme.appTheme.textOnSecondary),
        Token("secondary_container", "accent", L.theme.appTheme.softFillOfTheSecondAccent),
        Token("on_secondary_container", "accent", L.theme.appTheme.textOnSecondaryContainer),
        Token("tertiary", "accent", L.theme.appTheme.thirdAccentBadgesSpecialHighlights),
        Token("on_tertiary", "accent", L.theme.appTheme.textOnTertiary),
        Token("tertiary_container", "accent", L.theme.appTheme.softFillOfTheThirdAccent),
        Token("on_tertiary_container", "accent", L.theme.appTheme.textOnTertiaryContainer),
        Token("background", "surface", L.theme.appTheme.screenBackgroundBehindEverything),
        Token("on_background", "text", L.theme.appTheme.mainTextOnTheBackground),
        Token("surface", "surface", L.theme.appTheme.defaultSurfaceTopBarsSheetsThe),
        Token("on_surface", "text", L.theme.appTheme.mainTextOnSurfacesUsedAlmost),
        Token("surface_variant", "surface", L.theme.appTheme.raisedOrTintedSurfaceInputsChips),
        Token("on_surface_variant", "text", L.theme.appTheme.secondaryTextAndIconsHintsCaptions),
        Token("surface_container_lowest", "surface", L.theme.appTheme.lowestContainerLevel),
        Token("surface_container_low", "surface", L.theme.appTheme.lowContainerLevel),
        Token("surface_container", "surface", L.theme.appTheme.containerLevelMenusCards),
        Token("surface_container_high", "surface", L.theme.appTheme.highContainerLevelDialogsRaisedMenus),
        Token("surface_container_highest", "surface", L.theme.appTheme.highestContainerLevel),
        Token("outline", "line", L.theme.appTheme.strongBordersTextFieldsOutlinedButtons),
        Token("outline_variant", "line", L.theme.appTheme.subtleDividersAndCardBorders),
        Token("error", "status", L.theme.appTheme.errorsMaterialComponents),
        Token("on_error", "status", L.theme.appTheme.textOnError),
        Token("error_container", "status", L.theme.appTheme.softErrorFill),
        Token("on_error_container", "status", L.theme.appTheme.textOnErrorContainer),
        Token("inverse_surface", "surface", L.theme.appTheme.snackbarsAndToastsBackground),
        Token("inverse_on_surface", "text", L.theme.appTheme.textOnInverseSurface),
        Token("inverse_primary", "accent", L.theme.appTheme.accentOnInverseSurface)
    )

    /** AntiGem's own colors (cards, chat, code, status). */
    val app = listOf(
        Token("card", "surface", L.theme.appTheme.cardsAndPanelsSettingsCardsPickers),
        Token("text_secondary", "text", L.theme.appTheme.secondaryTextInAntigemsOwnScreens),
        Token("user_bubble", "chat", L.theme.appTheme.yourMessagesInTheChat),
        Token("thinking_bg", "chat", L.theme.appTheme.thinkingSummaryBlocksInTheChat),
        Token("code_bg", "code", L.theme.appTheme.codeBlockBackgroundInChats),
        Token("code_text", "code", L.theme.appTheme.plainCodeTextOnCodeBg),
        Token("success", "status", L.theme.appTheme.successRunningOkOnlinePositiveQuota),
        Token("warning", "status", L.theme.appTheme.warningsWaitingQuotaRunningLow),
        Token("danger", "status", L.theme.appTheme.failuresStopAndDeleteButtonsOffline),
        Token("info", "status", L.theme.appTheme.informationLinksToOtherPlacesThe),
        Token("accent_alt", "accent", L.theme.appTheme.extraAccentForSpecialFeaturesPurple),
        Token("syntax_keyword", "code", L.theme.appTheme.codeKeywordsIfFunClass),
        Token("syntax_type", "code", L.theme.appTheme.codeTypesAndClassNames),
        Token("syntax_string", "code", L.theme.appTheme.codeStrings),
        Token("syntax_number", "code", L.theme.appTheme.codeNumbers),
        Token("syntax_comment", "code", L.theme.appTheme.codeComments),
        Token("syntax_function", "code", L.theme.appTheme.codeFunctionNames),
        Token("syntax_annotation", "code", L.theme.appTheme.codeAnnotationsAndDecorators),
        Token("syntax_punctuation", "code", L.theme.appTheme.codePunctuationAndOperators),
        Token("syntax_control", "code", "Code: control keywords (return, if, for); default = syntax_keyword"),
        Token("syntax_tag", "code", L.theme.appTheme.codeHtmlXmlTags),
        Token("syntax_attribute", "code", L.theme.appTheme.codeAttributesAndProperties),
        Token("border", "line", L.theme.appTheme.bordersOfCardsInputsAndChips),
        Token("fill", "surface", L.theme.appTheme.subtleFillsIconCirclesInactiveChips),
        Token("success_container", "status", L.theme.appTheme.softSuccessBackgroundAddedFilesOk),
        Token("warning_container", "status", L.theme.appTheme.softWarningBackgroundModifiedFiles),
        Token("danger_container", "status", L.theme.appTheme.softDangerBackgroundErrorsDeletedFiles),
        Token("info_container", "status", L.theme.appTheme.softInfoBackgroundTipsRenamedFiles),
        Token("accent_indigo", "accent", L.theme.appTheme.decorativeIndigoBackupsSomeSettings),
        Token("accent_teal", "accent", L.theme.appTheme.decorativeTealCyanUtilitiesTools),
        Token("accent_pink", "accent", L.theme.appTheme.decorativePink),
        Token("editor_bg", "editor", L.theme.appTheme.ideEditorDiffAndLogViewers),
        Token("editor_panel", "editor", L.theme.appTheme.ideSidePanelsTabBarToolbars),
        Token("editor_text", "editor", L.theme.appTheme.idePlainText),
        Token("editor_muted", "editor", L.theme.appTheme.ideLineNumbersAndHints),
        Token("editor_border", "editor", L.theme.appTheme.ideBordersAndSeparators),
        Token("editor_selection", "editor", L.theme.appTheme.ideSelectionAndSearchMatches),
        Token("editor_line", "editor", L.theme.appTheme.ideCurrentLineInactiveTab),
        Token("editor_added_bg", "editor", L.theme.appTheme.diffAddedLineBackground),
        Token("editor_added_text", "editor", L.theme.appTheme.diffAddedLineText),
        Token("editor_removed_bg", "editor", L.theme.appTheme.diffRemovedLineBackground),
        Token("editor_removed_text", "editor", L.theme.appTheme.diffRemovedLineText),
        Token("editor_info_bg", "editor", L.theme.appTheme.diffHunkHeaderBackground),
        Token("editor_info_text", "editor", L.theme.appTheme.diffHunkHeaderText),
        Token("terminal_bg", "terminal", L.theme.appTheme.terminalBackground),
        Token("terminal_fg", "terminal", L.theme.appTheme.terminalText),
        Token("terminal_cursor", "terminal", L.theme.appTheme.terminalCursor)
    ) + (0..15).map { Token("ansi_$it", "terminal", L.theme.appTheme.terminalAnsiColorValueValue2(it, ansiNames[it])) }

    private val ansiNames get() = listOf("black", "red", "green", "yellow", "blue", "magenta", "cyan", "white",
        L.theme.appTheme.brightBlack, L.theme.appTheme.brightRed, L.theme.appTheme.brightGreen, L.theme.appTheme.brightYellow, L.theme.appTheme.brightBlue, L.theme.appTheme.brightMagenta, L.theme.appTheme.brightCyan, L.theme.appTheme.brightWhite)

    val all = material + app
    val keys: Set<String> = all.map { it.key }.toSet()
    private val materialKeys = material.map { it.key }.toSet()
    fun isMaterial(key: String) = key in materialKeys

    /** The colors a new theme should set; the rest is worked out from them. */
    val seeds = listOf(
        "background", "surface", "card", "surface_variant", "on_background", "on_surface_variant",
        "primary", "secondary", "tertiary", "success", "warning", "danger", "info", "code_bg",
        "syntax_keyword", "syntax_type", "syntax_string", "syntax_number", "syntax_comment", "syntax_function",
        "syntax_annotation", "syntax_punctuation"
    )

    // ---------------------------------------------------------------- deriving dependent colors

    private val White = Color.White
    private val Black = Color(0xFF111111)

    /** Text color for a fill: whichever of near-black and white reads better on it. */
    fun on(c: Color): Color = if (contrast(c, Black) >= contrast(c, White)) Black else White

    private class Rule(val key: String, val sources: List<String>, val compute: (Map<String, Long>, Boolean) -> Color)

    private fun Map<String, Long>.c(key: String) = Color(getValue(key).toInt())

    private val rules = listOf(
        Rule("on_primary", listOf("primary")) { m, _ -> on(m.c("primary")) },
        Rule("primary_container", listOf("primary", "surface")) { m, d -> lerp(m.c("surface"), m.c("primary"), if (d) 0.30f else 0.18f) },
        Rule("on_primary_container", listOf("primary")) { m, d -> lerp(m.c("primary"), if (d) White else Black, if (d) 0.35f else 0.45f) },
        Rule("inverse_primary", listOf("primary")) { m, _ -> m.c("primary") },
        Rule("on_secondary", listOf("secondary")) { m, _ -> on(m.c("secondary")) },
        Rule("secondary_container", listOf("secondary", "surface")) { m, d -> lerp(m.c("surface"), m.c("secondary"), if (d) 0.30f else 0.18f) },
        Rule("on_secondary_container", listOf("secondary")) { m, d -> lerp(m.c("secondary"), if (d) White else Black, if (d) 0.35f else 0.45f) },
        Rule("on_tertiary", listOf("tertiary")) { m, _ -> on(m.c("tertiary")) },
        Rule("tertiary_container", listOf("tertiary", "surface")) { m, d -> lerp(m.c("surface"), m.c("tertiary"), if (d) 0.30f else 0.18f) },
        Rule("on_tertiary_container", listOf("tertiary")) { m, d -> lerp(m.c("tertiary"), if (d) White else Black, if (d) 0.35f else 0.45f) },
        Rule("on_surface", listOf("on_background")) { m, _ -> m.c("on_background") },
        Rule("text_secondary", listOf("on_surface_variant")) { m, _ -> m.c("on_surface_variant") },
        Rule("outline", listOf("on_surface_variant", "background")) { m, _ -> lerp(m.c("on_surface_variant"), m.c("background"), 0.25f) },
        Rule("outline_variant", listOf("on_background", "background")) { m, d -> lerp(m.c("background"), m.c("on_background"), if (d) 0.18f else 0.14f) },
        Rule("surface_container_lowest", listOf("background")) { m, d -> lerp(m.c("background"), if (d) Color.Black else White, if (d) 0.3f else 0.6f) },
        Rule("surface_container_low", listOf("background", "card")) { m, _ -> lerp(m.c("background"), m.c("card"), 0.5f) },
        Rule("surface_container", listOf("card")) { m, _ -> m.c("card") },
        Rule("surface_container_high", listOf("card", "on_background")) { m, d -> lerp(m.c("card"), m.c("on_background"), if (d) 0.06f else 0.04f) },
        Rule("surface_container_highest", listOf("card", "on_background")) { m, d -> lerp(m.c("card"), m.c("on_background"), if (d) 0.10f else 0.07f) },
        Rule("inverse_surface", listOf("on_background")) { m, _ -> m.c("on_background") },
        Rule("inverse_on_surface", listOf("background")) { m, _ -> m.c("background") },
        Rule("error", listOf("danger")) { m, _ -> m.c("danger") },
        Rule("on_error", listOf("danger")) { m, _ -> on(m.c("danger")) },
        Rule("error_container", listOf("danger", "surface")) { m, d -> lerp(m.c("surface"), m.c("danger"), if (d) 0.28f else 0.15f) },
        Rule("on_error_container", listOf("danger")) { m, d -> lerp(m.c("danger"), if (d) White else Black, if (d) 0.3f else 0.4f) },
        Rule("user_bubble", listOf("surface_variant")) { m, _ -> m.c("surface_variant") },
        Rule("thinking_bg", listOf("surface_variant", "background")) { m, _ -> lerp(m.c("surface_variant"), m.c("background"), 0.45f) },
        Rule("code_text", listOf("code_bg")) { m, _ -> if (m.c("code_bg").luminance() < 0.5f) Color(0xFFE6E6E6) else Color(0xFF1F2328) },
        Rule("accent_alt", listOf("tertiary")) { m, _ -> m.c("tertiary") },
        Rule("syntax_control", listOf("syntax_keyword")) { m, _ -> m.c("syntax_keyword") },
        Rule("syntax_tag", listOf("syntax_function")) { m, _ -> m.c("syntax_function") },
        Rule("syntax_attribute", listOf("syntax_type")) { m, _ -> m.c("syntax_type") },
        Rule("border", listOf("card", "on_background")) { m, d -> lerp(m.c("card"), m.c("on_background"), if (d) 0.14f else 0.11f) },
        Rule("fill", listOf("card", "on_background")) { m, d -> lerp(m.c("card"), m.c("on_background"), if (d) 0.07f else 0.05f) },
        Rule("success_container", listOf("success", "surface")) { m, d -> lerp(m.c("surface"), m.c("success"), if (d) 0.18f else 0.12f) },
        Rule("warning_container", listOf("warning", "surface")) { m, d -> lerp(m.c("surface"), m.c("warning"), if (d) 0.18f else 0.12f) },
        Rule("danger_container", listOf("danger", "surface")) { m, d -> lerp(m.c("surface"), m.c("danger"), if (d) 0.18f else 0.12f) },
        Rule("info_container", listOf("info", "surface")) { m, d -> lerp(m.c("surface"), m.c("info"), if (d) 0.18f else 0.12f) },
        Rule("accent_indigo", listOf("info", "accent_alt")) { m, _ -> lerp(m.c("info"), m.c("accent_alt"), 0.5f) },
        Rule("accent_teal", listOf("info", "success")) { m, _ -> lerp(m.c("info"), m.c("success"), 0.45f) },
        Rule("accent_pink", listOf("danger", "accent_alt")) { m, _ -> lerp(m.c("danger"), m.c("accent_alt"), 0.4f) },
        Rule("editor_bg", listOf("code_bg")) { m, _ -> m.c("code_bg") },
        Rule("editor_text", listOf("code_text")) { m, _ -> m.c("code_text") },
        Rule("editor_panel", listOf("editor_bg", "editor_text")) { m, _ -> lerp(m.c("editor_bg"), m.c("editor_text"), 0.05f) },
        Rule("editor_line", listOf("editor_bg", "editor_text")) { m, _ -> lerp(m.c("editor_bg"), m.c("editor_text"), 0.08f) },
        Rule("editor_border", listOf("editor_bg", "editor_text")) { m, _ -> lerp(m.c("editor_bg"), m.c("editor_text"), 0.15f) },
        Rule("editor_muted", listOf("editor_bg", "editor_text")) { m, _ -> lerp(m.c("editor_bg"), m.c("editor_text"), 0.5f) },
        Rule("editor_selection", listOf("editor_bg", "primary")) { m, _ -> lerp(m.c("editor_bg"), m.c("primary"), 0.32f) },
        Rule("editor_added_bg", listOf("editor_bg", "success")) { m, _ -> lerp(m.c("editor_bg"), m.c("success"), 0.22f) },
        Rule("editor_added_text", listOf("editor_text", "success")) { m, _ -> lerp(m.c("success"), m.c("editor_text"), 0.5f) },
        Rule("editor_removed_bg", listOf("editor_bg", "danger")) { m, _ -> lerp(m.c("editor_bg"), m.c("danger"), 0.22f) },
        Rule("editor_removed_text", listOf("editor_text", "danger")) { m, _ -> lerp(m.c("danger"), m.c("editor_text"), 0.5f) },
        Rule("editor_info_bg", listOf("editor_bg", "info")) { m, _ -> lerp(m.c("editor_bg"), m.c("info"), 0.18f) },
        Rule("editor_info_text", listOf("editor_text", "info")) { m, _ -> lerp(m.c("info"), m.c("editor_text"), 0.3f) },
        Rule("terminal_bg", listOf("code_bg")) { m, _ -> m.c("code_bg") },
        Rule("terminal_fg", listOf("code_text")) { m, _ -> m.c("code_text") },
        Rule("terminal_cursor", listOf("primary")) { m, _ -> m.c("primary") },
        Rule("ansi_0", listOf("terminal_bg", "terminal_fg")) { m, _ -> lerp(m.c("terminal_bg"), m.c("terminal_fg"), 0.18f) },
        Rule("ansi_1", listOf("danger")) { m, _ -> m.c("danger") },
        Rule("ansi_2", listOf("success")) { m, _ -> m.c("success") },
        Rule("ansi_3", listOf("warning")) { m, _ -> m.c("warning") },
        Rule("ansi_4", listOf("info")) { m, _ -> m.c("info") },
        Rule("ansi_5", listOf("accent_alt")) { m, _ -> m.c("accent_alt") },
        Rule("ansi_6", listOf("accent_teal")) { m, _ -> m.c("accent_teal") },
        Rule("ansi_7", listOf("terminal_bg", "terminal_fg")) { m, _ -> lerp(m.c("terminal_fg"), m.c("terminal_bg"), 0.15f) },
        Rule("ansi_8", listOf("terminal_bg", "terminal_fg")) { m, _ -> lerp(m.c("terminal_bg"), m.c("terminal_fg"), 0.45f) },
        Rule("ansi_9", listOf("ansi_1")) { m, _ -> lerp(m.c("ansi_1"), White, 0.25f) },
        Rule("ansi_10", listOf("ansi_2")) { m, _ -> lerp(m.c("ansi_2"), White, 0.25f) },
        Rule("ansi_11", listOf("ansi_3")) { m, _ -> lerp(m.c("ansi_3"), White, 0.25f) },
        Rule("ansi_12", listOf("ansi_4")) { m, _ -> lerp(m.c("ansi_4"), White, 0.25f) },
        Rule("ansi_13", listOf("ansi_5")) { m, _ -> lerp(m.c("ansi_5"), White, 0.25f) },
        Rule("ansi_14", listOf("ansi_6")) { m, _ -> lerp(m.c("ansi_6"), White, 0.25f) },
        Rule("ansi_15", listOf("terminal_fg")) { m, _ -> m.c("terminal_fg") }
    )

    /**
     * Works out again every color that depends on one of [changed] (and was not set explicitly in [changed] itself),
     * in an order where a worked-out color can feed the next one.
     */
    fun derive(map: MutableMap<String, Long>, changed: Set<String>, dark: Boolean) {
        val touched = changed.toMutableSet()
        for (r in rules) {
            if (r.key in changed) continue
            if (r.sources.none { it in touched }) continue
            if (r.sources.any { it !in map }) continue
            map[r.key] = r.compute(map, dark).toArgb().toLong() and 0xFFFFFFFFL
            touched += r.key
        }
    }

    /** The Material color scheme of a resolved theme: slots it does not set stay at Material's own defaults. */
    fun scheme(colors: Map<String, Long>, dark: Boolean): ColorScheme {
        val b = if (dark) darkColorScheme() else lightColorScheme()
        fun c(k: String, d: Color) = colors[k]?.let { Color(it.toInt()) } ?: d
        return b.copy(
            primary = c("primary", b.primary), onPrimary = c("on_primary", b.onPrimary),
            primaryContainer = c("primary_container", b.primaryContainer), onPrimaryContainer = c("on_primary_container", b.onPrimaryContainer),
            inversePrimary = c("inverse_primary", b.inversePrimary),
            secondary = c("secondary", b.secondary), onSecondary = c("on_secondary", b.onSecondary),
            secondaryContainer = c("secondary_container", b.secondaryContainer), onSecondaryContainer = c("on_secondary_container", b.onSecondaryContainer),
            tertiary = c("tertiary", b.tertiary), onTertiary = c("on_tertiary", b.onTertiary),
            tertiaryContainer = c("tertiary_container", b.tertiaryContainer), onTertiaryContainer = c("on_tertiary_container", b.onTertiaryContainer),
            background = c("background", b.background), onBackground = c("on_background", b.onBackground),
            surface = c("surface", b.surface), onSurface = c("on_surface", b.onSurface),
            surfaceVariant = c("surface_variant", b.surfaceVariant), onSurfaceVariant = c("on_surface_variant", b.onSurfaceVariant),
            surfaceTint = Color.Transparent,
            inverseSurface = c("inverse_surface", b.inverseSurface), inverseOnSurface = c("inverse_on_surface", b.inverseOnSurface),
            error = c("error", b.error), onError = c("on_error", b.onError),
            errorContainer = c("error_container", b.errorContainer), onErrorContainer = c("on_error_container", b.onErrorContainer),
            outline = c("outline", b.outline), outlineVariant = c("outline_variant", b.outlineVariant),
            surfaceContainerLowest = c("surface_container_lowest", b.surfaceContainerLowest),
            surfaceContainerLow = c("surface_container_low", b.surfaceContainerLow),
            surfaceContainer = c("surface_container", b.surfaceContainer),
            surfaceContainerHigh = c("surface_container_high", b.surfaceContainerHigh),
            surfaceContainerHighest = c("surface_container_highest", b.surfaceContainerHighest)
        )
    }

    /** WCAG contrast ratio of two colors (1 = none, 21 = black on white). */
    fun contrast(a: Color, b: Color): Float {
        val la = a.luminance() + 0.05f
        val lb = b.luminance() + 0.05f
        return if (la > lb) la / lb else lb / la
    }

    /** Readability problems of a resolved theme, in plain words (empty = fine). */
    fun check(colors: Map<String, Long>): List<String> {
        fun c(k: String) = colors[k]?.let { Color(it.toInt()) }
        val pairs = listOf(
            Triple("on_background", "background", 4.5f), Triple("on_surface", "surface", 4.5f),
            Triple("on_surface", "card", 4.5f), Triple("on_surface_variant", "surface", 3f),
            Triple("text_secondary", "background", 3f), Triple("on_primary", "primary", 3f),
            Triple("primary", "background", 2.5f), Triple("on_surface", "user_bubble", 4.5f),
            Triple("code_text", "code_bg", 4.5f), Triple("syntax_comment", "code_bg", 2.5f),
            Triple("danger", "background", 2.5f), Triple("success", "background", 2.5f),
            Triple("editor_text", "editor_bg", 4.5f), Triple("editor_muted", "editor_bg", 2.5f),
            Triple("editor_added_text", "editor_added_bg", 4f), Triple("editor_removed_text", "editor_removed_bg", 4f),
            Triple("terminal_fg", "terminal_bg", 4.5f), Triple("on_background", "fill", 4.5f)
        )
        return pairs.mapNotNull { (fg, bg, min) ->
            val f = c(fg) ?: return@mapNotNull null
            val b = c(bg) ?: return@mapNotNull null
            val r = contrast(f, b)
            if (r < min) L.theme.appTheme.fgOnBgHasContrastValue(fg, bg, "%.1f".format(r), min) else null
        }
    }

    fun hex(argb: Long): String = "#%08X".format(argb and 0xFFFFFFFFL)

    /** "#RRGGBB", "#AARRGGBB", "RRGGBB" or "0xAARRGGBB" → ARGB, or null. */
    fun parse(text: String): Long? {
        val t = text.trim().removePrefix("#").removePrefix("0x").removePrefix("0X")
        if (!t.matches(Regex("[0-9a-fA-F]{6}|[0-9a-fA-F]{8}"))) return null
        val v = t.toLong(16)
        return if (t.length == 6) (0xFF000000L or v) else v
    }
}

/** The themes that come with the app. */
object BuiltInThemes {
    const val LIGHT_DEFAULT = "antigem_light"
    const val DARK_DEFAULT = "discord"

    private val oneDarkSyntax = listOf(0xFFC678DD, 0xFFE5C07B, 0xFF98C379, 0xFFD19A66, 0xFF7F848E, 0xFF61AFEF, 0xFFE5C07B, 0xFFABB2BF)
    private val syntaxKeys = listOf("syntax_keyword", "syntax_type", "syntax_string", "syntax_number", "syntax_comment", "syntax_function", "syntax_annotation", "syntax_punctuation")

    /** Default light look (with standard Material, editor, and black terminal colors). */
    private fun antigemLight() = AppTheme(
        id = LIGHT_DEFAULT,
        name = L.theme.appTheme.porcelain,
        dark = false,
        about = L.theme.appTheme.antigemsOriginalCleanLightLookWith,
        colors = buildMap {
            put("primary", 0xFFA63C00); put("secondary", 0xFF8E3900); put("on_primary", 0xFFFFFFFF)
            put("background", 0xFFF3F7FB); put("surface", 0xFFF3F7FB); put("on_background", 0xFF101B28); put("on_surface", 0xFF101B28)
            put("surface_variant", 0xFFE2EBF4); put("on_surface_variant", 0xFF44586B)
            put("primary_container", 0xFFFFDCC3); put("on_primary_container", 0xFF592200)
            put("surface_container_lowest", 0xFFFFFFFF); put("surface_container_low", 0xFFF4F8FC)
            put("surface_container", 0xFFEEF4F9); put("surface_container_high", 0xFFEAF1F9)
            put("surface_container_highest", 0xFFDFE9F5); put("outline_variant", 0xFFC1D0DF)
            put("outline", 0xFF63768A); put("on_secondary", 0xFFFFFFFF)
            put("card", 0xFFFFFFFF); put("text_secondary", 0xFF4A5A69); put("user_bubble", 0xFFE2EBF4); put("thinking_bg", 0xFFF1F3F5)
            put("code_bg", 0xFF1E1E1C); put("code_text", 0xFFF5F5F4)
            put("success", 0xFF16A34A); put("warning", 0xFFD97706); put("danger", 0xFFDC2626); put("info", 0xFF3B82F6); put("accent_alt", 0xFF8B5CF6)
            syntaxKeys.zip(oneDarkSyntax).forEach { (k, v) -> put(k, v) }
            put("syntax_control", 0xFFC678DD); put("syntax_tag", 0xFFE06C75); put("syntax_attribute", 0xFFD19A66)
            put("border", 0xFFE5E7EB); put("fill", 0xFFF3F4F6)
            put("success_container", 0xFFE8F5E9); put("warning_container", 0xFFFFF3E0); put("danger_container", 0xFFFEF2F2); put("info_container", 0xFFE3F2FD)
            put("accent_indigo", 0xFF6366F1); put("accent_teal", 0xFF00ACC1); put("accent_pink", 0xFFEC4899)
            put("editor_bg", 0xFF1E1E1E); put("editor_panel", 0xFF252526); put("editor_text", 0xFFD4D4D4); put("editor_muted", 0xFFACB9C9)
            put("editor_border", 0xFF3C3C3C); put("editor_selection", 0xFF264F78); put("editor_line", 0xFF2D2D2D)
            put("editor_added_bg", 0xFF1B4728); put("editor_added_text", 0xFFB9F6CA); put("editor_removed_bg", 0xFF4B1E1E); put("editor_removed_text", 0xFFFFCDD2)
            put("editor_info_bg", 0xFF1E293B); put("editor_info_text", 0xFF90CAF9)
            put("terminal_bg", 0xFF000000); put("terminal_fg", 0xFFFFFFFF); put("terminal_cursor", 0xFFFFFFFF)
            listOf(0xFF000000, 0xFFCD0000, 0xFF00CD00, 0xFFCDCD00, 0xFF6495ED, 0xFFCD00CD, 0xFF00CDCD, 0xFFE5E5E5,
                0xFF7F7F7F, 0xFFFF0000, 0xFF00FF00, 0xFFFFFF00, 0xFF5C5CFF, 0xFFFF00FF, 0xFF00FFFF, 0xFFFFFFFF).forEachIndexed { i, v -> put("ansi_$i", v) }
        }
    )

    /** Default dark look. */
    private fun eclipse(): AppTheme {
        val m = mutableMapOf(
            "background" to 0xFF060B12, "surface" to 0xFF0C141E, "card" to 0xFF121D29, "surface_variant" to 0xFF1D2B3B,
            "on_background" to 0xFFF8FAFD, "on_surface" to 0xFFF8FAFD, "on_surface_variant" to 0xFFBCCADB, "text_secondary" to 0xFFB4C5D6,
            "primary" to 0xFFFFAA65, "on_primary" to 0xFF261304, "primary_container" to 0xFF482918, "on_primary_container" to 0xFFFFDCC0,
            "secondary" to 0xFFFFC18C, "on_secondary" to 0xFF281300, "tertiary" to 0xFF77DFBB,
            "accent_alt" to 0xFFE8A3FF, "inverse_primary" to 0xFF9C4000,
            "success" to 0xFF63D6B1, "warning" to 0xFFFFBB6A, "danger" to 0xFFFF8884, "info" to 0xFF8FBFFF,
            "error" to 0xFFFF918D, "on_error" to 0xFF490508,
            "surface_container_lowest" to 0xFF04080D, "surface_container_low" to 0xFF0B121B, "surface_container" to 0xFF121C28,
            "surface_container_high" to 0xFF1B2837, "surface_container_highest" to 0xFF253548,
            "outline" to 0xFF75899F, "outline_variant" to 0xFF304052, "border" to 0xFF324354, "fill" to 0xFF182533,
            "user_bubble" to 0xFF203041, "thinking_bg" to 0xFF121E2B, "warning_container" to 0xFF2F2A22,
            "inverse_surface" to 0xFFEBF2FB, "inverse_on_surface" to 0xFF142132,
            "accent_indigo" to 0xFF7984F5, "accent_teal" to 0xFF1ABC9C, "accent_pink" to 0xFFEB459E,
            "code_bg" to 0xFF080E16, "code_text" to 0xFFE5EFFA,
            "syntax_keyword" to 0xFFA6BEFF, "syntax_type" to 0xFF8BD5C7, "syntax_string" to 0xFF96DDB4, "syntax_number" to 0xFFFFB577,
            "syntax_comment" to 0xFF91A0B0, "syntax_function" to 0xFFFFCF91, "syntax_annotation" to 0xFFCCB2FF,
            "syntax_punctuation" to 0xFFD1DBE6, "syntax_tag" to 0xFFFFACA6, "syntax_attribute" to 0xFFFFB471
        )
        m["terminal_bg"] = 0xFF060B12
        m["terminal_fg"] = 0xFFE5EFFA
        m["terminal_cursor"] = 0xFFFFAA65
        m["editor_bg"] = 0xFF080E16
        m["editor_panel"] = 0xFF111D2B
        m["editor_muted"] = 0xFFA7BBCE
        m["editor_line"] = 0xFF261E1A
        m["editor_selection"] = 0xFF394A5F
        ThemeTokens.derive(m, m.keys.toSet(), true)
        return AppTheme(
            id = DARK_DEFAULT, name = L.theme.appTheme.discord, dark = true,
            about = L.theme.appTheme.discordsDarkLookDeepGreysA, colors = m
        )
    }

    val all: List<AppTheme> by lazy { listOf(antigemLight(), eclipse()) }

    fun default(dark: Boolean): AppTheme = if (dark) all[1] else all[0]
}
