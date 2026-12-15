package ai.antigem.ui.components

import ai.antigem.domain.model.AgentKind
import ai.antigem.i18n.L
import ai.antigem.theme.arqonGlass
import ai.antigem.ui.agents.AgentMark
import ai.antigem.ui.claude.ClaudeSettingsPage
import ai.antigem.ui.codex.CodexSettingsPage
import ai.antigem.ui.settings.SettingsSection
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Targets are existing settings pages. No connection or install happens on a shortcut tap. */
sealed interface ArqonTarget {
    data class Settings(val section: SettingsSection) : ArqonTarget
    data class Claude(val page: ClaudeSettingsPage) : ArqonTarget
    data class Codex(val page: CodexSettingsPage) : ArqonTarget
}

internal fun toolAgent(active: AgentKind, preferred: AgentKind, enabled: Set<AgentKind>): AgentKind? =
    active.takeIf { it in enabled } ?: preferred.takeIf { it in enabled }
    ?: AgentKind.entries.firstOrNull { it in enabled }

internal enum class AgentTool { SKILLS, MCP, PLUGINS }

internal fun AgentTool.target(agent: AgentKind): ArqonTarget = when (agent) {
    AgentKind.AGY -> ArqonTarget.Settings(when (this) {
        AgentTool.MCP -> SettingsSection.MCP
        AgentTool.SKILLS, AgentTool.PLUGINS -> SettingsSection.SKILLS_PLUGINS
    })
    AgentKind.CLAUDE -> ArqonTarget.Claude(when (this) {
        AgentTool.SKILLS -> ClaudeSettingsPage.SKILLS
        AgentTool.MCP -> ClaudeSettingsPage.MCP
        AgentTool.PLUGINS -> ClaudeSettingsPage.PLUGINS
    })
    AgentKind.CODEX -> ArqonTarget.Codex(when (this) {
        AgentTool.SKILLS -> CodexSettingsPage.SKILLS
        AgentTool.MCP -> CodexSettingsPage.MCP
        AgentTool.PLUGINS -> CodexSettingsPage.PLUGINS
    })
}

@Composable
internal fun ToolGroupHeading(label: String, agent: AgentKind? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (agent != null) AgentMark(agent, size = 24.dp)
        Text(label, Modifier.semantics { heading() }, fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun ToolRow(label: String, icon: ImageVector, detail: String? = null, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(role = Role.Button, onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(21.dp), tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            if (detail != null) Text(detail, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(18.dp))
    }
}

@Composable
internal fun AgentToolGroup(agent: AgentKind?, open: (ArqonTarget) -> Unit) {
    ToolGroupHeading(agent?.displayLabel() ?: L.settings.developer.tools, agent)
    Column(Modifier.fillMaxWidth().arqonGlass(RoundedCornerShape(19.dp))) {
        if (agent != null) {
            val combined = agent == AgentKind.AGY
            ToolRow(if (combined) L.settings.dialog.skillsPlugins else L.common.skills, Icons.Outlined.AutoAwesome) {
                open(AgentTool.SKILLS.target(agent))
            }
            ToolRow(L.common.mcpServers, Icons.Outlined.Hub) { open(AgentTool.MCP.target(agent)) }
            if (!combined) ToolRow(L.common.plugins, Icons.Outlined.Extension) { open(AgentTool.PLUGINS.target(agent)) }
        }
        ToolRow(L.settings.dialog.slashCommands, Icons.Outlined.Bolt) {
            open(ArqonTarget.Settings(SettingsSection.SLASH_COMMANDS))
        }
    }
}
