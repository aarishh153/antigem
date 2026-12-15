package ai.antigem.theme

import ai.antigem.R
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

/** Glass is two static gradients. Avoid capturing the scrolling content or blurring each frame. */
@Composable
fun Modifier.arqonGlass(shape: Shape = RoundedCornerShape(20.dp), raised: Boolean = false): Modifier {
    val dark = isAppInDarkTheme()
    val fill = remember(dark, raised) {
        Brush.linearGradient(when {
            !dark -> listOf(Color.White, Color(0xFFF0F4F9), Color(0xFFE4ECF5))
            raised -> listOf(Color(0xFF314050), Color(0xFF1F2C3B), Color(0xFF101B28))
            else -> listOf(Color(0xFF1D2A38), Color(0xFF111C28), Color(0xFF0A111B))
        })
    }
    val rim = remember(dark) {
        Brush.verticalGradient(if (dark) listOf(Color(0x885F768B), Color(0x353E5268), Color(0x624C6277))
            else listOf(Color.White, Color(0x4D8295A8), Color(0x668295A8)))
    }
    return clip(shape).background(fill).border(1.dp, rim, shape)
}

@Composable
fun Modifier.arqonSky(): Modifier {
    val base = MaterialTheme.colorScheme.background
    val start = if (isAppInDarkTheme()) Color(0xFF172330) else Color(0xFFE1EBF6)
    return background(remember(base, start) { Brush.verticalGradient(0f to start, .54f to base, 1f to base) })
}

@Composable
fun Modifier.arqonAction(shape: Shape): Modifier {
    val dark = isAppInDarkTheme()
    return background(remember(dark) {
        Brush.linearGradient(if (dark) listOf(Color(0xFFFFC38F), Color(0xFFFF984A))
            else listOf(Color(0xFFB64800), Color(0xFF8D3100)))
    }, shape)
}

@Composable
fun ArqonBrand(modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Image(painterResource(R.drawable.arqon_mark), null, Modifier.size(26.dp))
        Text(stringResource(R.string.app_name), fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic,
            fontSize = 18.sp, letterSpacing = (-0.6).sp, color = MaterialTheme.colorScheme.onBackground, maxLines = 1)
    }
}

@Composable
fun ArqonTitle(text: String, modifier: Modifier = Modifier, size: Int = 34, center: Boolean = true) {
    val accent = MaterialTheme.colorScheme.primary
    val title = remember(text, accent, center) {
        val split = if (text == "Build on your phone.") text.indexOf(" your") else text.lastIndexOf(' ')
        buildAnnotatedString {
            if (split <= 0) append(text) else {
                append(text.substring(0, split))
                append(if (center && text.length < 26) "\n" else " ")
                withStyle(SpanStyle(fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic,
                    fontWeight = FontWeight.Normal, color = accent)) { append(text.substring(split + 1)) }
            }
        }
    }
    Text(title, modifier.semantics { heading() }, color = MaterialTheme.colorScheme.onBackground,
        fontSize = size.sp, lineHeight = (size + 5).sp, letterSpacing = (-0.9).sp,
        fontWeight = FontWeight.Bold, textAlign = if (center) TextAlign.Center else TextAlign.Start)
}

/** Only the illustrations from the brief, with no baked-in controls or device chrome. */
@Composable
fun ArqonArt(id: Int, modifier: Modifier, panorama: Boolean = false) {
    val base = MaterialTheme.colorScheme.background
    val dark = isAppInDarkTheme()
    val edge = remember(base, dark) {
        Brush.verticalGradient(0f to (if (dark) Color(0xFF101A26) else base),
            .08f to Color.Transparent, .82f to Color.Transparent, 1f to base)
    }
    Box(if (dark) modifier else modifier.clip(RoundedCornerShape(24.dp))) {
        AsyncImage(model = id, contentDescription = null, modifier = Modifier.fillMaxSize(),
            contentScale = if (panorama) ContentScale.FillWidth else ContentScale.Fit)
        if (panorama) Box(Modifier.matchParentSize().background(edge))
    }
}

@Composable
fun Eclipse(modifier: Modifier = Modifier) {
    ArqonArt(R.drawable.arqon_eclipse, modifier.widthIn(max = 510.dp).fillMaxWidth().aspectRatio(1170f / 1420f), true)
}
