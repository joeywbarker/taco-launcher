package com.pockettaco.salsa

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Scraper menu planning: stage order, overall progress, coverage, report lines. */
class ScraperTest {

    @Test fun scrapeAllRunsIconsThenGameSlotsInOrder() {
        val plan = scrapeAllPlan(systemCount = 12, gameCount = 300)
        assertEquals(
            listOf(ScrapeStage.LOGOS, ScrapeStage.BOXART, ScrapeStage.TITLE, ScrapeStage.SNAP),
            plan.map { it.stage },
        )
        assertEquals(listOf(12, 300, 300, 300), plan.map { it.total })
        assertEquals(ArtSlot.SYSTEM_LOGO, ScrapeStage.LOGOS.slot)
        assertEquals(ArtSlot.SNAP, ScrapeStage.SNAP.slot)
    }

    @Test fun stageAndSlotLabelsUseTheStrictVocabulary() {
        assertEquals("System icons", ScrapeStage.LOGOS.label)
        assertEquals("System icon", ArtSlot.SYSTEM_LOGO.label)
        assertEquals("Console picture", ArtSlot.CONSOLE.label)
        assertEquals("Controller picture", ArtSlot.CONTROLLER.label)
        assertEquals("Box art", ArtSlot.BOXART.label)
        assertEquals("Title screen", ArtSlot.TITLE.label)
        assertEquals("Screenshot", ArtSlot.SNAP.label)
    }

    @Test fun scrapeAllPlanClampsNegativeCounts() {
        val plan = scrapeAllPlan(systemCount = -1, gameCount = -5)
        assertTrue(plan.all { it.total == 0 })
    }

    @Test fun overallProgressAddsFinishedStages() {
        val plan = scrapeAllPlan(systemCount = 10, gameCount = 100)
        assertEquals(0 to 310, overallScrapeProgress(plan, 0, 0))
        assertEquals(10 to 310, overallScrapeProgress(plan, 1, 0))
        assertEquals(60 to 310, overallScrapeProgress(plan, 1, 50))
        assertEquals(310 to 310, overallScrapeProgress(plan, 3, 100))
    }

    @Test fun overallProgressClampsOverReporting() {
        val plan = scrapeAllPlan(systemCount = 10, gameCount = 100)
        assertEquals(10 to 310, overallScrapeProgress(plan, 0, 999))
        assertEquals(0 to 310, overallScrapeProgress(plan, -1, 50))
        assertEquals(310 to 310, overallScrapeProgress(plan, 9, 50))
        assertEquals(0 to 0, overallScrapeProgress(emptyList(), 0, 0))
    }

    @Test fun coverageCountsMissingAndPercent() {
        val c = coverageOf(have = 3, total = 4)
        assertEquals(1, c.missing)
        assertEquals(75, c.percent)
        assertEquals("3 / 4 (75%)", c.summary())
        assertEquals(100, coverageOf(0, 0).percent)
        assertEquals(ArtCoverage(4, 4), coverageOf(have = 99, total = 4))
        assertEquals(ArtCoverage(0, 0), coverageOf(have = -2, total = -1))
    }

    @Test fun reportLineShowsEveryCount() {
        val line = scrapeReportLine("Box art", ScrapeReport(found = 5, missing = 2, skipped = 3))
        assertEquals("Box art: found 5, missing 2, skipped 3.", line)
        val withUnsupported = scrapeReportLine(
            "System icons",
            ScrapeReport(found = 1, missing = 0, skipped = 2, unsupported = 1, cancelled = true),
        )
        assertEquals("System icons: found 1, missing 0, skipped 2, no source for 1 (cancelled).", withUnsupported)
    }
}
