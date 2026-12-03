package nl.giejay.android.tv.immich.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.delay
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.components.TvErrorState
import nl.giejay.android.tv.immich.ui.components.TvLoadingState
import nl.giejay.android.tv.immich.ui.shell.AppScaffold
import nl.giejay.android.tv.immich.ui.theme.HomeAction
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val CLOCK_TICK_MS = 30_000L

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
                else -> Column(modifier = Modifier.fillMaxSize()) {
                    BentoHomeHeader(clockLabel = state.clockLabel)
                    ImmichTheme.current.home.Render(
                        sections = state.sections,
                        onAction = onHomeAction,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun BentoHomeHeader(clockLabel: String) {
    val spacing = ImmichTheme.spacing
    val colors = ImmichTheme.colors
    var liveClock by remember(clockLabel) {
        mutableStateOf(clockLabel.ifBlank { formatLiveHeaderClock() })
    }
    if (clockLabel.isBlank()) {
        LaunchedEffect(Unit) {
            while (true) {
                liveClock = formatLiveHeaderClock()
                delay(CLOCK_TICK_MS)
            }
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = spacing.screenHorizontal,
                end = spacing.screenHorizontal,
                top = spacing.screenVertical,
                bottom = spacing.xs,
            ),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = stringResource(R.string.greeting_tonight),
            style = ImmichTheme.typography.display,
            color = colors.onBackground,
        )
        if (liveClock.isNotBlank()) {
            Text(
                text = liveClock,
                style = ImmichTheme.typography.subtitle,
                color = colors.muted,
            )
        }
    }
}

private fun formatLiveHeaderClock(): String =
    LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm · EEE d MMM", Locale.getDefault()))
