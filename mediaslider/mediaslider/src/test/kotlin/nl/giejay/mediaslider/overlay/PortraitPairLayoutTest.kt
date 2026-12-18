package nl.giejay.mediaslider.overlay

import com.google.common.truth.Truth.assertThat
import nl.giejay.mediaslider.model.MetaDataType
import org.junit.Test

class PortraitPairLayoutTest {

    private fun fields(vararg types: MetaDataType) = types.map { OverlayField(it) }

    private fun OverlayLayout.typesIn(zone: OverlayZone) = fieldsIn(zone).map { it.type }

    @Test
    fun mirrorsRightZonePhotoFieldsToTheLeftPhoto() {
        val layout = OverlayLayout(
            zones = mapOf(
                OverlayZone.BOTTOM_RIGHT to fields(MetaDataType.DESCRIPTION, MetaDataType.DATE, MetaDataType.CITY),
            ),
        )

        val paired = layout.forPortraitPair()

        assertThat(paired.typesIn(OverlayZone.BOTTOM_LEFT))
            .containsExactly(MetaDataType.DESCRIPTION, MetaDataType.DATE, MetaDataType.CITY).inOrder()
        assertThat(paired.typesIn(OverlayZone.BOTTOM_RIGHT))
            .containsExactly(MetaDataType.DESCRIPTION, MetaDataType.DATE, MetaDataType.CITY).inOrder()
    }

    @Test
    fun mirrorsTopZonesWithinTheTopRow() {
        val layout = OverlayLayout(zones = mapOf(OverlayZone.TOP_LEFT to fields(MetaDataType.DATE)))

        val paired = layout.forPortraitPair()

        assertThat(paired.typesIn(OverlayZone.TOP_RIGHT)).containsExactly(MetaDataType.DATE)
        assertThat(paired.typesIn(OverlayZone.BOTTOM_LEFT)).isEmpty()
        assertThat(paired.typesIn(OverlayZone.BOTTOM_RIGHT)).isEmpty()
    }

    @Test
    fun keepsSlideLevelFieldsOnlyWhereTheyWerePlaced() {
        val layout = OverlayLayout(
            zones = mapOf(
                OverlayZone.TOP_RIGHT to fields(MetaDataType.CLOCK, MetaDataType.CURRENT_DATE),
                OverlayZone.BOTTOM_RIGHT to fields(MetaDataType.MEDIA_COUNT, MetaDataType.CITY),
            ),
        )

        val paired = layout.forPortraitPair()

        assertThat(paired.typesIn(OverlayZone.TOP_RIGHT))
            .containsExactly(MetaDataType.CLOCK, MetaDataType.CURRENT_DATE).inOrder()
        assertThat(paired.zones).doesNotContainKey(OverlayZone.TOP_LEFT)
        assertThat(paired.typesIn(OverlayZone.BOTTOM_LEFT)).containsExactly(MetaDataType.CITY)
        assertThat(paired.typesIn(OverlayZone.BOTTOM_RIGHT))
            .containsExactly(MetaDataType.MEDIA_COUNT, MetaDataType.CITY).inOrder()
    }

    @Test
    fun movesCentrePhotoFieldsToBothBottomCorners() {
        val layout = OverlayLayout(
            zones = mapOf(OverlayZone.BOTTOM_CENTER to fields(MetaDataType.MEDIA_COUNT, MetaDataType.DESCRIPTION)),
        )

        val paired = layout.forPortraitPair()

        assertThat(paired.typesIn(OverlayZone.BOTTOM_CENTER)).containsExactly(MetaDataType.MEDIA_COUNT)
        assertThat(paired.typesIn(OverlayZone.BOTTOM_LEFT)).containsExactly(MetaDataType.DESCRIPTION)
        assertThat(paired.typesIn(OverlayZone.BOTTOM_RIGHT)).containsExactly(MetaDataType.DESCRIPTION)
    }

    @Test
    fun keepsEachSidesOwnFieldsFirstWithTheirSizeAndShowsAFieldOncePerZone() {
        val layout = OverlayLayout(
            zones = mapOf(
                OverlayZone.BOTTOM_LEFT to listOf(OverlayField(MetaDataType.DATE, FieldSize.LARGE)),
                OverlayZone.BOTTOM_RIGHT to listOf(
                    OverlayField(MetaDataType.CITY, FieldSize.SMALL),
                    OverlayField(MetaDataType.DATE, FieldSize.SMALL),
                ),
            ),
        )

        val paired = layout.forPortraitPair()

        assertThat(paired.fieldsIn(OverlayZone.BOTTOM_LEFT)).containsExactly(
            OverlayField(MetaDataType.DATE, FieldSize.LARGE),
            OverlayField(MetaDataType.CITY, FieldSize.SMALL),
        ).inOrder()
        assertThat(paired.fieldsIn(OverlayZone.BOTTOM_RIGHT)).containsExactly(
            OverlayField(MetaDataType.CITY, FieldSize.SMALL),
            OverlayField(MetaDataType.DATE, FieldSize.SMALL),
        ).inOrder()
    }

    @Test
    fun keepsTextScaleReadabilityAndVisibility() {
        val layout = OverlayLayout(
            zones = mapOf(OverlayZone.BOTTOM_RIGHT to fields(MetaDataType.CITY)),
            textScale = TextScale.L,
            readability = Readability.GLASS,
            visibility = OverlayVisibility.ON_PAUSE,
        )

        val paired = layout.forPortraitPair()

        assertThat(paired.textScale).isEqualTo(layout.textScale)
        assertThat(paired.readability).isEqualTo(layout.readability)
        assertThat(paired.visibility).isEqualTo(layout.visibility)
    }
}
