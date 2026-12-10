package hu.aprofigyelo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdMatcherTest {

    private val min = 110_000L
    private val max = 150_000L

    private fun ad(id: String, price: Long?, title: String = "Hirdetés $id", iced: Boolean = false) =
        Ad(id, title, "https://hardverapro.hu/apro/$id/friss.html", price?.let { "$it Ft" } ?: "Keresem",
            price, "Budapest", "ma 12:00", false, iced)

    private val page = listOf(
        ad("1", 16_990), ad("2", 110_000), ad("3", 150_000), ad("4", 150_001),
        ad("5", 109_999), ad("6", null), ad("7", 130_000),
    )

    @Test
    fun rangeIsInclusive() {
        val out = AdMatcher.evaluate(page, min, max, emptyList(), baseline = false)
        assertEquals(listOf("2", "3", "7"), out.matches.map { it.id })
    }

    @Test
    fun firstCheckRecordsSilently() {
        val out = AdMatcher.evaluate(page, min, max, emptyList(), baseline = true)
        assertTrue(out.newMatches.isEmpty())
        assertEquals(listOf("2", "3", "7"), out.known)
    }

    @Test
    fun newListingInRangeIsNotifiedOnce() {
        val known = AdMatcher.evaluate(page, min, max, emptyList(), baseline = true).known
        val next = listOf(ad("8", 125_000)) + page
        val out = AdMatcher.evaluate(next, min, max, known, baseline = false)
        assertEquals(listOf("8"), out.newMatches.map { it.id })

        val again = AdMatcher.evaluate(next, min, max, out.known, baseline = false)
        assertTrue(again.newMatches.isEmpty())
    }

    @Test
    fun newListingOutsideRangeIsIgnored() {
        val known = AdMatcher.evaluate(page, min, max, emptyList(), baseline = true).known
        val next = listOf(ad("9", 180_000), ad("10", null)) + page
        assertTrue(AdMatcher.evaluate(next, min, max, known, baseline = false).newMatches.isEmpty())
    }

    @Test
    fun priceDropIntoRangeIsNotified() {
        val known = AdMatcher.evaluate(page, min, max, emptyList(), baseline = true).known
        val next = page.map { if (it.id == "4") ad("4", 145_000) else it }
        assertEquals(listOf("4"), AdMatcher.evaluate(next, min, max, known, baseline = false).newMatches.map { it.id })
    }

    @Test
    fun frozenListingIsShownButNotNotifiedUntilThawed() {
        val known = AdMatcher.evaluate(page, min, max, emptyList(), baseline = true).known
        val frozen = listOf(ad("11", 140_000, iced = true)) + page
        val out = AdMatcher.evaluate(frozen, min, max, known, baseline = false)
        assertTrue(out.matches.any { it.id == "11" })
        assertTrue(out.newMatches.isEmpty())

        val thawed = listOf(ad("11", 140_000)) + page
        assertEquals(listOf("11"), AdMatcher.evaluate(thawed, min, max, out.known, baseline = false).newMatches.map { it.id })
    }

    @Test
    fun buyersListingsAreSkippedUnlessAsked() {
        val buyer = listOf(ad("12", 130_000, title = "Keresek Xbox Series S konzolt!")) + page
        assertTrue(AdMatcher.evaluate(buyer, min, max, emptyList(), baseline = false).matches.none { it.id == "12" })
        assertTrue(
            AdMatcher.evaluate(buyer, min, max, emptyList(), baseline = false, skipWanted = false)
                .newMatches.any { it.id == "12" }
        )
    }

    @Test
    fun wantedDetection() {
        assertTrue(AdMatcher.isWanted(ad("a", 1, title = "Keresek Xbox Series S konzolt!")))
        assertTrue(AdMatcher.isWanted(ad("a", 1, title = "VENNÉK Series S-t")))
        assertTrue(AdMatcher.isWanted(ad("a", 1, title = "Series S-t keresünk")))
        assertTrue(!AdMatcher.isWanted(ad("a", 1, title = "Eladó Xbox Series S 512GB")))
        assertTrue(!AdMatcher.isWanted(ad("a", 1, title = "Xbox Series S kereskedőtől")))
    }

    @Test
    fun knownListIsCapped() {
        val many = (1..50).map { ad("x$it", 120_000) }
        val out = AdMatcher.evaluate(many, min, max, emptyList(), baseline = true, cap = 10)
        assertEquals((41..50).map { "x$it" }, out.known)
    }
}
