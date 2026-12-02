package com.pockettaco.salsa.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import com.pockettaco.salsa.MainActivity
import com.pockettaco.salsa.TouchControls

/**
 * Settings > Touch controls. Everything works by touch out of the box; these let you turn
 * parts of it off. None of them can lock you out: with no controller connected touch always
 * works, and five quick taps turn it back on.
 */
@Composable
fun TouchControlsSection(activity: MainActivity) {
    val st = activity.settings
    val t = TouchControls
    val controller by activity.watcher.deviceName.collectAsState()

    SettingHeader("Touch", "Every menu works by touch as well as with a controller. Turn off anything you don't want.")
    SettingSwitch("Touch controls",
        "Off: taps and swipes are ignored while a controller is connected, so a stray finger never starts a game. " +
            "With no controller connected, touch always works. Tapping 5 times quickly turns it back on.",
        t.enabled.value) { t.enabled.value = it; st.touchEnabled = it }
    if (!t.enabled.value) Text(
        if (controller != null) "Touch is off now. Use your controller here, or tap 5 times quickly to turn it back on."
        else "No controller is connected, so touch keeps working until one is.",
        color = Color(0xFFFFC107), style = MaterialTheme.typography.bodySmall)

    SettingHeader("Button hints", "The small button labels along the bottom of the home screen and game lists.")
    SettingSwitch("Tap the button hints",
        "On: tapping a hint, like \"B Back\", does the same as pressing that button.",
        t.tapHints.value) { t.tapHints.value = it; st.touchTapHints = it }
    SettingChoice("What the hints show", null,
        listOf(
            Triple("auto", "Follow me", "Shows buttons while you use the controller, and touch tips once you touch the screen."),
            Triple("buttons", "Buttons", "Always shows controller buttons (A, B, Start...)."),
            Triple("touch", "Touch", "Always shows touch tips, for playing without a controller."),
            Triple("hidden", "Hidden", "No hint bar, which gives games a little more room."),
        ),
        t.hintStyle.value) { t.hintStyle.value = it; st.touchHintStyle = it }
    SettingSwitch("Bigger hint buttons",
        "On: larger hints that are easier to tap, using a little more room at the bottom.",
        t.bigHints.value) { t.bigHints.value = it; st.touchBigHints = it }

    SettingHeader("Touch gestures")
    SettingSwitch("Swipe between consoles",
        "On: in the one-console view, swipe left or right for the next console. Off: tap the dots instead.",
        t.swipe.value) { t.swipe.value = it; st.touchSwipe = it }
    SettingSwitch("Hold for a menu",
        "On: press and hold a console or game to open its menu. Off: use Start or the Menu hint instead. " +
            "Holding A on the controller works either way.",
        t.hold.value) { t.hold.value = it; st.touchHold = it }
    SettingSwitch("Hold and drag to move consoles",
        "On: in the icon views, hold a console and drag it to a new spot. Off: use Move in its menu instead.",
        t.drag.value) { t.drag.value = it; st.touchDrag = it }

    SettingHeader("Touch menus")
    SettingSwitch("Close and Cancel buttons in menus",
        "On: menus get a Close or Cancel item, so you don't need the B button. The phone's back gesture also works.",
        t.closeItems.value) { t.closeItems.value = it; st.touchCloseItems = it }
}
