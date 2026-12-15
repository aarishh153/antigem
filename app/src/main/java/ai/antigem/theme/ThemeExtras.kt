package ai.antigem.theme

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/**
 * Shared typography and surface background helpers for app screens.
 */
object ThemeExtras {
    @Suppress("UNUSED_PARAMETER")
    fun typographyFor(themeId: String): androidx.compose.material3.Typography = ai.antigem.theme.Typography
}

fun hasThemeWallpaper(): Boolean = false

@Composable
fun chatPartBackground(): Color = MaterialTheme.colorScheme.background

fun Modifier.themeWallpaper(): Modifier = this

fun Modifier.themeWallpaperPreview(): Modifier = this

fun Modifier.terminalWallpaper(base: Color): Modifier = this.background(base)

@Composable
@Suppress("UNUSED_PARAMETER")
fun Modifier.pageWallpaper(dense: Boolean = false): Modifier = this
