package com.karelisio.astre

import androidx.compose.runtime.Composable
import com.github.takahirom.roborazzi.captureRoboImage
import com.karelisio.astre.ui.theme.AstreTheme
import java.io.File
import javax.imageio.ImageIO
import org.junit.Assert.assertTrue
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Téléphone simulé commun à toutes les captures. SDK 35 : le plus récent que Robolectric fait tourner sur le JDK 17 de la CI. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "fr-w411dp-h891dp-port-xxhdpi")
abstract class CaptureTest {

    /** Écrit build/captures/[name]-{clair,sombre,nuit-rouge,police-1.5}.png, sans couleurs dynamiques. */
    protected fun captureVariants(name: String, content: @Composable () -> Unit) {
        capture("$name-clair", content = content)
        capture("$name-police-1.5", fontScale = 1.5f, content = content)
        capture("$name-sombre", dark = true, content = content)
        val red = capture("$name-nuit-rouge", redNight = true, content = content)
        val pixels = ImageIO.read(red).run { getRGB(0, 0, width, height, null, 0, width) }
        assertTrue("Vert ou bleu visible en nuit rouge", pixels.all { it and 0xFFFF == 0 })
    }

    private fun capture(
        name: String,
        dark: Boolean = false,
        redNight: Boolean = false,
        fontScale: Float = 1f,
        content: @Composable () -> Unit,
    ): File {
        RuntimeEnvironment.setQualifiers(if (dark) "+night" else "+notnight")
        RuntimeEnvironment.setFontScale(fontScale)
        val file = File("build/captures/$name.png")
        captureRoboImage(file) { AstreTheme(redNight, dynamicColor = false, content) }
        return file
    }
}
