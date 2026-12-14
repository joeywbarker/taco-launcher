package com.pockettaco.salsa

/**
 * The Batocera-style Scraper menu: one place that runs every artwork scrape
 * for the consoles and games in the user's own library. This file is the
 * pure planning and reporting logic; the actual fetching stays in [BoxArt]
 * and [SystemArt], and the screen lives in ui/ScraperScreen.kt.
 */

/** One stage of a scrape, in the order "Scrape all consoles" runs them. */
enum class ScrapeStage(val label: String, val slot: ArtSlot?) {
    LOGOS("System icons", ArtSlot.SYSTEM_LOGO),
    BOXART("Box art", ArtSlot.BOXART),
    TITLE("Title screens", ArtSlot.TITLE),
    SNAP("Screenshots", ArtSlot.SNAP),
}

/** How much work one stage is: systems for icons, games for each game slot. */
data class ScrapeStagePlan(val stage: ScrapeStage, val total: Int)

/** The full "Scrape all consoles" plan for a library of this size. */
fun scrapeAllPlan(systemCount: Int, gameCount: Int): List<ScrapeStagePlan> = listOf(
    ScrapeStagePlan(ScrapeStage.LOGOS, systemCount.coerceAtLeast(0)),
    ScrapeStagePlan(ScrapeStage.BOXART, gameCount.coerceAtLeast(0)),
    ScrapeStagePlan(ScrapeStage.TITLE, gameCount.coerceAtLeast(0)),
    ScrapeStagePlan(ScrapeStage.SNAP, gameCount.coerceAtLeast(0)),
)

/**
 * Overall (done, total) across every stage, given which stage is running
 * and how far through it the scrape is. Clamped, so a stage reporting past
 * its own total can never push the overall bar past full.
 */
fun overallScrapeProgress(
    plans: List<ScrapeStagePlan>,
    stageIndex: Int,
    doneInStage: Int,
): Pair<Int, Int> {
    val total = plans.sumOf { it.total.coerceAtLeast(0) }
    if (plans.isEmpty() || stageIndex < 0) return 0 to total
    val before = plans.take(stageIndex.coerceAtMost(plans.size)).sumOf { it.total.coerceAtLeast(0) }
    val inStage = if (stageIndex < plans.size) {
        doneInStage.coerceIn(0, plans[stageIndex].total.coerceAtLeast(0))
    } else 0
    return (before + inStage).coerceAtMost(total) to total
}

/** How much of one kind of art is already on the phone, out of how much could be. */
data class ArtCoverage(val have: Int, val total: Int) {
    val missing: Int get() = (total - have).coerceAtLeast(0)
    val percent: Int get() = if (total <= 0) 100 else (have * 100 / total).coerceIn(0, 100)
    fun summary(): String = "$have / $total (${percent}%)"
}

/** Coverage with the counts clamped to something sane. */
fun coverageOf(have: Int, total: Int): ArtCoverage {
    val t = total.coerceAtLeast(0)
    return ArtCoverage(have.coerceIn(0, t), t)
}

/** One plain report line for one stage, shown exactly as the counts are. */
fun scrapeReportLine(label: String, report: ScrapeReport): String {
    val parts = mutableListOf(
        "found ${report.found}",
        "missing ${report.missing}",
        "skipped ${report.skipped}",
    )
    if (report.unsupported > 0) parts += "no source for ${report.unsupported}"
    val tail = if (report.cancelled) " (cancelled)" else ""
    return "$label: " + parts.joinToString(", ") + tail + "."
}
