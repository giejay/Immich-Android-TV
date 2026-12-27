@file:Suppress("ClassNaming")

package nl.giejay.android.tv.immich.shared.prefs

import android.content.Context
import android.content.SharedPreferences
import androidx.navigation.NavController
import androidx.preference.ListPreference
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.album.AlbumFragmentDirections
import nl.giejay.android.tv.immich.album.SelectionType

private const val DEFAULT_SIMILAR_YEARS_BACK = 10
private const val DEFAULT_SIMILAR_PERIOD_DAYS = 30
private const val DEFAULT_RECENT_MONTHS_BACK = 5

data object SHOW_PARTNER_PHOTOS_IN_TIMELINE : BooleanPref(
    defaultValue = false,
    titleRes = R.string.show_partner_photos_in_timeline,
    summaryRes = R.string.show_partner_photos_in_timeline_desc,
)

data object ALBUMS_SORTING : EnumByTitlePref<AlbumsOrder>(
    defaultValue = AlbumsOrder.LAST_UPDATED,
    titleRes = R.string.albums,
    summaryRes = R.string.albums_sorting_text,
) {
    override fun fromPrefValue(prefValue: String): AlbumsOrder =
        AlbumsOrder.valueOfSafe(prefValue, defaultValue)

    override fun getEnumEntries(): Array<AlbumsOrder> =
        AlbumsOrder.entries.toTypedArray()
}

data object PHOTOS_SORTING : EnumByTitlePref<PhotosOrder>(
    defaultValue = PhotosOrder.OLDEST_NEWEST,
    titleRes = R.string.photos_in_albums,
    summaryRes = R.string.photos_in_albums_desc_inside,
) {
    override fun fromPrefValue(prefValue: String): PhotosOrder =
        PhotosOrder.valueOfSafe(prefValue, defaultValue)

    override fun getEnumEntries(): Array<PhotosOrder> =
        PhotosOrder.entries.toTypedArray()
}

data class PHOTOS_SORTING_FOR_SPECIFIC_ALBUM(
    val albumId: String,
    val albumName: String,
) : EnumByTitlePref<PhotosOrder>(
    defaultValue = PHOTOS_SORTING.defaultValue,
    titleRes = R.string.order,
    summaryRes = R.string.photos_sorting_text,
) {
    override fun fromPrefValue(prefValue: String): PhotosOrder =
        PhotosOrder.valueOfSafe(prefValue, defaultValue)

    override fun getEnumEntries(): Array<PhotosOrder> =
        PhotosOrder.entries.toTypedArray()

    override fun key(): String = "photos_sorting_${albumId}"

    override fun getValue(sharedPreferences: SharedPreferences): PhotosOrder =
        if (sharedPreferences.contains(key())) {
            super.getValue(sharedPreferences)
        } else {
            PHOTOS_SORTING.getValue(sharedPreferences)
        }

    override fun createPreference(context: Context): ListPreference =
        super.createPreference(context).apply {
            val fallback = PreferenceManager.get(PHOTOS_SORTING)
            setDefaultValue(toPrefValue(fallback))
            summary = PreferenceManager.get(this@PHOTOS_SORTING_FOR_SPECIFIC_ALBUM).getTitle(context)
        }
}

data class FILTER_CONTENT_TYPE_FOR_SPECIFIC_ALBUM(
    val albumId: String,
    val albumName: String,
) : EnumByTitlePref<ContentType>(
    defaultValue = ContentType.ALL,
    titleRes = R.string.content_type,
    summaryRes = R.string.filter_by_content_type,
) {
    override fun fromPrefValue(prefValue: String): ContentType =
        ContentType.entries.find { it.name == prefValue } ?: defaultValue

    override fun getEnumEntries(): Array<ContentType> =
        ContentType.entries.toTypedArray()

    override fun key(): String = "filter_content_type_${albumId}"

    override fun createPreference(context: Context): ListPreference =
        super.createPreference(context).apply {
            summary = PreferenceManager.get(this@FILTER_CONTENT_TYPE_FOR_SPECIFIC_ALBUM).getTitle(context)
        }
}

data object FILTER_CONTENT_TYPE : EnumByTitlePref<ContentType>(
    defaultValue = ContentType.ALL,
    titleRes = R.string.content_type,
    summaryRes = R.string.filter_by_content_type,
) {
    override fun fromPrefValue(prefValue: String): ContentType =
        ContentType.entries.find { it.name == prefValue } ?: defaultValue

    override fun getEnumEntries(): Array<ContentType> =
        ContentType.entries.toTypedArray()

    override fun key(): String = "filter_content_type"

    override fun createPreference(context: Context): ListPreference =
        super.createPreference(context).apply {
            summary = PreferenceManager.get(this@FILTER_CONTENT_TYPE).getTitle(context)
        }
}

data object ALL_ASSETS_SORTING : EnumByTitlePref<PhotosOrder>(
    defaultValue = PhotosOrder.NEWEST_OLDEST,
    titleRes = R.string.assets_outside_albums,
    summaryRes = R.string.assets_outside_albums_desc,
) {
    override fun fromPrefValue(prefValue: String): PhotosOrder {
        // RANDOM is not offered here (the "Random" tab already covers it); ignore a stale stored value.
        return PhotosOrder.valueOfSafe(prefValue, defaultValue).takeIf { it != PhotosOrder.RANDOM } ?: defaultValue
    }

    override fun getEnumEntries(): Array<PhotosOrder> =
        PhotosOrder.entries.filter { it != PhotosOrder.RANDOM }.toTypedArray()
}

