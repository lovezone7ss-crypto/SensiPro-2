package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val SensiProDarkColorScheme = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF0E2347),
    onPrimaryContainer = CyberMint,
    secondary = CyberMint,
    onSecondary = CyberMintDark,
    secondaryContainer = Color(0xFF082836),
    onSecondaryContainer = CyberMint,
    tertiary = AmberGold,
    onTertiary = Color(0xFF2A1900),
    tertiaryContainer = Color(0xFF2E1E04),
    onTertiaryContainer = AmberGold,
    background = PureBlack,
    onBackground = TextPrimary,
    surface = SurfaceGraphite,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = PureBlack,
    surfaceContainerLow = SurfaceGraphite,
    surfaceContainer = SurfaceElevated,
    surfaceContainerHigh = SurfaceHighlight,
    outline = OutlineSubtle,
    outlineVariant = GlassBorder,
    error = CritRed,
    onError = Color.White,
    errorContainer = Color(0xFF3B0D11),
    onErrorContainer = Color(0xFFFFB4B4)
)

val SensiProShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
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
