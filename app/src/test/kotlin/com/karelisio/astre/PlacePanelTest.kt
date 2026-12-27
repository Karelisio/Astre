package com.karelisio.astre

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.karelisio.astre.astro.Grenoble
import com.karelisio.astre.data.Cities
import com.karelisio.astre.data.Spot
import com.karelisio.astre.ui.Locating
import com.karelisio.astre.ui.Answer
import com.karelisio.astre.ui.PlacePanel
import java.io.File
import org.junit.Test

/** Le panneau du lieu, sans la fenêtre qui le porte. */
@OptIn(ExperimentalMaterial3Api::class)
class PlacePanelTest : CaptureTest() {
    private fun capture(name: String, spot: Spot?, query: String = "", locating: Locating = Locating.IDLE, vararg variants: Variant = Variant.entries.toTypedArray()) {
        val cities = Cities(File("src/main/assets/villes.bin").inputStream())
        val results = if (query.isEmpty()) cities.all.filter { it.isFrench }.take(12) else cities.search(query)
        captureVariants(name, *variants) {
            Surface(shape = BottomSheetDefaults.ExpandedShape, color = BottomSheetDefaults.ContainerColor) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    BottomSheetDefaults.DragHandle()
                    PlacePanel(spot, query, {}, Answer(query, results), locating, animate = false, {}, {}, {})
                }
            }
        }
    }

    @Test
    fun resultats() = capture("lieu-resultats", Spot("Grenoble", Grenoble, measured = false), "saint martin")

    @Test
    fun manquant() = capture("lieu-manquant", null)

    @Test
    fun refus() = capture("lieu-refus", Spot("Grenoble", Grenoble, measured = true), "xyzxyzxyz", Locating.REFUSED, Variant.DARK)

    @Test
    fun date() = captureVariants("date", Variant.LIGHT, Variant.RED) {
        Surface(color = DatePickerDefaults.colors().containerColor) { DatePicker(rememberDatePickerState(1_800_000_000_000)) }
    }
}
