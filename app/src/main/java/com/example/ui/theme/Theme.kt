package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class FitnessSemanticColors(
    val heart: Color,
    val heartContainer: Color,
    val calorie: Color,
    val calorieContainer: Color,
    val sleep: Color,
    val sleepContainer: Color,
    val water: Color,
    val waterContainer: Color,
    val good: Color,
    val goodContainer: Color,
    val warning: Color,
    val warningContainer: Color,
)

private val LightFitnessColors = FitnessSemanticColors(
    heart = HeartCoralLight,
    heartContainer = HeartContainerLight,
    calorie = CalorieAmberLight,
    calorieContainer = CalorieContainerLight,
    sleep = SleepIndigoLight,
    sleepContainer = SleepContainerLight,
    water = WaterSkyLight,
    waterContainer = WaterContainerLight,
    good = StatusGoodLight,
    goodContainer = StatusGoodBgLight,
    warning = StatusWarnLight,
    warningContainer = StatusWarnBgLight,
)

private val DarkFitnessColors = FitnessSemanticColors(
    heart = HeartCoralDark,
    heartContainer = HeartContainerDark,
    calorie = CalorieAmberDark,
    calorieContainer = CalorieContainerDark,
    sleep = SleepIndigoDark,
    sleepContainer = SleepContainerDark,
    water = WaterSkyDark,
    waterContainer = WaterContainerDark,
    good = StatusGoodDark,
    goodContainer = StatusGoodBgDark,
    warning = StatusWarnDark,
    warningContainer = StatusWarnBgDark,
)

val LocalFitnessColors = staticCompositionLocalOf { LightFitnessColors }

private val DarkColorScheme = darkColorScheme(
    primary = TealPrimaryDark,
    onPrimary = Color(0xFF00201C),
    primaryContainer = TealContainerDark,
    onPrimaryContainer = Color(0xFF99F6E4),
    secondary = WaterSkyDark,
    onSecondary = Color(0xFF001E2E),
    secondaryContainer = WaterContainerDark,
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = SleepIndigoDark,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceSubtle,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkOutline,
    outlineVariant = DarkOutline,
)

private val LightColorScheme = lightColorScheme(
    primary = TealPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = TealContainerLight,
    onPrimaryContainer = Color(0xFF003830),
    secondary = WaterSkyLight,
    onSecondary = Color.White,
    secondaryContainer = WaterContainerLight,
    onSecondaryContainer = Color(0xFF0C4A6E),
    tertiary = SleepIndigoLight,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceSubtle,
    onSurfaceVariant = LightTextSecondary,
    outline = LightOutline,
    outlineVariant = LightOutline,
)

val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun FitSathiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val fitnessColors = if (darkTheme) DarkFitnessColors else LightFitnessColors

    CompositionLocalProvider(LocalFitnessColors provides fitnessColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content
        )
    }
}
