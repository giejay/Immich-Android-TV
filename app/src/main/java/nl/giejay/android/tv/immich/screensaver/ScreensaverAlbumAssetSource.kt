package nl.giejay.android.tv.immich.screensaver

import arrow.core.Either
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.AssetResponse
import nl.giejay.android.tv.immich.shared.util.Utils.pmap
import timber.log.Timber

/**
 * Streams unseen photos spread evenly across all screensaver-selected albums, without making
 * startup wait on every album.
 *
 * Albums take turns: every round each album gives one photo, in a new random order, so no album
 * returns before all the others have had their turn (#351). An album only makes a request when its
 * turn comes and its reserve of fetched photos is empty:
 *
 * 1. First a small sample from `/search/random`, which lasts for several rounds.
 * 2. Then the whole album, for the photos the sample missed. This follows straight away when the
 *    sample gives nothing new, because `/search/random` omits shared albums.
 *
 * Immich's search endpoints treat `albumIds` as an AND filter rather than OR, so albums have to be
 * queried one ID per request. Querying hundreds of selected albums up front blocks the first slide
 * for 15-25 seconds (#343), so the first batch stops after one wave of [parallelAlbums] requests.
 */
class ScreensaverAlbumAssetSource(
    albumIds: List<String>,
    private val fetchRandom: suspend (albumId: String, pageCount: Int) -> Either<String, AssetResponse>,
    private val fetchAllInAlbum: suspend (albumId: String) -> Either<String, AssetResponse>,
    private val filterAssets: (List<Asset>) -> List<Asset> = { it },
    private val parallelAlbums: Int = DEFAULT_PARALLEL_ALBUMS,
    private val targetBatchSize: Int = DEFAULT_TARGET_BATCH_SIZE,
    private val shuffleAlbums: (List<String>) -> List<String> = { it.shuffled() },
    private val shuffleAssets: (List<Asset>) -> List<Asset> = { it.shuffled() },
) {
    private val mutex = Mutex()

    private val albums = albumIds.distinct().associateWith(::AlbumReserve)
    private val waitingThisRound = ArrayDeque<AlbumReserve>()
    private val nextRound = albums.values.toMutableList()

    // With few albums a sample of the default size would not fill the first batch.
    private val sampleSize = maxOf(MIN_SAMPLE_SIZE, targetBatchSize / albums.size.coerceAtLeast(1))

    private val seenAssetIds = HashSet<String>()
    private var isFirstBatch = true

    // A single deleted/broken album among hundreds should not abort the screensaver; we only
    // return an error when every request failed and no photos could be loaded at all.
    private var fetchOutcome: FetchOutcome = FetchOutcome.NoResponsesYet

    /**
     * Loads up to [targetBatchSize] unseen photos. The first batch holds only what the first
     * successful wave of requests gave, so the screensaver can start; an empty batch means that all
     * albums are exhausted.
     */
    suspend fun nextBatch(): Either<String, AssetResponse> = mutex.withLock {
        val batch = mutableListOf<Asset>()
        while (batch.size < targetBatchSize && hasRemainingAlbums()) {
            startRoundIfNeeded()
            val turn = waitingThisRound.take(minOf(parallelAlbums, targetBatchSize - batch.size))
            // The screensaver waits for the first batch, so return what there is before a second wave
            // of requests. Later batches load while photos are showing, so they can wait.
            val needsAnotherWave = batch.isNotEmpty() && turn.any { it.needsFetch }
            if (isFirstBatch && needsAnotherWave) break
            batch += takeOnePhotoEach(turn)
        }

        val outcome = fetchOutcome
        if (batch.isEmpty() && outcome is FetchOutcome.OnlyFailures) {
            // Every album call failed (nothing succeeded at all), so surface the error instead of
            // masquerading a network/server outage as an empty album selection.
            return@withLock Either.Left(outcome.lastError)
        }
        isFirstBatch = false
        Either.Right(AssetResponse(assets = batch, canLoadMore = hasRemainingAlbums()))
    }

    private fun hasRemainingAlbums(): Boolean = waitingThisRound.isNotEmpty() || nextRound.isNotEmpty()

    private fun startRoundIfNeeded() {
        if (waitingThisRound.isNotEmpty()) return
        shuffleAlbums(nextRound.map { it.albumId }).mapTo(waitingThisRound, albums::getValue)
        nextRound.clear()
    }

    /** Gives each album in [turn] its turn and moves the ones that may have more to the next round. */
    private suspend fun takeOnePhotoEach(turn: List<AlbumReserve>): List<Asset> {
        // At most two passes: the sample, and the whole album for those the sample gave nothing.
        while (turn.any { it.needsFetch }) {
            fillReserves(turn.filter { it.needsFetch })
        }
        repeat(turn.size) { waitingThisRound.removeFirst() }
        val photos = turn.mapNotNull { it.photos.removeFirstOrNull() }
        nextRound += turn.filterNot { it.isExhausted }
        return photos
    }

    private suspend fun fillReserves(reserves: List<AlbumReserve>) {
        val responses = reserves.pmap { reserve ->
            when (reserve.nextFetch) {
                NextFetch.RANDOM_SAMPLE -> fetchRandom(reserve.albumId, sampleSize)
                else -> fetchAllInAlbum(reserve.albumId)
            }
        }
        // Only the requests run in parallel; the shared state below is not thread-safe.
        reserves.zip(responses).forEach { (reserve, response) -> store(reserve, response) }
    }

    private fun store(reserve: AlbumReserve, response: Either<String, AssetResponse>) {
        val fetched = reserve.nextFetch
        reserve.nextFetch = if (fetched == NextFetch.RANDOM_SAMPLE) NextFetch.WHOLE_ALBUM else NextFetch.NOTHING
        response.fold(
            ifLeft = { error ->
                Timber.w("Fetching %s failed for album %s: %s", fetched, reserve.albumId, error)
                fetchOutcome = fetchOutcome.recordFailure(error)
            },
            ifRight = { page ->
                fetchOutcome = fetchOutcome.recordSuccess()
                // Apply local exclusions (excluded albums / exclude_immich_tv tag) and drop photos
                // that this or another album already gave.
                val unseen = filterAssets(page.assets).filter { asset -> seenAssetIds.add(asset.id) }
                reserve.photos.addAll(shuffleAssets(unseen))
            },
        )
    }

    companion object {
        // Matches OkHttp's default maxRequestsPerHost (5) so startup completes in one HTTP wave.
        const val DEFAULT_PARALLEL_ALBUMS = 5
        const val DEFAULT_TARGET_BATCH_SIZE = 50

        // One request then serves an album for this many rounds.
        const val MIN_SAMPLE_SIZE = 10
    }
}

private enum class NextFetch { RANDOM_SAMPLE, WHOLE_ALBUM, NOTHING }

/** The fetched photos of one album that were not shown yet, and how to get more of them. */
private class AlbumReserve(val albumId: String) {
    val photos = ArrayDeque<Asset>()
    var nextFetch = NextFetch.RANDOM_SAMPLE

    val needsFetch: Boolean get() = photos.isEmpty() && nextFetch != NextFetch.NOTHING
    val isExhausted: Boolean get() = photos.isEmpty() && nextFetch == NextFetch.NOTHING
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
