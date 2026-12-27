package com.karelisio.astre

import androidx.compose.runtime.Composable
import com.github.takahirom.roborazzi.captureRoboImage
import com.karelisio.astre.sky.SkyAssets
import com.karelisio.astre.ui.theme.AstreTheme
import java.io.File
import javax.imageio.ImageIO
import org.junit.Assert.assertTrue
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Long à charger : partagé par toutes les captures. */
val TestAssets by lazy { SkyAssets(RuntimeEnvironment.getApplication()) }

/** Le même téléphone en demi-définition, pour les films : le ciel se peint bien plus vite. */
const val HALF = "fr-rFR-w411dp-h891dp-port-hdpi"

/** Téléphone simulé commun à toutes les captures. SDK 35 : le plus récent que Robolectric fait tourner sur le JDK 17 de la CI. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "fr-rFR-w411dp-h891dp-port-xxhdpi")
abstract class CaptureTest {

    protected enum class Variant(val suffix: String) { LIGHT("clair"), DARK("sombre"), RED("nuit-rouge"), LARGE("police-1.5") }

    /** Écrit build/captures/[name]-{clair,sombre,nuit-rouge,police-1.5}.png, sans couleurs dynamiques. */
    protected fun captureVariants(name: String, vararg variants: Variant = Variant.entries.toTypedArray(), content: @Composable () -> Unit) {
        for (variant in variants) {
            val file = capture(
                "$name-${variant.suffix}", variant == Variant.DARK, variant == Variant.RED, if (variant == Variant.LARGE) 1.5f else 1f, content,
            )
            if (variant != Variant.RED) continue
            val pixels = ImageIO.read(file).run { getRGB(0, 0, width, height, null, 0, width) }
            assertTrue("Vert ou bleu visible en nuit rouge", pixels.all { it and 0xFFFF == 0 })
        }
    }

    private fun capture(
        name: String,
        dark: Boolean,
        redNight: Boolean,
        fontScale: Float,
        content: @Composable () -> Unit,
    ): File {
        RuntimeEnvironment.setQualifiers(if (dark) "+night" else "+notnight")
        RuntimeEnvironment.setFontScale(fontScale)
        val file = File("build/captures/$name.png")
        captureRoboImage(file) { AstreTheme(redNight, dynamicColor = false, content) }
        return file
    }
}
