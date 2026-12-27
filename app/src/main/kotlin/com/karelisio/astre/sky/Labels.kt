package com.karelisio.astre.sky

import kotlin.math.exp

/**
 * Noms sans chevauchement. À chaque image, [place] les reçoit du plus important au moins important ; un nom qui en gêne un
 * autre s'efface en douceur. Un nom déjà affiché garde sa place un peu plus longtemps, ce qui évite les clignotements.
 */
class Labels(count: Int, val margin: Float, private val animate: Boolean) {
    private val shown = FloatArray(count)
    private val lastFrame = IntArray(count) { -2 }
    private val boxes = FloatArray(4 * 160)
    private val owners = IntArray(boxes.size / 4)
    private var size = 0
    private var frame = 0
    private var ease = 1f

    fun begin(seconds: Float) {
        size = 0
        frame++
        ease = if (animate) 1 - exp(-seconds / .12f) else 1f
    }

    /** Zone interdite aux noms qui suivent. */
    fun reserve(left: Float, top: Float, right: Float, bottom: Float, owner: Int = -1) {
        if (size == boxes.size) return
        owners[size / 4] = owner
        boxes[size++] = left
        boxes[size++] = top
        boxes[size++] = right
        boxes[size++] = bottom
    }

    /** Opacité à donner maintenant au nom `id`, qui voudrait l'opacité `wanted`. */
    fun place(id: Int, left: Float, top: Float, right: Float, bottom: Float, wanted: Float): Float {
        if (lastFrame[id] != frame - 1) shown[id] = 0f
        lastFrame[id] = frame
        val slack = if (shown[id] > .05f) -margin else margin
        val free = wanted > 0 && size < boxes.size && isFree(left - slack, top - slack, right + slack, bottom + slack)
        if (free) reserve(left, top, right, bottom, id)
        shown[id] += ((if (free) wanted else 0f) - shown[id]) * ease
        return shown[id]
    }

    /** Le nom `id` était-il invisible à l'image précédente ? */
    fun isHidden(id: Int) = lastFrame[id] != frame - 1 || shown[id] < .02f

    /** Le nom affiché sous ce point, ou -1. */
    fun at(x: Float, y: Float): Int {
        for (i in 0 until size step 4) {
            val hit = x > boxes[i] - margin && x < boxes[i + 2] + margin && y > boxes[i + 1] - margin && y < boxes[i + 3] + margin
            if (hit && owners[i / 4] >= 0 && shown[owners[i / 4]] > .1f) return owners[i / 4]
        }
        return -1
    }

    /** Rien n'est-il encore placé dans cette zone ? `id` : nom à ne pas compter ; -2 pour tout compter, zones de l'habillage comprises. */
    fun isFree(left: Float, top: Float, right: Float, bottom: Float, id: Int = -2): Boolean {
        for (i in 0 until size step 4) {
            if (owners[i / 4] == id) continue
            if (left < boxes[i + 2] && right > boxes[i] && top < boxes[i + 3] && bottom > boxes[i + 1]) return false
        }
        return true
    }
}
