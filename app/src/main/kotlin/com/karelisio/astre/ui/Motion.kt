package com.karelisio.astre.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

// Les gestes communs à tous les écrans. Leurs ressorts viennent d'un seul endroit : `motionScheme`, dans AstreTheme.

/** Entrée en cascade : chaque bloc monte et apparaît un peu après celui du dessus. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun Modifier.cascade(rank: Int, animate: Boolean): Modifier {
    val shown = remember { Animatable(if (animate) 0f else 1f) }
    val spec = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(Unit) {
        delay(55L * rank)
        shown.animateTo(1f, spec)
    }
    return graphicsLayer {
        alpha = shown.value.coerceIn(0f, 1f)
        translationY = (1 - shown.value) * 44.dp.toPx()
    }
}

/** Un texte en remplace un autre : l'ancien s'en va vers le haut, le nouveau monte à sa place. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun swap(up: Boolean = true): ContentTransform {
    val motion = MaterialTheme.motionScheme
    val side = if (up) 1 else -1
    return ContentTransform(
        slideInVertically(motion.fastSpatialSpec()) { side * it * 2 / 3 } + fadeIn(motion.fastEffectsSpec()),
        slideOutVertically(motion.fastSpatialSpec()) { -side * it * 2 / 3 } + fadeOut(motion.fastEffectsSpec()), sizeTransform = SizeTransform(clip = false),
    )
}

/** De 0 à 1, départ et arrivée en douceur ; borné. */
internal fun eased(x: Float) = x.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }

private val Digit = Regex("\\d|\\D+")

/** Une ligne dont les chiffres roulent quand ils changent, vers le haut s'ils grandissent. */
@Composable
internal fun Rolling(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    val parts = remember(text) { Digit.findAll(text).map { it.value }.toList() }
    val figures = style.copy(fontFeatureSettings = "tnum")
    Row(modifier.clearAndSetSemantics { this.text = AnnotatedString(text) }) {
        parts.forEachIndexed { i, part ->
            // Compté depuis la fin : les unités restent les unités quand un chiffre s'ajoute devant.
            key(parts.size - i) {
                if (part[0].isDigit()) {
                    val rises = swap(true)
                    val falls = swap(false)
                    AnimatedContent(part, transitionSpec = { if (targetState > initialState) rises else falls }) { Text(it, color = color, style = figures, maxLines = 1) }
                } else Text(part, color = color, style = figures, maxLines = 1, softWrap = false)
            }
        }
    }
}

/** Une surface que l'on touche : elle s'enfonce sous le doigt et revient d'un ressort. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun Modifier.tappable(shape: Shape, label: String? = null, onClick: () -> Unit): Modifier {
    val touches = remember { MutableInteractionSource() }
    val pressed by touches.collectIsPressedAsState()
    val scale = animateFloatAsState(if (pressed) .95f else 1f, MaterialTheme.motionScheme.fastSpatialSpec())
    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
        this.shape = shape
        clip = true
    }.clickable(touches, LocalIndication.current, onClickLabel = label, role = Role.Button, onClick = onClick)
}
