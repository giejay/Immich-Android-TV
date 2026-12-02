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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.shared.prefs.NavPosition
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme
import nl.giejay.android.tv.immich.ui.theme.NavDestination

private const val RAIL_WIDTH_DP = 216
private const val DIVIDER_DP = 1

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
            RailDivider()
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) { content() }
        }
        NavPosition.RIGHT -> Row(modifier = rootModifier) {
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) { content() }
            RailDivider()
            NavRail(destinations = destinations, selectedId = selectedId, onSelect = onSelect)
        }
        NavPosition.TOP -> Column(modifier = rootModifier) {
            TopNavBar(destinations = destinations, selectedId = selectedId, onSelect = onSelect)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(DIVIDER_DP.dp)
                    .background(ImmichTheme.colors.border),
            )
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) { content() }
        }
    }
}

@Composable
private fun RailDivider() {
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .width(DIVIDER_DP.dp)
            .background(ImmichTheme.colors.border),
    )
}

@Composable
private fun NavRail(
    destinations: List<NavDestination>,
    selectedId: String,
    onSelect: (String) -> Unit,
) {
    val spacing = ImmichTheme.spacing
    val components = ImmichTheme.components
    Column(
        modifier = Modifier
            .width(RAIL_WIDTH_DP.dp)
            .fillMaxHeight()
            .background(ImmichTheme.colors.surface)
            .padding(horizontal = spacing.md, vertical = spacing.screenVertical),
    ) {
        Text(
            text = stringResource(R.string.app_name),
            style = ImmichTheme.typography.title,
            color = ImmichTheme.colors.onSurface,
        )
        Spacer(modifier = Modifier.height(spacing.md))
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
            contentPadding = PaddingValues(vertical = spacing.xxs),
        ) {
            items(destinations, key = { it.id }) { destination ->
                components.NavItem(
                    item = destination,
                    selected = destination.id == selectedId,
                    onClick = { onSelect(destination.id) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("nav_item_${destination.id}"),
                )
            }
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
            .background(ImmichTheme.colors.surface)
            .padding(horizontal = spacing.screenHorizontal, vertical = spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.lg),
    ) {
        Text(
            text = stringResource(R.string.app_name),
            style = ImmichTheme.typography.title,
            color = ImmichTheme.colors.onSurface,
        )
        LazyRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            items(destinations, key = { it.id }) { destination ->
                components.NavItem(
                    item = destination,
                    selected = destination.id == selectedId,
                    onClick = { onSelect(destination.id) },
                    modifier = Modifier.testTag("nav_item_${destination.id}"),
                )
            }
        }
    }
}
