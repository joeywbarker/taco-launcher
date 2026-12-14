package com.pockettaco.salsa.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pockettaco.salsa.*
import kotlinx.coroutines.launch

/**
 * Controller & Taco pages: connection, screen split and buttons.
 * Split out of SettingsScreen.kt in the settings overhaul; behaviour
 * and prefs keys are unchanged.
 */

/**
 * Open-on-connect, its two permissions, other controllers counting as a
 * Taco, and the live controller status. Owns its own remembered state,
 * like the old Pocket Taco tab did.
 */
@Composable
fun ConnectionSection(activity: MainActivity) {
    var anyPad by remember { mutableStateOf(activity.settings.anyGamepadCounts) }
    var openOnConnect by remember { mutableStateOf(activity.settings.openOnConnect) }
    var btOk by remember { mutableStateOf(hasBluetoothPermission(activity)) }
    var topOk by remember { mutableStateOf(canAppearOnTop(activity)) }
    val askBt = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { btOk = it }
    // Re-check "Appear on top" when coming back from Android's settings page.
    LaunchedEffect(Unit) {
        while (true) { topOk = canAppearOnTop(activity); kotlinx.coroutines.delay(1000) }
    }
SettingSwitch("Open Taco Launcher when Taco connects",
    "Opens this app the moment you clip on your Pocket Taco. If it's already open, nothing changes.",
    openOnConnect) { openOnConnect = it; activity.settings.openOnConnect = it }
if (openOnConnect && (!btOk || !topOk)) {
    Text("For this to work, Android needs two permissions. Tap each one to allow it:", color = Color(0xFFFFC107),
        style = MaterialTheme.typography.bodySmall)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!btOk && Build.VERSION.SDK_INT >= 31) OutlinedButton(onClick = {
            askBt.launch(Manifest.permission.BLUETOOTH_CONNECT)
        }) { Text("Nearby devices") }
        if (!topOk) OutlinedButton(onClick = {
            activity.startActivity(
                Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${activity.packageName}"))
            )
        }) { Text("Appear on top") }
    }
}
SettingSwitch("Treat any controller like a Pocket Taco",
    "Turns on the Taco layout for other Bluetooth or USB gamepads too, not just the Pocket Taco.",
    anyPad) { anyPad = it; activity.settings.anyGamepadCounts = it; activity.watcher.refresh() }
val taco by activity.watcher.deviceName.collectAsState()
val devices by activity.watcher.allDevices.collectAsState()
var showDevices by remember { mutableStateOf(false) }
Row(verticalAlignment = Alignment.CenterVertically) {
    Column(Modifier.weight(1f)) {
        Text("Pocket Taco: ${if (taco != null) "✓ connected" else "not found"}", color = Color.White)
        Text("Shows whether your Pocket Taco is found.", color = Color(0xFFAAAAAA),
            style = MaterialTheme.typography.bodySmall)
    }
    TextButton(onClick = { showDevices = !showDevices }) { Text(if (showDevices) "Hide details" else "Details") }
}
if (showDevices) Text("Pocket Taco: ${taco ?: "not found"}\nOther gamepads your phone sees: " +
    devices.joinToString().ifEmpty { "none" },
    color = Color(0xFF888888), style = MaterialTheme.typography.bodySmall)
}

/**
 * Everything about how the screen splits around the Taco, in three
 * anchored groups: screen mode, the Taco Line, and the game window.
 * The anchors are what Settings search results scroll to.
 */
@Composable
fun ScreenSection(
    activity: MainActivity, covered: Float, onAdjustLine: () -> Unit,
    highlight: String?, positions: MutableMap<String, Int>,
) {
    var force by remember { mutableStateOf(activity.settings.forceTacoMode) }
    var fit by remember { mutableStateOf(activity.settings.fitEmulators) }
    SettingsAnchor("screen-mode", highlight, positions) {
        SettingsGroup("Screen mode") {
            ScreenModeSection(activity)
        }
    }
    SettingsAnchor("taco-line", highlight, positions) {
        SettingsGroup("Taco Line") {
            GameCard("Adjust the Taco Line", "Drag the line to the top edge of your Pocket Taco. Right now the bottom " +
                "${(covered * 100).toInt()}% of the screen is kept for the Taco.", SETTINGS_LOOK, tile = "📏",
                subtitleLines = 2) { onAdjustLine() }
            SettingSwitch("Always use the Taco layout",
                "Keeps everything above the Taco Line even when no controller is connected.",
                force) { force = it; activity.settings.forceTacoMode = it; activity.watcher.refresh() }
        }
    }
    SettingsAnchor("game-window", highlight, positions) {
        SettingsGroup("Game window") {
            GameWindowSection(activity, covered)
            SettingSwitch("Keep other emulators above the Taco",
                "Stops emulators other than RetroArch from going behind your Pocket Taco, by opening them in a " +
                    "window that fits above the Taco Line.",
                fit, Applies.NEXT_GAME) { fit = it; activity.settings.fitEmulators = it }
        }
    }
}

