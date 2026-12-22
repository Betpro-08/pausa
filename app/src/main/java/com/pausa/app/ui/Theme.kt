package com.pausa.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

data class PausaColors(
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val line: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val onAccent: Color,
    val warn: Color,
    val danger: Color,
    val dark: Boolean,
)

val DarkPalette = PausaColors(
    bg = Color(0xFF0D0E11), surface = Color(0xFF16181D), surface2 = Color(0xFF1E2128),
    line = Color(0xFF2A2E36), text = Color(0xFFECEDEF), muted = Color(0xFF8A8F98),
    accent = Color(0xFF9BE7C4), onAccent = Color(0xFF0D0E11),
    warn = Color(0xFFF2C46D), danger = Color(0xFFF08A7E), dark = true,
)

val LightPalette = PausaColors(
    bg = Color(0xFFF6F6F3), surface = Color(0xFFFFFFFF), surface2 = Color(0xFFEFEFEA),
    line = Color(0xFFE2E2DC), text = Color(0xFF15171B), muted = Color(0xFF5E636B),
    accent = Color(0xFF14764F), onAccent = Color(0xFFFFFFFF),
    warn = Color(0xFF8A5B00), danger = Color(0xFFBF3B2B), dark = false,
)

/** Rubik: esquinas redondeadas, como Loomy. La misma letra que dinamic island. */
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
val Rubik = androidx.compose.ui.text.font.FontFamily(listOf(400, 500, 600, 700).map { w ->
    androidx.compose.ui.text.font.Font(com.pausa.app.R.font.rubik_vf, FontWeight(w),
        variationSettings = androidx.compose.ui.text.font.FontVariation.Settings(androidx.compose.ui.text.font.FontVariation.weight(w)))
})

val LocalPalette = staticCompositionLocalOf { DarkPalette }

object P {
    val c: PausaColors @Composable get() = LocalPalette.current
}

@Composable
fun PausaTheme(theme: String, content: @Composable () -> Unit) {
    val dark = when (theme) {
        "light" -> false
        "system" -> isSystemInDarkTheme()
        else -> true
    }
    val p = if (dark) DarkPalette else LightPalette
    val scheme = if (dark) darkColorScheme(
        primary = p.accent, onPrimary = p.onAccent, background = p.bg, onBackground = p.text,
        surface = p.surface, onSurface = p.text, surfaceVariant = p.surface2, onSurfaceVariant = p.muted,
        outline = p.muted, secondaryContainer = p.surface2, onSecondaryContainer = p.text,
        surfaceContainer = p.surface, surfaceContainerHigh = p.surface2, surfaceContainerHighest = p.surface2,
        error = p.danger,
    ) else lightColorScheme(
        primary = p.accent, onPrimary = p.onAccent, background = p.bg, onBackground = p.text,
        surface = p.surface, onSurface = p.text, surfaceVariant = p.surface2, onSurfaceVariant = p.muted,
        outline = p.muted, secondaryContainer = p.surface2, onSecondaryContainer = p.text,
        surfaceContainer = p.surface, surfaceContainerHigh = p.surface2, surfaceContainerHighest = p.surface2,
        error = p.danger,
    )
    val base = Typography()
    val type = Typography(
        bodySmall = base.bodySmall.copy(fontFamily = Rubik), labelLarge = base.labelLarge.copy(fontFamily = Rubik), labelSmall = base.labelSmall.copy(fontFamily = Rubik),
        headlineSmall = base.headlineSmall.copy(fontFamily = Rubik), titleSmall = base.titleSmall.copy(fontFamily = Rubik),
        displayLarge = TextStyle(fontFamily = Rubik, fontSize = 44.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp),
        headlineMedium = TextStyle(fontFamily = Rubik, fontSize = 30.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
        titleLarge = TextStyle(fontFamily = Rubik, fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
        titleMedium = TextStyle(fontFamily = Rubik, fontSize = 16.sp, fontWeight = FontWeight.Medium),
        bodyLarge = TextStyle(fontFamily = Rubik, fontSize = 15.sp),
        bodyMedium = TextStyle(fontFamily = Rubik, fontSize = 14.sp),
        labelMedium = TextStyle(fontFamily = Rubik, fontSize = 13.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.sp),
    )
    CompositionLocalProvider(LocalPalette provides p) {
        MaterialTheme(colorScheme = scheme, typography = type, content = content)
    }
}

@Composable
fun ratioColor(r: Float): Color = when {
    r >= 1f -> P.c.danger
    r >= 0.8f -> P.c.warn
    else -> P.c.accent
}
