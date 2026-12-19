package nl.giejay.android.tv.immich.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.components.TvChip
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

/**
 * Shown before the first search: example smart-search phrases, so a TV user learns that search
 * understands what is in a photo without typing one first.
 */
@Composable
internal fun SearchSuggestions(onSuggestion: (String) -> Unit) {
    val colors = ImmichTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface, ImmichTheme.shapes.card)
            .padding(ImmichTheme.spacing.lg)
            .testTag("photo_search_suggestions"),
        verticalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.sm),
    ) {
        Text(
            stringResource(R.string.search_suggestions_title),
            style = ImmichTheme.typography.title,
            color = colors.onSurface,
        )
        Text(
            stringResource(R.string.search_suggestions_subtitle),
            style = ImmichTheme.typography.body,
            color = colors.muted,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xs),
            verticalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xs),
        ) {
            stringArrayResource(R.array.search_suggestions).forEach { suggestion ->
                TvChip(suggestion, selected = false, onClick = { onSuggestion(suggestion) })
            }
        }
    }
}
