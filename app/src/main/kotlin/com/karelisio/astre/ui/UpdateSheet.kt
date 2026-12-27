package com.karelisio.astre.ui

import android.text.format.Formatter
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.karelisio.astre.R
import com.karelisio.astre.update.Release
import com.karelisio.astre.update.Stage
import com.karelisio.astre.update.Updater

/** La mise à jour proposée. `onHide` ferme le panneau : un téléchargement continue ; `onLater` la remet à plus tard. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UpdateSheet(updater: Updater, animate: Boolean, onLater: () -> Unit, onHide: () -> Unit) {
    val release = updater.release ?: return
    val context = LocalContext.current
    val view = LocalView.current
    LifecycleResumeEffect(updater.stage) {
        // De retour des réglages, l'autorisation accordée.
        if (updater.stage == Stage.Locked && Access.INSTALL.isGranted(context)) updater.install()
        onPauseOrDispose {}
    }
    val idle = updater.stage.let { it is Stage.Offered || it is Stage.Locked || it is Stage.Failed }
    ModalBottomSheet({ if (idle) onLater() else onHide() }, sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))) {
        RedNightBars()
        UpdatePanel(
            release, updater.stage, { updater.received }, animate,
            onInstall = {
                view.feel(HapticFeedbackConstants.CONFIRM)
                updater.install()
            },
            onAllow = { context.show(Access.INSTALL.settings(context)) }, onCancel = updater::cancel, onLater = onLater,
        )
    }
}

/** L'écran de confirmation d'Android, ouvert dès qu'il le demande et que l'appli est à l'écran, même panneau fermé. */
@Composable
internal fun ConfirmInstall(updater: Updater) {
    val context = LocalContext.current
    val stage = updater.stage
    LifecycleResumeEffect(stage) {
        if (stage is Stage.Confirming && stage !== opened) {
            opened = stage
            context.show(stage.intent)
        }
        onPauseOrDispose {}
    }
}

/** Demande déjà ouverte : revenir sans répondre ne doit pas la rouvrir en boucle. */
private var opened: Stage? = null

