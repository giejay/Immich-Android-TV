package nl.giejay.android.tv.immich.search

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

private val SEARCH_ICON_SIZE = 16.dp

/**
 * The query bar: Search in on the left, the text in the middle and a quiet "Searches as you type"
 * note on the right. The whole bar takes the accent outline while any part of it has focus.
 */
@Composable
internal fun SearchQueryField(
    filters: PhotoSearchFilters,
    firstFilterFocus: FocusRequester,
    onEdit: ((PhotoSearchFilters) -> PhotoSearchFilters) -> Unit,
) {
    val colors = ImmichTheme.colors
    var hasFocus by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { hasFocus = it.hasFocus }
            .background(colors.surface, ImmichTheme.shapes.card)
            .border(
                if (hasFocus) ImmichTheme.tokens.focus.borderWidth else 1.dp,
                if (hasFocus) colors.accent else colors.border,
                ImmichTheme.shapes.card,
            )
            .padding(ImmichTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.sm),
    ) {
        SearchInButton(filters.mode) { mode -> onEdit { it.copy(mode = mode) } }
        Icon(
            painterResource(R.drawable.ic_bento_search),
            contentDescription = null,
            tint = colors.muted,
            modifier = Modifier.size(SEARCH_ICON_SIZE),
        )
        SearchQueryInput(filters.text, stringResource(filters.mode.hint), firstFilterFocus, onEdit, Modifier.weight(1f))
        Text(
            stringResource(R.string.search_as_you_type),
            style = ImmichTheme.typography.caption,
            color = colors.muted,
            maxLines = 1,
            modifier = Modifier.padding(end = ImmichTheme.spacing.sm),
        )
    }
}

@Composable
private fun SearchQueryInput(
    value: String,
    hint: String,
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
        textStyle = ImmichTheme.typography.subtitle.copy(color = ImmichTheme.colors.onSurface),
        cursorBrush = SolidColor(ImmichTheme.colors.accent),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { finishEditing() }),
        decorationBox = { innerTextField -> QueryDecoration(value, hint, innerTextField) },
    )
}

@Composable
private fun QueryDecoration(value: String, hint: String, innerTextField: @Composable () -> Unit) {
    Box(contentAlignment = Alignment.CenterStart) {
        if (value.isBlank()) {
            Text(
                hint,
                style = ImmichTheme.typography.subtitle,
                color = ImmichTheme.colors.muted,
                maxLines = 1,
            )
        }
        innerTextField()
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
