package ai.antigem.ui.settings.search

import ai.antigem.AppViewMode
import ai.antigem.domain.model.AgentKind
import ai.antigem.ui.settings.SettingsSection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeatureScopeTest {
    @Test fun onlySupportedAgentsAreAvailable() {
        assertEquals(
            mapOf("AGY" to "Antigravity", "CLAUDE" to "Claude Code", "CODEX" to "Codex"),
            AgentKind.entries.associate { it.name to it.displayLabel() }
        )
    }

    @Test fun removedPagesAreAbsentAndDiagnosticsRemain() {
        val removed = setOf("THEMES", "PETS", "PET_EDIT", "PET_STORE", "HOME_SCREEN", "JARVIS",
            "NETWORK_INTERCEPTOR", "DONATE", "OPENCODE", "DSH", "LOCAL")
        val pages = SettingsSection.entries.map { it.name }
        assertTrue(pages.containsAll(listOf("APPEARANCE", "DIAGNOSTICS", "ANTIGRAVITY", "CLAUDE", "CODEX")))
        assertFalse(pages.any { page -> removed.any { page == it || page.startsWith(it + "_") } })
        assertFalse(AppViewMode.entries.any { it.name == "NETWORK" })
    }

    @Test fun liveSettingsRemainSearchableWithoutTheVoiceAssistant() {
        val rows = GeneratedSettingsIndex.DATA.lines()
        assertEquals(GeneratedSettingsIndex.COUNT, rows.size)
        val keys = rows.map { it.split('\t')[3] }.filter { it.isNotEmpty() }
        assertTrue(keys.containsAll(listOf("theme_mode", "app_language", "chat_font_scale",
            "group_agent_steps", "group_steps_min", "show_message_stats", "vibrate_when_chat_done")))
        val themeRow = rows.indexOfFirst { it.endsWith("\ttheme_mode") }
        assertEquals(SettingsSection.APPEARANCE, GeneratedSettingsIndex.section(themeRow))
    }
}
