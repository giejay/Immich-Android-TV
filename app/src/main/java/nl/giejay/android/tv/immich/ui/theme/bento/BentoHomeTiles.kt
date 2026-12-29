package nl.giejay.android.tv.immich.ui.theme.bento

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.home.HomeSection
import nl.giejay.android.tv.immich.ui.components.ImmichAsyncImage
import nl.giejay.android.tv.immich.ui.components.tvSelectable
import nl.giejay.android.tv.immich.ui.theme.HomeSectionState
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme
import nl.giejay.android.tv.immich.ui.theme.MediaCardModel
import nl.giejay.android.tv.immich.ui.theme.PersonModel

private const val HERO_SCRIM_ALPHA = 0.88f
private const val SIDE_SCRIM_ALPHA = 0.86f
private const val SCRIM_SOFT_ALPHA = 0.28f
private const val SUBTITLE_TEXT_ALPHA = 0.78f
private const val PLAY_ICON_DP = 13
private const val PLAY_BUTTON_HEIGHT_DP = 32
private const val PLAY_BUTTON_PADDING_DP = 13
private const val PLAY_BUTTON_GAP_DP = 5
private const val PEOPLE_AVATAR_DP = 40
private const val PEOPLE_OVERLAP_STEP_DP = 28
private const val PEOPLE_MAX_SHOWN = 4
private const val RANDOM_CIRCLE_DP = 28
private const val RANDOM_ICON_DP = 13
private const val RANDOM_CIRCLE_ALPHA = 0.16f

@Composable
internal fun BentoHeroTile(
    heroCard: MediaCardModel?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fallbackThumbnailUrl: String? = null,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    val badgeText = when {
        heroCard == null -> stringResource(R.string.quick_access)
        heroCard.badge == null -> stringResource(R.string.memories)
        else -> stringResource(R.string.memory_badge_prefix, heroCard.badge)
    }
    val title = heroCard?.title ?: stringResource(R.string.home_empty_hero_title)
    val subtitle = heroCard?.subtitle?.let {
        it.toIntOrNull()?.let { count -> stringResource(R.string.album_item_count, count) } ?: it
    } ?: stringResource(R.string.home_empty_hero_subtitle)

    Box(
        modifier = modifier
            .testTag("bento_hero_tile")
            .tvSelectable(shape = ImmichTheme.shapes.tile, onClick = onClick)
            .background(colors.surface),
    ) {
        ImmichAsyncImage(
            url = heroCard?.thumbnailUrl ?: fallbackThumbnailUrl,
            contentDescription = title,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, colors.background.copy(alpha = HERO_SCRIM_ALPHA)),
                    ),
                ),
        )
        BentoHeroFooter(
            badgeText = badgeText.uppercase(),
            title = title,
            subtitle = subtitle,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(spacing.lg),
        )
    }
}

@Composable
private fun BentoHeroFooter(
    badgeText: String,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(spacing.xxs),
        ) {
            Text(text = badgeText, style = ImmichTheme.typography.caption, color = colors.accent)
            Text(
                text = title,
                style = ImmichTheme.typography.hero,
                color = colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = ImmichTheme.typography.label,
                color = colors.onSurface.copy(alpha = SUBTITLE_TEXT_ALPHA),
                maxLines = 1,
            )
        }
        Spacer(modifier = Modifier.size(spacing.sm))
        HeroPlayBadge()
    }
}

@Composable
private fun HeroPlayBadge() {
    val colors = ImmichTheme.colors
    Row(
        modifier = Modifier
            .height(PLAY_BUTTON_HEIGHT_DP.dp)
            .clip(ImmichTheme.shapes.pill)
            .background(colors.accent)
            .padding(horizontal = PLAY_BUTTON_PADDING_DP.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PLAY_BUTTON_GAP_DP.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_bento_play),
            contentDescription = null,
            tint = colors.onAccent,
            modifier = Modifier.size(PLAY_ICON_DP.dp),
        )
        Text(
            text = stringResource(R.string.hero_play),
            style = ImmichTheme.typography.label,
            color = colors.onAccent,
        )
    }
}

