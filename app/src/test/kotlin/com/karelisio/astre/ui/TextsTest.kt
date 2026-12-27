package com.karelisio.astre.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.LinkAnnotation
import com.karelisio.astre.astro.Grenoble
import com.karelisio.astre.astro.Place
import com.karelisio.astre.astro.Sky
import com.karelisio.astre.astro.issCourse
import com.karelisio.astre.TestAssets
import com.karelisio.astre.astro.Orbit2024
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class TextsTest {
    @Test
    fun `le peu de Markdown d'une version`() {
        val text = "## Nouveau ##\r\n\r\n- Un **gras** et\r\n  la suite\r\n* Deux\r\n\r\n---\r\nUn paragraphe\r\nsur deux lignes\r\n<!-- caché -->"
        assertEquals(
            listOf(Block(Mark.TITLE, "Nouveau"), Block(Mark.BULLET, "Un **gras** et la suite"), Block(Mark.BULLET, "Deux"), Block(Mark.TEXT, "Un paragraphe sur deux lignes")),
            blocks(text),
        )
        assertTrue(blocks("").isEmpty())
        val line = inline("**Gras**, `code`, [site](https://github.com), [piège](javascript:alert), 2 * 3 * 4", Color.Red)
        assertEquals("Gras, code, site, piège, 2 * 3 * 4", line.text)
        assertEquals(listOf("https://github.com"), line.getLinkAnnotations(0, line.length).map { (it.item as LinkAnnotation.Url).url })
    }

    @Test
    fun `les sources viennent du README`() {
        val sources = sources(RuntimeEnvironment.getApplication().assets)
        assertTrue("${sources.size}", sources.size > 12)
        for (source in sources) assertTrue(source.name, source.name.length < 60 && source.details.length > 10 && source.name != source.details)
        assertTrue(sources.any { "Apache 2.0" in it.details })
    }

    /** En fin d'orbite, l'absence de passage ne dit plus rien de la hauteur de l'ISS. */
    @Test
    fun `une orbite presque perimee ne dit pas jamais`() {
        fun words(days: Double, place: Place): String {
            val now = Orbit2024.epoch.toEpochMilli() + (days * 86_400_000).toLong()
            return here(issCourse(Orbit2024, place, now), TestAssets.catalog, Sky(Instant.ofEpochMilli(now), place, Orbit2024), now, Orbit2024).text
        }
        val pole = Place(89.0, 0.0)
        assertEquals("Trop basse pour être vue d'ici", words(5.0, pole))
        assertEquals("Position inconnue", words(13.8, pole))
        assertNull(issCourse(Orbit2024, pole, Orbit2024.epoch.toEpochMilli()).pass)
        assertTrue(words(5.0, Grenoble) != "Trop basse pour être vue d'ici")
    }

    @Test
    fun `le compteur mesure les images dessinees`() {
        val rate = FrameRate()
        for (i in 1L..240) repeat(2) { rate.drawn(i * 8_333_333) }
        assertEquals(120, rate.perSecond)
        for (i in 1L..120) rate.drawn(10_000_000_000 + i * 16_666_667)
        assertEquals(60, rate.perSecond)
    }

    /** Plus vif, le ciel colle mieux à la main ; plus posé, il en gomme mieux le tremblement. */
    @Test
    fun `les trois suivis se distinguent`() {
        fun tremble(values: FloatArray) = values.slice(20..60).run { max() - min() }
        fun late(pace: Float) = followCurves(pace).let { (hand, sky) -> (70..95).sumOf { (hand[it] - sky[it]).toDouble() } }
        val (calm, normal, lively) = listOf(.4f, 1f, 2.5f)
        println("INFO tremblement ${listOf(calm, normal, lively).map { tremble(followCurves(it).second) }} retard ${listOf(calm, normal, lively).map(::late)}")
        assertTrue(tremble(followCurves(calm).second) < tremble(followCurves(normal).second))
        assertTrue(tremble(followCurves(normal).second) < tremble(followCurves(lively).second))
        assertTrue(late(calm) > late(normal) && late(normal) > late(lively))
    }
}
