package nl.giejay.android.tv.immich.ui.components.mosaic

import android.view.KeyEvent
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/** A photo or video with its place in a mosaic row; [xPx] is its left edge inside the row. */
data class MosaicCell<T>(
    val id: String,
    val item: T,
    val xPx: Int,
    val widthPx: Int,
    val heightPx: Int,
) {
    val rightPx: Int get() = xPx + widthPx
    val centerPx: Double get() = xPx + widthPx / 2.0
}

/** Where the D-pad goes from a cell; null where the mosaic ends. */
data class MosaicNeighbors(
    val leftAssetId: String?,
    val rightAssetId: String?,
    val upAssetId: String?,
    val downAssetId: String?,
) {
    fun towards(dpadKeyCode: Int): String? = when (dpadKeyCode) {
        KeyEvent.KEYCODE_DPAD_LEFT -> leftAssetId
        KeyEvent.KEYCODE_DPAD_RIGHT -> rightAssetId
        KeyEvent.KEYCODE_DPAD_UP -> upAssetId
        KeyEvent.KEYCODE_DPAD_DOWN -> downAssetId
        else -> null
    }
}

data class MosaicSpec(
    val contentWidthPx: Int,
    val rowHeightPx: Int,
    val gapPx: Int,
)

/** Packs photos into rows that fill the width while every photo keeps its own proportions. */
object MosaicLayout {

    /** The height a row aims for; full rows end up a little lower to fill the width exactly. */
    val ROW_HEIGHT: Dp = 145.dp

    /** Extreme panoramas and screenshots are cropped to these ratios, or they would ruin their row. */
    const val MIN_RATIO = 0.35
    const val MAX_RATIO = 3.0

    fun clampRatio(ratio: Double): Double = ratio.coerceIn(MIN_RATIO, MAX_RATIO)

    /**
     * Fills a row until its photos overflow the width, then scales both width and height down so the
     * row fits exactly. The last row stays left-aligned at the target height, so photos that are
     * added later only change that row.
     *
     * @param ratioOf width / height
     */
    fun <T> rows(
        items: List<T>,
        spec: MosaicSpec,
        idOf: (T) -> String,
        ratioOf: (T) -> Double,
    ): List<List<MosaicCell<T>>> {
        if (spec.contentWidthPx <= 0 || spec.rowHeightPx <= 0) return emptyList()
        val rows = mutableListOf<List<MosaicCell<T>>>()
        var row = mutableListOf<T>()
        var usedPx = 0
        items.forEach { item ->
            if (row.isNotEmpty()) usedPx += spec.gapPx
            usedPx += naturalWidth(ratioOf(item), spec.rowHeightPx)
            row += item
            if (usedPx > spec.contentWidthPx) {
                rows += justify(row, spec, idOf, ratioOf)
                row = mutableListOf()
                usedPx = 0
            }
        }
        if (row.isNotEmpty()) rows += justify(row, spec, idOf, ratioOf)
        return rows
    }

    /**
     * Links every cell to the ones next to it. Up and Down go to the cell that overlaps it most.
     *
     * @param canMoveBetween whether the D-pad may go from one row index to the one above or below it
     */
    fun <T> neighbors(
        rows: List<List<MosaicCell<T>>>,
        canMoveBetween: (fromRow: Int, toRow: Int) -> Boolean = { _, _ -> true },
    ): Map<String, MosaicNeighbors> = buildMap {
        rows.forEachIndexed { rowIndex, row ->
            fun verticalNeighbor(from: MosaicCell<T>, toRow: Int): String? =
                rows.getOrNull(toRow)?.takeIf { canMoveBetween(rowIndex, toRow) }?.mostOverlapping(from)?.id

            row.forEachIndexed { index, cell ->
                put(
                    cell.id,
                    MosaicNeighbors(
                        leftAssetId = row.getOrNull(index - 1)?.id,
                        rightAssetId = row.getOrNull(index + 1)?.id,
                        upAssetId = verticalNeighbor(cell, rowIndex - 1),
                        downAssetId = verticalNeighbor(cell, rowIndex + 1),
                    ),
                )
            }
        }
    }

    private fun naturalWidth(ratio: Double, rowHeightPx: Int): Int =
        max(1, (rowHeightPx * clampRatio(ratio)).roundToInt())

    private fun <T> justify(
        items: List<T>,
        spec: MosaicSpec,
        idOf: (T) -> String,
        ratioOf: (T) -> Double,
    ): List<MosaicCell<T>> {
        val naturalWidths = items.map { naturalWidth(ratioOf(it), spec.rowHeightPx) }
        val availablePx = (spec.contentWidthPx - spec.gapPx * (items.size - 1)).coerceAtLeast(1)
        val scale = (availablePx.toDouble() / naturalWidths.sum()).coerceAtMost(1.0)
        val widths = naturalWidths.map { max(1, (it * scale).roundToInt()) }.toMutableList()
        if (scale < 1.0) {
            // The last cell takes the rounding difference, so the row fills the width exactly.
            widths[widths.lastIndex] = max(1, widths.last() + availablePx - widths.sum())
        }
        val heightPx = max(1, (spec.rowHeightPx * scale).roundToInt())
        var xPx = 0
        return items.mapIndexed { index, item ->
            MosaicCell(idOf(item), item, xPx, widths[index], heightPx).also { xPx += it.widthPx + spec.gapPx }
        }
    }

    private fun <T> List<MosaicCell<T>>.mostOverlapping(cell: MosaicCell<T>): MosaicCell<T>? = maxWithOrNull(
        compareBy<MosaicCell<T>> { max(0, minOf(cell.rightPx, it.rightPx) - maxOf(cell.xPx, it.xPx)) }
            .thenByDescending { abs(cell.centerPx - it.centerPx) },
    )
}
