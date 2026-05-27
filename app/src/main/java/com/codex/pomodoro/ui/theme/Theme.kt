package com.codex.pomodoro.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codex.pomodoro.R

object PomodoroColors {
    val LightPrimary = Color(0xFF18181B)
    val LightAccent = Color(0xFF3B82F6)
    val LightBackground = Color(0xFFFFFFFF)
    val LightMuted = Color(0xFFF4F4F5)
    val LightForeground = Color(0xFF18181B)
    val LightForegroundMuted = Color(0xFF71717A)
    val LightBorder = Color(0xFFE4E4E7)

    val DarkPrimary = Color(0xFFF2EFE7)
    val DarkAccent = Color(0xFF9CB7AA)
    val DarkBackground = Color(0xFF101214)
    val DarkMuted = Color(0xFF191D20)
    val DarkForeground = Color(0xFFE8E5DD)
    val DarkForegroundMuted = Color(0xFF9B978D)
    val DarkBorder = Color(0xFF2A3034)

    val Danger = Color(0xFFFF4D4F)
    val DangerDark = Color(0xFFDC2626)
    val Warning = Color(0xFFF59E0B)
    val Scrim = Color(0x73000000)

    val FocusLightBackground = Color(0xFFF9F9F9)
    val FocusLightForeground = Color(0xFF1D1D1F)
    val FocusDarkBackground = Color(0xFF050505)
    val FocusDarkForeground = Color(0xFFF5F5F5)
}

object PomodoroSpacing {
    val ScreenHorizontal = 20.dp
    val ScreenVertical = 20.dp
    val HeaderTop = 32.dp
    val HeaderBottom = 16.dp
    val SectionGap = 16.dp
    val CardPadding = 20.dp
    val CompactCardPadding = 12.dp
    val ControlHeight = 52.dp
    val CompactControlHeight = 40.dp
    val IconButton = 36.dp
}

object PomodoroRadius {
    val Xs = 4.dp
    val Sm = 6.dp
    val Md = 8.dp
    val Lg = 12.dp
    val Modal = 20.dp
    val Pill = 999.dp
}

object PomodoroMotion {
    const val Fast = 150
    const val Normal = 200
    const val Focus = 800
    const val PressScale = 0.96f
}

val OutfitFontFamily = FontFamily(
    Font(R.font.outfit_regular, FontWeight.Normal),
    Font(R.font.outfit_medium, FontWeight.Medium),
    Font(R.font.outfit_semibold, FontWeight.SemiBold),
    Font(R.font.outfit_bold, FontWeight.Bold),
    Font(R.font.outfit_extrabold, FontWeight.ExtraBold),
)

const val TabularNums = "tnum"

private val LightColors = lightColorScheme(
    primary = PomodoroColors.LightPrimary,
    onPrimary = Color.White,
    secondary = PomodoroColors.LightAccent,
    tertiary = PomodoroColors.DarkAccent,
    background = PomodoroColors.LightBackground,
    surface = PomodoroColors.LightBackground,
    surfaceVariant = PomodoroColors.LightMuted,
    outline = PomodoroColors.LightBorder,
    onSurface = PomodoroColors.LightForeground,
    onSurfaceVariant = PomodoroColors.LightForegroundMuted,
)

private val DarkColors = darkColorScheme(
    primary = PomodoroColors.DarkPrimary,
    onPrimary = PomodoroColors.DarkBackground,
    secondary = PomodoroColors.DarkAccent,
    tertiary = PomodoroColors.LightAccent,
    background = PomodoroColors.DarkBackground,
    surface = PomodoroColors.DarkBackground,
    surfaceVariant = PomodoroColors.DarkMuted,
    outline = PomodoroColors.DarkBorder,
    onSurface = PomodoroColors.DarkForeground,
    onSurfaceVariant = PomodoroColors.DarkForegroundMuted,
)

private val PomodoroTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = OutfitFontFamily,
        fontSize = 32.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 0.sp,
        fontFeatureSettings = TabularNums,
    ),
    headlineMedium = TextStyle(
        fontFamily = OutfitFontFamily,
        fontSize = 28.sp,
        lineHeight = 31.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 0.sp,
        fontFeatureSettings = TabularNums,
    ),
    titleMedium = TextStyle(
        fontFamily = OutfitFontFamily,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.sp,
        fontFeatureSettings = TabularNums,
    ),
    titleSmall = TextStyle(
        fontFamily = OutfitFontFamily,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.sp,
        fontFeatureSettings = TabularNums,
    ),
    bodyMedium = TextStyle(
        fontFamily = OutfitFontFamily,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.sp,
        fontFeatureSettings = TabularNums,
    ),
    bodySmall = TextStyle(
        fontFamily = OutfitFontFamily,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.sp,
        fontFeatureSettings = TabularNums,
    ),
    labelLarge = TextStyle(
        fontFamily = OutfitFontFamily,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.sp,
        fontFeatureSettings = TabularNums,
    ),
    labelMedium = TextStyle(
        fontFamily = OutfitFontFamily,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.sp,
        fontFeatureSettings = TabularNums,
    ),
    labelSmall = TextStyle(
        fontFamily = OutfitFontFamily,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.sp,
        fontFeatureSettings = TabularNums,
    ),
)

private val PomodoroShapes = Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(PomodoroRadius.Xs),
    small = androidx.compose.foundation.shape.RoundedCornerShape(PomodoroRadius.Sm),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(PomodoroRadius.Md),
    large = androidx.compose.foundation.shape.RoundedCornerShape(PomodoroRadius.Md),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(PomodoroRadius.Modal),
)

@Composable
fun PomodoroTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    val currentDensity = LocalDensity.current
    val cappedDensity = Density(
        density = currentDensity.density,
        fontScale = currentDensity.fontScale.coerceAtMost(MAX_FONT_SCALE),
    )

    CompositionLocalProvider(LocalDensity provides cappedDensity) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = PomodoroTypography,
            shapes = PomodoroShapes,
            content = content,
        )
    }
}

private const val MAX_FONT_SCALE = 1.2f
