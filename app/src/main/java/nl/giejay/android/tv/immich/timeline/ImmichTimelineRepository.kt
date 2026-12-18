package nl.giejay.android.tv.immich.timeline

import arrow.core.Either
import nl.giejay.android.tv.immich.api.ApiClient
import nl.giejay.android.tv.immich.api.model.Memory
import nl.giejay.android.tv.immich.api.model.TimeBucketSummary
import nl.giejay.android.tv.immich.api.model.TimelineAsset
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton

@Singleton
class ImmichTimelineRepository @Inject constructor(
    private val apiClientProvider: Provider<ApiClient>,
    private val preferences: AppPreferences,
) : TimelineRepository {

    override suspend fun loadBuckets(
        userId: String?,
        showPartnerPhotos: Boolean,
    ): Either<String, List<TimeBucketSummary>> = withClient {
        it.getTimeBuckets(userId = userId, showPartnerPhotos = showPartnerPhotos)
    }

    override suspend fun loadBucketAssets(
        timeBucket: String,
        userId: String?,
        showPartnerPhotos: Boolean,
    ): Either<String, List<TimelineAsset>> = withClient {
        it.getTimeBucket(timeBucket = timeBucket, userId = userId, showPartnerPhotos = showPartnerPhotos)
    }

    override suspend fun loadMemories(): Either<String, List<Memory>> = withClient {
        it.getMemories()
    }

    private suspend inline fun <T> withClient(block: (ApiClient) -> Either<String, T>): Either<String, T> {
        if (!preferences.isLoggedIn()) return Either.Left(NOT_SIGNED_IN)
        return block(apiClientProvider.get())
    }

    private companion object {
        const val NOT_SIGNED_IN = "Not signed in"
    }
}
