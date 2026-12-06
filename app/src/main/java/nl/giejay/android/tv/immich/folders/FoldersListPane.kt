package nl.giejay.android.tv.immich.folders

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.components.tvSelectable
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

private const val LIST_WIDTH_DP = 280
private const val FOLDER_ICON_DP = 36

/** Left pane of [FoldersScreen]: the "Up to …" row plus the subfolders of the open folder. */
@Composable
internal fun FoldersListPane(
    state: FoldersUiState,
    listState: LazyListState,
    rowRequesters: MutableMap<String, FocusRequester>,
    upRequester: FocusRequester,
    onAction: (FoldersAction) -> Unit,
) {
    val spacing = ImmichTheme.spacing
    Column(modifier = Modifier.width(LIST_WIDTH_DP.dp).fillMaxHeight()) {
        Text(
            text = stringResource(R.string.folders_subfolders, state.subfolders.size),
            style = ImmichTheme.typography.caption,
            color = ImmichTheme.colors.muted,
            modifier = Modifier.padding(horizontal = spacing.sm),
        )
        Spacer(modifier = Modifier.height(spacing.xs))
        if (state.subfolders.isEmpty()) {
            Text(
                text = stringResource(R.string.folders_no_subfolders),
                style = ImmichTheme.typography.body,
                color = ImmichTheme.colors.muted,
                modifier = Modifier.padding(horizontal = spacing.sm, vertical = spacing.xs),
            )
        }
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .testTag("folders_list"),
            verticalArrangement = Arrangement.spacedBy(spacing.xxs),
        ) {
            if (state.breadcrumbs.isNotEmpty()) {
                item(key = "folder_up") {
                    FolderListRow(
                        label = stringResource(
                            R.string.folders_up_to,
                            state.parentName.ifBlank { stringResource(R.string.folders_all) },
                        ),
                        iconRes = R.drawable.folder_up,
                        selected = state.focusedFolderPath == null,
                        onClick = { onAction(FoldersAction.StepUp) },
                        onFocus = { onAction(FoldersAction.FocusFolder(null)) },
                        modifier = Modifier
                            .focusRequester(upRequester)
                            .testTag("folder_up"),
                    )
                }
            }
            items(state.subfolders, key = { it.fullPath }) { folder ->
                val requester = rowRequesters.getOrPut(folder.fullPath) { FocusRequester() }
                FolderListRow(
                    label = folder.name,
                    iconRes = R.drawable.folder,
                    selected = folder.fullPath == state.focusedFolderPath,
                    onClick = { onAction(FoldersAction.OpenFolder(folder.fullPath)) },
                    onFocus = { onAction(FoldersAction.FocusFolder(folder.fullPath)) },
                    modifier = Modifier
                        .focusRequester(requester)
                        .testTag("folder_row_${folder.fullPath}"),
                )
            }
        }
    }
}

@Composable
private fun FolderListRow(
    label: String,
    iconRes: Int,
    selected: Boolean,
    onClick: () -> Unit,
    onFocus: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    Row(
        modifier = modifier
            .fillMaxWidth()
            .tvSelectable(
                shape = ImmichTheme.shapes.chip,
                selected = selected,
                onFocusChanged = { if (it) onFocus() },
                onClick = onClick,
            )
            .background(if (selected) colors.surfaceVariant else colors.surface)
            .padding(horizontal = spacing.sm, vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Image(
            painter = painterResource(iconRes),
            contentDescription = null,
            modifier = Modifier.size(FOLDER_ICON_DP.dp),
        )
        Text(
            text = label,
            style = ImmichTheme.typography.body,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
