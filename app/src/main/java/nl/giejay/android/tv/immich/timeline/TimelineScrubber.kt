package nl.giejay.android.tv.immich.timeline

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.api.model.TimeBucketSummary
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

internal val SCRUBBER_WIDTH_DP = 88.dp
private const val VERTICAL_PAD_DP = 16
private const val LABEL_END_PAD_DP = 20
private const val DOT_END_PAD_DP = 10
private const val DOT_RADIUS_DP = 2
private const val PASSIVE_LINE_WIDTH_DP = 40
private const val ACCENT_STROKE_DP = 2
private const val BADGE_PAD_H_DP = 10
private const val BADGE_PAD_V_DP = 5
private const val BADGE_RADIUS_DP = 6
private const val TV_STOP_SCALE = 2f
private const val LABEL_BASELINE_RATIO = 0.35f

private class ScrubberPreviewState {
    var selectedIndex by mutableIntStateOf(0)
    var previewMoved by mutableStateOf(false)
}

@Composable
internal fun TimelineScrubber(
    buckets: List<TimeBucketSummary>,
    activeMonthKey: String?,
    scrubberRequester: FocusRequester,
    onCommit: (monthKey: String, exitToMosaic: Boolean) -> Unit,
    onExitToMosaic: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val paddingVPx = with(density) { VERTICAL_PAD_DP.dp.toPx() }
    var heightPx by remember { mutableIntStateOf(0) }
    var isFocused by remember { mutableStateOf(false) }
    val previewState = remember { ScrubberPreviewState() }

    val stops = remember(buckets, heightPx) {
        computeScrubberStops(buckets, heightPx, paddingVPx)
    }
    val indicatorIndex = remember(stops, activeMonthKey) {
        if (stops.isEmpty() || activeMonthKey == null) 0
        else TimelineScrubberModel.indexForMonth(stops, activeMonthKey).coerceAtLeast(0)
    }

    LaunchedEffect(indicatorIndex, isFocused) {
        if (!isFocused && stops.isNotEmpty()) {
            previewState.selectedIndex = indicatorIndex.coerceIn(0, stops.lastIndex)
        }
    }

    BackHandler(enabled = isFocused && previewState.previewMoved) {
        previewState.previewMoved = false
        previewState.selectedIndex = indicatorIndex.coerceIn(0, stops.lastIndex.coerceAtLeast(0))
        onExitToMosaic()
    }

    TimelineScrubberCanvas(
        stops = stops,
        isFocused = isFocused,
        previewState = previewState,
        indicatorIndex = indicatorIndex,
        paddingVPx = paddingVPx,
        scrubberRequester = scrubberRequester,
        onHeightChanged = { heightPx = it },
        onFocusChanged = { focused ->
            isFocused = focused
            if (stops.isNotEmpty()) {
                previewState.selectedIndex = indicatorIndex.coerceIn(0, stops.lastIndex)
            }
            if (!focused) previewState.previewMoved = false
        },
        onCommit = onCommit,
        onExitToMosaic = onExitToMosaic,
        modifier = modifier,
    )
}

private fun computeScrubberStops(
    buckets: List<TimeBucketSummary>,
    heightPx: Int,
    paddingVPx: Float,
): List<TimelineScrubberStop> = TimelineScrubberModel.buildStops(
    buckets = buckets,
    railContentHeightPx = (heightPx - 2f * paddingVPx).toInt(),
    minYearLabelPx = (TimelineScrubberModel.DEFAULT_MIN_YEAR_LABEL_PX * TV_STOP_SCALE).toInt(),
    minDotPx = (TimelineScrubberModel.DEFAULT_MIN_DOT_PX * TV_STOP_SCALE).toInt(),
    minSegmentHeightForDotPx = (
        TimelineScrubberModel.DEFAULT_MIN_SEGMENT_HEIGHT_FOR_DOT_PX * TV_STOP_SCALE
        ).toInt(),
)

@Suppress("LongParameterList")
@Composable
private fun TimelineScrubberCanvas(
    stops: List<TimelineScrubberStop>,
    isFocused: Boolean,
    previewState: ScrubberPreviewState,
    indicatorIndex: Int,
    paddingVPx: Float,
    scrubberRequester: FocusRequester,
    onHeightChanged: (Int) -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    onCommit: (String, Boolean) -> Unit,
    onExitToMosaic: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ImmichTheme.colors
    val labelStyle = ImmichTheme.typography.caption
    val badgeStyle = ImmichTheme.typography.label
    val measurer = rememberTextMeasurer()
    val activeStop = stops.getOrNull(if (isFocused) previewState.selectedIndex else indicatorIndex)
    val accessibleLabel = activeStop?.let { TimelineScrubberModel.formatMonthYear(it.monthKey) }.orEmpty()

    Canvas(
        modifier = modifier
            .testTag("timeline_scrubber")
            .width(SCRUBBER_WIDTH_DP)
            .fillMaxHeight()
            .onSizeChanged { onHeightChanged(it.height) }
            .focusRequester(scrubberRequester)
            .onFocusChanged { onFocusChanged(it.isFocused) }
            .onPreviewKeyEvent { event ->
                handleScrubberKey(
                    event = event,
                    stops = stops,
                    previewState = previewState,
                    onCommit = { key, exit ->
                        previewState.previewMoved = false
                        onCommit(key, exit)
                    },
                    onExit = {
                        previewState.previewMoved = false
                        onExitToMosaic()
                    },
                )
            }
            .focusable()
            .semantics { contentDescription = accessibleLabel },
    ) {
        drawScrubberTrack(
            stops = stops,
            isFocused = isFocused,
            selectedIndex = previewState.selectedIndex,
            indicatorIndex = indicatorIndex,
            paddingVPx = paddingVPx,
            measurer = measurer,
            labelStyle = labelStyle,
            badgeStyle = badgeStyle,
            mutedColor = colors.muted,
            onSurfaceColor = colors.onSurface,
            surfaceRaisedColor = colors.surfaceRaised,
            accentColor = colors.accent,
        )
    }
}

