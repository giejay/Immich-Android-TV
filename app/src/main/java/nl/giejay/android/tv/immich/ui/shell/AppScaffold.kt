package nl.giejay.android.tv.immich.ui.shell

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.home.HOME_OVERVIEW_ID
import nl.giejay.android.tv.immich.home.HomeSection
import nl.giejay.android.tv.immich.shared.prefs.NavPosition
import nl.giejay.android.tv.immich.ui.components.focusEntryTarget
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme
import nl.giejay.android.tv.immich.ui.theme.NavDestination

private const val RAIL_WIDTH_DP = 64
private const val BRAND_LOGO_DP = 32
private const val NAV_BUTTON_WIDTH_DP = 44
private const val NAV_BUTTON_HEIGHT_DP = 40

/**
 * App shell: a nav rail (left/right) or top bar around [content].
 *
 * Focus: entering the nav lands on the selected destination. Where focus lands when entering
 * [content] is the content's job (see "D-pad focus rules" in docs/architecture/redesign.md): the
 * Bento home, section screens and settings panes restore their last item.
 */
@Composable
fun AppScaffold(
    destinations: List<NavDestination>,
    selectedId: String,
    navPosition: NavPosition,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val itemRequesters = remember { mutableMapOf<String, FocusRequester>() }
    var navHasFocus by remember { mutableStateOf(false) }
    val hasHome = destinations.any { it.id == HOME_OVERVIEW_ID }
    val focusScope = rememberCoroutineScope()

    // Registered before content() so inner BackHandlers (e.g. PrefScreenPane) run first.
    BackHandler(enabled = !navHasFocus || (hasHome && selectedId != HOME_OVERVIEW_ID)) {
        if (!navHasFocus) {
            itemRequesters[selectedId]?.let { runCatching { it.requestFocus() } }
        } else {
            onSelect(HOME_OVERVIEW_ID)
            focusScope.launch {
                withFrameNanos { }
                itemRequesters[HOME_OVERVIEW_ID]?.let { runCatching { it.requestFocus() } }
            }
        }
    }

    val rootModifier = modifier
        .fillMaxSize()
        .background(ImmichTheme.colors.background)
        .testTag("app_scaffold_${navPosition.name.lowercase()}")

    when (navPosition) {
        NavPosition.LEFT -> Row(modifier = rootModifier) {
            NavRail(
                destinations = destinations,
                selectedId = selectedId,
                itemRequesters = itemRequesters,
                onNavFocusChanged = { navHasFocus = it },
                onSelect = onSelect,
            )
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) { content() }
        }
        NavPosition.RIGHT -> Row(modifier = rootModifier) {
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) { content() }
            NavRail(
                destinations = destinations,
                selectedId = selectedId,
                itemRequesters = itemRequesters,
                onNavFocusChanged = { navHasFocus = it },
                onSelect = onSelect,
            )
        }
        NavPosition.TOP -> Column(modifier = rootModifier) {
            TopNavBar(
                destinations = destinations,
                selectedId = selectedId,
                itemRequesters = itemRequesters,
                onNavFocusChanged = { navHasFocus = it },
                onSelect = onSelect,
            )
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) { content() }
        }
    }
}

@Composable
private fun BrandBadge() {
    Image(
        painter = painterResource(R.drawable.icon),
        contentDescription = stringResource(R.string.app_name),
        modifier = Modifier
            .size(BRAND_LOGO_DP.dp)
            .testTag("brand_logo"),
    )
}

