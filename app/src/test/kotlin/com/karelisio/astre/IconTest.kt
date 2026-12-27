package com.karelisio.astre

import android.content.Context
import android.graphics.Color
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color.Companion.White
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Test
import org.robolectric.RuntimeEnvironment

class IconTest : CaptureTest() {
    /** Icône en grand, à 48 dp (masque rond puis carré), et monochrome teintée. */
    @Test
    fun icone() {
        val context: Context = RuntimeEnvironment.getApplication()
        val icon = context.getDrawable(R.mipmap.ic_launcher) as AdaptiveIconDrawable
        captureRoboImage("build/captures/icone.png") {
            Canvas(Modifier.size(400.dp, 200.dp).background(White)) {
                drawIntoCanvas {
                    val canvas = it.nativeCanvas
                    fun box(x: Int, y: Int, side: Int) = Rect(
                        x.dp.roundToPx(), y.dp.roundToPx(), (x + side).dp.roundToPx(), (y + side).dp.roundToPx(),
                    )
                    icon.bounds = box(20, 20, 160)
                    icon.draw(canvas)
                    icon.bounds = box(210, 76, 48)
                    icon.draw(canvas)
                    canvas.save()
                    canvas.clipPath(Path().apply { addOval(RectF(box(210, 12, 48)), Path.Direction.CW) })
                    icon.bounds = box(210, 12, 48)
                    icon.draw(canvas)
                    canvas.restore()
                    icon.monochrome!!.run {
                        setTint(Color.rgb(20, 60, 120))
                        bounds = box(280, 48, 104)
                        draw(canvas)
                    }
                }
            }
        }
    }
}
