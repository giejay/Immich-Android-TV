package nl.giejay.android.tv.immich.search

import com.google.common.truth.Truth.assertThat
import nl.giejay.android.tv.immich.api.model.PhotoSearchRequest
import org.junit.Test
import java.time.ZoneId
import java.util.UUID

class PhotoSearchFiltersTest {
    private val zone = ZoneId.of("Europe/Paris")

    @Test
    fun mapsEachModeToItsOwnSearchField() {
        val fieldFor = mapOf(
            PhotoSearchMode.CONTEXT to { r: PhotoSearchRequest -> r.query },
            PhotoSearchMode.FILE_NAME to { r: PhotoSearchRequest -> r.originalFileName },
            PhotoSearchMode.FOLDER to { r: PhotoSearchRequest -> r.originalPath },
            PhotoSearchMode.DESCRIPTION to { r: PhotoSearchRequest -> r.description },
            PhotoSearchMode.OCR to { r: PhotoSearchRequest -> r.ocr },
        )
        assertThat(fieldFor.keys).containsExactlyElementsIn(PhotoSearchMode.entries)

        fieldFor.forEach { (mode, field) ->
            val request = PhotoSearchFilters(text = " Paris ", mode = mode).request(zone)
            val sent = with(request) { listOf(query, originalFileName, description, originalPath, ocr) }
            assertThat(sent.filterNotNull()).containsExactly("Paris")
            assertThat(field(request)).isEqualTo("Paris")
        }
    }

    @Test
    fun sendsCombinedFiltersWithInclusiveLocalDatesAcrossDaylightSaving() {
        val id = UUID.fromString("e59f7191-c37d-4fed-95ec-db7c13480982")
        val request = PhotoSearchFilters(
            people = setOf(id),
            from = "2026-03-29",
            to = "2026-03-29",
            country = " France ",
            state = " Provence ",
            city = " Nice ",
            media = SearchMedia.VIDEO,
        ).request(zone)

        assertThat(request.query).isNull()
        assertThat(request.personIds).containsExactly(id.toString())
        assertThat(request.takenAfter).isEqualTo("2026-03-28T23:00:00Z")
        assertThat(request.takenBefore).isEqualTo("2026-03-29T21:59:59.999Z")
        assertThat(request.country).isEqualTo("France")
        assertThat(request.state).isEqualTo("Provence")
        assertThat(request.city).isEqualTo("Nice")
        assertThat(request.type).isEqualTo("VIDEO")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsReversedDateRange() {
        PhotoSearchFilters(from = "2026-12-10", to = "2026-12-09").request(zone)
    }
}
