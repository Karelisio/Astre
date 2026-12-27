package com.karelisio.astre.sky

import com.karelisio.astre.CaptureTest
import com.karelisio.astre.astro.Grenoble
import com.karelisio.astre.astro.Place
import com.karelisio.astre.astro.SolarBody
import com.karelisio.astre.astro.Target
import java.time.Instant
import java.util.function.LongSupplier
import kotlin.math.IEEErem
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.RuntimeEnvironment

private const val HOUR = 3_600_000L

class SkyStateTest : CaptureTest() {
    private val now = Instant.parse("2027-01-15T21:30:00Z").toEpochMilli()
    private val state = SkyState(SkyAssets(RuntimeEnvironment.getApplication()), Grenoble, clock = LongSupplier { now })
    private var nanos = 1L
    private val first = state.ephemeris

    /** Fait passer des images de 8 ms. */
    private fun run(seconds: Float, each: () -> Unit = {}) = repeat((seconds / .008f).toInt()) {
        nanos += 8_000_000
        state.advance(nanos, null)
        each()
    }

    @Test
    fun `le temps suit le doigt puis revient en continu, meme de loin`() {
        run(.1f)
        state.seek(now + 5 * HOUR)
        run(.6f)
        assertEquals(5 * HOUR, state.shift)
        for (distance in listOf(HOUR, 30 * 24 * HOUR, 70 * 365 * 24 * HOUR)) {
            state.travelTo(now + distance)
            run(3.5f)
            assertEquals(distance, state.shift)
            state.returnToNow()
            var last = state.shift
            run(3.5f) {
                assertTrue(state.shift in 0..last)
                last = state.shift
            }
            assertEquals(0L, state.shift)
        }
    }

    /** Coupé en route par le bouton, le doigt ou la lecture : la voûte, les astres errants et le temps enchaînent sans saut. */
    @Test
    fun `un long voyage interrompu ne fait pas sauter le ciel`() {
        val day = 86_400_000 / 1.00273790935
        run(.1f)
        for (part in listOf(.3f, .8f)) for ((name, cut) in listOf<Pair<String, () -> Unit>>("maintenant" to state::returnToNow, "doigt" to { state.seek(now + 5 * HOUR) }, "lecture" to { state.play(600) })) {
            state.travelTo(now + 60 * 24 * HOUR)
            var sky = state.skyMillis
            var step = Double.NaN
            var wander = state.wander
            fun follow() {
                // Le plus court écart, en tours.
                val next = (state.skyMillis - sky).toDouble().IEEErem(day) / day
                assertTrue("$name à $part : $next tour en une image", abs(next) < .02)
                if (!step.isNaN()) assertTrue("$name à $part : de $step à $next", abs(next - step) < .004)
                assertEquals("$name à $part", wander, state.wander, .04f)
                sky = state.skyMillis
                step = next
                wander = state.wander
            }
            run(3.2f * part) { follow() }
            if (part < .5f) assertEquals(0f, state.wander, 0f)
            cut()
            run(4f) { follow() }
            assertEquals(1f, state.wander, 0f)
            assertEquals("$name à $part", state.epochMillis, state.skyMillis)
            state.returnToNow()
            run(4f)
        }
    }

    @Test
    fun `un voyage l'emporte sur l'elan du doigt`() {
        state.view.resize(1000f, 2000f)
        state.pilot.fling(4000f, 0f)
        state.pilot.chasing = true
        run(.1f)
        assertTrue(state.pilot.chasing)
    }

    @Test
    fun `un voyage de plusieurs mois ne change l'arc qu'une fois`() = runBlocking {
        run(.1f)
        val refresh = launch { state.refresh() }
        while (state.ephemeris === first) delay(1)
        val arcs = mutableSetOf(state.arc)
        state.travelTo(now + 200 * 24 * HOUR)
        repeat(450) {
            run(.008f)
            arcs += state.arc
            delay(1)
        }
        withTimeout(20_000) { while (!state.arc.holds(state.epochMillis, Grenoble)) delay(1) }
        arcs += state.arc
        refresh.cancel()
        assertEquals(2, arcs.size)
    }

    @Test
    fun `a moins d'une seconde du present, c'est le present`() {
        run(.1f)
        state.travelTo(now + 700)
        run(3.5f)
        assertEquals(0L, state.shift)
        assertFalse(state.shifted)
    }

    @Test
    fun `la lecture accelere le temps et s'arrete au premier geste`() {
        run(.1f)
        state.play(3600)
        run(2f)
        assertEquals(2.0 * HOUR, state.shift.toDouble(), .02 * HOUR)
        state.returnToNow()
        assertEquals(1, state.speed)
        run(3.5f)
        assertEquals(0L, state.shift)
    }

    @Test
    fun `le lieu change en glissant, par le plus court chemin`() {
        run(.1f)
        state.moveTo(Place(-17.5, -149.6))
        assertEquals(Place(-17.5, -149.6), state.place)
        run(.5f)
        assertTrue(state.shownPlace.latitude in -17.0..45.0 && state.shownPlace.longitude < 5)
        run(1f)
        assertEquals(state.place, state.shownPlace)
    }

    @Test
    fun `l'ephemeride est livree meme quand le temps change sans arret`() = runBlocking {
        val refresh = launch { state.refresh() }
        val mover = launch {
            while (true) {
                run(.008f)
                state.play(3600)
                delay(1)
            }
        }
        val first = state.ephemeris
        withTimeout(20_000) {
            var last = first
            repeat(5) {
                while (state.ephemeris === last) delay(1)
                last = state.ephemeris
            }
        }
        assertNotSame(first, state.ephemeris)
        mover.cancel()
        // Une fois le temps arrêté, le dernier état arrive aussi.
        state.travelTo(now + 200 * 24 * HOUR)
        run(3.5f)
        androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
        withTimeout(20_000) { while (abs(state.arc.fraction(state.epochMillis) - .5f) > .49f || !state.arc.holds(state.epochMillis, Grenoble)) delay(1) }
        refresh.cancel()
    }

    @Test
    fun `un passage de l'ISS imminent se regarde en direct`() {
        for ((minutes, live) in listOf(-8 to false, -6 to true, 10 to true, 29 to true, 31 to false)) {
            state.visit(Target.Iss, now + minutes * 60_000L)
            run(3.5f)
            assertEquals("$minutes min", if (live) 0L else minutes * 60_000L, state.shift)
        }
        // Un autre astre, lui, se montre à son heure.
        state.visit(Target.Body(SolarBody.JUPITER), now + 10 * 60_000L)
        run(3.5f)
        assertEquals(10 * 60_000L, state.shift)
    }
}
