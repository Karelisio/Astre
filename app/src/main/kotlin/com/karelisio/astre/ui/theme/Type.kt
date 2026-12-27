package com.karelisio.astre.ui.theme

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import com.karelisio.astre.R

// Jost descend de Futura, le caractère de la plaque d'Apollo 11. Une seule police variable.
private val Jost = FontFamily(
    listOf(FontWeight.Light, FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold)
        .map { Font(R.font.jost, it, variationSettings = FontVariation.Settings(it, FontStyle.Normal)) },
)

// Titres fins et resserrés, versions accentuées nettement plus grasses.
private fun TextStyle.title(weight: FontWeight) = copy(fontWeight = weight, letterSpacing = (-.02).em)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
internal val AstreTypography = Typography(fontFamily = Jost).run {
    copy(
        displayLarge = displayLarge.title(FontWeight.Light),
        displayMedium = displayMedium.title(FontWeight.Light),
        displaySmall = displaySmall.title(FontWeight.Light),
        headlineLarge = headlineLarge.title(FontWeight.Normal),
        headlineMedium = headlineMedium.title(FontWeight.Normal),
        headlineSmall = headlineSmall.title(FontWeight.Normal),
        displayLargeEmphasized = displayLargeEmphasized.title(FontWeight.SemiBold),
        displayMediumEmphasized = displayMediumEmphasized.title(FontWeight.SemiBold),
        displaySmallEmphasized = displaySmallEmphasized.title(FontWeight.SemiBold),
        headlineLargeEmphasized = headlineLargeEmphasized.title(FontWeight.SemiBold),
        headlineMediumEmphasized = headlineMediumEmphasized.title(FontWeight.SemiBold),
        headlineSmallEmphasized = headlineSmallEmphasized.title(FontWeight.SemiBold),
    )
}
