package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

private val SensiProDarkColorScheme = darkColorScheme(
    primary = CyberMint,
    onPrimary = CyberMintDark,
    primaryContainer = Color(0xFF0A3830),
    onPrimaryContainer = CyberMint,
    secondary = ElectricCyan,
    onSecondary = ElectricCyanDark,
    secondaryContainer = Color(0xFF103247),
    onSecondaryContainer = ElectricCyan,
    tertiary = AmberGold,
    onTertiary = Color(0xFF332100),
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = SurfaceGraphite,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = SurfaceGraphite,
    surfaceContainer = SurfaceElevated,
    surfaceContainerHigh = SurfaceHighlight,
    outline = OutlineSubtle,
    outlineVariant = Color(0xFF1D2836),
    error = CritRed,
    onError = Color.White
)

val SensiProShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SensiProTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SensiProDarkColorScheme,
        typography = SensiProTypography,
        shapes = SensiProShapes,
        content = content
    )
}
