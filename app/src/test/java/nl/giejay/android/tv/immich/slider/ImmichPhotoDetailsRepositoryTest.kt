package nl.giejay.android.tv.immich.slider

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

class ImmichPhotoDetailsRepositoryTest {

    private lateinit var server: MockWebServer
    private lateinit var repository: ImmichPhotoDetailsRepository

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val baseUrl = server.url("").toString().removeSuffix("/")
        val client = ApiClient(
            ApiClientConfig(baseUrl, "test-api-key", disableSslVerification = false, debugMode = false),
        )
        val prefs = FakeAppPreferences(mapOf(HOST_NAME.key() to baseUrl, API_KEY.key() to "test-api-key"))
        repository = ImmichPhotoDetailsRepository({ client }, prefs)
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
    fun loadsAssetDetailsAndAlbumsInParallel() = runTest {
        server.dispatcher = object : okhttp3.mockwebserver.Dispatcher() {
            override fun dispatch(request: okhttp3.mockwebserver.RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    path.contains("/albums") ->
                        MockResponse().setResponseCode(200).setBody(fixture("albums.json"))
                    path.contains("/assets/") ->
                        MockResponse().setResponseCode(200).setBody(fixture("asset_detail.json"))
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val result = repository.loadDetails("asset-101").getOrNull()!!

        assertThat(result.asset.id).isEqualTo("asset-101")
        assertThat(result.asset.exifInfo?.city).isEqualTo("Positano")
        assertThat(result.albums).hasSize(2)
    }

    @Test
    fun failsFastWhenNotSignedIn() = runTest {
        val repo = ImmichPhotoDetailsRepository({ error("should not build client") }, FakeAppPreferences())

        val result = repo.loadDetails("asset-101")

        assertThat(result.isLeft()).isTrue()
        assertThat(server.requestCount).isEqualTo(0)
    }
}
