package app.riderhealth.core.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import app.riderhealth.core.R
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

/** Nunito: the rounded, friendly font from the Option B mock-ups. Bundled, so it works offline. */
val Nunito = FontFamily(
    Font(R.font.nunito_regular, FontWeight.Normal),
    Font(R.font.nunito_medium, FontWeight.Medium),
    Font(R.font.nunito_semibold, FontWeight.SemiBold),
    Font(R.font.nunito_bold, FontWeight.Bold),
    Font(R.font.nunito_extrabold, FontWeight.ExtraBold),
)

private fun style(size: Int, weight: FontWeight, line: Int) =
    TextStyle(fontFamily = Nunito, fontSize = size.sp, fontWeight = weight, lineHeight = line.sp)

/** Large, readable text: people use this outdoors, in sun, often in a second language. */
private val AppTypography = Typography(
    displayLarge = style(44, FontWeight.ExtraBold, 50),
    displayMedium = style(38, FontWeight.ExtraBold, 44),
    displaySmall = style(34, FontWeight.ExtraBold, 40),
    headlineLarge = style(30, FontWeight.ExtraBold, 36),
    headlineMedium = style(26, FontWeight.ExtraBold, 32),
    headlineSmall = style(22, FontWeight.ExtraBold, 28),
    titleLarge = style(21, FontWeight.ExtraBold, 27),
    titleMedium = style(18, FontWeight.Bold, 24),
    titleSmall = style(16, FontWeight.Bold, 22),
    bodyLarge = style(18, FontWeight.SemiBold, 26),
    bodyMedium = style(16, FontWeight.SemiBold, 22),
    bodySmall = style(14, FontWeight.SemiBold, 20),
    labelLarge = style(18, FontWeight.ExtraBold, 24),
    labelMedium = style(14, FontWeight.Bold, 18),
    labelSmall = style(13, FontWeight.Bold, 16),
)

/** The app always uses Option B, also when the phone is in dark mode. */
@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = OptionB, typography = AppTypography, content = content)
}
