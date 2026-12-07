package nl.giejay.android.tv.immich.album

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.components.ImmichAsyncImage
import nl.giejay.android.tv.immich.ui.components.tvSelectable
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val COVER_ASPECT_RATIO = 16f / 9f
private const val BADGE_ICON_DP = 12

/**
 * Poster-style album card: a borderless rounded cover with the title and item count underneath,
 * matching the Bento albums grid (`thumb` + caption), instead of a filled card with overlay text.
 */
@Composable
fun AlbumPosterCard(
    item: AlbumGridItem,
    isPickerMode: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onFocus: () -> Unit = {},
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    Column(
        modifier = modifier
            .tvSelectable(
                shape = ImmichTheme.shapes.card,
                selected = item.card.selected,
                bordered = false,
                onFocusChanged = { if (it) onFocus() },
                onClick = onClick,
            ),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        AlbumCover(item = item, isPickerMode = isPickerMode)
        Column(
            modifier = Modifier.padding(start = spacing.xs, end = spacing.xs, bottom = spacing.xxs),
            verticalArrangement = Arrangement.spacedBy(spacing.xxs),
        ) {
            Text(
                text = item.card.title,
                style = ImmichTheme.typography.title,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = albumSubtitle(item),
                style = ImmichTheme.typography.caption,
                color = colors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The borderless 16:9 poster with the shared / picked badges in its top-right corner. */
@Composable
private fun AlbumCover(item: AlbumGridItem, isPickerMode: Boolean) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(COVER_ASPECT_RATIO)
            .clip(ImmichTheme.shapes.card)
            .background(colors.surface)
            .testTag("album_cover_${item.card.id}"),
    ) {
        ImmichAsyncImage(
            url = item.card.thumbnailUrl,
            contentDescription = item.card.title,
            modifier = Modifier.fillMaxSize(),
        )
        when {
            isPickerMode && item.card.selected -> AlbumPickedBadge(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(spacing.xs),
            )
            item.shared -> AlbumSharedBadge(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(spacing.xs),
            )
        }
    }
}

@Composable
private fun AlbumSharedBadge(modifier: Modifier = Modifier) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    Row(
        modifier = modifier
            .clip(ImmichTheme.shapes.pill)
            .background(colors.scrim)
            .padding(horizontal = spacing.xs, vertical = spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_bento_share),
            contentDescription = null,
            tint = colors.onSurface,
            modifier = Modifier.size(BADGE_ICON_DP.dp),
        )
        Text(
            text = stringResource(R.string.albums_shared_badge),
            style = ImmichTheme.typography.caption,
            color = colors.onSurface,
            maxLines = 1,
        )
    }
}

@Composable
private fun albumSubtitle(item: AlbumGridItem): String {
    val base = if (item.shared && !item.ownerName.isNullOrBlank()) {
        stringResource(R.string.albums_shared_by, item.ownerName, item.assetCount)
    } else {
        stringResource(R.string.album_item_count, item.assetCount)
    }
    val date = albumDateLabel(item) ?: return base
    return stringResource(R.string.album_meta_with_date, base, date)
}

/** The design's second meta line: `updated today`, else the album's starting month/year. */
@Composable
private fun albumDateLabel(item: AlbumGridItem): String? {
    val zone = ZoneId.systemDefault()
    val updated = item.updatedAt?.atZone(zone)?.toLocalDate()
    val started = item.startDate?.atZone(zone)?.toLocalDate()
    val locale = Locale.getDefault()
    val formatter = remember(locale) { DateTimeFormatter.ofPattern("MMM yyyy", locale) }
    return when {
        updated == LocalDate.now(zone) -> stringResource(R.string.album_updated_today)
        started != null -> started.format(formatter)
        else -> null
    }
}

@Composable
private fun AlbumPickedBadge(modifier: Modifier = Modifier) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    Box(
        modifier = modifier
            .clip(ImmichTheme.shapes.pill)
            .background(colors.accent)
            .padding(horizontal = spacing.xs, vertical = spacing.xxs),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_bento_check),
            contentDescription = null,
            tint = colors.onAccent,
            modifier = Modifier.size(BADGE_ICON_DP.dp),
        )
    }
}
