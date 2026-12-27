package com.karelisio.astre.astro

import java.io.File
import java.time.Instant

val Places = mapOf(
    "Grenoble" to Place(45.1885, 5.7245),
    "Sydney" to Place(-33.8688, 151.2093),
    "Reykjavik" to Place(64.1466, -21.9426),
    "Quito" to Place(-0.1807, -78.4678),
)
val Grenoble = Places.getValue("Grenoble")
val Reykjavik = Places.getValue("Reykjavik")

/** Lignes d'un fichier de référence, sans commentaires ni en-tête. */
fun reference(name: String): List<List<String>> =
    File("src/test/resources/$name").readLines().filterNot { it.startsWith("#") }.drop(1).map { it.split(',') }

/** Lit « 2026-06-21T22:00Z », avec ou sans Z. */
fun utc(text: String): Instant = Instant.parse(text.removeSuffix("Z").let { if (it.length == 16) "$it:00Z" else "${it}Z" })

fun body(name: String) = SolarBody.valueOf(name.uppercase())

val TestCatalog = Catalog { File("src/main/assets/$it").inputStream() }

/** Rang d'une étoile d'après son nom propre ou sa désignation. */
fun star(name: String): Int =
    (0 until TestCatalog.size).first { TestCatalog.properName(it) == name || TestCatalog.designation(it) == name }

/** Écart maximal de chaque famille, affiché pour suivre la précision réelle. */
class Worst(private val title: String) {
    private val worst = sortedMapOf<String, Pair<Double, String>>()

    fun add(family: String, gap: Double, case: String) {
        if (gap > (worst[family]?.first ?: -1.0)) worst[family] = gap to case
    }

    fun of(family: String) = worst.getValue(family).first

    fun max() = worst.values.maxOf { it.first }

    fun print() = worst.forEach { (family, w) -> println("ECART $title, $family : ${"%.5f".format(w.first)} (${w.second})") }
}
