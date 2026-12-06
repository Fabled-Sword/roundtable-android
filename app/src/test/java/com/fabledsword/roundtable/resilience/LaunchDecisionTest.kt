package com.fabledsword.roundtable.resilience

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The guard's whole table: settled, crashed, swiped, held, and a new build.
 * Each case drives [LaunchDecision.onLaunch] from the state the previous launch
 * left, the way the app does at every process start.
 */
class LaunchDecisionTest {

    private val version = 100

    private fun launch(previous: LaunchState?, crashed: Boolean = true, code: Int = version) =
        LaunchDecision.onLaunch(previous, code, previousExitCrashed = { crashed })

    @Test
    fun `a first launch is a normal launch, marked unsettled`() {
        val (state, safe) = launch(null)
        assertFalse(safe)
        assertTrue(state.unsettled)
        assertEquals(0, state.strikes)
    }

    @Test
    fun `two crashed launches in a row send the third to safe mode`() {
        val (first, _) = launch(null)
        val (second, secondSafe) = launch(first)
        val (third, thirdSafe) = launch(second)
        assertFalse(secondSafe)
        assertEquals(1, second.strikes)
        assertTrue(thirdSafe)
        assertTrue(third.held)
        assertFalse(third.unsettled)
    }

    @Test
    fun `a launch that settled clears the strikes`() {
        val (first, _) = launch(null)
        val (second, _) = launch(first)
        val (next, safe) = launch(LaunchDecision.settle(second))
        assertFalse(safe)
        assertEquals(0, next.strikes)
    }

    @Test
    fun `swiping the app away is not a strike`() {
        val (first, _) = launch(null)
        val (second, _) = launch(first, crashed = false)
        val (third, safe) = launch(second, crashed = false)
        assertFalse(safe)
        assertEquals(0, third.strikes)
    }

    @Test
    fun `the exit reason is not asked when the previous launch settled`() {
        val settled = LaunchState(version, unsettled = false, strikes = 0, held = false)
        LaunchDecision.onLaunch(settled, version) { error("asked for an exit reason it does not need") }
    }

    @Test
    fun `safe mode holds on the next open until the person tries again`() {
        val held = LaunchState(version, unsettled = false, strikes = 2, held = true)
        val (_, stillSafe) = launch(held, crashed = false)
        assertTrue(stillSafe)
        val (afterRetry, safe) = launch(LaunchDecision.retry(version), crashed = false)
        assertFalse(safe)
        assertTrue(afterRetry.unsettled)
    }

    @Test
    fun `a retry that crashes again counts toward safe mode afresh`() {
        val (afterOne, safeOne) = launch(LaunchDecision.retry(version))
        val (_, safeTwo) = launch(afterOne)
        assertFalse(safeOne)
        assertTrue(safeTwo)
    }

    @Test
    fun `a new build leaves safe mode and starts clean`() {
        val held = LaunchState(version, unsettled = false, strikes = 2, held = true)
        val (state, safe) = launch(held, code = version + 1)
        assertFalse(safe)
        assertEquals(0, state.strikes)
        assertEquals(version + 1, state.versionCode)
    }
}
