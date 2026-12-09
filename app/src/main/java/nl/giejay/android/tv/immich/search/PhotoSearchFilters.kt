package nl.giejay.android.tv.immich.search

import androidx.annotation.StringRes
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.api.model.PhotoSearchRequest
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

enum class PhotoSearchMode(@StringRes val title: Int, @StringRes val example: Int) {
    CONTEXT(R.string.search_context, R.string.search_example_context),
    FILE_NAME(R.string.search_file_name, R.string.search_example_file_name),
    DESCRIPTION(R.string.search_description, R.string.search_example_description),
    FOLDER(R.string.search_folder, R.string.search_example_folder),
    OCR(R.string.search_ocr, R.string.search_example_ocr),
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
