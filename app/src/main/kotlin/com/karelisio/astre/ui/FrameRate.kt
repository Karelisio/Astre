package com.karelisio.astre.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt

private const val WINDOW = 500_000_000L

/** Images du ciel vraiment dessinées chaque seconde, mesurées sur une demi-seconde. Rien n'est alloué par image. */
internal class FrameRate {
    var perSecond by mutableIntStateOf(0)
        private set
    private var last = 0L
    private var start = 0L
    private var count = 0

    /** Une image dessinée ; `nanos` : son heure. La même image redessinée ne compte qu'une fois. */
    fun drawn(nanos: Long) {
        if (nanos == last) return
        if (start == 0L || nanos - last > 2 * WINDOW) {
            // Première image, ou retour après une absence.
            start = nanos
            count = 0
        } else {
            count++
        }
        last = nanos
        if (nanos - start < WINDOW) return
        perSecond = (count * 1e9f / (nanos - start)).roundToInt()
        start = nanos
        count = 0
    }
}
