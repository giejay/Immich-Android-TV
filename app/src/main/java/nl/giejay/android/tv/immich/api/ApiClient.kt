package nl.giejay.android.tv.immich.api

import arrow.core.Either
import arrow.core.None
import arrow.core.Option
import arrow.core.getOrElse
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import nl.giejay.android.tv.immich.api.model.Album
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.AssetResponse
import nl.giejay.android.tv.immich.api.model.MapMarker
import nl.giejay.android.tv.immich.api.model.Memory
import nl.giejay.android.tv.immich.api.model.Partner
import nl.giejay.android.tv.immich.api.model.Person
import nl.giejay.android.tv.immich.api.model.PhotoSearchRequest
import nl.giejay.android.tv.immich.api.model.PeopleResponse
import nl.giejay.android.tv.immich.api.model.SearchRequest
import nl.giejay.android.tv.immich.api.model.UpdateAssetRequest
import nl.giejay.android.tv.immich.api.model.SearchResponse
import nl.giejay.android.tv.immich.api.model.TimeBucketSummary
import nl.giejay.android.tv.immich.api.model.TimelineAsset
import nl.giejay.android.tv.immich.api.model.toTimelineAssets
import nl.giejay.android.tv.immich.api.serializer.ApiJson
import nl.giejay.android.tv.immich.api.service.ApiService
import nl.giejay.android.tv.immich.api.util.ApiUtil.executeAPICall
import nl.giejay.android.tv.immich.shared.prefs.API_KEY
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import nl.giejay.android.tv.immich.shared.prefs.DEBUG_MODE
import nl.giejay.android.tv.immich.shared.prefs.DISABLE_SSL_VERIFICATION
import nl.giejay.android.tv.immich.shared.prefs.PreferenceManager
import nl.giejay.android.tv.immich.shared.prefs.RECENT_ASSETS_MONTHS_BACK
import nl.giejay.android.tv.immich.shared.prefs.SHOW_PARTNER_PHOTOS_IN_TIMELINE
import nl.giejay.android.tv.immich.shared.prefs.SIMILAR_ASSETS_PERIOD_DAYS
import nl.giejay.android.tv.immich.shared.prefs.SIMILAR_ASSETS_YEARS_BACK
import nl.giejay.android.tv.immich.shared.util.Utils.pmap
import okhttp3.MediaType.Companion.toMediaType
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

data class ApiClientConfig(
    val hostName: String,
    val apiKey: String,
    val disableSslVerification: Boolean,
    val debugMode: Boolean
) {
    companion object {
        fun fromPrefs(): ApiClientConfig = ApiClientConfig(
            PreferenceManager.hostName,
            PreferenceManager.get(API_KEY),
            PreferenceManager.get(DISABLE_SSL_VERIFICATION),
            PreferenceManager.get(DEBUG_MODE)
        )
    }
}

// Immich rejects /search/metadata and /search/random requests with a size above 1000 (400 Bad Request)
const val MAX_SEARCH_PAGE_SIZE = 1000
private const val MAX_CONCURRENT_SIMILAR_REQUESTS = 4

// internal so app/src/test can call it directly without instantiating ApiClient/Retrofit
internal fun buildListAssetsSearchRequest(
    page: Int,
    pageCount: Int,
    albumIds: List<String>,
    order: String,
    type: String?,
    personIds: List<UUID>,
    endDate: String?,
    fromDate: String?,
    isFavorite: Boolean
): SearchRequest = SearchRequest(
    page = page,
    size = pageCount,
    albumIds = albumIds,
    order = order,
    type = type,
    personIds = personIds,
    takenBefore = endDate,
    takenAfter = fromDate,
    // "timeline" reproduces pre-v3 default for normal browsing; album-scoped search
    // omits it so archived-in-album assets keep showing (VIS-02)
    visibility = if (albumIds.isEmpty()) "timeline" else null,
    isFavorite = resolveIsFavorite(isFavorite)
)

