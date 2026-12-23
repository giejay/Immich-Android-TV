package nl.giejay.android.tv.immich.home

import arrow.core.Either
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import nl.giejay.android.tv.immich.api.ApiClient
import nl.giejay.android.tv.immich.api.ApiClientConfig
import nl.giejay.android.tv.immich.shared.prefs.API_KEY
import nl.giejay.android.tv.immich.shared.prefs.FakeAppPreferences
import nl.giejay.android.tv.immich.shared.prefs.HOST_NAME
import nl.giejay.android.tv.immich.shared.prefs.SIMILAR_ASSETS_YEARS_BACK
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javax.inject.Provider

class ImmichHomeRepositoryTest {

    private lateinit var server: MockWebServer
    private lateinit var client: ApiClient
    private val recordedPaths = Collections.synchronizedList(mutableListOf<String>())
    private var folderGate: CountDownLatch? = null

    @Before
    fun setUp() {
        recordedPaths.clear()
        folderGate = null
        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                recordedPaths += path
                return when {
                    path.startsWith("/api/memories") -> ok("memories.json")
                    path.startsWith("/api/albums") -> ok("albums.json")
                    path.startsWith("/api/people") -> ok("people.json")
                    path.startsWith("/api/search/random") -> ok("search_random.json")
                    path.startsWith("/api/view/folder/unique-paths") -> {
                        folderGate?.await(5, TimeUnit.SECONDS)
                        ok("unique_paths.json")
                    }
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
        server.start()
        val baseUrl = server.url("").toString().removeSuffix("/")
        client = ApiClient(
            ApiClientConfig(
                hostName = baseUrl,
                apiKey = "test-api-key",
                disableSslVerification = false,
                debugMode = false,
            ),
        )
    }

    @After
    fun tearDown() {
        folderGate?.countDown()
        server.shutdown()
    }

    @Test
    fun capsSeasonalRequestsWhenConfiguredYearsBackIsHigh() = runTest {
        val prefs = loggedInPrefs(SIMILAR_ASSETS_YEARS_BACK.key() to 15)
        val repository = ImmichHomeRepository(Provider { client }, prefs)

        val emissions = repository.loadHomeSnapshot(HomeSection.entries.toSet()).toList()

        assertThat(emissions).hasSize(2)
        // 1 recent + 1 random + 4 capped seasonal requests (instead of 15)
        assertThat(recordedPaths.count { it == "/api/search/random" }).isEqualTo(6)
    }

    @Test
    fun skipsNetworkCallsForHiddenSections() = runTest {
        val repository = ImmichHomeRepository(Provider { client }, loggedInPrefs())

        val emissions = repository.loadHomeSnapshot(setOf(HomeSection.RECENT, HomeSection.SETTINGS)).toList()

        assertThat(emissions).hasSize(1)
        assertThat(recordedPaths).containsExactly("/api/search/random")
    }

    @Test
    fun emitsCoreSnapshotBeforeSlowDeferredRequestsComplete() = runTest {
        val gate = CountDownLatch(1)
        folderGate = gate
        val repository = ImmichHomeRepository(Provider { client }, loggedInPrefs())
        val snapshots = mutableListOf<HomeSnapshot>()

        repository.loadHomeSnapshot(HomeSection.entries.toSet()).collect { result ->
            val snapshot = (result as Either.Right).value
            snapshots += snapshot
            if (snapshots.size == 1) {
                // Core snapshot must arrive before /view/folder/unique-paths is released.
                assertThat(snapshot.albums).isNotEmpty()
                assertThat(snapshot.people).isNotEmpty()
                assertThat(snapshot.memories).isNotEmpty()
                assertThat(snapshot.recentAssets).isNotEmpty()
                assertThat(snapshot.folderPaths).isEmpty()
                assertThat(snapshot.seasonalAssets).isEmpty()
                gate.countDown()
            }
        }

        assertThat(snapshots).hasSize(2)
        assertThat(snapshots[1].folderPaths).isNotEmpty()
        assertThat(snapshots[1].seasonalAssets).isNotEmpty()
    }

    private fun loggedInPrefs(vararg extra: Pair<String, Any?>): FakeAppPreferences {
        val baseUrl = server.url("").toString().removeSuffix("/")
        val values = mutableMapOf<String, Any?>(
            HOST_NAME.key() to baseUrl,
            API_KEY.key() to "test-api-key",
        )
        extra.forEach { (key, value) -> values[key] = value }
        return FakeAppPreferences(values)
    }

    private fun ok(fixtureName: String): MockResponse =
        MockResponse().setResponseCode(200).setBody(fixture(fixtureName))

    private fun fixture(name: String): String =
        checkNotNull(javaClass.classLoader?.getResource("fixtures/v3/$name")) {
            "Missing fixture: fixtures/v3/$name"
        }.readText()
}
