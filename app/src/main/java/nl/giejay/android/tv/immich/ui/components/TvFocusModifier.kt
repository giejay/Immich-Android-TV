package nl.giejay.android.tv.immich.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick as semanticsOnClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import nl.giejay.android.tv.immich.ui.theme.FocusStyleKind
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme
import nl.giejay.android.tv.immich.ui.theme.ThemeTokens

private const val FOCUS_ANIM_MS = 140
private const val GLOW_ELEVATION_DP = 14
private const val SUBTLE_BORDER_ALPHA = 0.55f
private const val SELECTED_BORDER_DP = 1.5f
private const val LONG_PRESS_MS = 500L

/**
 * Standard D-pad interactive modifier that applies the active theme's [nl.giejay.android.tv.immich.ui.theme.FocusStyle]
 * (visible ring/glow/outline + subtle scale) and delegates focus + D-pad Center/Enter clicks to [clickable].
 *
 * [bordered] = false removes the persistent 1 dp outline from inactive items (the Bento "calm UX");
 * the focus ring is still drawn.
 *
 * [onLongClick] opts into press-and-hold detection for D-pad Center/Enter. Compose's
 * `combinedClickable` does not report key long presses, so this is handled explicitly: a key-down
 * starts a [LONG_PRESS_MS] timer, key-up clicks only when the timer did not fire.
 */
@Composable
fun Modifier.tvSelectable(
    shape: Shape = ImmichTheme.shapes.card,
    selected: Boolean = false,
    enabled: Boolean = true,
    bordered: Boolean = true,
    focusBorderColor: Color? = null,
    onFocusChanged: (Boolean) -> Unit = {},
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val tokens = ImmichTheme.tokens
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    LaunchedEffect(isFocused) {
        onFocusChanged(isFocused)
    }

    val scale by animateFloatAsState(
        targetValue = if (isFocused && enabled) tokens.focus.focusedScale else 1f,
        animationSpec = tween(durationMillis = FOCUS_ANIM_MS),
        label = "tvFocusScale",
    )

    val base = this
        .scale(scale)
        .then(resolveGlowModifier(tokens, shape, isFocused))
        .then(resolveBorderModifier(tokens, shape, isFocused, selected, enabled, bordered, focusBorderColor))
        .clip(shape)

    if (onLongClick == null) {
        base.clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            role = Role.Button,
            onClick = onClick,
        )
    } else {
        base.pressAndHold(
            enabled = enabled,
            interactionSource = interactionSource,
            onClick = onClick,
            onLongClick = onLongClick,
        )
    }
}

/**
 * The press-and-hold branch of [tvSelectable]: D-pad Center/Enter reports the long press through a
 * timer, because Compose's `combinedClickable` only watches pointer input.
 */
@Composable
private fun Modifier.pressAndHold(
    enabled: Boolean,
    interactionSource: MutableInteractionSource,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
): Modifier {
    val scope = rememberCoroutineScope()
    val pressState = remember { LongPressState() }
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnLongClick by rememberUpdatedState(onLongClick)
    LaunchedEffect(enabled) {
        if (!enabled) pressState.reset()
    }
    return this
        .onFocusChanged { if (!it.isFocused) pressState.reset() }
        .focusable(enabled = enabled, interactionSource = interactionSource)
        .onKeyEvent { event ->
            if (!enabled || !event.isEnterKey()) return@onKeyEvent false
            when (event.type) {
                KeyEventType.KeyDown -> {
                    pressState.start(scope) { currentOnLongClick() }
                    true
                }
                KeyEventType.KeyUp -> pressState.release { currentOnClick() }
                else -> false
            }
        }
        .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            detectTapGestures(
                onTap = { currentOnClick() },
                onLongPress = { currentOnLongClick() },
            )
        }
        .semantics {
            if (!enabled) disabled()
            role = Role.Button
            semanticsOnClick(label = null) {
                if (enabled) currentOnClick()
                enabled
            }
        }
}

private class LongPressState {
    var job: Job? = null
    var pressed: Boolean = false
    var fired: Boolean = false

    fun start(scope: CoroutineScope, onLongClick: () -> Unit) {
        if (job != null) return
        pressed = true
        fired = false
        job = scope.launch {
            delay(LONG_PRESS_MS)
            fired = true
            onLongClick()
        }
    }

    fun release(onClick: () -> Unit): Boolean {
        if (!pressed) return false
        val didFire = fired
        reset()
        if (!didFire) onClick()
        return true
    }

    fun reset() {
        job?.cancel()
        job = null
        pressed = false
        fired = false
    }
}

private fun KeyEvent.isEnterKey(): Boolean = when (key) {
    Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.Spacebar -> true
    else -> false
}

@Composable
fun focusContainerColor(isSelected: Boolean): Color =
    if (isSelected) ImmichTheme.colors.surfaceVariant else ImmichTheme.colors.surface

private fun resolveBorderModifier(
    tokens: ThemeTokens,
    shape: Shape,
    isFocused: Boolean,
    selected: Boolean,
    enabled: Boolean,
    bordered: Boolean,
    focusBorderColor: Color?,
): Modifier {
    val stroke = resolveBorderStroke(
        tokens = tokens,
        isFocused = isFocused,
        selected = selected,
        enabled = enabled,
        bordered = bordered,
        focusBorderColor = focusBorderColor,
    ) ?: return Modifier
    return Modifier.border(stroke, shape)
}

private fun resolveBorderStroke(
    tokens: ThemeTokens,
    isFocused: Boolean,
    selected: Boolean,
    enabled: Boolean,
    bordered: Boolean,
    focusBorderColor: Color?,
): BorderStroke? {
    val activeFocusColor = focusBorderColor ?: tokens.colors.accent
    return when {
        isFocused && enabled -> BorderStroke(tokens.focus.borderWidth, activeFocusColor)
        !bordered -> null
        selected -> BorderStroke(SELECTED_BORDER_DP.dp, tokens.colors.accent.copy(alpha = SUBTLE_BORDER_ALPHA))
        else -> BorderStroke(1.dp, tokens.colors.border)
    }
}

private fun resolveGlowModifier(
    tokens: ThemeTokens,
    shape: Shape,
    isFocused: Boolean,
): Modifier = if (isFocused && tokens.focus.kind == FocusStyleKind.GLOW) {
    Modifier.shadow(
        elevation = GLOW_ELEVATION_DP.dp,
        shape = shape,
        ambientColor = tokens.colors.accent,
        spotColor = tokens.colors.accent,
    )
} else {
    Modifier
}
