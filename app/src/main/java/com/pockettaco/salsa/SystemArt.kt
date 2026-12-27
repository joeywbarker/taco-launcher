package com.pockettaco.salsa

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.text.Normalizer

/** Plain counts at the end of a folder import, shown to the user as they are. */
data class ImportReport(
    val matched: Int = 0,
    val unmatched: Int = 0,
    val skipped: Int = 0,
    val replaced: Int = 0,
    val cancelled: Boolean = false,
)

/**
 * System artwork: icons scraped from the libretro retrosystem icon pack, and
 * system logos or icons, console pictures or controller pictures imported
 * from a folder the user picks
 * (for art packs they already have).
 *
 * Same rules as game art: opt-in only, only systems in the user's own
 * library, and a picture the user picked themselves is never overwritten
 * by a scrape. A scrape fills the system icon slot and, from the same
 * picture, the imported console picture slot, so the home carousel is
 * filled automatically; adding your own pictures stays the second option
 * and takes over as soon as any exist. Scraped and imported pictures
 * carry a provenance marker (see [Artwork.markScrapedSystemArt]) so "replace
 * scraped art" can tell them apart from the user's own picks.
 */
object SystemArt {
    private const val RETROSYSTEM_BASE =
        "https://raw.githubusercontent.com/libretro/retroarch-assets/master/xmb/retrosystem/png/"

    /**
     * Retrosystem icon names per system, tried in order. The libretro
     * collection names in [BoxArt.COLLECTION] are also the retrosystem file
     * names (verified against the pack), so most systems reuse those. Switch
     * has an icon but no thumbnails collection. Switch 2 has no icon in the
     * pack yet, so it stays unsupported and shows the plain text tile.
     */
    private val VARIANTS = mapOf(
        "switch" to listOf("Nintendo - Switch"),
        "snes" to listOf(
            "Nintendo - Super Nintendo Entertainment System",
            "Nintendo - Super Nintendo Entertainment System (U)",
        ),
        "genesis" to listOf("Sega - Mega Drive - Genesis", "Sega - Mega Drive - Genesis (E)"),
        "saturn" to listOf("Sega - Saturn", "Sega - Saturn (U)"),
        "pce" to listOf(
            "NEC - PC Engine - TurboGrafx 16",
            "NEC - PC Engine - TurboGrafx 16 (U)",
        ),
        "arcade" to listOf("MAME", "FBNeo - Arcade Games"),
    )

    /** Extra names a folder of art might use for a system, for matching. */
    internal val ALIASES = mapOf(
        "psx" to listOf("PSX", "PlayStation 1", "PSOne"),
        "gc" to listOf("NGC", "Nintendo GameCube"),
        "genesis" to listOf("Mega Drive", "Sega Genesis", "Genesis"),
        "segacd" to listOf("Mega CD", "Sega CD"),
        "sms" to listOf("Master System", "Sega Master System"),
        "pce" to listOf("TurboGrafx 16", "TurboGrafx-16", "PC Engine"),
        "pcecd" to listOf("TurboGrafx-CD", "PC Engine CD"),
        "ngp" to listOf("Neo Geo Pocket", "Neo Geo Pocket Color", "NGPC"),
        "arcade" to listOf("MAME", "FBNeo", "Arcade Games"),
        "gw" to listOf("Game and Watch", "Game & Watch", "Handheld Electronic Game"),
        "pokemini" to listOf("Pokemon Mini", "Pokémon Mini"),
        "switch" to listOf("NSW", "Nintendo Switch"),
        "switch2" to listOf("NS2", "Nintendo Switch 2"),
        "nds" to listOf("DS", "Nintendo DS"),
        "saturn" to listOf("Sega Saturn", "SS"),
        "dreamcast" to listOf("DC", "Sega Dreamcast"),
        "colecovision" to listOf("CV", "Coleco ColecoVision"),
        "atari2600" to listOf("2600", "Atari VCS"),
        "x360" to listOf("360", "Xbox 360"),
        "wiiu" to listOf("Wii U", "WiiU"),
        "vita" to listOf("PS Vita", "PlayStation Vita"),
        "3do" to listOf("3DO", "Panasonic 3DO"),
        "neogeo" to listOf("Neo Geo", "NeoGeo", "SNK Neo Geo"),
        "fds" to listOf("Famicom Disk System", "FDS"),
        "virtualboy" to listOf("Virtual Boy", "VB"),
        "lynx" to listOf("LNX", "Atari Lynx"),
        "jaguar" to listOf("JAG", "Atari Jaguar"),
        "intellivision" to listOf("INTV", "Mattel Intellivision"),
        "c64" to listOf("Commodore 64", "C64"),
        "msx" to listOf("Microsoft MSX", "MSX"),
        "sg1000" to listOf("SG-1000", "Sega SG-1000"),
        "sega32x" to listOf("32X", "Sega 32X"),
        "gg" to listOf("Game Gear", "Sega Game Gear"),
        "ws" to listOf("WonderSwan", "Bandai WonderSwan"),
        "wsc" to listOf("WonderSwan Color", "Bandai WonderSwan Color"),
    )

