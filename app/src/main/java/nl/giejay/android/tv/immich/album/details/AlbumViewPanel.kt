package nl.giejay.android.tv.immich.album.details

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import nl.giejay.android.tv.immich.shared.prefs.PhotoLayout
import nl.giejay.android.tv.immich.shared.prefs.PhotosOrder
import nl.giejay.android.tv.immich.ui.components.TvSegmentedControl
import nl.giejay.android.tv.immich.ui.components.TvToggleRow
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

private val PANEL_MIN_WIDTH = 390.dp
private val PANEL_ELEVATION = 16.dp
private val SORT_CHOICES = listOf(PhotosOrder.OLDEST_NEWEST, PhotosOrder.NEWEST_OLDEST, PhotosOrder.RANDOM)

/** Whether the View panel is open, and the button it opens from and hands the focus back to. */
@Stable
internal class AlbumViewPanelState {
    val buttonRequester = FocusRequester()

    /** Where the View button is in the window; the panel opens right below it. */
    var buttonBounds by mutableStateOf(IntRect.Zero)
    var isOpen by mutableStateOf(false)
        private set
    var wasOpened = false
        private set

    fun open() {
        wasOpened = true
        isOpen = true
    }

    fun close() {
        isOpen = false
    }
}

/**
 * Everything that decides which photos of the album are shown and how, opened from the View button.
 * Changes apply straight away behind the panel; Back closes it.
 */
@Composable
internal fun AlbumViewPanel(
    state: AlbumDetailsUiState,
    panel: AlbumViewPanelState,
    onAction: (AlbumDetailsAction) -> Unit,
) {
    val gap = with(LocalDensity.current) { ImmichTheme.spacing.xs.roundToPx() }
    val initialFocus = remember { FocusRequester() }
    Popup(
        popupPositionProvider = remember(panel.buttonBounds, gap) { BelowButton(panel.buttonBounds, gap) },
        onDismissRequest = panel::close,
        properties = PopupProperties(focusable = true),
    ) {
        Column(
            modifier = Modifier
                // The popup is its own window, so e2e tests only see its tags when it opts in again.
                .semantics { testTagsAsResourceId = true }
                .testTag("album_view_panel")
                .shadow(PANEL_ELEVATION, ImmichTheme.shapes.dialog)
                .background(ImmichTheme.colors.surfaceRaised, ImmichTheme.shapes.dialog)
                .border(1.dp, ImmichTheme.colors.border, ImmichTheme.shapes.dialog)
                .padding(ImmichTheme.spacing.sm)
                .widthIn(min = PANEL_MIN_WIDTH)
                .width(IntrinsicSize.Max),
            verticalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xxs),
        ) {
            AlbumViewOptions(state, initialFocus, onAction)
        }
        LaunchedEffect(Unit) { initialFocus.requestFocus() }
    }
}

@Composable
private fun AlbumViewOptions(
    state: AlbumDetailsUiState,
    initialFocus: FocusRequester,
    onAction: (AlbumDetailsAction) -> Unit,
) {
    ChoiceRow(stringResource(R.string.album_view_sort)) {
        TvSegmentedControl(
            options = SORT_CHOICES,
            selected = state.sortOrder,
            labelProvider = { stringResource(it.titleRes) },
            onSelect = { onAction(AlbumDetailsAction.SelectSort(it)) },
            optionModifier = { order ->
                val tagged = Modifier.testTag("album_sort_${order.name}")
                if (order == state.sortOrder) tagged.focusRequester(initialFocus) else tagged
            },
        )
    }
    TvToggleRow(
        title = stringResource(R.string.album_view_group_by_day),
        summary = null,
        checked = state.groupByDay,
        enabled = state.hasDays,
        onToggle = { onAction(AlbumDetailsAction.ToggleGroupByDay) },
        modifier = Modifier.testTag("album_group_by_day"),
    )
    ChoiceRow(stringResource(R.string.album_view_layout)) {
        TvSegmentedControl(
            options = PhotoLayout.entries,
            selected = state.photoLayout,
            labelProvider = { stringResource(it.titleRes) },
            onSelect = { onAction(AlbumDetailsAction.SelectPhotoLayout(it)) },
            optionModifier = { Modifier.testTag("album_layout_${it.name}") },
        )
    }
    ChoiceRow(stringResource(R.string.album_view_show)) {
        TvSegmentedControl(
            options = ContentType.entries,
            selected = state.contentType,
            labelProvider = { stringResource(it.titleRes) },
            onSelect = { onAction(AlbumDetailsAction.SelectContentType(it)) },
            optionModifier = { Modifier.testTag("album_show_${it.name}") },
        )
    }
    TvToggleRow(
        title = stringResource(R.string.album_view_only_favorites),
        summary = null,
        checked = state.favoritesOnly,
        onToggle = { onAction(AlbumDetailsAction.ToggleFavoritesOnly) },
        modifier = Modifier.testTag("album_only_favorites"),
    )
}

@Composable
private fun ChoiceRow(title: String, choices: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ImmichTheme.spacing.md, vertical = ImmichTheme.spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = ImmichTheme.typography.body,
            color = ImmichTheme.colors.onSurface,
            maxLines = 1,
            modifier = Modifier.padding(end = ImmichTheme.spacing.xl),
        )
        choices()
    }
}

/** Left-aligned below the button, moved back inside the window when the panel would stick out. */
internal class BelowButton(private val button: IntRect, private val gap: Int) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset = IntOffset(
        x = button.left.coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0)),
        y = (button.bottom + gap).coerceIn(0, (windowSize.height - popupContentSize.height).coerceAtLeast(0)),
    )
}
