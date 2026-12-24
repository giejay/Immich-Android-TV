package nl.giejay.android.tv.immich.home

import arrow.core.Either
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import nl.giejay.android.tv.immich.api.ApiClient
import nl.giejay.android.tv.immich.api.model.Album
import nl.giejay.android.tv.immich.api.model.AssetResponse
import nl.giejay.android.tv.immich.api.model.Memory
import nl.giejay.android.tv.immich.api.model.Person
import nl.giejay.android.tv.immich.folders.leafFolderPaths
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import nl.giejay.android.tv.immich.shared.prefs.RECENT_ASSETS_MONTHS_BACK
import nl.giejay.android.tv.immich.shared.prefs.SIMILAR_ASSETS_PERIOD_DAYS
import nl.giejay.android.tv.immich.shared.prefs.SIMILAR_ASSETS_YEARS_BACK
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton

private const val RECENT_HOME_LIMIT = 20
private const val FOLDER_PREVIEW_LIMIT = 3
private const val SEASONAL_HOME_MAX_YEARS = 4

private class HomeRequests(
    val memories: Deferred<Either<String, List<Memory>>>?,
    val albums: Deferred<Either<String, List<Album>>>?,
    val people: Deferred<Either<String, List<Person>>>?,
    val recent: Deferred<Either<String, AssetResponse>>,
    val random: Deferred<Either<String, AssetResponse>>?,
    val seasonal: Deferred<Either<String, AssetResponse>>?,
    val folders: Deferred<Either<String, List<String>>>?,
)

@Singleton
class ImmichHomeRepository @Inject constructor(
    private val apiClientProvider: Provider<ApiClient>,
    private val preferences: AppPreferences,
) : HomeRepository {

    override fun loadHomeSnapshot(visibleSections: Set<HomeSection>): Flow<Either<String, HomeSnapshot>> = flow {
        if (!preferences.isLoggedIn()) {
            emit(Either.Left("Not signed in"))
            return@flow
        }
        val client = apiClientProvider.get()
        coroutineScope {
            val requests = startHomeRequests(client, visibleSections)
            val memories = requests.memories?.await()
            val albums = requests.albums?.await()
            val people = requests.people?.await()
            val recent = requests.recent.await()
            val random = requests.random?.await()

            val coreResults = listOfNotNull(memories, albums, people, recent)
            val firstError = coreResults.firstNotNullOfOrNull { it.leftOrNull() }
            if (coreResults.all { it.isLeft() } && firstError != null) {
                requests.seasonal?.cancel()
                requests.folders?.cancel()
                emit(Either.Left(firstError))
                return@coroutineScope
            }

            val coreSnapshot = withContext(Dispatchers.Default) {
                buildCoreSnapshot(memories, albums, people, recent, random)
            }
            emit(Either.Right(coreSnapshot))

            if (requests.seasonal != null || requests.folders != null) {
                val seasonal = requests.seasonal?.await()
                val folders = requests.folders?.await()
                val enriched = withContext(Dispatchers.Default) {
                    enrichSnapshot(coreSnapshot, seasonal, folders)
                }
                emit(Either.Right(enriched))
            }
        }
    }

    /** Starts all requests at once; the ones for sections that are not shown are null. */
    private fun CoroutineScope.startHomeRequests(
        client: ApiClient,
        visibleSections: Set<HomeSection>,
    ): HomeRequests {
        val recentMonthsBack = preferences.get(RECENT_ASSETS_MONTHS_BACK)
        val seasonalYears = preferences.get(SIMILAR_ASSETS_YEARS_BACK).coerceIn(1, SEASONAL_HOME_MAX_YEARS)
        val seasonalPeriodDays = preferences.get(SIMILAR_ASSETS_PERIOD_DAYS)
        return HomeRequests(
            memories = asyncIf(HomeSection.MEMORIES in visibleSections) { client.getMemories() },
            albums = asyncIf(HomeSection.ALBUMS in visibleSections) { client.listAlbums() },
            people = asyncIf(HomeSection.PEOPLE in visibleSections) { client.listPeople() },
            // Recent feeds both the Recent tile and the shared fallback backdrop pool.
            recent = async {
                client.recentAssets(
                    page = 1,
                    pageCount = RECENT_HOME_LIMIT,
                    contentType = ContentType.ALL,
                    monthsBack = recentMonthsBack,
                )
            },
            random = asyncIf(HomeSection.RANDOM in visibleSections) {
                client.listAssets(page = 1, pageCount = 1, random = true, contentType = ContentType.IMAGE)
            },
            seasonal = asyncIf(HomeSection.SEASONAL in visibleSections) {
                client.similarAssets(
                    page = 1,
                    pageCount = 1,
                    contentType = ContentType.IMAGE,
                    yearsBack = seasonalYears,
                    periodDays = seasonalPeriodDays,
                )
            },
            folders = asyncIf(HomeSection.FOLDERS in visibleSections) { client.listFolderPaths() },
        )
    }

    private fun buildCoreSnapshot(
        memories: Either<String, List<Memory>>?,
        albums: Either<String, List<Album>>?,
        people: Either<String, List<Person>>?,
        recent: Either<String, AssetResponse>,
        random: Either<String, AssetResponse>?,
    ): HomeSnapshot = HomeSnapshot(
        memories = memories?.getOrNull().orEmpty(),
        albums = albums?.getOrNull().orEmpty().sortedByDescending { it.updatedAt },
        people = people?.getOrNull().orEmpty(),
        recentAssets = recent.getOrNull()?.assets.orEmpty(),
        randomAssets = random?.getOrNull()?.assets.orEmpty(),
    )

    private fun enrichSnapshot(
        coreSnapshot: HomeSnapshot,
        seasonal: Either<String, AssetResponse>?,
        folders: Either<String, List<String>>?,
    ): HomeSnapshot = coreSnapshot.copy(
        seasonalAssets = seasonal?.getOrNull()?.assets.orEmpty(),
        folderPaths = folders?.getOrNull()
            ?.let(::leafFolderPaths)
            ?.take(FOLDER_PREVIEW_LIMIT)
            .orEmpty(),
    )
}

private fun <T> CoroutineScope.asyncIf(condition: Boolean, block: suspend () -> T): Deferred<T>? =
    if (condition) async { block() } else null
