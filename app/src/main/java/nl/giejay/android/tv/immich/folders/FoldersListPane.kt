package nl.giejay.android.tv.immich.folders

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.components.ImmichAsyncImage
import nl.giejay.android.tv.immich.ui.components.focusEntryTarget
import nl.giejay.android.tv.immich.ui.components.tvSelectable
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

private const val LIST_WIDTH_DP = 250
private const val COVER_DP = 44
private const val COVER_GLYPH_DP = 22
private const val ROW_CHEVRON_DP = 16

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
    Column(
        modifier = Modifier
            .width(LIST_WIDTH_DP.dp)
            .fillMaxHeight()
            // Without this, left from the preview lands on the row at the same height, and focusing a
            // row switches the preview to that folder.
            .focusEntryTarget { state.previewedRow(rowRequesters, upRequester) },
    ) {
        SubfoldersHeading(state.subfolders.size)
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
                        subtitle = null,
                        thumbnailUrl = null,
                        glyphRes = R.drawable.ic_bento_back,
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
                    subtitle = folder.countsLabel(),
                    thumbnailUrl = folder.thumbnailUrl,
                    glyphRes = R.drawable.ic_bento_folders,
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

/** `SUBFOLDERS · N`, or the empty-level message when there is nothing below this folder. */
@Composable
private fun SubfoldersHeading(subfolderCount: Int) {
    val spacing = ImmichTheme.spacing
    Text(
        // The design sets these section labels in small caps; the words stay translated.
        text = stringResource(R.string.folders_subfolders, subfolderCount).uppercase(),
        style = ImmichTheme.typography.label,
        color = ImmichTheme.colors.muted,
        letterSpacing = 1.sp,
        modifier = Modifier.padding(horizontal = spacing.sm),
    )
    Spacer(modifier = Modifier.height(spacing.xs))
    if (subfolderCount == 0) {
        Text(
            text = stringResource(R.string.folders_no_subfolders),
            style = ImmichTheme.typography.body,
            color = ImmichTheme.colors.muted,
            modifier = Modifier.padding(horizontal = spacing.sm, vertical = spacing.xs),
        )
    }
}

/** "24 photos · 2 videos", "11 photos", "15 subfolders" or "Empty · 0 photos"; `null` until the counts are known. */
@Composable
internal fun FolderRow.countsLabel(): String? {
    if (!hasCounts) return null
    val photos = pluralStringResource(R.plurals.folders_photo_count, photoCount, photoCount)
    val videos = pluralStringResource(R.plurals.folders_video_count, videoCount, videoCount)
    val subfolders = if (subfolderCount > 0) {
        pluralStringResource(R.plurals.folders_subfolder_count, subfolderCount, subfolderCount)
    } else {
        null
    }
    return when {
        photoCount == 0 && videoCount == 0 && subfolders != null -> subfolders
        photoCount == 0 && videoCount == 0 -> stringResource(R.string.folders_row_empty)
        videoCount == 0 -> photos
        photoCount == 0 -> videos
        else -> stringResource(R.string.folders_row_counts, photos, videos)
    }
}

@Composable
private fun FolderListRow(
    label: String,
    subtitle: String?,
    thumbnailUrl: String?,
    glyphRes: Int,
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
                shape = ImmichTheme.shapes.row,
                selected = selected,
                bordered = false,
                onFocusChanged = { if (it) onFocus() },
                onClick = onClick,
            )
            .background(if (selected) colors.surfaceVariant else colors.surface)
            .padding(horizontal = spacing.sm, vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        FolderCover(thumbnailUrl = thumbnailUrl, glyphRes = glyphRes)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = ImmichTheme.typography.subtitle,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = ImmichTheme.typography.caption,
                    color = colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (selected) {
            Icon(
                painter = painterResource(R.drawable.ic_bento_chevron_right),
                contentDescription = null,
                tint = colors.muted,
                modifier = Modifier.size(ROW_CHEVRON_DP.dp),
            )
        }
    }
}

/**
 * The folder's first photo, with its glyph underneath: an empty folder — or one whose cover has not
 * loaded yet — shows the glyph instead of an empty square, as the design's `raw` row does.
 */
@Composable
private fun FolderCover(thumbnailUrl: String?, glyphRes: Int) {
    Box(
        modifier = Modifier
            .size(COVER_DP.dp)
            .clip(ImmichTheme.shapes.thumbnail)
            .background(ImmichTheme.colors.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(glyphRes),
            contentDescription = null,
            tint = ImmichTheme.colors.muted,
            modifier = Modifier.size(COVER_GLYPH_DP.dp),
        )
        if (thumbnailUrl != null) {
            // Transparent fallback, so the glyph stays visible until the cover photo arrives (and
            // in previews or tests, where there is no network at all).
            ImmichAsyncImage(
                url = thumbnailUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                fallbackColor = Color.Transparent,
            )
        }
    }
}
