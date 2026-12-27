package com.karelisio.astre.ui

import android.Manifest
import android.annotation.SuppressLint
import android.animation.ValueAnimator
import android.content.Context
import android.view.HapticFeedbackConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
import androidx.compose.ui.unit.dp
import com.karelisio.astre.R
import com.karelisio.astre.astro.Place
import com.karelisio.astre.data.Cities
import com.karelisio.astre.data.City
import com.karelisio.astre.data.Spot
import com.karelisio.astre.data.locate
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Où en est « Ma position ». */
internal enum class Locating { IDLE, SEARCHING, REFUSED, FAILED }

/** « Ma position », une fois autorisée. `onSpot` : le lieu trouvé. */
internal class Locator(private val context: Context, private val scope: CoroutineScope, private val onSpot: (Spot) -> Unit) {
    var state by mutableStateOf(Locating.IDLE)
    private var search: Job? = null

    @SuppressLint("MissingPermission") // appelée une fois l'autorisation accordée
    fun search() {
        state = Locating.SEARCHING
        search = scope.launch {
            val place = locate(context)
            state = if (place == null) Locating.FAILED else Locating.IDLE
            if (place != null) {
                // Une ville voisine parle plus que des coordonnées.
                val name = withContext(Dispatchers.Default) { Cities(context.assets.open("villes.bin")).nearest(place)?.name }
                onSpot(Spot(name ?: place.coordinates(), place, measured = true))
            }
        }
    }

    /** Une ville choisie entre-temps l'emporte. */
    fun cancel() {
        search?.cancel()
        if (state == Locating.SEARCHING) state = Locating.IDLE
    }
}

@Composable
internal fun rememberLocator(onSpot: (Spot) -> Unit): Locator {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val report by rememberUpdatedState(onSpot)
    return remember { Locator(context, scope) { report(it) } }
}

/** Panneau du lieu : position du téléphone, ou ville cherchée hors ligne. `onSpot` reçoit le lieu choisi. `search` : ouvert sur la recherche. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlaceSheet(spot: Spot?, onSpot: (Spot) -> Unit, onDismiss: () -> Unit, search: Boolean = false) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheet = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    var query by rememberSaveable { mutableStateOf("") }
    val cities by produceState<Cities?>(null) { value = withContext(Dispatchers.Default) { Cities(context.assets.open("villes.bin")) } }
    val results by produceState<Answer<City>?>(null, query, cities) {
        val asked = query
        value = cities?.let { withContext(Dispatchers.Default) { Answer(asked, if (asked.isBlank()) it.all.asSequence().filter { city -> city.isFrench }.take(12).toList() else it.search(asked)) } }
    }

    ModalBottomSheet(onDismiss, sheetState = sheet) {
        RedNightBars()
        val view = LocalView.current
        fun choose(spot: Spot) {
            view.feel(HapticFeedbackConstants.CONFIRM)
            onSpot(spot)
            scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() }
        }

        val locator = rememberLocator(::choose)
        val permission = rememberLauncherForActivityResult(RequestPermission()) { granted ->
            if (granted) locator.search() else locator.state = Locating.REFUSED
        }
        PlacePanel(
            spot, query, onQuery = { query = it }, results, locator.state, ValueAnimator.areAnimatorsEnabled(),
            onMine = { permission.launch(Manifest.permission.ACCESS_COARSE_LOCATION) },
            onCity = {
                locator.cancel()
                choose(Spot(it.name, it.place, measured = false))
            },
            onSettings = { context.show(context.appSettings()) },
            search,
        )
    }
}

/** `results` : null tant que la liste des villes n'est pas lue. Voir [Answer]. */
@Composable
internal fun PlacePanel(
    spot: Spot?,
    query: String,
    onQuery: (String) -> Unit,
    results: Answer<City>?,
    locating: Locating,
    animate: Boolean,
    onMine: () -> Unit,
    onCity: (City) -> Unit,
    onSettings: () -> Unit,
    search: Boolean = false,
) {
    var searching by rememberSaveable { mutableStateOf(search || spot != null || query.isNotEmpty()) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        AnimatedContent(searching) { list ->
            if (list) {
                Column(Modifier.fillMaxHeight(.92f)) { PlaceSearch(spot, query, onQuery, results, locating, onMine, onCity, onSettings) }
            } else {
                PlaceMissing(animate, locating, onMine, onChoose = { searching = true }, onSettings)
            }
        }
    }
}

