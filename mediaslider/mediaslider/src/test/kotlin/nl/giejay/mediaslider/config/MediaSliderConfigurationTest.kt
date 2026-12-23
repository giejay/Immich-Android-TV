package nl.giejay.mediaslider.config

import com.google.common.truth.Truth.assertThat
import nl.giejay.mediaslider.model.MetaDataType
import nl.giejay.mediaslider.model.SliderItem
import nl.giejay.mediaslider.model.SliderItemType
import nl.giejay.mediaslider.model.SliderItemViewHolder
import nl.giejay.mediaslider.overlay.OverlayField
import nl.giejay.mediaslider.overlay.OverlayLayout
import nl.giejay.mediaslider.overlay.OverlayZone
import nl.giejay.mediaslider.overlay.SlidePosition
import nl.giejay.mediaslider.util.LoadMoreResult
import org.junit.Test

class MediaSliderConfigurationTest {

    @Test
    fun groupedConfigDefaultsAndGradientOverlayVisibilityWorkAsExpected() {
        val emptyOverlayConfig = MediaSliderConfiguration(
            effects = EffectsConfig(gradiantOverlay = true),
        )
        assertThat(emptyOverlayConfig.isGradiantOverlayVisible).isFalse()

        val bottomOverlay = OverlayLayout(
            zones = mapOf(OverlayZone.BOTTOM_LEFT to listOf(OverlayField(MetaDataType.FILENAME))),
        )
        val visibleOverlayConfig = MediaSliderConfiguration(
            effects = EffectsConfig(gradiantOverlay = true),
            overlay = bottomOverlay,
        )
        assertThat(visibleOverlayConfig.isGradiantOverlayVisible).isTrue()
        assertThat(visibleOverlayConfig.playback.interval).isEqualTo(6)
        assertThat(visibleOverlayConfig.image.isOnlyUseThumbnails).isTrue()
    }

    @Test
    fun positionCountsTheWholeCollectionWhileMoreCanBeLoaded() {
        val config = MediaSliderConfiguration(
            items = List(50) { single("$it") },
            loadMore = { LoadMoreResult(emptyList(), false) },
            totalAssetCount = 200,
        )

        assertThat(config.positionOf(0)).isEqualTo(SlidePosition(index = 0, totalCount = 200))
        assertThat(config.positionOf(49)).isEqualTo(SlidePosition(index = 49, totalCount = 200))

        config.items += List(148) { single("more-$it") }
        config.loadMore = null
        assertThat(config.positionOf(197)).isEqualTo(SlidePosition(index = 197, totalCount = 198))
    }

    @Test
    fun positionCountsBothPhotosOfAMergedSlideAgainstTheCollectionTotal() {
        val config = MediaSliderConfiguration(
            items = listOf(SliderItemViewHolder(item("a"), item("b")), single("c")),
            totalAssetCount = 3,
        )

        assertThat(config.positionOf(1)).isEqualTo(SlidePosition(index = 2, totalCount = 3))
        assertThat(config.positionOf(1).fraction).isEqualTo(1f)
    }

    @Test
    fun positionCountsSlidesWhenTheCollectionTotalIsUnknown() {
        val config = MediaSliderConfiguration(
            items = listOf(SliderItemViewHolder(item("a"), item("b")), single("c")),
        )

        assertThat(config.positionOf(1)).isEqualTo(SlidePosition(index = 1, totalCount = 2))
    }

    private fun single(id: String) = SliderItemViewHolder(item(id))

    private fun item(id: String) = SliderItem(
        id = id,
        url = "https://photos.example.com/$id",
        type = SliderItemType.IMAGE,
        orientation = 1,
        metaData = emptyMap(),
        thumbnailUrl = null,
        isPanorama = false,
    )
}
