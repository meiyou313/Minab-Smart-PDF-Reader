package com.minab.smartpdf.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.minab.smartpdf.R
import com.minab.smartpdf.domain.model.AccentPalette
import com.minab.smartpdf.domain.model.AppLanguage
import com.minab.smartpdf.domain.model.ThemeMode

val VazirmatnFamily = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_semibold, FontWeight.SemiBold),
    Font(R.font.vazirmatn_bold, FontWeight.Bold)
)

private fun primarySeed(palette: AccentPalette): Color = when (palette) {
    AccentPalette.INDIGO_SCHOLAR -> Color(0xFF4F46E5)
    AccentPalette.EMERALD_TEAL -> Color(0xFF0D9488)
    AccentPalette.AMBER_PAPER -> Color(0xFFB45309)
    AccentPalette.CRIMSON_INK -> Color(0xFFBE123C)
    AccentPalette.SLATE_MONO -> Color(0xFF334155)
}

private fun secondarySeed(palette: AccentPalette): Color = when (palette) {
    AccentPalette.INDIGO_SCHOLAR -> Color(0xFF6366F1)
    AccentPalette.EMERALD_TEAL -> Color(0xFF14B8A6)
    AccentPalette.AMBER_PAPER -> Color(0xFFD97706)
    AccentPalette.CRIMSON_INK -> Color(0xFFE11D48)
    AccentPalette.SLATE_MONO -> Color(0xFF64748B)
}

private fun buildLightScheme(palette: AccentPalette): ColorScheme {
    val p = primarySeed(palette)
    val s = secondarySeed(palette)
    return lightColorScheme(
        primary = p,
        onPrimary = Color.White,
        primaryContainer = p.copy(alpha = 0.14f),
        onPrimaryContainer = p,
        secondary = s,
        onSecondary = Color.White,
        secondaryContainer = s.copy(alpha = 0.14f),
        background = Color(0xFFF9FAFC),
        surface = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF3F5F9),
        surfaceContainer = Color(0xFFECEFF5),
        surfaceContainerHigh = Color(0xFFE4E8F0)
    )
}

private fun buildDarkScheme(palette: AccentPalette, amoled: Boolean): ColorScheme {
    val p = secondarySeed(palette)
    return darkColorScheme(
        primary = p,
        onPrimary = Color(0xFF0E1016),
        primaryContainer = p.copy(alpha = 0.22f),
        onPrimaryContainer = Color.White,
        secondary = p,
        background = if (amoled) Color(0xFF000000) else Color(0xFF111318),
        surface = if (amoled) Color(0xFF000000) else Color(0xFF151820),
        surfaceContainerLow = if (amoled) Color(0xFF0A0B0E) else Color(0xFF1B1F2A),
        surfaceContainer = if (amoled) Color(0xFF12141A) else Color(0xFF212633),
        surfaceContainerHigh = if (amoled) Color(0xFF1A1D24) else Color(0xFF2A3040)
    )
}

private fun buildSepiaScheme(): ColorScheme = lightColorScheme(
    primary = Color(0xFF8C5319),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE6D4BC),
    onPrimaryContainer = Color(0xFF4A2807),
    secondary = Color(0xFFA66A2E),
    background = Color(0xFFF6EFE2),
    surface = Color(0xFFF9F3E8),
    surfaceContainerLow = Color(0xFFF0E5D3),
    surfaceContainer = Color(0xFFE8DAC4),
    surfaceContainerHigh = Color(0xFFDFCEB4),
    onBackground = Color(0xFF2F261D),
    onSurface = Color(0xFF2F261D)
)

private fun scaledTypography(scale: Float): Typography {
    val s = scale.coerceIn(0.8f, 1.4f)
    return Typography(
        headlineMedium = TextStyle(fontFamily = VazirmatnFamily, fontWeight = FontWeight.Bold, fontSize = (24 * s).sp, lineHeight = (32 * s).sp),
        headlineSmall = TextStyle(fontFamily = VazirmatnFamily, fontWeight = FontWeight.SemiBold, fontSize = (20 * s).sp, lineHeight = (28 * s).sp),
        titleLarge = TextStyle(fontFamily = VazirmatnFamily, fontWeight = FontWeight.SemiBold, fontSize = (18 * s).sp, lineHeight = (26 * s).sp),
        titleMedium = TextStyle(fontFamily = VazirmatnFamily, fontWeight = FontWeight.Medium, fontSize = (16 * s).sp, lineHeight = (24 * s).sp),
        bodyLarge = TextStyle(fontFamily = VazirmatnFamily, fontWeight = FontWeight.Normal, fontSize = (15 * s).sp, lineHeight = (24 * s).sp),
        bodyMedium = TextStyle(fontFamily = VazirmatnFamily, fontWeight = FontWeight.Normal, fontSize = (14 * s).sp, lineHeight = (21 * s).sp),
        bodySmall = TextStyle(fontFamily = VazirmatnFamily, fontWeight = FontWeight.Normal, fontSize = (12 * s).sp, lineHeight = (18 * s).sp),
        labelLarge = TextStyle(fontFamily = VazirmatnFamily, fontWeight = FontWeight.Medium, fontSize = (13 * s).sp, lineHeight = (18 * s).sp),
        labelMedium = TextStyle(fontFamily = VazirmatnFamily, fontWeight = FontWeight.Medium, fontSize = (11 * s).sp, lineHeight = (16 * s).sp)
    )
}

@Composable
fun MinabTheme(
    themeMode: ThemeMode,
    useDynamicColor: Boolean,
    accentPalette: AccentPalette,
    fontScale: Float,
    appLanguage: AppLanguage,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()

    val colorScheme = when (themeMode) {
        ThemeMode.SEPIA -> buildSepiaScheme()
        ThemeMode.AMOLED -> buildDarkScheme(accentPalette, amoled = true)
        ThemeMode.LIGHT -> if (useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            dynamicLightColorScheme(context)
        } else buildLightScheme(accentPalette)
        ThemeMode.DARK -> if (useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            dynamicDarkColorScheme(context)
        } else buildDarkScheme(accentPalette, amoled = false)
        ThemeMode.SYSTEM -> if (systemDark) {
            if (useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                dynamicDarkColorScheme(context)
            } else buildDarkScheme(accentPalette, amoled = false)
        } else {
            if (useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                dynamicLightColorScheme(context)
            } else buildLightScheme(accentPalette)
        }
    }

    val layoutDir = if (appLanguage.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = scaledTypography(fontScale),
            content = content
        )
    }
}

fun ThemeMode.toRendererToken(isSystemDark: Boolean): String = when (this) {
    ThemeMode.SYSTEM -> if (isSystemDark) "DARK" else "LIGHT"
    ThemeMode.LIGHT -> "LIGHT"
    ThemeMode.DARK -> "DARK"
    ThemeMode.AMOLED -> "AMOLED"
    ThemeMode.SEPIA -> "SEPIA"
}
