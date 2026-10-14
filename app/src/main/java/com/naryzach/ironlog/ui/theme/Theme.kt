package com.naryzach.ironlog.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import com.naryzach.ironlog.data.settings.AppSettings
import com.naryzach.ironlog.data.settings.BackgroundStyle
import com.naryzach.ironlog.data.settings.ColorSlot
import com.naryzach.ironlog.data.settings.ThemeMode

/** Everything the user can change about how the app looks. */
data class Appearance(
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val background: BackgroundStyle = BackgroundStyle.CLEAN,
    val accent: Color = Color(ColorSlot.ACCENT.default),
    val secondary: Color = Color(ColorSlot.SECONDARY.default),
    val muscleMain: Color = Color(ColorSlot.MUSCLE_PRIMARY.default),
    val muscleAssist: Color = Color(ColorSlot.MUSCLE_SECONDARY.default),
)

fun AppSettings.appearance() = Appearance(
    mode = theme,
    background = background,
    accent = Color(color(ColorSlot.ACCENT)),
    secondary = Color(color(ColorSlot.SECONDARY)),
    muscleMain = Color(color(ColorSlot.MUSCLE_PRIMARY)),
    muscleAssist = Color(color(ColorSlot.MUSCLE_SECONDARY)),
)

/** Colours that aren't part of the Material scheme: muscle highlights and the body chart. */
data class ExtraColors(
    val muscleHot: Color,
    val muscleWarm: Color,
    val muscleIdle: Color,
    val body: Color,
    val bodyOutline: Color,
    val success: Color,
)

val LocalExtraColors = staticCompositionLocalOf {
    ExtraColors(Color(0xFFE5484D), Color(0xFFF5A524), Color(0xFFD6C9BE), Color(0xFFE9DFD6), Color(0xFF3B2F2F), Color(0xFF2E9E5B))
}

/** True for the Clean style: hairline-outlined, less rounded cards. */
val LocalCleanStyle = staticCompositionLocalOf { false }

val MaterialTheme.extra: ExtraColors
    @Composable get() = LocalExtraColors.current

// ---- colour maths --------------------------------------------------------------------------

private class Tones(val main: Color, val onMain: Color, val container: Color, val onContainer: Color)

private fun hslOf(c: Color): FloatArray = FloatArray(3).also { ColorUtils.colorToHSL(c.toArgb(), it) }
private fun fromHsl(h: Float, s: Float, l: Float) = Color(ColorUtils.HSLToColor(floatArrayOf(h, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))))

/** Builds a readable main / container pair from any seed colour, for light or dark surfaces. */
private fun tones(seed: Color, dark: Boolean): Tones {
    val hsl = hslOf(seed)
    val h = hsl[0]
    val s = hsl[1].coerceIn(0.25f, 0.95f)
    return if (!dark) {
        var l = hsl[2].coerceIn(0.28f, 0.50f)
        var main = fromHsl(h, s, l)
        // keep white text on it legible
        while (ColorUtils.calculateContrast(Color.White.toArgb(), main.toArgb()) < 4.5 && l > 0.12f) { l -= 0.02f; main = fromHsl(h, s, l) }
        Tones(main, Color.White, fromHsl(h, s * 0.85f, 0.90f), fromHsl(h, s, 0.14f))
    } else {
        Tones(fromHsl(h, s, 0.76f), fromHsl(h, s, 0.12f), fromHsl(h, s * 0.8f, 0.26f), fromHsl(h, s * 0.7f, 0.90f))
    }
}

private fun lighten(c: Color, by: Float): Color { val hsl = hslOf(c); return fromHsl(hsl[0], hsl[1], hsl[2] + by) }

private class Surfaces(
    val bg: Long, val onBg: Long, val variant: Long, val onVariant: Long,
    val lowest: Long, val low: Long, val container: Long, val high: Long, val highest: Long,
    val outline: Long, val outlineVariant: Long,
    val body: Long, val bodyOutline: Long, val muscleIdle: Long,
)

