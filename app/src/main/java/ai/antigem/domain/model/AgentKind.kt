package ai.antigem.domain.model

/** Which coding agent owns a conversation. Fixed when the conversation is created. */
enum class AgentKind {
    AGY,
    CLAUDE,
    CODEX;

    fun displayLabel(): String = when (this) {
        AGY -> "Antigravity"
        CLAUDE -> "Claude Code"
        CODEX -> "Codex"
    }
}
