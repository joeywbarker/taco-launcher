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
 * Games & Emulators pages: the games folder, per-system emulators and
 * the RetroArch options. Split out of SettingsScreen.kt in the settings
 * overhaul; behaviour and prefs keys are unchanged.
 */

/** The main games folder, its rescan button, and unhiding games. */
@Composable
fun LibraryFolderSection(activity: MainActivity, onPickFolder: () -> Unit, onRescan: () -> Unit) {
Text("Games folder", color = Color.White)
Text("The main folder Taco Launcher looks in for your games. Now: " +
    com.pockettaco.salsa.folderLabel(activity.settings.romFolder),
    color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Button(onClick = onPickFolder) { Text("Choose games folder") }
    OutlinedButton(onClick = onRescan) { Text("Look for new games") }
}
var hiddenCount by remember { mutableIntStateOf(activity.settings.hiddenGames.size) }
if (hiddenCount > 0) {
    OutlinedButton(onClick = {
        activity.settings.unhideAllGames()
        hiddenCount = 0
    }) { Text("Show $hiddenCount hidden game(s) again") }
}
SettingsDivider()
}

/**
 * One row per system: which emulator it opens with (change to any installed app)
 * and an optional extra folder just for that system.
 */
@Composable
fun SystemsSection(activity: MainActivity, onRescan: () -> Unit) {
    val installed = remember { com.pockettaco.salsa.installedEmulators(activity) }
    var version by remember { mutableIntStateOf(0) }   // bump to redraw after a change
    var openFor by remember { mutableStateOf<String?>(null) }  // system whose app list is open
    var showAllApps by remember { mutableStateOf(false) }
    var folderFor by remember { mutableStateOf<String?>(null) }
    val cachedApps by com.pockettaco.salsa.AppCache.apps
    LaunchedEffect(showAllApps) {
        if (showAllApps) {
            com.pockettaco.salsa.AppCache.warmUp(activity)
            com.pockettaco.salsa.AppCache.refreshInBackground(activity)
        }
    }
    val allApps = if (showAllApps) cachedApps.orEmpty() else emptyList()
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

    Text("Systems", color = Color.White)
    Text("Which emulator runs each console. You can also give a system its own games folder; it then uses only " +
        "that folder instead of the main one.", color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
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

/**
 * Everything about how RetroArch games look and behave. Taco Launcher applies these itself each
 * time it starts a game (through its own RetroArch settings file), so nothing needs changing
 * inside RetroArch, and your own RetroArch settings are never overwritten.
 */
@Composable
fun RetroArchGamesSection(activity: MainActivity, onAdjustPicture: () -> Unit, onOpenLooks: () -> Unit) {
    val st = activity.settings
    var full by remember { mutableStateOf(st.retroArchFullScreen) }
    var picture by remember { mutableStateOf(st.raPictureDefault) }
    var commands by remember { mutableStateOf(st.raCommands) }
    var startMenu by remember { mutableStateOf(st.raStartOpensMenu) }
    var ask by remember { mutableStateOf(st.raAskBeforeSwitch) }
    var extras by remember { mutableStateOf(st.raExtras) }
    var menuAbove by remember { mutableStateOf(st.raMenuAboveTaco) }
    Text("Taco Launcher works with any emulator. RetroArch gets these extra options because Taco Launcher can set " +
        "it up for you each time it starts a game. Nothing changes when you open RetroArch by itself.",
        color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)

    // Shown first, so you see straight away whether your own RetroArch setup or Taco Launcher's wins.
    SettingsGroup("Your own RetroArch setup") {
    SettingChoice("Your own RetroArch changes",
        "Controls whether Taco Launcher uses the controls and settings you saved inside RetroArch, or leaves them out.",
        listOf(
            Triple("remaps", "Controls",
                "Your saved controls are used. Saved settings (overrides) are skipped, because EmuDeck's add borders " +
                    "and stretch the picture behind the Taco. Handheld games with the real console look always keep " +
                    "what you save. Core options and saved shaders are always used."),
            Triple("all", "Everything",
                "Everything you saved in RetroArch is used, including EmuDeck's. Careful: it can add borders, stretch " +
                    "the picture behind the Taco, or change the hotkeys."),
            Triple("none", "Nothing",
                "Every game starts with only Taco Launcher's settings and your normal RetroArch setup. Your saved " +
                    "files are ignored, not deleted."),
        ), extras, Applies.NEXT_GAME) { extras = it; st.raExtras = it }

    }
    SettingsGroup("Menu and quitting") {
    SettingSwitch("Let Taco Launcher handle the menu and quitting",
        "Select + Start opens RetroArch's menu, and leaving a game closes RetroArch fully so the next game starts " +
            "cleanly. Needs shortcut buttons turned on. Turn off only if you set up RetroArch's buttons yourself.",
        commands, Applies.NEXT_GAME) { commands = it; st.raCommands = it }
    if (commands) SettingSwitch("Start button alone also opens the menu",
        "Opens RetroArch's menu with a single press of Start, instead of only Select + Start.",
        startMenu, Applies.NEXT_GAME) { startMenu = it; st.raStartOpensMenu = it }
    SettingSwitch("Keep RetroArch's menu above the Taco",
        "Shows RetroArch's menu in a simple style inside the game picture, so the Taco never hides any of it.",
        menuAbove, Applies.NEXT_GAME) { menuAbove = it; st.raMenuAboveTaco = it }

    }
    SettingsGroup("Picture") {
    GameCard("Game picture", "Opens a live preview to adjust the game's size and position in RetroArch.",
        SETTINGS_LOOK, tile = "🖼", subtitleLines = 2) { onAdjustPicture() }
    GameCard("Real console screen looks", "Real handheld screens at true size, old TV looks for home consoles, " +
        "and pixel-sharp sizing for RetroArch games.", SETTINGS_LOOK, tile = "🕹", subtitleLines = 2) { onOpenLooks() }
    SettingSwitch("Full screen (no window frame)",
        "Games fill the screen with no pop-up window frame, and the picture stays above the Taco. Off: games open " +
            "in a pop-up window and the picture options below don't apply.",
        full, Applies.NEXT_GAME) { full = it; st.retroArchFullScreen = it }
    if (full) {
        val sample = remember { com.pockettaco.salsa.SYSTEMS.first { it.id == "snes" } }
        SettingChoice("Picture position",
            "Places the RetroArch game picture near the top, or stretches it taller. To change one game, hold A on it → Screen layout.",
            listOf(
                Triple("auto", "Auto", "Keeps the game's shape, in the game window set under Pocket Taco & Screen Layout."),
                Triple("top", "Top", "Keeps the game's shape, starting at the very top of the screen."),
                Triple("tall", "Tall", "Fills from the top of the screen down to the Taco Line. Best for upright arcade games like 1941."),
            ), picture, Applies.NEXT_GAME,
            preview = { LayoutPreview(activity, sample, com.pockettaco.salsa.RetroArchPlacement.Layout.of(it)) },
        ) { picture = it; st.raPictureDefault = it }
        RaChoice(activity, "smooth", "Smooth picture",
            "Softens sharp pixel edges in RetroArch. Off keeps crisp, blocky pixels.")
        RaChoice(activity, "fps", "Show frames per second",
            "Shows a live speed counter in the corner while playing in RetroArch.")
    }

    }
    SettingsGroup("Playing and saving") {
    RaChoice(activity, "resume", "Resume where you left off",
        "Automatically saves your place when you leave a game, and picks up there the next time you start it.")
    SettingSwitch("Ask \"Still playing?\" before switching games",
        "Only one RetroArch game runs at a time. Asks before closing the game you left to start a different one, " +
            "and whether to keep your place in it. Using the Exit game shortcut never asks.",
        ask, Applies.NOW) { ask = it; st.raAskBeforeSwitch = it }
    RaChoice(activity, "pauseMenu", "Pause the game while the menu is open",
        "Freezes the game whenever RetroArch's menu is showing.")
    var cheevos by remember { mutableStateOf(st.raAchievements) }
    SettingSwitch("RetroAchievements",
        "Turns on RetroAchievements in RetroArch so games track trophies (sign in once inside RetroArch → Settings → Achievements).",
        cheevos, Applies.NEXT_GAME) { cheevos = it; st.raAchievements = it }
    SaveStateSettings(activity)
    SettingsDivider()
    var confirmRaReset by remember { mutableStateOf(false) }
    if (!confirmRaReset) {
        TextButton(onClick = { confirmRaReset = true }) { Text("Reset RetroArch options to defaults") }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                st.resetRetroArchDefaults()
                full = st.retroArchFullScreen
                picture = st.raPictureDefault
                commands = st.raCommands
                startMenu = st.raStartOpensMenu
                ask = st.raAskBeforeSwitch
                extras = st.raExtras
                menuAbove = st.raMenuAboveTaco
                cheevos = st.raAchievements
                confirmRaReset = false
                android.widget.Toast.makeText(activity, "RetroArch options reset to defaults.", android.widget.Toast.LENGTH_SHORT).show()
            }) { Text("Yes, reset RetroArch options") }
            TextButton(onClick = { confirmRaReset = false }) { Text("Cancel") }
        }
    }
    }
}

/** A three-way RetroArch option: leave it to RetroArch, or force on or off. */
@Composable
fun RaChoice(activity: MainActivity, key: String, title: String, about: String) {
    var v by remember { mutableStateOf(activity.settings.raChoice(key)) }
    SettingChoice(title, about,
        listOf(
            Triple(0, "Use RetroArch's", "Whatever RetroArch itself is set to."),
            Triple(1, "On", "Always on for games started from Taco Launcher."),
            Triple(2, "Off", "Always off for games started from Taco Launcher."),
        ), v, Applies.NEXT_GAME) { v = it; activity.settings.setRaChoice(key, it) }
}

/**
 * Save state hotkeys for RetroArch games: on/off, which buttons, and how slots are used.
 * Shown on the RetroArch page.
 */
@Composable
fun SaveStateSettings(activity: MainActivity) {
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
fun HotkeyButtonRow(title: String, about: String, current: TacoButton, onChange: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("$title: ${current.label}", color = Color.White)
            Text(about, color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
        }
        OutlinedButton(onClick = onChange) { Text("Change") }
    }
}

