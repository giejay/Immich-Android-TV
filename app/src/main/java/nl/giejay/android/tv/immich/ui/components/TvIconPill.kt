package nl.giejay.android.tv.immich.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

private const val ICON_PILL_SIZE_DP = 26
private const val ICON_PILL_ICON_DP = 13

/** Square-ish icon-only pill (26×26 dp) for the Bento toolbar's grid-density control. */
@Composable
fun TvIconPill(
    @DrawableRes icon: Int,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
) {
    val colors = ImmichTheme.colors
    Box(
        modifier = modifier
            .size(ICON_PILL_SIZE_DP.dp)
            .tvSelectable(
                shape = ImmichTheme.shapes.pill,
                selected = selected,
                bordered = false,
                onClick = onClick,
            )
            .background(if (selected) colors.onSurface else colors.surface),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = contentDescription,
            tint = if (selected) colors.background else colors.muted,
            modifier = Modifier.size(ICON_PILL_ICON_DP.dp),
        )
    }
}
