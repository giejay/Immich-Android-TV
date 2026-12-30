package nl.giejay.mediaslider.overlay

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import nl.giejay.mediaslider.model.MetaDataType
import nl.giejay.mediaslider.model.SliderItem
import nl.giejay.mediaslider.model.SliderItemType
import nl.giejay.mediaslider.model.StaticMetaDataProvider
import org.junit.Test

class OverlaySpacersTest {

    private val clock = OverlayField(MetaDataType.CLOCK)
    private val city = OverlayField(MetaDataType.CITY)
    private val date = OverlayField(MetaDataType.DATE)
    private val small = OverlayField(MetaDataType.SPACER, FieldSize.SMALL, number = 1)
    private val large = OverlayField(MetaDataType.SPACER, FieldSize.LARGE, number = 2)

    private fun shown(vararg fields: OverlayField) = fields.toList().withoutLooseSpacers { it }

    @Test
    fun keepsSpacersBetweenFields() {
        assertThat(shown(clock, small, city, large, date)).containsExactly(clock, small, city, large, date).inOrder()
    }

    @Test
    fun dropsSpacersAtTheEdgesOfAZone() {
        assertThat(shown(small, clock, city, large)).containsExactly(clock, city).inOrder()
        assertThat(shown(small, large)).isEmpty()
    }

    @Test
    fun keepsTheLargestOfSpacersNextToEachOther() {
        assertThat(shown(clock, small, large, date)).containsExactly(clock, large, date).inOrder()
        assertThat(shown(clock, large, small, date)).containsExactly(clock, large, date).inOrder()
    }

    @Test
    fun fieldWithoutDataLeavesNoGapBehind() = runTest {
        val fields = listOf(clock, small, city, large, date)

        val withoutCity = resolve(fields, MetaDataType.DATE to "4 July")
        assertThat(withoutCity.map { it.field }).containsExactly(clock, large, date).inOrder()

        val withoutCityAndDate = resolve(fields)
        assertThat(withoutCityAndDate.map { it.field }).containsExactly(clock)
    }

    @Test
    fun spacersGoAlongWithTheFieldsOfAPortraitPair() {
        val layout = OverlayLayout(
            zones = mapOf(
                OverlayZone.BOTTOM_RIGHT to listOf(clock, small, city, large, date),
                OverlayZone.BOTTOM_CENTER to listOf(clock, small, OverlayField(MetaDataType.MEDIA_COUNT)),
            ),
        )

        val paired = layout.forPortraitPair()

        assertThat(paired.fieldsIn(OverlayZone.BOTTOM_LEFT).withoutLooseSpacers { it })
            .containsExactly(city, large, date).inOrder()
        assertThat(paired.fieldsIn(OverlayZone.BOTTOM_RIGHT)).containsAtLeast(clock, small, city, large, date).inOrder()
        assertThat(paired.fieldsIn(OverlayZone.BOTTOM_CENTER))
            .isEqualTo(layout.fieldsIn(OverlayZone.BOTTOM_CENTER))
    }

    @Test
    fun eachNewSpacerGetsItsOwnKey() {
        val first = OverlayLayout().newSpacer()
        val second = OverlayLayout(zones = mapOf(OverlayZone.TOP_LEFT to listOf(first))).newSpacer()

        assertThat(first.key).isNotEqualTo(second.key)
        val both = OverlayLayout(zones = mapOf(OverlayZone.TOP_LEFT to listOf(first, city, second)))
        assertThat(both.withoutField(first).fieldsIn(OverlayZone.TOP_LEFT)).containsExactly(city, second).inOrder()
    }

    @Test
    fun layoutWithOnlySpacersHasNothingToShow() {
        val layout = OverlayLayout(zones = mapOf(OverlayZone.BOTTOM_LEFT to listOf(small)))

        assertThat(layout.hasAnyFields).isFalse()
        assertThat(layout.hasBottomFields).isFalse()
    }

    @Test
    fun shadowFollowsTheLayoutUntilItIsChangedForTheField() {
        val shadow = OverlayLayout(readability = Readability.SHADOW)
        val glass = OverlayLayout(readability = Readability.GLASS)
        assertThat(shadow.hasShadow(city)).isTrue()
        assertThat(glass.hasShadow(city)).isFalse()

        val withoutShadow = shadow.toggleShadow(city)
        assertThat(shadow.hasShadow(withoutShadow)).isFalse()
        val withShadow = glass.toggleShadow(city)
        assertThat(glass.hasShadow(withShadow)).isTrue()
        assertThat(shadow.toggleShadow(withoutShadow)).isEqualTo(city)
    }

    private suspend fun resolve(fields: List<OverlayField>, vararg data: Pair<MetaDataType, String>) =
        FieldResolvers.resolveZone(
            fields = fields,
            item = SliderItem(
                id = "photo",
                url = "https://immich.example.com/photo.jpg",
                type = SliderItemType.IMAGE,
                orientation = 1,
                metaData = data.associate { (type, text) -> type to StaticMetaDataProvider(text) },
                thumbnailUrl = null,
                isPanorama = false,
            ),
            position = SlidePosition(index = 0, totalCount = 1),
        )
}
