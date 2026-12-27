package com.myreeldiary.app.ui.theme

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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.myreeldiary.app.data.AppThemeMode

@Immutable
data class ReelColors(
    val bgTop: Color,
    val bgBottom: Color,
    val cardTop: Color,
    val cardBottom: Color,
    val surface: Color,
    val border: Color,
    val brass: Color,
    val brassLight: Color,
    val brassDark: Color,
    val textPrimary: Color,
    val textDim: Color,
    val inkOnBrass: Color,
    val velvetRed: Color,
    val velvetRedBorder: Color,
    val velvetText: Color,
    val cinemaGreen: Color,
    val danger: Color,
    val imdbGold: Color,
    val isLight: Boolean
)

val LeatherColors = ReelColors(
    bgTop = Color(0xFF1C1208),
    bgBottom = Color(0xFF140D06),
    cardTop = Color(0xFF2A1A0F),
    cardBottom = Color(0xFF1C1208),
    surface = Color(0xFF3D2617),
    border = Color(0xFF5C3A24),
    brass = Color(0xFFC9A227),
    brassLight = Color(0xFFE8C84A),
    brassDark = Color(0xFF8B6914),
    textPrimary = Color(0xFFF5E6D3),
    textDim = Color(0xFFB8A894),
    inkOnBrass = Color(0xFF1C1208),
    velvetRed = Color(0xFF8B2635),
    velvetRedBorder = Color(0xFFA03040),
    velvetText = Color(0xFFF5D5D8),
    cinemaGreen = Color(0xFF4A7C59),
    danger = Color(0xFFA04040),
    imdbGold = Color(0xFFF5C518),
    isLight = false
)

val OledColors = LeatherColors.copy(
    bgTop = Color(0xFF000000),
    bgBottom = Color(0xFF000000),
    cardTop = Color(0xFF12100E),
    cardBottom = Color(0xFF090807),
    surface = Color(0xFF1E1A16),
    border = Color(0xFF3D2D1E)
)

val IndigoColors = LeatherColors.copy(
    bgTop = Color(0xFF121124),
    bgBottom = Color(0xFF0B0A18),
    cardTop = Color(0xFF1E1C36),
    cardBottom = Color(0xFF141326),
    surface = Color(0xFF292647),
    border = Color(0xFF423D6E),
    brass = Color(0xFFD4AF37),
    brassLight = Color(0xFFF0D878),
    textPrimary = Color(0xFFF3F0FA),
    textDim = Color(0xFFADA6C8)
)

val LightPaperColors = ReelColors(
    bgTop = Color(0xFFF4EDE0),
    bgBottom = Color(0xFFEBE0CC),
    cardTop = Color(0xFFFCF8F0),
    cardBottom = Color(0xFFF4EBDC),
    surface = Color(0xFFE8DCC6),
    border = Color(0xFFCBB696),
    brass = Color(0xFF9F7A14),
    brassLight = Color(0xFF7B5B08),
    brassDark = Color(0xFF5A4508),
    textPrimary = Color(0xFF2C1E14),
    textDim = Color(0xFF6B5B4F),
    inkOnBrass = Color(0xFFFFF8E7),
    velvetRed = Color(0xFF8B2635),
    velvetRedBorder = Color(0xFFA03040),
    velvetText = Color(0xFFFFEBEE),
    cinemaGreen = Color(0xFF3A6B4A),
    danger = Color(0xFF9B2F2F),
    imdbGold = Color(0xFFC79B00),
    isLight = true
)

val LocalReelColors = staticCompositionLocalOf { LeatherColors }

fun ratingAccentColor(r: Double): Color {
    val clamped = r.coerceIn(1.0, 10.0)
    return if (clamped <= 5.5) {
        val t = ((clamped - 1.0) / 4.5).toFloat()
        Color(
            red = (255 + (255 - 255) * t) / 255f,
            green = (69 + (159 - 69) * t) / 255f,
            blue = (58 + (10 - 58) * t) / 255f
        )
    } else {
        val t = ((clamped - 5.5) / 4.5).toFloat()
        Color(
            red = (255 + (48 - 255) * t) / 255f,
            green = (159 + (209 - 159) * t) / 255f,
            blue = (10 + (88 - 10) * t) / 255f
        )
    }
}

private val ReelTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        letterSpacing = 1.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        letterSpacing = 0.5.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 14.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 12.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = 10.5.sp,
        letterSpacing = 0.6.sp
    )
)

@Composable
fun MyReelDiaryTheme(
    mode: AppThemeMode = AppThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val reel = when (mode) {
        AppThemeMode.DARK -> LeatherColors
        AppThemeMode.OLED -> OledColors
        AppThemeMode.INDIGO -> IndigoColors
        AppThemeMode.LIGHT -> LightPaperColors
    }
    val scheme = if (reel.isLight) {
        lightColorScheme(
            primary = reel.brass,
            onPrimary = reel.inkOnBrass,
            secondary = reel.velvetRed,
            background = reel.bgTop,
            onBackground = reel.textPrimary,
            surface = reel.cardTop,
            onSurface = reel.textPrimary,
            surfaceVariant = reel.surface,
            onSurfaceVariant = reel.textDim,
            outline = reel.border,
            error = reel.danger
        )
    } else {
        darkColorScheme(
            primary = reel.brass,
            onPrimary = reel.inkOnBrass,
            secondary = reel.velvetRed,
            background = reel.bgTop,
            onBackground = reel.textPrimary,
            surface = reel.cardTop,
            onSurface = reel.textPrimary,
            surfaceVariant = reel.surface,
            onSurfaceVariant = reel.textDim,
            outline = reel.border,
            error = reel.danger
        )
    }

    CompositionLocalProvider(LocalReelColors provides reel) {
        MaterialTheme(
            colorScheme = scheme,
            typography = ReelTypography,
            content = content
        )
    }
}
