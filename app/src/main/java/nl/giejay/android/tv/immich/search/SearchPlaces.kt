package nl.giejay.android.tv.immich.search

import nl.giejay.android.tv.immich.api.model.MapMarker
import kotlin.random.Random

/** A city the viewer took photos in, with a cover photo picked at random from those photos. */
data class SearchPlace(
    val city: String,
    val state: String,
    val country: String,
    val photoCount: Int,
    val coverAssetId: String,
) {
    fun isSelectedIn(filters: PhotoSearchFilters): Boolean =
        filters.city == city && filters.state == state && filters.country == country
}

data class SearchCountry(val name: String, val photoCount: Int)

/** Every place in the library, busiest first, so the sheet needs no further calls while browsing. */
data class SearchPlaces(
    val countries: List<SearchCountry> = emptyList(),
    val cities: List<SearchPlace> = emptyList(),
) {
    fun citiesIn(country: String): List<SearchPlace> =
        if (country.isBlank()) cities else cities.filter { it.country == country }
}

/**
 * Groups `/map/markers` into countries and cities. Markers without a country are skipped; markers
 * with a country but no city still count towards the country chip, so it can filter them.
 */
internal fun searchPlaces(markers: List<MapMarker>, random: Random): SearchPlaces {
    val located = markers.filter { !it.country.isNullOrBlank() }
    val countries = located.groupingBy { it.country.orEmpty() }.eachCount()
        .map { (name, count) -> SearchCountry(name, count) }
        .sortedWith(compareByDescending<SearchCountry> { it.photoCount }.thenBy { it.name })
    val cities = located.filter { !it.city.isNullOrBlank() }
        .groupBy { Triple(it.city.orEmpty(), it.state.orEmpty(), it.country.orEmpty()) }
        .map { (place, photos) ->
            SearchPlace(place.first, place.second, place.third, photos.size, photos.random(random).id)
        }
        .sortedWith(compareByDescending<SearchPlace> { it.photoCount }.thenBy { it.city })
    return SearchPlaces(countries, cities)
}

internal fun PhotoSearchFilters.selectCountry(country: String): PhotoSearchFilters =
    copy(country = country, state = "", city = "")

internal fun PhotoSearchFilters.selectPlace(place: SearchPlace): PhotoSearchFilters =
    if (place.isSelectedIn(this)) selectCountry(place.country)
    else copy(country = place.country, state = place.state, city = place.city)
