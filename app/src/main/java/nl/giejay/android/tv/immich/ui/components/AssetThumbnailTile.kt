package nl.giejay.android.tv.immich.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.album.details.AssetGridItem
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

private const val TILE_BADGE_ICON_DP = 12

/** Square asset tile used by every browse grid; [AssetGridContent] and the folder preview share it. */
@Composable
fun AssetThumbnailTile(
    item: AssetGridItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    Box(
        modifier = modifier
            .aspectRatio(1f)
            // A rounded thumbnail, not a pill: the design's photo grid has soft corners.
            .tvSelectable(shape = ImmichTheme.shapes.thumbnail, onClick = onClick)
            .background(colors.surface),
    ) {
        ImmichAsyncImage(
            url = item.thumbnailUrl,
            contentDescription = item.contentDescription,
            fallbackLabel = item.contentDescription,
            modifier = Modifier.fillMaxSize(),
        )
        if (item.isVideo) {
            TileBadge(
                iconRes = R.drawable.ic_bento_play,
                contentDescription = stringResource(R.string.asset_badge_video),
                tint = colors.onSurface,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(spacing.xs),
            )
        }
        if (item.isFavorite) {
            TileBadge(
                iconRes = R.drawable.ic_bento_star,
                contentDescription = stringResource(R.string.asset_badge_favorite),
                tint = colors.accent,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(spacing.xs),
            )
        }
    }
}

/** Small scrim pill with a vector icon; the design marks video and favourite without labels. */
@Composable
private fun TileBadge(
    iconRes: Int,
    contentDescription: String,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val spacing = ImmichTheme.spacing
    Box(
        modifier = modifier
            .clip(ImmichTheme.shapes.pill)
            .background(ImmichTheme.colors.scrim)
            .padding(horizontal = spacing.xs, vertical = spacing.xxs),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(TILE_BADGE_ICON_DP.dp),
        )
    }
}
