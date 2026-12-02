package nl.giejay.android.tv.immich.settings

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.components.tvSelectable
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

private const val CATEGORY_SIDEBAR_WIDTH_DP = 176
private const val CATEGORY_ROW_HEIGHT_DP = 32
private const val CATEGORY_ICON_DP = 14

enum class SettingsCategory(
    @StringRes val titleRes: Int,
    @DrawableRes val iconRes: Int,
) {
    SERVER(R.string.settings_category_server, R.drawable.ic_bento_server),
    APPEARANCE(R.string.settings_category_appearance, R.drawable.ic_bento_home),
    VIEW(R.string.settings_category_view, R.drawable.ic_bento_view),
    OVERLAY(R.string.settings_category_overlay, R.drawable.ic_bento_overlay),
    SCREENSAVER(R.string.settings_category_screensaver, R.drawable.ic_bento_screensaver),
    CHANNELS(R.string.settings_category_channels, R.drawable.ic_bento_albums),
    DEBUG(R.string.settings_category_debug, R.drawable.ic_bento_debug),
    DONATE(R.string.donate, R.drawable.ic_bento_play),
}

@Composable
fun SettingsHubScreen(
    appearanceState: AppearanceUiState,
    onAppearanceAction: (AppearanceAction) -> Unit,
    onSelectCategory: (SettingsCategory) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = ImmichTheme.spacing
    Column(
        modifier = modifier
            .testTag("settings_hub_screen")
            .fillMaxSize()
            .background(ImmichTheme.colors.background)
            .padding(horizontal = spacing.screenHorizontal, vertical = spacing.screenVertical),
    ) {
        Text(
            text = stringResource(R.string.settings),
            style = ImmichTheme.typography.display,
            color = ImmichTheme.colors.onBackground,
        )
        Spacer(modifier = Modifier.height(spacing.md))
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.lg),
        ) {
            SettingsCategoryList(
                onSelectCategory = onSelectCategory,
                modifier = Modifier
                    .width(CATEGORY_SIDEBAR_WIDTH_DP.dp)
                    .fillMaxHeight(),
            )
            AppearanceScreen(
                state = appearanceState,
                onAction = onAppearanceAction,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun SettingsCategoryList(
    onSelectCategory: (SettingsCategory) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = ImmichTheme.spacing
    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(spacing.xxs),
    ) {
        items(SettingsCategory.entries, key = { it.name }) { category ->
            val selected = category == SettingsCategory.APPEARANCE
            SettingsCategoryRow(
                category = category,
                selected = selected,
                onClick = { onSelectCategory(category) },
            )
        }
    }
}

@Composable
private fun SettingsCategoryRow(
    category: SettingsCategory,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    val bg = if (selected) colors.surfaceRaised else Color.Transparent
    val iconTint = if (selected) colors.accent else colors.muted
    val textColor = if (selected) colors.onSurface else colors.muted

    Row(
        modifier = Modifier
            .testTag("settings_category_${category.name}")
            .fillMaxWidth()
            .height(CATEGORY_ROW_HEIGHT_DP.dp)
            .tvSelectable(
                shape = ImmichTheme.shapes.chip,
                selected = selected,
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
            style = ImmichTheme.typography.label,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = textColor,
        )
    }
}
