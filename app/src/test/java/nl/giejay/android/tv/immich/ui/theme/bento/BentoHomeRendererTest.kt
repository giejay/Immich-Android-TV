package nl.giejay.android.tv.immich.ui.theme.bento

import com.google.common.truth.Truth.assertThat
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.theme.HomeSectionState
import nl.giejay.android.tv.immich.ui.theme.MediaCardModel
import org.junit.Test

class BentoHomeRendererTest {

    private fun section(id: String, vararg thumbnails: String?) = HomeSectionState(
        sectionId = id,
        titleRes = R.string.home_overview,
        cards = thumbnails.mapIndexed { index, url ->
            MediaCardModel(id = "$id-$index", title = "$id $index", thumbnailUrl = url)
        },
    )

    @Test
    fun heroFallbackUsesTheFirstAvailablePhotoInFeedOrder() {
        val sections = listOf(
            section("MEMORIES", null),
            section("PEOPLE", "https://photos.example.com/people.jpg"),
            section("RECENT", "https://photos.example.com/recent.jpg"),
        )

        assertThat(heroFallbackThumbnailUrl(sections))
            .isEqualTo("https://photos.example.com/people.jpg")
    }

    @Test
    fun heroFallbackSkipsBlankUrlsAndKeepsLooking() {
        val sections = listOf(
            section("MEMORIES", null, " "),
            section("RECENT", "", "https://photos.example.com/recent.jpg"),
        )

        assertThat(heroFallbackThumbnailUrl(sections))
            .isEqualTo("https://photos.example.com/recent.jpg")
    }

    @Test
    fun heroFallbackIsNullWhenNoSectionHasAPhoto() {
        assertThat(heroFallbackThumbnailUrl(emptyList())).isNull()
        assertThat(heroFallbackThumbnailUrl(listOf(section("MEMORIES", null)))).isNull()
    }
}
