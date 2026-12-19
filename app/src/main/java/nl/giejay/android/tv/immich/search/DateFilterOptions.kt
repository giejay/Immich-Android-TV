package nl.giejay.android.tv.immich.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.components.TvChip
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme
import java.time.LocalDate

private const val MONTH_COLUMNS = 4
private const val MONTHS_IN_YEAR = 12

/** Quick picks, then a year, then an optional month: a date range with no typing at all. */
@Composable
internal fun DateFilterOptions(
    filters: PhotoSearchFilters,
    onEdit: ((PhotoSearchFilters) -> PhotoSearchFilters) -> Unit,
) {
    val today = remember { LocalDate.now() }
    val selection = dateSelection(filters, today)
    val apply: (DateRange) -> Unit = { range -> onEdit { it.copy(from = range.from, to = range.to) } }
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.sm),
    ) {
        SectionCaption(stringResource(R.string.search_date_quick_picks))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xs),
            verticalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xs),
        ) {
            DatePreset.entries.forEach { preset ->
                val selected = if (preset == DatePreset.ANY) selection == DateSelection.None else
                    selection == DateSelection.Preset(preset)
                TvChip(
                    stringResource(preset.title),
                    selected,
                    { apply(preset.range(today)) },
                    Modifier.testTag("photo_search_date_${preset.name}"),
                )
            }
        }
        SectionCaption(stringResource(R.string.search_date_year))
        YearChips(selection, today, apply)
        SectionCaption(stringResource(R.string.search_date_month_optional))
        MonthGrid(selection, today, apply)
        dateHint(selection)?.let { Text(it, style = ImmichTheme.typography.body, color = ImmichTheme.colors.muted) }
    }
}

@Composable
private fun YearChips(selection: DateSelection, today: LocalDate, apply: (DateRange) -> Unit) {
    val years = remember(today) { (0 until DATE_YEAR_CHOICES).map { today.year - it } }
    val pickedYear = (selection as? DateSelection.Year)?.year ?: (selection as? DateSelection.Month)?.year
    LazyRow(horizontalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xs)) {
        items(years, key = { it }) { year ->
            TvChip(
                year.toString(),
                year == pickedYear,
                { apply(yearRange(year)) },
                Modifier.testTag("photo_search_year_$year"),
            )
        }
    }
}

@Composable
private fun MonthGrid(selection: DateSelection, today: LocalDate, apply: (DateRange) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xs)) {
        for (row in (1..MONTHS_IN_YEAR).chunked(MONTH_COLUMNS)) {
            Row(horizontalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xs)) {
                row.forEach { month ->
                    TvChip(
                        monthShortName(month),
                        selection is DateSelection.Month && selection.month == month,
                        { apply(toggleMonth(selection, month, today)) },
                        Modifier.weight(1f).testTag("photo_search_month_$month"),
                    )
                }
            }
        }
    }
}

@Composable
private fun dateHint(selection: DateSelection): String? = when (selection) {
    is DateSelection.Year -> stringResource(R.string.search_date_whole_year_hint, selection.year)
    is DateSelection.Month -> stringResource(R.string.search_date_month_hint)
    else -> null
}

@Composable
private fun SectionCaption(text: String) {
    Text(text.uppercase(), style = ImmichTheme.typography.caption, color = ImmichTheme.colors.muted)
}
