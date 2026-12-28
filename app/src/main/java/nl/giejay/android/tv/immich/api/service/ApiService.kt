package nl.giejay.android.tv.immich.api.service

import nl.giejay.android.tv.immich.api.model.Album
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.MapMarker
import nl.giejay.android.tv.immich.api.model.Memory
import nl.giejay.android.tv.immich.api.model.Partner
import nl.giejay.android.tv.immich.api.model.PeopleResponse
import nl.giejay.android.tv.immich.api.model.PhotoSearchRequest
import nl.giejay.android.tv.immich.api.model.PersonStatistics
import nl.giejay.android.tv.immich.api.model.SearchRequest
import nl.giejay.android.tv.immich.api.model.SearchResponse
import nl.giejay.android.tv.immich.api.model.TimeBucketAssetsResponse
import nl.giejay.android.tv.immich.api.model.TimeBucketSummary
import nl.giejay.android.tv.immich.api.model.UpdateAssetRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.PUT
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query


interface ApiService {
    @POST("search/metadata")
    suspend fun listAssets(@Body searchRequest: SearchRequest): Response<SearchResponse>

    @POST("search/metadata")
    suspend fun searchPhotoMetadata(@Body request: PhotoSearchRequest): Response<SearchResponse>

    @POST("search/smart")
    suspend fun searchPhotoContext(@Body request: PhotoSearchRequest): Response<SearchResponse>

    @POST("search/random")
    suspend fun randomAssets(@Body searchRequest: SearchRequest): Response<List<Asset>>

    @GET("albums")
    suspend fun listAlbums(@Query("assetId") assetId: String? = null): Response<List<Album>>

    @GET("albums/{id}")
    suspend fun getAlbum(@Path("id") id: String): Response<Album>

    @GET("assets/{id}")
    suspend fun getAsset(@Path("id") id: String): Response<Asset>

    @GET("people")
    suspend fun listPeople(@Query("withHidden") withHidden: Boolean? = null): Response<PeopleResponse>

    @GET("people/{id}/statistics")
    suspend fun getPersonStatistics(@Path("id") id: String): Response<PersonStatistics>

    @GET("map/markers")
    suspend fun listMapMarkers(): Response<List<MapMarker>>

    // PATCH is the only variant on Immich v4+; v3 servers answer it 404 (verified
    // against the v3.0.0/v3.4.2 OpenAPI specs), hence the PUT fallback in ApiClient.
    @PATCH("assets/{id}")
    suspend fun updateAsset(@Path("id") id: String, @Body request: UpdateAssetRequest): Response<Asset>

    @PUT("assets/{id}")
    suspend fun updateAssetLegacy(@Path("id") id: String, @Body request: UpdateAssetRequest): Response<Asset>

    @GET("partners")
    suspend fun listPartners(@Query("direction") direction: String = "shared-with"): Response<List<Partner>>

    // VIS-02: default visibility=timeline excludes hidden/archived assets, matching listAssets.
    // userId selects another user's timeline (a partner); omitted means the signed-in user's own.
    @GET("timeline/buckets")
    suspend fun getTimeBuckets(
        @Query("order") order: String = "desc",
        @Query("visibility") visibility: String? = "timeline",
        @Query("withPartners") withPartners: Boolean? = null,
        @Query("userId") userId: String? = null,
        // personId (with no userId) is how Immich's own web UI lists a person's photos; unlike
        // /search it also covers assets that are only reachable through a shared album.
        @Query("personId") personId: String? = null,
        @Query("isFavorite") isFavorite: Boolean? = null
    ): Response<List<TimeBucketSummary>>

    @GET("timeline/bucket")
    suspend fun getTimeBucket(
        @Query("timeBucket") timeBucket: String,
        @Query("order") order: String = "desc",
        @Query("visibility") visibility: String? = "timeline",
        @Query("withPartners") withPartners: Boolean? = null,
        @Query("userId") userId: String? = null,
        @Query("personId") personId: String? = null,
        @Query("isFavorite") isFavorite: Boolean? = null
    ): Response<TimeBucketAssetsResponse>

    @GET("memories")
    suspend fun getMemories(@Query("for") forDate: String): Response<List<Memory>>

    @GET("view/folder/unique-paths")
    suspend fun getUniquePaths(): Response<List<String>>

    @GET("view/folder")
    suspend fun getAssetsForPath(@Query("path") path: String): Response<List<Asset>>
}
