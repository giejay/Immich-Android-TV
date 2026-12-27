package nl.giejay.android.tv.immich.ui.components

import nl.giejay.android.tv.immich.album.details.AssetDayGroup
import nl.giejay.android.tv.immich.album.details.AssetGridItem
import nl.giejay.android.tv.immich.shared.prefs.PhotoLayout
import nl.giejay.android.tv.immich.ui.components.mosaic.MosaicCell
import nl.giejay.android.tv.immich.ui.components.mosaic.MosaicLayout
import nl.giejay.android.tv.immich.ui.components.mosaic.MosaicNeighbors
import nl.giejay.android.tv.immich.ui.components.mosaic.MosaicSpec

/** One line of the asset grid. */
internal sealed interface AssetGridLine {
    val key: String

    data class DayHeader(val group: AssetDayGroup) : AssetGridLine {
        override val key: String get() = "day_header_${group.key}"
    }

    data class Photos(override val key: String, val cells: List<MosaicCell<AssetGridItem>>) : AssetGridLine
}

internal data class AssetGridLayout(
    val lines: List<AssetGridLine>,
    val neighbors: Map<String, MosaicNeighbors>,
) {
    /** The line that shows the asset, or -1. */
    fun lineOf(assetId: String): Int =
        lines.indexOfFirst { line -> line is AssetGridLine.Photos && line.cells.any { it.id == assetId } }
}

/**
 * @param squaresPerRow how many tiles a full row has in the [PhotoLayout.SQUARE] layout
 * @param rowHeightPx the height rows aim for in the [PhotoLayout.ORIGINAL] layout
 */
internal fun layOutAssetGrid(
    dayGroups: List<AssetDayGroup>,
    photoLayout: PhotoLayout,
    squaresPerRow: Int,
    contentWidthPx: Int,
    rowHeightPx: Int,
    gapPx: Int,
): AssetGridLayout {
    val spec = MosaicSpec(
        contentWidthPx = contentWidthPx,
        rowHeightPx = when (photoLayout) {
            PhotoLayout.ORIGINAL -> rowHeightPx
            // One pixel too large to fit, so the mosaic closes the row at exactly this many squares.
            PhotoLayout.SQUARE -> (contentWidthPx - gapPx * (squaresPerRow - 1)) / squaresPerRow + 1
        },
        gapPx = gapPx,
    )
    val lines = dayGroups.flatMap { group ->
        val header = if (group.dateLabel.isNotBlank()) listOf(AssetGridLine.DayHeader(group)) else emptyList()
        val rows = MosaicLayout.rows(
            items = group.items,
            spec = spec,
            idOf = { it.id },
            ratioOf = { if (photoLayout == PhotoLayout.SQUARE) 1.0 else it.ratio },
        )
        header + rows.mapIndexed { index, cells -> AssetGridLine.Photos("row_${group.key}_$index", cells) }
    }
    val rows = lines.filterIsInstance<AssetGridLine.Photos>().map { it.cells }
    return AssetGridLayout(lines, MosaicLayout.neighbors(rows))
}
