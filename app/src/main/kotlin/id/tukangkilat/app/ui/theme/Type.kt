package id.tukangkilat.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import id.tukangkilat.app.R

/** Plus Jakarta Sans is bundled in res/font. The variable file is instanced at every used weight. */
val PlusJakartaSans = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.W400),
    Font(R.font.plus_jakarta_sans, FontWeight.W500),
    Font(R.font.plus_jakarta_sans, FontWeight.W600),
    Font(R.font.plus_jakarta_sans, FontWeight.W700),
    Font(R.font.plus_jakarta_sans, FontWeight.W800)
)

private fun style(size: Int, weight: FontWeight) = TextStyle(
    fontFamily = PlusJakartaSans,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = (size * if (size <= 16) 1.4 else 1.25).sp
)

/** Calmer scale (clean modern): screen title 22, section title 15-17, body 14, caption 12. */
val TukangKilatTypography = Typography(
    displayLarge = style(32, FontWeight.W800),
    displayMedium = style(30, FontWeight.W700),
    displaySmall = style(28, FontWeight.W700),
    headlineLarge = style(24, FontWeight.W700),
    headlineMedium = style(22, FontWeight.W700),
    headlineSmall = style(20, FontWeight.W600),
    titleLarge = style(22, FontWeight.W700),
    titleMedium = style(17, FontWeight.W600),
    titleSmall = style(15, FontWeight.W600),
    bodyLarge = style(15, FontWeight.W500),
    bodyMedium = style(14, FontWeight.W400),
    bodySmall = style(13, FontWeight.W400),
    labelLarge = style(14, FontWeight.W700),
    labelMedium = style(13, FontWeight.W600),
    labelSmall = style(12, FontWeight.W600)
)
