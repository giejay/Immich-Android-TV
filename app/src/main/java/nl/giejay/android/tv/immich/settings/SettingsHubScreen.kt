package nl.giejay.android.tv.immich.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.settings.prefs.PrefRowCallbacks
import nl.giejay.android.tv.immich.settings.prefs.PrefScreenPane
import nl.giejay.android.tv.immich.settings.prefs.SlideshowSettingsPane
import nl.giejay.android.tv.immich.shared.prefs.ViewSlideshowPrefScreen
import nl.giejay.android.tv.immich.ui.components.focusEntryTarget
import nl.giejay.android.tv.immich.ui.components.tvSelectable
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

private const val CATEGORY_SIDEBAR_WIDTH_DP = 212
private const val CATEGORY_ROW_HEIGHT_DP = 38
private const val CATEGORY_ICON_DP = 18
private const val CATEGORY_SELECTED_BG_ALPHA = 0.14f
private const val DIVIDER_ALPHA = 0.6f

/**
 * Settings as one screen: categories on the left, the selected category's settings on the right.
 *
 * Focus rules (D-pad):
 * - Entering the category list from outside (nav rail, pane) lands on the selected category.
 * - Moving focus onto a category that shows in the pane selects it; launch categories
 *   (server, overlay editor, donate) only act on click.
 * - OK on the selected category enters the pane. A tap (touch screen, mouse) on another category
 *   selects it.
 * - Entering the pane returns to the item focused there last, else its first item (each pane
 *   remembers its own focus).
 */
@Composable
fun SettingsHubScreen(
    state: SettingsHubUiState,
    appearanceState: AppearanceUiState,
    onAppearanceAction: (AppearanceAction) -> Unit,
    onAction: (SettingsHubAction) -> Unit,
    onLaunchCategory: (SettingsCategory) -> Unit,
    onRunPrefAction: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = ImmichTheme.spacing
    val categoryRequesters = remember { SettingsCategory.entries.associateWith { FocusRequester() } }
    var paneHasFocus by remember { mutableStateOf(false) }

    // Registered before SettingsPaneContent so PrefScreenPane's BackHandler runs first for sub-screens/choices.
    BackHandler(enabled = paneHasFocus) {
        categoryRequesters[state.selected]?.let { runCatching { it.requestFocus() } }
    }

    Column(
        modifier = modifier
            .testTag("settings_hub_screen")
            .fillMaxSize()
            .background(ImmichTheme.colors.background)
            .padding(
                start = spacing.contentStart,
                end = spacing.contentEnd,
                top = spacing.screenVertical,
                bottom = spacing.screenVertical,
            )
            .focusEntryTarget { categoryRequesters[state.selected] },
    ) {
        Text(
            text = stringResource(R.string.settings),
            style = ImmichTheme.typography.display,
            color = ImmichTheme.colors.onBackground,
        )
        Spacer(modifier = Modifier.height(spacing.md))
        Row(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            SettingsCategoryList(
                selected = state.selected,
                requesters = categoryRequesters,
                onSelectCategory = { onAction(SettingsHubAction.SelectCategory(it)) },
                onLaunchCategory = onLaunchCategory,
                modifier = Modifier
                    .width(CATEGORY_SIDEBAR_WIDTH_DP.dp)
                    .fillMaxHeight()
                    .focusEntryTarget { categoryRequesters[state.selected] },
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(ImmichTheme.colors.border.copy(alpha = DIVIDER_ALPHA)),
            )
            // Keyed per category so the pane's focus memory starts fresh for each one.
            key(state.selected) {
                Box(
                    modifier = Modifier
                        .testTag("settings_pane")
                        .weight(1f)
                        .fillMaxHeight()
                        .onFocusChanged { paneHasFocus = it.hasFocus },
                ) {
                    SettingsPaneContent(state, appearanceState, onAppearanceAction, onAction, onRunPrefAction)
                }
            }
        }
    }
}