@Suppress("LongParameterList")
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawScrubberTrack(
    stops: List<TimelineScrubberStop>,
    isFocused: Boolean,
    selectedIndex: Int,
    indicatorIndex: Int,
    paddingVPx: Float,
    measurer: TextMeasurer,
    labelStyle: TextStyle,
    badgeStyle: TextStyle,
    mutedColor: Color,
    onSurfaceColor: Color,
    surfaceRaisedColor: Color,
    accentColor: Color,
) {
    if (stops.isEmpty()) return
    val contentH = (size.height - 2f * paddingVPx).coerceAtLeast(1f)
    val labelEndX = size.width - LABEL_END_PAD_DP.dp.toPx()
    val dotCenterX = size.width - DOT_END_PAD_DP.dp.toPx()

    stops.forEachIndexed { index, stop ->
        val y = paddingVPx + stop.fractionBottom * contentH
        if (stop.isYearLabel) {
            val color = if (isFocused && index == selectedIndex) onSurfaceColor else mutedColor
            val measured = measurer.measure(stop.year.toString(), style = labelStyle)
            drawText(
                textLayoutResult = measured,
                color = color,
                topLeft = Offset(
                    x = (labelEndX - measured.size.width).coerceAtLeast(0f),
                    y = y - measured.size.height * (1f - LABEL_BASELINE_RATIO),
                ),
            )
        }
        if (stop.hasDot) {
            drawCircle(color = mutedColor, radius = DOT_RADIUS_DP.dp.toPx(), center = Offset(dotCenterX, y))
        }
    }

    val currentStop = stops.getOrNull(if (isFocused) selectedIndex else indicatorIndex) ?: return
    val accentY = paddingVPx + currentStop.fraction * contentH
    if (isFocused) {
        drawFocusBadge(
            measurer = measurer,
            monthKey = currentStop.monthKey,
            style = badgeStyle,
            accentY = accentY,
            badgeColor = surfaceRaisedColor,
            textColor = onSurfaceColor,
            accentColor = accentColor,
        )
    } else {
        val lineLeft = (size.width - PASSIVE_LINE_WIDTH_DP.dp.toPx()).coerceAtLeast(0f)
        drawLine(
            color = accentColor,
            start = Offset(lineLeft, accentY),
            end = Offset(size.width, accentY),
            strokeWidth = ACCENT_STROKE_DP.dp.toPx(),
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFocusBadge(
    measurer: TextMeasurer,
    monthKey: String,
    style: TextStyle,
    accentY: Float,
    badgeColor: Color,
    textColor: Color,
    accentColor: Color,
) {
    val label = TimelineScrubberModel.formatMonthYear(monthKey)
    val layout = measurer.measure(label, style = style)
    val padH = BADGE_PAD_H_DP.dp.toPx()
    val padV = BADGE_PAD_V_DP.dp.toPx()
    val strokePx = ACCENT_STROKE_DP.dp.toPx()
    val radius = BADGE_RADIUS_DP.dp.toPx()
    val badgeW = layout.size.width + 2f * padH
    val badgeH = layout.size.height + 2f * padV
    val left = (size.width - badgeW).coerceAtLeast(0f)
    val bottom = accentY + strokePx
    val top = (bottom - badgeH).coerceAtLeast(0f)
    drawRoundRect(
        color = badgeColor,
        topLeft = Offset(left, top),
        size = Size(badgeW, badgeH),
        cornerRadius = CornerRadius(radius, radius),
    )
    drawLine(
        color = accentColor,
        start = Offset(left, bottom),
        end = Offset(size.width, bottom),
        strokeWidth = strokePx,
    )
    drawText(
        textLayoutResult = layout,
        color = textColor,
        topLeft = Offset(left + padH, top + padV),
    )
}

private fun handleScrubberKey(
    event: KeyEvent,
    stops: List<TimelineScrubberStop>,
    previewState: ScrubberPreviewState,
    onCommit: (monthKey: String, exitToMosaic: Boolean) -> Unit,
    onExit: () -> Unit,
): Boolean {
    if (stops.isEmpty() || event.type != KeyEventType.KeyDown) return false
    val selectedIndex = previewState.selectedIndex
    return when (event.key) {
        Key.DirectionUp -> {
            if (selectedIndex > 0) {
                previewState.selectedIndex = selectedIndex - 1
                previewState.previewMoved = true
            }
            true
        }
        Key.DirectionDown -> {
            if (selectedIndex < stops.lastIndex) {
                previewState.selectedIndex = selectedIndex + 1
                previewState.previewMoved = true
            }
            true
        }
        Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
            stops.getOrNull(selectedIndex)?.let { onCommit(it.monthKey, false) }
            true
        }
        Key.DirectionLeft -> {
            val stop = stops.getOrNull(selectedIndex)
            if (previewState.previewMoved && stop != null) onCommit(stop.monthKey, true) else onExit()
            true
        }
        Key.DirectionRight -> true
        else -> false
    }
}
