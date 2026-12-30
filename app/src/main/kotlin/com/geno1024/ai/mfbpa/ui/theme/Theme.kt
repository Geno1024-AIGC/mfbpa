package com.geno1024.ai.mfbpa.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val BpSkyDeep = Color(0xFF0E1D33)
val BpSurface = Color(0xFF162B47)
val BpSurfaceHigh = Color(0xFF1F3B61)
val BpGold = Color(0xFFFFC83D)
val BpGrass = Color(0xFF4CD137)
val BpBrick = Color(0xFFE05A47)
val BpIce = Color(0xFF62D4FF)
val BpText = Color(0xFFF4F7FB)
val BpTextDim = Color(0xFFA9BCD6)

private val BlockPartyColors = darkColorScheme(
    primary = BpGold,
    onPrimary = Color(0xFF231800),
    primaryContainer = Color(0xFF5C430A),
    onPrimaryContainer = Color(0xFFFFE9B0),
    secondary = BpGrass,
    onSecondary = Color(0xFF072000),
    secondaryContainer = Color(0xFF1D4E16),
    onSecondaryContainer = Color(0xFFD2F7C8),
    tertiary = BpIce,
    onTertiary = Color(0xFF00232E),
    background = BpSkyDeep,
    onBackground = BpText,
    surface = BpSurface,
    onSurface = BpText,
    surfaceVariant = BpSurfaceHigh,
    onSurfaceVariant = BpText,
    error = BpBrick,
    onError = Color.White,
    outline = Color(0xFF3B5B86),
)

private val BlockPartyShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(16.dp),
)

@Composable
fun BlockPartyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BlockPartyColors,
        shapes = BlockPartyShapes,
        content = content,
    )
}