// Immich's /search/metadata and /search/random treat `"isFavorite": false` as "non-favorites only",
// actively excluding favorited assets; omitting the field returns both favorites and non-favorites.
internal fun resolveIsFavorite(favoritesOnly: Boolean): Boolean? {
    return if (favoritesOnly) true else null
}

// internal so app/src/test can call it directly without instantiating ApiClient/Retrofit.
// Server default for withPartners is false/omitted, so only send true when the user opted in -
// issue #157: partner-shared photos never showed up in the Timeline because this was never wired up.
internal fun resolveWithPartners(showPartnerPhotosInTimeline: Boolean): Boolean? {
    return if (showPartnerPhotosInTimeline) true else null
}

// A partner's own timeline (userId set) must never send withPartners: the server would add all of
// the caller's partners to the userId filter. The preference only applies to the own timeline.
internal fun resolveTimelineWithPartners(userId: String?, showPartnerPhotosInTimeline: Boolean): Boolean? {
    return if (userId != null) null else resolveWithPartners(showPartnerPhotosInTimeline)
}

internal fun SearchResponse.toAssetResponse(): AssetResponse =
    AssetResponse(assets.items, assets.nextPage != null)

internal fun List<Asset>.toRandomAssetResponse(): AssetResponse =
    AssetResponse(this, true)

class ApiClient(private val config: ApiClientConfig) {
    companion object ApiClient {
        private var apiClient: nl.giejay.android.tv.immich.api.ApiClient? = null
        fun getClient(config: ApiClientConfig): nl.giejay.android.tv.immich.api.ApiClient {
            if (config != apiClient?.config) {
                apiClient = ApiClient(config)
            }
            return apiClient!!
        }

        // ISO_DATE_TIME on a zone-less LocalDateTime omits the offset entirely (e.g. "2026-07-04T14:30:00"),
        // but Immich v3's takenBefore/takenAfter schema requires a mandatory trailing Z/offset
        // (^...T...(?:Z|[+-]HH:mm)$) - v2 tolerated the offset-less form, v3's stricter validation
        // rejects it with a 400. Attach the device's zone before formatting so the offset is always present.
        val dateTimeFormatter: DateTimeFormatter = DateTimeFormatter.ISO_OFFSET_DATE_TIME
    }

    private val retrofit = Retrofit.Builder()
        .client(ApiClientFactory.getClient(config.disableSslVerification, config.apiKey, config.debugMode))
        .addConverterFactory(ApiJson.asConverterFactory("application/json".toMediaType()))
        .baseUrl("${config.hostName}/api/")
        .build()

    private val service: ApiService = retrofit.create(ApiService::class.java)


    suspend fun searchPhotos(request: PhotoSearchRequest): Either<String, SearchResponse> =
        executeAPICall(200) {
            if (request.query == null) service.searchPhotoMetadata(request)
            else service.searchPhotoContext(request)
        }

    private suspend fun search(searchRequest: SearchRequest): Either<String, SearchResponse> {
        return executeAPICall(200) { service.listAssets(searchRequest) }
    }

    suspend fun listAlbums(assetId: Option<String> = None): Either<String, List<Album>> {
        return executeAPICall(200) { service.listAlbums(assetId.getOrNull()) }
    }

    suspend fun getAlbum(albumId: String): Either<String, Album> {
        return executeAPICall(200) { service.getAlbum(albumId) }
    }

    suspend fun listPeople(): Either<String, List<Person>> {
        return executeAPICall(200) { service.listPeople() }.map { response -> response.people.filter { !it.name.isNullOrBlank() } }
    }

    suspend fun listMapMarkers(): Either<String, List<MapMarker>> =
        executeAPICall(200) { service.listMapMarkers() }

    suspend fun listPeopleResponse(withHidden: Boolean? = null): Either<String, PeopleResponse> {
        return executeAPICall(200) { service.listPeople(withHidden) }
    }

