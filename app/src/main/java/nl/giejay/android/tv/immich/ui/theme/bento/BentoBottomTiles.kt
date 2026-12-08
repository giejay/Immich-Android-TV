package nl.giejay.android.tv.immich.ui.theme.bento

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.home.HomeSection
import nl.giejay.android.tv.immich.ui.components.BentoSwitch
import nl.giejay.android.tv.immich.ui.components.ImmichAsyncImage
import nl.giejay.android.tv.immich.ui.components.tvSelectable
import nl.giejay.android.tv.immich.ui.theme.HomeSectionState
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

private const val RECENT_BADGE_ALPHA = 0.14f
private const val RECENT_THUMB_WIDTH_DP = 52
private const val RECENT_THUMB_HEIGHT_DP = 52
private const val RECENT_THUMBS_MAX = 3
private const val ALBUM_COUNT_SP = 44
private const val DEFAULT_SCREENSAVER_SEC = 10
private const val PATH_TEXT_ALPHA = 0.78f
private const val BACKDROP_SCRIM_TOP_ALPHA = 0.55f
private const val BACKDROP_SCRIM_BOTTOM_ALPHA = 0.82f

@Composable
internal fun BentoAlbumsCountTile(
    section: HomeSectionState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    val total = section.subtitle?.toIntOrNull() ?: section.cards.size

    BentoTileContainer(
        testTag = "bento_tile_${HomeSection.ALBUMS.name}",
        backdropUrl = section.backdropUrl,
        onClick = onClick,
        modifier = modifier,
    ) {
        Text(text = stringResource(R.string.albums), style = ImmichTheme.typography.title, color = colors.onSurface)
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            Text(
                text = total.toString(),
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
    val badgeCount = section.badgeCount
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
                    text = badgeCount
                        ?.let { stringResource(R.string.recent_week_badge, it) }
                        ?: stringResource(R.string.recent_badge, recentCount),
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
                        .size(RECENT_THUMB_WIDTH_DP.dp, RECENT_THUMB_HEIGHT_DP.dp)
                        .clip(ImmichTheme.shapes.thumbnail),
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

    BentoTileContainer(
        testTag = "bento_tile_${HomeSection.FOLDERS.name}",
        backdropUrl = section.backdropUrl,
        onClick = onClick,
        modifier = modifier,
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
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    val interval = section.subtitle?.toIntOrNull() ?: DEFAULT_SCREENSAVER_SEC

    BentoTileContainer(
        testTag = "bento_tile_${HomeSection.SETTINGS.name}",
        backdropUrl = section.backdropUrl,
        onClick = onClick,
        onLongClick = onToggle,
        modifier = modifier,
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
            BentoSwitch(checked = section.enabled)
        }
        Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
            val statusRes = if (section.enabled) {
                R.string.screensaver_home_status_primary
            } else {
                R.string.screensaver_home_status_off
            }
            Text(
                text = stringResource(statusRes),
                style = ImmichTheme.typography.body,
                color = colors.onSurface,
                maxLines = 1,
            )
            Text(
                text = stringResource(R.string.screensaver_home_status_secondary, interval),
                style = ImmichTheme.typography.caption,
                color = colors.muted,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun BentoTileContainer(
    testTag: String,
    backdropUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing

    Box(
        modifier = modifier
            .testTag(testTag)
            .tvSelectable(
                shape = ImmichTheme.shapes.tile,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .background(colors.surface),
    ) {
        if (!backdropUrl.isNullOrBlank()) {
            ImmichAsyncImage(
                url = backdropUrl,
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            0f to colors.background.copy(alpha = BACKDROP_SCRIM_TOP_ALPHA),
                            1f to colors.background.copy(alpha = BACKDROP_SCRIM_BOTTOM_ALPHA),
                        ),
                    ),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(spacing.md),
            verticalArrangement = Arrangement.SpaceBetween,
            content = content,
        )
    }
}
