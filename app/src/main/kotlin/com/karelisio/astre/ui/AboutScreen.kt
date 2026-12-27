package com.karelisio.astre.ui

import android.content.res.AssetManager
import android.view.HapticFeedbackConstants
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import com.karelisio.astre.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Une source de l'appli, telle que le README la décrit : « Nom (fichier) : détails ». */
internal class Credit(val name: String, val details: String)

/** La section « Sources et licences » du README, copiée dans `sources.md` à la construction. */
internal fun sources(assets: AssetManager) = blocks(assets.open("sources.md").bufferedReader().use { it.readText() }).filter { it.mark == Mark.BULLET }.map {
    Credit(it.text.substringBefore(" : ").substringBefore(" (").replace("`", ""), it.text.substringAfter(" : ").replaceFirstChar(Char::uppercase))
}

/** Écran de détail, avec son titre et de quoi revenir. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun Page(title: String, onClose: () -> Unit, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.background(MaterialTheme.colorScheme.surface).verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding()) {
        CloseButton(R.drawable.ic_back, onClose)
        Column(Modifier.widthIn(max = 640.dp).align(Alignment.CenterHorizontally).padding(bottom = 32.dp)) {
            Text(
                title, Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 12.dp).semantics { heading() },
                color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.displaySmallEmphasized.copy(lineBreak = LineBreak.Heading),
            )
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun CloseButton(@DrawableRes icon: Int, onClose: () -> Unit) = IconButton(onClose, IconButtonDefaults.shapes(), Modifier.padding(start = 12.dp, top = 12.dp).size(48.dp)) {
    Icon(painterResource(icon), stringResource(R.string.back), tint = MaterialTheme.colorScheme.onSurface)
}

@Composable
internal fun AboutScreen(version: String, build: Long, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val assets = LocalContext.current.assets
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val sources = remember { sources(assets) }
    val licences = remember { assets.list("licences").orEmpty().sortedBy { it.lowercase() } }
    Page(stringResource(R.string.app_name), onClose, modifier) {
        Text(stringResource(R.string.about_version, version, build), Modifier.padding(horizontal = 24.dp), color = colors.tertiary, style = type.titleMedium)
        Text(stringResource(R.string.about_text), Modifier.padding(horizontal = 24.dp, vertical = 12.dp), color = colors.onSurface, style = type.bodyLarge)
        Text(inline("[github.com/Karelisio/Astre](https://github.com/Karelisio/Astre)", colors.primary), Modifier.padding(horizontal = 24.dp).heightIn(min = 32.dp), style = type.titleMedium)

        Title(stringResource(R.string.about_privacy))
        Markdown(stringResource(R.string.about_privacy_text), Modifier.padding(horizontal = 24.dp, vertical = 12.dp))

        Title(stringResource(R.string.about_sources))
        Spacer(Modifier.size(8.dp))
        for (source in sources) Fold(source.name) {
            Text(inline(source.details, colors.primary), color = colors.onSurfaceVariant, style = type.bodyLarge)
        }

        Title(stringResource(R.string.about_licences))
        Spacer(Modifier.size(8.dp))
        for (file in licences) Fold(file.removeSuffix(".txt")) {
            val text by produceState<List<String>>(emptyList()) {
                value = withContext(Dispatchers.IO) { assets.open("licences/$file").bufferedReader().use { it.readText() } }.trim().split(Regex("\\r?\\n\\s*\\r?\\n"))
            }
            SelectionContainer {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Les retours à la ligne d'origine, faits pour 80 colonnes, hacheraient le texte.
                    for (paragraph in text) Text(paragraph.replace(Regex("\\s+"), " ").trim(), color = colors.onSurfaceVariant, style = type.bodySmall)
                }
            }
        }
    }
}

/** Une ligne qui se déplie. */
@Composable
private fun Fold(title: String, content: @Composable () -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val view = LocalView.current
    val turn by animateFloatAsState(if (open) 90f else 0f, MaterialTheme.motionScheme.fastSpatialSpec())
    val colors = MaterialTheme.colorScheme
    val state = stringResource(if (open) R.string.about_open else R.string.about_closed)
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button) {
            view.feel(HapticFeedbackConstants.CONTEXT_CLICK)
            open = !open
        }.semantics { stateDescription = state }.heightIn(min = 52.dp).padding(horizontal = 24.dp, vertical = 8.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(1f), color = if (open) colors.tertiary else colors.onSurface, style = MaterialTheme.typography.titleMedium)
        Icon(painterResource(R.drawable.ic_more), null, Modifier.size(20.dp).rotate(turn), tint = colors.onSurfaceVariant)
    }
    AnimatedVisibility(open) { Box(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 16.dp)) { content() } }
}
