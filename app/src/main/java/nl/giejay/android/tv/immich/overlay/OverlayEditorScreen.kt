package nl.giejay.android.tv.immich.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.shared.prefs.MetaDataScreen
import nl.giejay.android.tv.immich.ui.components.BentoSwitch
import nl.giejay.android.tv.immich.ui.components.TvChip
import nl.giejay.android.tv.immich.ui.components.TvSegmentedControl
import nl.giejay.android.tv.immich.ui.components.tvSelectable
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme
import nl.giejay.mediaslider.overlay.OverlayVisibility
import nl.giejay.mediaslider.overlay.Readability
import nl.giejay.mediaslider.overlay.TextBrightness
import nl.giejay.mediaslider.overlay.TextScale
import java.text.NumberFormat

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
            .padding(
                start = spacing.contentStart,
                end = spacing.contentEnd,
                top = spacing.screenVertical,
                bottom = spacing.screenVertical,
            ),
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
            OverlayFieldsPane(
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
        TvSegmentedControl(
            options = MetaDataScreen.entries,
            selected = state.screen,
            labelProvider = { stringResource(it.labelRes()) },
            onSelect = { onAction(OverlayEditorAction.SelectScreen(it)) },
            modifier = Modifier.testTag("overlay_target_segments"),
        )
        // The design keeps this switch in the header regardless of which target is being edited:
        // it is the reason the Screensaver tab can be read-only.
        ScreensaverSameLayoutToggle(
            checked = state.screensaverUsesSliderOverlay,
            onToggle = { onAction(OverlayEditorAction.SetScreensaverUsesSliderOverlay(it)) },
        )
        TvChip(
            label = stringResource(R.string.overlay_reset_defaults),
            selected = false,
            onClick = { onAction(OverlayEditorAction.ResetToDefaults) },
            modifier = Modifier.testTag("overlay_reset"),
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
                bordered = false,
                onClick = { onToggle(!checked) },
            )
            .background(colors.surface)
            .padding(horizontal = spacing.sm, vertical = spacing.xxs)
            .testTag("overlay_screensaver_reuse"),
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
    val locale = LocalLocale.current.platformLocale
    val percent = remember(locale) { NumberFormat.getPercentInstance(locale) }
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        maxItemsInEachRow = 2,
        horizontalArrangement = Arrangement.spacedBy(spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        SegmentedStyleGroup(
            label = stringResource(R.string.overlay_scale_label),
            options = TextScale.entries,
            selected = state.layout.textScale,
            labelProvider = { stringResource(it.labelRes()) },
            onSelect = { onAction(OverlayEditorAction.SetTextScale(it)) },
        )
        SegmentedStyleGroup(
            label = stringResource(R.string.overlay_brightness_label),
            options = TextBrightness.entries,
            selected = state.layout.textBrightness,
            labelProvider = { percent.format(it.factor) },
            onSelect = { onAction(OverlayEditorAction.SetTextBrightness(it)) },
        )
        SegmentedStyleGroup(
            label = stringResource(R.string.overlay_readability_label),
            options = Readability.entries,
            selected = state.layout.readability,
            labelProvider = { stringResource(it.labelRes()) },
            onSelect = { onAction(OverlayEditorAction.SetReadability(it)) },
        )
        SegmentedStyleGroup(
            label = stringResource(R.string.overlay_visibility_label),
            options = OverlayVisibility.entries,
            selected = state.layout.visibility,
            labelProvider = { stringResource(it.labelRes()) },
            onSelect = { onAction(OverlayEditorAction.SetVisibility(it)) },
        )
    }
}

@Composable
private fun <T> FlowRowScope.SegmentedStyleGroup(
    label: String,
    options: List<T>,
    selected: T,
    labelProvider: @Composable (T) -> String,
    onSelect: (T) -> Unit,
) {
    val spacing = ImmichTheme.spacing
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        Text(
            text = label,
            style = ImmichTheme.typography.caption,
            color = ImmichTheme.colors.muted,
        )
        TvSegmentedControl(
            options = options,
            selected = selected,
            labelProvider = labelProvider,
            onSelect = onSelect,
            optionModifier = { option -> Modifier.semantics { this.selected = option == selected } },
        )
    }
}
