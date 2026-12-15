package ai.antigem.data.audio

import ai.antigem.data.remote.PromptExpansion

/**
 * Extracts spoken/plain text from an agent reply (removing thinking blocks, tool-call markers, error cards,
 * HTML comments, and collapsed prompt expansions).
 */
object ReplyText {
    private val thought = Regex("<!--\\s*thought[^>]*-->[\\s\\S]*?(<!--\\s*/thought\\s*-->|$)")
    private val thoughtTag = Regex("<thought>[\\s\\S]*?</thought>", RegexOption.IGNORE_CASE)
    private val thinkingTag = Regex("<thinking>[\\s\\S]*?</thinking>", RegexOption.IGNORE_CASE)
    private val errorCard = Regex("<!--\\s*error[^>]*-->([\\s\\S]*?)<!--\\s*/error\\s*-->")
    private val comment = Regex("<!--[\\s\\S]*?-->")
    private val field = { name: String -> Regex("\"$name\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"") }
    private val userMessage = field("userMessage")
    private val title = field("title")

    data class Reply(
        val text: String,
        val error: String?
    )

    fun reply(raw: String?): Reply {
        if (raw.isNullOrBlank()) return Reply("", null)
        var s = PromptExpansion.collapse(raw)
        val errors = errorCard.findAll(s).mapNotNull { errorLine(it.groupValues[1]) }.toList()
        s = errorCard.replace(s, " ")
        s = thought.replace(s, " ")
        s = thoughtTag.replace(s, " ")
        s = thinkingTag.replace(s, " ")
        s = comment.replace(s, " ")
        s = s.replace(Regex("[ \\t]+\\n"), "\n").replace(Regex("\\n{3,}"), "\n\n").replace(Regex("[ \\t]{2,}"), " ").trim()
        return Reply(s, errors.lastOrNull())
    }

    fun report(raw: String?): String {
        val r = reply(raw)
        return when {
            r.error == null -> r.text
            r.text.isBlank() -> "Error: ${r.error}"
            else -> "${r.text}\n\nError: ${r.error}"
        }
    }

    private fun unescape(s: String) = s.replace("\\\"", "\"").replace("\\n", " ").replace("\\t", " ").replace("\\\\", "\\")

    private fun errorLine(json: String): String? {
        val msg = userMessage.find(json)?.groupValues?.get(1)?.let(::unescape)?.trim()
        val t = title.find(json)?.groupValues?.get(1)?.let(::unescape)?.trim()
        val line = listOfNotNull(t?.takeIf { it.isNotBlank() }, msg?.takeIf { it.isNotBlank() && it != t }).joinToString(": ")
        return line.ifBlank { json.trim().take(160).ifBlank { null } }?.take(300)
    }
}
