package com.karelisio.astre.sky

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.atan
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.tan

/**
 * L'objectif d'un appareil photo et l'image qu'il donne, d'après ce que déclare le téléphone. `focal`, `sensorWidth` : distance focale
 * et largeur du capteur, en millimètres, pour `sensorPixels` pixels de large ; `active` : zone du capteur qui sert, dont l'image garde
 * le plus grand rectangle centré à ses proportions ; `image` : sa taille ; `zooms` : grossissements possibles.
 *
 * shortcut: l'axe optique est supposé au centre et les bords sans distorsion, à revoir avec LENS_INTRINSIC_CALIBRATION si l'écart se voit.
 */
class Lens(
    focal: Float, sensorWidth: Float, sensorPixels: Int, activeWidth: Int, activeHeight: Int, private val imageWidth: Int, private val imageHeight: Int,
    private val zooms: ClosedFloatingPointRange<Float>,
) {
    /** Distance focale, en pixels de l'image. */
    private val focal = focal / sensorWidth * sensorPixels * max(imageWidth / activeWidth.toFloat(), imageHeight / activeHeight.toFloat())

    /** Vrai si l'image doit tourner d'un quart de tour pour être droite à l'écran. */
    var turned = true

    /** Tangente du demi-angle vu par le grand côté de l'écran, que l'image remplit en débordant, sans zoom. */
    private fun reach(width: Float, height: Float): Float {
        val fill = if (turned) max(width / imageHeight, height / imageWidth) else max(width / imageWidth, height / imageHeight)
        return max(width, height) / 2 / (focal * fill)
    }

    /** Angle vu par le grand côté de l'écran, en degrés. */
    fun field(width: Float, height: Float, zoom: Float) = 2 * atan(reach(width, height) / zoom) * DEGREES

    /** Le grossissement permis le plus proche : par l'appareil, et par les champs que le ciel sait montrer. */
    fun limit(zoom: Float, width: Float, height: Float): Float {
        val reach = reach(width, height)
        val least = max(zooms.start, reach / tan(MAX_FIELD / 2 / DEGREES))
        return zoom.coerceIn(least, max(least, zooms.endInclusive.coerceAtMost(reach / tan(MIN_FIELD / 2 / DEGREES))))
    }
}

/** Le passage du ciel dessiné à l'image de l'appareil photo : [view] prend peu à peu le champ et la projection de l'objectif. */
class Immersion(private val view: Viewpoint) {
    /** L'objectif dont l'image arrive, ou null : le ciel dessiné revient. */
    var lens by mutableStateOf<Lens?>(null)

    /** De 0, le ciel dessiné, à 1, l'image. */
    var amount by mutableFloatStateOf(0f)
        private set

    /** Avancement du geste retour, de 0 à 1 : le ciel dessiné revient déjà un peu sous le doigt. */
    var retreat = 0f
    var zoom by mutableFloatStateOf(1f)
        private set
    private var last: Lens? = null
    private var progress = 0f

    /** Champ à retrouver en sortant. */
    private var ownField = 0f

    /** Deux doigts grossissent l'image et le ciel ensemble ; sans image, le ciel seul. */
    fun pinch(factor: Float) {
        val lens = lens
        if (lens != null) zoom = lens.limit(zoom * factor, view.width, view.height)
        else if (progress > 0) ownField /= factor
        else view.field /= factor
    }

    fun advance(seconds: Float, animate: Boolean) {
        val lens = lens
        if (lens == null && progress == 0f) return
        if (lens != null && progress == 0f) {
            ownField = view.field
            zoom = 1f
        }
        if (lens != null) last = lens
        val step = if (animate) seconds / .7f else 1f
        progress = (if (lens == null) progress - step else progress + step).coerceIn(0f, 1f)
        val wanted = progress * progress * (3 - 2 * progress) * (1 - .4f * retreat)
        // En partant, la vue ne revient pas en avant quand le geste est relâché.
        amount = if (lens == null) min(amount, wanted) else wanted
        view.bend = 1 - amount
        view.field = ownField.pow(1 - amount) * last!!.field(view.width, view.height, zoom).pow(amount)
    }
}
