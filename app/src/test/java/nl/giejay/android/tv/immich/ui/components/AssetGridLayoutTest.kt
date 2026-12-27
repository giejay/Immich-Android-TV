package nl.giejay.android.tv.immich.ui.components

import com.google.common.truth.Truth.assertThat
import nl.giejay.android.tv.immich.album.details.AssetDayGroup
import nl.giejay.android.tv.immich.album.details.AssetGridItem
import nl.giejay.android.tv.immich.shared.prefs.PhotoLayout
import org.junit.Test

class AssetGridLayoutTest {

    private fun group(key: String, label: String, count: Int, ratio: Double = 1.5) = AssetDayGroup(
        key = key,
        dateLabel = label,
        placeLabel = null,
        items = (1..count).map { AssetGridItem(id = "$key-$it", thumbnailUrl = null, ratio = ratio) },
    )

    private fun layOut(groups: List<AssetDayGroup>, layout: PhotoLayout, widthPx: Int = 1792) = layOutAssetGrid(
        dayGroups = groups,
        photoLayout = layout,
        squaresPerRow = 7,
        contentWidthPx = widthPx,
        rowHeightPx = 290,
        gapPx = 12,
    )

    private fun AssetGridLayout.photoRows() = lines.filterIsInstance<AssetGridLine.Photos>().map { it.cells }

    @Test
    fun theSquareLayoutAlwaysHasTheAskedNumberOfTilesInARow() {
        (1700..1900).forEach { widthPx ->
            val rows = layOut(listOf(group("day", "Friday", 16)), PhotoLayout.SQUARE, widthPx).photoRows()

            assertThat(rows.map { it.size }).containsExactly(7, 7, 2).inOrder()
            rows.flatten().forEach { cell ->
                assertThat(cell.widthPx.toDouble()).isWithin(7.0).of(cell.heightPx.toDouble())
            }
        }
    }

    @Test
    fun theOriginalLayoutKeepsTheProportions() {
        val rows = layOut(listOf(group("day", "Friday", 9, ratio = 0.75)), PhotoLayout.ORIGINAL).photoRows()

        rows.flatten().forEach { cell ->
            assertThat(cell.widthPx.toDouble() / cell.heightPx).isWithin(0.03).of(0.75)
        }
    }

    @Test
    fun everyDayStartsWithItsHeaderAndUngroupedPhotosHaveNone() {
        val days = layOut(listOf(group("a", "Friday", 1), group("b", "Saturday", 1)), PhotoLayout.ORIGINAL)
        assertThat(days.lines.map { it.key })
            .containsExactly("day_header_a", "row_a_0", "day_header_b", "row_b_0").inOrder()
        assertThat(days.lineOf("b-1")).isEqualTo(3)
        assertThat(days.lineOf("missing")).isEqualTo(-1)

        val ungrouped = layOut(listOf(group("all", "", 2)), PhotoLayout.ORIGINAL)
        assertThat(ungrouped.lines.map { it.key }).containsExactly("row_all_0")
    }

    @Test
    fun theDpadCrossesDaysHoweverFarApartTheyAre() {
        val grid = layOut(listOf(group("2003-07-12", "2003", 1), group("undated", "?", 1)), PhotoLayout.ORIGINAL)

        assertThat(grid.neighbors["2003-07-12-1"]?.downAssetId).isEqualTo("undated-1")
        assertThat(grid.neighbors["undated-1"]?.upAssetId).isEqualTo("2003-07-12-1")
    }
}
