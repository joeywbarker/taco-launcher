package com.pockettaco.salsa.ui

import androidx.compose.foundation.layout.*
import kotlinx.coroutines.launch
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import com.pockettaco.salsa.AppIcon
import com.pockettaco.salsa.buttonName
import com.pockettaco.salsa.TacoButton
import com.pockettaco.salsa.loadMappings
import com.pockettaco.salsa.saveMappings
import com.pockettaco.salsa.FocusKick
import com.pockettaco.salsa.GameNames
import com.pockettaco.salsa.MainActivity
import com.pockettaco.salsa.loadLibrary
import com.pockettaco.salsa.currentAppIcon
import com.pockettaco.salsa.setAppIcon
import com.pockettaco.salsa.canAppearOnTop
import com.pockettaco.salsa.hasBluetoothPermission

/**
 * One entry in Settings: its key, title, what it changes (shown first, so it's always clear
 * whether a setting is for the Taco, this app, or games), what's in it, and its tile.
 */
private data class SettingsPage(val key: String, val title: String, val scope: String, val about: String, val tile: String)

/**
 * The main Settings list: four doors, each answering "what am I changing?".
 * Every setting lives behind exactly one of them.
 */
private val SETTINGS_PAGES = listOf(
    SettingsPage("taco", "Controller",
        "Change how your Pocket Taco or other controller works with Taco Launcher",
        "buttons, touch, shortcut buttons, the Taco Line, full screen mode", "🌮"),
    SettingsPage("app", "This app",
        "Change how Taco Launcher's home screen and game lists look and work",
        "layout, background, console pictures, what opens first, game names, box art, app icon", "🏠"),
    SettingsPage("games", "Playing games",
        "Change how games open and fit above the Taco, in any emulator",
        "games folder, which emulator plays each system, game window, extra options for RetroArch", "🎮"),
    SettingsPage("help", "Help & backup",
        "Run setup again, check what's missing, back up your settings",
        "setup & checkup, backup & restore, about", "✓"),
)

/** Pages opened from a button inside another page: title, what they change, and the page Back returns to. */
private data class SettingsSubpage(val title: String, val scope: String, val parent: String)
private val SETTINGS_SUBPAGES = mapOf(
    "retroarch" to SettingsSubpage("Extra options for RetroArch", "Only changes games played in RetroArch", "games"),
    "handhelds" to SettingsSubpage("Real console screen looks", "Only changes games played in RetroArch", "retroarch"),
    "pictures" to SettingsSubpage("Console pictures", "Change the pictures on Taco Launcher's home screen", "app"),
)