    /** Total assets a person appears in; used for the "1,204 photos" caption in People. */
    suspend fun getPersonPhotoCount(personId: String): Either<String, Int> {
        return executeAPICall(200) { service.getPersonStatistics(personId) }.map { it.count }
    }

    /** Users who share their library with the signed-in user, sorted by name. */
    suspend fun listPartners(): Either<String, List<Partner>> {
        return executeAPICall(200) { service.listPartners() }.map { partners -> partners.sortedBy { it.name.lowercase() } }
    }

    suspend fun listAssetsFromAlbum(albumIds: List<String>,
                                    contentType: ContentType = ContentType.ALL,
                                    pageCount: Int = 100,
                                    isFavorite: Boolean = false): Either<String, AssetResponse> {
        val results = albumIds.pmap { albumId ->
            val album = executeAPICall(200) { service.getAlbum(albumId) }
                .getOrElse { return@pmap Either.Left(it) }

            val total = album.assetCount
            val size = pageCount.coerceAtMost(MAX_SEARCH_PAGE_SIZE)
            val numPages = (total + size - 1) / size
            val pages = (1..numPages).toList()

            val assetsResults = pages.pmap { page ->
                search(SearchRequest(
                    page = page,
                    size = size,
                    albumIds = listOf(albumId),
                    type = if (contentType == ContentType.ALL) null else contentType.toString(),
                    isFavorite = resolveIsFavorite(isFavorite)
                ))
            }

            val albumAssets = mutableListOf<Asset>()
            for (res in assetsResults) {
                val resp = res.getOrElse { return@pmap Either.Left(it) }
                albumAssets.addAll(resp.assets.items)
            }
            Either.Right(albumAssets.toList())
        }

        val allAssets = mutableListOf<Asset>()
        for (res in results) {
            val assets = res.getOrElse { return Either.Left(it) }
            allAssets.addAll(assets)
        }
        return Either.Right(AssetResponse(allAssets.filter(excludeByTag()), false))
    }

    suspend fun recentAssets(
        page: Int,
        pageCount: Int,
        contentType: ContentType,
        isFavorite: Boolean = false,
        monthsBack: Int = PreferenceManager.get(RECENT_ASSETS_MONTHS_BACK),
    ): Either<String, AssetResponse> {
        val now = LocalDateTime.now()
        return listAssets(page, pageCount, true, "desc", isFavorite = isFavorite,
            contentType = contentType, fromDate = now.minusMonths(monthsBack.toLong()), endDate = now)
            .map { it.copy(assets = it.assets.shuffled()) }
    }

    suspend fun similarAssets(
        page: Int,
        pageCount: Int,
        contentType: ContentType,
        isFavorite: Boolean = false,
        yearsBack: Int = PreferenceManager.get(SIMILAR_ASSETS_YEARS_BACK),
        periodDays: Int = PreferenceManager.get(SIMILAR_ASSETS_PERIOD_DAYS),
    ): Either<String, AssetResponse> {
        if (yearsBack <= 0) {
            return Either.Right(AssetResponse(emptyList(), false))
        }
        // Anchor on whole calendar days so odd period lengths (especially 1 day, where 1 / 2 == 0
        // previously produced a zero-second window) cover the full requested number of days
        // regardless of what time of day the screensaver runs.
        val todayStart = LocalDateTime.now().toLocalDate().atStartOfDay()
        val safePeriodDays = periodDays.coerceAtLeast(1)
        val daysBefore = (safePeriodDays / 2).toLong()
        val daysAfter = safePeriodDays - daysBefore
        val semaphore = Semaphore(MAX_CONCURRENT_SIMILAR_REQUESTS)
        val resultPerYear: List<Either<String, AssetResponse>> = coroutineScope {
            (0 until yearsBack).map { yearOffset ->
                async {
                    semaphore.withPermit {
                        listAssets(
                            page = page,
                            pageCount = pageCount,
                            random = true,
                            order = "desc",
                            fromDate = todayStart.minusDays(daysBefore).minusYears(yearOffset.toLong()),
                            endDate = todayStart.plusDays(daysAfter).minusYears(yearOffset.toLong()),
                            contentType = contentType,
                            isFavorite = isFavorite,
                        )
                    }
                }
            }.awaitAll()
        }
        // A year that failed is left out; only when every year failed is that an error.
        return if (resultPerYear.all { it.isLeft() }) {
            resultPerYear.first()
        } else {
            val responses = resultPerYear.mapNotNull { it.getOrNull() }
            Either.Right(
                AssetResponse(
                    responses.flatMap { it.assets }.shuffled(),
                    responses.any { it.canLoadMore },
                ),
            )
        }
    }

