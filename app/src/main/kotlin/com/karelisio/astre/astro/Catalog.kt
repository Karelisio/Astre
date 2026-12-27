package com.karelisio.astre.astro

import java.io.InputStream
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin

/**
 * Les 88 constellations. `x`, `y`, `z` : place du nom (équatorial J2000). `lines` : tracés en indices d'étoiles du catalogue.
 * `rank` : 1 pour les plus connues, 3 pour les plus discrètes.
 */
class Constellation(
    val symbol: String,
    val name: String,
    val latinName: String,
    val rank: Int,
    val x: Float,
    val y: Float,
    val z: Float,
    val lines: Array<IntArray>,
)

/**
 * Étoiles jusqu'à la magnitude 6,5, de la plus brillante à la plus faible : l'étoile `i` occupe la case `i` de chaque tableau.
 * Fichiers produits par `tools/build_assets.py`, qui en décrit le format. `open` ouvre un asset : `Catalog(assets::open)`.
 */
class Catalog(open: (String) -> InputStream) {
    val size: Int

    /** x, y, z de chaque étoile à la suite : vecteurs unitaires, repère équatorial J2000, position en 2026.5. */
    val directions: FloatArray
    val magnitude: FloatArray

    /** Indice B-V, ou NaN. */
    val colorIndex: FloatArray

    /** Distance en parsecs, ou NaN. */
    val distance: FloatArray

    /** Rang de la constellation dans [constellations]. */
    val constellation: ByteArray

    /** Couleur ARGB ; blanche si l'indice B-V est inconnu. */
    val color: IntArray
    val constellations: List<Constellation>

    /** x, y, z du nom de chaque constellation à la suite : la direction où la regarder. */
    val centers: FloatArray
    private val names: List<String>

    init {
        val buffer = ByteBuffer.wrap(open("etoiles.bin").use { it.readBytes() })
        size = buffer.int
        directions = floats(buffer, 3 * size)
        magnitude = FloatArray(size) { buffer.short / 100f }
        colorIndex = FloatArray(size) { buffer.short.let { v -> if (v == Short.MIN_VALUE) Float.NaN else v / 1000f } }
        distance = floats(buffer, size)
        constellation = ByteArray(size).also(buffer::get)
        color = IntArray(size) { if (colorIndex[it].isNaN()) -1 else blackbodyColor(starTemperature(colorIndex[it])) }
        names = open("noms.txt").bufferedReader().useLines { it.toList() }
        constellations = open("constellations.txt").bufferedReader().useLines { rows -> rows.map(::parse).toList() }
        centers = FloatArray(3 * constellations.size) { i -> constellations[i / 3].run { if (i % 3 == 0) x else if (i % 3 == 1) y else z } }
    }

    /** Nom propre en français, ou null. */
    fun properName(star: Int): String? = names[star].substringBefore('\t').ifEmpty { null }

    /** Désignation de Bayer (« α Lyrae »), de Flamsteed (« 61 Cygni ») ou numéro de catalogue (« HR 8422 »). */
    fun designation(star: Int): String = names[star].substringAfter('\t')

    /** Température en kelvins, ou NaN. */
    fun temperature(star: Int): Float = starTemperature(colorIndex[star])

    /** Luminosité visible en luminosités solaires, sans correction de l'absorption interstellaire, ou NaN. */
    fun luminosity(star: Int): Float =
        10f.pow(0.4f * (SUN_ABSOLUTE_MAGNITUDE - magnitude[star] + 5 * log10(distance[star] / 10)))

    /** Rayon en rayons solaires, à un facteur 2 près pour les géantes rouges, ou NaN. */
    fun radius(star: Int): Float = starRadius(luminosity(star), temperature(star))

    private fun floats(buffer: ByteBuffer, count: Int) = FloatArray(count).also {
        buffer.asFloatBuffer().get(it)
        buffer.position(buffer.position() + 4 * count)
    }

    private fun parse(row: String): Constellation {
        val f = row.split('\t')
        val ra = f[4].toDouble() * PI / 180
        val dec = f[5].toDouble() * PI / 180
        return Constellation(
            f[0], f[1], f[2], f[3].toInt(),
            (cos(dec) * cos(ra)).toFloat(), (cos(dec) * sin(ra)).toFloat(), sin(dec).toFloat(),
            f[6].split(';').map { line -> line.split(',').map(String::toInt).toIntArray() }.toTypedArray(),
        )
    }

    private companion object {
        const val SUN_ABSOLUTE_MAGNITUDE = 4.85f // valeur de HYG
    }
}
