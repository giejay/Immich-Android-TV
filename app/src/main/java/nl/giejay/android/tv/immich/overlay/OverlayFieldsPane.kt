package nl.giejay.android.tv.immich.overlay

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.shared.prefs.MetaDataScreen
import nl.giejay.android.tv.immich.ui.components.TvChip
import nl.giejay.android.tv.immich.ui.components.handleVerticalReorderKey
import nl.giejay.android.tv.immich.ui.components.tvSelectable
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme
import nl.giejay.mediaslider.model.MetaDataType
import nl.giejay.mediaslider.overlay.OverlayField

private const val DASH_ON = 7f
private const val DASH_OFF = 6f

/**
 * Right-hand field list in the calm Bento style: a grip, the field name and a trailing size pill.
 * Long-press OK enters reorder mode (D-pad moves the field, OK/Back drops it); short OK reveals the
 * inline size/remove actions. No per-row arrow buttons and no loud destructive buttons.
 */
@Composable
fun OverlayFieldsPane(
    state: OverlayEditorUiState,
    onAction: (OverlayEditorAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state.screen == MetaDataScreen.SCREENSAVER && state.screensaverUsesSliderOverlay) {
        ReusingSlideshowNotice(modifier = modifier)
        return
    }
    ZoneFieldsEditor(state = state, onAction = onAction, modifier = modifier)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ZoneFieldsEditor(
    state: OverlayEditorUiState,
    onAction: (OverlayEditorAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = ImmichTheme.spacing
    val fields = state.fieldsInSelectedZone
    var reordering by remember(state.screen, state.selectedZone) { mutableStateOf<MetaDataType?>(null) }
    var expanded by remember(state.screen, state.selectedZone) { mutableStateOf<MetaDataType?>(null) }
    var showAvailable by remember(state.screen, state.selectedZone) { mutableStateOf(false) }

    BackHandler(enabled = reordering != null) { reordering = null }

    Column(
        modifier = modifier
            .onKeyEvent { event ->
                handleVerticalReorderKey(
                    reordering = reordering,
                    event = event,
                    onMoveUp = { onAction(OverlayEditorAction.MoveField(it, -1)) },
                    onMoveDown = { onAction(OverlayEditorAction.MoveField(it, 1)) },
                )
            }
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        FieldsHeading(
            zoneLabelRes = state.selectedZone.labelRes(),
            fieldCount = fields.size,
            isReordering = reordering != null,
        )
        if (fields.isEmpty()) EmptyZoneNotice()
        ZoneFieldList(
            fields = fields,
            reordering = reordering,
            expanded = expanded,
            onFocusLost = { reordering = null },
            onClickRow = { type ->
                if (reordering != null) reordering = null else expanded = if (expanded == type) null else type
            },
            onLongClickRow = { type ->
                expanded = null
                reordering = if (reordering == type) null else type
            },
            onCycleSize = { type -> onAction(OverlayEditorAction.CycleFieldSize(type)) },
            onRemove = { type ->
                expanded = null
                reordering = null
                onAction(OverlayEditorAction.RemoveField(type))
            },
        )
        DashedAddRow(onClick = { showAvailable = !showAvailable })
        if (showAvailable) {
            AvailableFieldChips(
                types = state.availableFieldTypes,
                onAddField = { onAction(OverlayEditorAction.AddField(it)) },
            )
        }
        Spacer(modifier = Modifier.height(spacing.sm))
    }
}

@Composable
private fun EmptyZoneNotice() {
    Text(
        text = stringResource(R.string.overlay_empty_zone),
        style = ImmichTheme.typography.body,
        color = ImmichTheme.colors.muted,
        modifier = Modifier.padding(vertical = ImmichTheme.spacing.sm),
    )
}

@Composable
private fun FieldsHeading(zoneLabelRes: Int, fieldCount: Int, isReordering: Boolean) {
    val colors = ImmichTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(
            text = stringResource(zoneLabelRes),
            style = ImmichTheme.typography.title,
            color = colors.onBackground,
        )
        Text(
            text = if (isReordering) {
                stringResource(R.string.overlay_reorder_hint)
            } else {
                stringResource(R.string.overlay_fields_count, fieldCount)
            },
            style = ImmichTheme.typography.caption,
            color = if (isReordering) colors.accent else colors.muted,
        )
    }
}

@Composable
private fun ZoneFieldList(
    fields: List<OverlayField>,
    reordering: MetaDataType?,
    expanded: MetaDataType?,
    onFocusLost: () -> Unit,
    onClickRow: (MetaDataType) -> Unit,
    onLongClickRow: (MetaDataType) -> Unit,
    onCycleSize: (MetaDataType) -> Unit,
    onRemove: (MetaDataType) -> Unit,
) {
    Column(
        modifier = Modifier.onFocusChanged { if (!it.hasFocus) onFocusLost() },
        verticalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xs),
    ) {
        fields.forEach { field ->
            key(field.type) {
                ZoneFieldRow(
                    field = field,
                    isReordering = reordering == field.type,
                    isExpanded = expanded == field.type,
                    onClickRow = { onClickRow(field.type) },
                    onLongClickRow = { onLongClickRow(field.type) },
                    onCycleSize = { onCycleSize(field.type) },
                    onRemove = { onRemove(field.type) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AvailableFieldChips(
    types: List<MetaDataType>,
    onAddField: (MetaDataType) -> Unit,
) {
    val context = LocalContext.current
    val spacing = ImmichTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        Text(
            text = stringResource(R.string.overlay_available_fields).uppercase(),
            style = ImmichTheme.typography.caption,
            color = ImmichTheme.colors.muted,
        )
        FlowRow(
            modifier = Modifier.testTag("overlay_available_fields"),
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            types.forEach { type ->
                TvChip(
                    label = type.getTitle(context),
                    selected = false,
                    onClick = { onAddField(type) },
                    modifier = Modifier.border(1.dp, ImmichTheme.colors.border, ImmichTheme.shapes.pill),
                )
            }
        }
    }
}

@Composable
private fun DashedAddRow(onClick: () -> Unit) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(FIELD_ROW_HEIGHT_DP.dp)
            .drawBehind {
                drawRoundRect(
                    color = colors.border,
                    cornerRadius = CornerRadius(9.dp.toPx()),
                    style = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(DASH_ON, DASH_OFF)),
                    ),
                )
            }
            .tvSelectable(
                shape = ImmichTheme.shapes.row,
                bordered = false,
                onClick = onClick,
            )
            .padding(horizontal = FIELD_ROW_PADDING_DP.dp)
            .testTag("overlay_add_field_row"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_bento_plus),
            contentDescription = null,
            tint = colors.muted,
            modifier = Modifier.size(GRIP_ICON_DP.dp),
        )
        Text(
            text = stringResource(R.string.overlay_add_field_zone),
            style = ImmichTheme.typography.body,
            color = colors.muted,
        )
    }
}

@Composable
private fun ReusingSlideshowNotice(modifier: Modifier = Modifier) {
    val colors = ImmichTheme.colors
    Column(
        modifier = modifier
            .clip(ImmichTheme.shapes.row)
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
