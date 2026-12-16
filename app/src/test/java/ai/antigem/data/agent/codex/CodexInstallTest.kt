package ai.antigem.data.agent.codex

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CodexInstallTest {
    @Test
    fun usesOfflineFlowOnlyWhenAdvertisedByTheBridge() {
        assertTrue(CodexJson.decodeFromString<CodexStatus>("""{"offline_install":true}""").offline_install)
        assertFalse(CodexJson.decodeFromString<CodexStatus>("""{"termux_package":true}""").offline_install)
    }

    @Test
    fun resumesAtCurrentStepAndNeverShowsProgressAfterFailure() {
        val job = CodexCliJob(kind = "install", running = true)
        assertEquals(1, job.offlineStep)
        val extract = job.copy(log = "Extracting Codex, code-mode host and OpenSSL…")
        assertEquals(2, extract.offlineStep)
        val check = extract.copy(log = extract.log + "\nChecking Codex version and app-server…\ncodex-cli 0.177.4")
        assertEquals(3, check.offlineStep)
        assertEquals(0, check.copy(running = false, exit_code = 1).offlineStep)
        assertEquals(0, check.copy(kind = "update").offlineStep)
    }
}
