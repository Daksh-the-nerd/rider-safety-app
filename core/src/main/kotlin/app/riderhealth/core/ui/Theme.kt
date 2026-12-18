package app.riderhealth.core.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Colour scheme "Option B: light and fresh", chosen for the whole app.
 * Light background so screens stay readable in bright sun; one deep green accent.
 * Orange and blue are kept only for food and water data.
 */
object AppColors {
    val Background = Color(0xFFF4F6F5)
    val Surface = Color(0xFFFFFFFF)
    val Text = Color(0xFF13201B)
    val Muted = Color(0xFF55635D)
    val Green = Color(0xFF0E7C5A)
    val GreenDark = Color(0xFF0A6047)
    val GreenTint = Color(0xFFE2F3EB)
    val Border = Color(0xFFD6DEDA)
    val FieldBorder = Color(0xFF7F8C86) // 3.4:1 on white, so input boxes are easy to see
    val Track = Color(0xFFE6EBE8)
    val Orange = Color(0xFFE8772E)
    val Water = Color(0xFF1767A6)
    // Calendar day tints: pale so dark text on them stays easy to read.
    val Good = Color(0xFFBDE5CF)
    val Okay = Color(0xFFF6DC9A)
    val Low = Color(0xFFF4BDB9)
    val NoData = Color(0xFFE6EBE8)
}

private val OptionB = lightColorScheme(
    primary = AppColors.Green,
    onPrimary = Color.White,
    primaryContainer = AppColors.GreenTint,
    onPrimaryContainer = AppColors.GreenDark,
    secondary = AppColors.GreenDark,
    onSecondary = Color.White,
    secondaryContainer = AppColors.GreenTint,
    onSecondaryContainer = AppColors.GreenDark,
    tertiary = AppColors.Water,
    onTertiary = Color.White,
    background = AppColors.Background,
    onBackground = AppColors.Text,
    surface = AppColors.Surface,
    onSurface = AppColors.Text,
    surfaceVariant = AppColors.Track,
    onSurfaceVariant = AppColors.Muted,
    surfaceContainer = AppColors.Surface,
    surfaceContainerLow = AppColors.Surface,
    surfaceContainerHigh = AppColors.Surface,
    outline = AppColors.FieldBorder,
    outlineVariant = AppColors.Border,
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

/** The app always uses Option B, also when the phone is in dark mode. */
@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = OptionB, typography = AppTypography, content = content)
}