    /** Retrosystem icon names to try for a system, best first. Empty means no icon in the pack. */
    fun retrosystemNames(systemId: String): List<String> =
        VARIANTS[systemId] ?: BoxArt.COLLECTION[systemId]?.let { listOf(it) } ?: emptyList()

    fun supportsLogo(systemId: String) = retrosystemNames(systemId).isNotEmpty()

    /**
     * Scrapes system icons for exactly the systems given (the user's own
     * library). Existing art is skipped, unless [replaceScraped] is on and
     * the existing picture is itself scraped or imported. A picture the user
     * picked is never overwritten. Cancelling stops between systems.
     */
    suspend fun scrapeLogos(
        systemIds: List<String>,
        replaceScraped: Boolean,
        onProgress: (done: Int, total: Int) -> Unit,
    ): ScrapeReport = withContext(Dispatchers.IO) {
        var report = ScrapeReport()
        withContext(Dispatchers.Main) { onProgress(0, systemIds.size) }
        try {
            for ((index, id) in systemIds.withIndex()) {
                currentCoroutineContext().ensureActive()
                report += fetchLogo(id, replaceScraped)
                withContext(Dispatchers.Main) { onProgress(index + 1, systemIds.size) }
            }
        } catch (_: CancellationException) {
            report = report.copy(cancelled = true)
        }
        report
    }

    private suspend fun fetchLogo(systemId: String, replaceScraped: Boolean): ScrapeOutcome {
        val names = retrosystemNames(systemId)
        if (names.isEmpty()) return ScrapeOutcome.UNSUPPORTED
        // Two things to fill, decided independently: the system icon slot, and an
        // automatic console picture (the imported slot, the same picture) so the home
        // carousel has something to show without the user adding pictures by hand.
        // A system icon the user picked is never replaced, and a console picture is
        // never added once the user has console pictures of their own.
        val needIcon = !Artwork.hasSystemArt(ArtSlot.SYSTEM_LOGO, systemId) ||
            (replaceScraped && Artwork.isScrapedSystemArt(ArtSlot.SYSTEM_LOGO, systemId))
        val consoleDest = Custom.importedConsoleFile(systemId)
        val haveImported = consoleDest.exists()
        val haveOwn = Custom.ownPictureCount(systemId) > if (haveImported) 1 else 0
        val needConsole = !haveOwn && (!haveImported || replaceScraped)
        if (!needIcon && !needConsole) return ScrapeOutcome.SKIPPED
        for (name in names) {
            val url = RETROSYSTEM_BASE + BoxArt.encodePathSegment("$name.png")
            val bytes = get(url) ?: continue
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: continue
            if (needIcon) {
                saveSystemBitmap(ArtSlot.SYSTEM_LOGO, systemId, bmp)
                Artwork.markScrapedSystemArt(ArtSlot.SYSTEM_LOGO, systemId, "libretro retrosystem")
            }
            if (needConsole) saveConsoleBitmap(systemId, bmp)
            withContext(Dispatchers.Main) { Artwork.changed(); Custom.changed() }
            return ScrapeOutcome.FOUND
        }
        return ScrapeOutcome.MISSING
    }

