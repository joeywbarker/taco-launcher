package com.pockettaco.salsa

import com.pockettaco.salsa.DirectionFilter.Verdict.DROP
import com.pockettaco.salsa.DirectionFilter.Verdict.PASS
import com.pockettaco.salsa.DirectionFilter.Verdict.REPEAT
import org.junit.Assert.assertEquals
import org.junit.Test

class DirectionFilterTest {

    private val up = 19
    private val down = 20
    private val left = 21
    private val right = 22

    @Test fun plainTapStepsOnce() {
        val f = DirectionFilter()
        assertEquals(PASS, f.check(down, true, 0, 1000))
        assertEquals(PASS, f.check(down, false, 0, 1080))
    }

    @Test fun quickSeparateTapsEachStep() {
        val f = DirectionFilter()
        assertEquals(PASS, f.check(down, true, 0, 1000))
        assertEquals(PASS, f.check(down, false, 0, 1070))
        // A deliberate second tap comes well after the switch has settled.
        assertEquals(PASS, f.check(down, true, 0, 1170))
        assertEquals(PASS, f.check(down, false, 0, 1240))
    }

    @Test fun bounceDoesNotStepTwice() {
        val f = DirectionFilter()
        assertEquals(PASS, f.check(down, true, 0, 1000))
        assertEquals(PASS, f.check(down, false, 0, 1012))
        assertEquals(DROP, f.check(down, true, 0, 1020))   // bounce
        assertEquals(DROP, f.check(down, false, 0, 1100))  // its release is dropped too
        // The next real press works normally.
        assertEquals(PASS, f.check(down, true, 0, 1300))
    }

    @Test fun slipIntoSecondDirectionIsIgnored() {
        val f = DirectionFilter()
        assertEquals(PASS, f.check(down, true, 0, 1000))
        assertEquals(DROP, f.check(right, true, 0, 1040))   // thumb rolls onto Right
        assertEquals(DROP, f.check(right, true, 1, 1060))   // and its repeats
        assertEquals(PASS, f.check(down, false, 0, 1100))
        assertEquals(DROP, f.check(right, true, 2, 1600))   // still held after Down lets go
        assertEquals(DROP, f.check(right, false, 0, 1650))
        // Pressing Right again on purpose works.
        assertEquals(PASS, f.check(right, true, 0, 1800))
    }

    @Test fun sameDirectionFromTwoInputPathsStepsOnce() {
        val f = DirectionFilter()
        assertEquals(PASS, f.check(left, true, 0, 1000))                    // D-pad key
        assertEquals(DROP, f.check(left, true, 0, 1004, synthetic = true))  // same press via hat
        assertEquals(DROP, f.check(left, false, 0, 1090))
        assertEquals(PASS, f.check(left, false, 0, 1095, synthetic = true))
        assertEquals(PASS, f.check(left, true, 0, 1400))
    }

    @Test fun lateEchoFromOtherPathIsIgnored() {
        val f = DirectionFilter()
        assertEquals(PASS, f.check(up, true, 0, 1000))
        assertEquals(PASS, f.check(up, false, 0, 1060))
        assertEquals(DROP, f.check(up, true, 0, 1150, synthetic = true))
        assertEquals(DROP, f.check(up, false, 0, 1200, synthetic = true))
    }

    @Test fun heldDirectionRepeatsAtCalmRate() {
        val f = DirectionFilter(repeatDelayMs = 400, repeatStepMs = 130)
        assertEquals(PASS, f.check(down, true, 0, 0))
        // A controller repeating every 50 ms.
        val steps = (1..30).map { f.check(down, true, it, it * 50L) }
        val times = steps.withIndex().filter { it.value == REPEAT }.map { (it.index + 1) * 50L }
        assertEquals(listOf(400L, 550L, 700L, 850L, 1000L, 1150L, 1300L, 1450L), times)
    }

    @Test fun repeatsWithoutAFreshPressAreIgnored() {
        // Held before the launcher had the buttons (coming back from a game).
        val f = DirectionFilter()
        assertEquals(DROP, f.check(down, true, 5, 2000))
        assertEquals(DROP, f.check(down, true, 6, 2600))
        assertEquals(PASS, f.check(down, false, 0, 2700))
        assertEquals(PASS, f.check(down, true, 0, 3000))
    }

    @Test fun lostReleaseDoesNotLockTheDpad() {
        val f = DirectionFilter(staleMs = 1500)
        assertEquals(PASS, f.check(down, true, 0, 1000))
        // Down's release never arrives. Long after, other directions work again...
        assertEquals(PASS, f.check(right, true, 0, 4000))
        assertEquals(PASS, f.check(right, false, 0, 4050))
        // ...and so does Down itself.
        assertEquals(PASS, f.check(down, true, 0, 6000))
    }

    @Test fun resetForgetsHeldDirection() {
        val f = DirectionFilter()
        assertEquals(PASS, f.check(down, true, 0, 1000))
        f.reset()
        assertEquals(PASS, f.check(right, true, 0, 1010))
    }

    @Test fun shoulderGateCalmsHeldPaging() {
        val g = RepeatGate(delayMs = 400, stepMs = 220)
        assertEquals(true, g.allow(103, 0, 0))
        val acted = (1..20).filter { g.allow(103, it, it * 50L) }.map { it * 50L }
        assertEquals(listOf(400L, 650L, 900L), acted)
        assertEquals(true, g.allow(102, 0, 1100))
        assertEquals(false, g.allow(103, 5, 1150))
    }
}
