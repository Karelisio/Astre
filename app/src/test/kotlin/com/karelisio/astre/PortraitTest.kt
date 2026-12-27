package com.karelisio.astre

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import com.karelisio.astre.astro.Grenoble
import com.karelisio.astre.astro.Sky
import com.karelisio.astre.astro.SolarBody
import com.karelisio.astre.astro.Target
import com.karelisio.astre.astro.star
import com.karelisio.astre.sky.PortraitPainter
import com.karelisio.astre.sky.PortraitPainter.Companion.STILL
import com.karelisio.astre.ui.theme.LocalRedNight
import java.time.Instant
import org.junit.Assert.assertTrue
import org.junit.Test

/** Les portraits, côte à côte. */
class PortraitTest : CaptureTest() {
    @Test
    fun planche() {
        val sky = Sky(Instant.parse("2027-05-13T20:30:00Z"), Grenoble)
        val targets = SolarBody.entries.map { Target.Body(it) } + listOf("Bételgeuse", "Rigel", "Arcturus").map { Target.Star(star(it)) }
        captureVariants("portraits", Variant.DARK, Variant.RED) {
            val painter = PortraitPainter(TestAssets, LocalRedNight.current)
            assertTrue(PortraitPainter(TestAssets, false).bitmap(targets[1], sky, 90).copy(Bitmap.Config.ARGB_8888, false).getPixel(58, 58) != 0)
            Canvas(Modifier.fillMaxWidth().height(548.dp).background(Color(if (LocalRedNight.current) 0xFF000000 else 0xFF0B1024))) {
                val cell = size.width / 3
                drawIntoCanvas {
                    targets.forEachIndexed { i, target -> painter.draw(it.nativeCanvas, target, sky, i % 3 * cell + 12, i / 3 * cell + 12, cell - 24, STILL) }
                }
            }
        }
    }
}
