package nl.giejay.android.tv.immich.settings.prefs

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.components.BentoSwitch
import nl.giejay.android.tv.immich.ui.components.TvChip
import nl.giejay.android.tv.immich.ui.components.tvSelectable
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

@Composable
fun PrefRowItem(
    row: PrefRow,
    requester: FocusRequester,
    callbacks: PrefRowCallbacks,
) {
    when (row) {
        is PrefRow.Toggle -> PrefRowFrame(row, requester, onClick = { callbacks.onToggle(row.key) }) {
            BentoSwitch(checked = row.checked)
        }
        is PrefRow.Choice -> PrefRowFrame(
            row = row,
            requester = requester,
            summary = choiceLabel(row.options, row.selectedValue),
            onClick = { callbacks.onToggleChoice(row.key) },
        ) {
            TrailingIcon(if (row.expanded) R.drawable.ic_bento_caret_up else R.drawable.ic_bento_caret_down)
        }
        is PrefRow.Stepper -> PrefStepperRow(row, requester, callbacks.onStep)
        is PrefRow.Link -> PrefRowFrame(row, requester, onClick = { callbacks.onOpenLink(row.key) }) {
            TrailingIcon(R.drawable.ic_bento_chevron_right)
        }
        is PrefRow.Action -> PrefRowFrame(
            row = row,
            requester = requester,
            summary = row.value.ifBlank { null },
            onClick = { callbacks.onRunAction(row.key) },
        )
        is PrefRow.Selection -> PrefRowFrame(row, requester, onClick = { callbacks.onRunAction(row.key) }) {
            TrailingText(stringResource(R.string.settings_selected_count, row.selectedCount))
        }
    }
}

/** One option of an expanded [PrefRow.Choice], indented under it. */
@Composable
fun PrefChoiceOptionRow(
    label: String,
    selected: Boolean,
    testTag: String,
    requester: FocusRequester,
    onClick: () -> Unit,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    Row(
        modifier = Modifier
            .testTag(testTag)
            .padding(start = spacing.lg)
            .fillMaxWidth()
            .focusRequester(requester)
            .tvSelectable(shape = ImmichTheme.shapes.row, selected = selected, onClick = onClick)
            .background(if (selected) colors.surfaceRaised else colors.surface)
            .padding(horizontal = spacing.md, vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Text(text = if (selected) "●" else "○", style = ImmichTheme.typography.label, color = colors.accent)
        Text(text = label, style = ImmichTheme.typography.body, color = colors.onSurface)
    }
}

/** Option labels paired with their stored values, in display order. */
@Composable
fun choiceEntries(options: ChoiceOptions): List<Pair<String, String>> = when (options) {
    is ChoiceOptions.FromArrays -> {
        val titles = stringArrayResource(options.titlesRes)
        val values = stringArrayResource(options.valuesRes)
        values.zip(titles)
    }
    is ChoiceOptions.Labeled -> options.options.map { it.value to stringResource(it.labelRes) }
}

@Composable
private fun choiceLabel(options: ChoiceOptions, selectedValue: String): String? =
    choiceEntries(options).firstOrNull { it.first == selectedValue }?.second

@Composable
private fun PrefStepperRow(
    row: PrefRow.Stepper,
    requester: FocusRequester,
    onStep: (String, Int) -> Unit,
) {
    val spacing = ImmichTheme.spacing
    val fallbackRequester = remember { FocusRequester() }
    val canStepDown = row.value > row.min
    val canStepUp = row.value < row.max
    val downRequester = if (canStepDown) requester else fallbackRequester
    val upRequester = if (canStepDown) fallbackRequester else requester
    Row(
        modifier = Modifier
            .testTag("pref_row_${row.key}")
            .fillMaxWidth()
            .background(ImmichTheme.colors.surface, ImmichTheme.shapes.card)
            .padding(horizontal = spacing.md, vertical = spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        RowTexts(row.titleRes, null, row.summaryRes)
        TvChip(
            label = "−",
            selected = false,
            enabled = canStepDown,
            onClick = {
                onStep(row.key, -1)
                if (row.value - row.step <= row.min) runCatching { upRequester.requestFocus() }
            },
            modifier = Modifier.focusRequester(downRequester).testTag("pref_step_down_${row.key}"),
        )
        TrailingText("${row.value}%")
        TvChip(
            label = "+",
            selected = false,
            enabled = canStepUp,
            onClick = {
                onStep(row.key, 1)
                if (row.value + row.step >= row.max) runCatching { downRequester.requestFocus() }
            },
            modifier = Modifier.focusRequester(upRequester).testTag("pref_step_up_${row.key}"),
        )
    }
}

@Composable
private fun PrefRowFrame(
    row: PrefRow,
    requester: FocusRequester,
    onClick: () -> Unit,
    summary: String? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val spacing = ImmichTheme.spacing
    Row(
        modifier = Modifier
            .testTag("pref_row_${row.key}")
            .fillMaxWidth()
            .focusRequester(requester)
            .tvSelectable(shape = ImmichTheme.shapes.card, onClick = onClick)
            .background(ImmichTheme.colors.surface)
            .padding(horizontal = spacing.md, vertical = spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        RowTexts(row.titleRes, summary, row.summaryRes)
        trailing()
    }
}

@Composable
private fun RowScope.RowTexts(titleRes: Int, summary: String?, summaryRes: Int) {
    val colors = ImmichTheme.colors
    val shownSummary = summary ?: if (summaryRes != 0) stringResource(summaryRes) else null
    Column(modifier = Modifier.weight(1f)) {
        if (titleRes != 0) {
            Text(text = stringResource(titleRes), style = ImmichTheme.typography.body, color = colors.onSurface)
        }
        if (!shownSummary.isNullOrBlank()) {
            Text(text = shownSummary, style = ImmichTheme.typography.caption, color = colors.muted, maxLines = 2)
        }
    }
}

@Composable
private fun TrailingText(text: String) {
    Text(text = text, style = ImmichTheme.typography.label, color = ImmichTheme.colors.muted)
}

/** Vector trailing affordance: typographic arrows baseline-shift differently in every font. */
@Composable
private fun TrailingIcon(@DrawableRes iconRes: Int) {
    Icon(
        painter = painterResource(iconRes),
        contentDescription = null,
        tint = ImmichTheme.colors.muted,
        modifier = Modifier.size(14.dp),
    )
}
