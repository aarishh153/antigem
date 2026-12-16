package ai.antigem.ui.onboarding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SetupFlowTest {
    @Test fun oldQuizResumesAtSummary() {
        assertEquals(SetupStep.DONE, savedSetupStep("SAFETY"))
        assertEquals(4, SetupStep.entries.maxOf { it.number })
        assertEquals(SetupStep.LOOK, SetupStep.entries[SetupStep.DONE.ordinal - 1])
    }

    @Test fun otherSetupPositionsStillRestore() {
        for (step in SetupStep.entries) assertEquals(step, savedSetupStep(step.name))
        assertEquals(SetupStep.WELCOME, savedSetupStep(null))
        assertEquals(SetupStep.WELCOME, savedSetupStep("unknown"))
    }

    @Test fun downloadReflectsTransferredBytes() {
        assertEquals(0f, transferFraction(0L, 400_000_000L)!!, 0f)
        assertEquals(0.5f, transferFraction(2_500_000_000L, 5_000_000_000L)!!, 0f)
        assertEquals(1f, transferFraction(125L, 100L)!!, 0f)
        assertNull(transferFraction(10L, 0L))
    }
}
