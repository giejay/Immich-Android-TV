package nl.giejay.android.tv.immich.settings.prefs

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.settings.PaneFocusRequest
import nl.giejay.android.tv.immich.settings.choiceOptionKey
import nl.giejay.android.tv.immich.shared.prefs.PrefScreen
import nl.giejay.android.tv.immich.ui.components.BackCrumb
import nl.giejay.android.tv.immich.ui.components.focusEntryTarget
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

private const val MAX_PANE_WIDTH_DP = 520

/** One entry of the flattened pane list; [focusKey] is null for headers. */
private sealed interface PaneItem {
    val id: String
    val focusKey: String?

    data class Header(val titleRes: Int, override val id: String) : PaneItem {
        override val focusKey: String? get() = null
    }

    data class Row(val row: PrefRow) : PaneItem {
        override val id: String get() = row.key
        override val focusKey: String get() = row.key
    }

    data class Option(val choiceKey: String, val value: String, val label: String, val selected: Boolean) : PaneItem {
        override val id: String get() = choiceOptionKey(choiceKey, value)
        override val focusKey: String get() = id
    }
}

/**
 * Renders a [PrefScreen]'s [sections] in the settings pane. Choices expand in place and links open
 * sub-screens in place, so nothing here opens a dialog. Back first closes an expanded choice or a
 * sub-screen ([handlesBack]); after the content changes, focus goes where [focusRequest] says.
 */
@Composable
fun PrefScreenPane(
    screen: PrefScreen,
    sections: List<PrefSection>,
    depth: Int,
    handlesBack: Boolean,
    focusRequest: PaneFocusRequest?,
    callbacks: PrefRowCallbacks,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val items = paneItems(sections)
    val focusKeys = items.mapNotNull { it.focusKey }
    val focusState = remember(screen.key) { PaneFocusState() }
    val listState = rememberLazyListState()
    // Back reaches the app through the activity's dispatcher, not as a key event, on TV devices.
    BackHandler(enabled = handlesBack, onBack = onBack)
    LaunchedEffect(focusRequest) {
        val target = focusRequest?.let { request -> request.key ?: focusKeys.firstOrNull() }
        val index = items.indexOfFirst { it.focusKey == target }
        if (target != null && index >= 0) focusState.focus(target, index, listState)
    }
    Column(
        modifier = modifier
            .widthIn(max = MAX_PANE_WIDTH_DP.dp)
            .testTag("pref_pane_${screen.key}")
            .focusEntryTarget { focusState.entryTarget(focusKeys) },
    ) {
        if (depth > 1) SubScreenTitle(screen)
        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xxs),
            contentPadding = PaddingValues(vertical = ImmichTheme.spacing.xxs),
        ) {
            items.forEach { item ->
                item(key = item.id) { PaneItemContent(item, focusState, callbacks) }
            }
        }
    }
}

@Composable
internal fun SubScreenTitle(screen: PrefScreen) {
    if (screen.titleRes == 0) return
    BackCrumb(
        label = stringResource(screen.titleRes),
        color = ImmichTheme.colors.onBackground,
        style = ImmichTheme.typography.title,
        modifier = Modifier.padding(bottom = ImmichTheme.spacing.sm),
    )
}

@Composable
private fun PaneItemContent(item: PaneItem, focusState: PaneFocusState, callbacks: PrefRowCallbacks) {
    val focusKey = item.focusKey
    val requester = focusKey?.let { focusState.requesterFor(it) }
    val tracking = if (focusKey == null) {
        Modifier
    } else {
        Modifier.onFocusEvent { focusState.onFocusEvent(focusKey, it.hasFocus) }
    }
    Box(modifier = tracking) { PaneItemBody(item, requester, callbacks) }
}

@Composable
private fun PaneItemBody(item: PaneItem, requester: FocusRequester?, callbacks: PrefRowCallbacks) {
    when (item) {
        is PaneItem.Header -> Text(
            text = stringResource(item.titleRes).uppercase(),
            style = ImmichTheme.typography.caption,
            color = ImmichTheme.colors.muted,
            modifier = Modifier.padding(
                start = ImmichTheme.spacing.md,
                top = ImmichTheme.spacing.sm,
                bottom = ImmichTheme.spacing.xxs,
            ),
        )
        is PaneItem.Row -> PrefRowItem(item.row, requireNotNull(requester), callbacks)
        is PaneItem.Option -> PrefChoiceOptionRow(
            label = item.label,
            selected = item.selected,
            testTag = "pref_option_${item.id}",
            requester = requireNotNull(requester),
            onClick = { callbacks.onSelectChoice(item.choiceKey, item.value) },
        )
    }
}

@Composable
private fun paneItems(sections: List<PrefSection>): List<PaneItem> {
    val items = mutableListOf<PaneItem>()
    sections.forEachIndexed { index, section ->
        if (section.titleRes != 0) items += PaneItem.Header(section.titleRes, "header_$index")
        section.rows.forEach { row ->
            items += PaneItem.Row(row)
            if (row is PrefRow.Choice && row.expanded) {
                choiceEntries(row.options).forEach { (value, label) ->
                    items += PaneItem.Option(row.key, value, label, value == row.selectedValue)
                }
            }
        }
    }
    return items
}