    suspend fun listAssets(page: Int,
                           pageCount: Int,
                           random: Boolean = false,
                           order: String = "desc",
                           personIds: List<UUID> = emptyList(),
                           fromDate: LocalDateTime? = null,
                           endDate: LocalDateTime? = null,
                           contentType: ContentType,
                           albumIds: List<String> = emptyList(),
                           isFavorite: Boolean = false): Either<String, AssetResponse> {
        val searchRequest = buildListAssetsSearchRequest(
            page = page,
            pageCount = pageCount,
            albumIds = albumIds,
            order = order,
            type = if (contentType == ContentType.ALL) null else contentType.toString(),
            personIds = personIds,
            endDate = endDate?.atZone(ZoneId.systemDefault())?.format(dateTimeFormatter),
            fromDate = fromDate?.atZone(ZoneId.systemDefault())?.format(dateTimeFormatter),
            isFavorite = isFavorite
        )
        val assetsResult = if (random) {
            // RandomSearchDto (POST /search/random) has no `page`/`order` properties at all -
            // MetadataSearchDto is the only search DTO that supports pagination/ordering. Immich v3's
            // stricter request validation rejects unknown properties with a 400, so they must be
            // stripped here rather than sent as on the metadata-search path below.
            executeAPICall(200) { service.randomAssets(searchRequest.copy(page = null, order = null)) }
                .map { it.toRandomAssetResponse() }
        } else {
            search(searchRequest).map { it.toAssetResponse() }
        }
        return assetsResult
    }

    private fun excludeByTag() = { asset: Asset ->
        asset.tags?.none { t -> t.name == "exclude_immich_tv" } ?: true
    }

    /** Folder paths exactly as the server reports them; folding them into a tree is the caller's job. */
    suspend fun listFolderPaths(): Either<String, List<String>> {
        return executeAPICall(200) {
            service.getUniquePaths()
        }
    }

    suspend fun listAssetsForFolder(folder: String): Either<String, List<Asset>> {
        return executeAPICall(200) {
            service.getAssetsForPath(folder)
        }.map { it.filter(excludeByTag()) }
    }

    suspend fun getAsset(id: String): Either<String, Asset> {
        return executeAPICall(200) { service.getAsset(id) }
    }

    suspend fun updateFavorite(id: String, isFavorite: Boolean): Either<String, Asset> {
        return executeAPICall(200) {
            service.updateAsset(id, UpdateAssetRequest(isFavorite))
        }
    }

    /** @param userId another user's (partner's) timeline; null for the signed-in user's own. */
    suspend fun getTimeBuckets(
        userId: String? = null,
        showPartnerPhotos: Boolean = if (PreferenceManager.isInitialized()) {
            PreferenceManager.get(SHOW_PARTNER_PHOTOS_IN_TIMELINE)
        } else {
            SHOW_PARTNER_PHOTOS_IN_TIMELINE.defaultValue
        },
    ): Either<String, List<TimeBucketSummary>> =
        executeAPICall(200) {
            service.getTimeBuckets(
                withPartners = resolveTimelineWithPartners(userId, showPartnerPhotos),
                userId = userId
            )
        }

