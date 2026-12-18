package nl.giejay.android.tv.immich.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

private val SEARCH_FIELD_WIDTH = 190.dp
private val SEARCH_FIELD_HEIGHT = 28.dp
private val SEARCH_FIELD_PADDING = 12.dp
private const val SEARCH_ICON_DP = 13
private const val SEARCH_ICON_GAP_DP = 5

/** Pill-shaped search field matching the Bento design's 190×28 dp `Search albums` control. */
@Composable
fun TvSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    testTag: String = "tv_search_field",
) {
    val colors = ImmichTheme.colors
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    val outline = if (focused) colors.accent else colors.surface

    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        textStyle = ImmichTheme.typography.body.copy(color = colors.onSurface),
        cursorBrush = SolidColor(colors.accent),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
        modifier = modifier
            .testTag(testTag)
            .width(SEARCH_FIELD_WIDTH)
            .height(SEARCH_FIELD_HEIGHT)
            .clip(ImmichTheme.shapes.pill)
            .background(colors.surface)
            .border(ImmichTheme.tokens.focus.borderWidth, outline, ImmichTheme.shapes.pill)
            .onFocusChanged { focused = it.isFocused }
            .leaveVerticallyOnDpad(focusManager),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = SEARCH_FIELD_PADDING),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SEARCH_ICON_GAP_DP.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_bento_search),
                    contentDescription = null,
                    tint = colors.muted,
                    modifier = Modifier.size(SEARCH_ICON_DP.dp),
                )
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    innerTextField()
                    if (query.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = ImmichTheme.typography.label,
                            color = colors.muted,
                            maxLines = 1,
                        )
                    }
                }
            }
        },
    )
}

/**
 * A single-line text field keeps Up/Down for its cursor, which traps a remote user in the field
 * once something is typed (#25). This hands Up/Down to focus search; Left/Right still move the cursor.
 */
private fun Modifier.leaveVerticallyOnDpad(focusManager: FocusManager): Modifier =
    onPreviewKeyEvent { event ->
        val direction = when (event.key) {
            Key.DirectionDown -> FocusDirection.Down
            Key.DirectionUp -> FocusDirection.Up
            else -> null
        }
        when {
            direction == null -> false
            event.type == KeyEventType.KeyDown -> focusManager.moveFocus(direction)
            else -> true
        }
    }
