package nl.giejay.android.tv.immich.people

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
import java.util.UUID

class ImmichPeopleRepositoryTest {

    private lateinit var server: MockWebServer
    private lateinit var repository: ImmichPeopleRepository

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
        val preferences = FakeAppPreferences(
            mapOf(
                HOST_NAME.key() to baseUrl,
                API_KEY.key() to "test-api-key",
            ),
        )
        repository = ImmichPeopleRepository({ client }, preferences)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun loadPeopleSkipsStatisticsRequestsForUnnamedPeople() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "total": 3,
                  "hidden": 0,
                  "hasNextPage": false,
                  "people": [
                    {"id": "11111111-1111-1111-1111-111111111111", "name": "Alice", "birthDate": null, "thumbnailPath": "/t1", "isHidden": false},
                    {"id": "22222222-2222-2222-2222-222222222222", "name": "", "birthDate": null, "thumbnailPath": "/t2", "isHidden": false},
                    {"id": "33333333-3333-3333-3333-333333333333", "name": "   ", "birthDate": null, "thumbnailPath": "/t3", "isHidden": false}
                  ]
                }
                """.trimIndent(),
            ),
        )
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"assets": 42}"""))

        val page = repository.loadPeople(withHidden = false).getOrNull()!!

        val paths = buildList {
            while (true) {
                val request = server.takeRequest(100, java.util.concurrent.TimeUnit.MILLISECONDS) ?: break
                add(request.path)
            }
        }
        assertThat(paths).containsExactly(
            "/api/people",
            "/api/people/11111111-1111-1111-1111-111111111111/statistics",
        )
        assertThat(page.photoCounts).containsExactly(
            UUID.fromString("11111111-1111-1111-1111-111111111111"),
            42,
        )
    }
}
