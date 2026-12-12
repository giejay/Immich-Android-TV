package nl.giejay.android.tv.immich.people

import arrow.core.Either
import arrow.core.flatMap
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

    /**
     * `/search` only covers photos the user owns or a partner shares. When it finds nothing at all,
     * the person may have been shared with a dedicated account that only reaches the photos through
     * a shared album, so the timeline (which does cover those) is asked instead. The decision uses
     * the raw server answer, never the tag-filtered one, so an owner's excluded photos stay hidden.
     */
    override suspend fun loadPersonAssets(
        personId: UUID,
        page: Int,
        pageCount: Int,
        order: PhotosOrder,
        contentType: ContentType,
        favoritesOnly: Boolean,
    ): Either<String, PersonAssetPage> = withClient { client ->
        searchPersonAssets(client, personId, page, pageCount, order, contentType, favoritesOnly).flatMap { searched ->
            if (searched.assets.isEmpty()) {
                PersonTimelineLoader(client).load(personId, page, pageCount, order, contentType, favoritesOnly)
            } else {
                Either.Right(
                    PersonAssetPage(
                        assets = searched.assets.filterVisible(contentType),
                        hasMore = searched.hasMore,
                    ),
                )
            }
        }
    }

    private suspend fun searchPersonAssets(
        client: ApiClient,
        personId: UUID,
        page: Int,
        pageCount: Int,
        order: PhotosOrder,
        contentType: ContentType,
        favoritesOnly: Boolean,
    ): Either<String, PersonSearchResult> =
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
                // The random endpoint never reports a next page, so the page size is the only
                // signal that another random batch may exist.
                PersonSearchResult(response.assets, hasMore = response.assets.size >= pageCount)
            }
        } else {
            client.listAssets(
                page = page,
                pageCount = pageCount,
                order = if (order == PhotosOrder.NEWEST_OLDEST) "desc" else "asc",
                contentType = contentType,
                personIds = listOf(personId),
                isFavorite = favoritesOnly,
            ).map { response -> PersonSearchResult(response.assets, hasMore = response.canLoadMore) }
        }

    private suspend inline fun <T> withClient(block: (ApiClient) -> Either<String, T>): Either<String, T> {
        if (!preferences.isLoggedIn()) return Either.Left("Not signed in")
        return block(apiClientProvider.get())
    }
}

private data class PersonSearchResult(val assets: List<Asset>, val hasMore: Boolean)

private fun List<Asset>.filterVisible(contentType: ContentType): List<Asset> =
    filter { contentType == ContentType.ALL || it.type.equals(contentType.name, ignoreCase = true) }
        .filter { asset -> asset.tags?.none { it.name == EXCLUDED_TAG_NAME } ?: true }
