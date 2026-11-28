package dev.lofrancolabs.oxtopus.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.text.googlefonts.GoogleFont
import androidx.compose.ui.unit.sp

val GoogleFontProvider = GoogleFont.Provider(
    providerAuthority = "com.google.android.gms.fonts",
    providerPackage = "com.google.android.gms",
    certificates = emptyList()
)

val PlusJakartaFont = GoogleFont("Plus Jakarta Sans")

val ShareMigoFontFamily = try {
    FontFamily(
        Font(googleFont = PlusJakartaFont, fontProvider = GoogleFontProvider, weight = FontWeight.Normal),
        Font(googleFont = PlusJakartaFont, fontProvider = GoogleFontProvider, weight = FontWeight.Medium),
        Font(googleFont = PlusJakartaFont, fontProvider = GoogleFontProvider, weight = FontWeight.SemiBold),
        Font(googleFont = PlusJakartaFont, fontProvider = GoogleFontProvider, weight = FontWeight.Bold),
        Font(googleFont = PlusJakartaFont, fontProvider = GoogleFontProvider, weight = FontWeight.ExtraBold)
    )
} catch (_: Throwable) {
    FontFamily.SansSerif
}

val ShareMigoTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = ShareMigoFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 43.sp,
        lineHeight = 50.sp,
        letterSpacing = (-2.0).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = ShareMigoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 29.sp,
        lineHeight = 33.sp,
        letterSpacing = (-1.25).sp
    ),
    titleLarge = TextStyle(
        fontFamily = ShareMigoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 23.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.7).sp
    ),
    titleMedium = TextStyle(
        fontFamily = ShareMigoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 23.sp,
        letterSpacing = (-0.45).sp
    ),
    titleSmall = TextStyle(
        fontFamily = ShareMigoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.3).sp
    ),
    bodyLarge = TextStyle(
        fontFamily = ShareMigoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = ShareMigoFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 19.sp
    ),
    bodySmall = TextStyle(
        fontFamily = ShareMigoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp
    ),
    labelMedium = TextStyle(
        fontFamily = ShareMigoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 1.1.sp
    ),
    labelSmall = TextStyle(
        fontFamily = ShareMigoFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)
