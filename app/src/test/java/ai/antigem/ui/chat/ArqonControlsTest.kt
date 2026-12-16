package ai.antigem.ui.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArqonControlsTest {
    @Test fun fiveToolsShareThePhoneWidthWithoutClipping() {
        val tools = intArrayOf(52, 66, 58, 55, 57)
        for (width in listOf(292, 332, 355, 384, 600)) {
            val cells = toolCellWidths(width, tools)
            assertEquals(width, cells.sum())
            assertTrue(cells.indices.all { cells[it] >= tools[it] })
            if (width >= 332) assertTrue(cells.max() - cells.min() <= 1)
        }
    }

    @Test fun longTranslationsScrollAndMissingToolsLeaveNoEmptySlots() {
        assertTrue(toolCellWidths(280, intArrayOf(90, 130, 88, 91, 122))
            .contentEquals(intArrayOf(90, 130, 88, 91, 122)))
        assertEquals(320, toolCellWidths(320, intArrayOf(78, 51)).sum())
        assertEquals(320, toolCellWidths(320, intArrayOf(65)).single())
        assertTrue(toolCellWidths(320, intArrayOf()).isEmpty())
    }

    @Test fun largePresetBorrowsOnlyAsMuchSpaceAsItNeeds() {
        val result = toolCellWidths(350, intArrayOf(94, 58, 50, 56, 56))
        assertTrue(result.contentEquals(intArrayOf(94, 64, 64, 64, 64)))
    }

    @Test fun contextMeterBoundsOnlyTheArcWhenTheSelectedModelIsSmaller() {
        assertEquals(0f, meterFill(0, 0), 0f)
        assertEquals(0f, meterFill(-1, 100), 0f)
        assertEquals(0.25f, meterFill(125, 500), 0.0001f)
        assertEquals(1f, meterFill(501, 500), 0f)
    }
}
