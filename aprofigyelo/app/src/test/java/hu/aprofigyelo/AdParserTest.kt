package hu.aprofigyelo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdParserTest {

    private val base = "https://hardverapro.hu/aprok/szoftver_jatek/xbox/xbox_series/xbox_series_s/index.html"
    private val html = javaClass.classLoader!!.getResource("list_sample.html")!!.readText()

    @Test
    fun parsesEveryListing() {
        val result = AdParser.parse(html, base)
        assertTrue(result.listFound)
        assertEquals(
            listOf(
                "1000001", "2000002", "2000003", "2000004", "2000005",
                "2000006", "2000007", "2000008", "2000009", "2000010",
            ),
            result.ads.map { it.id },
        )
    }

    @Test
    fun readsFieldsAndResolvesRelativeLinks() {
        val ad = AdParser.parse(html, base).ads.first { it.id == "2000002" }
        assertEquals("Konzol pont az alsó határon", ad.title)
        assertEquals("https://hardverapro.hu/apro/konzol_alsohataron/friss.html", ad.url)
        assertEquals("110 000 Ft", ad.priceText)
        assertEquals(110_000L, ad.price)
        assertEquals("Szeged", ad.city)
        assertEquals("ma 12:56", ad.time)
        assertFalse(ad.featured)
    }

    @Test
    fun featuredListingTitleIsNotTheBumpLink() {
        val ad = AdParser.parse(html, base).ads.first()
        assertTrue(ad.featured)
        assertEquals("Kiemelt teszt hirdetés", ad.title)
        assertEquals("https://hardverapro.hu/apro/kiemelt_teszt/friss.html", ad.url)
        assertEquals(16_990L, ad.price)
    }

    @Test
    fun nonBreakingSpacesInPrice() {
        val ad = AdParser.parse(html, base).ads.first { it.id == "2000003" }
        assertEquals(150_000L, ad.price)
    }

    @Test
    fun wantedAndSwapHaveNoPrice() {
        val ads = AdParser.parse(html, base).ads.associateBy { it.id }
        assertNull(ads.getValue("2000006").price)
        assertEquals("Keresem", ads.getValue("2000006").priceText)
        assertNull(ads.getValue("2000007").price)
    }

    @Test
    fun frozenListingKeepsCleanPrice() {
        val ads = AdParser.parse(html, base).ads.associateBy { it.id }
        val iced = ads.getValue("2000009")
        assertTrue(iced.iced)
        assertEquals("140 000 Ft", iced.priceText)
        assertEquals(140_000L, iced.price)
        assertFalse(ads.getValue("2000008").iced)
    }

    @Test
    fun endToEndOnSamplePage() {
        val ads = AdParser.parse(html, base).ads
        val out = AdMatcher.evaluate(ads, 110_000, 150_000, emptyList(), baseline = false)
        // 2000009 is frozen (listed, not notified); 2000010 is a buyer's listing (skipped).
        assertEquals(listOf("2000002", "2000003", "2000008", "2000009"), out.matches.map { it.id })
        assertEquals(listOf("2000002", "2000003", "2000008"), out.newMatches.map { it.id })
    }

    @Test
    fun parsePriceVariants() {
        assertEquals(129_990L, AdParser.parsePrice("129 990 Ft"))
        assertEquals(129_990L, AdParser.parsePrice("129 990 Ft"))
        assertEquals(129_990L, AdParser.parsePrice("129.990 Ft"))
        assertEquals(100L, AdParser.parsePrice("100 Ft"))
        assertNull(AdParser.parsePrice("Keresem"))
        assertNull(AdParser.parsePrice("Csere"))
        assertNull(AdParser.parsePrice(""))
    }

    @Test
    fun pageWithoutListIsReported() {
        val result = AdParser.parse("<html><body><p>Hiba</p></body></html>", base)
        assertFalse(result.listFound)
        assertTrue(result.ads.isEmpty())
    }
}
