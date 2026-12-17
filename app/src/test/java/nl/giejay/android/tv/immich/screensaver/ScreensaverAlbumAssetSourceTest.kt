package nl.giejay.android.tv.immich.screensaver

import arrow.core.Either
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.AssetResponse
import org.junit.Test

class ScreensaverAlbumAssetSourceTest {

    @Test
    fun startupQueriesOnlyOneChunkEvenWhenHundredsOfAlbumsSelected() = runTest {
        val albumIds = (1..355).map { "album-$it" }
        val randomCalls = mutableListOf<Pair<String, Int>>()
        val sweepCalls = mutableListOf<String>()

        val source = ScreensaverAlbumAssetSource(
            albumIds = albumIds,
            fetchRandom = { albumId, pageCount ->
                randomCalls += albumId to pageCount
                val assets = (1..pageCount).map { idx -> testAsset("$albumId-rand-$idx") }
                Either.Right(AssetResponse(assets, true))
            },
            fetchAllInAlbum = { albumId ->
                sweepCalls += albumId
                Either.Right(AssetResponse(listOf(testAsset("$albumId-all-1")), false))
            },
            shuffleAlbums = { it },
            shuffleAssets = { it },
        )

        val first = source.nextBatch().getOrNull()!!
        assertThat(randomCalls).hasSize(ScreensaverAlbumAssetSource.DEFAULT_ALBUMS_PER_BATCH)
        assertThat(randomCalls.map { it.second }).containsExactly(10, 10, 10, 10, 10)
        assertThat(sweepCalls).isEmpty()
        assertThat(first.assets).hasSize(50)
        assertThat(first.canLoadMore).isTrue()

        val second = source.nextBatch().getOrNull()!!
        assertThat(randomCalls).hasSize(ScreensaverAlbumAssetSource.DEFAULT_ALBUMS_PER_BATCH * 2)
        assertThat(second.assets).hasSize(50)
        assertThat(second.assets.map { it.id }).containsNoneIn(first.assets.map { it.id })
        assertThat(second.canLoadMore).isTrue()
    }

    @Test
    fun sharedOnlyManyAlbumsSweepsLazilyOneAlbumAtATime() = runTest {
        val albumIds = (1..200).map { "shared-$it" }
        val randomCalls = mutableListOf<String>()
        val sweepCalls = mutableListOf<String>()

        val source = ScreensaverAlbumAssetSource(
            albumIds = albumIds,
            fetchRandom = { albumId, _ ->
                randomCalls += albumId
                Either.Right(AssetResponse(emptyList(), true))
            },
            fetchAllInAlbum = { albumId ->
                sweepCalls += albumId
                val assets = (1..75).map { idx -> testAsset("$albumId-asset-$idx") }
                Either.Right(AssetResponse(assets, false))
            },
            shuffleAlbums = { it },
            shuffleAssets = { it },
        )

        // Startup queries 1 random chunk (5 albums), sees empty, then sweeps ONLY 1 album.
        val first = source.nextBatch().getOrNull()!!
        assertThat(randomCalls).hasSize(5)
        assertThat(sweepCalls).containsExactly("shared-1")
        assertThat(first.assets).hasSize(50)
        assertThat(first.canLoadMore).isTrue()

        // Second call drains the buffered 25 remaining assets from shared-1 without any new HTTP call.
        val second = source.nextBatch().getOrNull()!!
        assertThat(sweepCalls).containsExactly("shared-1")
        assertThat(second.assets).hasSize(25)
        assertThat(second.canLoadMore).isTrue()

        // Third call sweeps shared-2 from the priority queue.
        val third = source.nextBatch().getOrNull()!!
        assertThat(sweepCalls).containsExactly("shared-1", "shared-2")
        assertThat(third.assets).hasSize(50)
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
            albumsPerBatch = 1,
            shuffleAlbums = { it },
            shuffleAssets = { it },
        )

        // Chunk 1 ("a1") has only an excluded asset -> random returns 1, filtered to 0 -> advances to chunk 2 ("a2")
        val first = source.nextBatch().getOrNull()!!
        assertThat(first.assets.map { it.id }).containsExactly("kept-1")
        assertThat(first.canLoadMore).isTrue()

        // Sweep finds "kept-2" from "a1", skips duplicate "kept-1" in "a2", and marks exhausted
        val second = source.nextBatch().getOrNull()!!
        assertThat(second.assets.map { it.id }).containsExactly("kept-2")
        assertThat(second.canLoadMore).isTrue()

        val third = source.nextBatch().getOrNull()!!
        assertThat(third.assets).isEmpty()
        assertThat(third.canLoadMore).isFalse()
    }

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