private fun surfaces(dark: Boolean, style: BackgroundStyle): Surfaces = when {
    !dark && style == BackgroundStyle.CLEAN -> Surfaces(0xFFFFFFFF, 0xFF111827, 0xFFF3F4F6, 0xFF4B5563, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFF9FAFB, 0xFFF3F4F6, 0xFFECEEF1, 0xFF9CA3AF, 0xFFE5E7EB, 0xFFECEFF3, 0xFF111827, 0xFFD9DDE3)
    dark && style == BackgroundStyle.CLEAN -> Surfaces(0xFF0B0D10, 0xFFE5E7EB, 0xFF1F2329, 0xFF9CA3AF, 0xFF0B0D10, 0xFF111418, 0xFF15181D, 0xFF1C2025, 0xFF252A31, 0xFF6B7280, 0xFF262B33, 0xFF1F2329, 0xFFD1D5DB, 0xFF3A404A)
    !dark && style == BackgroundStyle.WARM -> Surfaces(0xFFFBF8F5, 0xFF1F1B18, 0xFFEFE5DD, 0xFF51453C, 0xFFFFFFFF, 0xFFF7F1EC, 0xFFF2EBE5, 0xFFECE4DD, 0xFFE6DDD5, 0xFF85746A, 0xFFD7C8BD, 0xFFEFE6DE, 0xFF3B2F2F, 0xFFD9CDC2)
    !dark && style == BackgroundStyle.NEUTRAL -> Surfaces(0xFFF9F9F9, 0xFF1B1B1B, 0xFFE7E7E7, 0xFF4A4A4A, 0xFFFFFFFF, 0xFFF3F3F3, 0xFFEEEEEE, 0xFFE8E8E8, 0xFFE2E2E2, 0xFF7A7A7A, 0xFFCFCFCF, 0xFFECECEC, 0xFF333333, 0xFFD6D6D6)
    !dark -> Surfaces(0xFFFFFFFF, 0xFF111111, 0xFFEDEDED, 0xFF4A4A4A, 0xFFFFFFFF, 0xFFF7F7F7, 0xFFF2F2F2, 0xFFECECEC, 0xFFE6E6E6, 0xFF767676, 0xFFD0D0D0, 0xFFEFEFEF, 0xFF222222, 0xFFD6D6D6)
    style == BackgroundStyle.WARM -> Surfaces(0xFF14110F, 0xFFEBE0DA, 0xFF51453C, 0xFFD7C8BD, 0xFF0F0C0A, 0xFF1C1816, 0xFF201B18, 0xFF2B2522, 0xFF36302C, 0xFFA08F84, 0xFF51453C, 0xFF332D29, 0xFFD9CDC2, 0xFF4A413A)
    style == BackgroundStyle.NEUTRAL -> Surfaces(0xFF121212, 0xFFE6E6E6, 0xFF3D3D3D, 0xFFCFCFCF, 0xFF0D0D0D, 0xFF1A1A1A, 0xFF1E1E1E, 0xFF282828, 0xFF333333, 0xFF9A9A9A, 0xFF444444, 0xFF2E2E2E, 0xFFCFCFCF, 0xFF454545)
    else -> Surfaces(0xFF000000, 0xFFE8E8E8, 0xFF2A2A2A, 0xFFCCCCCC, 0xFF000000, 0xFF0C0C0C, 0xFF121212, 0xFF1A1A1A, 0xFF242424, 0xFF8E8E8E, 0xFF333333, 0xFF1E1E1E, 0xFFCFCFCF, 0xFF3A3A3A)
}

private fun scheme(dark: Boolean, a: Appearance): ColorScheme {
    val p = tones(a.accent, dark)
    val s = tones(a.secondary, dark)
    val sf = surfaces(dark, a.background)
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = p.main, onPrimary = p.onMain, primaryContainer = p.container, onPrimaryContainer = p.onContainer,
        inversePrimary = tones(a.accent, !dark).main, surfaceTint = p.main,
        secondary = s.main, onSecondary = s.onMain, secondaryContainer = s.container, onSecondaryContainer = s.onContainer,
        tertiary = if (dark) Color(0xFFD6C961) else Color(0xFF6A5F00),
        tertiaryContainer = if (dark) Color(0xFF4F4700) else Color(0xFFF3E57A),
        onTertiaryContainer = if (dark) Color(0xFFF3E57A) else Color(0xFF211C00),
        background = Color(sf.bg), onBackground = Color(sf.onBg), surface = Color(sf.bg), onSurface = Color(sf.onBg),
        surfaceVariant = Color(sf.variant), onSurfaceVariant = Color(sf.onVariant),
        surfaceContainerLowest = Color(sf.lowest), surfaceContainerLow = Color(sf.low), surfaceContainer = Color(sf.container),
        surfaceContainerHigh = Color(sf.high), surfaceContainerHighest = Color(sf.highest),
        outline = Color(sf.outline), outlineVariant = Color(sf.outlineVariant),
        error = if (dark) Color(0xFFFFB4AB) else Color(0xFFBA1A1A),
    )
}

@Composable
fun IronLogTheme(appearance: Appearance = Appearance(), content: @Composable () -> Unit) {
    val dark = when (appearance.mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val sf = surfaces(dark, appearance.background)
    val extra = ExtraColors(
        muscleHot = if (dark) lighten(appearance.muscleMain, 0.08f) else appearance.muscleMain,
        muscleWarm = if (dark) lighten(appearance.muscleAssist, 0.08f) else appearance.muscleAssist,
        muscleIdle = Color(sf.muscleIdle), body = Color(sf.body), bodyOutline = Color(sf.bodyOutline),
        success = if (dark) Color(0xFF55C987) else Color(0xFF2E9E5B),
    )
    val clean = appearance.background == BackgroundStyle.CLEAN
    // Clean is tighter and squarer than the softer styles.
    val shapes = if (clean) Shapes(
        extraSmall = RoundedCornerShape(4.dp), small = RoundedCornerShape(8.dp), medium = RoundedCornerShape(10.dp),
        large = RoundedCornerShape(12.dp), extraLarge = RoundedCornerShape(16.dp),
    ) else Shapes()
    CompositionLocalProvider(LocalExtraColors provides extra, LocalCleanStyle provides clean) {
        MaterialTheme(colorScheme = scheme(dark, appearance), shapes = shapes, content = content)
    }
}
