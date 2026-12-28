@file:OptIn(ExperimentalTextApi::class)

package io.github.shoalapps.shoal.ui

import android.icu.util.ULocale
import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import io.github.shoalapps.shoal.R
import java.util.Locale

/**
 * Google Sans Flex (SIL Open Font License 1.1) with its round ends, as on the website. The file in res/font only has
 * Latin letters, and weights from 400 to 700.
 */
private val Flex = FontFamily(
    listOf(400, 500, 560, 600, 700).map { Font(R.font.google_sans_flex, FontWeight(it), variationSettings = FontVariation.Settings(FontVariation.weight(it))) },
)

/** The weight of headings, which are large rather than bold. */
internal val HeadingWeight = FontWeight(560)

/** Material's sizes in the website's letters, or the phone's own for a language the font can't write. */
internal fun lettering(language: Locale): Typography {
    val plain = Typography()
    if (ULocale.addLikelySubtags(ULocale.forLocale(language)).script.let { it.isNotEmpty() && it != "Latn" }) return plain
    fun TextStyle.body() = copy(fontFamily = Flex, letterSpacing = 0.em)
    fun TextStyle.heading() = copy(fontFamily = Flex, fontWeight = HeadingWeight, letterSpacing = (-.01).em)
    return with(plain) {
        copy(
            displayLarge = displayLarge.heading(), displayMedium = displayMedium.heading(), displaySmall = displaySmall.heading(),
            headlineLarge = headlineLarge.heading(), headlineMedium = headlineMedium.heading(), headlineSmall = headlineSmall.heading(),
            titleLarge = titleLarge.heading(), titleMedium = titleMedium.body(), titleSmall = titleSmall.body(),
            bodyLarge = bodyLarge.body(), bodyMedium = bodyMedium.body(), bodySmall = bodySmall.body(),
            labelLarge = labelLarge.body(), labelMedium = labelMedium.body(), labelSmall = labelSmall.body(),
        )
    }
}