data class FILTER_FAVORITES_ONLY_FOR_SPECIFIC_ALBUM(
    val albumId: String,
) : BooleanPref(
    defaultValue = false,
    titleRes = R.string.show_favorites_only,
    summaryRes = R.string.show_favorites_only_desc,
) {
    override fun key(): String = "filter_favorites_only_${albumId}"
}

data object ALBUMS_GROUP_BY_DAY : BooleanPref(
    defaultValue = true,
    titleRes = R.string.albums_group_by_day,
    summaryRes = R.string.albums_group_by_day_desc,
)

/** Follows [ALBUMS_GROUP_BY_DAY] until the grouping is changed in the album itself. */
data class GROUP_BY_DAY_FOR_SPECIFIC_ALBUM(
    val albumId: String,
) : BooleanPref(
    defaultValue = ALBUMS_GROUP_BY_DAY.defaultValue,
    titleRes = R.string.albums_group_by_day,
    summaryRes = R.string.albums_group_by_day_desc,
) {
    override fun key(): String = "group_by_day_${albumId}"

    override fun getValue(sharedPreferences: SharedPreferences): Boolean =
        if (sharedPreferences.contains(key())) {
            super.getValue(sharedPreferences)
        } else {
            ALBUMS_GROUP_BY_DAY.getValue(sharedPreferences)
        }
}

data object PHOTO_LAYOUT : EnumByTitlePref<PhotoLayout>(
    defaultValue = PhotoLayout.ORIGINAL,
    titleRes = R.string.photo_layout,
    summaryRes = R.string.photo_layout_desc,
) {
    override fun fromPrefValue(prefValue: String): PhotoLayout =
        PhotoLayout.valueOfSafe(prefValue, defaultValue)

    override fun getEnumEntries(): Array<PhotoLayout> =
        PhotoLayout.entries.toTypedArray()
}

/** Follows [PHOTO_LAYOUT] until the layout is changed in the album itself. */
data class PHOTO_LAYOUT_FOR_SPECIFIC_ALBUM(
    val albumId: String,
) : EnumByTitlePref<PhotoLayout>(
    defaultValue = PHOTO_LAYOUT.defaultValue,
    titleRes = R.string.photo_layout,
    summaryRes = R.string.photo_layout_desc,
) {
    override fun key(): String = "photo_layout_${albumId}"

    override fun fromPrefValue(prefValue: String): PhotoLayout =
        PhotoLayout.valueOfSafe(prefValue, defaultValue)

    override fun getEnumEntries(): Array<PhotoLayout> =
        PhotoLayout.entries.toTypedArray()

    override fun getValue(sharedPreferences: SharedPreferences): PhotoLayout =
        if (sharedPreferences.contains(key())) {
            super.getValue(sharedPreferences)
        } else {
            PHOTO_LAYOUT.getValue(sharedPreferences)
        }
}

data object ALL_ASSETS_SHOW_FAVORITES_ONLY : BooleanPref(
    defaultValue = false,
    titleRes = R.string.show_favorites_only,
    summaryRes = R.string.show_favorites_only_desc,
)

data object SIMILAR_ASSETS_YEARS_BACK : IntListPref(
    defaultValue = DEFAULT_SIMILAR_YEARS_BACK,
    titleRes = R.string.seasonal_photos_years_back,
    summaryRes = R.string.seasonal_photos_years_back_desc,
    titlesResourceId = R.array.similar_assets_years_back,
    valuesResourceId = R.array.similar_assets_years_back,
)

data object SIMILAR_ASSETS_PERIOD_DAYS : IntListPref(
    defaultValue = DEFAULT_SIMILAR_PERIOD_DAYS,
    titleRes = R.string.seasonal_photos_period_days,
    summaryRes = R.string.seasonal_photos_period_days,
    titlesResourceId = R.array.similar_assets_period_days,
    valuesResourceId = R.array.similar_assets_period_days,
)

data object RECENT_ASSETS_MONTHS_BACK : IntListPref(
    defaultValue = DEFAULT_RECENT_MONTHS_BACK,
    titleRes = R.string.recent_photos_months_back,
    summaryRes = R.string.recent_photos_months_back,
    titlesResourceId = R.array.recent_assets_months_back,
    valuesResourceId = R.array.recent_assets_months_back,
)

data object EXCLUDE_ASSETS_IN_ALBUM : StringSetPref(
    defaultValue = emptySet(),
    titleRes = R.string.excluded_albums,
    summaryRes = R.string.excluded_albums_desc,
) {
    override fun onClick(context: Context, controller: NavController): Boolean {
        controller.navigate(
            AlbumFragmentDirections.actionGlobalAlbumFragment(
                selectionMode = true,
                selectionType = SelectionType.EXCLUDED_ALBUMS.name,
            ),
        )
        return true
    }
}
