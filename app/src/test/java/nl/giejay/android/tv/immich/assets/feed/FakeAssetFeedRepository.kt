package nl.giejay.android.tv.immich.assets.feed

import arrow.core.Either
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.coroutineContext

/**
 * Answers feed queries from a queue and records them. Once the queue is empty it answers with
 * [fallback], so a test only has to script the pages it cares about. Setting [gate] holds the next
 * answer in flight, which is how tests observe the reload state; [gateCall] holds one specific call
 * so later calls can still answer while it is pending.
 */
internal class FakeAssetFeedRepository(
    private val answers: MutableList<Either<String, AssetFeedPage>> = mutableListOf(),
) : AssetFeedRepository {

    val queries = mutableListOf<AssetFeedQuery>()

    /** The dispatcher of each call, so a test can assert where a fetch ran. */
    val dispatchers = mutableListOf<CoroutineDispatcher>()
    var fallback: Either<String, AssetFeedPage> = Either.Right(AssetFeedPage(emptyList(), false))
    var gate: CompletableDeferred<Unit>? = null

    /** Gates the call with this 1-based order number; other calls answer without waiting. */
    private val callGates = mutableMapOf<Int, CompletableDeferred<Unit>>()

    fun enqueue(page: AssetFeedPage) {
        answers += Either.Right(page)
    }

    fun enqueueError(message: String) {
        answers += Either.Left(message)
    }

    fun gateCall(call: Int, gate: CompletableDeferred<Unit>) {
        callGates[call] = gate
    }

    override suspend fun loadFeed(query: AssetFeedQuery): Either<String, AssetFeedPage> {
        queries += query
        dispatchers += coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
        callGates[queries.size]?.await()
        gate?.await()
        return if (answers.isEmpty()) fallback else answers.removeAt(0)
    }
}
