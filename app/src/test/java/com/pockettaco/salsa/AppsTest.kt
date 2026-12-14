package com.pockettaco.salsa

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Apps drawer rules: categories, tabs, search, sorting, favorites and hidden. */
class AppsTest {

    private fun app(
        label: String, pkg: String, category: Int = ANDROID_CATEGORY_UNDEFINED,
        system: Boolean = false, emulator: Boolean = false, installed: Long = 0L,
    ) = AppInfo(label, pkg, category, system, emulator, installed)

    private val sample = listOf(
        app("RetroArch", "com.retroarch", emulator = true),
        app("PPSSPP", "org.ppsspp.ppsspp", ANDROID_CATEGORY_GAME, emulator = true),
        app("Candy Game", "com.candy.game", ANDROID_CATEGORY_GAME),
        app("YouTube", "com.google.android.youtube", ANDROID_CATEGORY_VIDEO),
        app("Spotify", "com.spotify.music", ANDROID_CATEGORY_AUDIO),
        app("Facebook", "com.facebook.katana", ANDROID_CATEGORY_SOCIAL),
        app("WhatsApp", "com.whatsapp", ANDROID_CATEGORY_SOCIAL),
        app("Gmail", "com.google.android.gm", ANDROID_CATEGORY_PRODUCTIVITY),
        app("Files", "com.google.android.documentsui", ANDROID_CATEGORY_PRODUCTIVITY),
        app("Settings", "com.android.settings", system = true),
        app("Mystery", "com.mystery.app"),
    )

    @Test fun categoriesFollowAndroidThenEmulatorsThenSystem() {
        val byPkg = appItems(sample, AppPrefs()).associateBy { it.pkg }
        assertEquals(AppCategory.EMULATORS, byPkg.getValue("com.retroarch").category)
        // An emulator Android calls a game still lands with the emulators.
        assertEquals(AppCategory.EMULATORS, byPkg.getValue("org.ppsspp.ppsspp").category)
        assertEquals(AppCategory.GAMES, byPkg.getValue("com.candy.game").category)
        assertEquals(AppCategory.MEDIA, byPkg.getValue("com.google.android.youtube").category)
        assertEquals(AppCategory.MEDIA, byPkg.getValue("com.spotify.music").category)
        assertEquals(AppCategory.SOCIAL, byPkg.getValue("com.facebook.katana").category)
        // Chat and mail are Communication even when Android files them elsewhere.
        assertEquals(AppCategory.COMMUNICATION, byPkg.getValue("com.whatsapp").category)
        assertEquals(AppCategory.COMMUNICATION, byPkg.getValue("com.google.android.gm").category)
        assertEquals(AppCategory.TOOLS, byPkg.getValue("com.google.android.documentsui").category)
        assertEquals(AppCategory.SYSTEM, byPkg.getValue("com.android.settings").category)
        assertEquals(AppCategory.OTHER, byPkg.getValue("com.mystery.app").category)
    }

    @Test fun userCategoryPickWinsOverEverything() {
        val prefs = AppPrefs(overrides = mapOf("com.retroarch" to AppCategory.TOOLS))
        val item = appItems(sample, prefs).first { it.pkg == "com.retroarch" }
        assertEquals(AppCategory.TOOLS, item.category)
        val inTools = visibleApps(appItems(sample, prefs), AppTab.TOOLS, "", AppSort.NAME, false)
        assertTrue(inTools.any { it.pkg == "com.retroarch" })
    }

    @Test fun tabsFilterAndCountsAgree() {
        val items = appItems(sample, AppPrefs(favorites = setOf("com.spotify.music")))
        val counts = appTabCounts(items, showHidden = false)
        assertEquals(sample.size, counts[AppTab.ALL])
        assertEquals(1, counts[AppTab.FAVORITES])
        assertEquals(2, counts[AppTab.EMULATORS])
        assertEquals(2, counts[AppTab.MEDIA])
        for (tab in AppTab.entries) {
            assertEquals(
                "count for $tab", counts[tab],
                visibleApps(items, tab, "", AppSort.NAME, false).size)
        }
    }

