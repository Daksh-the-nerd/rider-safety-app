package app.riderhealth.core.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Fresh green for health, warm orange for food, water blue for drinks. */
object AppColors {
    val Green = Color(0xFF0E7C5A)
    val GreenLight = Color(0xFF6FD3A8)
    val Orange = Color(0xFFE8772E)
    val Water = Color(0xFF1C7FC4)
    val Good = Color(0xFF2E9D5B)
    val Okay = Color(0xFFE0A21B)
    val Low = Color(0xFFD9534F)
    val NoData = Color(0xFFB8BEC4)
}

private val Light = lightColorScheme(
    primary = AppColors.Green,
    onPrimary = Color.White,
    secondary = AppColors.Orange,
    onSecondary = Color.White,
    tertiary = AppColors.Water,
    background = Color(0xFFF7F8F6),
    surface = Color.White,
    surfaceVariant = Color(0xFFEAEFEC),
)

private val Dark = darkColorScheme(
    primary = AppColors.GreenLight,
    onPrimary = Color(0xFF00382A),
    secondary = Color(0xFFFFB37E),
    tertiary = Color(0xFF7CC3F2),
    background = Color(0xFF111614),
    surface = Color(0xFF1A211E),
    surfaceVariant = Color(0xFF26302C),
)

/** Large, readable text: people use this outdoors, in sun, often in a second language. */
private val AppTypography = Typography(
    headlineLarge = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Bold, lineHeight = 36.sp),
    headlineMedium = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, lineHeight = 30.sp),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, lineHeight = 26.sp),
    titleMedium = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, lineHeight = 24.sp),
    bodyLarge = TextStyle(fontSize = 18.sp, lineHeight = 26.sp),
    bodyMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp),
    labelLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
)

@Composable
fun AppTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) Dark else Light, typography = AppTypography, content = content)
}