@Composable
private fun SettingsPaneContent(
    state: SettingsHubUiState,
    appearanceState: AppearanceUiState,
    onAppearanceAction: (AppearanceAction) -> Unit,
    onAction: (SettingsHubAction) -> Unit,
    onRunPrefAction: (String) -> Unit,
) {
    val screen = state.currentScreen
    val callbacks = PrefRowCallbacks(
        onToggle = { onAction(SettingsHubAction.Toggle(it)) },
        onToggleChoice = { onAction(SettingsHubAction.ToggleChoice(it)) },
        onSelectChoice = { key, value -> onAction(SettingsHubAction.SelectChoice(key, value)) },
        onStep = { key, delta -> onAction(SettingsHubAction.Step(key, delta)) },
        onOpenLink = { onAction(SettingsHubAction.OpenLink(it)) },
        onRunAction = onRunPrefAction,
    )
    when {
        state.selected.content == SettingsContent.Appearance -> AppearanceScreen(
            state = appearanceState,
            onAction = onAppearanceAction,
            modifier = Modifier.fillMaxSize(),
        )
        screen != null && screen.key == ViewSlideshowPrefScreen.key -> SlideshowSettingsPane(
            screen = screen,
            sections = state.sections,
            transition = state.slideshowTransition,
            focusRequest = state.focusRequest,
            handlesBack = state.handlesBack,
            onBack = { onAction(SettingsHubAction.Back) },
            onTransitionChange = { onAction(SettingsHubAction.SetSlideshowTransition(it)) },
            callbacks = callbacks,
            modifier = Modifier.fillMaxSize(),
        )
        screen != null -> Column(modifier = Modifier.fillMaxSize()) {
            if (state.screenStack.size == 1) {
                Text(
                    text = stringResource(state.selected.titleRes),
                    style = ImmichTheme.typography.title,
                    color = ImmichTheme.colors.onBackground,
                    modifier = Modifier
                        .testTag("settings_pane_title")
                        .padding(bottom = ImmichTheme.spacing.sm),
                )
            }
            PrefScreenPane(
                screen = screen,
                sections = state.sections,
                depth = state.screenStack.size,
                handlesBack = state.handlesBack,
                focusRequest = state.focusRequest,
                callbacks = callbacks,
                onBack = { onAction(SettingsHubAction.Back) },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun SettingsCategoryList(
    selected: SettingsCategory,
    requesters: Map<SettingsCategory, FocusRequester>,
    onSelectCategory: (SettingsCategory) -> Unit,
    onLaunchCategory: (SettingsCategory) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xxs),
    ) {
        SettingsCategory.entries.forEach { category ->
            SettingsCategoryRow(
                category = category,
                selected = category == selected,
                requester = requesters.getValue(category),
                onFocused = { if (category.showsInPane) onSelectCategory(category) },
                onClick = {
                    when {
                        !category.showsInPane -> onLaunchCategory(category)
                        category == selected -> focusManager.moveFocus(FocusDirection.Right)
                        // A tap clicks a category without focusing it first, so it is not selected yet.
                        else -> onSelectCategory(category)
                    }
                },
            )
        }
    }
}

@Composable
private fun SettingsCategoryRow(
    category: SettingsCategory,
    selected: Boolean,
    requester: FocusRequester,
    onFocused: () -> Unit,
    onClick: () -> Unit,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    val bg = if (selected) colors.accent.copy(alpha = CATEGORY_SELECTED_BG_ALPHA) else Color.Transparent
    val iconTint = if (selected) colors.accent else colors.muted
    val textColor = if (selected) colors.onSurface else colors.muted

    Row(
        modifier = Modifier
            .testTag("settings_category_${category.name}")
            .fillMaxWidth()
            .height(CATEGORY_ROW_HEIGHT_DP.dp)
            .focusRequester(requester)
            .tvSelectable(
                shape = ImmichTheme.shapes.row,
                selected = selected,
                bordered = false,
                onFocusChanged = { focused -> if (focused) onFocused() },
                onClick = onClick,
            )
            .background(bg)
            .padding(horizontal = spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Icon(
            painter = painterResource(category.iconRes),
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(CATEGORY_ICON_DP.dp),
        )
        Text(
            text = stringResource(category.titleRes),
            style = ImmichTheme.typography.subtitle,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
