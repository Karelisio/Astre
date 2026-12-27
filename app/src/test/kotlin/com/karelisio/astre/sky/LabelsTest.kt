package com.karelisio.astre.sky

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LabelsTest {
    @Test
    fun `un cote juge libre pour un nom cache est accepte, l'habillage compte`() {
        val labels = Labels(1, 5f, animate = false)
        labels.begin(0f)
        labels.reserve(100f, 0f, 200f, 50f)
        fun free(left: Float) = labels.isFree(left - labels.margin, 10f - labels.margin, left + 40 + labels.margin, 20f + labels.margin)
        assertFalse("sous une commande", free(120f))
        assertFalse("trop près d'une commande", free(57f))
        assertEquals("refusé là aussi par place", 0f, labels.place(0, 57f, 10f, 97f, 20f, 1f), 0f)
        labels.begin(0f)
        labels.reserve(100f, 0f, 200f, 50f)
        assertTrue(free(50f))
        assertEquals(1f, labels.place(0, 50f, 10f, 90f, 20f, 1f), 0f)
    }
}
