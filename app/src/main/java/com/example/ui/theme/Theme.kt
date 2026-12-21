package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val RaceLegendsColorScheme = darkColorScheme(
    primary = RaceGold,
    onPrimary = DarkInk,
    primaryContainer = ElectricBlueDark,
    onPrimaryContainer = PureWhite,
    secondary = NitroCyan,
    onSecondary = DarkInk,
    secondaryContainer = GarageDeep,
    onSecondaryContainer = SoftIce,
    tertiary = VictoryGreen,
    onTertiary = DarkInk,
    background = GarageNavy,
    onBackground = PureWhite,
    surface = GarageDeep,
    onSurface = PureWhite,
    error = DangerRed,
    onError = PureWhite
)

@Composable
fun RaceLegendsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RaceLegendsColorScheme,
        typography = Typography,
        content = content
    )
}
