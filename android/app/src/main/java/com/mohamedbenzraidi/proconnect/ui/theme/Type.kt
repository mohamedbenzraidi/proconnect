package com.mohamedbenzraidi.proconnect.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.mohamedbenzraidi.proconnect.R

// IBM Plex Serif pour les noms et les titres (le profil se lit comme un CV bien composé),
// IBM Plex Sans pour tout le reste. Polices sous licence OFL (assets/licenses).

val PlexSerif = FontFamily(
    Font(R.font.plex_serif_medium, FontWeight.Medium),
    Font(R.font.plex_serif_semibold, FontWeight.SemiBold),
)

@OptIn(ExperimentalTextApi::class)
private fun plexSans(weight: Int) = Font(
    R.font.plex_sans,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

val PlexSans = FontFamily(plexSans(400), plexSans(500), plexSans(600))

// Échelle modulaire (rapport ~1,25), interlignage plus généreux pour le texte courant.
val Typography = Typography(
    displaySmall = TextStyle(fontFamily = PlexSerif, fontWeight = FontWeight.SemiBold, fontSize = 34.sp, lineHeight = 40.sp, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontFamily = PlexSerif, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.3).sp),
    headlineSmall = TextStyle(fontFamily = PlexSerif, fontWeight = FontWeight.Medium, fontSize = 22.sp, lineHeight = 28.sp),
    titleLarge = TextStyle(fontFamily = PlexSerif, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontFamily = PlexSans, fontWeight = FontWeight(600), fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontFamily = PlexSans, fontWeight = FontWeight(600), fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = PlexSans, fontWeight = FontWeight(400), fontSize = 16.sp, lineHeight = 25.sp),
    bodyMedium = TextStyle(fontFamily = PlexSans, fontWeight = FontWeight(400), fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontFamily = PlexSans, fontWeight = FontWeight(400), fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontFamily = PlexSans, fontWeight = FontWeight(600), fontSize = 15.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = PlexSans, fontWeight = FontWeight(500), fontSize = 13.sp, lineHeight = 18.sp),
    labelSmall = TextStyle(fontFamily = PlexSans, fontWeight = FontWeight(500), fontSize = 12.sp, lineHeight = 16.sp),
)