@Composable
fun SettingsScreen(
    activity: MainActivity,
    covered: Float,
    onCoveredChange: (Float) -> Unit,
    onPickFolder: () -> Unit,
    onRescan: () -> Unit,
    onClose: () -> Unit,
    onAdjustLine: () -> Unit = {},
    onAdjustPicture: () -> Unit = {},
) {
    var anyPad by remember { mutableStateOf(activity.settings.anyGamepadCounts) }
    var openOnConnect by remember { mutableStateOf(activity.settings.openOnConnect) }
    var btOk by remember { mutableStateOf(hasBluetoothPermission(activity)) }
    var topOk by remember { mutableStateOf(canAppearOnTop(activity)) }
    val askBt = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { btOk = it }
    // Re-check "Appear on top" when coming back from Android's settings page.
    LaunchedEffect(Unit) {
        while (true) { topOk = canAppearOnTop(activity); kotlinx.coroutines.delay(1000) }
    }
    var fit by remember { mutableStateOf(activity.settings.fitEmulators) }
    var force by remember { mutableStateOf(activity.settings.forceTacoMode) }
    // Settings is split into pages; null = the list of pages.
    var page by remember { mutableStateOf<String?>(null) }
    // Back from a page inside another page goes to that page, otherwise to the list.
    val goBack: () -> Unit = {
        val p = page
        when {
            p == null -> onClose()
            p in SETTINGS_SUBPAGES -> page = SETTINGS_SUBPAGES.getValue(p).parent
            else -> page = null
        }
    }
    DisposableEffect(Unit) {
        val handler: () -> Boolean = { goBack(); true }
        activity.onBackRequest = handler
        onDispose { if (activity.onBackRequest === handler) activity.onBackRequest = null }
    }
    val main = SETTINGS_PAGES.firstOrNull { it.key == page }
    val sub = page?.let { SETTINGS_SUBPAGES[it] }
    val title = main?.title ?: sub?.title ?: "Settings"
    val scope = main?.scope ?: sub?.scope
    // Each page starts at its top.
    val scroll = remember(page) { ScrollState(0) }
    Box(Modifier.fillMaxSize().systemBarsPadding()) {
    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val backFocus = remember { androidx.compose.ui.focus.FocusRequester() }
            // Opening Settings (or a page) slides the screen in; focus asked for mid-slide can be
            // lost, which left the buttons doing nothing. Ask again once it has settled.
            LaunchedEffect(FocusKick.count.intValue, page) {
                androidx.compose.runtime.withFrameNanos { }
                runCatching { backFocus.requestFocus() }
                kotlinx.coroutines.delay(400)
                runCatching { backFocus.requestFocus() }
            }
            OutlinedButton(onClick = goBack,
                modifier = androidx.compose.ui.Modifier.focusRequester(backFocus)) { Text("← Back") }
            Spacer(Modifier.width(12.dp))
            Text(title, style = MaterialTheme.typography.headlineSmall, color = Color.White)
        }
        if (scope != null) Text(scope, color = Color(0xFF8FD3FF), style = MaterialTheme.typography.bodySmall)
        when (page) {
            null -> SETTINGS_PAGES.forEach { p ->
                GameCard(p.title, "${p.scope}.\n${p.about.replaceFirstChar { it.uppercase() }}", SETTINGS_LOOK,
                    tile = p.tile, subtitleLines = 3) { page = p.key }
            }

            // ---- Pocket Taco: the controller, and the space it covers ----
            "taco" -> {
            SettingHeader("Taco Line", "The line where the top of your Pocket Taco sits. Taco Launcher and your " +
                "games always stay above it.")
            Text("Right now the bottom ${(covered * 100).toInt()}% of the screen is kept free for the Taco.",
                color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
            GameCard("Adjust the Taco Line", "Drag the line to the top edge of your Taco. Changes right away.",
                SETTINGS_LOOK, tile = "📏") { onAdjustLine() }
            SettingSwitch("Always use the Taco layout",
                "On: menus stay above the Taco Line even when no controller is connected.",
                force) { force = it; activity.settings.forceTacoMode = it; activity.watcher.refresh() }
            ScreenModeSection(activity)
            MenuButtonsSection(activity)
            TouchControlsSection(activity)
            SettingHeader("When the Taco connects")
            SettingSwitch("Open Taco Launcher when the Taco connects",
                "Clip the Taco on and Taco Launcher comes up by itself. If it's already open, nothing changes.",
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
                "On: any gamepad turns on the Taco layout, not just the Pocket Taco. Useful for other clip-on controllers.",
                anyPad) { anyPad = it; activity.settings.anyGamepadCounts = it; activity.watcher.refresh() }
            val taco by activity.watcher.deviceName.collectAsState()
            val devices by activity.watcher.allDevices.collectAsState()
            Text("Pocket Taco: ${taco ?: "not found"}",
                color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
            Text("Controllers your phone can see: ${devices.joinToString().ifEmpty { "none" }}",
                color = Color(0xFF777777), style = MaterialTheme.typography.bodySmall)
            ButtonMappingSection(activity)
            }

            // ---- Taco Launcher: this app's own look and behaviour ----
            "app" -> {
                HomeLookSection(activity)
                SettingHeader("Console pictures")
                GameCard("Console pictures", "Turn pictures off, change their order, add your own, and the slideshow",
                    SETTINGS_LOOK, tile = "🖼") { page = "pictures" }
                StartSpotSettings()
                var skipSplash by remember { mutableStateOf(!activity.settings.showSplash) }
                SettingSwitch("Skip the intro",
                    "On: Taco Launcher opens straight to the home screen, without the intro animation.",
                    skipSplash, Applies.RESTART) { skipSplash = it; activity.settings.showSplash = !it }
                var keepRunning by remember { mutableStateOf(activity.settings.keepRunning) }
                SettingSwitch("Keep running in the background",
                    "On: when you switch to another app or home screen, Taco Launcher stays where you left it instead " +
                        "of Android closing it. A small note shows in your notifications; tap it to come back.",
                    keepRunning) { keepRunning = it; activity.settings.keepRunning = it; com.pockettaco.salsa.KeepAliveService.update(activity) }
            Text("App icon (the icon you tap on your phone to open Taco Launcher)", color = Color.White)
            var icon by remember { mutableStateOf(currentAppIcon(activity)) }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AppIcon.entries.forEach { option ->
                    val picked = option == icon
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                            .border(if (picked) 3.dp else 1.dp,
                                if (picked) Color.White else Color(0xFF444444), RoundedCornerShape(16.dp))
                            .clickable {
                                if (!picked) { setAppIcon(activity, option); icon = option }
                            }
                            .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Image(painterResource(option.preview), contentDescription = option.label,
                            modifier = Modifier.size(72.dp).clip(RoundedCornerShape(18.dp))
                                .background(Color(0xFF1B1550)))
                        Text(option.label, color = if (picked) Color.White else Color(0xFFAAAAAA),
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            Text("Your phone can take a few seconds to show the new icon.",
                color = Color(0xFF777777), style = MaterialTheme.typography.bodySmall)
                SettingHeader("Game lists")
                FavoriteButtonSection(activity)
                GameNamesSection(activity)
                BoxArtSection(activity)
            }
            "pictures" -> ConsolePicturesPage(activity)

            // ---- Games: finding them, and how they play ----
            "games" -> {
            SettingHeader("Games folder", "Main folder: ${com.pockettaco.salsa.folderLabel(activity.settings.romFolder)}")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onPickFolder) { Text("Choose games folder") }
                OutlinedButton(onClick = onRescan) { Text("Look for new games") }
            }
            SettingHeader("Extra options for RetroArch", "Taco Launcher works with any emulator. RetroArch gets extra " +
                "options because Taco Launcher can set it up for you automatically.")
            GameCard("Extra options for RetroArch", "Game picture, hotkeys, saving and resuming, real console screen looks",
                SETTINGS_LOOK, tile = "▶", subtitleLines = 2) { page = "retroarch" }
            SettingHeader("Game window", "How big games are and where they sit above the Taco Line, in every emulator. " +
                "The Game picture screen in Extra options for RetroArch changes these same settings.")
            GameWindowSection(activity, covered)
            SettingSwitch("Keep other emulators above the Taco",
                "For emulator apps other than RetroArch. On: they open in a pop-up window that fits above the " +
                    "Taco Line, so nothing is hidden behind it. Off: they use the whole screen.",
                fit, Applies.NEXT_GAME) { fit = it; activity.settings.fitEmulators = it }
            SystemsSection(activity, onRescan)
            }
            "retroarch" -> RetroArchGamesSection(activity, onAdjustPicture) { page = "handhelds" }
            "handhelds" -> HandheldScreensSection(activity)

            // ---- Help & backup ----
            "help" -> {
                SettingHeader("Setup & checkup")
                GameCard("Run the setup again", "Walks you through the first-time setup again, step by step. " +
                    "Your other settings are kept. Taco Launcher restarts.", SETTINGS_LOOK, tile = "🧭") {
                    activity.settings.setupDone = false; activity.recreate()
                }
                Text("Below, each item shows a tick when it's done, or a button that takes you straight to the fix.",
                    color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
                SetupCheckSection(activity, onPickFolder)
                SettingHeader("RetroArch and cores", "Test each console once. If a game doesn't start, this tells you " +
                    "which core is missing and how to get it inside RetroArch.")
                val library = remember { loadLibrary(activity) }
                RetroArchCheckSection(activity, library, onFixPicture = onAdjustPicture)
                SettingHeader("Backup & restore")
                BackupSection(activity)
                SettingHeader("About")
                AboutSection(activity)
            }
        }
    }
    ScrollHints(scroll)
    }
}


/**
 * Everything about how RetroArch games look and behave. Taco Launcher applies these itself each
 * time it starts a game (through its own RetroArch settings file), so nothing needs changing
 * inside RetroArch, and your own RetroArch settings are never overwritten.
 */
@Composable
private fun RetroArchGamesSection(activity: MainActivity, onAdjustPicture: () -> Unit, onOpenLooks: () -> Unit) {
    val st = activity.settings
    var full by remember { mutableStateOf(st.retroArchFullScreen) }
    var picture by remember { mutableStateOf(st.raPictureDefault) }
    var commands by remember { mutableStateOf(st.raCommands) }
    var startMenu by remember { mutableStateOf(st.raStartOpensMenu) }
    var ask by remember { mutableStateOf(st.raAskBeforeSwitch) }
    var extras by remember { mutableStateOf(st.raExtras) }
    var menuAbove by remember { mutableStateOf(st.raMenuAboveTaco) }
    Text("Taco Launcher sets these up in RetroArch each time it starts a game. Nothing changes when you open " +
        "RetroArch by itself.",
        color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)

    SettingHeader("Picture")
    GameCard("Game picture", "Choose how tall games are, whether they sit at the top or just above the Taco, " +
        "and how they fill the space.", SETTINGS_LOOK, tile = "🖼") { onAdjustPicture() }
    GameCard("Real console screen looks", "Make handheld games look like the real console's screen, and home " +
        "consoles look like an old TV.", SETTINGS_LOOK, tile = "🕹") { onOpenLooks() }
    SettingSwitch("Full screen (no window frame)",
        "On: games fill the screen with no frame or title bar, and Taco Launcher keeps the picture above the Taco. " +
            "Off: games open in a pop-up window, and the picture options below don't apply.",
        full, Applies.NEXT_GAME) { full = it; st.retroArchFullScreen = it }
    if (full) {
        val sample = remember { com.pockettaco.salsa.SYSTEMS.first { it.id == "snes" } }
        SettingChoice("Picture position",
            "Used for every game. To pick a different one for a single game, hold A on it and choose Screen layout.",
            listOf(
                Triple("auto", "Auto", "Keeps the game's shape, in the game window set in Settings → Playing games."),
                Triple("top", "Top", "Keeps the game's shape, starting at the very top of the screen."),
                Triple("tall", "Tall", "Fills from the top of the screen down to the Taco Line. Best for upright arcade games like 1941."),
            ), picture, Applies.NEXT_GAME,
            preview = { LayoutPreview(activity, sample, com.pockettaco.salsa.RetroArchPlacement.Layout.of(it)) },
        ) { picture = it; st.raPictureDefault = it }
        RaChoice(activity, "smooth", "Smooth picture",
            "On: softens the pixels so the picture looks smoother but blurrier. Off: keeps sharp, blocky pixels.")
        RaChoice(activity, "fps", "Show frames per second", "A small speed counter in the corner of the game.")
    }

    SettingHeader("Hotkeys", "Select + Start opens RetroArch's menu. Home leaves the game and brings you back here. " +
        "These need shortcut buttons turned on (Settings → Controller).")
    SettingSwitch("Let Taco Launcher handle the menu and quitting",
        "On: Select + Start opens RetroArch's menu, and leaving a game closes RetroArch fully so the next game " +
            "starts cleanly (no black screen). Locking the phone also closes the game, so turn on " +
            "\"Resume where you left off\" below to keep your place. Turn this off only if you set up RetroArch's buttons yourself.",
        commands, Applies.NEXT_GAME) { commands = it; st.raCommands = it }
    if (commands) SettingSwitch("Start button alone also opens the menu",
        "Off: only Select + Start opens the menu, so pressing Start to pause a game never brings it up.",
        startMenu, Applies.NEXT_GAME) { startMenu = it; st.raStartOpensMenu = it }
    SettingSwitch("Keep RetroArch's menu above the Taco",
        "On: the menu opens in a simple retro style inside the game's picture, so the Taco never covers it. " +
            "Off: RetroArch's usual menu, which fills the whole screen and is partly hidden behind the Taco.",
        menuAbove, Applies.NEXT_GAME) { menuAbove = it; st.raMenuAboveTaco = it }

    SettingHeader("Saving and resuming")
    SaveStateSettings(activity)
    RaChoice(activity, "resume", "Resume where you left off",
        "On: leaving a game saves your place automatically, and starting it again picks up right there.")
    SettingSwitch("Ask \"Still playing?\" before switching games",
        "Only one RetroArch game can run at a time. On: if you left a game with Home and start a different one, " +
            "Taco Launcher asks whether to go back to the old game or close it, and whether to keep your place in it. " +
            "Off: the new game simply replaces the old one. Using the Exit game hotkey never asks.",
        ask, Applies.NOW) { ask = it; st.raAskBeforeSwitch = it }
    RaChoice(activity, "pauseMenu", "Pause the game while the menu is open",
        "On: the game stops while RetroArch's menu is showing.")

    SettingHeader("Your own RetroArch changes")
    SettingChoice("Which of your RetroArch saves to use",
        "Inside RetroArch you can save your own controls, settings (called overrides) and core options for one " +
            "game or a whole system. This picks which of them Taco Launcher's games use. Core options and saved " +
            "shaders are always used.",
        listOf(
            Triple("remaps", "Controls",
                "Your saved controls are used. Saved settings (overrides) are skipped, because EmuDeck's add borders " +
                    "and stretch the picture behind the Taco. Handheld games with the real console look always keep " +
                    "what you save."),
            Triple("all", "Everything",
                "Everything you saved in RetroArch is used, including EmuDeck's. Careful: it can add borders, stretch " +
                    "the picture behind the Taco, or change the hotkeys."),
            Triple("none", "Nothing",
                "Every game starts with only Taco Launcher's settings and your normal RetroArch setup. Your saved " +
                    "files are ignored, not deleted."),
        ), extras, Applies.NEXT_GAME) { extras = it; st.raExtras = it }
}

/** A three-way RetroArch option: leave it to RetroArch, or force on or off. */
@Composable
private fun RaChoice(activity: MainActivity, key: String, title: String, about: String) {
    var v by remember { mutableStateOf(activity.settings.raChoice(key)) }
    SettingChoice(title, about,
        listOf(
            Triple(0, "Use RetroArch's", "Whatever RetroArch itself is set to."),
            Triple(1, "On", "Always on for games started from Taco Launcher."),
            Triple(2, "Off", "Always off for games started from Taco Launcher."),
        ), v, Applies.NEXT_GAME) { v = it; activity.settings.setRaChoice(key, it) }
}

/** View, background, hidden systems and a reset for the home screen's look. */
@Composable
private fun HomeLookSection(activity: MainActivity) {
    val custom = com.pockettaco.salsa.Custom
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val error = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.pockettaco.salsa.savePicture(activity, uri, custom.backgroundFile(), maxSide = 1600, square = false)
            }
            if (error != null) android.widget.Toast.makeText(activity, error, android.widget.Toast.LENGTH_LONG).show()
            else custom.background = -1
        }
    }
    var confirmReset by remember { mutableStateOf(false) }

    SettingHeader("Home screen layout", "How consoles are shown on the home screen. Tip: on the home screen, Select switches " +
        "the view, and Start (or holding a console) opens its menu.")
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        com.pockettaco.salsa.HomeView.entries.forEach { v ->
            if (custom.homeView == v) Button(onClick = { custom.homeView = v }) { Text(v.label) }
            else OutlinedButton(onClick = { custom.homeView = v }) { Text(v.label) }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Lock the view", color = Color.White)
            Text("On: Select no longer switches the view on the home screen or in game lists. You can still change it here.",
                color = Color(0xFF999999), style = MaterialTheme.typography.bodySmall)
        }
        Switch(custom.viewLocked, { custom.viewLocked = it })
    }
    val view = custom.homeView
    if (view == com.pockettaco.salsa.HomeView.BIG || view == com.pockettaco.salsa.HomeView.SMALL) {
        Text("Icon grid for ${view.label.lowercase()}. Icons resize to fit.",
            color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
        @Composable
        fun stepper(label: String, value: Int, range: IntRange, set: (Int) -> Unit) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(label, color = Color.White, modifier = Modifier.width(70.dp))
                OutlinedButton(onClick = { set(value - 1) }, enabled = value > range.first) { Text("−") }
                Text("$value", color = Color.White, fontWeight = FontWeight.Bold,
                    modifier = Modifier.width(28.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                OutlinedButton(onClick = { set(value + 1) }, enabled = value < range.last) { Text("+") }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                stepper("Columns", custom.gridColumns(view), custom.GRID_COLS) { custom.setGridColumns(view, it) }
                stepper("Rows", custom.gridRows(view), custom.GRID_ROWS) { custom.setGridRows(view, it) }
            }
            GridPreview(custom.gridColumns(view), custom.gridRows(view), activity.settings.coveredFraction)
        }
    }
    SettingHeader("Background")
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        com.pockettaco.salsa.BACKDROPS.forEachIndexed { i, b ->
            val picked = custom.background == i
            Column(
                Modifier.clip(RoundedCornerShape(12.dp))
                    .border(if (picked) 3.dp else 1.dp, if (picked) Color.White else Color(0xFF444444), RoundedCornerShape(12.dp))
                    .clickable { custom.background = i }
                    .padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(10.dp))
                    .background(androidx.compose.ui.graphics.Brush.radialGradient(listOf(b.glow, b.top, b.bottom))))
                Text(b.name, color = Color.White, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { picker.launch("image/*") }) { Text("Use a picture") }
        if (custom.background == -1) TextButton(onClick = { custom.backgroundFile().delete(); custom.background = 0 }) {
            Text("Remove picture")
        }
    }
    Text("Any picture up to 30 MB works. It's resized to fit.", color = Color(0xFF777777),
        style = MaterialTheme.typography.bodySmall)
    if (custom.hidden.isNotEmpty()) OutlinedButton(onClick = { custom.hidden = emptySet() }) {
        Text("Show ${custom.hidden.size} hidden console(s) again")
    }
    if (!confirmReset) TextButton(onClick = { confirmReset = true }) { Text("Reset the home screen look (names, colors, pictures and order)") }
    else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { custom.resetAll(); confirmReset = false }) { Text("Yes, reset the look") }
        TextButton(onClick = { confirmReset = false }) { Text("Cancel") }
    }
}

