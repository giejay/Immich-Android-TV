package nl.giejay.android.tv.immich.settings.prefs

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.settings.PaneFocusRequest
import nl.giejay.android.tv.immich.shared.prefs.PrefScreen
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_INTERVAL
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_MERGE_PORTRAIT_PHOTOS
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_METADATA_CUSTOMIZER
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_ONLY_USE_THUMBNAILS
import nl.giejay.android.tv.immich.shared.prefs.SlideshowTransition
import nl.giejay.android.tv.immich.ui.components.TvChip
import nl.giejay.android.tv.immich.ui.components.TvIconPill
import nl.giejay.android.tv.immich.ui.components.TvSegmentedControl
import nl.giejay.android.tv.immich.ui.components.TvToggleRow
import nl.giejay.android.tv.immich.ui.components.focusEntryTarget
import nl.giejay.android.tv.immich.ui.components.tvSelectable
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme
import kotlin.math.max
import kotlin.math.min

private const val SETTING_ROW_HEIGHT_DP = 38
private const val PREVIEW_WIDTH_DP = 216
private const val PREVIEW_HEIGHT_DP = 122
private const val PREVIEW_TEXT_ALPHA = 0.75f
private const val EDIT_CHEVRON_DP = 14
private const val SECONDS_PER_MINUTE = 60

/**
 * The Slideshow settings pane: the core slideshow controls on one calm surface next to a live
 * preview, instead of two sub-screens deep. The remaining fine-tuning (display options and motion
 * effects) stays reachable through the quiet chips at the bottom.
 */
@Composable
fun SlideshowSettingsPane(
    screen: PrefScreen,
    sections: List<PrefSection>,
    transition: SlideshowTransition,
    focusRequest: PaneFocusRequest?,
    handlesBack: Boolean,
    onBack: () -> Unit,
    onTransitionChange: (SlideshowTransition) -> Unit,
    callbacks: PrefRowCallbacks,
    modifier: Modifier = Modifier,
) {
    // The row labels are not focusable; the pane opens on the interval stepper's minus pill.
    val entryRequester = remember { FocusRequester() }
    BackHandler(enabled = handlesBack, onBack = onBack)
    // Focus the first control whenever the pane opens or the view model asks for a focus move.
    LaunchedEffect(focusRequest?.id) {
        runCatching { entryRequester.requestFocus() }
    }

    Column(
        modifier = modifier
            .testTag("pref_pane_${screen.key}")
            .focusEntryTarget { entryRequester },
    ) {
        SubScreenTitle(screen)
        Row(horizontalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.lg)) {
            SlideshowControls(
                sections = sections,
                transition = transition,
                entryRequester = entryRequester,
                onTransitionChange = onTransitionChange,
                callbacks = callbacks,
                modifier = Modifier.weight(1f),
            )
            LivePreviewCard()
        }
    }
}

