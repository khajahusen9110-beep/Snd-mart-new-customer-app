package com.example.english.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

/*
 * Design system of the English speaking app ("Mitra" is a working name).
 *
 * Calm first, reward second: nervous beginners should never feel judged.
 *  - Deep indigo is the calm, trusted base (calls, primary buttons).
 *  - Marigold is the reward colour (streak diya, XP, level up), used sparingly so it keeps meaning.
 *  - Mistakes are never red: a "better way to say it" uses soft coral, "try again" uses amber.
 *  - Warm paper background instead of pure white: softer on cheap, bright phone screens.
 */
object En {
    // ink (text)
    val Ink = Color(0xFF1C1A35)
    val InkSoft = Color(0xFF5B5878)
    val InkMuted = Color(0xFF9592AD)

    // surfaces
    val Paper = Color(0xFFFFF8F0)
    val Card = Color(0xFFFFFFFF)
    val Sand = Color(0xFFF6EDE1)
    val Line = Color(0xFFEDE3D6)

    // primary: indigo
    val Indigo = Color(0xFF4338CA)
    val IndigoDeep = Color(0xFF2B2391)
    val IndigoNight = Color(0xFF16123D)
    val IndigoSoft = Color(0xFFE9E7FF)
    val Violet = Color(0xFF7C5CFF)

    // reward: marigold
    val Marigold = Color(0xFFFFB627)
    val MarigoldDeep = Color(0xFFE08A00)
    val MarigoldSoft = Color(0xFFFFF1D1)

    // states
    val Leaf = Color(0xFF12A877)
    val LeafSoft = Color(0xFFDDF6EC)
    val Coral = Color(0xFFF2705A)
    val CoralSoft = Color(0xFFFFE9E3)
    val Amber = Color(0xFFF59E0B)
    val Sky = Color(0xFF3BA4F6)
    val SkySoft = Color(0xFFE2F1FE)
    val Lotus = Color(0xFFE5609F)
    val LotusSoft = Color(0xFFFDE6F1)

    val callBackground = Brush.verticalGradient(listOf(IndigoNight, Color(0xFF231C6B), Color(0xFF3A2C8F)))
    val heroBackground = Brush.verticalGradient(listOf(Color(0xFFEDEAFF), Paper))
    val rewardBackground = Brush.verticalGradient(listOf(Color(0xFFFFF3D6), Paper))
}

/** Fonts are bundled (OFL): Baloo for headings and every Indian script, Nunito for English body text. */
object EnFonts {
    val Display = FontFamily(
        Font(R.font.en_baloo_2_600, FontWeight.SemiBold),
        Font(R.font.en_baloo_2_800, FontWeight.ExtraBold)
    )
    val Body = FontFamily(
        Font(R.font.en_nunito_500, FontWeight.Medium),
        Font(R.font.en_nunito_600, FontWeight.SemiBold),
        Font(R.font.en_nunito_700, FontWeight.Bold),
        Font(R.font.en_nunito_800, FontWeight.ExtraBold)
    )
    val Devanagari = FontFamily(Font(R.font.en_baloo_2_600, FontWeight.SemiBold))
    val Kannada = FontFamily(Font(R.font.en_baloo_tamma_2_600, FontWeight.SemiBold))
    val Tamil = FontFamily(Font(R.font.en_baloo_thambi_2_600, FontWeight.SemiBold))
    val Telugu = FontFamily(Font(R.font.en_baloo_tammudu_2_600, FontWeight.SemiBold))
    val Malayalam = FontFamily(Font(R.font.en_baloo_chettan_2_600, FontWeight.SemiBold))
    val Bengali = FontFamily(Font(R.font.en_baloo_da_2_600, FontWeight.SemiBold))
    val Gujarati = FontFamily(Font(R.font.en_baloo_bhai_2_600, FontWeight.SemiBold))
    val Gurmukhi = FontFamily(Font(R.font.en_baloo_paaji_2_600, FontWeight.SemiBold))
    val Odia = FontFamily(Font(R.font.en_baloo_bhaina_2_600, FontWeight.SemiBold))
}

private val EnTypography = Typography(
    displayLarge = TextStyle(fontFamily = EnFonts.Display, fontWeight = FontWeight.ExtraBold, fontSize = 40.sp, lineHeight = 44.sp),
    displayMedium = TextStyle(fontFamily = EnFonts.Display, fontWeight = FontWeight.ExtraBold, fontSize = 32.sp, lineHeight = 38.sp),
    headlineLarge = TextStyle(fontFamily = EnFonts.Display, fontWeight = FontWeight.ExtraBold, fontSize = 28.sp, lineHeight = 34.sp),
    headlineMedium = TextStyle(fontFamily = EnFonts.Display, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, lineHeight = 30.sp),
    headlineSmall = TextStyle(fontFamily = EnFonts.Display, fontWeight = FontWeight.SemiBold, fontSize = 21.sp, lineHeight = 27.sp),
    titleLarge = TextStyle(fontFamily = EnFonts.Body, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp, lineHeight = 25.sp),
    titleMedium = TextStyle(fontFamily = EnFonts.Body, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontFamily = EnFonts.Body, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = EnFonts.Body, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 25.sp),
    bodyMedium = TextStyle(fontFamily = EnFonts.Body, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontFamily = EnFonts.Body, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = EnFonts.Body, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = EnFonts.Body, fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = EnFonts.Body, fontWeight = FontWeight.Bold, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.4.sp)
)

private val EnShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

/** Motion tokens: one set of durations and springs for the whole app, so every movement feels related. */
object EnMotion {
    const val Quick = 120
    const val Short = 220
    const val Medium = 360
    const val Long = 600
    val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val Gentle = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
    fun <T> press() = spring<T>(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium)
    fun <T> pop() = spring<T>(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
}

/**
 * When true, looping animations (orb breathing, diya flicker, petals) hold one fixed frame.
 * Set by screenshot tests, and by the app when the phone's "Remove animations" setting is on.
 */
val LocalStillMotion = staticCompositionLocalOf { false }

@Composable
fun EnTheme(stillMotion: Boolean = false, content: @Composable () -> Unit) {
    val scheme = lightColorScheme(
        primary = En.Indigo,
        onPrimary = Color.White,
        primaryContainer = En.IndigoSoft,
        onPrimaryContainer = En.IndigoDeep,
        secondary = En.Marigold,
        onSecondary = En.Ink,
        secondaryContainer = En.MarigoldSoft,
        onSecondaryContainer = En.Ink,
        tertiary = En.Leaf,
        background = En.Paper,
        onBackground = En.Ink,
        surface = En.Card,
        onSurface = En.Ink,
        surfaceVariant = En.Sand,
        onSurfaceVariant = En.InkSoft,
        outline = En.Line,
        error = En.Coral
    )
    CompositionLocalProvider(LocalStillMotion provides stillMotion) {
        MaterialTheme(colorScheme = scheme, typography = EnTypography, shapes = EnShapes, content = content)
    }
}
