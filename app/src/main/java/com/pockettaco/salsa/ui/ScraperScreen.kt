package com.pockettaco.salsa.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pockettaco.salsa.ArtCoverage
import com.pockettaco.salsa.ArtSlot
import com.pockettaco.salsa.Artwork
import com.pockettaco.salsa.BoxArt
import com.pockettaco.salsa.Custom
import com.pockettaco.salsa.Game
import com.pockettaco.salsa.MainActivity
import com.pockettaco.salsa.ScrapeReport
import com.pockettaco.salsa.ScrapeStage
import com.pockettaco.salsa.SystemArt
import com.pockettaco.salsa.coverageOf
import com.pockettaco.salsa.loadLibrary
import com.pockettaco.salsa.overallScrapeProgress
import com.pockettaco.salsa.scrapeAllPlan
import com.pockettaco.salsa.scrapeReportLine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The Scraper menu, Batocera style: one place to scrape artwork for every
 * console in the library. "Scrape all consoles" runs system icons, then
 * box art, title screens and screenshots, in that order. Each kind can
 * also be scraped on its own, with coverage counts so what is missing is
 * plain before anything downloads.
 *
 * Same rules as everywhere else: opt-in only, only systems and games in
 * the user's own library, typed slots never substituted, and a picture
 * the user picked themselves is never overwritten. Fetching itself stays
 * in BoxArt and SystemArt; this screen only orchestrates them. Everything
 * is in-layout above the Taco Line, no Toast, no Dialog.
 */
