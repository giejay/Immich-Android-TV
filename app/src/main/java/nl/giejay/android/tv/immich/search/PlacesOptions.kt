package nl.giejay.android.tv.immich.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.api.util.ApiUtil
import nl.giejay.android.tv.immich.ui.components.ImmichAsyncImage
import nl.giejay.android.tv.immich.ui.components.TvChip
import nl.giejay.android.tv.immich.ui.components.tvSelectable
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

private const val PLACE_COLUMNS = 4
private const val PLACE_CARD_ASPECT_RATIO = 1.1f
private const val PLACE_SCRIM_ALPHA = 0.8f
private const val PLACE_SUBTITLE_ALPHA = 0.8f
private val PlaceScrim = Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = PLACE_SCRIM_ALPHA)))
private val CHECK_BADGE_SIZE = 22.dp

/**
 * Cities from the viewer's own photos as cards with a random photo taken there. A country chip
 * filters to a whole country; a card narrows it to that city, and picking it again widens back.
 */
@Composable
internal fun PlacesOptions(
    state: PhotoSearchUiState,
    onEdit: ((PhotoSearchFilters) -> PhotoSearchFilters) -> Unit,
) {
    val places = state.places
    Column(verticalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.sm)) {
        when {
            state.placesError != null -> SearchLabel(state.placesError)
            places == null -> SearchLabel(stringResource(R.string.search_places_loading))
            places.countries.isEmpty() -> SearchLabel(stringResource(R.string.search_places_none))
            else -> {
                CountryChips(places.countries, state.filters, onEdit)
                PlaceCards(places.citiesIn(state.filters.country), state.filters, onEdit)
            }
        }
    }
}

@Composable
private fun CountryChips(
    countries: List<SearchCountry>,
    filters: PhotoSearchFilters,
    onEdit: ((PhotoSearchFilters) -> PhotoSearchFilters) -> Unit,
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xs)) {
        item(key = "all") {
            TvChip(
                label = stringResource(R.string.search_places_all_countries),
                selected = filters.country.isBlank(),
                onClick = { onEdit { it.selectCountry("") } },
                modifier = Modifier.testTag("photo_search_country_all"),
            )
        }
        items(countries, key = { "country-${it.name}" }) { country ->
            TvChip(
                label = stringResource(R.string.search_places_country_count, country.name, country.photoCount),
                selected = filters.country == country.name,
                onClick = { onEdit { it.selectCountry(country.name) } },
                modifier = Modifier.testTag("photo_search_country_${country.name}"),
            )
        }
    }
}

@Composable
private fun PlaceCards(
    cities: List<SearchPlace>,
    filters: PhotoSearchFilters,
    onEdit: ((PhotoSearchFilters) -> PhotoSearchFilters) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(PLACE_COLUMNS),
        contentPadding = PaddingValues(vertical = ImmichTheme.spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.sm),
    ) {
        items(cities, key = { "${it.country}/${it.state}/${it.city}" }) { place ->
            PlaceCard(place, place.isSelectedIn(filters)) { onEdit { it.selectPlace(place) } }
        }
    }
}

@Composable
private fun PlaceCard(place: SearchPlace, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .aspectRatio(PLACE_CARD_ASPECT_RATIO)
            .testTag("photo_search_place_${place.city}")
            .tvSelectable(shape = ImmichTheme.shapes.thumbnail, selected = selected, onClick = onClick)
            .background(ImmichTheme.colors.surface),
    ) {
        ImmichAsyncImage(
            url = ApiUtil.getThumbnailUrl(place.coverAssetId, "thumbnail"),
            contentDescription = place.city,
            modifier = Modifier.fillMaxSize(),
        )
        if (selected) CheckBadge(Modifier.align(Alignment.TopEnd).padding(ImmichTheme.spacing.xs))
        PlaceCaption(place, Modifier.align(Alignment.BottomStart))
    }
}

@Composable
private fun PlaceCaption(place: SearchPlace, modifier: Modifier) {
    val area = listOf(place.state, place.country).filter(String::isNotBlank).joinToString(", ")
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(PlaceScrim)
            .padding(ImmichTheme.spacing.xs),
    ) {
        Text(
            place.city,
            style = ImmichTheme.typography.label,
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            pluralStringResource(R.plurals.search_places_city_detail, place.photoCount, area, place.photoCount),
            style = ImmichTheme.typography.caption,
            color = Color.White.copy(alpha = PLACE_SUBTITLE_ALPHA),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CheckBadge(modifier: Modifier) {
    Box(
        modifier = modifier
            .size(CHECK_BADGE_SIZE)
            .background(ImmichTheme.colors.accent, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(R.drawable.ic_bento_check),
            contentDescription = stringResource(R.string.search_mode_selected),
            tint = ImmichTheme.colors.onAccent,
            modifier = Modifier.padding(ImmichTheme.spacing.xxs),
        )
    }
}