/** The flat stack of slideshow controls; the fine-tuning links stay as quiet chips at the end. */
@Composable
private fun SlideshowControls(
    sections: List<PrefSection>,
    transition: SlideshowTransition,
    entryRequester: FocusRequester,
    onTransitionChange: (SlideshowTransition) -> Unit,
    callbacks: PrefRowCallbacks,
    modifier: Modifier = Modifier,
) {
    val rows = remember(sections) { sections.flatMap { it.rows } }
    val interval = rows.filterIsInstance<PrefRow.Choice>().firstOrNull { it.key == SLIDER_INTERVAL.key() }
    val intervalValues = interval?.let { choiceEntries(it.options) }.orEmpty().map { it.first }
    val mergePortrait = rows.toggleFor(SLIDER_MERGE_PORTRAIT_PHOTOS.key())
    val hdThumbnails = rows.toggleFor(SLIDER_ONLY_USE_THUMBNAILS.key())
    val overlay = rows.filterIsInstance<PrefRow.Action>().firstOrNull { it.key == SLIDER_METADATA_CUSTOMIZER.key() }
    val links = rows.filterIsInstance<PrefRow.Link>()

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xxs),
    ) {
        if (interval != null) {
            IntervalRow(
                row = interval,
                stepDownRequester = entryRequester,
                onStep = { delta ->
                    callbacks.onSelectChoice(
                        interval.key,
                        steppedValue(intervalValues, interval.selectedValue, delta),
                    )
                },
            )
        }
        TransitionRow(transition, onTransitionChange)
        if (mergePortrait != null || hdThumbnails != null || overlay != null) {
            Text(
                text = stringResource(R.string.settings_layout_and_overlay).uppercase(),
                style = ImmichTheme.typography.caption,
                color = ImmichTheme.colors.muted,
                modifier = Modifier.padding(top = ImmichTheme.spacing.sm),
            )
        }
        if (mergePortrait != null) {
            TvToggleRow(
                title = stringResource(mergePortrait.titleRes),
                summary = stringResource(mergePortrait.summaryRes),
                checked = mergePortrait.checked,
                onToggle = { callbacks.onToggle(mergePortrait.key) },
            )
        }
        if (hdThumbnails != null) {
            TvToggleRow(
                title = stringResource(R.string.settings_hd_thumbnails),
                summary = stringResource(R.string.settings_hd_thumbnails_desc),
                checked = hdThumbnails.checked,
                onToggle = { callbacks.onToggle(hdThumbnails.key) },
            )
        }
        if (overlay != null) {
            OverlayLinkRow(
                row = overlay,
                onClick = { callbacks.onRunAction(overlay.key) },
            )
        }
        FineTuningLinks(links, onOpenLink = callbacks.onOpenLink)
    }
}

@Composable
private fun FineTuningLinks(
    links: List<PrefRow.Link>,
    onOpenLink: (String) -> Unit,
) {
    if (links.isEmpty()) return
    Row(horizontalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xs)) {
        links.forEach { link ->
            TvChip(
                label = stringResource(link.titleRes),
                selected = false,
                onClick = { onOpenLink(link.key) },
                modifier = Modifier.testTag("pref_row_${link.key}"),
            )
        }
    }
}

@Composable
private fun IntervalRow(
    row: PrefRow.Choice,
    stepDownRequester: FocusRequester,
    onStep: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .testTag("pref_row_${row.key}")
            .fillMaxWidth()
            .height(SETTING_ROW_HEIGHT_DP.dp)
            .padding(horizontal = ImmichTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.sm),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.settings_interval_title),
                style = ImmichTheme.typography.body,
                color = ImmichTheme.colors.onSurface,
            )
            Text(
                text = stringResource(R.string.settings_interval_desc),
                style = ImmichTheme.typography.caption,
                color = ImmichTheme.colors.muted,
                maxLines = 1,
            )
        }
        TvIconPill(
            icon = R.drawable.ic_bento_minus,
            contentDescription = stringResource(R.string.settings_interval_decrease),
            onClick = { onStep(-1) },
            modifier = Modifier
                .focusRequester(stepDownRequester)
                .testTag("pref_step_down_${row.key}"),
        )
        Text(
            text = intervalLabel(row.selectedValue),
            style = ImmichTheme.typography.label,
            color = ImmichTheme.colors.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(44.dp),
        )
        TvIconPill(
            icon = R.drawable.ic_bento_plus,
            contentDescription = stringResource(R.string.settings_interval_increase),
            onClick = { onStep(1) },
            modifier = Modifier.testTag("pref_step_up_${row.key}"),
        )
    }
}

/** Compact `8 s` / `2 min` form of the interval arrays' stored seconds. */
@Composable
private fun intervalLabel(storedValue: String): String {
    val seconds = storedValue.toIntOrNull() ?: return storedValue
    return if (seconds < SECONDS_PER_MINUTE) {
        stringResource(R.string.settings_interval_seconds, seconds)
    } else {
        stringResource(R.string.settings_interval_minutes, seconds / SECONDS_PER_MINUTE)
    }
}

