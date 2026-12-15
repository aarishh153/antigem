package ai.antigem.ui.components

import ai.antigem.domain.model.AgentKind
import ai.antigem.ui.claude.ClaudeSettingsPage
import ai.antigem.ui.codex.CodexSettingsPage
import ai.antigem.ui.settings.SettingsSection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ArqonToolsTest {
    @Test fun useTheChatOwnerUnlessDisabled() {
        val all = AgentKind.entries.toSet()
        assertEquals(AgentKind.CODEX, toolAgent(AgentKind.CODEX, AgentKind.CLAUDE, all))
        assertEquals(AgentKind.CLAUDE, toolAgent(AgentKind.CODEX, AgentKind.CLAUDE, all - AgentKind.CODEX))
        assertEquals(AgentKind.AGY, toolAgent(AgentKind.CODEX, AgentKind.CLAUDE, setOf(AgentKind.AGY)))
        assertNull(toolAgent(AgentKind.CODEX, AgentKind.CLAUDE, emptySet()))
    }

    @Test fun antigravityCombinesSkillsAndPluginsButHasItsOwnMcpPage() {
        val combined = ArqonTarget.Settings(SettingsSection.SKILLS_PLUGINS)
        assertEquals(combined, AgentTool.SKILLS.target(AgentKind.AGY))
        assertEquals(combined, AgentTool.PLUGINS.target(AgentKind.AGY))
        assertEquals(ArqonTarget.Settings(SettingsSection.MCP), AgentTool.MCP.target(AgentKind.AGY))
    }

    @Test fun claudeAndCodexOpenTheirOwnPages() {
        for (tool in AgentTool.entries) {
            assertEquals(ArqonTarget.Claude(ClaudeSettingsPage.valueOf(tool.name)), tool.target(AgentKind.CLAUDE))
            assertEquals(ArqonTarget.Codex(CodexSettingsPage.valueOf(tool.name)), tool.target(AgentKind.CODEX))
        }
    }
}
