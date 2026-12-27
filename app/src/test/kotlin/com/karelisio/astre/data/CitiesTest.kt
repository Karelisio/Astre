package com.karelisio.astre.data

import com.karelisio.astre.astro.Place
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CitiesTest {
    private val cities = Cities(File("src/main/assets/villes.bin").inputStream())

    private fun first(query: String) = cities.search(query).firstOrNull()?.name

    @Test
    fun `accents, casse, tirets et Saint ne comptent pas`() {
        assertEquals("saint etienne", fold("St-Étienne"))
        assertEquals("sainte foy les lyon", fold("Ste Foy-lès-Lyon"))
        assertEquals("α1 centauri", fold("α¹ Centauri"))
        assertEquals("coeur de charles", fold("Cœur de Charles"))
        assertEquals("Saint-Étienne", first("st etienne"))
        assertEquals("Grenoble", first("GRENO"))
        assertEquals("Villeneuve-d'Ascq", first("villeneuve d ascq"))
    }

    @Test
    fun `les noms francais et etrangers menent a la meme ville`() {
        for ((query, name) in listOf("londres" to "Londres", "london" to "Londres", "geneve" to "Genève", "pekin" to "Pékin", "caire" to "Le Caire")) {
            assertEquals(name, first(query))
        }
        assertEquals("Royaume-Uni", cities.search("londres")[0].detail)
        assertEquals("Auvergne-Rhône-Alpes", cities.search("grenoble")[0].detail)
    }

    @Test
    fun `les fautes de frappe sont bornees`() {
        assertEquals("Marseille", first("marseile"))
        assertEquals("Grenoble", first("grenolbe"))
        assertEquals("Strasbourg", first("strassbourgg"))
        assertNotNull(match("centaurre", "alpha du centaure"))
        assertNull(match("lyno", "nantes"))
        assertNull(match("pau", "paris"))
        assertNull(match("", "paris"))
        assertTrue(cities.search("xyzxyzxyz").isEmpty())
        // Un nom exact passe toujours avant une ville plus grande au nom voisin.
        assertEquals("Pau", first("pau"))
    }

    @Test
    fun `villes utiles et homonymes distingues`() {
        assertTrue(File("src/main/assets/villes.bin").length() < 400_000)
        assertTrue(cities.all.none { it.name.startsWith("Paris ") || it.name.contains("Kreis") })
        assertEquals("Grenoble", cities.nearest(Place(45.19, 5.72))?.name)
        assertNull(cities.nearest(Place(-48.9, -123.4)))
        val same = cities.search("Saint-Priest").filter { it.name == "Saint-Priest" }
        assertEquals(same.size, same.map { it.detail }.toSet().size)
    }
}
