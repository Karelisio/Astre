package com.karelisio.astre.data

import com.karelisio.astre.astro.Place
import java.io.InputStream
import java.util.Locale
import java.util.zip.GZIPInputStream
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot

/** Régions de France, d'après les codes de GeoNames. */
private val Regions = mapOf(
    "11" to "Île-de-France", "24" to "Centre-Val de Loire", "27" to "Bourgogne-Franche-Comté", "28" to "Normandie", "32" to "Hauts-de-France",
    "44" to "Grand Est", "52" to "Pays de la Loire", "53" to "Bretagne", "75" to "Nouvelle-Aquitaine", "76" to "Occitanie",
    "84" to "Auvergne-Rhône-Alpes", "93" to "Provence-Alpes-Côte d'Azur", "94" to "Corse",
)

/** `near` : grande ville voisine, donnée seulement quand deux villes de la région portent le même nom ; sinon vide. */
class City(val name: String, private val area: String, val place: Place, internal val folded: String, internal val otherFolded: String?, private val near: String) {
    /** De quoi distinguer deux homonymes : la région en France, sinon le pays. */
    val detail: String
        get() = (Regions[area.drop(2)] ?: Locale.Builder().setRegion(area.take(2)).build().getDisplayCountry(Locale.FRENCH)) +
            if (near.isEmpty()) "" else ", près de $near"

    val isFrench get() = area.startsWith("FR")
}

/** Villes de `villes.bin`, de la plus peuplée à la moins peuplée. Long à créer et à parcourir : hors du fil principal. */
class Cities(source: InputStream) {
    val all: List<City> = GZIPInputStream(source).bufferedReader().useLines { lines ->
        lines.map { line ->
            val (name, area, latitude, longitude, other) = line.split('\t')
            City(
                name, area, Place(latitude.toInt() / 100.0, longitude.toInt() / 100.0),
                fold(name), other.ifEmpty { null }?.let(::fold), line.substringAfterLast('\t'),
            )
        }.toList()
    }

    /** Les villes qui ressemblent le plus à ce qui est tapé ; à ressemblance égale, les plus peuplées. */
    fun search(text: String): List<City> {
        val query = fold(text)
        return all.mapNotNull { city ->
            listOfNotNull(match(query, city.folded), city.otherFolded?.let { match(query, it) }).minOrNull()?.let { city to it }
        }.sortedBy { it.second }.take(30).map { it.first }
    }

    /** La plus grande ville à moins de 3 km (la position n'est pas plus précise), sinon la plus proche ; null à plus de 40 km de tout. */
    fun nearest(place: Place): City? = all.firstOrNull { distance(it.place, place) < 3 }
        ?: all.minBy { distance(it.place, place) }.takeIf { distance(it.place, place) < 40 }

    /** Kilomètres, à plat : assez juste entre voisins. */
    private fun distance(a: Place, b: Place): Double {
        val east = (a.longitude - b.longitude + 540).mod(360.0) - 180
        return 111.2 * hypot(a.latitude - b.latitude, east * cos(b.latitude * PI / 180))
    }
}