@Composable
private fun NavRail(
    destinations: List<NavDestination>,
    selectedId: String,
    itemRequesters: MutableMap<String, FocusRequester>,
    onNavFocusChanged: (Boolean) -> Unit,
    onSelect: (String) -> Unit,
) {
    val spacing = ImmichTheme.spacing
    val primary = destinations.filterNot { it.id == HomeSection.SETTINGS.name }
    val settings = destinations.firstOrNull { it.id == HomeSection.SETTINGS.name }
    val listState = rememberLazyListState()
    val selectedPrimaryIndex = primary.indexOfFirst { it.id == selectedId }
    var hasFocus by remember { mutableStateOf(false) }

    LaunchedEffect(selectedPrimaryIndex) {
        if (selectedPrimaryIndex >= 0 &&
            listState.layoutInfo.visibleItemsInfo.none { it.index == selectedPrimaryIndex }
        ) {
            listState.scrollToItem(selectedPrimaryIndex)
        }
    }

    LaunchedEffect(selectedId) {
        if (hasFocus) {
            withFrameNanos { }
            itemRequesters[selectedId]?.let { runCatching { it.requestFocus() } }
        }
    }

    Column(
        modifier = Modifier
            .width(RAIL_WIDTH_DP.dp)
            .fillMaxHeight()
            .padding(vertical = spacing.screenVertical)
            .onFocusChanged {
                hasFocus = it.hasFocus
                onNavFocusChanged(it.hasFocus)
            }
            .focusEntryTarget { itemRequesters[selectedId] },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BrandBadge()
        Spacer(modifier = Modifier.height(spacing.md))
        NavRailList(
            listState = listState,
            primary = primary,
            selectedId = selectedId,
            itemRequesters = itemRequesters,
            onSelect = onSelect,
            modifier = Modifier.weight(1f),
        )
        if (settings != null) {
            val settingsRequester = remember(settings.id) {
                itemRequesters.getOrPut(settings.id) { FocusRequester() }
            }
            NavRailButton(
                destination = settings,
                selectedId = selectedId,
                requester = settingsRequester,
                onSelect = onSelect,
            )
        }
    }
}

@Composable
private fun NavRailList(
    listState: androidx.compose.foundation.lazy.LazyListState,
    primary: List<NavDestination>,
    selectedId: String,
    itemRequesters: MutableMap<String, FocusRequester>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = ImmichTheme.spacing
    LazyColumn(
        state = listState,
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(spacing.xxs),
        contentPadding = PaddingValues(vertical = spacing.xxs),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        items(primary, key = { it.id }) { destination ->
            val requester = remember(destination.id) {
                itemRequesters.getOrPut(destination.id) { FocusRequester() }
            }
            NavRailButton(
                destination = destination,
                selectedId = selectedId,
                requester = requester,
                onSelect = onSelect,
            )
        }
    }
}

@Composable
private fun NavRailButton(
    destination: NavDestination,
    selectedId: String,
    requester: FocusRequester,
    onSelect: (String) -> Unit,
) {
    ImmichTheme.components.NavItem(
        item = destination,
        selected = destination.id == selectedId,
        onClick = { onSelect(destination.id) },
        modifier = Modifier
            .size(width = NAV_BUTTON_WIDTH_DP.dp, height = NAV_BUTTON_HEIGHT_DP.dp)
            .focusRequester(requester)
            .testTag("nav_item_${destination.id}"),
    )
}

@Composable
private fun TopNavBar(
    destinations: List<NavDestination>,
    selectedId: String,
    itemRequesters: MutableMap<String, FocusRequester>,
    onNavFocusChanged: (Boolean) -> Unit,
    onSelect: (String) -> Unit,
) {
    val spacing = ImmichTheme.spacing
    val components = ImmichTheme.components
    val listState = rememberLazyListState()
    val selectedIndex = destinations.indexOfFirst { it.id == selectedId }
    var hasFocus by remember { mutableStateOf(false) }

    LaunchedEffect(selectedIndex) {
        if (selectedIndex >= 0 &&
            listState.layoutInfo.visibleItemsInfo.none { it.index == selectedIndex }
        ) {
            listState.scrollToItem(selectedIndex)
        }
    }

    LaunchedEffect(selectedId) {
        if (hasFocus) {
            withFrameNanos { }
            itemRequesters[selectedId]?.let { runCatching { it.requestFocus() } }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.screenHorizontal, vertical = spacing.sm)
            .onFocusChanged {
                hasFocus = it.hasFocus
                onNavFocusChanged(it.hasFocus)
            }
            .focusEntryTarget { itemRequesters[selectedId] },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        BrandBadge()
        LazyRow(
            state = listState,
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            items(destinations, key = { it.id }) { destination ->
                val requester = remember(destination.id) {
                    itemRequesters.getOrPut(destination.id) { FocusRequester() }
                }
                components.NavItem(
                    item = destination,
                    selected = destination.id == selectedId,
                    onClick = { onSelect(destination.id) },
                    modifier = Modifier
                        .height(NAV_BUTTON_HEIGHT_DP.dp)
                        .focusRequester(requester)
                        .testTag("nav_item_${destination.id}"),
                )
            }
        }
    }
}
