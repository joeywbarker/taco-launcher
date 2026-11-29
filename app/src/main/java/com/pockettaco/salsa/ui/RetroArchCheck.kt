package com.pockettaco.salsa.ui

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pockettaco.salsa.*

private fun isRetroArchPkg(e: Emulator) = e.pkg.startsWith("com.retroarch") || "retroarch" in e.name.lowercase()

/** The name RetroArch's Core Downloader shows in brackets, e.g. "mGBA". */
fun coreDisplayName(system: String, core: String): String =
    CORE_OPTIONS[system]?.firstOrNull { it.first == core }?.second ?: core

/**
 * Whether a RetroArch core has played a game on this phone. Android doesn't let one app look inside
 * another app's private files, so Taco Launcher can't see RetroArch's cores; a test game tells us.
 * Kept per RetroArch app, since reinstalling RetroArch loses its cores.
 */
private fun coreKey(pkg: String, core: String) = "coreWorks_${pkg}_$core"
fun coreKnownWorking(context: Context, pkg: String, core: String) =
    context.getSharedPreferences("taco", Context.MODE_PRIVATE).getBoolean(coreKey(pkg, core), false)
private fun setCoreWorking(context: Context, pkg: String, core: String, works: Boolean) =
    context.getSharedPreferences("taco", Context.MODE_PRIVATE).edit().putBoolean(coreKey(pkg, core), works).apply()

/**
 * RetroArch and cores check: is RetroArch installed, and for each system that has games, which
 * core it uses and whether it has played a game yet. A Test button starts a game; when you come
 * back, it asks whether it played, and shows the exact steps to download the core if not.
 */
@Composable
fun RetroArchCheckSection(activity: MainActivity, library: Library, first: FocusRequester? = null) {
    var tick by remember { mutableIntStateOf(0) }
    // Re-check every couple of seconds, so installing RetroArch ticks it off by itself.
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(2000); tick++ } }
    val installed = remember(tick) { installedEmulators(activity) }
    val retroArch = installed.firstOrNull { isRetroArchPkg(it) }
    // The system being tested, waiting for "did it play?".
    var testing by remember { mutableStateOf<GameSystem?>(null) }
    // Systems that didn't play: show the download steps.
    var failed by remember { mutableStateOf(setOf<String>()) }
    var firstUsed = false
    fun focusFirst(): FocusRequester? = if (!firstUsed && first != null) { firstUsed = true; first } else null

    if (retroArch == null) {
        GameCard("⚠ RetroArch isn't installed: Get RetroArch (free)",
            "RetroArch is the free app that plays GB, GBC, GBA, NES, SNES, Genesis and almost every other system here. " +
                "Taco Launcher's screen looks and hotkeys are made for it. This ticks off by itself once it's installed.",
            SETTINGS_LOOK, tile = "!", focusRequester = focusFirst()) { openStorePage(activity, "com.retroarch") }
    } else {
        Text("✓ ${retroArch.name} is installed", color = Color.White, modifier = Modifier.padding(horizontal = 16.dp))
    }

    val systems = library.filter { it.value.isNotEmpty() }.entries.sortedByDescending { it.value.size }
    if (systems.isEmpty()) {
        Text("No games found yet, so there's nothing to test. Pick your games folder first and this fills in.",
            color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 16.dp))
        return
    }

    val pending = testing
    if (pending != null) {
        val game = library[pending]?.firstOrNull()
        val emu = currentEmulator(activity, pending, installed)
        val core = coreFor(activity, pending.id)
        Text("Did \"${game?.label ?: pending.name}\" start and play?", color = Color(0xFFFFD25A), fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp))
        GameCard("Yes, it played", "${pending.name} is ready", SETTINGS_LOOK, tile = "✓", focusRequester = focusFirst()) {
            if (emu != null) setCoreWorking(activity, emu.pkg, core, true)
            failed = failed - pending.id; testing = null
        }
        GameCard("No, it didn't play", "Shows how to fix it", SETTINGS_LOOK, tile = "✗") {
            if (emu != null) setCoreWorking(activity, emu.pkg, core, false)
            failed = failed + pending.id; testing = null
        }
        return
    }

    systems.forEach { (sys, games) ->
        val emu = currentEmulator(activity, sys, installed)
        if (emu == null) GameCard("⚠ Nothing can play ${sys.name} yet: Get RetroArch",
                "${games.size} ${sys.name} game${if (games.size == 1) "" else "s"} found, but no installed app plays them.",
                SETTINGS_LOOK, tile = "!", focusRequester = focusFirst()) { openStorePage(activity, "com.retroarch") }
        else if (!isRetroArchPkg(emu)) Column(Modifier.padding(horizontal = 16.dp)) {
                Text("✓ ${sys.name}: plays in ${emu.name}", color = Color.White)
                Text("No RetroArch core needed.", color = Color(0xFFAAAAAA), style = MaterialTheme.typography.bodySmall)
            }
        else {
                val core = coreFor(activity, sys.id)
                val coreName = coreDisplayName(sys.id, core)
                val works = remember(tick, emu.pkg, core) { coreKnownWorking(activity, emu.pkg, core) }
                if (works && sys.id !in failed) Column(Modifier.padding(horizontal = 16.dp)) {
                    Text("✓ ${sys.name}: the $coreName core works", color = Color.White)
                } else {
                    if (sys.id in failed) Text(
                        "RetroArch is probably missing the $coreName core for ${sys.name}. To get it: open RetroArch, then " +
                            "Main Menu → Online Updater → Core Downloader, and pick the one that ends in ($coreName). " +
                            "Then come back and test again.",
                        color = Color(0xFFFFD25A), style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 16.dp))
                    GameCard("Test ${sys.name} (uses the $coreName core)",
                        "Starts \"${games.first().label}\". When it's playing (or not), press Home to come back here.",
                        SETTINGS_LOOK, tile = "▶", focusRequester = focusFirst()) {
                        testing = sys
                        playGameNow(activity, games.first())
                    }
                    if (sys.id in failed) GameCard("Open RetroArch", "To download the $coreName core", SETTINGS_LOOK, tile = "⤴") {
                        openAppFitted(activity, emu.pkg)
                    }
                }
        }
    }
}
