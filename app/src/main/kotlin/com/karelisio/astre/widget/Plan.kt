package com.karelisio.astre.widget

import com.karelisio.astre.astro.NightEvent
import com.karelisio.astre.astro.SolarBody
import com.karelisio.astre.astro.Target
import com.karelisio.astre.astro.Tonight
import com.karelisio.astre.ui.isOver
import kotlin.math.abs

/** Ce que montre le widget selon sa place : la Lune ; la Lune, une phrase et un rendez-vous ; ou la nuit entière. */
internal enum class Layout { MOON, LINE, BAND }

/** `width`, `height` en dp ; `fontScale` : taille de police du téléphone, qui demande de la place. */
internal fun layoutFor(width: Float, height: Float, fontScale: Float = 1f): Layout = when {
    width < 170 -> Layout.MOON
    width < 240 || height < HEADER + GAP + bandHeight(fontScale) + 2 * MARGIN -> Layout.LINE
    else -> Layout.BAND
}

/** Marge du widget et espace entre ses parties, en dp. */
internal const val MARGIN = 12
internal const val GAP = 8
internal const val HEADER = 44

/** Hauteur d'un rendez-vous écrit sous la bande, en dp. */
internal fun rowHeight(fontScale: Float) = maxOf(52f, 40 * fontScale)

/** Taille de texte, en sp, avec laquelle `lines` lignes tiennent dans `height` dp, sans dépasser `most`. */
internal fun fitting(lines: Int, height: Float, most: Float, fontScale: Float) = minOf(most, height / (lines * 1.22f * fontScale))

/** Hauteur de la bande : une perle, un nom et une heure, puis les heures du bord. En dp. */
internal fun bandHeight(fontScale: Float) = PEARL_TOP + PEARL + 3 + 2 * lineHeight(fontScale) + 5

/** Hauteur d'une petite ligne de texte sur la bande, en dp. */
internal fun lineHeight(fontScale: Float) = 15.5f * fontScale

/** Diamètre d'une perle et sa place dans la bande, en dp. */
internal const val PEARL = 34
internal const val PEARL_TOP = 9

/** Largeur laissée à chaque perle et à son nom, en dp. */
internal fun beadWidth(fontScale: Float) = 40 + 24 * fontScale

/** Des rendez-vous à écrire sous la bande : ceux à venir qui tiennent dans `height` dp. Six au plus : une colonne de Glance garde dix enfants, dont quatre au-dessus d'eux. */
internal fun Tonight.meetings(height: Float, fontScale: Float): List<NightEvent> = coming().take((height / rowHeight(fontScale)).toInt().coerceIn(0, 6))

/** Ce qui reste à voir, dans l'ordre. */
internal fun Tonight.coming() = events.filter { !it.isOver(now) }

/** Place d'une heure sur une bande de `width` dp, dont les bouts laissent la place d'une demi-perle et de son nom. */
internal class BandScale(private val tonight: Tonight, width: Float, bead: Float) {
    val first = bead / 2
    val last = width - bead / 2

    fun x(epochMillis: Long) = first + (last - first) * ((epochMillis - tonight.arc.start).toDouble() / (tonight.arc.end - tonight.arc.start)).toFloat()
    fun time(x: Float) = tonight.arc.start + ((tonight.arc.end - tonight.arc.start) * ((x - first) / (last - first)).toDouble()).toLong()
}

/**
 * Ce qui tient sur la bande sans se chevaucher, chacun exactement à son heure : l'ISS d'abord, puis les planètes, la Lune et le reste ;
 * ce qui est passé ne garde que la place restante. Huit au plus : une boîte de Glance
 * garde dix enfants, dont le dessin et les heures du Soleil.
 */
internal fun Tonight.beads(scale: BandScale, bead: Float): List<NightEvent> {
    val kept = ArrayList<NightEvent>()
    fun rank(event: NightEvent) = when {
        event is NightEvent.Station -> 0
        event is NightEvent.Best && event.target is Target.Body -> if (event.target.body == SolarBody.MERCURY) 3 else 1
        event is NightEvent.Best -> 4
        else -> 2
    }
    for (event in events.sortedBy { rank(it) + if (it.isOver(now)) 5 else 0 }) {
        if (kept.size < 8 && kept.none { abs(scale.x(it.epochMillis) - scale.x(event.epochMillis)) < bead }) kept += event
    }
    return kept.sortedBy { it.epochMillis }
}
