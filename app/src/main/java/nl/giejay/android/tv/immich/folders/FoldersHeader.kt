package nl.giejay.android.tv.immich.folders

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.components.BentoSwitch
import nl.giejay.android.tv.immich.ui.components.TvPillButton
import nl.giejay.android.tv.immich.ui.components.tvSelectable
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

private const val CRUMB_CHEVRON_DP = 14

/** Title, breadcrumb pills and the folder actions; the design's "Folders" header row. */
@Composable
internal fun FoldersHeader(
    state: FoldersUiState,
    playRequester: FocusRequester,
    onAction: (FoldersAction) -> Unit,
    onPlayFolder: () -> Unit,
) {
    val spacing = ImmichTheme.spacing
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Text(
            text = stringResource(R.string.folders),
            style = ImmichTheme.typography.display,
            color = ImmichTheme.colors.onBackground,
        )
        if (state.breadcrumbs.isEmpty()) {
            Spacer(modifier = Modifier.weight(1f))
        } else {
            Breadcrumbs(
                state = state,
                onAction = onAction,
                modifier = Modifier.weight(1f),
            )
        }
        IncludeSubfoldersChip(
            checked = state.includeSubfolders,
            onToggle = { onAction(FoldersAction.ToggleIncludeSubfolders) },
        )
        TvPillButton(
            label = stringResource(R.string.folders_play),
            emphasized = true,
            enabled = state.canPlay,
            leadingIcon = R.drawable.ic_bento_play,
            onClick = onPlayFolder,
            modifier = Modifier
                .focusRequester(playRequester)
                .testTag("folders_play"),
        )
    }
}

@Composable
private fun Breadcrumbs(
    state: FoldersUiState,
    onAction: (FoldersAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = ImmichTheme.spacing
    LazyRow(
        modifier = modifier.testTag("folder_breadcrumbs"),
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        itemsIndexed(state.breadcrumbs, key = { _, crumb -> crumb.path }) { index, crumb ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                CrumbPill(
                    label = crumb.name,
                    current = crumb.path == state.currentPath,
                    onClick = { onAction(FoldersAction.NavigateTo(crumb.path)) },
                    modifier = Modifier.testTag("folder_crumb_${crumb.path}"),
                )
                // The design separates the path with chevrons, not with a gap between pills.
                if (index < state.breadcrumbs.lastIndex) {
                    Icon(
                        painter = painterResource(R.drawable.ic_bento_chevron_right),
                        contentDescription = null,
                        tint = ImmichTheme.colors.muted,
                        modifier = Modifier.size(CRUMB_CHEVRON_DP.dp),
                    )
                }
            }
        }
    }
}

/**
 * One breadcrumb segment. Deliberately not a [TvChip]: a selected chip turns bright white, which
 * reads as an active filter. The design keeps every segment calm and marks the current one with a
 * slightly raised fill instead.
 */
@Composable
private fun CrumbPill(
    label: String,
    current: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = ImmichTheme.spacing
    val colors = ImmichTheme.colors
    Text(
        text = label,
        style = ImmichTheme.typography.label,
        color = if (current) colors.onSurface else colors.muted,
        modifier = modifier
            .tvSelectable(shape = ImmichTheme.shapes.pill, selected = current, onClick = onClick)
            .background(if (current) colors.surfaceVariant else colors.surface)
            .padding(horizontal = spacing.md, vertical = spacing.xs),
    )
}

@Composable
private fun IncludeSubfoldersChip(checked: Boolean, onToggle: () -> Unit) {
    val spacing = ImmichTheme.spacing
    val colors = ImmichTheme.colors
    Row(
        modifier = Modifier
            .tvSelectable(shape = ImmichTheme.shapes.pill, selected = checked, onClick = onToggle)
            .background(if (checked) colors.surfaceVariant else colors.surface)
            .padding(horizontal = spacing.sm, vertical = spacing.xs)
            .testTag("folders_include_subfolders"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Text(
            text = stringResource(R.string.folders_include_subfolders),
            style = ImmichTheme.typography.label,
            color = colors.onSurface,
        )
        BentoSwitch(checked = checked)
    }
}

/** Small-caps section label, e.g. `PREVIEW · LONGS PEAK`. */
@Composable
internal fun Overline(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        style = ImmichTheme.typography.label,
        color = ImmichTheme.colors.muted,
        letterSpacing = 1.sp,
        maxLines = 1,
        modifier = modifier,
    )
}
