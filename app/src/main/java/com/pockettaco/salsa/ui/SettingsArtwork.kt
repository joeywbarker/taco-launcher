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
 * Scraper & Artwork pages: game artwork and system artwork sections.
 * The Scraper page itself lives in ScraperScreen.kt. Split out of
 * SettingsScreen.kt in the settings overhaul; behaviour unchanged.
 */

/**
 * Artwork: nothing ships with the app and nothing downloads on its own.
 * Scraping is opt-in here, for the user's own library only, into separate
 * box art, title screen and screenshot slots.
 */
@Composable
fun BoxArtSection(activity: MainActivity) {
    val st = activity.settings
    val scope = rememberCoroutineScope()
    var on by remember { mutableStateOf(st.boxArt) }
    var crop by remember { mutableStateOf(st.boxArtCrop) }
    var wantBox by remember { mutableStateOf(true) }
    var wantTitle by remember { mutableStateOf(false) }
    var wantSnap by remember { mutableStateOf(false) }
    var library by remember { mutableStateOf<List<com.pockettaco.salsa.Game>?>(null) }
    var checking by remember { mutableStateOf(false) }
    var scraping by remember { mutableStateOf(false) }
    var scrapeJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var progress by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var report by remember { mutableStateOf<com.pockettaco.salsa.ScrapeReport?>(null) }
    var note by remember { mutableStateOf<String?>(null) }

    SettingSwitch("Show game artwork",
        "Shows box art you have scraped or picked in your game lists. Nothing downloads by itself: " +
            "artwork only arrives when you scrape below or pick box art for a game.",
        on, Applies.NOW) { on = it; st.boxArt = it }
    if (on) {
        SettingSwitch("Fill grid tiles with box art",
            "Crops box art to fill square Grid view tiles edge-to-edge instead of fitting inside with borders.",
            crop, Applies.NOW) { crop = it; st.boxArtCrop = it }
        Text("Scrape my library", color = TextBright, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text("Downloads from libretro-thumbnails, only for games in your library. Box art, title screens " +
            "and screenshots are separate slots and never stand in for each other.",
            color = TextDim, fontSize = 12.sp)
        SettingSwitch("Box art", "The picture from the game's box", wantBox, Applies.NOW) { wantBox = it }
        SettingSwitch("Title screens", "The picture at the start of the game", wantTitle, Applies.NOW) { wantTitle = it }
        SettingSwitch("Screenshots", "A picture of the game being played", wantSnap, Applies.NOW) { wantSnap = it }
        val slots = buildSet {
            if (wantBox) add(com.pockettaco.salsa.ArtSlot.BOXART)
            if (wantTitle) add(com.pockettaco.salsa.ArtSlot.TITLE)
            if (wantSnap) add(com.pockettaco.salsa.ArtSlot.SNAP)
        }
        val games = library
        if (games == null) {
            OutlinedButton(enabled = !checking, onClick = {
                checking = true
                scope.launch {
                    library = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        loadLibrary(activity).values.flatten()
                    }
                    checking = false
                }
            }) { Text(if (checking) "Checking your library…" else "Check my library") }
        } else {
            val systems = games.map { it.system.id }.distinct()
            val supported = games.count { com.pockettaco.salsa.BoxArt.supports(it.system.id) }
            Text("${games.size} games on ${systems.size} systems. $supported can be scraped" +
                (if (supported < games.size) "; the rest have no libretro-thumbnails collection." else "."),
                color = TextDim, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(enabled = !scraping && slots.isNotEmpty(), onClick = {
                    scraping = true; report = null; note = null; progress = null
                    scrapeJob = scope.launch {
                        report = com.pockettaco.salsa.BoxArt.scrapeLibrary(games, slots) { done, total ->
                            progress = done to total
                        }
                        scraping = false
                    }
                }) {
                    Text(progress?.let { (d, t) -> if (scraping) "Scraping $d / $t…" else "Scrape again" }
                        ?: "Scrape ${games.size * slots.size} pictures")
                }
                if (scraping) OutlinedButton(onClick = { scrapeJob?.cancel() }) { Text("Cancel") }
            }
            if (scraping) progress?.let { (d, t) ->
                if (t > 0) LinearProgressIndicator(
                    progress = { (d.toFloat() / t).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                )
            }
            report?.let { r ->
                Text((if (r.cancelled) "Scrape cancelled. " else "Scrape finished. ") +
                    "Found ${r.found}, missing ${r.missing}, skipped ${r.skipped}" +
                    (if (r.unsupported > 0) ", no collection for ${r.unsupported}" else "") + ".",
                    color = Color(0xFF8FD3FF), fontSize = 13.sp)
            }
            // Per-system slot status for the systems actually in the library.
            Text("Artwork by system", color = TextBright, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            for (id in systems.sorted()) {
                val name = com.pockettaco.salsa.SYSTEMS.firstOrNull { it.id == id }
                    ?.let { com.pockettaco.salsa.systemName(it) } ?: id
                val counts = com.pockettaco.salsa.ArtSlot.scrapable.joinToString(" · ") { slot ->
                    "${slot.label} ${com.pockettaco.salsa.Artwork.countFor(slot, id)}"
                }
                val icon = if (com.pockettaco.salsa.Custom.hasSystemArt(com.pockettaco.salsa.ArtSlot.SYSTEM_LOGO, id)) "icon ✓" else "no icon"
                val pad = if (com.pockettaco.salsa.Custom.hasSystemArt(com.pockettaco.salsa.ArtSlot.CONTROLLER, id)) "controller ✓" else "no controller"
                Text("$name: $counts · $icon · $pad", color = TextDim, fontSize = 12.sp)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(enabled = !scraping, onClick = {
                val n = com.pockettaco.salsa.Artwork.clearMissMarkers()
                note = if (n == 0) "No missing pictures were being remembered."
                    else "Forgot $n missing pictures. Scrape again to retry them."
            }) { Text("Retry missing") }
            OutlinedButton(enabled = !scraping, onClick = {
                com.pockettaco.salsa.BoxArt.clear(); report = null; progress = null
                note = "All scraped game artwork cleared. System icons and pictures you picked are kept."
            }) { Text("Clear all game art") }
        }
        if (note != null) Text(note!!, color = Color(0xFF8FD3FF), fontSize = 13.sp)
    }
}

/**
 * System artwork: icons scraped from the libretro retrosystem icon pack, and
 * system logos or icons, console pictures or controller pictures imported
 * from a folder the user picks. Opt-in only, systems in the user's own library only, and a picture
 * the user picked themselves is never overwritten by a scrape.
 */
@Composable
fun SystemArtSection(activity: MainActivity) {
    val scope = rememberCoroutineScope()
    var systems by remember { mutableStateOf<List<String>?>(null) }
    var checking by remember { mutableStateOf(false) }
    var wantLogos by remember { mutableStateOf(true) }
    var replaceScraped by remember { mutableStateOf(false) }
    var importSlot by remember { mutableStateOf(com.pockettaco.salsa.ArtSlot.SYSTEM_LOGO) }
    var replaceImport by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var progress by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var note by remember { mutableStateOf<String?>(null) }

    Text("Scrape system art", color = TextBright, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    Text("System icons from the libretro retrosystem pack, only for systems in your library. " +
        "Each icon shows that system's console and controller; it is not the system's logo " +
        "wordmark. Pictures you picked yourself are never overwritten.",
        color = TextDim, fontSize = 12.sp)
    SettingSwitch("System icons", "The system icon the themes show for each system", wantLogos, Applies.NOW) { wantLogos = it }
    SettingSwitch("Replace scraped icons", "Off: systems that already have an icon are skipped. " +
        "On: scraped or imported icons are fetched fresh. Your own picks are kept either way.",
        replaceScraped, Applies.NOW) { replaceScraped = it }

    val ids = systems
    if (ids == null) {
        OutlinedButton(enabled = !checking, onClick = {
            checking = true
            scope.launch {
                systems = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    loadLibrary(activity).filterValues { it.isNotEmpty() }.keys.map { it.id }.sorted()
                }
                checking = false
            }
        }) { Text(if (checking) "Checking your library…" else "Check my library") }
    } else {
        val scrapable = ids.count { com.pockettaco.salsa.SystemArt.supportsLogo(it) }
        Text("${ids.size} systems in your library. $scrapable have an icon in the retrosystem pack" +
            (if (scrapable < ids.size) "; the rest keep the plain tile or your own picture." else "."),
            color = TextDim, fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(enabled = !busy && wantLogos, onClick = {
                busy = true; note = null; progress = null
                job = scope.launch {
                    val r = com.pockettaco.salsa.SystemArt.scrapeLogos(ids, replaceScraped) { d, t ->
                        progress = d to t
                    }
                    note = (if (r.cancelled) "Scrape cancelled. " else "System art scrape finished. ") +
                        "Found ${r.found}, missing ${r.missing}, skipped ${r.skipped}" +
                        (if (r.unsupported > 0) ", no icon in the pack for ${r.unsupported}" else "") + "."
                    busy = false
                }
            }) {
                Text(progress?.let { (d, t) -> if (busy) "Scraping $d / $t…" else "Scrape again" }
                    ?: "Scrape $scrapable system icons")
            }
            if (busy) OutlinedButton(onClick = { job?.cancel() }) { Text("Cancel") }
        }
        if (busy) progress?.let { (d, t) ->
            if (t > 0) LinearProgressIndicator(
                progress = { (d.toFloat() / t).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            )
        }
    }

    Text("Import system art from a folder", color = TextBright, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    Text("For art packs you already have. Pick a folder and a slot; files are matched to systems " +
        "in your library by name (snes.png, Sega - Saturn.png, logo_snes.jpg all work). " +
        "Console pictures and controller pictures come from your packs, there is no scrape " +
        "source for them.",
        color = TextDim, fontSize = 12.sp)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (slot in listOf(
            com.pockettaco.salsa.ArtSlot.SYSTEM_LOGO,
            com.pockettaco.salsa.ArtSlot.CONSOLE,
            com.pockettaco.salsa.ArtSlot.CONTROLLER,
        )) {
            val chosen = importSlot == slot
            OutlinedButton(enabled = !busy, onClick = { importSlot = slot }) {
                Text((if (chosen) "✓ " else "") + when (slot) {
                    com.pockettaco.salsa.ArtSlot.SYSTEM_LOGO -> "Logos / icons"
                    com.pockettaco.salsa.ArtSlot.CONSOLE -> "Consoles"
                    else -> "Controllers"
                })
            }
        }
    }
    Text("The Logos / icons choice fills the system icon slot, the small picture themes show " +
        "for a system, whether the file is a logo wordmark or an icon.",
        color = TextDim, fontSize = 12.sp)
    SettingSwitch("Replace existing art", "Off: systems that already have art in this slot are skipped. " +
        "On: imported files replace what is there, including pictures you picked, so only turn " +
        "this on when you mean it. Console imports only ever replace an earlier imported picture.",
        replaceImport, Applies.NOW) { replaceImport = it }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        val current = systems
        if (uri != null && current != null) {
            busy = true; note = null; progress = null
            val slot = importSlot
            val replace = replaceImport
            job = scope.launch {
                val shorts = current.associateWith { lookFor(it).short }
                val candidates = com.pockettaco.salsa.SystemArt.candidates(current, shorts)
                val r = com.pockettaco.salsa.SystemArt.importFolder(
                    activity, uri, slot, candidates, replace,
                ) { d, t -> progress = d to t }
                note = (if (r.cancelled) "Import cancelled. " else "Import finished. ") +
                    "Matched ${r.matched}" +
                    (if (r.replaced > 0) " (${r.replaced} replaced)" else "") +
                    ", skipped ${r.skipped}, no match for ${r.unmatched}."
                busy = false
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(enabled = !busy && ids != null, onClick = {
            runCatching { folderPicker.launchFolderPicker() }
                .onFailure { note = "Couldn't open the folder browser." }
        }) { Text(if (ids == null) "Check your library first" else "Pick a folder to import") }
        if (busy) OutlinedButton(onClick = { job?.cancel() }) { Text("Cancel") }
    }
    if (note != null) Text(note!!, color = Color(0xFF8FD3FF), fontSize = 13.sp)
}

