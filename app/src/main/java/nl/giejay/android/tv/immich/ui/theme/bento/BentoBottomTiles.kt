package nl.giejay.android.tv.immich.ui.theme.bento

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.home.HomeSection
import nl.giejay.android.tv.immich.ui.components.ImmichAsyncImage
import nl.giejay.android.tv.immich.ui.components.tvSelectable
import nl.giejay.android.tv.immich.ui.theme.HomeSectionState
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

private const val RECENT_BADGE_ALPHA = 0.14f
private const val RECENT_THUMB_SIZE_DP = 52
private const val RECENT_THUMBS_MAX = 3
private const val ALBUM_COUNT_SP = 44
private const val DEFAULT_SCREENSAVER_SEC = 10
private const val PATH_TEXT_ALPHA = 0.78f
private const val SCREENSAVER_BADGE_DP = 28
private const val SCREENSAVER_ICON_DP = 14

@Composable
internal fun BentoAlbumsCountTile(
    section: HomeSectionState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    val count = section.subtitle?.toIntOrNull() ?: section.cards.size
    Column(
        modifier = modifier
            .testTag("bento_tile_${HomeSection.ALBUMS.name}")
            .tvSelectable(shape = ImmichTheme.shapes.tile, onClick = onClick)
            .background(colors.surface)
            .padding(spacing.md),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = stringResource(R.string.albums), style = ImmichTheme.typography.title, color = colors.onSurface)
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            Text(
                text = count.toString(),
                fontSize = ALBUM_COUNT_SP.sp,
                lineHeight = ALBUM_COUNT_SP.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
            )
            Text(
                text = stringResource(R.string.albums_total_subtitle),
                style = ImmichTheme.typography.caption,
                color = colors.muted,
                modifier = Modifier.padding(bottom = spacing.xxs),
            )
        }
    }
}

@Composable
internal fun BentoRecentTile(
    section: HomeSectionState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    val recentCount = section.subtitle?.toIntOrNull() ?: section.cards.size
    val thumbs = section.cards.take(RECENT_THUMBS_MAX)
    Column(
        modifier = modifier
            .testTag("bento_tile_${HomeSection.RECENT.name}")
            .tvSelectable(shape = ImmichTheme.shapes.tile, onClick = onClick)
            .background(colors.surface)
            .padding(spacing.md),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = stringResource(R.string.recent), style = ImmichTheme.typography.title, color = colors.onSurface)
            if (recentCount > 0) {
                Text(
                    text = stringResource(R.string.recent_badge, recentCount),
                    style = ImmichTheme.typography.caption,
                    color = colors.accent,
                    modifier = Modifier
                        .clip(ImmichTheme.shapes.pill)
                        .background(colors.accent.copy(alpha = RECENT_BADGE_ALPHA))
                        .padding(horizontal = spacing.xs, vertical = spacing.xxs),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
            thumbs.forEach { card ->
                ImmichAsyncImage(
                    url = card.thumbnailUrl,
                    contentDescription = card.title,
                    fallbackLabel = card.title,
                    modifier = Modifier
                        .size(RECENT_THUMB_SIZE_DP.dp)
                        .clip(ImmichTheme.shapes.chip),
                )
            }
        }
    }
}

@Composable
internal fun BentoFoldersTile(
    section: HomeSectionState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    val paths = section.subtitle?.lines()?.filter { it.isNotBlank() }.orEmpty()
    Column(
        modifier = modifier
            .testTag("bento_tile_${HomeSection.FOLDERS.name}")
            .tvSelectable(shape = ImmichTheme.shapes.tile, onClick = onClick)
            .background(colors.surface)
            .padding(spacing.md),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = stringResource(R.string.folders), style = ImmichTheme.typography.title, color = colors.onSurface)
        Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
            if (paths.isEmpty()) {
                Text(
                    text = stringResource(R.string.folders_empty_hint),
                    style = ImmichTheme.typography.caption,
                    color = colors.muted,
                )
            } else {
                paths.take(RECENT_THUMBS_MAX).forEach { path ->
                    Text(
                        text = path,
                        style = ImmichTheme.typography.caption.copy(fontFamily = FontFamily.Monospace),
                        color = colors.onSurface.copy(alpha = PATH_TEXT_ALPHA),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
internal fun BentoScreensaverTile(
    section: HomeSectionState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    val interval = section.subtitle?.toIntOrNull() ?: DEFAULT_SCREENSAVER_SEC
    Column(
        modifier = modifier
            .testTag("bento_tile_${HomeSection.SETTINGS.name}")
            .tvSelectable(shape = ImmichTheme.shapes.tile, onClick = onClick)
            .background(colors.surface)
            .padding(spacing.md),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.screensaver),
                style = ImmichTheme.typography.title,
                color = colors.onSurface,
            )
            Box(
                modifier = Modifier
                    .size(SCREENSAVER_BADGE_DP.dp)
                    .clip(CircleShape)
                    .background(colors.accent.copy(alpha = RECENT_BADGE_ALPHA)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_bento_screensaver),
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(SCREENSAVER_ICON_DP.dp),
                )
            }
        }
        Text(
            text = stringResource(R.string.screensaver_status_idle, interval),
            style = ImmichTheme.typography.caption,
            color = colors.muted,
            maxLines = 2,
        )
    }
}
