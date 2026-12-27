package com.karelisio.astre.astro

import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private val C = TestCatalog

class CatalogTest {
    private fun figure(symbol: String) = C.constellations.single { it.symbol == symbol }
    private fun names(symbol: String) = figure(symbol).lines.flatMap { it.toList() }.mapNotNull(C::properName).toSet()

    @Test
    fun `etoiles triees et completes`() {
        assertEquals(8920, C.size)
        assertEquals("Sirius", C.properName(0))
        assertEquals("α Canis Majoris", C.designation(0))
        assertEquals(-1.44f, C.magnitude[0], 0.001f)
        assertEquals(2.637f, C.distance[0], 0.001f)
        for (i in 0 until C.size) {
            if (i > 0) assertTrue(C.magnitude[i] >= C.magnitude[i - 1])
            val (x, y, z) = C.directions.slice(3 * i..3 * i + 2)
            assertEquals(1f, sqrt(x * x + y * y + z * z), 1e-5f)
            assertTrue(C.designation(i).isNotBlank())
        }
        assertEquals(206, C.distance.count(Float::isNaN))
        assertEquals(40, C.colorIndex.count(Float::isNaN))
    }

    @Test
    fun `noms accentues`() {
        for ((name, designation) in listOf(
            "Véga" to "α Lyrae", "Bételgeuse" to "α Orionis", "Étoile polaire" to "α Ursae Minoris", "Aldébaran" to "α Tauri",
            "Altaïr" to "α Aquilae", "Déneb" to "α Cygni", "Acrux" to "α¹ Crucis",
        )) assertEquals(designation, C.designation(star(name)))
        assertNull(C.properName(star("61 Cygni")))
        // Une seule forme pour chaque caractère accentué.
        assertTrue((0 until C.size).mapNotNull(C::properName).all { java.text.Normalizer.isNormalized(it, java.text.Normalizer.Form.NFC) })
    }

    @Test
    fun `88 constellations aux noms francais`() {
        assertEquals(88, C.constellations.map { it.name }.toSet().size)
        assertEquals(88, C.constellations.map { it.symbol }.toSet().size)
        for ((symbol, name) in listOf(
            "Eri" to "Éridan", "Hya" to "Hydre", "Hyi" to "Hydre mâle", "Ant" to "Machine pneumatique", "Ser" to "Serpent",
            "Cru" to "Croix du Sud", "UMa" to "Grande Ourse", "Com" to "Chevelure de Bérénice",
        )) assertEquals(name, figure(symbol).name)
        assertTrue(C.constellations.none { c -> c.name.any { it != ' ' && !it.isLetter() } })
        assertTrue(C.constellations.all { it.rank in 1..3 })
    }

    @Test
    fun `traces d'etoile en etoile`() {
        for (constellation in C.constellations) for (line in constellation.lines) {
            assertTrue(constellation.name, line.size >= 2 && line.all { it in 0 until C.size })
            // Deux étoiles reliées sont voisines : aucun indice ne part à l'autre bout du ciel.
            line.toList().zipWithNext { a, b ->
                val dot = (0..2).sumOf { (C.directions[3 * a + it] * C.directions[3 * b + it]).toDouble() }
                assertTrue("${constellation.name} ${C.designation(a)} ${C.designation(b)}", a != b && dot > 0.85)
            }
        }
        assertTrue(names("Ori").containsAll(setOf("Bételgeuse", "Rigel", "Bellatrix", "Saïph", "Alnitak", "Alnilam", "Mintaka")))
        assertTrue(names("UMa").containsAll(setOf("Dubhe", "Mérak", "Phecda", "Mégrez", "Alioth", "Mizar", "Alkaïd")))
        assertEquals("Ori", C.constellations[C.constellation[star("Rigel")].toInt()].symbol)
    }

    @Test
    fun `couleurs, temperatures et rayons`() {
        fun channels(kelvin: Float) = blackbodyColor(kelvin).let { listOf(it shr 16 and 255, it shr 8 and 255, it and 255) }
        assertTrue(channels(6500f).all { it >= 240 }) // blanc du jour
        val (r, g, b) = channels(3000f)
        assertTrue(r == 255 && g in 160..190 && b in 80..130)
        val (hotR, _, hotB) = channels(12000f)
        assertTrue(hotB == 255 && hotR < 215)
        assertEquals(SUN_TEMPERATURE, starTemperature(0.656f), 100f) // B-V du Soleil
        assertEquals(1f, starRadius(1f, SUN_TEMPERATURE), 0.001f)
        // Rayons mesurés par interférométrie.
        for ((name, radius) in listOf("Sirius" to 1.71f, "Véga" to 2.5f, "Arcturus" to 25.4f, "Aldébaran" to 44f, "Rigel" to 79f)) {
            assertTrue("$name ${C.radius(star(name))}", C.radius(star(name)) / radius in 0.6f..1.6f)
        }
        assertTrue(C.radius(star("Bételgeuse")) > 300)
    }
}
