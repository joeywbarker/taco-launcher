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

    SettingSwitch("Touch controls",
        "Lets you tap and swipe through Taco Launcher's menus. Off: touch is ignored while a controller is " +
            "connected, so a stray finger never starts a game. Tapping 5 times quickly turns it back on.",
        t.enabled.value) { t.enabled.value = it; st.touchEnabled = it }
    if (!t.enabled.value) Text(
        if (controller != null) "Touch is off now. Use your controller here, or tap 5 times quickly to turn it back on."
        else "No controller is connected, so touch keeps working until one is.",
        color = Color(0xFFFFC107), style = MaterialTheme.typography.bodySmall)

    Text("Touch gestures", color = Color.White)
    SettingSwitch("Swipe between consoles",
        "In the one-console view, swipe left or right for the next console. Off: tap the dots instead.",
        t.swipe.value) { t.swipe.value = it; st.touchSwipe = it }
    SettingSwitch("Hold for a menu",
        "Press and hold a console or game to open its menu. Holding A on the controller works either way.",
        t.hold.value) { t.hold.value = it; st.touchHold = it }
    SettingSwitch("Hold and drag to move consoles",
        "In the icon views, hold a console and drag it to a new spot. Off: use Move in its menu instead.",
        t.drag.value) { t.drag.value = it; st.touchDrag = it }
    SettingSwitch("Close and Cancel buttons in menus",
        "Adds on-screen Close and Cancel buttons to Taco Launcher's pop-up menus, so you don't need the B button.",
        t.closeItems.value) { t.closeItems.value = it; st.touchCloseItems = it }

    SettingChoice("What the hints show",
        "The button hints along the bottom of the home screen and game lists.",
        listOf(
            Triple("auto", "Follow me", "Shows buttons while you use the controller, and touch tips once you touch the screen."),
            Triple("buttons", "Buttons", "Always shows controller buttons (A, B, Start...)."),
            Triple("touch", "Touch", "Always shows touch tips, for playing without a controller."),
            Triple("hidden", "Hidden", "No hint bar, which gives games a little more room."),
        ),
        t.hintStyle.value) { t.hintStyle.value = it; st.touchHintStyle = it }
    SettingSwitch("Tap the button hints",
        "Makes the button hints at the bottom tappable. Tapping \"B Back\" does the same as pressing B.",
        t.tapHints.value) { t.tapHints.value = it; st.touchTapHints = it }
    SettingSwitch("Bigger hint buttons",
        "Makes the bottom bar hints bigger and easier to read and tap.",
        t.bigHints.value) { t.bigHints.value = it; st.touchBigHints = it }
}
