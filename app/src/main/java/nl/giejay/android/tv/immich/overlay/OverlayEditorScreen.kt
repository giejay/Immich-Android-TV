package nl.giejay.android.tv.immich.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.shared.prefs.MetaDataScreen
import nl.giejay.android.tv.immich.ui.components.BentoSwitch
import nl.giejay.android.tv.immich.ui.components.TvChip
import nl.giejay.android.tv.immich.ui.components.TvPillButton
import nl.giejay.android.tv.immich.ui.components.tvSelectable
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme
import nl.giejay.mediaslider.model.MetaDataType
import nl.giejay.mediaslider.overlay.OverlayField
import nl.giejay.mediaslider.overlay.OverlayVisibility
import nl.giejay.mediaslider.overlay.Readability
import nl.giejay.mediaslider.overlay.TextScale

private const val LEFT_PANE_WEIGHT = 0.56f
private const val RIGHT_PANE_WEIGHT = 0.44f

@Composable
fun OverlayEditorScreen(
    state: OverlayEditorUiState,
    onAction: (OverlayEditorAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing

    Column(
        modifier = modifier
            .testTag("overlay_editor_screen")
            .fillMaxSize()
            .background(colors.background)
            .padding(horizontal = spacing.screenHorizontal, vertical = spacing.screenVertical),
    ) {
        OverlayEditorHeader(state = state, onAction = onAction)
        Spacer(modifier = Modifier.height(spacing.md))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(spacing.lg),
        ) {
            OverlayLeftPane(
                state = state,
                onAction = onAction,
                modifier = Modifier
                    .weight(LEFT_PANE_WEIGHT)
                    .fillMaxHeight(),
            )
            OverlayRightPane(
                state = state,
                onAction = onAction,
                modifier = Modifier
                    .weight(RIGHT_PANE_WEIGHT)
                    .fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun OverlayEditorHeader(
    state: OverlayEditorUiState,
    onAction: (OverlayEditorAction) -> Unit,
) {
    val spacing = ImmichTheme.spacing
    val colors = ImmichTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
            Text(
                text = stringResource(R.string.overlay_breadcrumb),
                style = ImmichTheme.typography.caption,
                color = colors.muted,
            )
            Text(
                text = stringResource(R.string.overlay_editor_title),
                style = ImmichTheme.typography.display,
                color = colors.onBackground,
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        Text(
            text = stringResource(R.string.overlay_layout_for),
            style = ImmichTheme.typography.caption,
            color = colors.muted,
        )
        SegmentedTargetToggle(state = state, onAction = onAction)
        if (state.screen == MetaDataScreen.SCREENSAVER) {
            ScreensaverSameLayoutToggle(
                checked = state.screensaverUsesSliderOverlay,
                onToggle = { onAction(OverlayEditorAction.SetScreensaverUsesSliderOverlay(it)) },
            )
        }
        TvPillButton(
            label = stringResource(R.string.overlay_reset_defaults),
            onClick = { onAction(OverlayEditorAction.ResetToDefaults) },
        )
    }
}

@Composable
private fun SegmentedTargetToggle(
    state: OverlayEditorUiState,
    onAction: (OverlayEditorAction) -> Unit,
) {
    val spacing = ImmichTheme.spacing
    Row(
        modifier = Modifier
            .clip(ImmichTheme.shapes.pill)
            .background(ImmichTheme.colors.surface)
            .padding(spacing.xxs),
        horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
    ) {
        TvChip(
            label = stringResource(R.string.overlay_target_slideshow),
            selected = state.screen == MetaDataScreen.VIEWER,
            onClick = { onAction(OverlayEditorAction.SelectScreen(MetaDataScreen.VIEWER)) },
        )
        TvChip(
            label = stringResource(R.string.overlay_target_screensaver),
            selected = state.screen == MetaDataScreen.SCREENSAVER,
            onClick = { onAction(OverlayEditorAction.SelectScreen(MetaDataScreen.SCREENSAVER)) },
        )
    }
}

@Composable
private fun ScreensaverSameLayoutToggle(
    checked: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    val spacing = ImmichTheme.spacing
    val colors = ImmichTheme.colors
    Row(
        modifier = Modifier
            .tvSelectable(
                shape = ImmichTheme.shapes.pill,
                selected = checked,
                onClick = { onToggle(!checked) },
            )
            .background(colors.surface)
            .padding(horizontal = spacing.sm, vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Text(
            text = stringResource(R.string.screensaver_uses_slider_overlay),
            style = ImmichTheme.typography.caption,
            color = colors.muted,
        )
        BentoSwitch(checked = checked)
    }
}

@Composable
private fun OverlayLeftPane(
    state: OverlayEditorUiState,
    onAction: (OverlayEditorAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = ImmichTheme.spacing
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        OverlayPreviewCanvas(
            layout = state.layout,
            selectedZone = state.selectedZone,
            onSelectZone = { onAction(OverlayEditorAction.SelectZone(it)) },
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("overlay_preview_canvas"),
        )
        OverlayStyleBar(state = state, onAction = onAction)
        Text(
            text = stringResource(R.string.overlay_hint_bar),
            style = ImmichTheme.typography.caption,
            color = ImmichTheme.colors.muted,
        )
    }
}

@Composable
private fun OverlayStyleBar(
    state: OverlayEditorUiState,
    onAction: (OverlayEditorAction) -> Unit,
) {
    val spacing = ImmichTheme.spacing
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing.lg),
        verticalAlignment = Alignment.Bottom,
    ) {
        SegmentedStyleGroup(
            label = stringResource(R.string.overlay_scale_label).uppercase(),
            options = TextScale.entries,
            selected = state.layout.textScale,
            labelProvider = { stringResource(it.labelRes()) },
            onSelect = { onAction(OverlayEditorAction.SetTextScale(it)) },
        )
        SegmentedStyleGroup(
            label = stringResource(R.string.overlay_readability_label).uppercase(),
            options = Readability.entries,
            selected = state.layout.readability,
            labelProvider = { stringResource(it.labelRes()) },
            onSelect = { onAction(OverlayEditorAction.SetReadability(it)) },
        )
        SegmentedStyleGroup(
            label = stringResource(R.string.overlay_visibility_label).uppercase(),
            options = OverlayVisibility.entries,
            selected = state.layout.visibility,
            labelProvider = { stringResource(it.labelRes()) },
            onSelect = { onAction(OverlayEditorAction.SetVisibility(it)) },
        )
    }
}

@Composable
private fun <T> SegmentedStyleGroup(
    label: String,
    options: List<T>,
    selected: T,
    labelProvider: @Composable (T) -> String,
    onSelect: (T) -> Unit,
) {
    val spacing = ImmichTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        Text(
            text = label,
            style = ImmichTheme.typography.caption,
            color = ImmichTheme.colors.muted,
        )
        Row(
            modifier = Modifier
                .clip(ImmichTheme.shapes.pill)
                .background(ImmichTheme.colors.surface)
                .padding(spacing.xxs),
            horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
        ) {
            options.forEach { option ->
                TvChip(
                    label = labelProvider(option),
                    selected = option == selected,
                    onClick = { onSelect(option) },
                )
            }
        }
    }
}

@Composable
private fun OverlayRightPane(
    state: OverlayEditorUiState,
    onAction: (OverlayEditorAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state.screen == MetaDataScreen.SCREENSAVER && state.screensaverUsesSliderOverlay) {
        ReusingSlideshowNotice(modifier = modifier)
        return
    }

    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    val fields = state.fieldsInSelectedZone
    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = stringResource(state.selectedZone.labelRes()),
                    style = ImmichTheme.typography.title,
                    color = colors.onBackground,
                )
                Text(
                    text = stringResource(R.string.overlay_fields_count, fields.size),
                    style = ImmichTheme.typography.caption,
                    color = colors.muted,
                )
            }
        }
        if (fields.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.overlay_empty_zone),
                    style = ImmichTheme.typography.body,
                    color = colors.muted,
                    modifier = Modifier.padding(vertical = spacing.sm),
                )
            }
        } else {
            itemsIndexed(fields, key = { _, field -> field.type.name }) { index, field ->
                ZoneFieldRow(
                    field = field,
                    canMoveUp = index > 0,
                    canMoveDown = index < fields.lastIndex,
                    onAction = onAction,
                )
            }
        }
        item {
            AvailableFieldsSection(
                availableFieldTypes = state.availableFieldTypes,
                onAddField = { onAction(OverlayEditorAction.AddField(it)) },
            )
        }
    }
}

