package am.schoolwidget.app.ui

import android.graphics.BitmapFactory
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import am.schoolwidget.app.data.Settings
import java.io.File

object Palettes {
    val all = listOf(
        Color(0xFF5B6CFF) to Color(0xFF9B5CFF),
        Color(0xFF00897B) to Color(0xFF43C6AC),
        Color(0xFFE0457B) to Color(0xFFFF8A65),
        Color(0xFFEF6C00) to Color(0xFFFFB300),
        Color(0xFF1976D2) to Color(0xFF26C6DA),
        Color(0xFF2E7D32) to Color(0xFF9CCC65)
    )
    val subjects = listOf(
        0xFF5B6CFF, 0xFF9B5CFF, 0xFFE0457B, 0xFFE53935, 0xFFEF6C00, 0xFFF9A825,
        0xFF43A047, 0xFF00897B, 0xFF00ACC1, 0xFF1E88E5, 0xFF6D4C41, 0xFF546E7A
    )
}

@Composable
fun AppTheme(s: Settings, content: @Composable () -> Unit) {
    val dark = when (s.theme) { "light" -> false; "dark" -> true; else -> isSystemInDarkTheme() }
    val context = LocalContext.current
    val pair = Palettes.all[s.palette.coerceIn(0, Palettes.all.lastIndex)]
    var scheme = if (s.dynamicColor && Build.VERSION.SDK_INT >= 31) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else if (dark) {
        darkColorScheme(
            primary = pair.first, onPrimary = Color.White, secondary = pair.second,
            primaryContainer = pair.first.copy(alpha = 0.35f), onPrimaryContainer = Color.White,
            secondaryContainer = pair.first.copy(alpha = 0.3f), onSecondaryContainer = Color.White
        )
    } else {
        lightColorScheme(
            primary = pair.first, onPrimary = Color.White, secondary = pair.second,
            primaryContainer = pair.first.copy(alpha = 0.15f), onPrimaryContainer = Color(0xFF15172A),
            secondaryContainer = pair.first.copy(alpha = 0.18f), onSecondaryContainer = Color(0xFF15172A)
        )
    }
    if (dark && s.amoled) scheme = scheme.copy(
        background = Color.Black, surface = Color.Black,
        surfaceContainer = Color(0xFF0B0B0D), surfaceContainerLow = Color(0xFF08080A),
        surfaceContainerHigh = Color(0xFF111114), surfaceContainerHighest = Color(0xFF17171B)
    )
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale * s.textScale)) {
        MaterialTheme(colorScheme = scheme, shapes = Shapes(), content = content)
    }
}

/** background: 0 — сплошной, 1 — мягкий градиент, 2 — яркий градиент */
@Composable
fun Backdrop(s: Settings, content: @Composable () -> Unit) {
    val base = MaterialTheme.colorScheme.background
    val pair = Palettes.all[s.palette.coerceIn(0, Palettes.all.lastIndex)]
    val amoled = s.amoled && base == Color.Black
    val strength = if (amoled) 0f else when (s.background) { 1 -> 0.16f; 2 -> 0.34f; else -> 0f }
    val bitmap = remember(s.backgroundImage) {
        if (s.backgroundImage.isBlank() || !File(s.backgroundImage).exists()) null
        else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(s.backgroundImage, bounds)
            var sample = 1
            while (bounds.outHeight / sample > 1800 || bounds.outWidth / sample > 1800) sample *= 2
            BitmapFactory.decodeFile(s.backgroundImage, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
        }
    }
    Box(Modifier.fillMaxSize().background(base)) {
        if (bitmap != null) {
            Image(bitmap, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(base.copy(alpha = 0.72f)))
        } else if (strength > 0f) {
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        listOf(pair.first.copy(alpha = strength), pair.second.copy(alpha = strength / 3), Color.Transparent)
                    )
                )
            )
        }
        content()
    }
}
