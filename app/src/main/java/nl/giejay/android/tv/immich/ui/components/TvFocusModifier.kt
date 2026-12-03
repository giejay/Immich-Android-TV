package nl.giejay.android.tv.immich.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.ui.theme.FocusStyleKind
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme
import nl.giejay.android.tv.immich.ui.theme.ThemeTokens

private const val FOCUS_ANIM_MS = 140
private const val GLOW_ELEVATION_DP = 14
private const val SUBTLE_BORDER_ALPHA = 0.55f
private const val SELECTED_BORDER_DP = 1.5f
private val ACTIVATION_KEYS = setOf(Key.DirectionCenter, Key.Enter, Key.NumPadEnter)

/**
 * Standard D-pad interactive modifier that applies the active theme's [nl.giejay.android.tv.immich.ui.theme.FocusStyle]
 * (visible ring/glow/outline + subtle scale) and handles remote Enter / D-pad Center clicks.
 */
@Composable
fun Modifier.tvSelectable(
    shape: Shape = ImmichTheme.shapes.card,
    selected: Boolean = false,
    enabled: Boolean = true,
    onFocusChanged: (Boolean) -> Unit = {},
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

    this
        .scale(scale)
        .then(resolveGlowModifier(tokens, shape, isFocused))
        .border(resolveBorderStroke(tokens, isFocused, selected, enabled), shape)
        .clip(shape)
        .onKeyEvent { event ->
            val shouldClick = enabled && isActivationKey(event)
            if (shouldClick) onClick()
            shouldClick
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            role = Role.Button,
            onClick = onClick,
        )
        .focusable(enabled = enabled, interactionSource = interactionSource)
}

@Composable
fun focusContainerColor(isSelected: Boolean): Color =
    if (isSelected) ImmichTheme.colors.surfaceVariant else ImmichTheme.colors.surface

private fun resolveBorderStroke(
    tokens: ThemeTokens,
    isFocused: Boolean,
    selected: Boolean,
    enabled: Boolean,
): BorderStroke = when {
    isFocused && enabled -> BorderStroke(tokens.focus.borderWidth, tokens.colors.accent)
    selected -> BorderStroke(SELECTED_BORDER_DP.dp, tokens.colors.accent.copy(alpha = SUBTLE_BORDER_ALPHA))
    else -> BorderStroke(1.dp, tokens.colors.border)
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

private fun isActivationKey(event: KeyEvent): Boolean =
    event.type == KeyEventType.KeyUp && event.key in ACTIVATION_KEYS
