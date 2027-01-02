package com.pockettaco.salsa.ui

/**
 * The Settings map: categories, pages and the search index, as plain data
 * with no Compose in it, so the structure itself is unit tested.
 *
 * Settings used to be four long tabs; opening one dropped you into a sea
 * of options. Now it is two levels, like Nova or Niagara: a short list of
 * categories, each opening a short hub of pages, each page holding one
 * job. Every setting from the old tabs lives on exactly one page below,
 * with the same prefs keys and the same behaviour; only where it sits
 * changed. A page key is either a category key (its hub, or for Sound the
 * page itself) or one of the subpage keys in [SETTINGS_PAGES].
 */

/** One top-level Settings category: its key, title, tile and one-line promise. */
data class SettingsCategory(val key: String, val title: String, val tile: String, val blurb: String)

/** The seven categories, in the order they are shown. */
val SETTINGS_CATEGORIES = listOf(
    SettingsCategory("appearance", "Appearance", "🎨",
        "Theme, home screen, console artwork and the app icon"),
    SettingsCategory("homeapps", "Home & Apps", "🏠",
        "What opens first, the apps drawer, game lists and touch"),
    SettingsCategory("games", "Games & Emulators", "🎮",
        "Your games folder, which emulator runs each system, and RetroArch"),
    SettingsCategory("scraper", "Scraper & Artwork", "🔍",
        "Scrape system icons, box art, title screens and screenshots, or import your own"),
    SettingsCategory("controller", "Controller & Taco", "🌮",
        "Connection, the screen split and the Taco Line, buttons and shortcuts"),
    SettingsCategory("sound", "Sound & Haptics", "🔊",
        "Menu sounds, sound packs and vibration ticks"),
    SettingsCategory("system", "System", "🛠",
        "Setup and checks, permissions, backup and about"),
)

/**
 * One page inside a category: title, what it changes, and the page Back
 * returns to (null for a category hub, where Back leaves Settings).
 * Category hubs use the category key as their page key.
 */
data class SettingsPageInfo(val title: String, val scope: String, val parent: String?)

