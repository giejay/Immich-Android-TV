package nl.giejay.android.tv.immich.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

private const val DEFAULT_GRIP_DP = 12
private const val CARET_ICON_DP = 9

@Composable
fun ReorderGrip(
    isReordering: Boolean,
    gripSize: Dp = DEFAULT_GRIP_DP.dp,
) {
    val colors = ImmichTheme.colors
    if (!isReordering) {
        Icon(
            painter = painterResource(R.drawable.ic_bento_grip),
            contentDescription = stringResource(R.string.appearance_reorder_hint_long_press),
            tint = colors.muted,
            modifier = Modifier.size(gripSize),
        )
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
        Icon(
            painter = painterResource(R.drawable.ic_bento_caret_up),
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(CARET_ICON_DP.dp),
        )
        Icon(
            painter = painterResource(R.drawable.ic_bento_caret_down),
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(CARET_ICON_DP.dp),
        )
    }
}

/** D-pad Up/Down move [reordering] while active; other keys fall through. */
fun <T> handleVerticalReorderKey(
    reordering: T?,
    event: KeyEvent,
    onMoveUp: (T) -> Unit,
    onMoveDown: (T) -> Unit,
): Boolean {
    if (reordering == null || event.type != KeyEventType.KeyDown) return false
    return when (event.key) {
        Key.DirectionUp -> {
            onMoveUp(reordering)
            true
        }
        Key.DirectionDown -> {
            onMoveDown(reordering)
            true
        }
        else -> false
    }
}