/** The next/previous value in the interval choice's own list, so stepping never stores junk. */
private fun steppedValue(values: List<String>, current: String, delta: Int): String {
    if (values.isEmpty()) return current
    val index = values.indexOf(current).takeIf { it >= 0 } ?: 0
    return values[min(max(index + delta, 0), values.lastIndex)]
}

@Composable
private fun TransitionRow(
    transition: SlideshowTransition,
    onTransitionChange: (SlideshowTransition) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ImmichTheme.spacing.md, vertical = ImmichTheme.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xxs),
    ) {
        Text(
            text = stringResource(R.string.settings_slideshow_transition),
            style = ImmichTheme.typography.body,
            color = ImmichTheme.colors.onSurface,
        )
        Text(
            text = stringResource(R.string.settings_slideshow_transition_desc),
            style = ImmichTheme.typography.caption,
            color = ImmichTheme.colors.muted,
        )
        TvSegmentedControl(
            options = SlideshowTransition.entries,
            selected = transition,
            labelProvider = { stringResource(it.titleRes) },
            onSelect = onTransitionChange,
            modifier = Modifier.testTag("slideshow_transition"),
        )
    }
}

@Composable
private fun OverlayLinkRow(
    row: PrefRow.Action,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .testTag("pref_row_${row.key}")
            .fillMaxWidth()
            .height(SETTING_ROW_HEIGHT_DP.dp)
            .tvSelectable(
                shape = ImmichTheme.shapes.row,
                bordered = false,
                onClick = onClick,
            )
            .padding(horizontal = ImmichTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.sm),
    ) {
        Text(
            text = stringResource(R.string.settings_photo_overlay),
            style = ImmichTheme.typography.body,
            color = ImmichTheme.colors.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = stringResource(R.string.settings_edit_layout),
            style = ImmichTheme.typography.label,
            color = ImmichTheme.colors.muted,
        )
        Icon(
            painter = painterResource(R.drawable.ic_bento_chevron_right),
            contentDescription = null,
            tint = ImmichTheme.colors.muted,
            modifier = Modifier.size(EDIT_CHEVRON_DP.dp),
        )
    }
}

@Composable
private fun LivePreviewCard() {
    val colors = ImmichTheme.colors
    Column(
        modifier = Modifier.width(PREVIEW_WIDTH_DP.dp),
        verticalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xs),
    ) {
        Text(
            text = stringResource(R.string.settings_live_preview).uppercase(),
            style = ImmichTheme.typography.caption,
            color = colors.muted,
            letterSpacing = 1.sp,
        )
        // The overlay text sits on the photo, as it will in the slideshow, instead of in a card
        // below it: the point of the preview is to show the finished frame.
        Box(
            modifier = Modifier
                .testTag("slideshow_live_preview")
                .fillMaxWidth()
                .height(PREVIEW_HEIGHT_DP.dp)
                .clip(ImmichTheme.shapes.card),
        ) {
            Image(
                painter = painterResource(R.drawable.overlay_preview_sample),
                contentDescription = stringResource(R.string.settings_live_preview),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = ImmichTheme.spacing.sm, vertical = ImmichTheme.spacing.xs),
            ) {
                Text(
                    text = stringResource(R.string.settings_preview_date),
                    style = ImmichTheme.typography.body.copy(fontSize = 12.sp),
                    color = Color.White,
                )
                Text(
                    text = stringResource(R.string.settings_preview_place),
                    style = ImmichTheme.typography.caption,
                    color = Color.White.copy(alpha = PREVIEW_TEXT_ALPHA),
                    maxLines = 1,
                )
            }
        }
        Text(
            text = stringResource(R.string.settings_live_preview_hint),
            style = ImmichTheme.typography.caption,
            color = colors.muted,
        )
    }
}

private fun List<PrefRow>.toggleFor(key: String): PrefRow.Toggle? =
    filterIsInstance<PrefRow.Toggle>().firstOrNull { it.key == key }
