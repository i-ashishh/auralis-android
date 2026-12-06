package com.auralis.offlineplayer.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.auralis.offlineplayer.core.model.AccentPalette
import com.auralis.offlineplayer.core.model.ThemeMode

@Immutable
data class AuralisGlassTokens(
    val canvas: Color,
    val surfaceFill: Color,
    val elevatedFill: Color,
    val borderStroke: Color,
    val accent: Color,
    val secondaryAccent: Color,
    val positive: Color,
    val warning: Color,
    val error: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val reducedMotion: Boolean,
    val lowPerfGlass: Boolean,
)

val LocalGlassTokens = staticCompositionLocalOf {
    AuralisGlassTokens(
        canvas = Color(0xFF090D12),
        surfaceFill = Color(0xCC131B24),
        elevatedFill = Color(0xE01A2532),
        borderStroke = Color(0x2E9ED8E6),
        accent = Color(0xFF64D2D8),
        secondaryAccent = Color(0xFF9AC5E8),
        positive = Color(0xFF63C78A),
        warning = Color(0xFFE5B567),
        error = Color(0xFFE57373),
        textPrimary = Color(0xFFF1F5F8),
        textSecondary = Color(0xFFB3C0CC),
        textTertiary = Color(0xFF7D8C9A),
        reducedMotion = false,
        lowPerfGlass = false,
    )
}

private val AuralisTypography = Typography(
    headlineMedium = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.2.sp),
)

@Composable
fun AuralisTheme(
    themeMode: ThemeMode,
    accentPalette: AccentPalette,
    reducedMotion: Boolean,
    lowPerfGlass: Boolean,
    content: @Composable () -> Unit,
) {
    val accent = when (accentPalette) {
        AccentPalette.SEA_GLASS -> Color(0xFF64D2D8)
        AccentPalette.ICE_BLUE -> Color(0xFF8EC5EE)
        AccentPalette.SAGE_MIST -> Color(0xFF86CBB4)
    }

    val tokens = when (themeMode) {
        ThemeMode.LIGHT -> AuralisGlassTokens(
            canvas = Color(0xFFF2F6F8),
            surfaceFill = if (lowPerfGlass) Color(0xFFFFFFFF) else Color(0xD9FFFFFF),
            elevatedFill = Color(0xF2E7EFF3),
            borderStroke = Color(0x291A2B38),
            accent = Color(0xFF0E7C86),
            secondaryAccent = Color(0xFF3E6C94),
            positive = Color(0xFF247A4B),
            warning = Color(0xFF9E6B14),
            error = Color(0xFFB3261E),
            textPrimary = Color(0xFF101922),
            textSecondary = Color(0xFF425464),
            textTertiary = Color(0xFF667888),
            reducedMotion = reducedMotion,
            lowPerfGlass = lowPerfGlass,
        )

        ThemeMode.AMOLED -> AuralisGlassTokens(
            canvas = Color(0xFF000000),
            surfaceFill = if (lowPerfGlass) Color(0xFF0E1318) else Color(0xCC0D1218),
            elevatedFill = Color(0xE6141C24),
            borderStroke = Color(0x299ED8E6),
            accent = accent,
            secondaryAccent = Color(0xFF9AC5E8),
            positive = Color(0xFF63C78A),
            warning = Color(0xFFE5B567),
            error = Color(0xFFE57373),
            textPrimary = Color(0xFFF4F7FA),
            textSecondary = Color(0xFFB2C0CC),
            textTertiary = Color(0xFF7B8A98),
            reducedMotion = reducedMotion,
            lowPerfGlass = lowPerfGlass,
        )

        ThemeMode.DARK -> AuralisGlassTokens(
            canvas = Color(0xFF090D12),
            surfaceFill = if (lowPerfGlass) Color(0xFF141D26) else Color(0xCC131B24),
            elevatedFill = Color(0xE01A2532),
            borderStroke = Color(0x2E9ED8E6),
            accent = accent,
            secondaryAccent = Color(0xFF9AC5E8),
            positive = Color(0xFF63C78A),
            warning = Color(0xFFE5B567),
            error = Color(0xFFE57373),
            textPrimary = Color(0xFFF1F5F8),
            textSecondary = Color(0xFFB3C0CC),
            textTertiary = Color(0xFF7D8C9A),
            reducedMotion = reducedMotion,
            lowPerfGlass = lowPerfGlass,
        )
    }

    val colorScheme = if (themeMode == ThemeMode.LIGHT) {
        lightColorScheme(
            primary = tokens.accent,
            secondary = tokens.secondaryAccent,
            background = tokens.canvas,
            surface = tokens.surfaceFill,
            onBackground = tokens.textPrimary,
            onSurface = tokens.textPrimary,
            error = tokens.error,
        )
    } else {
        darkColorScheme(
            primary = tokens.accent,
            secondary = tokens.secondaryAccent,
            background = tokens.canvas,
            surface = tokens.surfaceFill,
            onBackground = tokens.textPrimary,
            onSurface = tokens.textPrimary,
            error = tokens.error,
        )
    }

    CompositionLocalProvider(LocalGlassTokens provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AuralisTypography,
            content = content,
        )
    }
}
