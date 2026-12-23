package nl.giejay.android.tv.immich.screensaver

import arrow.core.Either
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.AssetResponse
import org.junit.Test

class ScreensaverAlbumAssetSourceTest {

    @Test
    fun startupQueriesOnlyOneWaveEvenWhenHundredsOfAlbumsSelected() = runTest {
        val server = FakeAlbums((1..355).associate { "album-$it" to 50 })
        val source = server.source()

        val first = source.nextBatch().getOrNull()!!

        assertThat(server.randomCalls).hasSize(ScreensaverAlbumAssetSource.DEFAULT_PARALLEL_ALBUMS)
        assertThat(server.wholeAlbumCalls).isEmpty()
        assertThat(first.assets.map(::albumOf)).containsNoDuplicates()
        assertThat(first.assets).hasSize(ScreensaverAlbumAssetSource.DEFAULT_PARALLEL_ALBUMS)
        assertThat(first.canLoadMore).isTrue()
    }

    @Test
    fun showsEveryAlbumOnceBeforeAnyAlbumReturns() = runTest {
        val server = FakeAlbums((1..355).associate { "album-$it" to 50 })
        val source = server.source()

        val shown = source.take(photos = 710).map(::albumOf)

        assertThat(shown.take(355).toSet()).hasSize(355)
        assertThat(shown.drop(355).take(355).toSet()).hasSize(355)
        // The second round comes out of the reserves, so spreading costs one request per album.
        assertThat(server.randomCalls).containsNoDuplicates()
        assertThat(server.wholeAlbumCalls).isEmpty()
    }

    @Test
    fun keepsAlternatingAlbumsAfterTheSamplesRunOut() = runTest {
        val server = FakeAlbums((1..10).associate { "album-$it" to 100 })
        val source = server.source()

        val shown = source.takeAll().map(::albumOf)

        assertThat(shown).hasSize(1000)
        shown.chunked(10).forEach { round -> assertThat(round.toSet()).hasSize(10) }
    }

    @Test
    fun showsEveryPhotoOnceWhenAlbumsDifferInSize() = runTest {
        val server = FakeAlbums(mapOf("small" to 3, "medium" to 40, "large" to 200))

        val shown = server.source().takeAll().map { it.id }

        assertThat(shown).containsNoDuplicates()
        assertThat(shown).hasSize(243)
    }

    @Test
    fun fillsTheFirstBatchFromOneRequestWhenOneAlbumIsSelected() = runTest {
        val server = FakeAlbums(mapOf("only" to 500))

        val first = server.source().nextBatch().getOrNull()!!

        assertThat(first.assets).hasSize(ScreensaverAlbumAssetSource.DEFAULT_TARGET_BATCH_SIZE)
        assertThat(server.randomCalls).containsExactly("only")
        assertThat(server.wholeAlbumCalls).isEmpty()
    }

    @Test
    fun fetchesSharedAlbumsWholeOnlyWhenTheirTurnComes() = runTest {
        val server = FakeAlbums((1..200).associate { "shared-$it" to 75 }, omittedFromRandom = true)
        val source = server.source()

        val first = source.nextBatch().getOrNull()!!
        assertThat(first.assets.map(::albumOf).toSet()).hasSize(5)
        assertThat(server.wholeAlbumCalls).hasSize(5)

        val second = source.nextBatch().getOrNull()!!
        assertThat(second.assets.map(::albumOf).toSet()).hasSize(50)
        assertThat(server.wholeAlbumCalls).hasSize(55)
    }

    @Test
    fun skipsSingleFailingAlbumWithoutAbortingStartup() = runTest {
        val albumIds = listOf("broken-album", "healthy-album")
        val source = ScreensaverAlbumAssetSource(
            albumIds = albumIds,
            fetchRandom = { albumId, _ ->
                if (albumId == "broken-album") {
                    Either.Left("404 Not Found")
                } else {
                    Either.Right(AssetResponse(listOf(testAsset("good-1")), true))
                }
            },
            fetchAllInAlbum = { albumId ->
                if (albumId == "broken-album") {
                    Either.Left("404 Not Found")
                } else {
                    Either.Right(AssetResponse(listOf(testAsset("good-1"), testAsset("good-2")), false))
                }
            },
            shuffleAlbums = { it },
            shuffleAssets = { it },
        )

        val first = source.nextBatch().getOrNull()!!
        assertThat(first.assets.map { it.id }).containsExactly("good-1")
        assertThat(first.canLoadMore).isTrue()

        val second = source.nextBatch().getOrNull()!!
        assertThat(second.assets.map { it.id }).containsExactly("good-2")
        assertThat(second.canLoadMore).isFalse()
    }

