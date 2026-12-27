package nl.giejay.android.tv.immich.timeline

import nl.giejay.android.tv.immich.api.model.Memory
import nl.giejay.android.tv.immich.api.model.TimelineAsset
import nl.giejay.android.tv.immich.ui.components.mosaic.MosaicCell
import nl.giejay.android.tv.immich.ui.components.mosaic.MosaicLayout
import nl.giejay.android.tv.immich.ui.components.mosaic.MosaicNeighbors
import nl.giejay.android.tv.immich.ui.components.mosaic.MosaicSpec
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

sealed class TimelineMosaicItem {
    data class Header(
        val dayKey: String,
        val label: String
    ) : TimelineMosaicItem()

    data class Row(
        val rowId: String,
        val dayKey: String,
        val cells: List<MosaicCell<TimelineAsset>>
    ) : TimelineMosaicItem()

    /** Horizontally-scrolling "N years ago" row, always the first item when non-empty. */
    data class MemoriesRow(
        val memories: List<Memory>
    ) : TimelineMosaicItem()
}

object TimelineMosaicLayoutEngine {

    /** Max calendar-month span for an Up/Down focus hop (allows sparse months, blocks islands). */
    const val MAX_VERTICAL_MONTH_GAP = 6L

    /** Packs [days] into a vertical list of headers + mosaic rows; see [MosaicLayout.rows]. */
    fun layout(
        days: List<TimelineDay>,
        contentWidthPx: Int,
        rowHeightPx: Int,
        gapPx: Int,
        dayLabel: (TimelineDay) -> String
    ): List<TimelineMosaicItem> {
        if (contentWidthPx <= 0 || rowHeightPx <= 0) return emptyList()
        val spec = MosaicSpec(contentWidthPx, rowHeightPx, gapPx)
        return days.flatMap { day ->
            val rows = MosaicLayout.rows(day.assets, spec, idOf = { it.id }, ratioOf = { it.ratio })
            listOf(TimelineMosaicItem.Header(day.dayKey, dayLabel(day))) + rows.mapIndexed { index, cells ->
                TimelineMosaicItem.Row(rowId = "${day.dayKey}-$index", dayKey = day.dayKey, cells = cells)
            }
        }
    }

    /**
     * Builds L/R/U/D neighbors for every asset cell across [items].
     * Headers are ignored; see [MosaicLayout.neighbors] for how Up/Down pick a cell.
     *
     * Vertical neighbors that skip more than [MAX_VERTICAL_MONTH_GAP] calendar months are
     * refused when [hasUnloadedBetween] is true (default) — sparse loading can leave distant
     * "islands" adjacent in the recycler, and wiring across them makes rapid Up teleport
     * decades (e.g. 2006 → Feb 2026). When the gap is real library sparsity (no unloaded
     * Immich months between the days), the hop is allowed.
     *
     * @param hasUnloadedBetween `(fromDayKey, toDayKey) → true` if an unloaded bucket sits
     *   strictly between the two days. Defaults to always-true (refuse large gaps) for tests.
     */
    fun buildFocusNeighbors(
        items: List<TimelineMosaicItem>,
        hasUnloadedBetween: (fromDayKey: String, toDayKey: String) -> Boolean = { _, _ -> true }
    ): Map<String, MosaicNeighbors> {
        val rows = items.filterIsInstance<TimelineMosaicItem.Row>()
        return MosaicLayout.neighbors(rows.map { it.cells }) { from, to ->
            isVerticalNeighborAllowed(rows[from].dayKey, rows[to].dayKey, hasUnloadedBetween)
        }
    }

    /**
     * True when [fromDayKey] and [toDayKey] are close enough to treat as continuous time,
     * or when a larger gap has no unloaded Immich months between them (true sparsity).
     *
     * [hasUnloadedBetween] defaults to always-true so 2-arg / test callers keep refusing
     * large gaps unless they pass a ViewModel-backed predicate.
     */
    fun isVerticalNeighborAllowed(
        fromDayKey: String,
        toDayKey: String,
        hasUnloadedBetween: (fromDayKey: String, toDayKey: String) -> Boolean = { _, _ -> true }
    ): Boolean {
        val from = runCatching { LocalDate.parse(fromDayKey.take(10)) }.getOrNull() ?: return false
        val to = runCatching { LocalDate.parse(toDayKey.take(10)) }.getOrNull() ?: return false
        val months = kotlin.math.abs(
            ChronoUnit.MONTHS.between(YearMonth.from(from), YearMonth.from(to))
        )
        if (months <= MAX_VERTICAL_MONTH_GAP) return true
        return !hasUnloadedBetween(fromDayKey, toDayKey)
    }
}
