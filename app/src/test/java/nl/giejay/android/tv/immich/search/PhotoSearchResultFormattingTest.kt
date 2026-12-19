package nl.giejay.android.tv.immich.search

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.util.UUID

class PhotoSearchResultFormattingTest {
    @Test
    fun formatsShortVideoDurationAsMinutesAndSeconds() {
        assertThat(videoDurationLabel("0:00:24.000000")).isEqualTo("0:24")
        assertThat(videoDurationLabel("0:01:08.512")).isEqualTo("1:08")
    }

    @Test
    fun readsDurationsThatImmichV3SendsAsMilliseconds() {
        assertThat(videoDurationLabel("30528")).isEqualTo("0:30")
        assertThat(videoDurationLabel("0")).isNull()
    }

    @Test
    fun keepsHoursForLongVideos() {
        assertThat(videoDurationLabel("1:02:03.5")).isEqualTo("1:02:03")
    }

    @Test
    fun hidesDurationForPhotosAndUnreadableValues() {
        assertThat(videoDurationLabel("0:00:00.00000")).isNull()
        assertThat(videoDurationLabel(null)).isNull()
        assertThat(videoDurationLabel("soon")).isNull()
    }

    @Test
    fun clearingOnePanelKeepsTheOtherFiltersAndTheQuery() {
        val person = UUID.fromString("93cb653f-cd39-4e8d-b480-4c5740db443a")
        val filters = PhotoSearchFilters(
            text = "cake",
            mode = PhotoSearchMode.FILE_NAME,
            people = setOf(person),
            from = "2024-01-01",
            to = "2024-12-31",
            country = "France",
            media = SearchMedia.VIDEO,
        )

        assertThat(PhotoSearchFilterPanel.DATE.clear(filters)).isEqualTo(filters.copy(from = "", to = ""))
        assertThat(PhotoSearchFilterPanel.PEOPLE.clear(filters)).isEqualTo(filters.copy(people = emptySet()))
        assertThat(PhotoSearchFilterPanel.PLACES.clear(filters)).isEqualTo(filters.copy(country = ""))
        assertThat(PhotoSearchFilterPanel.MEDIA.clear(filters)).isEqualTo(filters.copy(media = SearchMedia.ALL))
    }

    @Test
    fun placesValueShowsTheMostSpecificPlace() {
        val brest = PhotoSearchFilters(country = "France", state = "Bretagne", city = "Brest")
        assertThat(placesValue(brest)).isEqualTo("Brest")
        assertThat(placesValue(PhotoSearchFilters(country = "France"))).isEqualTo("France")
        assertThat(placesValue(PhotoSearchFilters())).isNull()
    }

    @Test
    fun queryInputIsOnlyEditingWhileItAlsoHasFocus() {
        assertThat(queryInputState(focused = false, editing = false)).isEqualTo(QueryInputState.IDLE)
        assertThat(queryInputState(focused = false, editing = true)).isEqualTo(QueryInputState.IDLE)
        assertThat(queryInputState(focused = true, editing = false)).isEqualTo(QueryInputState.FOCUSED)
        assertThat(queryInputState(focused = true, editing = true)).isEqualTo(QueryInputState.EDITING)
    }
}
