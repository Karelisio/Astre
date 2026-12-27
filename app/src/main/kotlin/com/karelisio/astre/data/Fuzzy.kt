package com.karelisio.astre.data

import java.text.Normalizer
import kotlin.math.min

private val Accents = Regex("\\p{M}+")
private val Separators = Regex("[^\\p{L}\\p{N}]+")
private val Ligatures = mapOf("œ" to "oe", "æ" to "ae", "ß" to "ss", "ø" to "o", "ł" to "l", "đ" to "d", "ı" to "i")

/** Forme de comparaison : minuscules sans accent, mots séparés par une espace, « St » et « Ste » en toutes lettres. */
fun fold(text: String): String {
    // Les apostrophes tournées de GeoNames comptent parfois comme des lettres.
    var plain = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFKD).replace(Accents, "").replace(Separators, " ").trim()
    for ((from, to) in Ligatures) plain = plain.replace(from, to)
    return if ("st" !in plain) plain else plain.split(' ').joinToString(" ") { if (it == "st") "saint" else if (it == "ste") "sainte" else it }
}

/**
 * Note de ressemblance entre ce qui est tapé et un nom, tous deux passés par [fold] : 0 identique, 1 le nom commence ainsi,
 * 2 un de ses mots commence ainsi, 3 et plus avec des fautes de frappe. Null si rien ne se ressemble.
 */
fun match(query: String, name: String): Int? {
    if (query.isEmpty()) return null
    if (name == query) return 0
    if (name.startsWith(query)) return 1
    if (name.contains(" $query")) return 2
    val allowed = if (query.length < 4) 0 else if (query.length < 8) 1 else 2
    if (allowed == 0) return null
    var best = allowed + 1
    var start = 0
    while (start >= 0) {
        best = min(best, typos(query, name, start, best - 1))
        start = name.indexOf(' ', start).let { if (it < 0) it else it + 1 }
    }
    return if (best <= allowed) 2 + best else null
}

/** Fautes (lettre oubliée, en trop, changée, ou deux lettres inversées) entre `query` et le début de `name` lu à partir de `start`. */
private fun typos(query: String, name: String, start: Int, limit: Int): Int {
    val length = min(name.length - start, query.length + limit)
    if (length < query.length - limit) return limit + 1
    var older = IntArray(length + 1)
    var previous = IntArray(length + 1) { it }
    var current = IntArray(length + 1)
    for (i in 1..query.length) {
        current[0] = i
        var least = i
        for (j in 1..length) {
            val same = query[i - 1] == name[start + j - 1]
            var cost = min(min(previous[j], current[j - 1]) + 1, previous[j - 1] + if (same) 0 else 1)
            if (i > 1 && j > 1 && query[i - 1] == name[start + j - 2] && query[i - 2] == name[start + j - 1]) cost = min(cost, older[j - 2] + 1)
            current[j] = cost
            least = min(least, cost)
        }
        if (least > limit) return limit + 1
        val free = older
        older = previous
        previous = current
        current = free
    }
    return previous.min()
}
