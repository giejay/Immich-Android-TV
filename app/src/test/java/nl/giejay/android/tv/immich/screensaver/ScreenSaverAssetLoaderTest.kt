package nl.giejay.android.tv.immich.screensaver

import android.content.Context
import android.content.SharedPreferences
import arrow.core.Either
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import nl.giejay.android.tv.immich.ImmichApplication
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.api.ApiClient
import nl.giejay.android.tv.immich.api.MAX_SEARCH_PAGE_SIZE
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.AssetResponse
import nl.giejay.android.tv.immich.api.model.Tag
import nl.giejay.android.tv.immich.shared.prefs.API_KEY
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import nl.giejay.android.tv.immich.shared.prefs.EXCLUDE_ASSETS_IN_ALBUM
import nl.giejay.android.tv.immich.shared.prefs.HOST_NAME
import nl.giejay.android.tv.immich.shared.prefs.PreferenceManager
import nl.giejay.android.tv.immich.shared.prefs.Pref
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_ALBUMS
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_PEOPLE
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_SHOW_FAVORITES_ONLY
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_TYPE
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_MERGE_PORTRAIT_PHOTOS
import java.util.UUID
import nl.giejay.android.tv.immich.slider.FavoriteService
import nl.giejay.mediaslider.config.MediaSliderConfiguration
import nl.giejay.mediaslider.plugin.MediaRemoteControlsKeyEventPlugin
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.mockConstruction
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.isNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class ScreenSaverAssetLoaderTest {
    private val mainDispatcher = UnconfinedTestDispatcher()
    private val preferenceValues = mutableMapOf<String, Any?>()

    private lateinit var appContext: Context
    private lateinit var sharedPreferences: SharedPreferences

    @Before
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)

        appContext = mock()
        whenever(appContext.getString(any())).thenAnswer { "res-${it.getArgument<Int>(0)}" }
        ImmichApplication.appContext = appContext

        sharedPreferences = mock()
        whenever(sharedPreferences.getString(any(), anyOrNull())).thenAnswer {
            preferenceValues[it.getArgument<String>(0)] as? String ?: it.getArgument(1)
        }
        whenever(sharedPreferences.getBoolean(any(), any())).thenAnswer {
            preferenceValues[it.getArgument<String>(0)] as? Boolean ?: it.getArgument(1)
        }
        whenever(sharedPreferences.getInt(any(), any())).thenAnswer {
            preferenceValues[it.getArgument<String>(0)] as? Int ?: it.getArgument(1)
        }
        whenever(sharedPreferences.getStringSet(any(), anyOrNull())).thenAnswer {
            @Suppress("UNCHECKED_CAST")
            (preferenceValues[it.getArgument<String>(0)] as? Set<String> ?: it.getArgument(1)) as Set<String>?
        }
        whenever(sharedPreferences.contains(any())).thenAnswer {
            preferenceValues.containsKey(it.getArgument<String>(0))
        }
        whenever(sharedPreferences.all).thenAnswer {
            preferenceValues.filterValues { it != null }
        }

        val sharedPreferenceField = PreferenceManager.javaClass.getDeclaredField("sharedPreference")
        sharedPreferenceField.isAccessible = true
        sharedPreferenceField.set(PreferenceManager, sharedPreferences)

        @Suppress("UNCHECKED_CAST")
        val liveContext = PreferenceManager.javaClass.getDeclaredField("liveContext").apply {
            isAccessible = true
        }.get(PreferenceManager) as MutableMap<String, Any?>
        liveContext.clear()
        preferenceValues.clear()
    }

    @After
    fun tearDown() {
        @Suppress("UNCHECKED_CAST")
        val liveContext = PreferenceManager.javaClass.getDeclaredField("liveContext").apply {
            isAccessible = true
        }.get(PreferenceManager) as MutableMap<String, Any?>
        liveContext.clear()
        preferenceValues.clear()
        ImmichApplication.appContext = null
        Dispatchers.resetMain()
    }

    @Test
    fun `start falls back to full album fetch when random album search returns no assets`() = runLoaderTest(
        type = ScreenSaverType.ALBUMS,
        albums = setOf("shared-album"),
        setupMocks = { apiClient ->
            whenever(
                apiClient.listAssets(
                    page = any(),
                    pageCount = any(),
                    random = eq(true),
                    order = any(),
                    personIds = any(),
                    fromDate = anyOrNull(),
                    endDate = anyOrNull(),
                    contentType = eq(ContentType.IMAGE),
                    albumIds = eq(listOf("shared-album")),
                    isFavorite = eq(false)
                )
            ).thenReturn(Either.Right(AssetResponse(emptyList(), true)))

            whenever(
                apiClient.listAssetsFromAlbum(
                    albumIds = eq(listOf("shared-album")),
                    contentType = eq(ContentType.IMAGE),
                    pageCount = eq(1000),
                    isFavorite = eq(false)
                )
            ).thenReturn(Either.Right(AssetResponse(listOf(asset("shared-asset")), false)))
        }
    ) { actual, apiClient ->
        verify(apiClient, times(1)).listAssets(
            eq(1),
            eq(50),
            eq(true),
            any(),
            any(),
            isNull(),
            isNull(),
            eq(ContentType.IMAGE),
            eq(listOf("shared-album")),
            eq(false)
        )
        verify(apiClient, times(1)).listAssetsFromAlbum(
            eq(listOf("shared-album")),
            eq(ContentType.IMAGE),
            eq(1000),
            isFavorite = eq(false)
        )
        assertThat(actual.items.single().ids()).containsExactly("shared-asset")
    }

    @Test
    fun `loads random assets when type is RANDOM`() = runLoaderTest(
        type = ScreenSaverType.RANDOM,
        setupMocks = { apiClient ->
            whenever(
                apiClient.listAssets(
                    page = any(),
                    pageCount = any(),
                    random = any(),
                    order = any(),
                    personIds = any(),
                    fromDate = anyOrNull(),
                    endDate = anyOrNull(),
                    contentType = any(),
                    albumIds = any(),
                    isFavorite = any()
                )
            ).thenReturn(Either.Right(AssetResponse(listOf(asset("random-asset")), true)))
        }
    ) { actual, _ ->
        assertThat(actual.items.single().ids()).containsExactly("random-asset")
    }

    @Test
    fun `loads recent assets when type is RECENT`() = runLoaderTest(
        type = ScreenSaverType.RECENT,
        setupMocks = { apiClient ->
            whenever(
                apiClient.recentAssets(
                    page = any(),
                    pageCount = any(),
                    contentType = any(),
                    isFavorite = any(),
                    monthsBack = any(),
                )
            ).thenReturn(Either.Right(AssetResponse(listOf(asset("recent-asset")), true)))
        }
    ) { actual, _ ->
        assertThat(actual.items.single().ids()).containsExactly("recent-asset")
    }

    @Test
    fun `loads similar assets when type is SIMILAR_TIME_PERIOD`() = runLoaderTest(
        type = ScreenSaverType.SIMILAR_TIME_PERIOD,
        setupMocks = { apiClient ->
            whenever(
                apiClient.similarAssets(
                    page = any(),
                    pageCount = any(),
                    contentType = any(),
                    isFavorite = any(),
                    yearsBack = any(),
                    periodDays = any(),
                )
            ).thenReturn(Either.Right(AssetResponse(listOf(asset("similar-asset")), true)))
        }
    ) { actual, _ ->
        assertThat(actual.items.single().ids()).containsExactly("similar-asset")
    }

    @Test
    fun `filters out assets from excluded albums`() = runLoaderTest(
        type = ScreenSaverType.RANDOM,
        excludedAlbums = setOf("excluded-album"),
        setupMocks = { apiClient ->
            whenever(
                apiClient.listAssetsFromAlbum(
                    albumIds = eq(listOf("excluded-album")),
                    contentType = any(),
                    pageCount = any(),
                    isFavorite = any()
                )
            ).thenReturn(Either.Right(AssetResponse(listOf(asset("excluded-asset")), false)))

            whenever(
                apiClient.listAssets(
                    page = any(),
                    pageCount = any(),
                    random = any(),
                    order = any(),
                    personIds = any(),
                    fromDate = anyOrNull(),
                    endDate = anyOrNull(),
                    contentType = any(),
                    albumIds = any(),
                    isFavorite = any()
                )
            ).thenReturn(Either.Right(AssetResponse(listOf(asset("random-asset"), asset("excluded-asset")), true)))
        }
    ) { actual, apiClient ->
        // Immich rejects search page sizes above 1000; a larger value silently disabled album exclusion
        val pageCountCaptor = argumentCaptor<Int>()
        verify(apiClient).listAssetsFromAlbum(eq(listOf("excluded-album")), any(), pageCountCaptor.capture(), any())
        assertThat(pageCountCaptor.firstValue).isAtMost(MAX_SEARCH_PAGE_SIZE)
        assertThat(actual.items.single().ids()).containsExactly("random-asset")
    }

    @Test
    fun `filters out assets with exclude tag`() = runLoaderTest(
        type = ScreenSaverType.RANDOM,
        setupMocks = { apiClient ->
            val taggedAsset = asset("tagged-asset").copy(tags = listOf(Tag(null, java.util.Date(), "exclude_immich_tv", "")))
            whenever(
                apiClient.listAssets(
                    page = any(),
                    pageCount = any(),
                    random = any(),
                    order = any(),
                    personIds = any(),
                    fromDate = anyOrNull(),
                    endDate = anyOrNull(),
                    contentType = any(),
                    albumIds = any(),
                    isFavorite = any()
                )
            ).thenReturn(Either.Right(AssetResponse(listOf(asset("normal-asset"), taggedAsset), true)))
        }
    ) { actual, _ ->
        assertThat(actual.items.single().ids()).containsExactly("normal-asset")
    }

    @Test
    fun `start queries only initial chunk when hundreds of albums are selected`() = runLoaderTest(
        type = ScreenSaverType.ALBUMS,
        albums = (1..200).map { "album-$it" }.toSet(),
        setupMocks = { apiClient ->
            whenever(
                apiClient.listAssets(
                    page = any(),
                    pageCount = any(),
                    random = eq(true),
                    order = any(),
                    personIds = any(),
                    fromDate = anyOrNull(),
                    endDate = anyOrNull(),
                    contentType = eq(ContentType.IMAGE),
                    albumIds = any(),
                    isFavorite = eq(false),
                )
            ).thenAnswer { invocation ->
                val pageCount = invocation.getArgument<Int>(1)
                val albumIds = invocation.getArgument<List<String>>(8)
                assertThat(pageCount).isGreaterThan(0)
                Either.Right(AssetResponse(listOf(asset("${albumIds.single()}-photo")), true))
            }
        },
    ) { actual, apiClient ->
        verify(apiClient, times(ScreensaverAlbumAssetSource.DEFAULT_PARALLEL_ALBUMS)).listAssets(
            eq(1),
            eq(10),
            eq(true),
            any(),
            any(),
            isNull(),
            isNull(),
            eq(ContentType.IMAGE),
            any(),
            eq(false),
        )
        verify(apiClient, never()).listAssetsFromAlbum(any(), any(), any(), any())
        assertThat(actual.items).hasSize(ScreensaverAlbumAssetSource.DEFAULT_PARALLEL_ALBUMS)
        assertThat(actual.loadMore).isNotNull()
    }

    @Test
    fun `albums keep taking turns when portrait photos are merged`() = runLoaderTest(
        type = ScreenSaverType.ALBUMS,
        albums = (1..5).map { "album-$it" }.toSet(),
        setupMocks = { apiClient ->
            whenever(
                apiClient.listAssets(
                    page = any(),
                    pageCount = any(),
                    random = eq(true),
                    order = any(),
                    personIds = any(),
                    fromDate = anyOrNull(),
                    endDate = anyOrNull(),
                    contentType = any(),
                    albumIds = any(),
                    isFavorite = any(),
                )
            ).thenAnswer { invocation ->
                val album = invocation.getArgument<List<String>>(8).single()
                Either.Right(AssetResponse((1..10).map { asset("$album/$it") }, true))
            }
        },
    ) { actual, _ ->
        assertThat(PreferenceManager.get(SLIDER_MERGE_PORTRAIT_PHOTOS)).isTrue()
        val albumsPerRound = actual.items.map { it.ids().single().substringBefore("/") }.chunked(5)
        assertThat(albumsPerRound).hasSize(10)
        albumsPerRound.forEach { assertThat(it).containsNoDuplicates() }
    }

    @Test
    fun `recent photos play mixed when portrait photos are merged`() {
        val newestFirst = (1..100).map { "recent-$it" }
        runLoaderTest(
            type = ScreenSaverType.RECENT,
            setupMocks = { apiClient ->
                whenever(apiClient.recentAssets(any(), any(), any(), any(), any()))
                    .thenReturn(Either.Right(AssetResponse(newestFirst.map(::asset), false)))
            },
        ) { actual, _ ->
            val shown = actual.items.flatMap { it.ids() }
            assertThat(shown).containsExactlyElementsIn(newestFirst)
            assertThat(shown).isNotEqualTo(newestFirst)
        }
    }

    @Test
    fun `start never requests pageCount zero when more than fifty people are selected`() = runLoaderTest(
        type = ScreenSaverType.PEOPLE,
        people = (1..60).map { UUID.nameUUIDFromBytes("person-$it".toByteArray()).toString() }.toSet(),
        setupMocks = { apiClient ->
            whenever(
                apiClient.listAssets(
                    page = any(),
                    pageCount = any(),
                    random = eq(true),
                    order = any(),
                    personIds = any(),
                    fromDate = anyOrNull(),
                    endDate = anyOrNull(),
                    contentType = eq(ContentType.IMAGE),
                    albumIds = any(),
                    isFavorite = eq(false),
                )
            ).thenAnswer { invocation ->
                val pageCount = invocation.getArgument<Int>(1)
                val personId = invocation.getArgument<List<UUID>>(4).single()
                assertThat(pageCount).isAtLeast(1)
                Either.Right(AssetResponse(listOf(asset("asset-$personId")), true))
            }
        },
    ) { actual, _ ->
        assertThat(actual.items).hasSize(60)
    }

    @Test
    fun `shows an error and starts once the server is back`() = runRecoveryTest(
        type = ScreenSaverType.RANDOM,
        first = Either.Left("Could not connect"),
        expectedError = R.string.could_not_load_assets,
    )

    @Test
    fun `shows an error for people as well when the server cannot be reached`() = runRecoveryTest(
        type = ScreenSaverType.PEOPLE,
        first = Either.Left("Could not connect"),
        expectedError = R.string.could_not_load_assets,
    )

    @Test
    fun `tells that there are no photos and starts once there are`() = runRecoveryTest(
        type = ScreenSaverType.RANDOM,
        first = Either.Right(AssetResponse(emptyList(), false)),
        expectedError = R.string.no_assets_for_screensaver,
    )

    @Test
    fun `leaves without trying again when no albums are chosen`() = runTest {
        setPreference(SCREENSAVER_TYPE, ScreenSaverType.ALBUMS)
        val host = mock<ScreenSaverAssetLoader.Host>()

        ScreenSaverAssetLoader(this, mock(), host, mock(), retryDelayMillis = 0).start().join()

        verify(host).showScreenSaverMessage(R.string.set_albums_screensaver_error)
        verify(host).exitScreenSaver()
        verify(host, never()).showScreenSaverError(any())
    }

    private fun runRecoveryTest(
        type: ScreenSaverType,
        first: Either<String, AssetResponse>,
        expectedError: Int,
    ) = runTest {
        setPreference(SCREENSAVER_TYPE, type)
        setPreference(SCREENSAVER_PEOPLE, setOf(UUID.randomUUID().toString()))
        val host = mock<ScreenSaverAssetLoader.Host>()
        // The server only answers with photos after the error was shown.
        var errorShown = false
        whenever(host.showScreenSaverError(any())).thenAnswer { errorShown = true }
        val apiClient = mock<ApiClient>()
        whenever(
            apiClient.listAssets(any(), any(), any(), any(), any(), anyOrNull(), anyOrNull(), any(), any(), any()),
        ).thenAnswer { if (errorShown) Either.Right(AssetResponse(listOf(asset("photo")), false)) else first }
        val loader = ScreenSaverAssetLoader(this, apiClient, host, mock(), retryDelayMillis = 0)

        mockConstruction(MediaRemoteControlsKeyEventPlugin::class.java).use {
            loader.start().join()
        }

        inOrder(host) {
            verify(host).showScreenSaverError(expectedError)
            verify(host).onScreenSaverConfigurationReady(any())
        }
        verify(host, never()).exitScreenSaver()
    }

    private fun runLoaderTest(
        type: ScreenSaverType = ScreenSaverType.RANDOM,
        albums: Set<String> = emptySet(),
        people: Set<String> = emptySet(),
        excludedAlbums: Set<String> = emptySet(),
        setupMocks: suspend (ApiClient) -> Unit,
        verifyResult: suspend (MediaSliderConfiguration, ApiClient) -> Unit
    ) = runTest {
        setPreference(HOST_NAME, "https://example.com")
        setPreference(API_KEY, "api-key")
        setPreference(SCREENSAVER_TYPE, type)
        setPreference(SCREENSAVER_ALBUMS, albums)
        setPreference(SCREENSAVER_PEOPLE, people)
        setPreference(EXCLUDE_ASSETS_IN_ALBUM, excludedAlbums)
        setPreference(SCREENSAVER_SHOW_FAVORITES_ONLY, false)

        val apiClient = mock<ApiClient>()
        setupMocks(apiClient)

        val host = mock<ScreenSaverAssetLoader.Host>()
        val favoriteService = mock<FavoriteService>()
        val loader = ScreenSaverAssetLoader(
            scope = this,
            apiClient = apiClient,
            host = host,
            favoriteService = favoriteService
        )

        mockConstruction(MediaRemoteControlsKeyEventPlugin::class.java).use {
            loader.start().join()

            val configurationCaptor = argumentCaptor<MediaSliderConfiguration>()
            verify(host).onScreenSaverConfigurationReady(configurationCaptor.capture())
            verify(host, never()).showScreenSaverMessage(any())
            verify(host, never()).showScreenSaverError(any())
            verify(host, never()).exitScreenSaver()

            verifyResult(configurationCaptor.firstValue, apiClient)
        }
    }

    private fun <T> setPreference(pref: Pref<T, *, *>, value: T) {
        @Suppress("UNCHECKED_CAST")
        val liveContext = PreferenceManager.javaClass.getDeclaredField("liveContext").apply {
            isAccessible = true
        }.get(PreferenceManager) as MutableMap<String, Any?>
        liveContext[pref.key()] = value
        preferenceValues[pref.key()] = value
    }

    private fun asset(id: String) = Asset(
        id = id,
        type = "IMAGE",
        deviceAssetId = null,
        exifInfo = null,
        fileModifiedAt = null,
        albumName = null,
        people = null,
        tags = null,
        originalPath = null,
        originalFileName = null,
        isFavorite = false
    )
}