    @Test
    fun returnsLeftWhenEveryAlbumFails() = runTest {
        val source = ScreensaverAlbumAssetSource(
            albumIds = listOf("a1", "a2"),
            fetchRandom = { _, _ -> Either.Left("Server unreachable") },
            fetchAllInAlbum = { Either.Left("Server unreachable") },
            shuffleAlbums = { it },
            shuffleAssets = { it },
        )

        val result = source.nextBatch()
        assertThat(result.isLeft()).isTrue()
        assertThat(result.leftOrNull()).isEqualTo("Server unreachable")
    }

    @Test
    fun filtersExcludedAssetsAndExhaustsCleanlyAfterSweep() = runTest {
        val source = ScreensaverAlbumAssetSource(
            albumIds = listOf("a1", "a2"),
            fetchRandom = { albumId, _ ->
                if (albumId == "a1") {
                    Either.Right(AssetResponse(listOf(testAsset("excluded-1")), true))
                } else {
                    Either.Right(AssetResponse(listOf(testAsset("kept-1")), true))
                }
            },
            fetchAllInAlbum = { albumId ->
                if (albumId == "a1") {
                    Either.Right(AssetResponse(listOf(testAsset("excluded-1"), testAsset("kept-2")), false))
                } else {
                    Either.Right(AssetResponse(listOf(testAsset("kept-1")), false))
                }
            },
            filterAssets = { assets -> assets.filterNot { it.id.startsWith("excluded-") } },
            parallelAlbums = 1,
            shuffleAlbums = { it },
            shuffleAssets = { it },
        )

        val shown = source.takeAll().map { it.id }

        assertThat(shown).containsExactly("kept-1", "kept-2")
        assertThat(source.nextBatch().getOrNull()!!.assets).isEmpty()
    }

    /** Albums whose photos are named `<album>/<number>`, answering like Immich does. */
    private class FakeAlbums(private val sizes: Map<String, Int>, private val omittedFromRandom: Boolean = false) {
        val randomCalls = mutableListOf<String>()
        val wholeAlbumCalls = mutableListOf<String>()

        fun source() = ScreensaverAlbumAssetSource(
            albumIds = sizes.keys.toList(),
            fetchRandom = { albumId, pageCount ->
                randomCalls += albumId
                val photos = if (omittedFromRandom) emptyList() else photosOf(albumId).shuffled().take(pageCount)
                Either.Right(AssetResponse(photos, true))
            },
            fetchAllInAlbum = { albumId ->
                wholeAlbumCalls += albumId
                Either.Right(AssetResponse(photosOf(albumId), false))
            },
        )

        private fun photosOf(albumId: String) = (1..sizes.getValue(albumId)).map { testAsset("$albumId/$it") }
    }

    private fun albumOf(asset: Asset): String = asset.id.substringBefore('/')

    private suspend fun ScreensaverAlbumAssetSource.take(photos: Int): List<Asset> {
        val shown = mutableListOf<Asset>()
        while (shown.size < photos) shown += nextBatch().getOrNull()!!.assets
        return shown.take(photos)
    }

    private suspend fun ScreensaverAlbumAssetSource.takeAll(): List<Asset> {
        val shown = mutableListOf<Asset>()
        do {
            val batch = nextBatch().getOrNull()!!
            shown += batch.assets
        } while (batch.canLoadMore)
        return shown
    }

    private companion object {
        private fun testAsset(id: String) = Asset(
            id = id,
            type = "IMAGE",
            deviceAssetId = null,
            exifInfo = null,
            fileModifiedAt = null,
            albumName = null,
            people = null,
            tags = null,
            originalPath = null,
            originalFileName = null,
            isFavorite = false,
        )
    }
}
