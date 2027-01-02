package com.pockettaco.salsa.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import com.pockettaco.salsa.NavInput

/**
 * Where B on the home screen sends focus: the first button of the current
 * theme set's action toolbar. Each home view registers its own first button
 * as it draws, so B always lands on the toolbar you can see.
 */
object HomeToolbarFocus {
    var first: FocusRequester? = null
}

/** One focus requester per toolbar button or tile, kept across redraws. */
@Composable
fun rememberFocusRequesters(count: Int): List<FocusRequester> =
    remember(count) { List(count) { FocusRequester() } }

/**
 * Explicit D-pad neighbours for one focusable element. Only the directions
 * given are overridden, the rest keep Compose's spatial search. This is how
 * focus wraps with no dead ends: Left on the first tile goes to the toolbar,
 * the toolbar wraps end to end, and Up from the toolbar returns to the
 * systems above it.
 *
 * Those jumps happen on a fresh press only. While a direction is held
 * ([NavInput.holding]) focus stops at the end instead, so holding Right runs
 * along a row and stops, rather than looping round or leaping to another part
 * of the screen. Press again to go past the end.
 *
 * For a row where every item names its left and right neighbour (toolbars,
 * tab chips), pass [rowIndex] and [rowCount]: holding then still steps along
 * the row and only the end-to-end wrap waits for a fresh press.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
fun Modifier.focusWrap(
    requester: FocusRequester? = null,
    up: FocusRequester? = null,
    down: FocusRequester? = null,
    left: FocusRequester? = null,
    right: FocusRequester? = null,
    rowIndex: Int = -1,
    rowCount: Int = 0,
): Modifier {
    var m = this
    if (requester != null) m = m.focusRequester(requester)
    if (up != null || down != null || left != null || right != null) {
        val inRow = rowCount > 0
        val leftIsEdge = !inRow || rowIndex <= 0
        val rightIsEdge = !inRow || rowIndex >= rowCount - 1
        m = m.focusProperties {
            // Read when the D-pad moves, so it sees whether this step is a hold.
            val hold = NavInput.holding
            if (up != null) this.up = if (hold) FocusRequester.Cancel else up
            if (down != null) this.down = if (hold) FocusRequester.Cancel else down
            if (left != null) this.left = if (hold && leftIsEdge) FocusRequester.Cancel else left
            if (right != null) this.right = if (hold && rightIsEdge) FocusRequester.Cancel else right
        }
    }
    return m
}