    /**
     * Saves a scraped picture into the imported console picture slot, the
     * automatic slot a folder import also uses. It sits alongside the user's
     * own console pictures, never among them, so removing it or adding their
     * own works exactly as with an import.
     */
    private fun saveConsoleBitmap(systemId: String, source: Bitmap) {
        val trimmed = trimSeeThroughEdges(source)
        val scale = minOf(1f, 1024f / maxOf(trimmed.width, trimmed.height))
        val small = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                trimmed,
                maxOf(1, (trimmed.width * scale).toInt()),
                maxOf(1, (trimmed.height * scale).toInt()),
                true,
            )
        } else trimmed
        val out = Custom.importedConsoleFile(systemId)
        out.parentFile?.mkdirs()
        out.outputStream().use { small.compress(Bitmap.CompressFormat.PNG, 100, it) }
        Artwork.forget(out)
    }

    /** Trims see-through borders, caps the size, and saves as PNG so transparency survives. */
    private fun saveSystemBitmap(slot: ArtSlot, systemId: String, source: Bitmap) {
        val trimmed = trimSeeThroughEdges(source)
        val scale = minOf(1f, 512f / maxOf(trimmed.width, trimmed.height))
        val small = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                trimmed,
                maxOf(1, (trimmed.width * scale).toInt()),
                maxOf(1, (trimmed.height * scale).toInt()),
                true,
            )
        } else trimmed
        val out = Artwork.systemFile(slot, systemId)
        out.parentFile?.mkdirs()
        out.outputStream().use { small.compress(Bitmap.CompressFormat.PNG, 100, it) }
        Artwork.forget(out)
    }

    // ---- Folder import -------------------------------------------------------

    /**
     * A name reduced for matching art files to systems: accents, case,
     * punctuation and spacing all normalised away, so "Sega - Saturn.png",
     * "sega_saturn" and "SEGASATURN" are the same name.
     */
    internal fun normaliseArtName(s: String): String {
        val noAccent = Normalizer.normalize(s, Normalizer.Form.NFD)
            .replace(Regex("""\p{Mn}+"""), "")
        return noAccent.lowercase().replace(Regex("""[^a-z0-9]+"""), "")
    }

    private val FILLER_WORDS = setOf(
        "logo", "icon", "console", "controller", "pad", "art", "artwork",
        "system", "image", "picture", "photo", "hardware", "boxart",
    )

    /**
     * Which system an art file belongs to, by file name. [candidates] maps a
     * system id to every name it answers to (id, short name, full name,
     * libretro name, aliases). Matching is exact after normalising, with
     * filler words like "logo" or "console" allowed at either end, so
     * "snes-logo.png" and "logo_snes.png" both match. A name that matches
     * more than one system matches none, rather than guessing wrong.
     */
    internal fun matchSystemFile(
        fileName: String,
        candidates: Map<String, List<String>>,
    ): String? {
        val base = fileName.substringBeforeLast('.')
        val words = Normalizer.normalize(base, Normalizer.Form.NFD)
            .replace(Regex("""\p{Mn}+"""), "")
            .lowercase().split(Regex("""[^a-z0-9]+""")).filter { it.isNotBlank() }
        if (words.isEmpty()) return null
        val forms = linkedSetOf(normaliseArtName(base))
        var trimmed = words
        while (trimmed.size > 1 && trimmed.first() in FILLER_WORDS) trimmed = trimmed.drop(1)
        while (trimmed.size > 1 && trimmed.last() in FILLER_WORDS) trimmed = trimmed.dropLast(1)
        forms += trimmed.joinToString("")
        val hits = candidates.filterValues { names ->
            names.any { normaliseArtName(it) in forms }
        }.keys
        return hits.singleOrNull()
    }

    /** Every name each system answers to, for folder matching. [shorts] is id to short name. */
    fun candidates(systemIds: List<String>, shorts: Map<String, String>): Map<String, List<String>> =
        systemIds.associateWith { id ->
            val system = SYSTEMS.firstOrNull { it.id == id }
            buildList {
                add(id)
                shorts[id]?.let { add(it) }
                system?.name?.let { name ->
                    add(name)
                    name.split('/').forEach { add(it.trim()) }
                }
                BoxArt.COLLECTION[id]?.let { add(it) }
                addAll(retrosystemNames(id))
                addAll(ALIASES[id].orEmpty())
            }
        }

    /**
     * Imports art from a folder the user picked into one slot, for the
     * systems in [candidates] only (their own library). Files are matched by
     * name, png, jpg and webp, looking a few folders deep so packs organised
     * by system still work. Existing art is skipped unless [replace] is on,
     * which the user must choose explicitly; even then a console import only
     * ever replaces the earlier imported picture, never the user's own.
     * Cancelling stops between files.
     */
    suspend fun importFolder(
        context: Context,
        treeUri: Uri,
        slot: ArtSlot,
        candidates: Map<String, List<String>>,
        replace: Boolean,
        onProgress: (done: Int, total: Int) -> Unit,
    ): ImportReport = withContext(Dispatchers.IO) {
        if (!Artwork.ready) Artwork.init(context)
        val root = DocumentFile.fromTreeUri(context, treeUri)
            ?: return@withContext ImportReport()
        val files = mutableListOf<Pair<DocumentFile, String?>>()
        fun walk(dir: DocumentFile, depth: Int) {
            if (depth > 3) return
            for (child in runCatching { dir.listFiles() }.getOrDefault(emptyArray())) {
                when {
                    child.isDirectory -> walk(child, depth + 1)
                    child.isFile -> {
                        val name = child.name ?: continue
                        val ext = name.substringAfterLast('.', "").lowercase()
                        if (ext in setOf("png", "jpg", "jpeg", "webp")) {
                            files += child to dir.name
                        }
                    }
                }
            }
        }
        walk(root, 0)
        var matched = 0; var unmatched = 0; var skipped = 0; var replaced = 0
        var cancelled = false
        withContext(Dispatchers.Main) { onProgress(0, files.size) }
        try {
            for ((index, pair) in files.withIndex()) {
                currentCoroutineContext().ensureActive()
                val (file, parentName) = pair
                val name = file.name.orEmpty()
                val id = matchSystemFile(name, candidates)
                    ?: parentName?.let { matchSystemFile(it, candidates) }
                if (id == null) {
                    unmatched++
                } else {
                    when (importOne(context, file.uri, slot, id, replace)) {
                        ImportOutcome.IMPORTED -> matched++
                        ImportOutcome.REPLACED -> { matched++; replaced++ }
                        ImportOutcome.SKIPPED -> skipped++
                        ImportOutcome.FAILED -> unmatched++
                    }
                }
                withContext(Dispatchers.Main) { onProgress(index + 1, files.size) }
            }
        } catch (_: CancellationException) {
            cancelled = true
        }
        withContext(Dispatchers.Main) { Artwork.changed(); Custom.changed() }
        ImportReport(matched, unmatched, skipped, replaced, cancelled)
    }

    private enum class ImportOutcome { IMPORTED, REPLACED, SKIPPED, FAILED }

    private fun importOne(
        context: Context,
        uri: Uri,
        slot: ArtSlot,
        systemId: String,
        replace: Boolean,
    ): ImportOutcome {
        if (slot == ArtSlot.CONSOLE) {
            val dest = Custom.importedConsoleFile(systemId)
            val haveImported = dest.exists()
            val haveOwn = Custom.ownPictureCount(systemId) > if (haveImported) 1 else 0
            if ((haveImported || haveOwn) && !replace) return ImportOutcome.SKIPPED
            val err = savePicture(context, uri, dest, maxSide = 1024, square = false, forcePng = true)
            if (err != null) { if (!haveImported) dest.delete(); return ImportOutcome.FAILED }
            return if (haveImported) ImportOutcome.REPLACED else ImportOutcome.IMPORTED
        }
        val dest = Artwork.systemFile(slot, systemId)
        val exists = dest.exists()
        if (exists && !replace) return ImportOutcome.SKIPPED
        val err = savePicture(context, uri, dest, maxSide = 1024, square = false, forcePng = true)
        if (err != null) return ImportOutcome.FAILED
        Artwork.forget(dest)
        Artwork.markScrapedSystemArt(slot, systemId, "folder import")
        return if (exists) ImportOutcome.REPLACED else ImportOutcome.IMPORTED
    }

    private fun get(url: String): ByteArray? {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 8000; c.readTimeout = 20000
        c.setRequestProperty("User-Agent", "TacoLauncher")
        return try {
            if (c.responseCode == 200) c.inputStream.use { it.readBytes() } else null
        } finally { c.disconnect() }
    }
}
