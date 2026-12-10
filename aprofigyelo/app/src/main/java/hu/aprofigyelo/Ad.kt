package hu.aprofigyelo

/** One listing as it appears on a HardverApró category page. */
data class Ad(
    val id: String,
    val title: String,
    val url: String,
    /** The price exactly as shown, e.g. "150 000 Ft", "Keresem", "Csere". */
    val priceText: String,
    /** Price in forints, or null when the listing has no numeric Ft price. */
    val price: Long?,
    val city: String,
    val time: String,
    val featured: Boolean,
    /** "Jegelve": the seller has put the listing on hold. */
    val iced: Boolean = false,
)