@Composable
internal fun BentoPeopleTile(
    section: HomeSectionState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    val totalCount = section.subtitle?.toIntOrNull() ?: section.people.size
    val visiblePeople = section.people.take(PEOPLE_MAX_SHOWN)
    val overflow = (totalCount - visiblePeople.size).coerceAtLeast(0)
    val namesLine = visiblePeople.joinToString(", ") { it.name }.ifBlank { stringResource(R.string.people) }

    Column(
        modifier = modifier
            .testTag("bento_tile_${HomeSection.PEOPLE.name}")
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
            Text(text = stringResource(R.string.people), style = ImmichTheme.typography.title, color = colors.onSurface)
            Text(
                text = stringResource(R.string.faces_count, totalCount),
                style = ImmichTheme.typography.caption,
                color = colors.muted,
            )
        }
        PeopleAvatarStack(visiblePeople = visiblePeople, overflow = overflow)
        Text(
            text = namesLine,
            style = ImmichTheme.typography.caption,
            color = colors.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PeopleAvatarStack(
    visiblePeople: List<PersonModel>,
    overflow: Int,
) {
    val colors = ImmichTheme.colors
    Box(modifier = Modifier.height(PEOPLE_AVATAR_DP.dp).fillMaxWidth()) {
        visiblePeople.forEachIndexed { index, person ->
            ImmichAsyncImage(
                url = person.thumbnailUrl,
                contentDescription = person.name,
                fallbackLabel = person.name,
                modifier = Modifier
                    .offset(x = (index * PEOPLE_OVERLAP_STEP_DP).dp)
                    .size(PEOPLE_AVATAR_DP.dp)
                    .clip(CircleShape)
                    .border(BorderStroke(2.dp, colors.surface), CircleShape),
            )
        }
        if (overflow > 0) {
            Box(
                modifier = Modifier
                    .offset(x = (visiblePeople.size * PEOPLE_OVERLAP_STEP_DP).dp)
                    .size(PEOPLE_AVATAR_DP.dp)
                    .clip(CircleShape)
                    .border(BorderStroke(2.dp, colors.surface), CircleShape)
                    .background(colors.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = "+$overflow", style = ImmichTheme.typography.label, color = colors.onSurface)
            }
        }
    }
}

@Composable
internal fun BentoRandomTile(
    section: HomeSectionState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    Box(
        modifier = modifier
            .testTag("bento_tile_${HomeSection.RANDOM.name}")
            .tvSelectable(shape = ImmichTheme.shapes.tile, onClick = onClick)
            .background(colors.surface),
    ) {
        ImmichAsyncImage(
            url = section.cards.firstOrNull()?.thumbnailUrl,
            contentDescription = stringResource(R.string.random),
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(listOf(Color.Transparent, colors.background.copy(alpha = HERO_SCRIM_ALPHA))),
                ),
        )
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(spacing.md),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = stringResource(R.string.random), style = ImmichTheme.typography.title, color = colors.onSurface)
            Box(
                modifier = Modifier
                    .size(RANDOM_CIRCLE_DP.dp)
                    .clip(CircleShape)
                    .background(colors.onSurface.copy(alpha = RANDOM_CIRCLE_ALPHA)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_bento_random),
                    contentDescription = null,
                    tint = colors.onSurface,
                    modifier = Modifier.size(RANDOM_ICON_DP.dp),
                )
            }
        }
    }
}

@Composable
internal fun BentoSeasonalTile(
    section: HomeSectionState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    Box(
        modifier = modifier
            .testTag("bento_tile_${HomeSection.SEASONAL.name}")
            .tvSelectable(shape = ImmichTheme.shapes.tile, onClick = onClick)
            .background(colors.surface),
    ) {
        ImmichAsyncImage(
            url = section.cards.firstOrNull()?.thumbnailUrl,
            contentDescription = stringResource(R.string.seasonal),
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            colors.background.copy(alpha = SIDE_SCRIM_ALPHA),
                            colors.background.copy(alpha = SCRIM_SOFT_ALPHA),
                            Color.Transparent,
                        ),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(horizontal = spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.xxs),
        ) {
            Text(
                text = stringResource(R.string.seasonal).uppercase(),
                style = ImmichTheme.typography.caption,
                color = colors.muted,
            )
            Text(
                text = section.titleFormatRes
                    ?.let { stringResource(it, *section.titleArgs.toTypedArray()) }
                    ?: stringResource(R.string.on_this_day),
                style = ImmichTheme.typography.display,
                color = colors.onSurface,
                maxLines = 1,
            )
            Text(
                text = section.subtitleRes
                    ?.let { stringResource(it, *section.subtitleArgs.toTypedArray()) }
                    ?: stringResource(R.string.seasonal_subtitle),
                style = ImmichTheme.typography.caption,
                color = colors.onSurface.copy(alpha = SUBTITLE_TEXT_ALPHA),
                maxLines = 1,
            )
        }
    }
}
