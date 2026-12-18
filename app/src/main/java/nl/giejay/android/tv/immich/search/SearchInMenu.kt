package nl.giejay.android.tv.immich.search

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.components.tvSelectable
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

private val MENU_WIDTH = 370.dp
private val MENU_OFFSET_Y = 44.dp
private val MODE_ICON_SIZE = 14.dp
private val CARET_SIZE = 10.dp

/** The "Search in / Anything ▾" control at the start of the query field, with its mode menu. */
@Composable
internal fun SearchInButton(mode: PhotoSearchMode, onSelect: (PhotoSearchMode) -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    var wasOpen by remember { mutableStateOf(false) }
    val buttonFocus = remember { FocusRequester() }
    // Closing the popup window drops focus; hand it back so the D-pad is not left with nothing.
    LaunchedEffect(menuOpen) {
        if (menuOpen) wasOpen = true else if (wasOpen) buttonFocus.requestFocus()
    }
    val colors = ImmichTheme.colors
    Box {
        Row(
            modifier = Modifier
                .testTag("photo_search_in")
                .focusRequester(buttonFocus)
                .tvSelectable(
                    shape = ImmichTheme.shapes.row,
                    selected = menuOpen,
                    bordered = false,
                    focusBorderColor = colors.accent,
                    onClick = { menuOpen = true },
                )
                .background(colors.surfaceVariant)
                .padding(horizontal = ImmichTheme.spacing.sm, vertical = ImmichTheme.spacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xs),
        ) {
            Icon(painterResource(mode.icon), null, tint = colors.accent, modifier = Modifier.size(MODE_ICON_SIZE))
            Column {
                Text(
                    stringResource(R.string.search_in).uppercase(),
                    style = ImmichTheme.typography.caption,
                    color = colors.muted,
                    maxLines = 1,
                )
                Text(
                    stringResource(mode.title),
                    style = ImmichTheme.typography.label,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    maxLines = 1,
                )
            }
            Icon(
                painterResource(R.drawable.ic_bento_caret_down),
                null,
                tint = colors.muted,
                modifier = Modifier.size(CARET_SIZE),
            )
        }
        if (menuOpen) {
            SearchInMenu(
                current = mode,
                onSelect = { onSelect(it); menuOpen = false },
                onDismiss = { menuOpen = false },
            )
        }
    }
}

@Composable
private fun SearchInMenu(current: PhotoSearchMode, onSelect: (PhotoSearchMode) -> Unit, onDismiss: () -> Unit) {
    val offsetY = with(LocalDensity.current) { MENU_OFFSET_Y.roundToPx() }
    val currentFocus = remember { FocusRequester() }
    Popup(
        offset = IntOffset(0, offsetY),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        Column(
            modifier = Modifier
                .width(MENU_WIDTH)
                .semantics { testTagsAsResourceId = true }
                .background(ImmichTheme.colors.surfaceRaised, ImmichTheme.shapes.card)
                .border(1.dp, ImmichTheme.colors.border, ImmichTheme.shapes.card)
                .padding(ImmichTheme.spacing.xs),
            verticalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xxs),
        ) {
            PhotoSearchMode.entries.forEach { option ->
                SearchModeOption(
                    mode = option,
                    selected = option == current,
                    onClick = { onSelect(option) },
                    modifier = if (option == current) Modifier.focusRequester(currentFocus) else Modifier,
                )
            }
        }
        // Lands on the current mode, so OK straight away keeps it and Up/Down pick a neighbour.
        LaunchedEffect(Unit) { currentFocus.requestFocus() }
    }
}

@Composable
private fun SearchModeOption(mode: PhotoSearchMode, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val colors = ImmichTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("photo_search_mode_${mode.name}")
            .tvSelectable(
                shape = ImmichTheme.shapes.row,
                bordered = false,
                focusBorderColor = colors.accent,
                onClick = onClick,
            )
            .padding(horizontal = ImmichTheme.spacing.sm, vertical = ImmichTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.sm),
    ) {
        Icon(
            painterResource(mode.icon),
            null,
            tint = if (selected) colors.accent else colors.muted,
            modifier = Modifier.size(MODE_ICON_SIZE),
        )
        Column(Modifier.weight(1f)) {
            Text(stringResource(mode.title), style = ImmichTheme.typography.title, color = colors.onSurface)
            Text(stringResource(mode.description), style = ImmichTheme.typography.body, color = colors.muted)
        }
        if (selected) {
            Icon(
                painterResource(R.drawable.ic_bento_check),
                stringResource(R.string.search_mode_selected),
                tint = colors.accent,
                modifier = Modifier.size(MODE_ICON_SIZE),
            )
        }
    }
}
