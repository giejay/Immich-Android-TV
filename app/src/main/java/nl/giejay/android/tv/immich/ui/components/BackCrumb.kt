package nl.giejay.android.tv.immich.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

private const val BACK_CRUMB_ICON_DP = 14

/**
 * The design's way back: a chevron icon followed by the parent screen name. Uses the theme's
 * vector chevron instead of a typographic `‹`, which renders differently in every font.
 */
@Composable
fun BackCrumb(
    label: String,
    modifier: Modifier = Modifier,
    color: Color = ImmichTheme.colors.muted,
    style: TextStyle = ImmichTheme.typography.label,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xxs),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_bento_chevron_left),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(BACK_CRUMB_ICON_DP.dp),
        )
        Text(text = label, style = style, color = color)
    }
}
