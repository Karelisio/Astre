package com.karelisio.astre.ui

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.karelisio.astre.R
import com.karelisio.astre.astro.Sky
import com.karelisio.astre.astro.Target
import com.karelisio.astre.astro.course
import com.karelisio.astre.astro.highlights
import com.karelisio.astre.astro.issCourse
import com.karelisio.astre.astro.kind
import com.karelisio.astre.astro.name
import com.karelisio.astre.data.SkySearch
import com.karelisio.astre.sky.PortraitPainter
import com.karelisio.astre.sky.SkyState
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Des résultats et la recherche à laquelle ils répondent : pendant la frappe, ils ont un temps de retard. */
internal class Answer<T>(val query: String, val list: List<T>)

/** Un résultat et où il en est : « Se lève à 23:12 ». */
internal class Found(val target: Target, val here: Here)

/** Ce qui est à voir. `now` : en ce moment ; sinon dès la nuit tombée. */
internal class Suggestions(val targets: List<Target>, val now: Boolean)

/** Recherche dans le ciel. `onTarget` reçoit l'astre choisi. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SearchSheet(state: SkyState, onTarget: (Target) -> Unit, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val sheet = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    var query by rememberSaveable { mutableStateOf("") }
    val search by produceState<SkySearch?>(null) { value = withContext(Dispatchers.Default) { SkySearch(state.assets.catalog) } }
    // Le ciel du moment où l'on ouvre la recherche.
    val suggestions by produceState<Suggestions?>(null) { value = withContext(Dispatchers.Default) { suggest(state) } }
    val found by produceState<Answer<Found>?>(null, query, search) {
        val asked = query
        value = search?.let { withContext(Dispatchers.Default) { Answer(asked, find(state, it, asked)) } }
    }
    ModalBottomSheet(onDismiss, sheetState = sheet) {
        RedNightBars()
        val view = LocalView.current
        SearchPanel(
            state, query, { query = it }, found?.takeIf { it.query.isNotBlank() }, suggestions, rememberPortraitPainter(state),
            onTarget = {
                view.feel(HapticFeedbackConstants.CONFIRM)
                onTarget(it)
                scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() }
            },
        )
    }
}

internal fun suggest(state: SkyState): Suggestions {
    val catalog = state.assets.catalog
    val now = highlights(catalog, Sky(Instant.ofEpochMilli(state.epochMillis), state.place), 12)
    if (now.size >= 6) return Suggestions(now, true)
    val night = state.arc.night
    return Suggestions(highlights(catalog, Sky(night.nauticalDusk ?: night.midnight, state.place), 12), false)
}

/** Plus un trajet par résultat : quelques dizaines de millisecondes, hors du fil principal. */
internal fun find(state: SkyState, search: SkySearch, query: String): List<Found> {
    val catalog = state.assets.catalog
    val now = state.epochMillis
    val sky = Sky(Instant.ofEpochMilli(now), state.place, state.orbit)
    val arc = state.arc
    return search.search(query).take(20).map {
        Found(it, here(if (it == Target.Iss) issCourse(state.orbit, state.place, now) else course(it, catalog, arc, now), catalog, sky, now, state.orbit))
    }
}

