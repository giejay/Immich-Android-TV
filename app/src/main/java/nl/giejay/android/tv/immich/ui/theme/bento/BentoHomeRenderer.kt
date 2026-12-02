package nl.giejay.android.tv.immich.ui.theme.bento

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.home.HomeSection
import nl.giejay.android.tv.immich.ui.components.ImmichAsyncImage
import nl.giejay.android.tv.immich.ui.components.TvChip
import nl.giejay.android.tv.immich.ui.components.tvSelectable
import nl.giejay.android.tv.immich.ui.theme.HomeAction
import nl.giejay.android.tv.immich.ui.theme.HomeRenderer
import nl.giejay.android.tv.immich.ui.theme.HomeSectionState
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme
import nl.giejay.android.tv.immich.ui.theme.MediaCardModel

private const val HERO_WEIGHT = 1.4f
private const val HERO_HEIGHT_DP = 220
private const val QUICK_GRID_COUNT = 4
private const val QUICK_GRID_COLS = 2
private const val MEDIA_CARD_HEIGHT_DP = 156
private const val HERO_SCRIM_ALPHA = 0.85f
private val PREFERRED_QUICK_SECTIONS = listOf(
    HomeSection.TIMELINE.name,
    HomeSection.PHOTOS.name,
    HomeSection.RANDOM.name,
    HomeSection.SETTINGS.name,
    HomeSection.SEASONAL.name,
    HomeSection.FOLDERS.name,
    HomeSection.PARTNERS.name,
)

object BentoHomeRenderer : HomeRenderer {

    @Composable
    override fun Render(
        sections: List<HomeSectionState>,
        onAction: (HomeAction) -> Unit,
        modifier: Modifier,
    ) {
        val spacing = ImmichTheme.spacing
        val memoriesSection = sections.firstOrNull { it.sectionId == HomeSection.MEMORIES.name }
        val heroCard = memoriesSection?.cards?.firstOrNull()
        val quickSections = selectQuickSections(sections)
        val rowSections = sections.filter { section ->
            section.people.isNotEmpty() || sectionCardsForRow(section, heroCard != null).isNotEmpty()
        }

        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .testTag("bento_home_feed"),
            contentPadding = PaddingValues(
                horizontal = spacing.screenHorizontal,
                vertical = spacing.screenVertical,
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.lg),
        ) {
            item(key = "bento_hero_row") {
                BentoHeroRow(
                    heroCard = heroCard,
                    fallbackSectionId = quickSections.firstOrNull()?.sectionId ?: HomeSection.TIMELINE.name,
                    quickSections = quickSections,
                    onAction = onAction,
                )
            }
            items(rowSections, key = { it.sectionId }) { section ->
                BentoSectionBlock(
                    section = section,
                    cards = sectionCardsForRow(section, heroCard != null),
                    onAction = onAction,
                )
            }
        }
    }
}

private fun sectionCardsForRow(
    section: HomeSectionState,
    hasHeroCard: Boolean,
): List<MediaCardModel> =
    if (section.sectionId == HomeSection.MEMORIES.name && hasHeroCard) {
        section.cards.drop(1)
    } else {
        section.cards
    }

private fun selectQuickSections(sections: List<HomeSectionState>): List<HomeSectionState> {
    val navEligible = sections.filter { it.sectionId != HomeSection.MEMORIES.name }
    val preferred = PREFERRED_QUICK_SECTIONS.mapNotNull { id -> navEligible.firstOrNull { it.sectionId == id } }
    val remainder = navEligible.filterNot { section -> preferred.any { it.sectionId == section.sectionId } }
    return (preferred + remainder).take(QUICK_GRID_COUNT)
}

@Composable
private fun BentoHeroRow(
    heroCard: MediaCardModel?,
    fallbackSectionId: String,
    quickSections: List<HomeSectionState>,
    onAction: (HomeAction) -> Unit,
) {
    val spacing = ImmichTheme.spacing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(HERO_HEIGHT_DP.dp),
        horizontalArrangement = Arrangement.spacedBy(spacing.gridGap),
    ) {
        BentoHeroTile(
            heroCard = heroCard,
            fallbackSectionId = fallbackSectionId,
            onAction = onAction,
            modifier = Modifier
                .weight(HERO_WEIGHT)
                .fillMaxHeight(),
        )
        BentoQuickTileGrid(
            sections = quickSections,
            onAction = onAction,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
    }
}

