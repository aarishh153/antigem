package ai.antigem.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertTrue
import org.junit.Test

class ArqonThemeTest {
    @Test fun foregroundsRemainReadableInBothModes() {
        for (theme in BuiltInThemes.all) {
            fun token(key: String) = Color(theme.colors.getValue(key).toInt())
            for ((text, surface) in listOf(
                "on_primary" to "primary", "on_primary_container" to "primary_container",
                "on_surface" to "surface", "on_background" to "background",
                "primary" to "card", "text_secondary" to "card", "code_text" to "code_bg",
                "editor_muted" to "editor_panel", "editor_text" to "editor_bg",
                "on_surface" to "user_bubble", "on_surface_variant" to "surface_variant"
            )) {
                val ratio = ThemeTokens.contrast(token(text), token(surface))
                assertTrue("${theme.id} $text on $surface has contrast $ratio", ratio >= 4.5f)
            }
        }
    }
}