/** `found` : null tant que rien n'est cherché. La réponse d'avant reste affichée pendant qu'on tape, mais ne se valide pas au clavier. */
@Composable
internal fun SearchPanel(
    state: SkyState,
    query: String,
    onQuery: (String) -> Unit,
    found: Answer<Found>?,
    suggestions: Suggestions?,
    painter: PortraitPainter,
    onTarget: (Target) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val view = LocalView.current
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    // Un refus par recherche, une fois la frappe posée : pas un par lettre.
    var refused by remember { mutableStateOf(false) }
    LaunchedEffect(found, query.isBlank()) {
        if (query.isBlank()) refused = false
        else if (!refused && found?.list?.isEmpty() == true) {
            delay(350)
            refused = true
            view.feel(HapticFeedbackConstants.REJECT)
        }
    }
    Column(Modifier.fillMaxWidth().fillMaxHeight(.94f).imePadding()) {
        TextField(
            query, onQuery,
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).focusRequester(focus),
            textStyle = MaterialTheme.typography.titleLarge,
            placeholder = { Text(stringResource(R.string.search_field), style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = { Icon(painterResource(R.drawable.ic_search), null) },
            trailingIcon = {
                if (query.isNotEmpty()) IconButton({ onQuery("") }) { Icon(painterResource(R.drawable.ic_clear), stringResource(R.string.place_clear)) }
            },
            singleLine = true,
            shape = MaterialTheme.shapes.extraLarge,
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, autoCorrectEnabled = false, imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions { found?.takeIf { it.query == query }?.list?.firstOrNull()?.let { onTarget(it.target) } },
            colors = TextFieldDefaults.colors(
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                focusedContainerColor = colors.surfaceContainerHighest, unfocusedContainerColor = colors.surfaceContainerHighest,
            ),
        )
        if (query.isBlank()) {
            if (suggestions != null) SuggestionGrid(state, suggestions, painter, onTarget)
        } else if (found != null && found.list.isEmpty()) {
            NothingFound()
        } else if (found != null) {
            val list = rememberLazyListState()
            // Le meilleur résultat reste en vue quand la frappe change la liste.
            LaunchedEffect(found) { list.scrollToItem(0) }
            LazyColumn(state = list, contentPadding = PaddingValues(vertical = 12.dp)) {
                items(found.list, key = { it.target.toString() }) {
                    val detail = it.target.kind(state.assets.catalog).replaceFirstChar(Char::uppercase) + "\n" + it.here.text
                    TargetRow(state, it.target, painter, detail, Modifier.animateItem()) { onTarget(it.target) }
                }
            }
        }
    }
}

/** Le ciel du moment en portraits. */
@Composable
private fun SuggestionGrid(state: SkyState, suggestions: Suggestions, painter: PortraitPainter, onTarget: (Target) -> Unit) {
    val type = MaterialTheme.typography
    Text(
        stringResource(if (suggestions.now) R.string.search_now else R.string.search_tonight),
        Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 4.dp).semantics { heading() }, style = type.headlineSmall, color = MaterialTheme.colorScheme.onSurface,
    )
    LazyVerticalGrid(GridCells.Adaptive(108.dp), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp)) {
        items(suggestions.targets, key = { it.toString() }) { target ->
            Column(
                Modifier.tappable(MaterialTheme.shapes.extraLarge) { onTarget(target) }.padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Porthole(state, target, painter, 92.dp)
                Text(
                    target.name(state.assets.catalog), Modifier.padding(top = 8.dp), style = type.titleSmall, color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Une constellation qui n'existe pas : ses étoiles sont là, le tracé ne se referme pas. */
@Composable
private fun NothingFound() {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 28.dp).semantics { liveRegion = LiveRegionMode.Polite },
        Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally,
    ) {
        val star = remember { brandStar() }
        Box(Modifier.size(210.dp).clip(MaterialTheme.shapes.extraLarge).background(nightColor())) {
            val ink = if (nightColor() == Color.Black) Color.Red else Color(0xFFA9BCF5)
            val gold = if (nightColor() == Color.Black) Color.Red else Color(0xFFFFD98A)
            Canvas(Modifier.matchParentSize()) {
                val points = FAKE.map { (x, y) -> Offset(x * size.width, y * size.height) }
                val dashes = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 7.dp.toPx())))
                for ((a, b) in points.zipWithNext()) {
                    val gap = (b - a) / (b - a).getDistance() * 13.dp.toPx()
                    drawLine(ink, a + gap, b - gap, dashes.width, dashes.cap, dashes.pathEffect, alpha = .7f)
                }
                points.forEachIndexed { i, at ->
                    val last = i == points.lastIndex
                    val r = (if (last) 17 else 5 + i % 3 * 2).dp.toPx()
                    withTransform({
                        translate(at.x, at.y)
                        scale(r, r, Offset.Zero)
                    }) { drawPath(star, if (last) gold else ink, style = if (last) Stroke(.12f) else Fill) }
                }
            }
        }
        Text(stringResource(R.string.search_none), Modifier.padding(top = 12.dp), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, color = colors.onSurface)
        Text(stringResource(R.string.search_none_text), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, color = colors.onSurfaceVariant)
    }
}

// Un point d'interrogation d'étoiles.
private val FAKE = listOf(.30f to .30f, .42f to .17f, .60f to .18f, .69f to .32f, .60f to .46f, .50f to .58f, .50f to .80f)
