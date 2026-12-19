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
import androidx.compose.ui.graphics.Color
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
private const val FOCUSED_FILL_ALPHA = 0.08f

/** What the text input is doing, which decides how loudly the bar shows it. */
internal enum class QueryInputState { IDLE, FOCUSED, EDITING }

internal fun queryInputState(focused: Boolean, editing: Boolean): QueryInputState = when {
    !focused -> QueryInputState.IDLE
    editing -> QueryInputState.EDITING
    else -> QueryInputState.FOCUSED
}

/**
 * The query bar: Search in on the left, the text in the middle and a note on the right.
 * Only the text input lights the bar up: on TV, focus alone does not open the keyboard, so a
 * focused input tints the bar and tells the viewer to press OK to type. Search in has its own ring.
 */
@Composable
internal fun SearchQueryField(
    filters: PhotoSearchFilters,
    firstFilterFocus: FocusRequester,
    onEdit: ((PhotoSearchFilters) -> PhotoSearchFilters) -> Unit,
) {
    val colors = ImmichTheme.colors
    var inputFocused by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    val inputState = queryInputState(inputFocused, editing)
    val active = inputState != QueryInputState.IDLE
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface, ImmichTheme.shapes.card)
            .background(
                if (active) colors.accent.copy(alpha = FOCUSED_FILL_ALPHA) else Color.Transparent,
                ImmichTheme.shapes.card,
            )
            .border(
                if (active) ImmichTheme.tokens.focus.borderWidth else 1.dp,
                if (active) colors.accent else colors.border,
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
            tint = if (active) colors.accent else colors.muted,
            modifier = Modifier.size(SEARCH_ICON_SIZE),
        )
        SearchQueryInput(
            value = filters.text,
            hint = stringResource(filters.mode.hint),
            editing = editing,
            onFocusedChange = { inputFocused = it },
            onEditingChange = { editing = it },
            firstFilterFocus = firstFilterFocus,
            onEdit = onEdit,
            modifier = Modifier.weight(1f),
        )
        QueryTrailingNote(inputState)
    }
}

/** "OK to type" while the input waits for the viewer; the quiet "Searches as you type" otherwise. */
@Composable
private fun QueryTrailingNote(inputState: QueryInputState) {
    val colors = ImmichTheme.colors
    if (inputState == QueryInputState.FOCUSED) {
        Row(
            modifier = Modifier.testTag("photo_search_type_hint").padding(end = ImmichTheme.spacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xxs),
        ) {
            Text(
                stringResource(R.string.search_key_ok),
                style = ImmichTheme.typography.caption,
                color = colors.onAccent,
                maxLines = 1,
                modifier = Modifier
                    .background(colors.accent, ImmichTheme.shapes.chip)
                    .padding(horizontal = ImmichTheme.spacing.xs, vertical = 2.dp),
            )
            Text(
                stringResource(R.string.search_press_ok_to_type),
                style = ImmichTheme.typography.caption,
                color = colors.onSurface,
                maxLines = 1,
            )
        }
    } else {
        Text(
            stringResource(R.string.search_as_you_type),
            style = ImmichTheme.typography.caption,
            color = if (inputState == QueryInputState.EDITING) colors.accent else colors.muted,
            maxLines = 1,
            modifier = Modifier.padding(end = ImmichTheme.spacing.sm),
        )
    }
}

@Composable
private fun SearchQueryInput(
    value: String,
    hint: String,
    editing: Boolean,
    onFocusedChange: (Boolean) -> Unit,
    onEditingChange: (Boolean) -> Unit,
    firstFilterFocus: FocusRequester,
    onEdit: ((PhotoSearchFilters) -> PhotoSearchFilters) -> Unit,
    modifier: Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val finishEditing: () -> Unit = {
        onEditingChange(false)
        keyboard?.hide()
    }
    BasicTextField(
        value = value,
        onValueChange = { text -> onEdit { it.copy(text = text) } },
        modifier = modifier
            .testTag("photo_search_query")
            .onFocusChanged {
                focused = it.isFocused
                onFocusedChange(it.isFocused)
                if (!it.hasFocus) onEditingChange(false)
            }
            .onPreviewKeyEvent {
                handleQueryKeyEvent(
                    it,
                    focused,
                    editing,
                    firstFilterFocus,
                    focusManager,
                    keyboard,
                    finishEditing,
                    onEditingChange,
                )
            },
        readOnly = !editing,
        singleLine = true,
        textStyle = ImmichTheme.typography.subtitle.copy(color = ImmichTheme.colors.onSurface),
        cursorBrush = SolidColor(ImmichTheme.colors.accent),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { finishEditing() }),
        decorationBox = { innerTextField -> QueryDecoration(value, hint, focused, innerTextField) },
    )
}

@Composable
private fun QueryDecoration(
    value: String,
    hint: String,
    focused: Boolean,
    innerTextField: @Composable () -> Unit,
) {
    Box(contentAlignment = Alignment.CenterStart) {
        if (value.isBlank()) {
            Text(
                hint,
                style = ImmichTheme.typography.subtitle,
                color = if (focused) ImmichTheme.colors.onSurface else ImmichTheme.colors.muted,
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