val SETTINGS_PAGES: Map<String, SettingsPageInfo> = mapOf(
    // Hubs (parent null). Sound has no hub: its category opens the page itself.
    "appearance" to SettingsPageInfo("Appearance",
        "How Taco Launcher looks: theme, home screen, artwork and icon", null),
    "homeapps" to SettingsPageInfo("Home & Apps",
        "What opens first, the apps drawer, game lists and touch", null),
    "games" to SettingsPageInfo("Games & Emulators",
        "Your games folder, emulators, and RetroArch options", null),
    "scraper" to SettingsPageInfo("Scraper & Artwork",
        "Artwork for your consoles and games: scrape it or import your own", null),
    "controller" to SettingsPageInfo("Controller & Taco",
        "Controller setup, the screen split, and shortcut buttons", null),
    "sound" to SettingsPageInfo("Sound & Haptics",
        "Sounds and vibration ticks while you move through menus", null),
    "system" to SettingsPageInfo("System",
        "Setup, permissions, backup, and about Taco Launcher", null),
    // Appearance pages
    "theme" to SettingsPageInfo("Theme",
        "The colours, background and home screen layouts. Changes right away, no restart needed.", "appearance"),
    "home-look" to SettingsPageInfo("Home screen",
        "View, background, and resetting the home screen look", "appearance"),
    "pictures" to SettingsPageInfo("Console artwork",
        "The pictures on Taco Launcher's home screen", "appearance"),
    "bottom-bar" to SettingsPageInfo("Bottom bar",
        "The strip along the bottom of the home screen and game lists: A Open, B Back, Select View, Start Menu.", "appearance"),
    "app-icon" to SettingsPageInfo("App icon",
        "The Taco Launcher icon on your phone's home screen and app list", "appearance"),
    // Home & Apps pages
    "startup" to SettingsPageInfo("Starts on",
        "Which console or screen is picked when Taco Launcher opens, and what happens at startup", "homeapps"),
    "apps-drawer" to SettingsPageInfo("Apps drawer",
        "Categories, favorites, search, grid list or compact view, sorting, icon size and hidden apps", "homeapps"),
    "game-lists" to SettingsPageInfo("Game lists",
        "The favorite button, and how game names look in your lists", "homeapps"),
    "touch" to SettingsPageInfo("Touch controls",
        "Tap and swipe through Taco Launcher's menus", "homeapps"),
    // Games & Emulators pages
    "library" to SettingsPageInfo("Games folder & systems",
        "The folder Taco Launcher looks in for games, and which emulator runs each system", "games"),
    "retroarch" to SettingsPageInfo("RetroArch Integration",
        "Only changes games played in RetroArch", "games"),
    "handhelds" to SettingsPageInfo("Real console screen looks",
        "Only changes games played in RetroArch", "retroarch"),
    // Scraper & Artwork pages
    "scrape-all" to SettingsPageInfo("Scraper",
        "Scrape artwork for all your consoles in one go: system icons, box art, title screens and screenshots", "scraper"),
    "game-art" to SettingsPageInfo("Game artwork",
        "Box art, title screens and screenshots for the games in your library", "scraper"),
    "system-art" to SettingsPageInfo("System artwork",
        "System icons, console pictures and controller pictures for each system", "scraper"),
    // Controller & Taco pages
    "connection" to SettingsPageInfo("Connection",
        "Opening when the Taco connects, and which controllers count as a Taco", "controller"),
    "screen" to SettingsPageInfo("Screen & Taco Line",
        "How the screen splits around the Taco, and where games appear", "controller"),
    "buttons" to SettingsPageInfo("Buttons & shortcuts",
        "Teach buttons, and button combos that work in any game or app", "controller"),
    // System pages
    "setup" to SettingsPageInfo("Setup & checks",
        "Run setup again, your controls at a glance, and what Taco Launcher still needs", "system"),
    "permissions" to SettingsPageInfo("Permissions",
        "What Android allows Taco Launcher to do, what each one is for, and how to change it", "system"),
    "backup" to SettingsPageInfo("Backup & restore",
        "Save your settings to a file, or load them back", "system"),
    "about" to SettingsPageInfo("About & Buy me a taco",
        "Version, updates, the Supporter pack, and credits", "system"),
)

/** The page Back goes to from [page], or null when Back leaves Settings. */
fun settingsParentOf(page: String): String? = SETTINGS_PAGES[page]?.parent

/** The category a page belongs to (itself for hubs), or null if unknown. */
fun settingsCategoryOf(page: String): String? {
    var p: String? = page
    val seen = mutableSetOf<String>()
    while (p != null && p !in SETTINGS_CATEGORIES.map { it.key }.toSet() && seen.add(p)) {
        p = SETTINGS_PAGES[p]?.parent
    }
    return p?.takeIf { key -> SETTINGS_CATEGORIES.any { it.key == key } }
}

/**
 * One searchable setting: its name, one-line description, the page it
 * lives on, and the anchor of the block holding it on that page, so a
 * search result can open the page scrolled to the block and highlight it.
 */
data class SettingsEntry(val title: String, val about: String, val page: String, val anchor: String)

