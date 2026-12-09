package nl.giejay.android.tv.immich.search

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.components.TvChip
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

@Composable
internal fun SearchQueryField(
    filters: PhotoSearchFilters,
    firstFilterFocus: FocusRequester,
    onEdit: ((PhotoSearchFilters) -> PhotoSearchFilters) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ImmichTheme.colors.border, ImmichTheme.shapes.card)
            .padding(horizontal = ImmichTheme.spacing.md, vertical = ImmichTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.sm),
    ) {
        SearchQueryInput(filters.text, firstFilterFocus, onEdit, Modifier.weight(1f))
        SearchInMenu(filters.mode) { mode -> onEdit { it.copy(mode = mode) } }
    }
}

@Composable
private fun SearchQueryInput(
    value: String,
    firstFilterFocus: FocusRequester,
    onEdit: ((PhotoSearchFilters) -> PhotoSearchFilters) -> Unit,
    modifier: Modifier,
) {
    var editing by remember { mutableStateOf(false) }
    var queryFocused by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val finishEditing: () -> Unit = {
        editing = false
        keyboard?.hide()
    }
    BasicTextField(
        value = value,
        onValueChange = { text -> onEdit { it.copy(text = text) } },
        modifier = modifier
            .testTag("photo_search_query")
            .onFocusChanged { queryFocused = it.isFocused; if (!it.hasFocus) editing = false }
            .onPreviewKeyEvent {
                handleQueryKeyEvent(
                    it,
                    queryFocused,
                    editing,
                    firstFilterFocus,
                    focusManager,
                    keyboard,
                    finishEditing,
                    { editing = it },
                )
            },
        readOnly = !editing,
        singleLine = true,
        textStyle = ImmichTheme.typography.body.copy(color = ImmichTheme.colors.onSurface),
        cursorBrush = SolidColor(ImmichTheme.colors.accent),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { finishEditing() }),
        decorationBox = { innerTextField -> QueryDecoration(value, innerTextField) },
    )
}

@Composable
private fun QueryDecoration(value: String, innerTextField: @Composable () -> Unit) {
    Box(contentAlignment = Alignment.CenterStart) {
        if (value.isBlank()) {
            Text(
                stringResource(R.string.search_query),
                style = ImmichTheme.typography.body,
                color = ImmichTheme.colors.muted,
            )
        }
        innerTextField()
    }
}

@Composable
private fun SearchInMenu(mode: PhotoSearchMode, onSelect: (PhotoSearchMode) -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        TvChip(
            stringResource(R.string.search_in_value, stringResource(mode.title)),
            selected = menuOpen,
            onClick = { menuOpen = true },
            modifier = Modifier.widthIn(max = 280.dp).testTag("photo_search_in"),
        )
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            PhotoSearchMode.entries.forEach { option ->
                DropdownMenuItem(
                    text = { ModeOption(option) },
                    onClick = { onSelect(option); menuOpen = false },
                    modifier = Modifier.testTag("photo_search_mode_${option.name}"),
                )
            }
        }
    }
}

@Composable
private fun ModeOption(mode: PhotoSearchMode) {
    Column {
        Text(stringResource(mode.title))
        Text(stringResource(mode.example))
    }
}

private fun handleQueryKeyEvent(
    event: KeyEvent,
    queryFocused: Boolean,
    editing: Boolean,
    firstFilterFocus: FocusRequester,
    focusManager: androidx.compose.ui.focus.FocusManager,
    keyboard: androidx.compose.ui.platform.SoftwareKeyboardController?,
    finishEditing: () -> Unit,
    onEditingChange: (Boolean) -> Unit,
): Boolean {
    return if (queryFocused) {
        val direction = event.key.fieldNavigationDirection(editing)
        if (direction == null) handleQueryCenter(event, editing, keyboard, onEditingChange)
        else handleQueryNavigation(event, direction, firstFilterFocus, focusManager, finishEditing)
    } else {
        false
    }
}

private fun handleQueryNavigation(
    event: KeyEvent,
    direction: FocusDirection,
    firstFilterFocus: FocusRequester,
    focusManager: androidx.compose.ui.focus.FocusManager,
    finishEditing: () -> Unit,
): Boolean {
    if (event.type == KeyEventType.KeyDown) {
        val moved = (direction == FocusDirection.Down && firstFilterFocus.requestFocus()) ||
            focusManager.moveFocus(direction) || direction.sequentialFallback()?.let(focusManager::moveFocus) == true
        if (moved) finishEditing()
    }
    return true
}

private fun handleQueryCenter(
    event: KeyEvent,
    editing: Boolean,
    keyboard: androidx.compose.ui.platform.SoftwareKeyboardController?,
    onEditingChange: (Boolean) -> Unit,
): Boolean {
    if (event.key != Key.DirectionCenter && event.key != Key.Enter) return false
    if (event.type == KeyEventType.KeyUp) {
        if (editing) keyboard?.show() else onEditingChange(true)
    }
    return true
}

private fun Key.fieldNavigationDirection(editing: Boolean): FocusDirection? = when (this) {
    Key.DirectionUp -> FocusDirection.Up
    Key.DirectionDown -> FocusDirection.Down
    Key.DirectionLeft -> FocusDirection.Left.takeUnless { editing }
    Key.DirectionRight -> FocusDirection.Right.takeUnless { editing }
    else -> null
}

private fun FocusDirection.sequentialFallback(): FocusDirection? = when (this) {
    FocusDirection.Up -> FocusDirection.Previous
    FocusDirection.Down -> FocusDirection.Next
    else -> null
}