@Composable
private fun ReusingSlideshowNotice(modifier: Modifier = Modifier) {
    val colors = ImmichTheme.colors
    Column(
        modifier = modifier
            .clip(ImmichTheme.shapes.card)
            .background(colors.surface)
            .padding(ImmichTheme.spacing.lg),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.overlay_reusing_slideshow_notice),
            style = ImmichTheme.typography.subtitle,
            color = colors.onSurface,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AvailableFieldsSection(
    availableFieldTypes: List<MetaDataType>,
    onAddField: (MetaDataType) -> Unit,
) {
    val context = LocalContext.current
    val spacing = ImmichTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        Spacer(modifier = Modifier.height(spacing.sm))
        Text(
            text = stringResource(R.string.overlay_available_fields).uppercase(),
            style = ImmichTheme.typography.caption,
            color = ImmichTheme.colors.muted,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            availableFieldTypes.forEach { type ->
                TvChip(
                    label = "+ ${type.getTitle(context)}",
                    selected = false,
                    onClick = { onAddField(type) },
                )
            }
        }
    }
}

@Composable
private fun ZoneFieldRow(
    field: OverlayField,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onAction: (OverlayEditorAction) -> Unit,
) {
    val context = LocalContext.current
    val spacing = ImmichTheme.spacing
    val colors = ImmichTheme.colors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ImmichTheme.shapes.card)
            .background(colors.surface)
            .padding(horizontal = spacing.sm, vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Text(
            text = field.type.getTitle(context),
            style = ImmichTheme.typography.body,
            color = colors.onSurface,
            modifier = Modifier.weight(1f),
        )
        TvChip(
            label = stringResource(field.size.labelRes()),
            selected = true,
            onClick = { onAction(OverlayEditorAction.CycleFieldSize(field.type)) },
        )
        TvChip(
            label = "↑",
            selected = false,
            enabled = canMoveUp,
            onClick = { onAction(OverlayEditorAction.MoveField(field.type, -1)) },
        )
        TvChip(
            label = "↓",
            selected = false,
            enabled = canMoveDown,
            onClick = { onAction(OverlayEditorAction.MoveField(field.type, 1)) },
        )
        TvPillButton(
            label = stringResource(R.string.overlay_remove_field),
            destructive = true,
            onClick = { onAction(OverlayEditorAction.RemoveField(field.type)) },
        )
    }
}
