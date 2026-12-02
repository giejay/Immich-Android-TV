package nl.giejay.mediaslider.overlay

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import nl.giejay.mediaslider.model.MetaDataType
import nl.giejay.mediaslider.model.SliderItem
import nl.giejay.mediaslider.model.SliderItemType
import nl.giejay.mediaslider.model.SliderItemViewHolder
import nl.giejay.mediaslider.model.StaticMetaDataProvider
import org.junit.Test

class FieldResolverTest {

    private fun sliderItem(
        id: String,
        meta: Map<MetaDataType, String?> = emptyMap(),
    ): SliderItem = SliderItem(
        id = id,
        url = "https://immich.example.com/$id.jpg",
        type = SliderItemType.IMAGE,
        orientation = 1,
        metaData = meta.mapValues { StaticMetaDataProvider(it.value) },
        thumbnailUrl = null,
        isPanorama = false,
    )

    @Test
    fun mapsLegacyFontSizesToSemanticFieldSizes() {
        assertThat(FieldSize.fromLegacyFontSize(14)).isEqualTo(FieldSize.SMALL)
        assertThat(FieldSize.fromLegacyFontSize(16)).isEqualTo(FieldSize.SMALL)
        assertThat(FieldSize.fromLegacyFontSize(18)).isEqualTo(FieldSize.MEDIUM)
        assertThat(FieldSize.fromLegacyFontSize(20)).isEqualTo(FieldSize.MEDIUM)
        assertThat(FieldSize.fromLegacyFontSize(28)).isEqualTo(FieldSize.LARGE)
        assertThat(FieldSize.fromLegacyFontSize(32)).isEqualTo(FieldSize.LARGE)
        assertThat(FieldSize.fromLegacyFontSize(48)).isEqualTo(FieldSize.HEADLINE)
    }

    @Test
    fun resolvesFieldsSkipsNullOrBlankAndEmitsLiveClock() = runTest {
        val item = sliderItem(
            id = "a1",
            meta = mapOf(
                MetaDataType.CITY to "Positano",
                MetaDataType.COUNTRY to "   ",
            ),
        )
        val fields = listOf(
            OverlayField(MetaDataType.CLOCK, FieldSize.HEADLINE),
            OverlayField(MetaDataType.CITY, FieldSize.MEDIUM),
            OverlayField(MetaDataType.COUNTRY, FieldSize.MEDIUM),
            OverlayField(MetaDataType.DESCRIPTION, FieldSize.MEDIUM),
            OverlayField(MetaDataType.MEDIA_COUNT, FieldSize.SMALL),
        )

        val entries = FieldResolvers.resolveZone(fields, item, SlidePosition(index = 1, totalCount = 10))

        assertThat(entries).containsExactly(
            ResolvedOverlayEntry.LiveClock(OverlayField(MetaDataType.CLOCK, FieldSize.HEADLINE)),
            ResolvedOverlayEntry.TextValue(OverlayField(MetaDataType.CITY, FieldSize.MEDIUM), "Positano"),
            ResolvedOverlayEntry.TextValue(OverlayField(MetaDataType.MEDIA_COUNT, FieldSize.SMALL), "2/10"),
        ).inOrder()
    }

    @Test
    fun mergedPortraitPairsRouteLeftAndCenterToMainAndRightToSecondary() {
        val main = sliderItem("left-photo")
        val secondary = sliderItem("right-photo")
        val pair = SliderItemViewHolder(main, secondary)

        assertThat(FieldResolvers.targetItemForZone(OverlayZone.TOP_LEFT, pair).id).isEqualTo("left-photo")
        assertThat(FieldResolvers.targetItemForZone(OverlayZone.BOTTOM_LEFT, pair).id).isEqualTo("left-photo")
        assertThat(FieldResolvers.targetItemForZone(OverlayZone.BOTTOM_CENTER, pair).id).isEqualTo("left-photo")
        assertThat(FieldResolvers.targetItemForZone(OverlayZone.TOP_RIGHT, pair).id).isEqualTo("right-photo")
        assertThat(FieldResolvers.targetItemForZone(OverlayZone.BOTTOM_RIGHT, pair).id).isEqualTo("right-photo")
    }

    @Test
    fun withoutFieldRemovesFieldAndPrunesEmptyZones() {
        val layout = OverlayLayout(
            zones = mapOf(
                OverlayZone.TOP_LEFT to listOf(OverlayField(MetaDataType.DATE)),
                OverlayZone.BOTTOM_RIGHT to listOf(
                    OverlayField(MetaDataType.CITY),
                    OverlayField(MetaDataType.MEDIA_COUNT),
                ),
            ),
        )

        val filtered = layout.withoutField(MetaDataType.MEDIA_COUNT).withoutField(MetaDataType.DATE)

        assertThat(filtered.zones.keys).containsExactly(OverlayZone.BOTTOM_RIGHT)
        assertThat(filtered.fieldsIn(OverlayZone.BOTTOM_RIGHT))
            .containsExactly(OverlayField(MetaDataType.CITY))
    }
}
