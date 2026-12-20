package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val CourtPulseDarkColorScheme = darkColorScheme(
    primary = ElectricLime,
    onPrimary = OnElectricLime,
    primaryContainer = LimeContainer,
    onPrimaryContainer = ElectricLime,
    secondary = PadelCyan,
    onSecondary = OnPadelCyan,
    secondaryContainer = CyanContainer,
    onSecondaryContainer = PadelCyan,
    tertiary = StarAmber,
    onTertiary = OnStarAmber,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = StarAmber,
    error = FaultCoral,
    onError = OnFaultCoral,
    errorContainer = CoralContainer,
    onErrorContainer = FaultCoral,
    background = ObsidianNight,
    onBackground = FloodlightWhite,
    surface = ArenaSlate,
    onSurface = FloodlightWhite,
    surfaceVariant = ScoreTile,
    onSurfaceVariant = MutedSteel,
    surfaceContainerLowest = ObsidianNight,
    surfaceContainerLow = ArenaSlate,
    surfaceContainer = ScoreTile,
    surfaceContainerHigh = ElevatedSheet,
    surfaceContainerHighest = HighestSurface,
    outline = HairlineBorder,
    outlineVariant = SubtleBorder
)

val CourtPulseShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CourtPulseTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = CourtPulseDarkColorScheme,
        typography = CourtPulseTypography,
        shapes = CourtPulseShapes,
        content = content
    )
}
