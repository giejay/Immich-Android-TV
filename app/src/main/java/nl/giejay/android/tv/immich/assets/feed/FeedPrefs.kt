package nl.giejay.android.tv.immich.assets.feed

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import nl.giejay.android.tv.immich.shared.prefs.ALL_ASSETS_SHOW_FAVORITES_ONLY
import nl.giejay.android.tv.immich.shared.prefs.ALL_ASSETS_SORTING
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import nl.giejay.android.tv.immich.shared.prefs.EXCLUDE_ASSETS_IN_ALBUM
import nl.giejay.android.tv.immich.shared.prefs.FILTER_CONTENT_TYPE
import nl.giejay.android.tv.immich.shared.prefs.PhotosOrder
import nl.giejay.android.tv.immich.shared.prefs.RECENT_ASSETS_MONTHS_BACK
import nl.giejay.android.tv.immich.shared.prefs.SIMILAR_ASSETS_PERIOD_DAYS
import nl.giejay.android.tv.immich.shared.prefs.SIMILAR_ASSETS_YEARS_BACK

/** A window value this source does not use; a pref change for it must not reload the feed. */
private const val UNUSED_WINDOW = 0

/**
 * The pref values a feed query is built from; a change to any of them reloads from page one.
 *
 * The window fields are only filled for the source that uses them, so changing the recent window
 * cannot reload the seasonal feed (and vice versa). Edited-photo thumbnails are not a query input
 * and live outside this class: see [AssetSourceController.uiState].
 */
internal data class FeedPrefs(
    val sortOrder: PhotosOrder,
    val contentType: ContentType,
    val favoritesOnly: Boolean,
    val monthsBack: Int,
    val yearsBack: Int,
    val periodDays: Int,
    val excludedAlbumIds: Set<String>,
)

/**
 * Emits the query prefs of one feed. Values a source ignores are folded to a constant here, so a
 * pref that only another feed uses emits an equal [FeedPrefs] and the reload collector skips it.
 */
internal fun AppPreferences.observeFeedPrefs(source: AssetFeedSource): Flow<FeedPrefs> = combine(
    observe(ALL_ASSETS_SORTING),
    observe(FILTER_CONTENT_TYPE),
    observe(ALL_ASSETS_SHOW_FAVORITES_ONLY),
    combine(
        observe(RECENT_ASSETS_MONTHS_BACK),
        observe(SIMILAR_ASSETS_YEARS_BACK),
        observe(SIMILAR_ASSETS_PERIOD_DAYS),
        observe(EXCLUDE_ASSETS_IN_ALBUM),
    ) { months, years, period, excluded -> FeedLimits(months, years, period, excluded) },
) { sortOrder, contentType, favoritesOnly, limits ->
    FeedPrefs(
        sortOrder = if (source.supportsSort) sortOrder else PhotosOrder.NEWEST_OLDEST,
        contentType = contentType,
        favoritesOnly = favoritesOnly,
        monthsBack = if (source == AssetFeedSource.RECENT) limits.monthsBack else UNUSED_WINDOW,
        yearsBack = if (source == AssetFeedSource.SEASONAL) limits.yearsBack else UNUSED_WINDOW,
        periodDays = if (source == AssetFeedSource.SEASONAL) limits.periodDays else UNUSED_WINDOW,
        // Not part of the query (the repository reads it), but a new exclusion set must reload.
        excludedAlbumIds = limits.excludedAlbumIds,
    )
}

private data class FeedLimits(
    val monthsBack: Int,
    val yearsBack: Int,
    val periodDays: Int,
    val excludedAlbumIds: Set<String>,
)
