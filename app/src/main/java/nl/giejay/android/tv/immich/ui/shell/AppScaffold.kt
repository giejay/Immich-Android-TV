package nl.giejay.android.tv.immich.ui.shell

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.home.HomeSection
import nl.giejay.android.tv.immich.shared.prefs.NavPosition
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme
import nl.giejay.android.tv.immich.ui.theme.NavDestination

private const val RAIL_WIDTH_DP = 64
private const val BRAND_BOX_DP = 28
private const val BRAND_ICON_DP = 15
private const val NAV_BUTTON_WIDTH_DP = 40
private const val NAV_BUTTON_HEIGHT_DP = 32

@Composable
fun AppScaffold(
    destinations: List<NavDestination>,
    selectedId: String,
    navPosition: NavPosition,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val rootModifier = modifier
        .fillMaxSize()
        .background(ImmichTheme.colors.background)
        .testTag("app_scaffold_${navPosition.name.lowercase()}")

    when (navPosition) {
        NavPosition.LEFT -> Row(modifier = rootModifier) {
            NavRail(destinations = destinations, selectedId = selectedId, onSelect = onSelect)
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) { content() }
        }
        NavPosition.RIGHT -> Row(modifier = rootModifier) {
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) { content() }
            NavRail(destinations = destinations, selectedId = selectedId, onSelect = onSelect)
        }
        NavPosition.TOP -> Column(modifier = rootModifier) {
            TopNavBar(destinations = destinations, selectedId = selectedId, onSelect = onSelect)
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) { content() }
        }
    }
}

@Composable
private fun BrandBadge() {
    val colors = ImmichTheme.colors
    Box(
        modifier = Modifier
            .size(BRAND_BOX_DP.dp)
            .clip(ImmichTheme.shapes.chip)
            .background(colors.accent),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_bento_brand),
            contentDescription = stringResource(R.string.app_name),
            tint = colors.onAccent,
            modifier = Modifier.size(BRAND_ICON_DP.dp),
        )
    }
}

@Composable
private fun NavRail(
    destinations: List<NavDestination>,
    selectedId: String,
    onSelect: (String) -> Unit,
) {
    val spacing = ImmichTheme.spacing
    val components = ImmichTheme.components
    val primary = destinations.filterNot { it.id == HomeSection.SETTINGS.name }
    val settings = destinations.firstOrNull { it.id == HomeSection.SETTINGS.name }

    Column(
        modifier = Modifier
            .width(RAIL_WIDTH_DP.dp)
            .fillMaxHeight()
            .padding(vertical = spacing.screenVertical),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BrandBadge()
        Spacer(modifier = Modifier.height(spacing.md))
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(spacing.xxs),
            contentPadding = PaddingValues(vertical = spacing.xxs),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            items(primary, key = { it.id }) { destination ->
                components.NavItem(
                    item = destination,
                    selected = destination.id == selectedId,
                    onClick = { onSelect(destination.id) },
                    modifier = Modifier
                        .size(width = NAV_BUTTON_WIDTH_DP.dp, height = NAV_BUTTON_HEIGHT_DP.dp)
                        .testTag("nav_item_${destination.id}"),
                )
            }
        }
        if (settings != null) {
            components.NavItem(
                item = settings,
                selected = settings.id == selectedId,
                onClick = { onSelect(settings.id) },
                modifier = Modifier
                    .size(width = NAV_BUTTON_WIDTH_DP.dp, height = NAV_BUTTON_HEIGHT_DP.dp)
                    .testTag("nav_item_${settings.id}"),
            )
        }
    }
}

@Composable
private fun TopNavBar(
    destinations: List<NavDestination>,
    selectedId: String,
    onSelect: (String) -> Unit,
) {
    val spacing = ImmichTheme.spacing
    val components = ImmichTheme.components
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.screenHorizontal, vertical = spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        BrandBadge()
        LazyRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            items(destinations, key = { it.id }) { destination ->
                components.NavItem(
                    item = destination,
                    selected = destination.id == selectedId,
                    onClick = { onSelect(destination.id) },
                    modifier = Modifier
                        .height(NAV_BUTTON_HEIGHT_DP.dp)
                        .testTag("nav_item_${destination.id}"),
                )
            }
        }
    }
}
