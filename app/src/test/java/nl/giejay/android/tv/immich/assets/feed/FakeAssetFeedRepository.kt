package nl.giejay.android.tv.immich.assets.feed

import arrow.core.Either
import kotlinx.coroutines.CompletableDeferred

/**
 * Answers feed queries from a queue and records them. Once the queue is empty it answers with
 * [fallback], so a test only has to script the pages it cares about. Setting [gate] holds the next
 * answer in flight, which is how tests observe the reload state.
 */
internal class FakeAssetFeedRepository(
    private val answers: MutableList<Either<String, AssetFeedPage>> = mutableListOf(),
) : AssetFeedRepository {

    val queries = mutableListOf<AssetFeedQuery>()
    var fallback: Either<String, AssetFeedPage> = Either.Right(AssetFeedPage(emptyList(), false))
    var gate: CompletableDeferred<Unit>? = null

    fun enqueue(page: AssetFeedPage) {
        answers += Either.Right(page)
    }

    fun enqueueError(message: String) {
        answers += Either.Left(message)
    }

    override suspend fun loadFeed(query: AssetFeedQuery): Either<String, AssetFeedPage> {
        queries += query
        gate?.await()
        return if (answers.isEmpty()) fallback else answers.removeAt(0)
    }
}
