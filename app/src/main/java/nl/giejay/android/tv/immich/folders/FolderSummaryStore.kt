package nl.giejay.android.tv.immich.folders

import arrow.core.Either
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.giejay.android.tv.immich.api.model.Asset

private const val SUMMARY_CONCURRENCY = 3

/**
 * Counts and cover photos for the folder rows of one level.
 *
 * A row can only say how many photos and videos a folder holds, and show a cover, after that
 * folder's assets have been fetched, so this costs one request per row. Requests run
 * [SUMMARY_CONCURRENCY] at a time and every result is cached for the session, so stepping back into
 * a level is instant. A preview that fetches a folder's assets hands them over through [record],
 * which also means the folders inside an "include subfolders" preview get their rows filled in.
 */
internal class FolderSummaryStore(
    private val scope: CoroutineScope,
    private val loadAssets: suspend (String) -> Either<String, List<Asset>>,
) {
    private val summaries = MutableStateFlow<Map<String, FolderSummary>>(emptyMap())
    val state: StateFlow<Map<String, FolderSummary>> = summaries.asStateFlow()

    private var levelJob: Job? = null

    /** Fetches this level's missing rows and abandons the previous level's pending requests. */
    fun loadLevel(paths: List<String>) {
        val missing = paths.distinct().filterNot(summaries.value::containsKey)
        if (missing.isEmpty()) return
        levelJob?.cancel()
        levelJob = scope.launch {
            missing.chunked(SUMMARY_CONCURRENCY).forEach { chunk ->
                coroutineScope { chunk.map { path -> async { loadOne(path) } }.awaitAll() }
            }
        }
    }

    fun record(path: String, assets: List<Asset>) {
        val summary = assets.toSummary()
        // `update` rather than a read-modify-write: previews and row loads record from separate jobs.
        summaries.update { it + (path to summary) }
    }

    private suspend fun loadOne(path: String) {
        // A folder that fails keeps no entry, so it is retried the next time its level is opened.
        loadAssets(path).getOrNull()?.let { record(path, it) }
    }
}

internal fun List<Asset>.toSummary(): FolderSummary = FolderSummary(
    photoCount = count { !it.isVideoAsset() },
    videoCount = count { it.isVideoAsset() },
    // A still reads better as a cover, but a folder of only videos still gets a thumbnail.
    coverAssetId = firstOrNull { !it.isVideoAsset() }?.id ?: firstOrNull()?.id,
)

internal fun Asset.isVideoAsset(): Boolean = type.equals("VIDEO", ignoreCase = true)