/** `received` : octets reçus, lus en dessinant. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun UpdatePanel(
    release: Release, stage: Stage, received: () -> Long, animate: Boolean, onInstall: () -> Unit, onAllow: () -> Unit, onCancel: () -> Unit, onLater: () -> Unit,
) {
    val context = LocalContext.current
    val type = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    val size = release.apk?.size ?: 0
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedContent(stage, Modifier.weight(1f, fill = false), { fadeIn() togetherWith fadeOut() }, Alignment.TopCenter, contentKey = { it::class }) { stage ->
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
                when (stage) {
                    Stage.Downloading -> Progress(received, size, animate)
                    Stage.Installing, is Stage.Confirming -> Box(Modifier.padding(16.dp).size(200.dp), Alignment.Center) {
                        if (animate) LoadingIndicator(Modifier.size(112.dp), color = colors.tertiary) else AccessArt(Access.INSTALL, true, false, Modifier.size(180.dp))
                    }
                    else -> AccessArt(Access.INSTALL, false, animate && stage !is Stage.Failed, Modifier.padding(bottom = 8.dp).size(if (stage == Stage.Offered) 168.dp else 200.dp))
                }
                Text(
                    when (stage) {
                        Stage.Offered -> stringResource(R.string.update_title, "${release.version}")
                        Stage.Locked -> stringResource(R.string.update_locked_title)
                        Stage.Downloading -> stringResource(R.string.update_downloading, "${release.version}")
                        Stage.Installing -> stringResource(R.string.update_installing)
                        is Stage.Confirming -> stringResource(R.string.update_confirm_title)
                        is Stage.Failed -> stringResource(R.string.update_failed)
                    },
                    Modifier.semantics {
                        heading()
                        if (stage != Stage.Offered) liveRegion = LiveRegionMode.Polite
                    },
                    color = colors.onSurface, style = type.headlineMedium, textAlign = TextAlign.Center,
                )
                when (stage) {
                    Stage.Offered -> {
                        Text(Formatter.formatShortFileSize(context, size), color = colors.tertiary, style = type.titleMedium)
                        Markdown(release.notes, Modifier.fillMaxWidth().padding(top = 8.dp))
                    }
                    Stage.Downloading -> Received(received, size)
                    else -> Text(
                        stringResource(
                            when (stage) {
                                Stage.Locked -> R.string.access_install_text
                                is Stage.Confirming -> R.string.update_confirm
                                is Stage.Failed -> stage.trouble.text
                                else -> R.string.update_installing_text
                            },
                        ),
                        color = colors.onSurfaceVariant, style = type.bodyLarge.copy(lineBreak = LineBreak.Heading), textAlign = TextAlign.Center,
                    )
                }
            }
        }
        val main = when (stage) {
            Stage.Offered -> R.string.update_install to onInstall
            Stage.Locked -> R.string.access_allow to onAllow
            is Stage.Confirming -> R.string.update_confirm_open to { context.show(stage.intent) }
            is Stage.Failed -> if (stage.trouble.retry) R.string.camera_retry to onInstall else null
            else -> null
        }
        if (main != null) Button(main.second, ButtonDefaults.shapes(), Modifier.padding(top = 20.dp).fillMaxWidth().heightIn(min = 56.dp)) { Text(stringResource(main.first), style = type.titleMedium) }
        val other = when (stage) {
            Stage.Offered, Stage.Locked -> R.string.update_later to onLater
            Stage.Downloading -> R.string.cancel to onCancel
            is Stage.Failed -> R.string.close to onLater
            else -> null
        }
        if (other != null) OutlinedButton(other.second, ButtonDefaults.shapes(), Modifier.padding(top = if (main == null) 20.dp else 8.dp).fillMaxWidth().heightIn(min = 56.dp)) {
            Text(stringResource(other.first), style = type.titleMedium)
        }
    }
}

/** L'anneau ondule autour de l'étoile qui arrive. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Progress(received: () -> Long, size: Long, animate: Boolean) {
    val part by animateFloatAsState((received().toFloat() / size.coerceAtLeast(1)).coerceIn(0f, 1f), WavyProgressIndicatorDefaults.ProgressAnimationSpec)
    val stroke = with(LocalDensity.current) { Stroke(10.dp.toPx(), cap = StrokeCap.Round) }
    Box(Modifier.padding(bottom = 8.dp).size(216.dp), Alignment.Center) {
        CircularWavyProgressIndicator(
            { part }, Modifier.size(216.dp), color = MaterialTheme.colorScheme.tertiary, trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            stroke = stroke, trackStroke = stroke, amplitude = { if (animate && it in .02f.. .98f) 1f else 0f }, wavelength = 38.dp,
        )
        AccessArt(Access.INSTALL, false, animate, Modifier.size(148.dp))
    }
}

@Composable
private fun Received(received: () -> Long, size: Long) {
    val context = LocalContext.current
    // Le texte ne suit que les dixièmes de mégaoctet.
    val done by remember { derivedStateOf { received() / 100_000 * 100_000 } }
    Text(
        stringResource(R.string.update_received, Formatter.formatShortFileSize(context, done), Formatter.formatShortFileSize(context, size)),
        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleMedium,
    )
}

/** Après une mise à jour, une seule fois. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NewsSheet(news: Release, animate: Boolean, onShown: () -> Unit, onDismiss: () -> Unit) {
    LaunchedEffect(news) { onShown() }
    ModalBottomSheet(onDismiss, sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))) {
        RedNightBars()
        NewsPanel(news, animate, onDismiss)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun NewsPanel(news: Release, animate: Boolean, onDismiss: () -> Unit) {
    val type = MaterialTheme.typography
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
            Box {
                AccessArt(Access.INSTALL, true, animate, Modifier.size(168.dp))
                GrantedMark(true, animate, Modifier.align(Alignment.BottomEnd).size(48.dp))
            }
            Text(
                stringResource(R.string.news_title, "${news.version}"), Modifier.padding(top = 8.dp).semantics { heading() },
                color = MaterialTheme.colorScheme.onSurface, style = type.headlineMedium, textAlign = TextAlign.Center,
            )
            if (news.notes.isNotBlank()) Markdown(news.notes, Modifier.fillMaxWidth().padding(top = 8.dp))
        }
        Button(onDismiss, ButtonDefaults.shapes(), Modifier.padding(top = 20.dp).fillMaxWidth().heightIn(min = 56.dp)) { Text(stringResource(R.string.news_close), style = type.titleMedium) }
    }
}