/** Cover pictures for games, downloaded as they show up. */
@Composable
private fun BoxArtSection(activity: MainActivity) {
    var on by remember { mutableStateOf(activity.settings.boxArt) }
    var cleared by remember { mutableStateOf(false) }
    SettingHeader("Box art")
    SettingSwitch("Show box art",
        "On: each game's cover picture is downloaded the first time it shows in a game list, then kept on your " +
            "phone. Works best when game files have their full names, like \"Pokemon - Crystal Version (USA)\". " +
            "Not available for Arcade.",
        on, Applies.NOW) { on = it; activity.settings.boxArt = it }
    if (on) OutlinedButton(onClick = { com.pockettaco.salsa.BoxArt.clear(); cleared = true }) {
        Text(if (cleared) "✓ Done. Pictures will download again" else "Download all box art again")
    }
}

/** Save everything to one file, or put it back (for reinstalling or a new phone). */
@Composable
private fun BackupSection(activity: MainActivity) {
    var note by remember { mutableStateOf<String?>(null) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) note = com.pockettaco.salsa.Backup.write(activity, uri).fold(
            { "✓ Saved. Keep this file somewhere safe (it's in the folder you picked)." },
            { "Couldn't save: ${it.message}" })
    }
    var confirm by remember { mutableStateOf(false) }
    val load = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) com.pockettaco.salsa.Backup.restore(activity, uri).fold(
            { com.pockettaco.salsa.Backup.restartApp(activity) },
            { note = "Nothing was changed: ${it.message}" })
    }
    Text("Saves all your settings, buttons, per-game choices, pictures and home screen look in one file. " +
        "Make one before reinstalling or moving to a new phone.",
        color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
    GameCard("Back up my settings", "Saves a .zip file wherever you choose. Downloads is a good place.",
        SETTINGS_LOOK, tile = "💾") {
        val day = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
        save.launch("taco-launcher-backup-$day.zip")
    }
    GameCard(if (confirm) "Press again to restore" else "Restore from a backup",
        if (confirm) "This replaces all your current settings with the ones in the backup" else
            "Taco Launcher restarts afterwards and asks you to pick your games folder again (Android requires this)",
        SETTINGS_LOOK, tile = "↺") {
        if (!confirm) confirm = true else { confirm = false; load.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }
    }
    note?.let { Text(it, color = Color(0xFFFFD25A), style = MaterialTheme.typography.bodySmall) }
}

