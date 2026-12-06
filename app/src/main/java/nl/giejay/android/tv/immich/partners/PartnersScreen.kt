package nl.giejay.android.tv.immich.partners

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.components.TvEmptyState
import nl.giejay.android.tv.immich.ui.components.TvErrorState
import nl.giejay.android.tv.immich.ui.components.TvLoadingState
import nl.giejay.android.tv.immich.ui.components.focusEntryTarget
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme
import nl.giejay.android.tv.immich.ui.theme.PersonModel

private const val PARTNER_COLUMNS = 6

/** Users who share their library with the signed-in user; selecting one opens their timeline. */
@Composable
fun PartnersScreen(
    state: PartnersUiState,
    onAction: (PartnersAction) -> Unit,
    onOpenPartner: (PersonModel) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = ImmichTheme.spacing
    val firstCardRequester = remember { FocusRequester() }

    Box(
        modifier = modifier
            .testTag("partners_screen")
            .fillMaxSize()
            .focusEntryTarget { firstCardRequester }
            .background(ImmichTheme.colors.background)
            .padding(horizontal = spacing.screenHorizontal, vertical = spacing.screenVertical),
    ) {
        when {
            state.isLoading && state.partners.isEmpty() -> TvLoadingState()
            state.errorMessage != null && state.partners.isEmpty() -> TvErrorState(
                message = state.errorMessage.ifBlank { stringResource(R.string.partners_error_title) },
                onRetry = { onAction(PartnersAction.Refresh) },
            )
            state.partners.isEmpty() -> Column(modifier = Modifier.fillMaxSize()) {
                PartnersHeader(count = 0)
                TvEmptyState(message = stringResource(R.string.partners_empty))
            }
            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(PARTNER_COLUMNS),
                contentPadding = PaddingValues(bottom = spacing.screenVertical),
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
                modifier = Modifier.fillMaxSize(),
            ) {
                item(key = "partners_header", span = { GridItemSpan(maxLineSpan) }) {
                    PartnersHeader(count = state.partners.size)
                }
                itemsIndexed(state.partners, key = { _, person -> person.id }) { index, person ->
                    ImmichTheme.components.PersonAvatar(
                        model = person,
                        onClick = { onOpenPartner(person) },
                        modifier = if (index == 0) {
                            Modifier
                                .focusRequester(firstCardRequester)
                                .testTag("partner_card_${person.id}")
                        } else {
                            Modifier.testTag("partner_card_${person.id}")
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun PartnersHeader(count: Int) {
    val spacing = ImmichTheme.spacing
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.xxs),
    ) {
        Text(
            text = stringResource(R.string.partners),
            style = ImmichTheme.typography.display,
            color = ImmichTheme.colors.onBackground,
        )
        if (count > 0) {
            Text(
                text = stringResource(R.string.partners_count, count),
                style = ImmichTheme.typography.subtitle,
                color = ImmichTheme.colors.muted,
            )
        }
    }
}
