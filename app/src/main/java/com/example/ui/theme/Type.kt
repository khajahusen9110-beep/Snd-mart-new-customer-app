package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.example.R

/** Anek (SIL Open Font License): Latin and Kannada drawn together. Other scripts use the phone's own font. */
val MyzaarFont = FontFamily(
    Font(R.font.myzaar_regular, FontWeight.Normal),
    Font(R.font.myzaar_medium, FontWeight.Medium),
    Font(R.font.myzaar_semibold, FontWeight.SemiBold),
    Font(R.font.myzaar_bold, FontWeight.Bold),
    Font(R.font.myzaar_extrabold, FontWeight.ExtraBold),
)

/** Line height follows the letter size, so a style used with another size (small notes, big prices) never looks loose or cut. */
private fun TextStyle.brand(weight: FontWeight? = null, line: Float = 1.3f) = copy(lineHeight = line.em, fontFamily = MyzaarFont, fontWeight = weight ?: fontWeight, letterSpacing = 0.sp)

val Typography = Typography().let { t ->
    t.copy(
        displayLarge = t.displayLarge.brand(FontWeight.ExtraBold), displayMedium = t.displayMedium.brand(FontWeight.ExtraBold), displaySmall = t.displaySmall.brand(FontWeight.ExtraBold),
        headlineLarge = t.headlineLarge.brand(FontWeight.ExtraBold), headlineMedium = t.headlineMedium.brand(FontWeight.ExtraBold), headlineSmall = t.headlineSmall.brand(FontWeight.ExtraBold),
        titleLarge = t.titleLarge.brand(FontWeight.ExtraBold), titleMedium = t.titleMedium.brand(FontWeight.Bold), titleSmall = t.titleSmall.brand(FontWeight.Bold),
        bodyLarge = t.bodyLarge.brand(line = 1.42f), bodyMedium = t.bodyMedium.brand(line = 1.42f), bodySmall = t.bodySmall.brand(line = 1.42f),
        labelLarge = t.labelLarge.brand(FontWeight.Bold), labelMedium = t.labelMedium.brand(FontWeight.SemiBold), labelSmall = t.labelSmall.brand(FontWeight.SemiBold),
    )
}
