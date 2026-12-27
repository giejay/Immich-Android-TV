package nl.giejay.android.tv.immich.timeline

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.api.model.Memory
import nl.giejay.android.tv.immich.api.model.TimelineAsset
import nl.giejay.android.tv.immich.api.util.ApiUtil
import nl.giejay.android.tv.immich.ui.components.ImmichAsyncImage
import nl.giejay.android.tv.immich.ui.components.mosaic.MosaicNeighbors
import nl.giejay.android.tv.immich.ui.components.mosaic.MosaicRow
import nl.giejay.android.tv.immich.ui.components.tvSelectable
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme
import java.time.Year

private const val MEMORY_CARD_WIDTH_DP = 180
private const val MEMORY_CARD_HEIGHT_DP = 104
private const val FAVORITE_BADGE_DP = 12

@Composable
internal fun TimelineMemoriesRow(
    memories: List<Memory>,
    hostName: String,
    loadEdited: Boolean,
    memoryRequesters: MutableMap<String, FocusRequester>,
    onMemoryFocused: (String) -> Unit,
    onMemoryClicked: (String) -> Unit,
    onExitDown: () -> Boolean,
    onExitRight: () -> Boolean,
) {
    val spacing = ImmichTheme.spacing
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("timeline_memories_row"),
        contentPadding = PaddingValues(
            start = spacing.xs,
            end = spacing.sm,
            top = spacing.xs,
            bottom = spacing.xs,
        ),
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        itemsIndexed(memories, key = { _, memory -> memory.id }) { index, memory ->
            val requester = remember(memory.id) { FocusRequester() }
            DisposableEffect(memory.id, requester) {
                memoryRequesters[memory.id] = requester
                onDispose {
                    if (memoryRequesters[memory.id] === requester) {
                        memoryRequesters.remove(memory.id)
                    }
                }
            }
            MemoryCard(
                memory = memory,
                hostName = hostName,
                loadEdited = loadEdited,
                onFocus = { onMemoryFocused(memory.id) },
                onClick = { onMemoryClicked(memory.id) },
                modifier = Modifier
                    .focusRequester(requester)
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when {
                            event.key == Key.DirectionDown -> onExitDown()
                            event.key == Key.DirectionRight && index == memories.lastIndex -> onExitRight()
                            else -> false
                        }
                    },
            )
        }
    }
}

@Composable
private fun MemoryCard(
    memory: Memory,
    hostName: String,
    loadEdited: Boolean,
    onFocus: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    val coverId = memory.assets.firstOrNull()?.id
    val years = remember(memory.data.year) { MemoryLabels.yearsAgo(Year.now().value, memory.data.year) }
    val label = pluralStringResource(R.plurals.years_ago, years, years)

    Box(
        modifier = modifier
            .testTag("timeline_memory_${memory.id}")
            .width(MEMORY_CARD_WIDTH_DP.dp)
            .height(MEMORY_CARD_HEIGHT_DP.dp)
            .tvSelectable(
                shape = ImmichTheme.shapes.card,
                bordered = false,
                onFocusChanged = { focused -> if (focused) onFocus() },
                onClick = onClick,
            )
            .background(colors.surface),
    ) {
        ImmichAsyncImage(
            url = ApiUtil.getThumbnailUrl(hostName, coverId, "thumbnail", loadEdited),
            contentDescription = label,
            fallbackLabel = label,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color.Transparent, colors.scrim))),
        )
        Text(
            text = label,
            style = ImmichTheme.typography.label,
            color = colors.onSurface,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(spacing.sm),
        )
    }
}

@Composable
internal fun TimelineMosaicRow(
    row: TimelineMosaicItem.Row,
    hostName: String,
    apiKey: String,
    loadEdited: Boolean,
    forceOriginalVideo: Boolean,
    gapDp: Dp,
    neighbors: Map<String, MosaicNeighbors>,
    cellRequesters: MutableMap<String, FocusRequester>,
    onCellFocus: (assetId: String, dayKey: String) -> Unit,
    onCellClick: (assetId: String) -> Unit,
    onCellKeyAction: (assetId: String, dayKey: String, action: TimelineFocusAction) -> Boolean,
) {
    MosaicRow(
        cells = row.cells,
        gap = gapDp,
        requesters = cellRequesters,
        onDpad = { cell, keyCode ->
            val action = TimelineFocusActions.resolve(keyCode, neighbors[cell.id])
            action != TimelineFocusAction.Ignore && onCellKeyAction(cell.id, row.dayKey, action)
        },
        modifier = Modifier.testTag("timeline_row_${row.rowId}"),
    ) { cell, modifier ->
        TimelineTile(
            asset = cell.item,
            hostName = hostName,
            apiKey = apiKey,
            loadEdited = loadEdited,
            forceOriginalVideo = forceOriginalVideo,
            onFocus = { onCellFocus(cell.id, row.dayKey) },
            onClick = { onCellClick(cell.id) },
            modifier = modifier,
        )
    }
}

@Composable
private fun TimelineTile(
    asset: TimelineAsset,
    hostName: String,
    apiKey: String,
    loadEdited: Boolean,
    forceOriginalVideo: Boolean,
    onFocus: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember(asset.id) { mutableStateOf(false) }

    Box(
        modifier = modifier
            .testTag("timeline_cell_${asset.id}")
            .tvSelectable(
                shape = ImmichTheme.shapes.thumbnail,
                bordered = false,
                onFocusChanged = { isFocused ->
                    focused = isFocused
                    if (isFocused) onFocus()
                },
                onClick = onClick,
            )
            .background(ImmichTheme.colors.surface),
    ) {
        if (asset.isImage) {
            ImmichAsyncImage(
                url = ApiUtil.getThumbnailUrl(hostName, asset.id, "thumbnail", loadEdited),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            TimelineVideoPreviewTile(
                asset = asset,
                hostName = hostName,
                apiKey = apiKey,
                loadEdited = loadEdited,
                forceOriginalVideo = forceOriginalVideo,
                isFocused = focused,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (asset.isFavorite) {
            FavoriteCellBadge(modifier = Modifier.align(Alignment.TopEnd).padding(ImmichTheme.spacing.xs))
        }
    }
}

@Composable
private fun FavoriteCellBadge(modifier: Modifier = Modifier) {
    val colors = ImmichTheme.colors
    Box(
        modifier = modifier
            .clip(ImmichTheme.shapes.pill)
            .background(colors.scrim)
            .padding(ImmichTheme.spacing.xxs),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_bento_star),
            contentDescription = stringResource(R.string.asset_badge_favorite),
            tint = colors.accent,
            modifier = Modifier.size(FAVORITE_BADGE_DP.dp),
        )
    }
}