    @Test fun hiddenAppsStayOutUntilAsked() {
        val prefs = AppPrefs(
            favorites = setOf("com.candy.game"),
            hidden = setOf("com.candy.game", "com.mystery.app"),
        )
        val items = appItems(sample, prefs)
        val all = visibleApps(items, AppTab.ALL, "", AppSort.NAME, showHidden = false)
        assertTrue(all.none { it.hidden })
        assertTrue(visibleApps(items, AppTab.FAVORITES, "", AppSort.NAME, false).isEmpty())
        assertTrue(favoriteApps(items).isEmpty())
        val withHidden = visibleApps(items, AppTab.ALL, "", AppSort.NAME, showHidden = true)
        assertEquals(sample.size, withHidden.size)
        assertEquals(sample.size - 2, appTabCounts(items, false)[AppTab.ALL])
    }

    @Test fun searchMatchesWordsAcrossTabsFromAll() {
        val items = appItems(sample, AppPrefs(renames = mapOf("org.ppsspp.ppsspp" to "PSP Player")))
        // From All, search looks everywhere, including the renamed display name.
        val hits = visibleApps(items, AppTab.ALL, "psp player", AppSort.NAME, false)
        assertEquals(listOf("org.ppsspp.ppsspp"), hits.map { it.pkg })
        // The real name and package still match after a rename.
        assertEquals(1, visibleApps(items, AppTab.ALL, "ppsspp", AppSort.NAME, false).size)
        // Inside a category tab, search stays in that category.
        assertTrue(visibleApps(items, AppTab.GAMES, "youtube", AppSort.NAME, false).isEmpty())
        assertEquals(listOf("com.google.android.youtube"),
            visibleApps(items, AppTab.MEDIA, "youtube", AppSort.NAME, false).map { it.pkg })
    }

    @Test fun sortOrdersWithNameTiebreak() {
        val apps = listOf(
            app("Beta", "com.beta", installed = 300),
            app("alpha", "com.alpha", installed = 100),
            app("Gamma", "com.gamma", installed = 200),
        )
        val prefs = AppPrefs(
            launchCounts = mapOf("com.alpha" to 5, "com.beta" to 5, "com.gamma" to 9),
            lastLaunched = mapOf("com.alpha" to 50L, "com.beta" to 90L, "com.gamma" to 10L),
        )
        val items = appItems(apps, prefs)
        assertEquals(listOf("alpha", "Beta", "Gamma"),
            sortApps(items, AppSort.NAME).map { it.displayLabel })
        assertEquals(listOf("Beta", "alpha", "Gamma"),
            sortApps(items, AppSort.RECENT).map { it.displayLabel })
        // Most used first; the 5-launch tie goes to the more recent, then name.
        assertEquals(listOf("Gamma", "Beta", "alpha"),
            sortApps(items, AppSort.MOST_USED).map { it.displayLabel })
        assertEquals(listOf("Beta", "Gamma", "alpha"),
            sortApps(items, AppSort.INSTALLED).map { it.displayLabel })
    }

    @Test fun favoritesAndRecentsForPinnedRowAndDock() {
        val prefs = AppPrefs(
            favorites = setOf("com.spotify.music", "com.retroarch"),
            lastLaunched = mapOf("com.candy.game" to 30L, "com.spotify.music" to 20L),
        )
        val items = appItems(sample, prefs)
        assertEquals(listOf("RetroArch", "Spotify"),
            favoriteApps(items).map { it.displayLabel })
        assertEquals(listOf("Candy Game", "Spotify"),
            recentApps(items).map { it.displayLabel })
    }

    @Test fun shoulderTabsWrapBothEnds() {
        assertEquals(AppTab.FAVORITES, nextAppTab(AppTab.ALL, 1))
        assertEquals(AppTab.OTHER, nextAppTab(AppTab.ALL, -1))
        assertEquals(AppTab.ALL, nextAppTab(AppTab.OTHER, 1))
        var tab = AppTab.ALL
        repeat(AppTab.entries.size) { tab = nextAppTab(tab, 1) }
        assertEquals(AppTab.ALL, tab)
    }
}
