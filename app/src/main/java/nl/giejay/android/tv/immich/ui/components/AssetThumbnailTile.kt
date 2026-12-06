package nl.giejay.android.tv.immich.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import nl.giejay.android.tv.immich.album.details.AssetGridItem
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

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
            .tvSelectable(shape = ImmichTheme.shapes.chip, onClick = onClick)
            .background(colors.surface),
    ) {
        ImmichAsyncImage(
            url = item.thumbnailUrl,
            contentDescription = item.contentDescription,
            fallbackLabel = item.contentDescription,
            modifier = Modifier.fillMaxSize(),
        )
        if (item.isVideo) {
            Text(
                text = "VIDEO",
                style = ImmichTheme.typography.caption,
                color = colors.onSurface,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(spacing.xxs)
                    .clip(ImmichTheme.shapes.pill)
                    .background(colors.scrim)
                    .padding(horizontal = spacing.xs, vertical = spacing.xxs),
            )
        }
        if (item.isFavorite) {
            Text(
                text = "★",
                style = ImmichTheme.typography.caption,
                color = colors.accent,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(spacing.xxs)
                    .clip(ImmichTheme.shapes.pill)
                    .background(colors.scrim)
                    .padding(horizontal = spacing.xs, vertical = spacing.xxs),
            )
        }
    }
}
