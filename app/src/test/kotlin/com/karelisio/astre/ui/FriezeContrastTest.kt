package com.karelisio.astre.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tout texte de la frise se lit sur le ciel de son heure : 4,5:1 au moins, même passé, même sous les nuages. */
class FriezeContrastTest {
    private fun contrast(a: Color, b: Color): Float {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + .05f) / (dark + .05f)
    }

    private fun worst(red: Boolean, ink: Color): Pair<Float, Float> {
        val veil = (if (red) Color.Red else Color.White).copy(alpha = VEIL)
        return (-200..600).map { it / 10f }.flatMap { sun ->
            val sky = skyTint(sun, red)
            listOf(sky, veil.compositeOver(sky)).map { contrast(ink.compositeOver(it), it) to sun }
        }.minBy { it.first }
    }

    @Test
    fun `le texte passe se lit a toute heure`() {
        val (day, sun) = worst(false, Color.White.copy(alpha = PAST))
        println("INFO contraste du texte passé : au pire $day, Soleil à $sun°")
        assertTrue("$day à $sun°", day >= 4.5f)
        val (night, at) = worst(true, Color.Red)
        println("INFO contraste en nuit rouge : au pire $night, Soleil à $at°")
        assertTrue("$night à $at°", night >= 4.5f)
    }
}
