package nl.giejay.android.tv.immich.screensaver

import arrow.core.Either
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.AssetResponse
import nl.giejay.android.tv.immich.shared.util.Utils.pmap
import timber.log.Timber

/**
 * Lazily loads shuffled, deduplicated assets across an arbitrary number of selected albums
 * without blocking screensaver startup proportionally to album count.
 *
 * Loading runs in two lazy phases:
 * 1. Chunked random pass: queries at most [albumsPerBatch] albums per batch via [fetchRandom],
 *    yielding the first screen of photos in O(1) HTTP requests even when hundreds of albums are
 *    selected. Albums whose random search fails or returns empty (e.g. shared-only albums) are
 *    queued for lazy per-album sweep.
 * 2. Per-album sweep pass: once all albums have been visited in phase 1, remaining un-swept
 *    albums are fetched one at a time via [fetchAllInAlbum] and buffered so excess assets are
 *    handed out in [targetBatchSize] increments on subsequent [nextBatch] calls.
 */
class ScreensaverAlbumAssetSource(
    albumIds: List<String>,
    private val fetchRandom: suspend (albumId: String, pageCount: Int) -> Either<String, AssetResponse>,
    private val fetchAllInAlbum: suspend (albumId: String) -> Either<String, AssetResponse>,
    private val filterAssets: (List<Asset>) -> List<Asset> = { it },
    private val albumsPerBatch: Int = DEFAULT_ALBUMS_PER_BATCH,
    private val targetBatchSize: Int = DEFAULT_TARGET_BATCH_SIZE,
    private val shuffleAlbums: (List<String>) -> List<String> = { it.shuffled() },
    private val shuffleAssets: (List<Asset>) -> List<Asset> = { it.shuffled() },
) {
    private val mutex = Mutex()
    private val orderedAlbums: List<String> = shuffleAlbums(albumIds.distinct())
    private var randomCursor = 0
    private val prioritySweepQueue = ArrayDeque<String>()
    private var sweepCursor = 0
    private val sweptAlbums = HashSet<String>()
    private val seenIds = HashSet<String>()
    private val buffer = ArrayDeque<Asset>()
    private var anySucceeded = false
    private var lastError: String? = null

    suspend fun nextBatch(): Either<String, AssetResponse> = mutex.withLock {
        while (buffer.isEmpty()) {
            advanceSweepCursor()
            when {
                prioritySweepQueue.isNotEmpty() -> sweepNextAlbum(prioritySweepQueue.removeFirst())
                randomCursor < orderedAlbums.size -> fetchNextRandomChunk()
                sweepCursor < orderedAlbums.size -> sweepNextAlbum(orderedAlbums[sweepCursor++])
                else -> break
            }
        }

        if (buffer.isEmpty() && !anySucceeded && lastError != null) {
            return@withLock Either.Left(lastError!!)
        }

        val batch = drainBuffer()
        advanceSweepCursor()
        val canLoadMore = buffer.isNotEmpty() ||
            prioritySweepQueue.isNotEmpty() ||
            randomCursor < orderedAlbums.size ||
            sweepCursor < orderedAlbums.size
        Either.Right(AssetResponse(batch, canLoadMore = canLoadMore))
    }

    private suspend fun fetchNextRandomChunk() {
        val end = (randomCursor + albumsPerBatch).coerceAtMost(orderedAlbums.size)
        val chunk = orderedAlbums.subList(randomCursor, end)
        randomCursor = end

        val perAlbumCount = (targetBatchSize / chunk.size).coerceAtLeast(1)
        val results = chunk.pmap { albumId -> albumId to fetchRandom(albumId, perAlbumCount) }

        val collected = mutableListOf<Asset>()
        results.forEach { (albumId, result) ->
            result.fold(
                ifLeft = { error ->
                    Timber.w("Random search failed for album %s: %s", albumId, error)
                    lastError = error
                    prioritySweepQueue.addLast(albumId)
                },
                ifRight = { response ->
                    anySucceeded = true
                    if (response.assets.isEmpty()) {
                        // Shared-only albums return empty from /search/random, so queue a sweep.
                        prioritySweepQueue.addLast(albumId)
                    } else {
                        collected.addAll(response.assets)
                    }
                },
            )
        }
        addFilteredUnseenToBuffer(collected)
    }

    private suspend fun sweepNextAlbum(albumId: String) {
        if (!sweptAlbums.add(albumId)) return
        fetchAllInAlbum(albumId).fold(
            ifLeft = { error ->
                Timber.w("Full album fetch failed for album %s: %s", albumId, error)
                lastError = error
            },
            ifRight = { response ->
                anySucceeded = true
                addFilteredUnseenToBuffer(response.assets)
            },
        )
    }

    private fun addFilteredUnseenToBuffer(assets: List<Asset>) {
        if (assets.isEmpty()) return
        val unseen = filterAssets(assets).filter { seenIds.add(it.id) }
        if (unseen.isNotEmpty()) {
            buffer.addAll(shuffleAssets(unseen))
        }
    }

    private fun drainBuffer(): List<Asset> {
        val count = targetBatchSize.coerceAtMost(buffer.size)
        val batch = ArrayList<Asset>(count)
        repeat(count) {
            batch.add(buffer.removeFirst())
        }
        return batch
    }

    private fun advanceSweepCursor() {
        while (sweepCursor < orderedAlbums.size && orderedAlbums[sweepCursor] in sweptAlbums) {
            sweepCursor++
        }
    }

    companion object {
        // Matches OkHttp's default maxRequestsPerHost (5) so startup completes in a single HTTP wave.
        const val DEFAULT_ALBUMS_PER_BATCH = 5
        const val DEFAULT_TARGET_BATCH_SIZE = 50
    }
}
