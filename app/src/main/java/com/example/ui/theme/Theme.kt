package com.example.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AxisDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = PureBlack,
    primaryContainer = DeepCyanContainer,
    onPrimaryContainer = IceCyan,
    secondary = FrostWhite,
    onSecondary = VoidBlack,
    secondaryContainer = CarbonElevated,
    onSecondaryContainer = PureWhite,
    tertiary = CyanPulse,
    onTertiary = PureBlack,
    tertiaryContainer = GraphiteHighest,
    onTertiaryContainer = IceCyan,
    background = VoidBlack,
    onBackground = PureWhite,
    surface = ObsidianSurface,
    onSurface = PureWhite,
    surfaceVariant = GunmetalSurface,
    onSurfaceVariant = SilverAsh,
    surfaceContainerLowest = PureBlack,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = GunmetalSurface,
    surfaceContainerHigh = CarbonElevated,
    surfaceContainerHighest = GraphiteHighest,
    outline = TitaniumGray,
    outlineVariant = SteelBorder,
    error = SignalRed,
    onError = PureBlack,
    errorContainer = SignalRedContainer,
    onErrorContainer = SignalRedOnContainer,
)

private val AxisLightColorScheme = lightColorScheme(
    primary = DeepCyberCyan,
    onPrimary = LabCard,
    primaryContainer = LightCyanContainer,
    onPrimaryContainer = InkBlack,
    secondary = InkBlack,
    onSecondary = LabCard,
    secondaryContainer = LabSurface,
    onSecondaryContainer = InkBlack,
    tertiary = DeepCyberCyan,
    onTertiary = LabCard,
    background = LabWhite,
    onBackground = InkBlack,
    surface = LabCard,
    onSurface = InkBlack,
    surfaceVariant = LabSurface,
    onSurfaceVariant = SlateText,
    outline = SlateText,
    outlineVariant = SilverAsh,
    error = SignalRed,
    onError = LabCard,
)

val AxisShapes = Shapes(
    extraSmall = CutCornerShape(topStart = 4.dp, bottomEnd = 4.dp),
    small = CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp, topEnd = 2.dp, bottomStart = 2.dp),
    medium = CutCornerShape(topStart = 14.dp, bottomEnd = 14.dp, topEnd = 3.dp, bottomStart = 3.dp),
    large = CutCornerShape(topStart = 18.dp, bottomEnd = 18.dp, topEnd = 4.dp, bottomStart = 4.dp),
    extraLarge = CutCornerShape(topStart = 24.dp, bottomEnd = 24.dp, topEnd = 6.dp, bottomStart = 6.dp),
)

@Composable
fun AxisTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) AxisDarkColorScheme else AxisLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AxisTypography,
        shapes = AxisShapes,
        content = content,
    )
}