/** Everything the Settings search can find. Keep in step with the pages. */
val SETTINGS_ENTRIES = listOf(
    // Controller & Taco: Connection
    SettingsEntry("Open Taco Launcher when Taco connects", "Opens this app the moment you clip on your Pocket Taco.", "connection", "connection"),
    SettingsEntry("Treat any controller like a Pocket Taco", "Turns on the Taco layout for other Bluetooth or USB gamepads too.", "connection", "connection"),
    SettingsEntry("Connected controllers & Taco status", "Shows whether your Pocket Taco is found, and other gamepads your phone sees.", "connection", "connection"),
    // Controller & Taco: Screen & Taco Line
    SettingsEntry("Screen mode", "Taco mode or full screen: keep everything above the controller, or use the whole screen.", "screen", "screen-mode"),
    SettingsEntry("Which way full screen faces", "Sideways, turns with phone, or upright, when Taco mode is off.", "screen", "screen-mode"),
    SettingsEntry("Turn the phone sideways for full screen", "Switches to full screen whenever you turn your phone sideways.", "screen", "screen-mode"),
    SettingsEntry("Adjust the Taco Line", "Drag the line to the top edge of your Pocket Taco.", "screen", "taco-line"),
    SettingsEntry("Always use the Taco layout", "Keeps everything above the Taco Line even when no controller is connected.", "screen", "taco-line"),
    SettingsEntry("Size window to fit each console's screen shape", "Sizes the game window to match each console's original shape.", "screen", "game-window"),
    SettingsEntry("Window height", "A custom height for the game window when auto-fit is off.", "screen", "game-window"),
    SettingsEntry("Window position", "Slides the game window between the top of the phone and just above the Taco.", "screen", "game-window"),
    SettingsEntry("Keep other emulators above the Taco", "Stops emulators other than RetroArch from going behind your Pocket Taco.", "screen", "game-window"),
    // Controller & Taco: Buttons & shortcuts
    SettingsEntry("Teach buttons", "Press each button so Taco Launcher knows which is which.", "buttons", "teach-buttons"),
    SettingsEntry("Swap A and B", "Swaps confirm and back in Taco Launcher's menus only. Game controls don't change.", "buttons", "teach-buttons"),
    SettingsEntry("Shortcut buttons", "Button combos that work in any game or app: leave game, emulator menu, Home, Back, screenshot, volume and more.", "buttons", "shortcuts"),
    SettingsEntry("Reset shortcuts to defaults", "Puts all shortcut buttons back to how they started.", "buttons", "shortcuts"),
    // Appearance
    SettingsEntry("Theme", "Black & Gold, Neon Arcade, Video Store, Saturday Comics or Classic: the colours, background and home screen layouts.", "theme", "theme"),
    SettingsEntry("View", "The three views inside the chosen theme. Select cycles them on the home screen.", "home-look", "home-look"),
    SettingsEntry("Icon grid", "How many console icons fit across and down in the Classic icon grid view.", "home-look", "home-look"),
    SettingsEntry("Background", "A built-in colour or your own picture behind Taco Launcher's menus.", "home-look", "home-look"),
    SettingsEntry("Show hidden consoles / Reset the home screen look", "Brings back hidden consoles, or puts the home screen back to how it started.", "home-look", "home-look"),
    SettingsEntry("Console pictures", "Pictures, their order, and the slideshow for each console on the home screen.", "pictures", "pictures"),
    SettingsEntry("Show the bottom bar", "The strip along the bottom that shows what A, B, Select and Start do. Hints, legend, button guide.", "bottom-bar", "bottom-bar"),
    SettingsEntry("What the bar shows", "Automatic, controller buttons, or touch screen.", "bottom-bar", "bottom-bar"),
    SettingsEntry("Tap the bar to press buttons", "Tap B Back on the bar and it works just like pressing B.", "bottom-bar", "bottom-bar"),
    SettingsEntry("Bigger bottom bar", "Bigger text and buttons on the bottom bar.", "bottom-bar", "bottom-bar"),
    SettingsEntry("App icon", "The Taco Launcher icon on your phone's home screen and app list.", "app-icon", "app-icon"),
    // Home & Apps
    SettingsEntry("Starts on", "Which console or screen is picked when Taco Launcher opens.", "startup", "starts-on"),
    SettingsEntry("Open straight into its game list", "Skips the home screen and opens that console's games.", "startup", "starts-on"),
    SettingsEntry("Skip the intro", "Skips the startup animation so Taco Launcher opens faster.", "startup", "startup-more"),
    SettingsEntry("Keep running in the background", "Keeps Taco Launcher where you left it when you switch apps.", "startup", "startup-more"),
    SettingsEntry("Apps drawer", "Categories, favorites, search, grid list or compact view, sorting, icon size and hidden apps for the Apps screen and the no-Taco home dock.", "apps-drawer", "apps-drawer"),
    SettingsEntry("Favorite button", "Which button adds or removes a game from your favorites.", "game-lists", "favorite-button"),
    SettingsEntry("Game names", "Which extra details from the file name show next to game titles.", "game-lists", "game-names"),
    SettingsEntry("Touch controls", "Tap and swipe through Taco Launcher's menus.", "touch", "touch"),
    SettingsEntry("Touch gestures", "Swipe between consoles, hold for a menu, and hold and drag to move consoles.", "touch", "touch"),
    SettingsEntry("Close and Cancel buttons in menus", "Adds on-screen Close and Cancel buttons to Taco Launcher's pop-up menus.", "touch", "touch"),
    // Games & Emulators
    SettingsEntry("Games folder", "The main folder Taco Launcher looks in for your games. Look for new games.", "library", "games-folder"),
    SettingsEntry("Show hidden games again", "Restores any individual games you hid from lists.", "library", "games-folder"),
    SettingsEntry("Systems", "Which emulator runs each console, and a games folder just for one system.", "library", "systems"),
    SettingsEntry("Your own RetroArch changes", "Whether your saved RetroArch controls and settings are used or left out.", "retroarch", "retroarch"),
    SettingsEntry("Let Taco Launcher handle the menu and quitting", "Select + Start opens RetroArch's menu; leaving a game closes RetroArch cleanly.", "retroarch", "retroarch"),
    SettingsEntry("Start button alone also opens the menu", "Opens RetroArch's menu with a single press of Start.", "retroarch", "retroarch"),
    SettingsEntry("Keep RetroArch's menu above the Taco", "Keeps RetroArch's menu inside the game picture, clear of the Taco.", "retroarch", "retroarch"),
    SettingsEntry("Game picture", "A live preview to adjust the game's size and position in RetroArch.", "retroarch", "retroarch"),
    SettingsEntry("Real console screen looks", "Real handheld screens, old TV looks, and pixel-sharp sizing.", "handhelds", "handhelds"),
    SettingsEntry("Full screen (no window frame)", "RetroArch games fill the screen with no pop-up window frame.", "retroarch", "retroarch"),
    SettingsEntry("Picture position", "Puts the RetroArch picture near the top, or stretches it taller.", "retroarch", "retroarch"),
    SettingsEntry("Smooth picture", "Softens sharp pixel edges in RetroArch.", "retroarch", "retroarch"),
    SettingsEntry("Show frames per second", "A live speed counter in the corner while playing in RetroArch.", "retroarch", "retroarch"),
    SettingsEntry("Resume where you left off", "Saves your place when you leave, and picks up there next time.", "retroarch", "retroarch"),
    SettingsEntry("Ask \"Still playing?\" before switching games", "Asks before closing the game you left to start another.", "retroarch", "retroarch"),
    SettingsEntry("Pause the game while the menu is open", "Freezes the game while RetroArch's menu is showing.", "retroarch", "retroarch"),
    SettingsEntry("RetroAchievements", "Turns on RetroAchievements in RetroArch for trophies while you play.", "retroarch", "retroarch"),
    SettingsEntry("Save state and shader hotkeys", "Quick-save, quick-load and flip through picture filters in RetroArch.", "retroarch", "retroarch"),
    SettingsEntry("Reset RetroArch options to defaults", "Puts all Taco Launcher RetroArch overrides back to defaults.", "retroarch", "retroarch"),
    // Scraper & Artwork
    SettingsEntry("Scraper", "Scrape artwork for all your consoles: system icons, box art, title screens and screenshots, with coverage counts.", "scrape-all", "scraper"),
    SettingsEntry("Scrape all consoles", "One run scrapes system icons, then box art, title screens and screenshots for your whole library.", "scrape-all", "scraper"),
    SettingsEntry("Show game artwork", "Shows box art you have scraped or picked in your game lists. Nothing downloads by itself.", "game-art", "game-art"),
    SettingsEntry("Fill grid tiles with box art", "Crops box art to fill square grid tiles edge-to-edge.", "game-art", "game-art"),
    SettingsEntry("Download all box art again (clears saved pictures)", "Clears saved box art so it downloads fresh.", "game-art", "game-art"),
    SettingsEntry("Retry missing artwork", "Forgets pictures that were missing so the next scrape tries them again.", "game-art", "game-art"),
    SettingsEntry("Scrape system icons", "Downloads system icons from the libretro retrosystem pack (each shows the console and controller), only for systems in your library.", "system-art", "system-art"),
    SettingsEntry("Import system art from a folder", "Import system logos or icons, console pictures or controller pictures from an art pack folder you already have.", "system-art", "system-art"),
    SettingsEntry("Replace scraped art / Retry missing", "Refetch art the scraper downloaded, or retry pictures that were missing. Your own picks are never overwritten.", "scrape-all", "scraper"),
    // Sound & Haptics
    SettingsEntry("UI navigation sounds", "Subtle retro clicks and chimes when moving through menus.", "sound", "sound"),
    SettingsEntry("UI sound pack", "Classic Taco, 8-Bit Pulse, Handheld Chime, or Soft Cartridge navigation sounds.", "sound", "sound"),
    SettingsEntry("Tactile haptic feedback", "Gentle vibration ticks when navigating and selecting items.", "sound", "sound"),
    // System
    SettingsEntry("Run the setup again", "Walks you through buttons, the Taco Line, your games folder and the RetroArch check.", "setup", "run-setup"),
    SettingsEntry("My controls & hotkeys", "A quick cheat-sheet of all your current menu and in-game shortcuts.", "setup", "controls-sheet"),
    SettingsEntry("Checklist", "Home app, shortcut buttons, games folder, emulator installed, and permissions.", "setup", "checklist"),
    SettingsEntry("RetroArch and cores", "Test each console to check RetroArch has the core it needs.", "setup", "cores-check"),
    SettingsEntry("Permissions", "What Android allows Taco Launcher to do: nearby devices, appear on top, notifications, and the button helper.", "permissions", "permissions"),
    SettingsEntry("Backup & restore", "Save your settings to a file, or load them back.", "backup", "backup"),
    SettingsEntry("Buy me a taco", "Optional one-time Supporter pack. Everything stays free; supporters get retro UI sound packs and a gold star badge as thanks.", "about", "pro"),
    SettingsEntry("Check for updates", "Check Google Play for a newer version of Taco Launcher.", "about", "about"),
    SettingsEntry("About", "Version, updates, Supporter pack, and credits.", "about", "about"),
)

/** "Category > Page" for a search result. */
fun SettingsEntry.breadcrumb(): String {
    val category = settingsCategoryOf(page)?.let { key ->
        SETTINGS_CATEGORIES.firstOrNull { it.key == key }?.title
    } ?: ""
    val pageTitle = SETTINGS_PAGES[page]?.title ?: ""
    return when {
        pageTitle.isEmpty() || pageTitle == category -> category
        category.isEmpty() -> pageTitle
        else -> "$category > $pageTitle"
    }
}

/**
 * Word match for the Settings search: every word in the query must appear
 * in the entry's title, description or breadcrumb. Blank query, no hits.
 */
fun searchSettings(query: String, entries: List<SettingsEntry> = SETTINGS_ENTRIES): List<SettingsEntry> {
    val words = query.trim().lowercase().split(' ').filter { it.isNotEmpty() }
    if (words.isEmpty()) return emptyList()
    return entries.filter { e ->
        val text = (e.title + " " + e.about + " " + e.breadcrumb()).lowercase()
        words.all { it in text }
    }
}
