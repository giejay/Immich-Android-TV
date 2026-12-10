package nl.giejay.android.tv.immich.settings.prefs

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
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
    val linkKeys = remember(sections) {
        sections.flatMap { it.rows }.filterIsInstance<PrefRow.Link>().map { it.key }
    }
    val linkRequesters = remember(linkKeys) {
        linkKeys.associateWith { FocusRequester() }
    }
    BackHandler(enabled = handlesBack, onBack = onBack)
    // Focus the first control when opening, or the requested link; keep focus on interval steppers.
    LaunchedEffect(focusRequest?.id) {
        val target = when (val key = focusRequest?.key) {
            null -> entryRequester
            else -> linkRequesters[key] ?: return@LaunchedEffect
        }
        runCatching { target.requestFocus() }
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
                linkRequesters = linkRequesters,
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
    linkRequesters: Map<String, FocusRequester>,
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
        FineTuningLinks(links, linkRequesters = linkRequesters, onOpenLink = callbacks.onOpenLink)
    }
}

@Composable
private fun FineTuningLinks(
    links: List<PrefRow.Link>,
    linkRequesters: Map<String, FocusRequester>,
    onOpenLink: (String) -> Unit,
) {
    if (links.isEmpty()) return
    Row(horizontalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xs)) {
        links.forEach { link ->
            val focusMod = linkRequesters[link.key]?.let { Modifier.focusRequester(it) } ?: Modifier
            TvChip(
                label = stringResource(link.titleRes),
                selected = false,
                onClick = { onOpenLink(link.key) },
                modifier = focusMod.testTag("pref_row_${link.key}"),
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

private fun List<PrefRow>.toggleFor(key: String): PrefRow.Toggle? =
    filterIsInstance<PrefRow.Toggle>().firstOrNull { it.key == key }
