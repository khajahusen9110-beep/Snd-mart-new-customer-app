package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = NaturalPrimaryLight,
    onPrimary = Color(0xFF00391D),
    primaryContainer = Color(0xFF0E4F30),
    onPrimaryContainer = NaturalPrimaryContainer,
    secondary = Color(0xFFFFB783),
    onSecondary = Color(0xFF4C2200),
    secondaryContainer = Color(0xFF6C3400),
    onSecondaryContainer = Color(0xFFFFDCC4),
    tertiary = AmberAccent,
    background = BackgroundDark,
    surface = SurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onBackground = Color(0xFFE1E8E2),
    onSurface = Color(0xFFE1E8E2),
    onSurfaceVariant = Color(0xFFC3CEC6),
    outline = Color(0xFF8D988F),
    error = Color(0xFFF2B8B5)
)

private val LightColorScheme = lightColorScheme(
    primary = NaturalPrimary,
    onPrimary = Color.White,
    primaryContainer = NaturalPrimaryContainer,
    onPrimaryContainer = NaturalOnPrimaryContainer,
    secondary = NaturalOceanBlue,
    onSecondary = Color.White,
    secondaryContainer = NaturalOceanBlueContainer,
    onSecondaryContainer = Color(0xFF3A1A00),
    tertiary = AmberAccent,
    background = BackgroundLight,
    surface = SurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    onSurfaceVariant = TextSecondary,
    outline = OutlineBorder,
    outlineVariant = OutlineSoft,
    surfaceContainerLowest = SurfaceLight, surfaceContainerLow = SurfaceLight, surfaceContainer = SurfaceLight,
    surfaceContainerHigh = SurfaceLight, surfaceContainerHighest = SurfaceVariantLight,
    error = ErrorRed
)

/** Soft, round corners everywhere. */
private val BrandShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp), small = RoundedCornerShape(14.dp), medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp), extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun SndmartTheme(
    darkTheme: Boolean = false, // the app always uses its light look
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(colorScheme = colorScheme, typography = Typography, shapes = BrandShapes, content = content)
}
