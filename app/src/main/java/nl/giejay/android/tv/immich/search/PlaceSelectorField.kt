package nl.giejay.android.tv.immich.search

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.components.TvChip
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

@Composable
internal fun PlaceSelectorField(
    field: PlaceField,
    selectedValue: String,
    active: Boolean,
    query: String,
    enabled: Boolean,
    focusRequester: FocusRequester,
    modifier: Modifier,
    onFocus: () -> Unit,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val borderColor = if (focused && enabled) ImmichTheme.colors.accent else ImmichTheme.colors.border

    Column(modifier) {
        Text(
            stringResource(field.titleRes),
            style = ImmichTheme.typography.caption,
            color = ImmichTheme.colors.muted,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .border(2.dp, borderColor, RoundedCornerShape(8.dp))
                .padding(horizontal = ImmichTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xs),
        ) {
            PlaceFieldTextInput(
                field = field,
                selectedValue = selectedValue,
                active = active,
                query = query,
                enabled = enabled,
                focusRequester = focusRequester,
                modifier = Modifier.weight(1f),
                onFocus = onFocus,
                onFocusedChange = { focused = it },
                onQueryChange = onQueryChange,
            )
            if (selectedValue.isNotBlank()) ClearPlaceValueButton(field, onClear)
        }
    }
}

@Composable
private fun PlaceFieldTextInput(
    field: PlaceField,
    selectedValue: String,
    active: Boolean,
    query: String,
    enabled: Boolean,
    focusRequester: FocusRequester,
    modifier: Modifier,
    onFocus: () -> Unit,
    onFocusedChange: (Boolean) -> Unit,
    onQueryChange: (String) -> Unit,
) {
    var editing by remember(field) { mutableStateOf(false) }
    var hasFocus by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val value = if (editing || (active && query.isNotBlank())) query else selectedValue

    BasicTextField(
        value = value,
        onValueChange = onQueryChange,
        modifier = modifier
            .fillMaxHeight()
            .focusRequester(focusRequester)
            .onFocusChanged { focusState ->
                hasFocus = focusState.isFocused
                onFocusedChange(hasFocus)
                if (hasFocus) onFocus() else if (!focusState.hasFocus) editing = false
            }
            .onPreviewKeyEvent { handlePlaceInputKey(it, enabled, editing, keyboard) { editing = true } },
        enabled = enabled,
        readOnly = !editing,
        singleLine = true,
        textStyle = ImmichTheme.typography.body.copy(color = ImmichTheme.colors.onSurface),
        cursorBrush = SolidColor(ImmichTheme.colors.accent),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { editing = false; keyboard?.hide() }),
        decorationBox = { innerTextField -> PlaceFieldDecoration(selectedValue, query, editing, innerTextField) },
    )
}

@Composable
private fun PlaceFieldDecoration(
    selectedValue: String,
    query: String,
    editing: Boolean,
    innerTextField: @Composable () -> Unit,
) {
    Box(contentAlignment = Alignment.CenterStart) {
        if (!editing && selectedValue.isBlank() && query.isBlank()) {
            Text(
                stringResource(R.string.search_place_field_hint),
                style = ImmichTheme.typography.caption,
                color = ImmichTheme.colors.muted,
                maxLines = 1,
            )
        }
        innerTextField()
    }
}

@Composable
private fun ClearPlaceValueButton(field: PlaceField, onClear: () -> Unit) {
    val clearDescription = stringResource(R.string.search_place_clear_value)
    val fieldLabel = stringResource(field.titleRes)
    TvChip(
        label = "×",
        selected = false,
        onClick = onClear,
        modifier = Modifier.semantics { contentDescription = "$clearDescription $fieldLabel" },
    )
}

private fun handlePlaceInputKey(
    event: KeyEvent,
    enabled: Boolean,
    editing: Boolean,
    keyboard: androidx.compose.ui.platform.SoftwareKeyboardController?,
    startEditing: () -> Unit,
): Boolean {
    if (!enabled || (event.key != Key.Enter && event.key != Key.DirectionCenter)) return false
    if (event.type == KeyEventType.KeyUp) {
        if (editing) keyboard?.show() else startEditing()
    }
    return true
}