@Composable
fun ScreenModeSection(activity: MainActivity) {
    val st = activity.settings
    var mode by remember { mutableStateOf(st.screenMode) }
    var rotation by remember { mutableStateOf(st.fullRotation) }
    var auto by remember { mutableStateOf(st.autoFullSideways) }
    SettingChoice("Screen mode", "Keep everything above the controller, or use your whole screen.",
        listOf(
            Triple("taco", "🌮 Taco mode", "Menus and games stay above the Taco Line, with the phone upright. " +
                "This is the normal setting."),
            Triple("full", "▭ Full screen (Taco off)", "Menus and games use the whole screen and can turn sideways. For playing with the Taco unclipped " +
                "as a Bluetooth controller, or with another controller. Your Taco settings are kept for when you switch back."),
        ), mode, Applies.NOW,
    ) { mode = it; st.screenMode = it; activity.updateScreenMode() }
    SettingChoice("Which way full screen faces",
        "Which way the screen turns when Taco mode is off. Emulators decide for themselves, usually by following your phone's auto-rotate.",
        listOf(
            Triple("sideways", "Sideways", "Always on its side (either way round)."),
            Triple("turn", "Turns with phone", "Follows how you hold the phone, even if auto-rotate is off."),
            Triple("upright", "Upright", "Always upright, using the whole screen."),
        ), rotation, Applies.NOW,
    ) { rotation = it; st.fullRotation = it; activity.updateScreenMode() }
    SettingSwitch("Turn the phone sideways for full screen",
        "Switches to full screen whenever you hold your phone sideways, and back to Taco mode when you stand it " +
            "upright. A game that's already running keeps its layout until you start the next one." +
            if (mode == "full") " Does nothing right now, because Screen mode is already full screen." else "",
        auto, Applies.NOW,
    ) { auto = it; st.autoFullSideways = it; activity.updateScreenMode() }
}

/**
 * Teach the launcher which Taco button is Select (A) and which is Back (B), so it works
 * whatever codes the controller sends.
 */
@Composable
fun MenuButtonsSection(activity: MainActivity) {
    val st = activity.settings
    var version by remember { mutableIntStateOf(0) }   // bump to redraw after saving
    /** Index into TacoButton.entries we're waiting for, or -1 when not teaching. */
    var step by remember { mutableIntStateOf(-1) }
    val taught = remember { mutableStateMapOf<TacoButton, Pair<Int, Int>>() }
    var note by remember { mutableStateOf<String?>(null) }
    val buttons = TacoButton.entries

    fun stop() { step = -1; activity.onKeyCapture = null }
    fun save() {
        // Keep the controller's own button number only where two buttons send the same code.
        taught.forEach { (b, sig) ->
            val shared = taught.any { (o, s2) -> o != b && s2.first == sig.first }
            st.setSignal(b, sig.first, if (shared) sig.second else 0)
        }
        // The Home button leaves games: follow it if the Taco's Home sends something unusual.
        taught[TacoButton.HOME]?.first?.let { home ->
            val list = loadMappings(activity)
            if (home != android.view.KeyEvent.KEYCODE_BUTTON_MODE && list.any { it.keys == listOf(android.view.KeyEvent.KEYCODE_BUTTON_MODE) }) {
                saveMappings(activity, list.map { m ->
                    if (m.keys == listOf(android.view.KeyEvent.KEYCODE_BUTTON_MODE)) m.copy(keys = listOf(home)) else m
                })
            }
        }
        version++
    }
    fun next() {
        if (step + 1 >= buttons.size) { save(); note = "Saved all your buttons."; stop() } else step++
    }
    fun start() {
        taught.clear(); note = null; step = 0
        activity.onKeyCapture = { e ->
            if (e.action == android.view.KeyEvent.ACTION_UP && step >= 0) {
                activity.lastButton.value = "${buttonName(e.keyCode)} (code ${e.keyCode}, scan ${e.scanCode})"
                val same = taught.entries.firstOrNull { it.value == (e.keyCode to e.scanCode) }
                if (same != null) {
                    note = "That button is already ${same.key.label}. Press ${buttons[step].label}, or tap Skip."
                } else {
                    taught[buttons[step]] = e.keyCode to e.scanCode
                    note = null
                    next()
                }
            }
        }
    }
    LaunchedEffect(step) { if (step >= 0) { kotlinx.coroutines.delay(30000); if (step >= 0) { save(); stop() } } }
    DisposableEffect(Unit) { onDispose { stop() } }

    Text("Teach buttons", color = Color.White)
    Text("Press each button on your controller when asked, so Taco Launcher knows which is which.",
        color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
    Text(
        if (step >= 0) "Press ${buttons[step].label} on your controller…  (${step + 1} of ${buttons.size})" +
            (note?.let { "\n$it" } ?: "")
        else {
            version   // read so the list redraws after saving
            buttons.joinToString("   ") { b ->
                val (code, _) = st.signalFor(b)
                "${b.label} = ${buttonName(code)}"
            } + "\nLast button pressed: ${activity.lastButton.value ?: "none yet"}" + (note?.let { "\n$it" } ?: "")
        },
        color = if (step >= 0) Color(0xFF4CFF9A) else Color(0xFFAAAAAA),
        style = MaterialTheme.typography.bodySmall,
    )
    Text("Swap A and B swaps confirm and back in Taco Launcher's menus only. Game controls don't change.",
        color = Color(0xFF999999), style = MaterialTheme.typography.bodySmall)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { if (step < 0) start() else { save(); stop() } }) {
            Text(if (step < 0) "Teach buttons" else "Done")
        }
        if (step >= 0) TextButton(onClick = { note = null; next() }) { Text("Skip ${buttons[step].label}") }
        if (step < 0) TextButton(onClick = {
            val a = st.signalFor(TacoButton.A); val b = st.signalFor(TacoButton.B)
            st.setSignal(TacoButton.A, b.first, b.second); st.setSignal(TacoButton.B, a.first, a.second)
            version++
        }) { Text("Swap A and B") }
    }
}

