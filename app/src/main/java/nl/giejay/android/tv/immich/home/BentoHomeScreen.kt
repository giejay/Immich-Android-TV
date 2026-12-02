package nl.giejay.android.tv.immich.home

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.components.TvErrorState
import nl.giejay.android.tv.immich.ui.components.TvLoadingState
import nl.giejay.android.tv.immich.ui.shell.AppScaffold
import nl.giejay.android.tv.immich.ui.theme.HomeAction
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

@Composable
fun BentoHomeScreen(
    state: HomeUiState,
    onSelectDestination: (String) -> Unit,
    onHomeAction: (HomeAction) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    sectionContent: @Composable (String) -> Unit = {},
) {
    AppScaffold(
        destinations = state.destinations,
        selectedId = state.selectedDestinationId,
        navPosition = state.navPosition,
        onSelect = onSelectDestination,
        modifier = modifier,
    ) {
        if (state.selectedDestinationId != HOME_OVERVIEW_ID) {
            sectionContent(state.selectedDestinationId)
        } else {
            val hasMediaContent = state.sections.any { it.cards.isNotEmpty() || it.people.isNotEmpty() }
            when {
                state.isLoading && !hasMediaContent -> TvLoadingState()
                state.errorMessage != null && !hasMediaContent -> TvErrorState(
                    message = state.errorMessage.ifBlank { stringResource(R.string.home_error_title) },
                    onRetry = onRetry,
                )
                else -> ImmichTheme.current.home.Render(
                    sections = state.sections,
                    onAction = onHomeAction,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}
