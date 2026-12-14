package com.pockettaco.salsa

import com.pockettaco.salsa.ui.SETTINGS_CATEGORIES
import com.pockettaco.salsa.ui.SETTINGS_ENTRIES
import com.pockettaco.salsa.ui.SETTINGS_PAGES
import com.pockettaco.salsa.ui.breadcrumb
import com.pockettaco.salsa.ui.searchSettings
import com.pockettaco.salsa.ui.settingsCategoryOf
import com.pockettaco.salsa.ui.settingsParentOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The settings overhaul map: seven short categories, every page reachable
 * from exactly one hub, every search entry landing on a real page, and
 * Back always walking up to a category and then out.
 */
class SettingsNavTest {

    @Test
    fun sevenCategoriesInOrder() {
        assertEquals(
            listOf("appearance", "homeapps", "games", "scraper", "controller", "sound", "system"),
            SETTINGS_CATEGORIES.map { it.key },
        )
    }

    @Test
    fun everyCategoryHasAPageAndEveryPageChainsUpToACategory() {
        for (c in SETTINGS_CATEGORIES) {
            assertTrue("hub page missing for ${c.key}", c.key in SETTINGS_PAGES)
            assertEquals(null, settingsParentOf(c.key))
        }
        for ((key, _) in SETTINGS_PAGES) {
            assertTrue("page $key has no category", settingsCategoryOf(key) != null)
        }
    }

    @Test
    fun backWalksUpOneLevelAtATime() {
        assertEquals("retroarch", settingsParentOf("handhelds"))
        assertEquals("games", settingsParentOf("retroarch"))
        assertEquals(null, settingsParentOf("games"))
        assertEquals("appearance", settingsParentOf("pictures"))
    }

    @Test
    fun everySearchEntryLandsOnARealPage() {
        for (e in SETTINGS_ENTRIES) {
            assertTrue("entry '${e.title}' points at missing page ${e.page}", e.page in SETTINGS_PAGES)
        }
    }

    @Test
    fun searchMatchesAllWordsAcrossTitleAboutAndBreadcrumb() {
        val hits = searchSettings("taco line")
        assertTrue(hits.any { it.title == "Adjust the Taco Line" })
        assertTrue(searchSettings("").isEmpty())
        assertTrue(searchSettings("zzzz").isEmpty())
        val theme = searchSettings("theme")
        assertTrue(theme.any { it.page == "theme" })
    }

    @Test
    fun breadcrumbNamesCategoryThenPage() {
        val line = SETTINGS_ENTRIES.first { it.title == "Adjust the Taco Line" }
        assertEquals("Controller & Taco > Screen & Taco Line", line.breadcrumb())
        val sound = SETTINGS_ENTRIES.first { it.title == "UI sound pack" }
        assertEquals("Sound & Haptics", sound.breadcrumb())
    }
}
