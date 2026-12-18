package nl.giejay.android.tv.immich.assets.feed

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import nl.giejay.android.tv.immich.api.ApiClient
import nl.giejay.android.tv.immich.api.ApiClientConfig
import nl.giejay.android.tv.immich.shared.prefs.API_KEY
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import nl.giejay.android.tv.immich.shared.prefs.EXCLUDE_ASSETS_IN_ALBUM
import nl.giejay.android.tv.immich.shared.prefs.FakeAppPreferences
import nl.giejay.android.tv.immich.shared.prefs.HOST_NAME
import nl.giejay.android.tv.immich.shared.prefs.PhotosOrder
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Before
import org.junit.Test

class ImmichAssetFeedRepositoryTest {

    private lateinit var server: MockWebServer
    private lateinit var repository: ImmichAssetFeedRepository
    private lateinit var preferences: FakeAppPreferences

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val baseUrl = server.url("").toString().removeSuffix("/")
        val client = ApiClient(
            ApiClientConfig(
                hostName = baseUrl,
                apiKey = "test-v3-api-key",
                disableSslVerification = false,
                debugMode = false,
            ),
        )
        preferences = FakeAppPreferences(
            mapOf(
                HOST_NAME.key() to baseUrl,
                API_KEY.key() to "test-v3-api-key",
            ),
        )
        repository = ImmichAssetFeedRepository({ client }, preferences)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun fixture(name: String): String =
        checkNotNull(javaClass.classLoader?.getResourceAsStream("fixtures/v3/$name")) {
            "Missing fixture fixtures/v3/$name"
        }.bufferedReader().use { it.readText() }

    private fun enqueueFixture(name: String) {
        server.enqueue(MockResponse().setResponseCode(200).setBody(fixture(name)))
    }

    private fun query(
        source: AssetFeedSource,
        page: Int = 1,
        pageCount: Int = 100,
        order: PhotosOrder = PhotosOrder.NEWEST_OLDEST,
        contentType: ContentType = ContentType.ALL,
        favoritesOnly: Boolean = false,
    ) = AssetFeedQuery(
        source = source,
        page = page,
        pageCount = pageCount,
        order = order,
        contentType = contentType,
        favoritesOnly = favoritesOnly,
        monthsBack = 6,
        yearsBack = 2,
        periodDays = 10,
    )

    @Test
    fun photosFeedSendsOrderAndPageThenDropsTaggedAssets() = runTest {
        enqueueFixture("search_metadata.json")

        val page = repository.loadFeed(query(AssetFeedSource.PHOTOS)).getOrNull()!!

        val request = server.takeRequest()
        assertThat(request.method).isEqualTo("POST")
        assertThat(request.path).isEqualTo("/api/search/metadata")
        val body = Json.parseToJsonElement(request.body.readUtf8()).jsonObject
        assertThat(body["page"]?.jsonPrimitive?.intOrNull).isEqualTo(1)
        assertThat(body["size"]?.jsonPrimitive?.intOrNull).isEqualTo(100)
        assertThat(body["order"]?.jsonPrimitive?.content).isEqualTo("desc")

        // The fixture holds two assets; asset-excluded carries the exclude_immich_tv tag.
        assertThat(page.assets.map { it.id }).containsExactly("asset-101")
        // Metadata search reports paging itself (nextPage is set in the fixture).
        assertThat(page.hasMore).isTrue()
    }

    @Test
    fun excludedAlbumAssetsAreFilteredAndTheAlbumLookupIsCachedAcrossFeeds() = runTest {
        preferences.save(EXCLUDE_ASSETS_IN_ALBUM, setOf("album-1"))
        // Album detail + its search for the exclusion set, then the feed's own page.
        enqueueFixture("album_detail.json")
        enqueueFixture("search_metadata.json")
        enqueueFixture("search_metadata.json")

        val first = repository.loadFeed(query(AssetFeedSource.PHOTOS)).getOrNull()!!

        assertThat(first.assets).isEmpty()
        assertThat(server.requestCount).isEqualTo(3)

        // Changing the favorites chip must not refetch the same album's assets.
        enqueueFixture("search_random.json")
        repository.loadFeed(query(AssetFeedSource.RECENT, favoritesOnly = true)).getOrNull()!!

        assertThat(server.requestCount).isEqualTo(4)
    }

    @Test
    fun randomFeedTreatsAFullRawPageAsMoreRegardlessOfTheServerResponse() = runTest {
        enqueueFixture("search_random.json")
        enqueueFixture("search_random.json")

        val shortPage = repository.loadFeed(
            query(AssetFeedSource.RANDOM, pageCount = 100),
        ).getOrNull()!!
        val fullPage = repository.loadFeed(
            query(AssetFeedSource.RANDOM, pageCount = 1),
        ).getOrNull()!!

        assertThat(shortPage.assets).hasSize(1)
        assertThat(shortPage.hasMore).isFalse()
        // Random search always answers canLoadMore=true, so a full page is the only signal left.
        assertThat(fullPage.hasMore).isTrue()
        assertThat(server.takeRequest().path).isEqualTo("/api/search/random")
        assertThat(server.takeRequest().path).isEqualTo("/api/search/random")
    }

    @Test
    fun aFailedExcludedAlbumLookupIsNotCachedAsAnEmptySet() = runTest {
        preferences.save(EXCLUDE_ASSETS_IN_ALBUM, setOf("album-1"))
        server.enqueue(MockResponse().setResponseCode(500))

        val failed = repository.loadFeed(query(AssetFeedSource.PHOTOS))
        assertThat(failed.isLeft()).isTrue()
        assertThat(server.requestCount).isEqualTo(1)

        // Caching the failure as "nothing excluded" would silently show the album's assets; the
        // next load must ask for the album again instead.
        enqueueFixture("album_detail.json")
        enqueueFixture("search_metadata.json")
        enqueueFixture("search_metadata.json")

        val retried = repository.loadFeed(query(AssetFeedSource.PHOTOS)).getOrNull()!!
        assertThat(server.requestCount).isEqualTo(4)
        assertThat(retried.assets).isEmpty()
    }

    @Test
    fun theExcludedAlbumCacheIsKeyedByServer() = runTest {
        preferences.save(EXCLUDE_ASSETS_IN_ALBUM, setOf("album-1"))
        enqueueFixture("album_detail.json")
        enqueueFixture("search_metadata.json")
        enqueueFixture("search_metadata.json")
        repository.loadFeed(query(AssetFeedSource.PHOTOS)).getOrNull()
        assertThat(server.requestCount).isEqualTo(3)

        // Signing in to another server must not reuse the previous server's exclusion set.
        preferences.save(HOST_NAME, "http://other.example.com")
        enqueueFixture("album_detail.json")
        enqueueFixture("search_metadata.json")
        enqueueFixture("search_metadata.json")
        repository.loadFeed(query(AssetFeedSource.PHOTOS)).getOrNull()

        assertThat(server.requestCount).isEqualTo(6)
    }
}