@Composable
private fun AboutSection(activity: MainActivity) {
    val version = runCatching {
        activity.packageManager.getPackageInfo(activity.packageName, 0).versionName
    }.getOrNull()
    Text("🌮 Taco Launcher ${version ?: ""}", color = Color(0xFFFFD25A), fontWeight = FontWeight.Bold)
    Text("Designed by: Joey Wayne Erickson (2026)", color = Color.White)
    Text("Check out his other projects @", color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
    TextButton(onClick = {
        runCatching {
            activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/joeywbarker"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }) { Text("github.com/joeywbarker") }
    Text("Taco Launcher is an independent, fan-made app. It is not affiliated with, endorsed by, or sponsored by GameSir, the makers of the Pocket Taco, RetroArch / Libretro, or any other company. All product names and trademarks belong to their respective owners and are used only to describe compatibility.", color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
    Text("Console and controller pictures: Creative Commons artwork, released by its artist for RetroArch. " +
        "Used under its license; full credit is in the README.", color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
    Text("No games are included. Only play games you own.", color = Color(0xFFAAAAAA),
        style = MaterialTheme.typography.bodySmall)
}

/**
 * Teach the launcher which Taco button is Select (A) and which is Back (B), so it works
 * whatever codes the controller sends.
 */
@Composable
private fun MenuButtonsSection(activity: MainActivity) {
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

    SettingHeader("Teach your buttons", "If a button does the wrong thing in Taco Launcher's menus, press " +
        "Teach buttons and press each button when asked.")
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
    Text("These are for Taco Launcher's menus only. Inside games, each emulator has its own button settings.",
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

/**
 * Save state hotkeys for RetroArch games: on/off, which buttons, and how slots are used.
 * Shown on the RetroArch page.
 */
@Composable
private fun SaveStateSettings(activity: MainActivity) {
    val st = activity.settings
    var on by remember { mutableStateOf(st.raStateHotkeys) }
    var hold by remember { mutableStateOf(st.raHotkeyButton) }
    var save by remember { mutableStateOf(st.raSaveButton) }
    var load by remember { mutableStateOf(st.raLoadButton) }
    var slots by remember { mutableStateOf(st.raSaveSlots) }
    var shaders by remember { mutableStateOf(st.raShaderHotkeys) }
    SettingSwitch("Save state hotkeys",
        "On: ${hold.label} + ${save.label} saves your exact place in the game, and ${hold.label} + ${load.label} loads it " +
            "back. Off: those buttons only do their normal job in the game.",
        on, Applies.NEXT_GAME) { on = it; st.raStateHotkeys = it }
    if (!on) return
    // Each button can only have one job; picking skips buttons the other two already use.
    // Home and Start are left out: Home leaves the game and Select + Start opens the menu.
    val holdChoices = listOf(TacoButton.SELECT, TacoButton.L, TacoButton.R, TacoButton.X, TacoButton.Y)
    val pressChoices = listOf(TacoButton.R, TacoButton.L, TacoButton.X, TacoButton.Y, TacoButton.A, TacoButton.B)
    fun next(list: List<TacoButton>, current: TacoButton, taken: Set<TacoButton>): TacoButton {
        val i = list.indexOf(current)
        for (step in 1..list.size) {
            val c = list[((if (i < 0) 0 else i) + step) % list.size]
            if (c !in taken) return c
        }
        return current
    }
    HotkeyButtonRow("Hold button", "Hold this, then press the save or load button.", hold) {
        hold = next(holdChoices, hold, setOf(save, load)); st.raHotkeyButton = hold
    }
    HotkeyButtonRow("Save button", "Press with the hold button to save.", save) {
        save = next(pressChoices, save, setOf(hold, load)); st.raSaveButton = save
    }
    HotkeyButtonRow("Load button", "Press with the hold button to load.", load) {
        load = next(pressChoices, load, setOf(hold, save)); st.raLoadButton = load
    }
    if (hold != TacoButton.SELECT || save != TacoButton.R || load != TacoButton.L) TextButton(onClick = {
        hold = TacoButton.SELECT; save = TacoButton.R; load = TacoButton.L
        st.raHotkeyButton = hold; st.raSaveButton = save; st.raLoadButton = load
    }) { Text("Reset to Select + R / Select + L") }
    SettingChoice("Save slots",
        null,
        listOf(
            Triple("next", "New slot each time",
                "Each save goes in a new slot, so older saves are kept. Loading always brings back your newest " +
                    "save, even after closing the game."),
            Triple("same", "Always one slot",
                "Each save replaces the last one, so there's only ever one. Loading brings it back."),
        ), slots, Applies.NEXT_GAME) { slots = it; st.raSaveSlots = it }
    SettingSwitch("Shader hotkeys",
        "On: ${hold.label} + L2 and ${hold.label} + R2 flip through shaders (picture filters) while you play, so you " +
            "can see which looks best. To keep one for a whole system: RetroArch menu → Shaders → Save → Save Core Preset.",
        shaders, Applies.NEXT_GAME) { shaders = it; st.raShaderHotkeys = it }
}

@Composable
private fun HotkeyButtonRow(title: String, about: String, current: TacoButton, onChange: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("$title: ${current.label}", color = Color.White)
            Text(about, color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
        }
        OutlinedButton(onClick = onChange) { Text("Change") }
    }
}

/** Which button adds a game to favorites in a game list (Y unless you change it). */
@Composable
private fun FavoriteButtonSection(activity: MainActivity) {
    val options = listOf(TacoButton.Y, TacoButton.X, TacoButton.L, TacoButton.R, null)
    var current by remember { mutableStateOf(activity.settings.favoriteButton) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Favorite button: ${current?.label ?: "Off"}", color = Color.White)
            Text("Adds the game you're on to your favorites. Holding A on a game (or pressing Start) also works.",
                color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
        }
        OutlinedButton(onClick = {
            val next = options[(options.indexOf(current) + 1) % options.size]
            activity.settings.favoriteButton = next; current = next
        }) { Text("Change") }
    }
}

/**
 * One row per system: which emulator it opens with (change to any installed app)
 * and an optional extra folder just for that system.
 */
@Composable
private fun SystemsSection(activity: MainActivity, onRescan: () -> Unit) {
    val installed = remember { com.pockettaco.salsa.installedEmulators(activity) }
    var version by remember { mutableIntStateOf(0) }   // bump to redraw after a change
    var openFor by remember { mutableStateOf<String?>(null) }  // system whose app list is open
    var showAllApps by remember { mutableStateOf(false) }
    var folderFor by remember { mutableStateOf<String?>(null) }
    val allApps = remember(showAllApps) { if (showAllApps) com.pockettaco.salsa.loadApps(activity) else emptyList() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        val id = folderFor
        if (uri != null && id != null) {
            runCatching {
                com.pockettaco.salsa.keepFolderAccess(activity, uri)
            }
            activity.settings.setFolderFor(id, uri)
            version++
            onRescan()
        }
    }

    SettingHeader("Systems", "Choose which app plays each system. You can also give a system its own games folder; " +
        "it then uses only that folder instead of the main one.")
    key(version) {
        com.pockettaco.salsa.SYSTEMS.forEach { system ->
            val chosen = activity.settings.emulatorFor(system.id)
            val current = com.pockettaco.salsa.currentEmulator(activity, system, installed)
            val folder = activity.settings.folderFor(system.id)
            Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Text(system.name, color = Color.White)
                Text(
                    "Plays with: ${current?.name ?: "nothing installed"}${if (chosen == null && current != null) " (automatic)" else ""}" +
                        "   ·   Own folder: ${if (folder == null) "none" else com.pockettaco.salsa.folderLabel(folder)}",
                    color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { openFor = if (openFor == system.id) null else system.id; showAllApps = false }) {
                        Text(if (openFor == system.id) "Close" else "Change app")
                    }
                    OutlinedButton(onClick = { folderFor = system.id; picker.launchFolderPicker() }) { Text("Own folder") }
                    if (folder != null) TextButton(onClick = {
                        activity.settings.setFolderFor(system.id, null); version++; onRescan()
                    }) { Text("Remove folder") }
                }
                if (openFor == system.id) {
                    fun pick(pkg: String?) {
                        activity.settings.setEmulatorFor(system.id, pkg); openFor = null; version++
                    }
                    TextButton(onClick = { pick(null) }) { Text("Automatic (best app you have installed)") }
                    installed.filter { system.id in it.systems }.forEach { emu ->
                        TextButton(onClick = { pick(emu.pkg) }) {
                            Text(emu.name + if (emu.pkg == current?.pkg) "  ✓" else "")
                        }
                    }
                    if (!showAllApps) TextButton(onClick = { showAllApps = true }) { Text("Show all apps…") }
                    else allApps.forEach { app ->
                        TextButton(onClick = { pick(app.pkg) }) {
                            Text(app.label + if (app.pkg == current?.pkg) "  ✓" else "")
                        }
                    }
                }
            }
        }
    }
}

/** How game names look: tidy title by default, with switches to add details back. */
@Composable
private fun GameNamesSection(activity: MainActivity) {
    val st = activity.settings
    SettingHeader("Game names", "Game names are tidied up by default. Turn these on to show more of the file name.")
    val example = "Tetris (NINTENDO) 1989 USA V1.1 (Proto).gb"
    Text("Example: $example  →  ${GameNames.label(example, example.substringBeforeLast('.'))}",
        color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
    // Six switches, linked: "entire file name" means all five details are on. Turning it on
    // turns them all on; turning any detail off turns it off (and all five on turns it on).
    val details = listOf(
        "nameRegion" to "Show country / region (US, EU, JP…)",
        "nameYear" to "Show year",
        "namePublisher" to "Show developer or publisher",
        "nameExtension" to "Show file extension (.gba, .zip…)",
        "nameTags" to "Show extra tags (Prototype, Beta, version numbers)",
    )
    fun get(key: String): Boolean = when (key) {
        "nameFull" -> GameNames.showFullName
        "nameRegion" -> GameNames.showRegion
        "nameYear" -> GameNames.showYear
        "namePublisher" -> GameNames.showPublisher
        "nameExtension" -> GameNames.showExtension
        else -> GameNames.showTags
    }
    fun put(key: String, on: Boolean) {
        when (key) {
            "nameFull" -> GameNames.showFullName = on
            "nameRegion" -> GameNames.showRegion = on
            "nameYear" -> GameNames.showYear = on
            "namePublisher" -> GameNames.showPublisher = on
            "nameExtension" -> GameNames.showExtension = on
            else -> GameNames.showTags = on
        }
        st.setNameFlag(key, on)
    }
    fun toggle(key: String, on: Boolean) {
        put(key, on)
        if (key == "nameFull") {
            if (on) details.forEach { put(it.first, true) }
        } else if (!on) put("nameFull", false)
        else if (details.all { get(it.first) }) put("nameFull", true)
    }
    @Composable
    fun option(key: String, label: String) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = Color.White, modifier = Modifier.weight(1f))
            Switch(get(key), { toggle(key, it) })
        }
    }
    Text("These apply to every system. To change them for one system, press Start on it on the home screen, then choose Game names.",
        color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
    option("nameFull", "Show the full file name")
    details.forEach { (key, label) -> option(key, label) }
}

/**
 * A little phone showing what the home screen grid will look like: the icon area on top,
 * the black strip where the Taco sits, and circles sized the same way the real screen sizes them.
 */
@Composable
private fun GridPreview(cols: Int, rows: Int, covered: Float) {
    val config = androidx.compose.ui.platform.LocalConfiguration.current
    val screenW = config.screenWidthDp.toFloat().coerceAtLeast(1f)
    val screenH = config.screenHeightDp.toFloat().coerceAtLeast(1f)
    val previewW = 86.dp
    val previewH = previewW * (screenH / screenW)
    val colors = listOf(Color(0xFF7B5CFF), Color(0xFF34C3FF), Color(0xFFFF5C8A), Color(0xFF4CFF9A),
        Color(0xFFFFC34C), Color(0xFFB45CFF))
    androidx.compose.foundation.Canvas(
        Modifier.width(previewW).height(previewH)
            .clip(RoundedCornerShape(10.dp)).background(Color(0xFF15122E))
            .border(2.dp, Color(0xFF666666), RoundedCornerShape(10.dp))
    ) {
        val scale = size.width / screenW          // pixels per real dp
        val topH = size.height * (1f - covered)
        // Same sizing as the home screen: header ~150dp, 8dp side padding, ~50dp label room.
        val header = 150f + 76f   // logo + title, then the shortcut strip
        // The strip of six small shortcut icons above the grid.
        for (k in 0 until 6) {
            drawCircle(Color(0x99FFFFFF), radius = 20f * scale,
                center = androidx.compose.ui.geometry.Offset((8f + (screenW - 16f) / 6 * (k + 0.5f)) * scale, (150f + 30f) * scale))
        }
        val gridW = screenW - 16f
        val gridH = (screenH * (1f - covered) - header).coerceAtLeast(60f)
        val cellW = gridW / cols
        val cellH = gridH / rows
        val icon = minOf(cellW - 14f, cellH - 50f).coerceIn(28f, 170f)
        val rowH = icon + 8f + 20f + 22f   // icon + ring + padding + label, like the real one
        var i = 0
        var y = header + 10f
        while (y * scale < topH) {
            for (c in 0 until cols) {
                val cx = (8f + cellW * c + cellW / 2) * scale
                val cy = (y + icon / 2) * scale
                drawCircle(colors[i++ % colors.size], radius = icon / 2 * scale,
                    center = androidx.compose.ui.geometry.Offset(cx, cy))
                drawRect(Color(0x66FFFFFF), topLeft = androidx.compose.ui.geometry.Offset(cx - icon / 3 * scale, cy + (icon / 2 + 10f) * scale),
                    size = androidx.compose.ui.geometry.Size(icon * 2 / 3 * scale, 4f * scale))
            }
            y += rowH
        }
        // The Taco strip, drawn last so icons that would scroll off are hidden under it.
        drawRect(Color.Black, topLeft = androidx.compose.ui.geometry.Offset(0f, topH),
            size = androidx.compose.ui.geometry.Size(size.width, size.height - topH))
        // Header bar (logo + title), so the preview reads like the real screen.
        drawRect(Color(0x33FFFFFF), topLeft = androidx.compose.ui.geometry.Offset(20f * scale, 50f * scale),
            size = androidx.compose.ui.geometry.Size(size.width * 0.5f, 10f * scale))
    }
}


/**
 * Taco mode or full screen ("Taco off"). The Taco still works as a Bluetooth controller when it's
 * unclipped, and so does any other controller, so full screen lets games use the whole screen and
 * turn sideways. Taco mode stays the default.
 */
@Composable
private fun ScreenModeSection(activity: MainActivity) {
    val st = activity.settings
    var mode by remember { mutableStateOf(st.screenMode) }
    var rotation by remember { mutableStateOf(st.fullRotation) }
    var auto by remember { mutableStateOf(st.autoFullSideways) }
    SettingChoice("Screen mode", "Play with the Pocket Taco clipped on, or with it off (or another controller).",
        listOf(
            Triple("taco", "🌮 Taco mode", "Menus and games stay above the Taco Line, with the phone upright. " +
                "This is the normal setting."),
            Triple("full", "▭ Full screen (Taco off)", "Menus and games use the whole screen and can turn sideways. For playing with the Taco unclipped " +
                "as a Bluetooth controller, or with another controller. Your Taco settings are kept for when you switch back."),
        ), mode, Applies.NOW,
    ) { mode = it; st.screenMode = it; activity.updateScreenMode() }
    SettingChoice("Which way full screen faces",
        "Only for full screen. This turns Taco Launcher's menus. Emulators decide for themselves, usually by following your phone's auto-rotate.",
        listOf(
            Triple("sideways", "Sideways", "Always on its side (either way round)."),
            Triple("turn", "Turns with phone", "Follows how you hold the phone, even if auto-rotate is off."),
            Triple("upright", "Upright", "Always upright, using the whole screen."),
        ), rotation, Applies.NOW,
    ) { rotation = it; st.fullRotation = it; activity.updateScreenMode() }
    SettingSwitch("Turn the phone sideways for full screen",
        "On: in Taco mode, hold the phone sideways for a moment to switch to full screen, and stand it upright " +
            "to go back. (Your phone can't tell when the Taco is unclipped, so turning it is the signal.) A game " +
            "that's already running keeps its layout until you start the next one." +
            if (mode == "full") " Does nothing right now, because Screen mode is already full screen." else "",
        auto, Applies.NOW,
    ) { auto = it; st.autoFullSideways = it; activity.updateScreenMode() }
}
