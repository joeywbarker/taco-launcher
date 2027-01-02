package com.pockettaco.salsa.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.pockettaco.salsa.Custom
import com.pockettaco.salsa.FocusKick
import com.pockettaco.salsa.MainActivity
import com.pockettaco.salsa.TouchControls
import com.pockettaco.salsa.currentAppIcon
import com.pockettaco.salsa.folderLabel
import com.pockettaco.salsa.loadLibrary
import com.pockettaco.salsa.startSpotName

/**
 * Settings, reorganised. It used to be four tabs that each opened into a
 * very long page of options. Now it is two levels, like Nova or Niagara:
 * a short list of categories (see SettingsNav.kt), each opening a short
 * hub of pages, and each page holding one job in a few anchored blocks.
 * Search jumps straight to a setting: it opens the page, scrolls to the
 * block holding it and highlights that block briefly.
 *
 * The sections themselves live in per-area files (SettingsAppearance.kt,
 * SettingsGames.kt, SettingsController.kt and friends). No setting moved
 * house in the prefs: every key and behaviour is exactly as before.
 */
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
    val st = activity.settings
    // The page being shown; null = the category list.
    var page by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var showProDialog by remember { mutableStateOf(false) }
    // The anchor a search result asked to land on, and where blocks sit.
    var highlight by remember { mutableStateOf<String?>(null) }
    var highlightTick by remember { mutableIntStateOf(0) }
    val blockPos = remember { mutableStateMapOf<String, Int>() }

    val goBack: () -> Unit = {
        val p = page
        when {
            p == null && query.isNotEmpty() -> query = ""
            p == null -> onClose()
            else -> { highlight = null; page = settingsParentOf(p) }
        }
    }
    DisposableEffect(Unit) {
        val handler: () -> Boolean = { goBack(); true }
        activity.onBackRequest = handler
        onDispose { if (activity.onBackRequest === handler) activity.onBackRequest = null }
    }

    val info = page?.let { SETTINGS_PAGES[it] }
    val title = info?.title ?: "Settings"
    val scope = info?.scope
    // Each page starts at its top.
    val scroll = remember(page) { ScrollState(0) }

    // Land on the block a search result named: scroll to it, keep the
    // highlight for a few seconds, then let it fade.
    LaunchedEffect(page, highlight, highlightTick) {
        val target = highlight ?: return@LaunchedEffect
        androidx.compose.runtime.withFrameNanos { }
        androidx.compose.runtime.withFrameNanos { }
        blockPos[target]?.let { y -> runCatching { scroll.animateScrollTo((y - 70).coerceAtLeast(0)) } }
        kotlinx.coroutines.delay(3000)
        if (highlight == target) highlight = null
    }
    LaunchedEffect(page) { blockPos.clear() }

    val tacoName by activity.watcher.deviceName.collectAsState()

    /** One-line current state for a category row on the top-level list. */
    fun categorySummary(key: String): String = when (key) {
        "appearance" -> "${Custom.theme.label} theme · ${Custom.homeView.label} view"
        "homeapps" -> "Drawer ${st.appsView.label} · starts on ${startSpotName(Custom.startSpot)}"
        "games" -> "Folder: ${folderLabel(st.romFolder)}"
        "scraper" -> if (st.boxArt) "Game artwork shown in lists" else "Game artwork hidden in lists"
        "controller" -> if (tacoName != null) "Pocket Taco connected" else "Pocket Taco not found"
        "sound" -> if (st.uiSounds) "Sounds on · ${soundPackLabel(st.soundPack)}" else "Sounds off"
        "system" -> if (com.pockettaco.salsa.ProBilling.isPro) "Supporter, thank you!" else "Free, no ads"
        else -> ""
    }

    /** One hub row: name, its current state, and where it goes. */
    @Composable
    fun hubRow(rowTitle: String, summary: String, tile: String, target: String) {
        GameCard(rowTitle, summary, SETTINGS_LOOK, tile = tile, subtitleLines = 2) {
            highlight = null
            page = target
        }
    }

    Box(Modifier.fillMaxSize().systemBarsPadding()) {
    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val backFocus = remember { FocusRequester() }
            // Opening Settings (or a page) slides the screen in; focus asked for mid-slide can be
            // lost, which left the buttons doing nothing. Ask again once it has settled.
            LaunchedEffect(FocusKick.count.intValue, page) {
                androidx.compose.runtime.withFrameNanos { }
                runCatching { backFocus.requestFocus() }
                kotlinx.coroutines.delay(400)
                runCatching { backFocus.requestFocus() }
            }
            OutlinedButton(onClick = goBack,
                modifier = Modifier.focusRequester(backFocus)) { Text("← Back") }
            Spacer(Modifier.width(12.dp))
            Text(title, style = MaterialTheme.typography.headlineSmall, color = Color.White)
        }
        if (scope != null) Text(scope, color = Color(0xFF8FD3FF), style = MaterialTheme.typography.bodySmall)

        when (page) {
            null -> {
                // The search box only starts typing when you pick it (tap, or A on the controller).
                // Typing uses Taco Launcher's own keyboard right below the box, above the Taco Line
                // (the phone's keyboard would open under the Taco).
                var typing by remember { mutableStateOf(false) }
                val boxFocus = remember { FocusRequester() }
                var boxFocused by remember { mutableStateOf(false) }
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp)
                        .border(if (boxFocused || typing) 2.dp else 1.dp,
                            if (boxFocused || typing) Color.White else Color(0xFF777777), RoundedCornerShape(4.dp))
                        .focusRequester(boxFocus)
                        .onFocusChanged { boxFocused = it.isFocused }
                        .clickable { typing = !typing }
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (query.isEmpty()) "🔍  Search settings" else "🔍  $query" + if (typing) "▏" else "",
                        color = if (query.isEmpty()) Color(0xFFAAAAAA) else Color.White, modifier = Modifier.weight(1f))
                    if (query.isNotEmpty()) TextButton(onClick = { query = "" }) { Text("✕") }
                }
                if (typing) TacoKeyboard(query, { query = it }, onDone = {
                    typing = false
                    runCatching { boxFocus.requestFocus() }
                })
                if (query.isBlank()) {
                    SETTINGS_CATEGORIES.forEach { c ->
                        GameCard(c.title, "${categorySummary(c.key)}\n${c.blurb}", SETTINGS_LOOK,
                            tile = c.tile, subtitleLines = 3) { page = c.key }
                    }
                } else {
                    val hits = searchSettings(query)
                    if (hits.isEmpty()) Text("No settings match \"${query.trim()}\".", color = Color(0xFFAAAAAA))
                    hits.forEach { e ->
                        GameCard(e.title, "${e.breadcrumb()}\n${e.about}", SETTINGS_LOOK, tile = "→",
                            subtitleLines = 3) {
                            query = ""
                            highlight = e.anchor
                            highlightTick++
                            page = e.page
                        }
                    }
                }
            }

            // ---- Hubs: a short list of pages, each with its current state ----
            "appearance" -> {
                hubRow("Theme", "${Custom.theme.label} · ${Custom.theme.about}", "🎨", "theme")
                hubRow("Home screen", "${Custom.homeView.label} view · background and reset",
                    "🏠", "home-look")
                hubRow("Console artwork",
                    if (Custom.slideshow) "Slideshow on · console pictures"
                    else "Slideshow off · console pictures", "🖼", "pictures")
                hubRow("Bottom bar",
                    if (TouchControls.hintStyle.value == "hidden") "Hidden"
                    else "Shown · ${hintStyleLabel(TouchControls.hintStyle.value)}", "▬", "bottom-bar")
                hubRow("App icon", currentAppIcon(activity).label, "🌮", "app-icon")
            }
            "homeapps" -> {
                hubRow("Starts on", startSpotName(Custom.startSpot), "🚀", "startup")
                hubRow("Apps drawer", "${st.appsView.label} view · sorted by ${st.appsSort.label.lowercase()}",
                    "▦", "apps-drawer")
                hubRow("Game lists", "Favorite button: ${st.favoriteButton?.label ?: "Off"} · game names",
                    "☰", "game-lists")
                hubRow("Touch controls", if (TouchControls.enabled.value) "On" else "Off", "👆", "touch")
            }
            "games" -> {
                hubRow("Games folder & systems", "Folder: ${folderLabel(st.romFolder)}", "📁", "library")
                val raSummary = listOf(
                    if (st.retroArchFullScreen) "Full screen" else "Pop-up window",
                    when (st.raExtras) { "all" -> "All overrides"; "none" -> "Clean start"; else -> "Remaps kept" },
                    if (st.raStateHotkeys) "Hotkeys on" else "Hotkeys off",
                ).joinToString(" · ")
                hubRow("RetroArch options", raSummary, "▶", "retroarch")
            }
            "scraper" -> {
                hubRow("Scraper", "Scrape all consoles in one go, with coverage counts", "🔍", "scrape-all")
                hubRow("Game artwork",
                    if (st.boxArt) "Shown in lists · box art, title screens, screenshots"
                    else "Hidden in lists · box art, title screens, screenshots", "🎴", "game-art")
                hubRow("System artwork", "System icons, console pictures and controller pictures per system", "🕹", "system-art")
            }
            "controller" -> {
                hubRow("Connection",
                    (if (tacoName != null) "Pocket Taco connected" else "Pocket Taco not found") +
                        if (st.openOnConnect) " · opens on connect" else "",
                    "🔗", "connection")
                hubRow("Screen & Taco Line",
                    "${if (st.screenMode == "full") "Full screen" else "Taco mode"} · " +
                        "bottom ${(covered * 100).toInt()}% kept for the Taco", "📏", "screen")
                hubRow("Buttons & shortcuts", "Teach buttons · swap A and B · combos for any app",
                    "🎛", "buttons")
            }
            "system" -> {
                hubRow("Setup & checks", "Setup, controls cheat sheet, checklist, RetroArch cores",
                    "✓", "setup")
                hubRow("Permissions", "Nearby devices · appear on top · button helper · notifications",
                    "🔐", "permissions")
                hubRow("Backup & restore", "Save your settings to a file, or load them back", "💾", "backup")
                hubRow("About & Buy me a taco",
                    if (com.pockettaco.salsa.ProBilling.isPro) "Supporter, thank you!" else "Version, updates and the Supporter pack",
                    "★", "about")
            }

            // ---- Appearance pages ----
            "theme" -> SettingsAnchor("theme", highlight, blockPos) {
                SettingsGroup("Theme") { ThemesSection() }
            }
            "home-look" -> SettingsAnchor("home-look", highlight, blockPos) {
                SettingsGroup("Home screen") { HomeLookSection(activity) { showProDialog = true } }
            }
            "pictures" -> SettingsAnchor("pictures", highlight, blockPos) {
                ConsolePicturesPage(activity)
            }
            "bottom-bar" -> SettingsAnchor("bottom-bar", highlight, blockPos) {
                SettingsGroup("Bottom bar") { ButtonGuideSettings(activity) }
            }
            "app-icon" -> SettingsAnchor("app-icon", highlight, blockPos) {
                SettingsGroup("App icon") { AppIconSection(activity) }
            }

            // ---- Home & Apps pages ----
            "startup" -> {
                SettingsAnchor("starts-on", highlight, blockPos) {
                    SettingsGroup("Starts on") { StartSpotSettings() }
                }
                SettingsAnchor("startup-more", highlight, blockPos) {
                    SettingsGroup("Startup") { StartupMoreSection(activity) }
                }
            }
            "apps-drawer" -> SettingsAnchor("apps-drawer", highlight, blockPos) {
                SettingsGroup("Apps drawer") { AppsDrawerSection(activity) }
            }
            "game-lists" -> {
                SettingsAnchor("favorite-button", highlight, blockPos) {
                    SettingsGroup("Favorites") { FavoriteButtonSection(activity) }
                }
                SettingsAnchor("game-names", highlight, blockPos) {
                    SettingsGroup("Game names") {
                        MoreSection("Name details", startOpen = highlight == "game-names") {
                            GameNamesSection(activity)
                        }
                    }
                }
            }
            "touch" -> SettingsAnchor("touch", highlight, blockPos) {
                SettingsGroup("Touch") { TouchControlsSection(activity) }
            }

            // ---- Games & Emulators pages ----
            "library" -> {
                SettingsAnchor("games-folder", highlight, blockPos) {
                    SettingsGroup("Games folder") {
                        LibraryFolderSection(activity, onPickFolder, onRescan)
                    }
                }
                SettingsAnchor("systems", highlight, blockPos) {
                    SettingsGroup("Systems") { SystemsSection(activity, onRescan) }
                }
            }
            "retroarch" -> SettingsAnchor("retroarch", highlight, blockPos) {
                RetroArchGamesSection(activity, onAdjustPicture) { page = "handhelds" }
            }
            "handhelds" -> SettingsAnchor("handhelds", highlight, blockPos) {
                HandheldScreensSection(activity)
            }

            // ---- Scraper & Artwork pages ----
            "scrape-all" -> SettingsAnchor("scraper", highlight, blockPos) {
                SettingsGroup("Scraper",
                    "One place for every artwork scrape, like Batocera. Nothing downloads until you press scrape.") {
                    ScraperSection(activity)
                }
            }
            "game-art" -> SettingsAnchor("game-art", highlight, blockPos) {
                SettingsGroup("Game artwork") { BoxArtSection(activity) }
            }
            "system-art" -> SettingsAnchor("system-art", highlight, blockPos) {
                SettingsGroup("System artwork") { SystemArtSection(activity) }
            }

            // ---- Controller & Taco pages ----
            "connection" -> SettingsAnchor("connection", highlight, blockPos) {
                SettingsGroup("Connection & Setup") { ConnectionSection(activity) }
            }
            "screen" -> ScreenSection(activity, covered, onAdjustLine, highlight, blockPos)
            "buttons" -> {
                SettingsAnchor("teach-buttons", highlight, blockPos) {
                    SettingsGroup("Buttons") { MenuButtonsSection(activity) }
                }
                SettingsAnchor("shortcuts", highlight, blockPos) {
                    SettingsGroup("Shortcut buttons") { ButtonMappingSection(activity) }
                }
            }

            // ---- Sound page (the category opens the page itself) ----
            "sound" -> SettingsAnchor("sound", highlight, blockPos) {
                SettingsGroup("Sound & Haptics") { SoundSection(activity) { showProDialog = true } }
            }

            // ---- System pages ----
            "setup" -> {
                SettingsAnchor("run-setup", highlight, blockPos) {
                    SettingsGroup("Setup") {
                        GameCard("Run the setup again", "Walks you through buttons, the Taco Line, your games folder and the " +
                            "RetroArch check. Your other settings are kept. Taco Launcher restarts.", SETTINGS_LOOK, tile = "🧭",
                            subtitleLines = 3) {
                            activity.settings.setupDone = false; activity.recreate()
                        }
                    }
                }
                SettingsAnchor("controls-sheet", highlight, blockPos) {
                    SettingsGroup("My controls & hotkeys",
                        "Your active button bindings and in-game shortcuts right now.") {
                        ControlsCheatSheet(activity)
                    }
                }
                SettingsAnchor("checklist", highlight, blockPos) {
                    SettingsGroup("Checklist", "A quick check of the permissions, folders and emulators Taco Launcher needs. " +
                        "Each item shows a tick, or a button that takes you straight to the fix.") {
                        SetupCheckSection(activity, onPickFolder)
                    }
                }
                SettingsAnchor("cores-check", highlight, blockPos) {
                    SettingsGroup("RetroArch and cores", "Test each console to check RetroArch has the core it needs. " +
                        "If one is missing, it shows how to get it inside RetroArch.") {
                        val library = remember { loadLibrary(activity) }
                        RetroArchCheckSection(activity, library, onFixPicture = onAdjustPicture)
                    }
                }
            }
            "permissions" -> SettingsAnchor("permissions", highlight, blockPos) {
                SettingsGroup("Permissions") { PermissionsSection(activity) }
            }
            "backup" -> SettingsAnchor("backup", highlight, blockPos) {
                SettingsGroup("Backup & restore") { BackupSection(activity) }
            }
            "about" -> SettingsAnchor(listOf("pro", "about"), highlight, blockPos) {
                SettingsGroup("About") { AboutSection(activity) }
            }
        }
    }
    ScrollHints(scroll)
    }
    if (showProDialog) {
        TacoProDialog(activity = activity, askOnceInvite = false) { showProDialog = false }
    }
}

/** The label for a bottom bar style id, for hub summaries. */
private fun hintStyleLabel(style: String): String = when (style) {
    "buttons" -> "Controller buttons"
    "touch" -> "Touch screen"
    else -> "Automatic"
}

/** The label for a UI sound pack id, for hub summaries. */
private fun soundPackLabel(pack: String): String = when (pack) {
    "8bit" -> "8-Bit Pulse"
    "chime" -> "Handheld Chime"
    "soft" -> "Soft Cartridge"
    else -> "Classic Taco"
}
