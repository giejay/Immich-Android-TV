package nl.giejay.android.tv.immich.search

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.api.model.PhotoSearchRequest
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/** Which Immich field the query searches; the order is the order shown in the Search in menu. */
enum class PhotoSearchMode(
    @StringRes val title: Int,
    @StringRes val description: Int,
    @StringRes val hint: Int,
    @DrawableRes val icon: Int,
) {
    CONTEXT(
        R.string.search_context,
        R.string.search_mode_context_desc,
        R.string.search_hint_context,
        R.drawable.ic_bento_sparkle,
    ),
    FILE_NAME(
        R.string.search_file_name,
        R.string.search_mode_file_name_desc,
        R.string.search_hint_file_name,
        R.drawable.ic_bento_file,
    ),
    FOLDER(
        R.string.search_folder,
        R.string.search_mode_folder_desc,
        R.string.search_hint_folder,
        R.drawable.ic_bento_folders,
    ),
    DESCRIPTION(
        R.string.search_description,
        R.string.search_mode_description_desc,
        R.string.search_hint_description,
        R.drawable.ic_bento_description,
    ),
    OCR(R.string.search_ocr, R.string.search_mode_ocr_desc, R.string.search_hint_ocr, R.drawable.ic_bento_text),
}

enum class SearchMedia(@StringRes val title: Int, val apiType: String?) {
    ALL(R.string.search_all_media, null),
    PHOTO(R.string.photos, "IMAGE"),
    VIDEO(R.string.search_videos, "VIDEO"),
}

data class PhotoSearchFilters(
    val text: String = "",
    val mode: PhotoSearchMode = PhotoSearchMode.CONTEXT,
    val people: Set<UUID> = emptySet(),
    val from: String = "",
    val to: String = "",
    val country: String = "",
    val state: String = "",
    val city: String = "",
    val media: SearchMedia = SearchMedia.ALL,
) {
    fun hasActiveFilters() =
        people.isNotEmpty() || from.isNotBlank() || to.isNotBlank() || country.isNotBlank() ||
            state.isNotBlank() || city.isNotBlank() || media != SearchMedia.ALL

    fun request(zone: ZoneId): PhotoSearchRequest {
        val start = from.trim().takeIf(String::isNotEmpty)?.let(LocalDate::parse)
        val end = to.trim().takeIf(String::isNotEmpty)?.let(LocalDate::parse)
        require(start == null || end == null || !start.isAfter(end))

        val query = text.trim().takeIf(String::isNotEmpty)
        return PhotoSearchRequest(
            query = query.takeIf { mode == PhotoSearchMode.CONTEXT },
            originalFileName = query.takeIf { mode == PhotoSearchMode.FILE_NAME },
            description = query.takeIf { mode == PhotoSearchMode.DESCRIPTION },
            originalPath = query.takeIf { mode == PhotoSearchMode.FOLDER },
            ocr = query.takeIf { mode == PhotoSearchMode.OCR },
            personIds = people.map(UUID::toString).ifEmpty { null },
            takenAfter = start?.atStartOfDay(zone)?.toInstant()?.toString(),
            takenBefore = end?.plusDays(1)?.atStartOfDay(zone)?.toInstant()?.minusMillis(1)?.toString(),
            country = country.trim().takeIf(String::isNotEmpty),
            state = state.trim().takeIf(String::isNotEmpty),
            city = city.trim().takeIf(String::isNotEmpty),
            type = media.apiType,
        )
    }
}
