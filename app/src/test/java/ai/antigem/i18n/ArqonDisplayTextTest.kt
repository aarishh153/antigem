package ai.antigem.i18n

import ai.antigem.data.changelog.Changelog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ArqonDisplayTextTest {
    @Test fun releaseNotesAndTranslationsUseOpenArqon() {
        assertEquals("Fixed crashes when Open Arqon ran out of memory.",
            arqonDisplayText("Fixed crashes when AntiGem ran out of memory."))
        assertEquals("Open Arqon's files in Downloads/Open Arqon/Exports",
            arqonDisplayText("AntiGem's files in Downloads/AntiGem/Exports"))
        assertFalse(Changelog.versions.flatMap { it.lines }.any { it.text.contains("when AntiGem ran") })
    }

    @Test fun technicalNamesAndLinksKeepWorking() {
        val raw = "AntiGem.storage https://github.com/aarishh153/antigem {filename}"
        assertEquals(raw, arqonDisplayText(raw))
    }
}
