package nl.giejay.android.tv.immich.timeline

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.api.model.Memory
import nl.giejay.android.tv.immich.api.util.ApiUtil
import nl.giejay.android.tv.immich.ui.components.ImmichAsyncImage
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
    neighbors: Map<String, TimelineFocusNeighbors>,
    cellRequesters: MutableMap<String, FocusRequester>,
    onCellFocus: (assetId: String, dayKey: String) -> Unit,
    onCellClick: (assetId: String) -> Unit,
    onCellKeyAction: (assetId: String, dayKey: String, action: TimelineFocusAction) -> Boolean,
) {
    Row(
        modifier = Modifier.testTag("timeline_row_${row.rowId}"),
        horizontalArrangement = Arrangement.spacedBy(gapDp),
    ) {
        row.cells.forEach { cell ->
            val requester = remember(cell.asset.id) { FocusRequester() }
            DisposableEffect(cell.asset.id, requester) {
                cellRequesters[cell.asset.id] = requester
                onDispose {
                    if (cellRequesters[cell.asset.id] === requester) {
                        cellRequesters.remove(cell.asset.id)
                    }
                }
            }
            MosaicCell(
                cell = cell,
                hostName = hostName,
                apiKey = apiKey,
                loadEdited = loadEdited,
                forceOriginalVideo = forceOriginalVideo,
                neighbor = neighbors[cell.asset.id],
                requester = requester,
                onFocus = { onCellFocus(cell.asset.id, cell.dayKey) },
                onClick = { onCellClick(cell.asset.id) },
                onKeyAction = { action -> onCellKeyAction(cell.asset.id, cell.dayKey, action) },
            )
        }
    }
}

@Composable
private fun MosaicCell(
    cell: TimelineMosaicCell,
    hostName: String,
    apiKey: String,
    loadEdited: Boolean,
    forceOriginalVideo: Boolean,
    neighbor: TimelineFocusNeighbors?,
    requester: FocusRequester,
    onFocus: () -> Unit,
    onClick: () -> Unit,
    onKeyAction: (TimelineFocusAction) -> Boolean,
) {
    val density = LocalDensity.current
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    val wDp = with(density) { cell.widthPx.toDp() }
    val hDp = with(density) { cell.heightPx.toDp() }
    var focused by remember(cell.asset.id) { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .testTag("timeline_cell_${cell.asset.id}")
            .width(wDp)
            .height(hDp)
            .focusRequester(requester)
            .onPreviewKeyEvent { event -> resolveCellKey(event, neighbor, onKeyAction) }
            .tvSelectable(
                shape = ImmichTheme.shapes.thumbnail,
                bordered = false,
                onFocusChanged = { isFocused ->
                    focused = isFocused
                    if (isFocused) onFocus()
                },
                onClick = onClick,
            )
            .background(colors.surface),
    ) {
        if (cell.asset.isImage) {
            ImmichAsyncImage(
                url = ApiUtil.getThumbnailUrl(hostName, cell.asset.id, "thumbnail", loadEdited),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            TimelineVideoPreviewTile(
                asset = cell.asset,
                hostName = hostName,
                apiKey = apiKey,
                loadEdited = loadEdited,
                forceOriginalVideo = forceOriginalVideo,
                isFocused = focused,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (cell.asset.isFavorite) {
            FavoriteCellBadge(modifier = Modifier.align(Alignment.TopEnd).padding(spacing.xs))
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

private fun resolveCellKey(
    event: KeyEvent,
    neighbor: TimelineFocusNeighbors?,
    onAction: (TimelineFocusAction) -> Boolean,
): Boolean {
    val keyCode = if (event.type == KeyEventType.KeyDown) toDpadKeyCode(event.key) else null
    val action = keyCode?.let { TimelineFocusActions.resolve(it, neighbor) }
    return action != null && action != TimelineFocusAction.Ignore && onAction(action)
}

private fun toDpadKeyCode(key: Key): Int? = when (key) {
    Key.DirectionLeft -> android.view.KeyEvent.KEYCODE_DPAD_LEFT
    Key.DirectionRight -> android.view.KeyEvent.KEYCODE_DPAD_RIGHT
    Key.DirectionUp -> android.view.KeyEvent.KEYCODE_DPAD_UP
    Key.DirectionDown -> android.view.KeyEvent.KEYCODE_DPAD_DOWN
    else -> null
}
