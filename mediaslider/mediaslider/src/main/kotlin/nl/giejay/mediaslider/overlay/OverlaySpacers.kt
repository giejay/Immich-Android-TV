package nl.giejay.mediaslider.overlay

/**
 * Keeps only the spacers that separate two fields. A field without data is skipped, which can leave
 * its spacer at the edge of the zone or next to another spacer. Spacers at the edge are dropped, and
 * of spacers next to each other only the largest one stays.
 */
fun <T : Any> List<T>.withoutLooseSpacers(fieldOf: (T) -> OverlayField): List<T> {
    val kept = mutableListOf<T>()
    // The largest spacer since the last field. It is only added once another field follows.
    var spacer: T? = null
    forEach { entry ->
        if (fieldOf(entry).isSpacer) {
            spacer = listOfNotNull(spacer, entry).maxBy { fieldOf(it).size }
        } else {
            // Without a field before it, the spacer is at the top of the zone.
            spacer?.takeIf { kept.isNotEmpty() }?.let(kept::add)
            spacer = null
            kept += entry
        }
    }
    return kept
}