    /**
     * Fetches all assets for a month bucket.
     *
     * V1 gap: [excludeByTag] / EXCLUDE_ASSETS_IN_ALBUM cannot apply here — bucket responses
     * omit tags and album membership. Filtering those requires a follow-up ID set cross-check.
     */
    suspend fun getTimeBucket(
        timeBucket: String,
        userId: String? = null,
        showPartnerPhotos: Boolean = if (PreferenceManager.isInitialized()) {
            PreferenceManager.get(SHOW_PARTNER_PHOTOS_IN_TIMELINE)
        } else {
            SHOW_PARTNER_PHOTOS_IN_TIMELINE.defaultValue
        },
    ): Either<String, List<TimelineAsset>> =
        executeAPICall(200) {
            service.getTimeBucket(
                timeBucket,
                withPartners = resolveTimelineWithPartners(userId, showPartnerPhotos),
                userId = userId
            )
        }.map { it.toTimelineAssets() }

    /**
     * Month buckets holding a person's photos, newest or oldest first. Unlike [listAssets] this
     * also reaches photos the signed-in user can only see through a shared album, which is the
     * only access a shared person gives a dedicated TV account.
     */
    suspend fun getPersonTimelineBuckets(
        personId: UUID,
        order: String,
        favoritesOnly: Boolean,
    ): Either<String, List<TimeBucketSummary>> =
        executeAPICall(200) {
            service.getTimeBuckets(
                order = order,
                personId = personId.toString(),
                isFavorite = favoritesOnly.takeIf { it },
            )
        }

    /** Assets of one [getPersonTimelineBuckets] bucket; thin rows, see [TimelineAsset]. */
    suspend fun getPersonTimelineBucket(
        personId: UUID,
        timeBucket: String,
        order: String,
        favoritesOnly: Boolean,
    ): Either<String, List<TimelineAsset>> =
        executeAPICall(200) {
            service.getTimeBucket(
                timeBucket = timeBucket,
                order = order,
                personId = personId.toString(),
                isFavorite = favoritesOnly.takeIf { it },
            )
        }.map { it.toTimelineAssets() }

    /**
     * Months an album has items in. Album requests leave out `visibility`, so archived items count
     * too, like they do in [listAssets] and [Album.assetCount].
     */
    suspend fun getAlbumTimelineBuckets(
        albumId: String,
        favoritesOnly: Boolean,
    ): Either<String, List<TimeBucketSummary>> =
        executeAPICall(200) {
            service.getTimeBuckets(
                visibility = null,
                albumId = albumId,
                isFavorite = resolveIsFavorite(favoritesOnly),
            )
        }

    /** Items of one [getAlbumTimelineBuckets] month; thin rows, see [TimelineAsset]. */
    suspend fun getAlbumTimelineBucket(
        albumId: String,
        timeBucket: String,
        favoritesOnly: Boolean,
    ): Either<String, List<TimelineAsset>> =
        executeAPICall(200) {
            service.getTimeBucket(
                timeBucket = timeBucket,
                visibility = null,
                albumId = albumId,
                isFavorite = resolveIsFavorite(favoritesOnly),
            )
        }.map { it.toTimelineAssets() }

    /** "On this day" style memories for the current moment (server filters by day-of-year). */
    suspend fun getMemories(): Either<String, List<Memory>> {
        val date = LocalDate.now().toString()
        return executeAPICall(200) { service.getMemories(date) }.fold(
            { error ->
                if (error.contains("(400)")) {
                    val isoDate = OffsetDateTime.now().format(dateTimeFormatter)
                    executeAPICall(200) { service.getMemories(isoDate) }
                } else {
                    Either.Left(error)
                }
            },
            { Either.Right(it) }
        )
    }
}
