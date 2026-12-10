package hu.aprofigyelo

import org.jsoup.Jsoup
import org.jsoup.nodes.Element

/** Reads the listings out of a HardverApró category page (…/index.html). */
object AdParser {

    class Result(
        val ads: List<Ad>,
        /** False when the page has no listing block at all, i.e. it is not a category page or the site changed. */
        val listFound: Boolean,
    )

    private val PRICE = Regex("""(\d[\d\s   .]*)\s*Ft""", RegexOption.IGNORE_CASE)

    fun parse(html: String, baseUrl: String): Result {
        val doc = Jsoup.parse(html, baseUrl)
        val listFound = doc.selectFirst(".uad-list") != null
        val ads = doc.select("li.media[data-uadid]")
            .mapNotNull(::parseItem)
            .distinctBy { it.id }
        return Result(ads, listFound)
    }

    private fun parseItem(li: Element): Ad? {
        val id = li.attr("data-uadid").trim()
        if (id.isEmpty()) return null
        val link = li.selectFirst(".uad-col-title h1 > a")
            ?: li.selectFirst(".uad-col-title a")
            ?: return null
        val url = link.absUrl("href").ifEmpty { link.attr("href") }
        val priceBox = li.selectFirst(".uad-col-price .uad-price") ?: li.selectFirst(".uad-price")
        // The amount is the first <span>; a frozen listing adds a "jegelve" <small> after it.
        val priceText = (priceBox?.children()?.firstOrNull { it.tagName() == "span" } ?: priceBox)
            ?.text()?.trim().orEmpty()
        val iced = li.hasClass("uad-status-iced") || priceBox?.hasClass("uad-price-iced") == true
        val time = (li.selectFirst(".uad-col-info .uad-time time") ?: li.selectFirst(".uad-time time"))
            ?.text()?.trim().orEmpty()
        return Ad(
            id = id,
            title = link.text().trim(),
            url = url,
            priceText = priceText,
            price = parsePrice(priceText),
            city = li.selectFirst(".uad-cities")?.text()?.trim().orEmpty(),
            time = time,
            featured = li.hasClass("featured"),
            iced = iced,
        )
    }

    /** "150 000 Ft" → 150000; "Keresem", "Csere" and anything without "Ft" → null. */
    fun parsePrice(text: String): Long? {
        val match = PRICE.find(text) ?: return null
        return match.groupValues[1].filter(Char::isDigit).toLongOrNull()
    }
}