@Composable
private fun ColumnScope.PlaceSearch(
    spot: Spot?,
    query: String,
    onQuery: (String) -> Unit,
    results: Answer<City>?,
    locating: Locating,
    onMine: () -> Unit,
    onCity: (City) -> Unit,
    onSettings: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val focus = remember { FocusRequester() }
    // Sans lieu, on vient de demander à chercher une ville : le clavier s'ouvre.
    LaunchedEffect(Unit) { if (spot == null) focus.requestFocus() }
    Text(stringResource(R.string.place_title), Modifier.semantics { heading() }, style = type.titleMedium, color = colors.onSurfaceVariant)
    if (spot != null) {
        Text(spot.name, style = type.headlineLarge)
        Text(
            stringResource(if (spot.measured) R.string.place_measured else R.string.place_chosen) + " · " + spot.place.coordinates(),
            style = type.bodyMedium, color = colors.onSurfaceVariant,
        )
    }
    Spacer(Modifier.size(16.dp))
    MineButton(locating, onMine, Modifier.fillMaxWidth())
    LocatingMessage(locating, onSettings)
    Spacer(Modifier.size(12.dp))
    TextField(
        query, onQuery,
        Modifier.fillMaxWidth().focusRequester(focus),
        placeholder = { Text(stringResource(R.string.place_field)) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_search), null) },
        trailingIcon = {
            if (query.isNotEmpty()) IconButton({ onQuery("") }) { Icon(painterResource(R.drawable.ic_clear), stringResource(R.string.place_clear)) }
        },
        singleLine = true,
        shape = MaterialTheme.shapes.extraLarge,
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.Words, autoCorrectEnabled = false, imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions { if (query.isNotBlank()) results?.takeIf { it.query == query }?.list?.firstOrNull()?.let(onCity) },
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
            focusedContainerColor = colors.surfaceContainerHighest, unfocusedContainerColor = colors.surfaceContainerHighest,
        ),
    )
    Spacer(Modifier.size(12.dp))
    if (results != null && results.list.isEmpty() && query.isNotBlank()) {
        Text(
            stringResource(R.string.place_none), Modifier.padding(16.dp).semantics { liveRegion = LiveRegionMode.Polite },
            style = type.bodyLarge, color = colors.onSurfaceVariant,
        )
    }
    val list = rememberLazyListState()
    // Le meilleur résultat reste en vue quand la frappe change la liste.
    LaunchedEffect(results) { list.scrollToItem(0) }
    LazyColumn(Modifier.weight(1f).clip(MaterialTheme.shapes.large), list, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val cities = results?.list.orEmpty()
        itemsIndexed(cities, key = { _, city -> "${city.name} ${city.place}" }) { index, city ->
            val outer = 20.dp
            val inner = 4.dp
            val shape = RoundedCornerShape(
                if (index == 0) outer else inner, if (index == 0) outer else inner,
                if (index == cities.lastIndex) outer else inner, if (index == cities.lastIndex) outer else inner,
            )
            Column(
                Modifier
                    .animateItem()
                    .fillMaxWidth()
                    .clip(shape)
                    .background(colors.surfaceContainerHigh)
                    .clickable { onCity(city) }
                    .heightIn(min = 60.dp)
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                Arrangement.Center,
            ) {
                Text(city.name, style = type.titleMedium)
                Text(city.detail, style = type.bodyMedium, color = colors.onSurfaceVariant)
            }
        }
    }
}

/** « Lieu manquant » : le repère cherche où se poser. */
@Composable
private fun PlaceMissing(animate: Boolean, locating: Locating, onMine: () -> Unit, onChoose: () -> Unit, onSettings: () -> Unit) {
    val type = MaterialTheme.typography
    Column(Modifier.fillMaxWidth().padding(bottom = 24.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
        MissingPlaceArt(animate, Modifier.padding(bottom = 8.dp).size(232.dp))
        Text(stringResource(R.string.place_missing_title), Modifier.semantics { heading() }, style = type.headlineMedium, textAlign = TextAlign.Center)
        Text(
            stringResource(R.string.place_missing_text), Modifier.padding(bottom = 16.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = type.bodyLarge, textAlign = TextAlign.Center,
        )
        MineButton(locating, onMine, Modifier.fillMaxWidth())
        LocatingMessage(locating, onSettings)
        @OptIn(ExperimentalMaterial3ExpressiveApi::class)
        OutlinedButton(onChoose, ButtonDefaults.shapes(), Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            Text(stringResource(R.string.place_choose), style = type.titleMedium)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MineButton(locating: Locating, onClick: () -> Unit, modifier: Modifier) {
    val searching = locating == Locating.SEARCHING
    Button({ if (!searching) onClick() }, ButtonDefaults.shapes(), modifier.heightIn(min = 56.dp)) {
        AnimatedContent(searching, contentAlignment = Alignment.Center) {
            if (it) LoadingIndicator(Modifier.size(28.dp), color = MaterialTheme.colorScheme.onPrimary)
            else Icon(painterResource(R.drawable.ic_place), null, Modifier.size(24.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text(stringResource(if (searching) R.string.place_searching else R.string.place_mine), style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun LocatingMessage(locating: Locating, onSettings: () -> Unit) {
    AnimatedVisibility(locating == Locating.REFUSED || locating == Locating.FAILED) {
        Column(Modifier.padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
            Text(
                stringResource(if (locating == Locating.FAILED) R.string.place_failed else R.string.place_refused),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (locating == Locating.REFUSED) TextButton(onSettings) { Text(stringResource(R.string.place_settings)) }
        }
    }
}

/** « 45,2° N, 5,7° E » : l'autorisation ne donne pas mieux que quelques kilomètres. */
internal fun Place.coordinates() = "%.1f° %s, %.1f° %s".format(
    Locale.FRENCH, abs(latitude), if (latitude < 0) "S" else "N", abs(longitude), if (longitude < 0) "O" else "E",
)