@Composable
fun ScraperSection(activity: MainActivity) {
    val scope = rememberCoroutineScope()
    var games by remember { mutableStateOf<List<Game>?>(null) }
    var systems by remember { mutableStateOf<List<String>>(emptyList()) }
    var coverage by remember { mutableStateOf<Map<ScrapeStage, ArtCoverage>>(emptyMap()) }
    var checking by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }
    var stageLabel by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var reports by remember { mutableStateOf<List<Pair<ScrapeStage, ScrapeReport>>>(emptyList()) }
    var note by remember { mutableStateOf<String?>(null) }
    var replaceScraped by remember { mutableStateOf(false) }
    var retryMissing by remember { mutableStateOf(false) }
    var importSlot by remember { mutableStateOf(ArtSlot.SYSTEM_LOGO) }
    var replaceImport by remember { mutableStateOf(false) }

    suspend fun computeCoverage(
        gameList: List<Game>,
        systemIds: List<String>,
    ): Map<ScrapeStage, ArtCoverage> = withContext(Dispatchers.IO) {
        BoxArt.init(activity)
        ScrapeStage.entries.associateWith { stage ->
            when (stage) {
                ScrapeStage.LOGOS -> coverageOf(
                    systemIds.count { Custom.hasSystemArt(ArtSlot.SYSTEM_LOGO, it) },
                    systemIds.size,
                )
                else -> {
                    val slot = stage.slot!!
                    coverageOf(
                        gameList.count { Artwork.existingGameFile(slot, it) != null },
                        gameList.size,
                    )
                }
            }
        }
    }

    fun refresh() {
        if (checking || busy) return
        checking = true
        scope.launch {
            val loaded = withContext(Dispatchers.IO) { loadLibrary(activity).values.flatten() }
            val ids = loaded.groupBy { it.system.id }
                .filterValues { it.isNotEmpty() }.keys.sorted()
            games = loaded
            systems = ids
            coverage = computeCoverage(loaded, ids)
            checking = false
        }
    }

    LaunchedEffect(Unit) { refresh() }

    fun runStages(stages: List<ScrapeStage>) {
        val gameList = games ?: return
        if (busy || checking) return
        val systemIds = systems
        val replace = replaceScraped
        val retry = retryMissing
        val allPlans = scrapeAllPlan(systemIds.size, gameList.size)
        val plans = allPlans.filter { it.stage in stages }
        busy = true
        reports = emptyList()
        note = null
        progress = 0 to plans.sumOf { it.total }
        job = scope.launch {
            if (retry) {
                val forgotten = withContext(Dispatchers.IO) { Artwork.clearMissMarkers() }
                if (forgotten > 0) note = "Retrying $forgotten pictures that were missing before."
            }
            val done = mutableListOf<Pair<ScrapeStage, ScrapeReport>>()
            for ((index, plan) in plans.withIndex()) {
                stageLabel = plan.stage.label
                val report = when (plan.stage) {
                    ScrapeStage.LOGOS -> SystemArt.scrapeLogos(systemIds, replace) { d, _ ->
                        progress = overallScrapeProgress(plans, index, d)
                    }
                    else -> BoxArt.scrapeLibrary(gameList, setOf(plan.stage.slot!!), replace) { d, _ ->
                        progress = overallScrapeProgress(plans, index, d)
                    }
                }
                done += plan.stage to report
                reports = done.toList()
                if (report.cancelled) break
            }
            withContext(NonCancellable) {
                stageLabel = null
                coverage = computeCoverage(gameList, systemIds)
                busy = false
            }
        }
    }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        val systemIds = systems
        if (uri != null && systemIds.isNotEmpty() && !busy) {
            busy = true
            note = null
            reports = emptyList()
            stageLabel = "Importing from folder"
            progress = null
            val slot = importSlot
            val replace = replaceImport
            job = scope.launch {
                val shorts = systemIds.associateWith { lookFor(it).short }
                val candidates = SystemArt.candidates(systemIds, shorts)
                val r = SystemArt.importFolder(activity, uri, slot, candidates, replace) { d, t ->
                    progress = d to t
                }
                withContext(NonCancellable) {
                    note = (if (r.cancelled) "Import cancelled. " else "Import finished. ") +
                        "Matched ${r.matched}" +
                        (if (r.replaced > 0) " (${r.replaced} replaced)" else "") +
                        ", skipped ${r.skipped}, no match for ${r.unmatched}."
                    stageLabel = null
                    games?.let { coverage = computeCoverage(it, systemIds) }
                    busy = false
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Artwork for every console in your library, scraped only when you ask. " +
                "System icons come from the libretro retrosystem pack (each shows the console " +
                "and controller, not the system's logo wordmark); box art, title screens " +
                "and screenshots from libretro-thumbnails. Pictures you picked yourself are " +
                "never overwritten.",
            color = TextDim, fontSize = 12.sp,
        )

        val gameList = games
        val missingTotal = coverage.values.sumOf { it.missing }
        GameCard(
            "Scrape all consoles",
            when {
                gameList == null -> "Checking your library..."
                busy -> "Scraping now. Cancel below stops it cleanly."
                else -> "${systems.size} systems, ${gameList.size} games. " +
                    "System icons, box art, title screens and screenshots in one run" +
                    if (missingTotal > 0) ", $missingTotal pictures missing." else ", nothing missing."
            },
            SETTINGS_LOOK, tile = "▶", highlight = true, subtitleLines = 2,
        ) { runStages(ScrapeStage.entries) }

        if (busy) {
            val label = stageLabel
            val p = progress
            Text(
                (label ?: "Working") + (p?.let { "  ${it.first} / ${it.second}" } ?: ""),
                color = TextBright, fontWeight = FontWeight.Bold, fontSize = 14.sp,
            )
            if (p != null && p.second > 0) {
                LinearProgressIndicator(
                    progress = { (p.first.toFloat() / p.second).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            OutlinedButton(onClick = { job?.cancel() }) { Text("Cancel") }
        }

        if (reports.isNotEmpty()) {
            val cancelled = reports.any { it.second.cancelled }
            Text(
                if (cancelled) "Scrape cancelled. What finished:" else "Scrape finished:",
                color = Color(0xFF8FD3FF), fontWeight = FontWeight.Bold, fontSize = 13.sp,
            )
            for ((stage, report) in reports) {
                Text(scrapeReportLine(stage.label, report), color = Color(0xFF8FD3FF), fontSize = 13.sp)
            }
        }
        if (note != null) Text(note!!, color = Color(0xFF8FD3FF), fontSize = 13.sp)

        Text("Scrape one kind", color = TextBright, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        for (stage in ScrapeStage.entries) {
            val cov = coverage[stage]
            val extra = if (stage == ScrapeStage.LOGOS && systems.isNotEmpty()) {
                val scrapable = systems.count { SystemArt.supportsLogo(it) }
                if (scrapable < systems.size) " $scrapable of ${systems.size} systems have an icon in the pack." else ""
            } else ""
            GameCard(
                stage.label,
                when {
                    gameList == null -> "Checking your library..."
                    cov == null -> "Counting what you have..."
                    else -> "Have ${cov.summary()}, missing ${cov.missing}. Press to scrape only this.$extra"
                },
                SETTINGS_LOOK, tile = "⤓", subtitleLines = 2,
            ) { runStages(listOf(stage)) }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(enabled = !checking && !busy, onClick = { refresh() }) {
                Text(if (checking) "Checking your library..." else "Check my library")
            }
        }
        if (gameList != null) {
            val supported = gameList.count { BoxArt.supports(it.system.id) }
            Text(
                "${gameList.size} games on ${systems.size} systems. $supported games can be scraped" +
                    if (supported < gameList.size) "; the rest have no libretro-thumbnails collection." else ".",
                color = TextDim, fontSize = 12.sp,
            )
        }

        Text("Scraper options", color = TextBright, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        SettingSwitch(
            "Replace scraped art",
            "Off: art already on the phone is skipped. On: art the scraper itself " +
                "downloaded is fetched fresh. Pictures you picked yourself are kept either way.",
            replaceScraped, Applies.NOW,
        ) { replaceScraped = it }
        SettingSwitch(
            "Retry missing",
            "Off: pictures that were missing are remembered for 30 days and skipped. " +
                "On: forget that and try them again on the next scrape.",
            retryMissing, Applies.NOW,
        ) { retryMissing = it }

        Text("Import system art from a folder", color = TextBright, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(
            "For art packs you already have. Pick a folder and a slot; files are matched to " +
                "systems in your library by name (snes.png, Sega - Saturn.png, logo_snes.jpg all work). " +
                "Controller pictures come from your packs, there is no scrape source for them. " +
                "Scraping a system's icon also adds it as that system's console picture, so the " +
                "home screen fills itself; your own pictures are the second option and take over.",
            color = TextDim, fontSize = 12.sp,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (slot in listOf(ArtSlot.SYSTEM_LOGO, ArtSlot.CONSOLE, ArtSlot.CONTROLLER)) {
                val chosen = importSlot == slot
                OutlinedButton(enabled = !busy, onClick = { importSlot = slot }) {
                    Text((if (chosen) "✓ " else "") + when (slot) {
                        ArtSlot.SYSTEM_LOGO -> "Logos / icons"
                        ArtSlot.CONSOLE -> "Consoles"
                        else -> "Controllers"
                    })
                }
            }
        }
        Text(
            "The Logos / icons choice fills the system icon slot, the small picture themes show " +
                "for a system, whether the file is a logo wordmark or an icon.",
            color = TextDim, fontSize = 12.sp,
        )
        SettingSwitch(
            "Replace existing art on import",
            "Off: systems that already have art in this slot are skipped. On: imported files " +
                "replace what is there, including pictures you picked, so only turn this on when " +
                "you mean it. Console imports only ever replace an earlier imported picture.",
            replaceImport, Applies.NOW,
        ) { replaceImport = it }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = 4.dp),
        ) {
            OutlinedButton(enabled = !busy && systems.isNotEmpty(), onClick = {
                runCatching { folderPicker.launchFolderPicker() }
                    .onFailure { note = "Couldn't open the folder browser." }
            }) {
                Text(if (systems.isEmpty()) "Check your library first" else "Pick a folder to import")
            }
            if (busy) OutlinedButton(onClick = { job?.cancel() }) { Text("Cancel") }
        }
    }
}
