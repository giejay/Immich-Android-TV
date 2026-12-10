package nl.giejay.android.tv.immich.people

import arrow.core.Either
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import nl.giejay.android.tv.immich.api.ApiClient
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.Person
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import nl.giejay.android.tv.immich.shared.prefs.PhotosOrder
import java.util.UUID
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton

private const val EXCLUDED_TAG_NAME = "exclude_immich_tv"
private const val STATISTICS_CONCURRENCY = 8
private const val MAX_PEOPLE_WITH_STATISTICS = 120

@Singleton
class ImmichPeopleRepository @Inject constructor(
    private val apiClientProvider: Provider<ApiClient>,
    private val preferences: AppPreferences,
) : PeopleRepository {

    override suspend fun loadPeople(withHidden: Boolean): Either<String, PeoplePage> {
        if (!preferences.isLoggedIn()) return Either.Left("Not signed in")
        val client = apiClientProvider.get()
        return when (val response = client.listPeopleResponse(withHidden = if (withHidden) true else null)) {
            is Either.Left -> Either.Left(response.value)
            is Either.Right -> Either.Right(
                PeoplePage(
                    people = response.value.people,
                    hiddenCount = response.value.hidden,
                    photoCounts = loadPhotoCounts(client, response.value.people),
                ),
            )
        }
    }

    /**
     * Per-person statistics are separate calls, so they are fetched in small parallel batches and
     * capped: a missing count is a missing caption, never a failed People screen.
     */
    private suspend fun loadPhotoCounts(client: ApiClient, people: List<Person>): Map<UUID, Int> =
        coroutineScope {
            people.filter { !it.name.isNullOrBlank() }
                .take(MAX_PEOPLE_WITH_STATISTICS)
                .chunked(STATISTICS_CONCURRENCY)
                .flatMap { chunk ->
                    chunk.map { person ->
                        async { person.id to client.getPersonPhotoCount(person.id.toString()).getOrNull() }
                    }.awaitAll()
                }
                .mapNotNull { (id, count) -> count?.let { id to it } }
                .toMap()
        }

    override suspend fun loadPersonAssets(
        personId: UUID,
        page: Int,
        pageCount: Int,
        order: PhotosOrder,
        contentType: ContentType,
        favoritesOnly: Boolean,
    ): Either<String, PersonAssetPage> = withClient { client ->
        if (order == PhotosOrder.RANDOM) {
            client.listAssets(
                page = 1,
                pageCount = pageCount,
                random = true,
                order = "desc",
                contentType = contentType,
                personIds = listOf(personId),
                isFavorite = favoritesOnly,
            ).map { response ->
                PersonAssetPage(
                    assets = response.assets.filterVisible(contentType),
                    // The random endpoint never reports a next page, so the page size is the only
                    // signal that another random batch may exist.
                    hasMore = response.assets.size >= pageCount,
                )
            }
        } else {
            client.listAssets(
                page = page,
                pageCount = pageCount,
                order = if (order == PhotosOrder.NEWEST_OLDEST) "desc" else "asc",
                contentType = contentType,
                personIds = listOf(personId),
                isFavorite = favoritesOnly,
            ).map { response ->
                PersonAssetPage(
                    assets = response.assets.filterVisible(contentType),
                    hasMore = response.canLoadMore,
                )
            }
        }
    }

    private suspend inline fun <T> withClient(block: (ApiClient) -> Either<String, T>): Either<String, T> {
        if (!preferences.isLoggedIn()) return Either.Left("Not signed in")
        return block(apiClientProvider.get())
    }
}

private fun List<Asset>.filterVisible(contentType: ContentType): List<Asset> =
    filter { contentType == ContentType.ALL || it.type.equals(contentType.name, ignoreCase = true) }
        .filter { asset -> asset.tags?.none { it.name == EXCLUDED_TAG_NAME } ?: true }