@Composable
private fun BentoHeroTile(
    heroCard: MediaCardModel?,
    fallbackSectionId: String,
    onAction: (HomeAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    val badge = stringResource(if (heroCard != null) R.string.on_this_day else R.string.quick_access)
    val title = heroCard?.title ?: stringResource(R.string.home_empty_hero_title)
    val subtitle = heroCard?.subtitle ?: stringResource(R.string.home_empty_hero_subtitle)

    Box(
        modifier = modifier
            .testTag("bento_hero_tile")
            .tvSelectable(
                shape = ImmichTheme.shapes.tile,
                onClick = {
                    if (heroCard != null) {
                        onAction(HomeAction.OpenCard(HomeSection.MEMORIES.name, heroCard))
                    } else {
                        onAction(HomeAction.OpenSection(fallbackSectionId))
                    }
                },
            )
            .background(colors.surface),
    ) {
        ImmichAsyncImage(
            url = heroCard?.thumbnailUrl,
            contentDescription = title,
            fallbackLabel = title,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, colors.background.copy(alpha = HERO_SCRIM_ALPHA)),
                    ),
                ),
        )
        BentoHeroOverlay(
            badge = badge,
            title = title,
            subtitle = subtitle,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(spacing.lg),
        )
    }
}

@Composable
private fun BentoHeroOverlay(
    badge: String,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        Text(
            text = badge,
            style = ImmichTheme.typography.caption,
            color = colors.onAccent,
            modifier = Modifier
                .clip(ImmichTheme.shapes.pill)
                .background(colors.accent)
                .padding(horizontal = spacing.sm, vertical = spacing.xxs),
        )
        Text(
            text = title,
            style = ImmichTheme.typography.display,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitle,
            style = ImmichTheme.typography.body,
            color = colors.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun BentoQuickTileGrid(
    sections: List<HomeSectionState>,
    onAction: (HomeAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = ImmichTheme.spacing
    val rows = sections.chunked(QUICK_GRID_COLS)
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(spacing.gridGap),
    ) {
        rows.forEach { rowItems ->
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.gridGap),
            ) {
                rowItems.forEach { section ->
                    BentoQuickTile(
                        section = section,
                        onClick = { onAction(HomeAction.OpenSection(section.sectionId)) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
                if (rowItems.size < QUICK_GRID_COLS) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun BentoQuickTile(
    section: HomeSectionState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    val label = stringResource(section.titleRes)
    Column(
        modifier = modifier
            .testTag("bento_quick_${section.sectionId}")
            .tvSelectable(
                shape = ImmichTheme.shapes.tile,
                onClick = onClick,
            )
            .background(colors.surfaceVariant)
            .padding(spacing.md),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = ImmichTheme.typography.subtitle,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!section.subtitle.isNullOrBlank()) {
            Text(
                text = section.subtitle,
                style = ImmichTheme.typography.caption,
                color = colors.muted,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun BentoSectionBlock(
    section: HomeSectionState,
    cards: List<MediaCardModel>,
    onAction: (HomeAction) -> Unit,
) {
    val spacing = ImmichTheme.spacing
    val components = ImmichTheme.components
    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(section.titleRes),
                style = ImmichTheme.typography.title,
                color = ImmichTheme.colors.onBackground,
            )
            TvChip(
                label = stringResource(R.string.see_all),
                selected = false,
                onClick = { onAction(HomeAction.OpenSection(section.sectionId)) },
            )
        }
        if (section.people.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(spacing.gridGap)) {
                items(section.people, key = { it.id }) { person ->
                    components.PersonAvatar(
                        model = person,
                        onClick = { onAction(HomeAction.OpenPerson(person)) },
                    )
                }
            }
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(spacing.gridGap)) {
                items(cards, key = { it.id }) { card ->
                    components.MediaCard(
                        model = card,
                        onClick = { onAction(HomeAction.OpenCard(section.sectionId, card)) },
                        modifier = Modifier.height(MEDIA_CARD_HEIGHT_DP.dp),
                    )
                }
            }
        }
    }
}
