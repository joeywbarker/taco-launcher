package com.pockettaco.salsa

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** System icon mapping and folder-import filename matching. */
class SystemArtTest {

    @Test
    fun everySystemExceptSwitch2HasARetrosystemIcon() {
        assertEquals(49, SYSTEMS.size)
        for (system in SYSTEMS) {
            val names = SystemArt.retrosystemNames(system.id)
            if (system.id == "switch2") {
                assertTrue("switch2 has no retrosystem icon yet", names.isEmpty())
            } else {
                assertTrue("${system.id} should map to a retrosystem icon", names.isNotEmpty())
            }
        }
    }

    @Test
    fun retrosystemNamesAreTheVerifiedPackNames() {
        assertEquals(
            "Nintendo - Super Nintendo Entertainment System",
            SystemArt.retrosystemNames("snes").first(),
        )
        assertEquals("Sega - Saturn", SystemArt.retrosystemNames("saturn").first())
        assertEquals("Atari - 2600", SystemArt.retrosystemNames("atari2600").first())
        assertEquals("Sony - PlayStation", SystemArt.retrosystemNames("psx").first())
        assertEquals("Nintendo - Switch", SystemArt.retrosystemNames("switch").first())
        assertEquals("MAME", SystemArt.retrosystemNames("arcade").first())
        assertEquals("Handheld Electronic Game", SystemArt.retrosystemNames("gw").first())
        // Fallback variants are tried after the main name.
        assertTrue(SystemArt.retrosystemNames("snes").size > 1)
    }

    private val shorts = mapOf(
        "snes" to "SNES", "saturn" to "SAT", "gb" to "GB", "gbc" to "GBC",
        "nes" to "NES", "psx" to "PS1", "genesis" to "GEN", "pokemini" to "MINI",
    )

    private fun candidates() = SystemArt.candidates(shorts.keys.toList(), shorts)

    @Test
    fun folderFilesMatchByIdShortFullAndLibretroName() {
        val c = candidates()
        assertEquals("snes", SystemArt.matchSystemFile("snes.png", c))
        assertEquals("snes", SystemArt.matchSystemFile("SNES.PNG", c))
        assertEquals("saturn", SystemArt.matchSystemFile("SAT.jpg", c))
        assertEquals("saturn", SystemArt.matchSystemFile("Sega Saturn.webp", c))
        assertEquals("saturn", SystemArt.matchSystemFile("Sega - Saturn.png", c))
        assertEquals(
            "snes",
            SystemArt.matchSystemFile("Nintendo - Super Nintendo Entertainment System.png", c),
        )
        assertEquals("genesis", SystemArt.matchSystemFile("Mega Drive.png", c))
        assertEquals("psx", SystemArt.matchSystemFile("PlayStation.png", c))
    }

    @Test
    fun folderFilesAllowFillerWordsAtEitherEnd() {
        val c = candidates()
        assertEquals("snes", SystemArt.matchSystemFile("snes-logo.png", c))
        assertEquals("snes", SystemArt.matchSystemFile("logo_snes.png", c))
        assertEquals("saturn", SystemArt.matchSystemFile("saturn console.png", c))
        assertEquals("saturn", SystemArt.matchSystemFile("controller-saturn.jpg", c))
    }

    @Test
    fun folderMatchingIsExactAndNeverGuesses() {
        val c = candidates()
        // Similar names stay separate systems.
        assertEquals("gb", SystemArt.matchSystemFile("gb.png", c))
        assertEquals("gbc", SystemArt.matchSystemFile("gbc.png", c))
        assertEquals("nes", SystemArt.matchSystemFile("nes.png", c))
        // Unknown, empty and ambiguous names match nothing.
        assertNull(SystemArt.matchSystemFile("dreamcast.png", c))
        assertNull(SystemArt.matchSystemFile(".png", c))
        assertNull(SystemArt.matchSystemFile("logo.png", c))
        val ambiguous = mapOf("a" to listOf("Same"), "b" to listOf("Same"))
        assertNull(SystemArt.matchSystemFile("same.png", ambiguous))
    }

    @Test
    fun accentsAndPunctuationNormaliseAway() {
        val c = candidates()
        assertEquals("pokemini", SystemArt.matchSystemFile("Pokémon Mini.png", c))
        assertEquals("saturn", SystemArt.matchSystemFile("sega_saturn.png", c))
        assertEquals("segasaturn", SystemArt.normaliseArtName("Sega - Saturn"))
    }
}
