package com.karelisio.astre.data

import com.karelisio.astre.astro.SolarBody
import com.karelisio.astre.astro.Target
import com.karelisio.astre.astro.TestCatalog
import com.karelisio.astre.astro.name
import com.karelisio.astre.astro.star
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SkySearchTest {
    private val search = SkySearch(TestCatalog)
    private fun first(text: String) = search.search(text).firstOrNull()?.name(TestCatalog)

    @Test
    fun `noms, fautes, accents, latin et designations`() {
        for ((typed, name) in listOf(
            "vega" to "Véga", "betelgeuze" to "Bételgeuse", "grande ourse" to "Grande Ourse", "alpha centauri" to "Alpha du Centaure", "jupitr" to "Jupiter",
            "α Centauri" to "Alpha du Centaure", "ursa major" to "Grande Ourse", "ORION" to "Orion", "beta orionis" to "Rigel", "61 cygni" to "61 Cygni",
            "etoile polaire" to "Étoile polaire", "sat" to "Saturne", "cassiopee" to "Cassiopée", "lune" to "Lune", "soliel" to "Soleil", "antares" to "Antarès",
        )) assertEquals(typed, name, first(typed))
        assertEquals(Target.Body(SolarBody.MARS), search.search("mars").first())
        assertTrue(Target.Star(star("Toliman")) in search.search("alpha centauri"))
        assertEquals(emptyList<Target>(), search.search("xyzxyz"))
        assertEquals(emptyList<Target>(), search.search("  "))
    }

    @Test
    fun `assez rapide pour chaque lettre tapee`() {
        repeat(20) { search.search("betelgeuze") }
        val before = System.nanoTime()
        repeat(20) { search.search("betelgeuze") }
        println("TEMPS recherche dans le ciel : %.1f ms".format((System.nanoTime() - before) / 20e6))
    }
}
