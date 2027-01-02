package com.pockettaco.salsa

/**
 * Shared state for menu movement, read while a direction is being handled.
 *
 * [holding] is true only while a held-down direction's repeat step is being passed on.
 * Menus use it so that holding a direction runs along a row or list and stops at the end,
 * instead of wrapping round or jumping to another part of the screen. A fresh press still
 * wraps and crosses between sections as before.
 */
object NavInput {
    @Volatile var holding: Boolean = false
}

/**
 * Cleans up D-pad (and stick) direction presses before any menu sees them, so movement
 * feels the same in every theme and on every controller.
 *
 * Small clip-on D-pads like the Pocket Taco's are easy to press "a bit wrong", and
 * Android can report one press twice. The filter handles each case:
 *
 * - **One press, one step.** A direction that is already down can't step again from a
 *   second report of the same press (a controller that sends both a D-pad key and a hat
 *   axis, which Android turns into a second D-pad key).
 * - **Bounce.** A press that lets go and comes back within [bounceMs] is the switch
 *   bouncing, not a second press, so it continues the first press instead of stepping again.
 * - **Slips.** While one direction is held, pressing into a second one (rolling the thumb
 *   from Down onto Right) is ignored until you let go. Stops the sideways jumps.
 * - **Held repeats.** The first press steps at once. Held, it waits [repeatDelayMs], then
 *   steps at most every [repeatStepMs], however fast the controller repeats.
 *
 * Pure logic with no Android types, so it's unit tested.
 */
class DirectionFilter(
    private val bounceMs: Long = 60L,
    /** A second report of the same press through the other input path can lag a little more. */
    private val echoMs: Long = 150L,
    private val repeatDelayMs: Long = 400L,
    private val repeatStepMs: Long = 130L,
    /** A held direction with no news for this long is treated as let go (its release was lost). */
    private val staleMs: Long = 1500L,
) {
    enum class Verdict {
        /** A fresh press, or a release: pass it on as it is. */
        PASS,
        /** A held direction's repeat, let through at the calm rate: pass it on as a hold step. */
        REPEAT,
        /** Ignore it. */
        DROP,
    }

    private var held = 0
    private var heldPressAt = 0L
    private var heldStepAt = 0L
    private var heldSeenAt = 0L
    private val downs = HashMap<Int, Int>()
    private val swallowUps = HashMap<Int, Int>()
    private var lastUpCode = 0
    private var lastUpAt = Long.MIN_VALUE / 2
    private var lastUpSynthetic = false

    /** Forget everything, for when the screen loses the buttons (a game opened, a popup). */
    fun reset() {
        held = 0
        downs.clear()
        swallowUps.clear()
        lastUpCode = 0
        lastUpAt = Long.MIN_VALUE / 2
    }

    /**
     * @param code the direction's key code
     * @param down true for a press (or repeat), false for a release
     * @param repeatCount 0 for a fresh press, more for the controller's or Android's auto-repeat
     * @param time event time in milliseconds
     * @param synthetic true when Android made the key from a hat or stick movement
     */
    fun check(code: Int, down: Boolean, repeatCount: Int, time: Long, synthetic: Boolean = false): Verdict {
        if (held != 0 && time - heldSeenAt >= staleMs && (repeatCount == 0 || code != held)) {
            // The held direction's release never came: stop waiting for it.
            downs.remove(held)
            swallowUps.remove(held)
            held = 0
        }
        if (down && repeatCount > 0) {
            if (code != held) return Verdict.DROP
            heldSeenAt = time
            if (time - heldPressAt < repeatDelayMs || time - heldStepAt < repeatStepMs) return Verdict.DROP
            heldStepAt = time
            return Verdict.REPEAT
        }
        if (down) {
            val n = (downs[code] ?: 0) + 1
            if (n > 1 && code == held) {
                // The same press reported a second time. Its extra release is dropped too.
                downs[code] = n
                swallowUps[code] = (swallowUps[code] ?: 0) + 1
                heldSeenAt = time
                return Verdict.DROP
            }
            downs[code] = 1
            if (held != 0 && held != code) {
                swallowUps[code] = (swallowUps[code] ?: 0) + 1
                return Verdict.DROP
            }
            val window = if (synthetic != lastUpSynthetic) echoMs else bounceMs
            if (code == lastUpCode && time - lastUpAt < window) {
                // Bounce or echo: carry on with the press that just "let go".
                held = code
                heldSeenAt = time
                swallowUps[code] = (swallowUps[code] ?: 0) + 1
                return Verdict.DROP
            }
            held = code
            heldPressAt = time
            heldStepAt = time
            heldSeenAt = time
            return Verdict.PASS
        }
        // Release.
        val left = ((downs[code] ?: 0) - 1).coerceAtLeast(0)
        if (left > 0) downs[code] = left else downs.remove(code)
        val swallow = (swallowUps[code] ?: 0) > 0
        if (swallow) {
            val s = swallowUps.getValue(code) - 1
            if (s > 0) swallowUps[code] = s else swallowUps.remove(code)
        }
        if (left > 0) return Verdict.DROP
        if (code == held) {
            held = 0
            lastUpCode = code
            lastUpAt = time
            lastUpSynthetic = synthetic
        }
        return if (swallow) Verdict.DROP else Verdict.PASS
    }
}

/**
 * Calms a held button that steps through pages (L and R in game lists): the first press acts
 * at once, held it waits [delayMs], then acts at most every [stepMs].
 */
class RepeatGate(private val delayMs: Long = 400L, private val stepMs: Long = 220L) {
    private var code = 0
    private var pressAt = 0L
    private var stepAt = 0L

    /** True when this press or repeat should act. */
    fun allow(code: Int, repeatCount: Int, time: Long): Boolean {
        if (repeatCount == 0 || code != this.code) {
            if (repeatCount > 0) return false
            this.code = code; pressAt = time; stepAt = time
            return true
        }
        if (time - pressAt < delayMs || time - stepAt < stepMs) return false
        stepAt = time
        return true
    }
}
