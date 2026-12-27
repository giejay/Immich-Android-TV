package nl.giejay.android.tv.immich.ui.components.mosaic

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class MosaicLayoutTest {

    private data class Photo(val id: String, val ratio: Double)

    private val spec = MosaicSpec(contentWidthPx = 1000, rowHeightPx = 200, gapPx = 10)
    private val ratios = listOf(1.5, 0.75, 1.0, 1.78, 0.67, 1.33, 1.5, 2.4, 0.75)
    private val photos = ratios.mapIndexed { index, ratio -> Photo("p$index", ratio) }

    private fun rowsOf(photos: List<Photo>) = MosaicLayout.rows(photos, spec, idOf = { it.id }, ratioOf = { it.ratio })

    @Test
    fun fullRowsFillTheWidthAndKeepTheProportions() {
        val rows = rowsOf(photos)

        assertThat(rows.flatten().map { it.id }).isEqualTo(photos.map { it.id })
        rows.dropLast(1).forEach { row ->
            assertThat(row.first().xPx).isEqualTo(0)
            assertThat(row.last().rightPx).isEqualTo(spec.contentWidthPx)
        }
        rows.flatten().forEach { cell ->
            assertThat(cell.heightPx).isAtMost(spec.rowHeightPx)
            assertThat(cell.widthPx.toDouble() / cell.heightPx).isWithin(0.03).of(cell.item.ratio)
        }
    }

    @Test
    fun extremeRatiosAreClamped() {
        assertThat(MosaicLayout.clampRatio(0.1)).isEqualTo(0.35)
        assertThat(MosaicLayout.clampRatio(9.0)).isEqualTo(3.0)
        assertThat(MosaicLayout.clampRatio(1.5)).isEqualTo(1.5)
    }

    @Test
    fun aNewPageOnlyChangesTheLastRow() {
        (1..photos.size).forEach { loaded ->
            val before = rowsOf(photos.take(loaded))
            val after = rowsOf(photos)

            assertThat(after.take(before.size - 1)).isEqualTo(before.dropLast(1))
            assertThat(after[before.size - 1].map { it.id }).containsAtLeastElementsIn(before.last().map { it.id })
        }
    }

    @Test
    fun upAndDownGoToTheCellThatOverlapsMost() {
        fun cell(id: String, xPx: Int, widthPx: Int) = MosaicCell(id, id, xPx, widthPx, heightPx = 100)
        val rows = listOf(
            listOf(cell("wide", 0, 600), cell("narrow", 610, 390)),
            listOf(cell("a", 0, 100), cell("b", 110, 400), cell("c", 520, 480)),
        )

        val neighbors = MosaicLayout.neighbors(rows)

        assertThat(neighbors["wide"]).isEqualTo(MosaicNeighbors(null, "narrow", null, "b"))
        assertThat(neighbors["narrow"]).isEqualTo(MosaicNeighbors("wide", null, null, "c"))
        assertThat(neighbors["c"]).isEqualTo(MosaicNeighbors("b", null, "narrow", null))
    }

    @Test
    fun rowsThatAreNotConnectedHaveNoVerticalNeighbors() {
        val rows = listOf(rowsOf(photos.take(2)).single(), rowsOf(photos.drop(2).take(2)).single())

        val neighbors = MosaicLayout.neighbors(rows) { _, _ -> false }

        assertThat(neighbors.values.mapNotNull { it.upAssetId ?: it.downAssetId }).isEmpty()
    }
}
