package nl.giejay.android.tv.immich.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme
import nl.giejay.android.tv.immich.ui.theme.MediaCardModel
import nl.giejay.android.tv.immich.ui.theme.NavDestination
import nl.giejay.android.tv.immich.ui.theme.PersonModel
import nl.giejay.android.tv.immich.ui.theme.ThemeComponents
import java.text.NumberFormat

private const val CARD_ASPECT_RATIO = 1.5f
private const val AVATAR_SIZE_DP = 110
private const val SELECTED_BADGE_SIZE_DP = 26
private const val SELECTED_BADGE_ICON_DP = 14
private const val SELECTED_BADGE_BORDER_DP = 2
private const val SELECTED_BADGE_INSET_DP = 4
private const val CARD_SCRIM_ALPHA = 0.82f
private const val NAV_ICON_SIZE_DP = 19
private const val NAV_ACTIVE_ALPHA = 0.14f

object DefaultThemeComponents : ThemeComponents {

    @Composable
    override fun MediaCard(
        model: MediaCardModel,
        onClick: () -> Unit,
        modifier: Modifier,
        onFocus: () -> Unit,
    ) {
        val colors = ImmichTheme.colors
        val spacing = ImmichTheme.spacing
        Box(
            modifier = modifier
                .aspectRatio(CARD_ASPECT_RATIO)
                .tvSelectable(
                    shape = ImmichTheme.shapes.card,
                    selected = model.selected,
                    onFocusChanged = { if (it) onFocus() },
                    onClick = onClick,
                )
                .background(colors.surface),
        ) {
            ImmichAsyncImage(
                url = model.thumbnailUrl,
                contentDescription = model.title,
                fallbackLabel = model.title,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, colors.background.copy(alpha = CARD_SCRIM_ALPHA)),
                        ),
                    ),
            )
            MediaCardBadge(
                model = model,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(spacing.xs),
            )
            MediaCardCaption(
                title = model.title,
                subtitle = model.subtitle,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(spacing.sm),
            )
        }
    }

    @Composable
    override fun PersonAvatar(
        model: PersonModel,
        onClick: () -> Unit,
        modifier: Modifier,
        onFocus: () -> Unit,
    ) {
        val colors = ImmichTheme.colors
        val spacing = ImmichTheme.spacing
        // Bento renders a bare circular portrait on the page background: no card, no caption
        // scrim. The focus ring hugs the circle (the design's accent ring with a dark gap).
        // The caller's modifier (test tag, focus requester) goes on the circle itself, which is the
        // focusable node; the name and photo count sit outside it.
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(modifier = Modifier.size(AVATAR_SIZE_DP.dp)) {
                Box(
                    modifier = modifier
                        .fillMaxSize()
                        .tvSelectable(
                            shape = CircleShape,
                            selected = model.selected,
                            bordered = false,
                            onFocusChanged = { if (it) onFocus() },
                            onClick = onClick,
                        ),
                ) {
                    PersonAvatarImage(model)
                }
                PersonAvatarBadgeOverlay(
                    model = model,
                    modifier = Modifier.align(Alignment.TopEnd),
                )
            }
            Spacer(modifier = Modifier.height(spacing.xs))
            Text(
                text = model.name,
                style = ImmichTheme.typography.title,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            model.photoCount?.let { count ->
                Text(
                    // Grouped the way the design shows it ("1,204 photos"); plurals carry the word.
                    text = pluralStringResource(
                        R.plurals.person_photo_count,
                        count,
                        remember(count) { NumberFormat.getIntegerInstance().format(count) },
                    ),
                    style = ImmichTheme.typography.caption,
                    color = colors.muted,
                    maxLines = 1,
                )
            }
        }
    }

    @Composable
    override fun NavItem(
        item: NavDestination,
        selected: Boolean,
        onClick: () -> Unit,
        modifier: Modifier,
    ) {
        val colors = ImmichTheme.colors
        val spacing = ImmichTheme.spacing
        val bg = if (selected) colors.accent.copy(alpha = NAV_ACTIVE_ALPHA) else Color.Transparent
        val fg = if (selected) colors.accent else colors.muted
        Row(
            modifier = modifier
                .tvSelectable(
                    shape = ImmichTheme.shapes.row,
                    selected = selected,
                    bordered = false,
                    onClick = onClick,
                )
                .background(bg)
                .padding(horizontal = spacing.sm, vertical = spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                painter = painterResource(navIconForSection(item.id)),
                contentDescription = stringResource(item.titleRes),
                tint = fg,
                modifier = Modifier.size(NAV_ICON_SIZE_DP.dp),
            )
        }
    }
}

@Composable
private fun PersonAvatarImage(model: PersonModel) {
    val colors = ImmichTheme.colors
    ImmichAsyncImage(
        url = model.thumbnailUrl,
        contentDescription = model.name,
        fallbackLabel = model.name,
        // The card behind a selected avatar is already surfaceVariant, so the fallback has to
        // contrast with it or the monogram circle disappears.
        fallbackColor = if (model.selected) colors.surface else colors.surfaceVariant,
        modifier = Modifier
            .fillMaxSize()
            .clip(CircleShape),
    )
}

@Composable
private fun PersonAvatarBadgeOverlay(
    model: PersonModel,
    modifier: Modifier = Modifier,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    when {
        model.selected -> PersonSelectedBadge(
            modifier = modifier
                .padding(SELECTED_BADGE_INSET_DP.dp)
                .testTag("person_selected_badge_${model.id}"),
        )
        !model.badge.isNullOrBlank() -> Text(
            text = model.badge,
            style = ImmichTheme.typography.caption,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier
                .padding(spacing.xxs)
                .clip(ImmichTheme.shapes.pill)
                .background(colors.scrim)
                .padding(horizontal = spacing.xs, vertical = spacing.xxs),
        )
    }
}

@Composable
private fun PersonSelectedBadge(modifier: Modifier = Modifier) {
    val colors = ImmichTheme.colors
    Box(
        modifier = modifier
            .size(SELECTED_BADGE_SIZE_DP.dp)
            .clip(CircleShape)
            .background(colors.accent)
            .border(SELECTED_BADGE_BORDER_DP.dp, colors.background, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_bento_check),
            contentDescription = null,
            tint = colors.onAccent,
            modifier = Modifier.size(SELECTED_BADGE_ICON_DP.dp),
        )
    }
}

@Composable
private fun MediaCardBadge(
    model: MediaCardModel,
    modifier: Modifier = Modifier,
) {
    val topBadge = when {
        model.selected -> "✓"
        model.badge != null -> model.badge
        model.isVideo -> "VIDEO"
        model.isFavorite -> "★"
        else -> null
    } ?: return
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    Text(
        text = topBadge,
        style = ImmichTheme.typography.caption,
        color = if (model.selected) colors.onAccent else colors.onSurface,
        modifier = modifier
            .clip(ImmichTheme.shapes.pill)
            .background(if (model.selected) colors.accent else colors.scrim)
            .padding(horizontal = spacing.xs, vertical = spacing.xxs),
    )
}

@Composable
private fun MediaCardCaption(
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
) {
    val colors = ImmichTheme.colors
    Column(modifier = modifier) {
        Text(
            text = title,
            style = ImmichTheme.typography.body,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = ImmichTheme.typography.caption,
                color = colors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
