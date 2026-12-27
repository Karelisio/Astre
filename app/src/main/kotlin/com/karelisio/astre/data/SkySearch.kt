package com.karelisio.astre.data

import com.karelisio.astre.astro.Catalog
import com.karelisio.astre.astro.SolarBody
import com.karelisio.astre.astro.Target

private val Greek = "αβγδεζηθικλμνξοπρστυφχψω".toList().zip(
    "alpha beta gamma delta epsilon zeta eta theta iota kappa lambda mu nu xi omicron pi rho sigma tau upsilon phi chi psi omega".split(' '),
).toMap()

/** [fold], avec les lettres grecques en toutes lettres et sans numéro de composante : « α¹ Centauri » devient « alpha centauri ». */
internal fun foldStar(text: String): String {
    val spelled = buildString {
        for (c in text.lowercase()) if (c in Greek) append(Greek[c]).append(' ') else if (c !in "⁰¹²³⁴⁵⁶⁷⁸⁹") append(c)
    }
    return fold(spelled)
}

/** Recherche par nom dans le ciel, avec fautes et sans accents. Longue à créer et à parcourir : hors du fil principal. */
class SkySearch(catalog: Catalog) {
    private class Entry(val target: Target, val names: List<String>, val rank: Float)

    // Du plus connu au moins connu : à ressemblance égale, cet ordre départage.
    private val entries = buildList {
        for (body in SolarBody.entries) add(Entry(Target.Body(body), listOf(fold(body.label)), -10f))
        add(Entry(Target.Iss, listOf("iss", "station spatiale internationale"), -10f))
        catalog.constellations.forEachIndexed { i, it -> add(Entry(Target.Figure(i), listOf(fold(it.name), fold(it.latinName)).distinct(), 2f * it.rank - 2.5f)) }
        for (star in 0 until catalog.size) {
            val proper = catalog.properName(star)
            val designation = catalog.designation(star)
            if (proper == null && designation.startsWith("HR ")) continue
            add(Entry(Target.Star(star), listOfNotNull(proper?.let(::fold), foldStar(designation)), catalog.magnitude[star] + if (proper == null) 1 else 0))
        }
    }.sortedBy { it.rank }

    fun search(text: String): List<Target> {
        val query = foldStar(text)
        return entries.mapNotNull { entry -> entry.names.mapNotNull { match(query, it) }.minOrNull()?.let { entry.target to it } }
            // Dès qu'un nom colle, les approximations ne feraient que du bruit.
            .let { found -> if (found.any { it.second < 3 }) found.filter { it.second < 3 } else found }
            .sortedBy { it.second }.take(30).map { it.first }
    }
}
