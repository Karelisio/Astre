package com.karelisio.astre

import com.karelisio.astre.ui.HomeScreen
import org.junit.Test

class HomeScreenTest : CaptureTest() {
    @Test
    fun accueil() = captureVariants("accueil") { HomeScreen() }
}
