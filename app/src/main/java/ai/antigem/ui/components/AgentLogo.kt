package ai.antigem.ui.components

import ai.antigem.R
import ai.antigem.domain.model.AgentKind
import androidx.compose.foundation.Image
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource

/**
 * Artwork that identifies an agent.
 *
 * - [Antigravity press icon](https://antigravity.google/press/)
 * - [Claude Code site icon](https://claude.com/icon.svg)
 * - `codex-app-ga-logo` from [OpenAI's VS Code extension](https://marketplace.visualstudio.com/items?itemName=openai.chatgpt)
 */
@Composable
internal fun AgentLogo(
    agent: AgentKind,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") background: Color = MaterialTheme.colorScheme.surface,
    contentDescription: String? = null
) {
    val logo = when (agent) {
        AgentKind.AGY -> R.drawable.agent_logo_antigravity
        AgentKind.CLAUDE -> R.drawable.agent_logo_claude_code
        AgentKind.CODEX -> R.drawable.agent_logo_codex
    }
    Image(painterResource(logo), contentDescription, modifier = modifier)
}
