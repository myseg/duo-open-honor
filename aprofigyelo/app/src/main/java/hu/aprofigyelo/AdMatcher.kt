package hu.aprofigyelo

/**
 * Decides which listings are worth a notification.
 *
 * `known` holds the ids of every listing that has already been inside the
 * price range (and was therefore either notified or recorded silently). A
 * listing triggers a notification the first time it is seen inside the range:
 * a brand-new listing, or an older one whose price has just dropped into it.
 */
object AdMatcher {

    const val KNOWN_CAP = 2000

    class Outcome(
        /** Every listing currently inside the range (frozen ones included), in page order. */
        val matches: List<Ad>,
        /** The ones to notify about now. */
        val newMatches: List<Ad>,
        /** The updated `known` list to store, oldest first. */
        val known: List<String>,
    )

    fun inRange(ad: Ad, min: Long, max: Long): Boolean =
        ad.price != null && ad.price in min..max

    // Buyers' listings ("Keresek Xbox Series S-t!") look exactly like sellers' ones on the page,
    // only the title tells them apart.
    private val WANTED = Regex(
        """(^|[^\p{L}])(keresek|keresem|keresünk|vennék|veszek|vásárolnék|vásárolok)([^\p{L}]|$)""",
        setOf(RegexOption.IGNORE_CASE),
    )

    fun isWanted(ad: Ad): Boolean = WANTED.containsMatchIn(ad.title.lowercase())

    /**
     * @param baseline true on the very first check (or after the range/page
     *   changed): everything currently in range is recorded without notifying.
     * @param skipWanted leave out buyers' "Keresek …" listings.
     */
    fun evaluate(
        ads: List<Ad>,
        min: Long,
        max: Long,
        known: List<String>,
        baseline: Boolean,
        skipWanted: Boolean = true,
        cap: Int = KNOWN_CAP,
    ): Outcome {
        val matches = ads.filter { inRange(it, min, max) && !(skipWanted && isWanted(it)) }
        val knownSet = known.toHashSet()
        // A frozen listing is not for sale right now; it counts once it is thawed.
        val unseen = matches.filter { !it.iced && it.id !in knownSet }
        val updated = (known + unseen.map { it.id }).takeLast(cap)
        return Outcome(
            matches = matches,
            newMatches = if (baseline) emptyList() else unseen,
            known = updated,
        )
    }
}
