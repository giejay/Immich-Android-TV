package nl.giejay.android.tv.immich.search

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.components.TvChip
import nl.giejay.android.tv.immich.ui.components.TvPillButton
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

internal enum class PhotoSearchFilterPanel(
    @StringRes val title: Int,
    @StringRes val subtitle: Int,
    @DrawableRes val icon: Int,
) {
    PEOPLE(R.string.people, R.string.search_people_subtitle, R.drawable.ic_bento_people),
    DATE(R.string.search_date, R.string.search_date_subtitle, R.drawable.ic_bento_calendar),
    PLACES(R.string.search_places, R.string.search_places_subtitle, R.drawable.ic_bento_location),
    MEDIA(R.string.search_media, R.string.search_media_subtitle, R.drawable.ic_bento_photos),
}

private val SHEET_WIDTH = 420.dp
private val PLACES_SHEET_WIDTH = 760.dp

/** Turns off just this panel's filter; the bar's Clear filters resets all of them. */
internal fun PhotoSearchFilterPanel.clear(filters: PhotoSearchFilters): PhotoSearchFilters = when (this) {
    PhotoSearchFilterPanel.PEOPLE -> filters.copy(people = emptySet())
    PhotoSearchFilterPanel.DATE -> filters.copy(from = "", to = "")
    PhotoSearchFilterPanel.PLACES -> filters.copy(country = "", state = "", city = "")
    PhotoSearchFilterPanel.MEDIA -> filters.copy(media = SearchMedia.ALL)
}

/**
 * A right-hand sheet over the results. Changes apply straight away and the results update behind
 * it, so the primary button only closes the sheet.
 */
@Composable
internal fun FilterSideSheet(
    panel: PhotoSearchFilterPanel,
    state: PhotoSearchUiState,
    onEdit: ((PhotoSearchFilters) -> PhotoSearchFilters) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        // A dialog is its own window, outside the theme's resource-id semantics, so e2e tests
        // could not find the sheet's tags without opting in again here.
        Box(
            Modifier.fillMaxSize().semantics { testTagsAsResourceId = true },
            contentAlignment = Alignment.CenterEnd,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(if (panel == PhotoSearchFilterPanel.PLACES) PLACES_SHEET_WIDTH else SHEET_WIDTH)
                    .testTag("photo_search_sheet_${panel.name}"),
                color = ImmichTheme.colors.surface,
                shape = ImmichTheme.shapes.dialog,
            ) {
                Column(
                    Modifier.padding(ImmichTheme.spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.md),
                ) {
                    SheetHeader(panel)
                    Box(Modifier.weight(1f)) {
                        when (panel) {
                            PhotoSearchFilterPanel.PEOPLE -> PeopleFilterOptions(state, onEdit)
                            PhotoSearchFilterPanel.DATE -> DateFilterOptions(state.filters, onEdit)
                            PhotoSearchFilterPanel.PLACES -> PlacesOptions(state, onEdit)
                            PhotoSearchFilterPanel.MEDIA -> MediaOptions(state.filters, onEdit)
                        }
                    }
                    SheetFooter(state, onShow = onDismiss, onClear = { onEdit(panel::clear) })
                }
            }
        }
    }
}

@Composable
private fun SheetHeader(panel: PhotoSearchFilterPanel) {
    Column(verticalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xxs)) {
        Text(stringResource(panel.title), style = ImmichTheme.typography.display, color = ImmichTheme.colors.onSurface)
        Text(stringResource(panel.subtitle), style = ImmichTheme.typography.body, color = ImmichTheme.colors.muted)
    }
}

@Composable
private fun SheetFooter(state: PhotoSearchUiState, onShow: () -> Unit, onClear: () -> Unit) {
    val count = state.assets.size
    val label = if (!state.searched || state.loading) {
        stringResource(R.string.search_show_results)
    } else {
        val countText = if (state.nextPage != null) "$count+" else count.toString()
        pluralStringResource(R.plurals.search_show_result_count, count, countText)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.sm)) {
        TvPillButton(label, onShow, Modifier.testTag("photo_search_sheet_show"), emphasized = true)
        TvPillButton(
            stringResource(R.string.search_place_clear_value),
            onClear,
            Modifier.testTag("photo_search_sheet_clear"),
        )
    }
}

@Composable
private fun MediaOptions(filters: PhotoSearchFilters, onEdit: ((PhotoSearchFilters) -> PhotoSearchFilters) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xs)) {
        SearchMedia.entries.forEach { type ->
            TvChip(
                stringResource(type.title),
                filters.media == type,
                { onEdit { it.copy(media = type) } },
                Modifier.fillMaxWidth(),
            )
        }
    }
}
