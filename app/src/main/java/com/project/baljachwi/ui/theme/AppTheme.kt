package com.project.baljachwi.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.Font
import com.project.baljachwi.R

val AppFont: FontFamily = FontFamily(
    Font(R.font.pretendard_regular, FontWeight.Normal),
    Font(R.font.pretendard_medium, FontWeight.Medium),
    Font(R.font.pretendard_semibold, FontWeight.SemiBold),
    Font(R.font.pretendard_bold, FontWeight.Bold)
)

/** 활동 유형별 색 (웹과 같은 색) */
fun activityColor(key: String): Color = when (key) {
    "walk" -> Color(0xFF1E88E5)
    "run" -> Color(0xFF7C5CFC)
    "bike" -> Color(0xFF14B8A6)
    "car" -> Color(0xFFF59E0B)
    else -> Color(0xFF94A3B8)
}

val RecordingRed = Color(0xFFE53935)
val PausedAmber = Color(0xFFF59E0B)

// 중립 회색 + 파랑 하나. primary는 검정(다크에서는 흰색), 파랑은 tertiary로 따로 둠
private val LightColors = lightColorScheme(
    primary = Color(0xFF111113), onPrimary = Color.White,
    primaryContainer = Color(0xFFEDEDEF), onPrimaryContainer = Color(0xFF111113),
    secondary = Color(0xFF6B6B73), onSecondary = Color.White,
    secondaryContainer = Color(0xFFEAF3FC), onSecondaryContainer = Color(0xFF0D47A1),
    tertiary = Color(0xFF1E88E5), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEAF3FC), onTertiaryContainer = Color(0xFF0D47A1),
    background = Color(0xFFF6F6F7), onBackground = Color(0xFF111113),
    surface = Color.White, onSurface = Color(0xFF111113),
    surfaceVariant = Color(0xFFF3F3F5), onSurfaceVariant = Color(0xFF6B6B73),
    surfaceTint = Color.Transparent,
    outline = Color(0xFFD9D9DE), outlineVariant = Color(0xFFE6E6E9),
    error = Color(0xFFD12F2F), onError = Color.White,
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFF3F3F5), surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFF3F3F5)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFF2F2F4), onPrimary = Color(0xFF111113),
    primaryContainer = Color(0xFF2A2B30), onPrimaryContainer = Color(0xFFF2F2F4),
    secondary = Color(0xFF9A9AA3), onSecondary = Color(0xFF111113),
    secondaryContainer = Color(0xFF14283D), onSecondaryContainer = Color(0xFF7DBBFA),
    tertiary = Color(0xFF4DA3F5), onTertiary = Color(0xFF05203A),
    tertiaryContainer = Color(0xFF14283D), onTertiaryContainer = Color(0xFF7DBBFA),
    background = Color(0xFF0D0E10), onBackground = Color(0xFFF2F2F4),
    surface = Color(0xFF17181B), onSurface = Color(0xFFF2F2F4),
    surfaceVariant = Color(0xFF1F2024), onSurfaceVariant = Color(0xFF9A9AA3),
    surfaceTint = Color.Transparent,
    outline = Color(0xFF3A3B41), outlineVariant = Color(0xFF2A2B30),
    error = Color(0xFFFF8A80), onError = Color(0xFF111113),
    surfaceContainerLowest = Color(0xFF17181B), surfaceContainerLow = Color(0xFF17181B),
    surfaceContainer = Color(0xFF1F2024), surfaceContainerHigh = Color(0xFF1F2024),
    surfaceContainerHighest = Color(0xFF26272C)
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

private val T = TextStyle(letterSpacing = (-0.2).sp)

private fun Typography.withFont(font: FontFamily) = copy(
    displayLarge = displayLarge.copy(fontFamily = font),
    displayMedium = displayMedium.copy(fontFamily = font),
    displaySmall = displaySmall.copy(fontFamily = font),
    headlineLarge = headlineLarge.copy(fontFamily = font),
    headlineMedium = headlineMedium.copy(fontFamily = font),
    headlineSmall = headlineSmall.copy(fontFamily = font),
    titleLarge = titleLarge.copy(fontFamily = font),
    titleMedium = titleMedium.copy(fontFamily = font),
    titleSmall = titleSmall.copy(fontFamily = font),
    bodyLarge = bodyLarge.copy(fontFamily = font),
    bodyMedium = bodyMedium.copy(fontFamily = font),
    bodySmall = bodySmall.copy(fontFamily = font),
    labelLarge = labelLarge.copy(fontFamily = font),
    labelMedium = labelMedium.copy(fontFamily = font),
    labelSmall = labelSmall.copy(fontFamily = font)
)

private val AppTypography = Typography(
    displayMedium = T.copy(fontSize = 44.sp, lineHeight = 48.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-1.2).sp),
    headlineLarge = T.copy(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.6).sp),
    headlineMedium = T.copy(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
    titleLarge = T.copy(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp),
    titleMedium = T.copy(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = T.copy(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = T.copy(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = T.copy(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = T.copy(fontSize = 12.5.sp, lineHeight = 18.sp),
    labelLarge = T.copy(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    labelMedium = T.copy(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
    labelSmall = T.copy(fontSize = 11.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium)
).withFont(AppFont)

@Composable
fun AppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}