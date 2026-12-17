package nl.giejay.android.tv.immich.screensaver

import arrow.core.Either
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.AssetResponse
import nl.giejay.android.tv.immich.shared.util.Utils.pmap
import timber.log.Timber

/**
 * Streams shuffled, deduplicated photos across all screensaver-selected albums without making
 * startup wait on every album.
 *
 * Immich's search endpoints treat `albumIds` as an AND filter rather than OR, so albums have to be
 * queried one ID per request. Querying hundreds of selected albums up front blocks the first slide
 * for 15-25 seconds. Instead, each album moves forward through three simple queues:
 *
 * 1. [pendingRandomSample] — fast startup path: sample at most [albumsPerBatch] albums per batch
 *    via `/search/random` so the first screen appears after one small wave of requests.
 * 2. [pendingFallbackFetch] — shared-album / error fallback: Immich's `/search/random` omits
 *    shared albums (returning an empty list). Any album whose random call returns empty or fails
 *    is placed here so we fall back to fetching that single album in full right away if needed.
 * 3. [pendingRemainingSweep] — background completion: albums that returned a random sample move
 *    here. Once every selected album has been sampled once, later `loadMore` calls fetch remaining
 *    unseen photos one album at a time.
 */
class ScreensaverAlbumAssetSource(
    albumIds: List<String>,
    private val fetchRandom: suspend (albumId: String, pageCount: Int) -> Either<String, AssetResponse>,
    private val fetchAllInAlbum: suspend (albumId: String) -> Either<String, AssetResponse>,
    private val filterAssets: (List<Asset>) -> List<Asset> = { it },
    private val albumsPerBatch: Int = DEFAULT_ALBUMS_PER_BATCH,
    private val targetBatchSize: Int = DEFAULT_TARGET_BATCH_SIZE,
    shuffleAlbums: (List<String>) -> List<String> = { it.shuffled() },
    private val shuffleAssets: (List<Asset>) -> List<Asset> = { it.shuffled() },
) {
    private val mutex = Mutex()

    // Each distinct album ID starts in pendingRandomSample and moves to at most one of the two
    // full-fetch queues below, so no album is ever swept twice.
    private val pendingRandomSample = ArrayDeque(shuffleAlbums(albumIds.distinct()))
    private val pendingFallbackFetch = ArrayDeque<String>()
    private val pendingRemainingSweep = ArrayDeque<String>()

    private val seenAssetIds = HashSet<String>()
    private val photoBuffer = ArrayDeque<Asset>()

    // A single deleted/broken album among hundreds should not abort the screensaver; we only
    // return an error when every request failed and no photos could be loaded at all.
    private var fetchOutcome: FetchOutcome = FetchOutcome.NoResponsesYet

    /**
     * Loads up to [targetBatchSize] unseen photos, running only enough API calls to fill a
     * non-empty batch (or exhausting all albums if none have usable photos).
     */
    suspend fun nextBatch(): Either<String, AssetResponse> = mutex.withLock {
        while (photoBuffer.isEmpty() && hasRemainingWork()) {
            loadNextStep()
        }

        val outcome = fetchOutcome
        if (photoBuffer.isEmpty() && outcome is FetchOutcome.OnlyFailures) {
            // Every album call failed (nothing succeeded at all), so surface the error instead of
            // masquerading a network/server outage as an empty album selection.
            return@withLock Either.Left(outcome.lastError)
        }

        val batch = photoBuffer.removeFirstUpTo(targetBatchSize)
        Either.Right(AssetResponse(assets = batch, canLoadMore = hasRemainingWork()))
    }

    private fun hasRemainingWork(): Boolean =
        photoBuffer.isNotEmpty() ||
            pendingFallbackFetch.isNotEmpty() ||
            pendingRandomSample.isNotEmpty() ||
            pendingRemainingSweep.isNotEmpty()

    private suspend fun loadNextStep() {
        when {
            // Priority 1: if the previous random chunk yielded nothing (for example, all albums in
            // that chunk were shared-only), sweep one of those albums immediately before moving on.
            pendingFallbackFetch.isNotEmpty() -> {
                fetchFullAlbum(pendingFallbackFetch.removeFirst())
            }

            // Priority 2: sample the next small chunk of albums in parallel via /search/random.
            pendingRandomSample.isNotEmpty() -> {
                sampleNextAlbumChunk()
            }

            // Priority 3: all albums have been sampled once; sweep remaining unseen photos lazily.
            pendingRemainingSweep.isNotEmpty() -> {
                fetchFullAlbum(pendingRemainingSweep.removeFirst())
            }
        }
    }

    private suspend fun sampleNextAlbumChunk() {
        val albumChunk = pendingRandomSample.removeFirstUpTo(albumsPerBatch)
        val photosPerAlbum = (targetBatchSize / albumChunk.size).coerceAtLeast(1)

        val responses = albumChunk.pmap { albumId ->
            albumId to fetchRandom(albumId, photosPerAlbum)
        }

        val sampledPhotos = mutableListOf<Asset>()
        for ((albumId, result) in responses) {
            result.fold(
                ifLeft = { error ->
                    Timber.w("Random search failed for album %s: %s", albumId, error)
                    fetchOutcome = fetchOutcome.recordFailure(error)
                    pendingFallbackFetch.addLast(albumId)
                },
                ifRight = { response ->
                    fetchOutcome = fetchOutcome.recordSuccess()
                    if (response.assets.isEmpty()) {
                        // Shared albums return empty from /search/random; queue a full fetch.
                        pendingFallbackFetch.addLast(albumId)
                    } else {
                        sampledPhotos.addAll(response.assets)
                        // Queue for background sweep later in case the album has more photos than sampled.
                        pendingRemainingSweep.addLast(albumId)
                    }
                },
            )
        }
        bufferUnseenPhotos(sampledPhotos)
    }

    private suspend fun fetchFullAlbum(albumId: String) {
        fetchAllInAlbum(albumId).fold(
            ifLeft = { error ->
                Timber.w("Full album fetch failed for album %s: %s", albumId, error)
                fetchOutcome = fetchOutcome.recordFailure(error)
            },
            ifRight = { response ->
                fetchOutcome = fetchOutcome.recordSuccess()
                bufferUnseenPhotos(response.assets)
            },
        )
    }

    private fun bufferUnseenPhotos(rawAssets: List<Asset>) {
        // Short-circuit empty server responses so we avoid unnecessary filtering/shuffling.
        if (rawAssets.isEmpty()) return
        // Apply local exclusions (excluded albums / exclude_immich_tv tag) and drop duplicates
        // already shown in an earlier batch before shuffling into the outgoing buffer.
        val newPhotos = filterAssets(rawAssets).filter { asset -> seenAssetIds.add(asset.id) }
        // Only shuffle and append if at least one asset survived filtering and deduplication.
        if (newPhotos.isNotEmpty()) {
            photoBuffer.addAll(shuffleAssets(newPhotos))
        }
    }

    companion object {
        // Matches OkHttp's default maxRequestsPerHost (5) so startup completes in one HTTP wave.
        const val DEFAULT_ALBUMS_PER_BATCH = 5
        const val DEFAULT_TARGET_BATCH_SIZE = 50
    }
}

/** Tracks whether at least one album request succeeded so a single 404 does not abort startup. */
private sealed interface FetchOutcome {
    data object NoResponsesYet : FetchOutcome
    data object HasSucceeded : FetchOutcome
    data class OnlyFailures(val lastError: String) : FetchOutcome

    fun recordSuccess(): FetchOutcome = HasSucceeded

    fun recordFailure(error: String): FetchOutcome = when (this) {
        // Sticky success: once any album loads, a failure on another album only gets skipped.
        HasSucceeded -> HasSucceeded
        NoResponsesYet, is OnlyFailures -> OnlyFailures(error)
    }
}

private fun <T> ArrayDeque<T>.removeFirstUpTo(maxCount: Int): List<T> {
    val count = maxCount.coerceAtMost(size)
    return List(count) { removeFirst() }
}
