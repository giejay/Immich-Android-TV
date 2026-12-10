package nl.giejay.android.tv.immich.timeline

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import nl.giejay.android.tv.immich.api.ApiClient
import nl.giejay.android.tv.immich.api.ApiClientConfig
import nl.giejay.android.tv.immich.shared.prefs.API_KEY
import nl.giejay.android.tv.immich.shared.prefs.FakeAppPreferences
import nl.giejay.android.tv.immich.shared.prefs.HOST_NAME
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Before
import org.junit.Test

class ImmichTimelineRepositoryTest {

    private lateinit var server: MockWebServer
    private lateinit var repository: ImmichTimelineRepository

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val baseUrl = server.url("").toString().removeSuffix("/")
        val client = ApiClient(
            ApiClientConfig(
                hostName = baseUrl,
                apiKey = "test-api-key",
                disableSslVerification = false,
                debugMode = false,
            ),
        )
        val prefs = FakeAppPreferences(
            mapOf(
                HOST_NAME.key() to baseUrl,
                API_KEY.key() to "test-api-key",
            ),
        )
        repository = ImmichTimelineRepository({ client }, prefs)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun fixture(name: String): String =
        checkNotNull(javaClass.classLoader?.getResourceAsStream("fixtures/v3/$name")) {
            "Missing fixture fixtures/v3/$name"
        }.bufferedReader().use { it.readText() }

    @Test
    fun loadBucketsAndAssetsPassPartnerParameters() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody(fixture("time_buckets.json")))
        server.enqueue(MockResponse().setResponseCode(200).setBody(fixture("time_bucket_assets.json")))

        val buckets = repository.loadBuckets(
            userId = "partner-42",
            showPartnerPhotos = true,
        ).getOrNull()!!
        val assets = repository.loadBucketAssets(
            timeBucket = "2026-07-01",
            userId = "partner-42",
            showPartnerPhotos = true,
        ).getOrNull()!!

        val bucketReq = server.takeRequest()
        val assetReq = server.takeRequest()
        assertThat(bucketReq.path).contains("userId=partner-42")
        assertThat(assetReq.path).contains("timeBucket=2026-07-01")
        assertThat(assetReq.path).contains("userId=partner-42")
        assertThat(buckets).hasSize(2)
        assertThat(assets).hasSize(2)
    }

    @Test
    fun loadMemoriesParsesMemoriesResponse() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody(fixture("memories.json")))

        val memories = repository.loadMemories().getOrNull()!!

        assertThat(memories).isNotEmpty()
    }

    @Test
    fun unauthenticatedPreferencesFailFastWithoutNetworkCall() = runTest {
        val repo = ImmichTimelineRepository({ error("should not build client") }, FakeAppPreferences())

        val result = repo.loadBuckets(userId = null, showPartnerPhotos = true)

        assertThat(result.isLeft()).isTrue()
        assertThat(server.requestCount).isEqualTo(0)
    }
}
