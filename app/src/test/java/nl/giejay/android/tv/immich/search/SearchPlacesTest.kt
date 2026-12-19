package nl.giejay.android.tv.immich.search

import com.google.common.truth.Truth.assertThat
import nl.giejay.android.tv.immich.api.model.MapMarker
import org.junit.Test
import kotlin.random.Random

class SearchPlacesTest {

    private val markers = listOf(
        MapMarker("g1", "Gdynia", "Pomerania", "Poland"),
        MapMarker("g2", "Gdynia", "Pomerania", "Poland"),
        MapMarker("w1", "Warsaw", "Masovia", "Poland"),
        MapMarker("a1", "Amsterdam", "North Holland", "Netherlands"),
        MapMarker("p1", city = null, state = null, country = "Poland"),
        MapMarker("x1", city = "Nowhere", state = null, country = null),
    )

    @Test
    fun groupsPhotosIntoCitiesBusiestFirst() {
        val places = searchPlaces(markers, Random(1))

        assertThat(places.cities.map { it.city to it.photoCount })
            .containsExactly("Gdynia" to 2, "Amsterdam" to 1, "Warsaw" to 1).inOrder()
    }

    @Test
    fun countsPhotosWithoutACityTowardsTheirCountry() {
        val places = searchPlaces(markers, Random(1))

        assertThat(places.countries).containsExactly(
            SearchCountry("Poland", 4),
            SearchCountry("Netherlands", 1),
        ).inOrder()
    }

    @Test
    fun coverIsOneOfThatCitysOwnPhotos() {
        repeat(10) { seed ->
            val gdynia = searchPlaces(markers, Random(seed)).cities.first { it.city == "Gdynia" }
            assertThat(gdynia.coverAssetId).isAnyOf("g1", "g2")
        }
    }

    @Test
    fun countryChipShowsOnlyThatCountrysCities() {
        val places = searchPlaces(markers, Random(1))

        assertThat(places.citiesIn("Poland").map { it.city }).containsExactly("Gdynia", "Warsaw")
        assertThat(places.citiesIn("")).hasSize(3)
    }

    @Test
    fun pickingACityTwiceWidensBackToItsCountry() {
        val gdynia = searchPlaces(markers, Random(1)).cities.first { it.city == "Gdynia" }

        val picked = PhotoSearchFilters(text = "beach").selectPlace(gdynia)
        assertThat(listOf(picked.country, picked.state, picked.city)).containsExactly("Poland", "Pomerania", "Gdynia")
        assertThat(picked.text).isEqualTo("beach")

        val again = picked.selectPlace(gdynia)
        assertThat(listOf(again.country, again.state, again.city)).containsExactly("Poland", "", "")
    }
}
