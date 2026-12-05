package nl.giejay.android.tv.immich.search

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import nl.giejay.android.tv.immich.R

@Composable
internal fun SearchQueryField(
    filters: PhotoSearchFilters,
    firstFilterFocus: FocusRequester,
    onEdit: ((PhotoSearchFilters) -> PhotoSearchFilters) -> Unit,
) {
    val label = if (filters.mode == PhotoSearchMode.CONTEXT) R.string.search_query else filters.mode.title
    SearchField(
        filters.text, label, Modifier.testTag("photo_search_query"),
        moveDown = { firstFilterFocus.requestFocus() },
    ) { text -> onEdit { it.copy(text = text) } }
}

@Composable
internal fun SearchField(
    value: String,
    @StringRes label: Int,
    modifier: Modifier = Modifier,
    moveDown: (() -> Boolean)? = null,
    onEdit: (String) -> Unit,
) {
    var editing by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val finishEditing = {
        editing = false
        keyboard?.hide()
    }
    OutlinedTextField(
        value = value,
        onValueChange = onEdit,
        label = { Text(stringResource(label)) },
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { if (!it.hasFocus) editing = false }
            .onPreviewKeyEvent { event ->
                val direction = event.key.fieldNavigationDirection(editing)
                when {
                    direction != null -> {
                        if (event.type == KeyEventType.KeyDown) {
                            val moved = (direction == FocusDirection.Down && moveDown?.invoke() == true) ||
                                focusManager.moveFocus(direction) ||
                                direction.sequentialFallback()?.let(focusManager::moveFocus) == true
                            if (moved) finishEditing()
                        }
                        true
                    }
                    event.key == Key.DirectionCenter || event.key == Key.Enter -> {
                        if (event.type == KeyEventType.KeyUp) {
                            if (editing) keyboard?.show() else editing = true
                        }
                        true
                    }
                    else -> false
                }
            },
        readOnly = !editing,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { finishEditing() }),
        singleLine = true,
    )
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
