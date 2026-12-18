package nl.giejay.android.tv.immich.search

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.components.tvSelectable
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

private val FILTER_CHIP_HEIGHT = 28.dp
private val FILTER_CHIP_MAX_WIDTH = 260.dp
private val FILTER_ICON_SIZE = 13.dp

/** People, Date, Places and Media in one row, with Clear filters pushed to the right edge. */
@Composable
internal fun SearchFilterBar(
    state: PhotoSearchUiState,
    openPanel: PhotoSearchFilterPanel?,
    firstFilterFocus: FocusRequester,
    onClearFilters: () -> Unit,
    onOpen: (PhotoSearchFilterPanel) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PhotoSearchFilterPanel.entries.forEach { panel ->
            SearchFilterChip(
                icon = panel.icon,
                title = stringResource(panel.title),
                value = filterValue(panel, state),
                open = openPanel == panel,
                onClick = { onOpen(panel) },
                modifier = Modifier
                    .testTag("photo_search_filter_${panel.name}")
                    .then(if (panel.ordinal == 0) Modifier.focusRequester(firstFilterFocus) else Modifier),
            )
        }
        Spacer(Modifier.weight(1f))
        if (state.filters.hasActiveFilters()) {
            ClearFiltersButton(onClearFilters)
        }
    }
}

/** A filter pill: "People", or "People · Lena, Amara" with an accent outline once it filters. */
@Composable
private fun SearchFilterChip(
    @DrawableRes icon: Int,
    title: String,
    value: String?,
    open: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ImmichTheme.colors
    val active = value != null
    val fg = if (active) colors.onSurface else colors.muted
    val pill = ImmichTheme.shapes.pill
    Row(
        modifier = modifier
            .height(FILTER_CHIP_HEIGHT)
            .widthIn(max = FILTER_CHIP_MAX_WIDTH)
            .tvSelectable(
                shape = pill,
                selected = open,
                bordered = false,
                focusBorderColor = colors.accent,
                onClick = onClick,
            )
            .background(if (active) colors.accent.copy(alpha = ACTIVE_FILL_ALPHA) else colors.surface)
            .then(
                if (active) Modifier.border(1.dp, colors.accent.copy(alpha = ACTIVE_BORDER_ALPHA), pill) else Modifier,
            )
            .padding(horizontal = ImmichTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xs),
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = if (active) colors.accent else fg,
            modifier = Modifier.size(FILTER_ICON_SIZE),
        )
        Text(
            text = buildAnnotatedString {
                append(title)
                if (value != null) {
                    append(" · ")
                    withStyle(SpanStyle(color = colors.accent, fontWeight = FontWeight.SemiBold)) { append(value) }
                }
            },
            style = ImmichTheme.typography.label,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ClearFiltersButton(onClick: () -> Unit) {
    val colors = ImmichTheme.colors
    Row(
        modifier = Modifier
            .height(FILTER_CHIP_HEIGHT)
            .testTag("photo_search_clear_filters")
            .tvSelectable(
                shape = ImmichTheme.shapes.pill,
                bordered = false,
                focusBorderColor = colors.accent,
                onClick = onClick,
            )
            .padding(horizontal = ImmichTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xs),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_bento_close),
            contentDescription = null,
            tint = colors.muted,
            modifier = Modifier.size(FILTER_ICON_SIZE),
        )
        Text(
            stringResource(R.string.search_clear_filters),
            style = ImmichTheme.typography.label,
            color = colors.onSurface,
            maxLines = 1,
        )
    }
}

private const val ACTIVE_FILL_ALPHA = 0.06f
private const val ACTIVE_BORDER_ALPHA = 0.7f
