package ai.antigem.data.agent

import ai.antigem.data.agent.claude.ClaudeChatBackend
import ai.antigem.data.agent.claude.ClaudeControlRequest
import ai.antigem.data.agent.claude.ClaudeControlRequestBody
import ai.antigem.data.agent.claude.ClaudeJson
import ai.antigem.data.agent.codex.CodexChatBackend
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Regression tests for reasoning effort & thinking controls across Codex and Claude Code. */
class ReasoningEffortTest {

    // ---- Codex (issue #291)

    @Test
    fun codexCollaborationModePreservesChosenEffort() {
        val obj = CodexChatBackend.buildCollaborationMode("@custom/gpt-6.2-sol", "medium", planMode = false)
        assertEquals(JsonPrimitive("default"), obj["mode"])
        val settings = obj["settings"]!!.jsonObject
        assertEquals(JsonPrimitive("@custom/gpt-6.2-sol"), settings["model"])
        assertEquals(JsonPrimitive("medium"), settings["reasoning_effort"])
        assertEquals(JsonNull, settings["developer_instructions"])
    }

    @Test
    fun codexCollaborationModeUsesJsonNullWhenEffortBlankAndRespectsPlanMode() {
        val obj = CodexChatBackend.buildCollaborationMode("gpt-5.4", "", planMode = true)
        assertEquals(JsonPrimitive("plan"), obj["mode"])
        val settings = obj["settings"]!!.jsonObject
        assertEquals(JsonNull, settings["reasoning_effort"])
    }

    @Test
    fun codexTitleEffortPicksLowestSupportedForCustomModels() {
        assertEquals("low", CodexChatBackend.pickTitleEffort("gpt-5.6-luna", emptyList()))
        assertEquals("low", CodexChatBackend.pickTitleEffort("@p/gpt-6.2-sol", listOf("low", "medium", "high", "xhigh", "max")))
        assertEquals("none", CodexChatBackend.pickTitleEffort("@p/gpt-6", listOf("none", "minimal", "low", "high")))
        assertEquals("minimal", CodexChatBackend.pickTitleEffort("@p/gpt-6", listOf("minimal", "high")))
        assertEquals("high", CodexChatBackend.pickTitleEffort("@p/gpt-6", listOf("high", "xhigh")))
        assertNull(CodexChatBackend.pickTitleEffort("@p/no-think", emptyList()))
    }

    // ---- Claude Code

    @Test
    fun claudeThinkingControlSerializesExplicitNullToResetCustomProvider() {
        val offJson = ClaudeJson.encodeToString(ClaudeControlRequest("r1", ClaudeChatBackend.thinkingControlBody(enabled = false, budget = 0)))
        assertTrue(offJson, offJson.contains(""""max_thinking_tokens":0"""))
        assertFalse(offJson, offJson.contains("thinking_display"))

        val onBudgetJson = ClaudeJson.encodeToString(ClaudeControlRequest("r2", ClaudeChatBackend.thinkingControlBody(enabled = true, budget = 31999)))
        assertTrue(onBudgetJson, onBudgetJson.contains(""""max_thinking_tokens":31999"""))
        assertTrue(onBudgetJson, onBudgetJson.contains(""""thinking_display":"summarized""""))

        // budget == 0 (custom provider default): MUST emit explicit null so Claude CLI clears a prior 0 override
        val onDefaultJson = ClaudeJson.encodeToString(ClaudeControlRequest("r3", ClaudeChatBackend.thinkingControlBody(enabled = true, budget = 0)))
        assertTrue(onDefaultJson, onDefaultJson.contains(""""max_thinking_tokens":null"""))
        assertFalse(onDefaultJson, onDefaultJson.contains("thinking_display"))

        // unrelated control requests still omit max_thinking_tokens (explicitNulls = false)
        val setModelJson = ClaudeJson.encodeToString(ClaudeControlRequest("r4", ClaudeControlRequestBody(subtype = "set_model", model = "sonnet")))
        assertFalse(setModelJson, setModelJson.contains("max_thinking_tokens"))
    }
}
