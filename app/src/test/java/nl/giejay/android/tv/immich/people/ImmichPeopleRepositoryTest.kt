package nl.giejay.android.tv.immich.people

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import nl.giejay.android.tv.immich.api.ApiClient
import nl.giejay.android.tv.immich.api.ApiClientConfig
import nl.giejay.android.tv.immich.api.model.TimeBucketSummary
import nl.giejay.android.tv.immich.shared.prefs.API_KEY
import nl.giejay.android.tv.immich.shared.prefs.FakeAppPreferences
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import nl.giejay.android.tv.immich.shared.prefs.HOST_NAME
import nl.giejay.android.tv.immich.shared.prefs.PhotosOrder
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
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

    // Regression for #306 and #404: /search misses photos from shared albums and from partners who
    // are not shown in the timeline.
    @Test
    fun loadPersonAssetsAsksTheTimelineIncludingPartners() = runTest {
        val paths = routeRequests(
            "timeline/bucket?" to bucketAssets("own-1", "partner-1"),
            "timeline/buckets" to """[{"timeBucket": "2026-07-01T00:00:00.000Z", "count": 2}]""",
        )

        val page = loadPage(page = 1).getOrNull()!!

        assertThat(page.assets.map { it.id }).containsExactly("own-1", "partner-1").inOrder()
        assertThat(page.hasMore).isFalse()
        assertThat(paths).hasSize(2)
        paths.forEach { path ->
            assertThat(path).contains("/timeline/")
            assertThat(path).contains("personId=$PERSON_ID")
            assertThat(path).contains("withPartners=true")
        }
    }

    // The person page shows the place in its header and next to each day.
    @Test
    fun loadPersonAssetsKeepsThePlaceOfAPhoto() = runTest {
        routeRequests(
            "timeline/bucket?" to bucketAssets("a"),
            "timeline/buckets" to """[{"timeBucket": "2026-07-01T00:00:00.000Z", "count": 1}]""",
        )

        val exif = loadPage(page = 1).getOrNull()!!.assets.single().exifInfo!!

        assertThat(exif.city).isEqualTo("Amsterdam")
        assertThat(exif.country).isEqualTo("Netherlands")
    }

    @Test
    fun loadPersonAssetsPagesByWholeBucketRuns() = runTest {
        val paths = routeRequests(
            "timeline/bucket?timeBucket=2026-07" to bucketAssets("july"),
            "timeline/bucket?timeBucket=2026-06" to bucketAssets("june"),
            "timeline/bucket?timeBucket=2026-05" to bucketAssets("may"),
            "timeline/buckets" to """
                [{"timeBucket": "2026-07-01T00:00:00.000Z", "count": 60},
                 {"timeBucket": "2026-06-01T00:00:00.000Z", "count": 60},
                 {"timeBucket": "2026-05-01T00:00:00.000Z", "count": 30}]
            """.trimIndent(),
        )

        val first = loadPage(page = 1).getOrNull()!!
        val second = loadPage(page = 2).getOrNull()!!

        assertThat(first.assets.map { it.id }).containsExactly("july", "june").inOrder()
        assertThat(first.hasMore).isTrue()
        assertThat(second.assets.map { it.id }).containsExactly("may")
        assertThat(second.hasMore).isFalse()
        assertThat(paths.count { it.contains("timeline/bucket?") }).isEqualTo(3)
    }

    @Test
    fun loadPersonAssetsLoadsEveryBucketWhenFilteringOnType() = runTest {
        val paths = routeRequests(
            "timeline/bucket?timeBucket=2026-07" to bucketAssets("july"),
            "timeline/bucket?timeBucket=2026-06" to bucketAssets("june"),
            "timeline/bucket?timeBucket=2026-05" to bucketAssets("may"),
            "timeline/buckets" to """
                [{"timeBucket": "2026-07-01T00:00:00.000Z", "count": 60},
                 {"timeBucket": "2026-06-01T00:00:00.000Z", "count": 60},
                 {"timeBucket": "2026-05-01T00:00:00.000Z", "count": 30}]
            """.trimIndent(),
        )

        val images = loadPage(page = 1, contentType = ContentType.IMAGE).getOrNull()!!
        val videos = loadPage(page = 1, contentType = ContentType.VIDEO).getOrNull()!!

        assertThat(images.assets.map { it.id }).containsExactly("july", "june", "may").inOrder()
        assertThat(images.hasMore).isFalse()
        assertThat(videos.assets).isEmpty()
        assertThat(videos.hasMore).isFalse()
        assertThat(paths.count { it.contains("timeline/bucket?") }).isEqualTo(6)
    }

    @Test
    fun loadPersonAssetsMixesAllMonthsInOneRandomPage() = runTest {
        val months = (1..6).map { "2026-%02d".format(it) }
        routeRequests(
            *months.map { "timeline/bucket?timeBucket=$it" to bucketAssets("m$it") }.toTypedArray(),
            "timeline/buckets" to months.joinToString(",", "[", "]") {
                """{"timeBucket": "$it-01T00:00:00.000Z", "count": 60}"""
            },
        )

        val page = loadPage(page = 1, order = PhotosOrder.RANDOM).getOrNull()!!

        assertThat(page.assets.map { it.id }).containsExactlyElementsIn(months.map { "m$it" })
        assertThat(page.hasMore).isFalse()
    }

    // The server rejects favorites together with partners.
    @Test
    fun loadPersonAssetsHonoursOldestFirstAndFavorites() = runTest {
        val paths = routeRequests(
            "timeline/bucket?" to bucketAssets("a"),
            "timeline/buckets" to """[{"timeBucket": "2026-07-01T00:00:00.000Z", "count": 1}]""",
        )

        loadPage(page = 1, order = PhotosOrder.OLDEST_NEWEST, favoritesOnly = true).getOrNull()!!

        paths.filter { it.contains("timeline/") }.forEach { path ->
            assertThat(path).contains("order=asc")
            assertThat(path).contains("isFavorite=true")
            assertThat(path).doesNotContain("withPartners")
        }
    }

    // For a person, the server also returns favorites of others from shared albums, not marked as such.
    @Test
    fun loadPersonAssetsLeavesOutFavoritesOfOthers() = runTest {
        routeRequests(
            "timeline/bucket?timeBucket=2026-07" to bucketAssets("theirs"),
            "timeline/bucket?timeBucket=2026-06" to bucketAssets("mine", isFavorite = true),
            "timeline/buckets" to """
                [{"timeBucket": "2026-07-01T00:00:00.000Z", "count": 150},
                 {"timeBucket": "2026-06-01T00:00:00.000Z", "count": 1}]
            """.trimIndent(),
        )

        val page = loadPage(page = 1, favoritesOnly = true).getOrNull()!!

        assertThat(page.assets.map { it.id }).containsExactly("mine")
        assertThat(page.hasMore).isFalse()
    }

    @Test
    fun groupBucketsIntoPagesClosesAPageOnceItHoldsEnoughAssets() {
        val buckets = listOf(60, 60, 30, 5).mapIndexed { index, count -> TimeBucketSummary("b$index", count) }

        val pages = groupBucketsIntoPages(buckets, pageCount = 100)

        assertThat(pages.map { page -> page.map { it.timeBucket } })
            .containsExactly(listOf("b0", "b1"), listOf("b2", "b3"))
            .inOrder()
    }

    private suspend fun loadPage(
        page: Int,
        order: PhotosOrder = PhotosOrder.NEWEST_OLDEST,
        favoritesOnly: Boolean = false,
        contentType: ContentType = ContentType.ALL,
    ) = repository.loadPersonAssets(
        personId = UUID.fromString(PERSON_ID),
        page = page,
        pageCount = 100,
        order = order,
        contentType = contentType,
        favoritesOnly = favoritesOnly,
    )

    /** Answers each request with the body of the first route whose key its path contains. */
    private fun routeRequests(vararg routes: Pair<String, String>): MutableList<String> {
        val seen = java.util.Collections.synchronizedList(mutableListOf<String>())
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                seen.add(path)
                val body = routes.firstOrNull { path.contains(it.first) }?.second
                    ?: return MockResponse().setResponseCode(404)
                return MockResponse().setResponseCode(200).setBody(body)
            }
        }
        return seen
    }

    private fun bucketAssets(vararg ids: String, isFavorite: Boolean = false): String {
        fun <T> list(value: (String) -> T) = ids.joinToString(",", "[", "]") { value(it).toString() }
        return """
            {"id": ${list { "\"$it\"" }},
             "ownerId": ${list { "\"owner\"" }},
             "ratio": ${list { "1.5" }},
             "isFavorite": ${list { "$isFavorite" }},
             "visibility": ${list { "\"timeline\"" }},
             "isTrashed": ${list { "false" }},
             "isImage": ${list { "true" }},
             "thumbhash": ${list { "null" }},
             "fileCreatedAt": ${list { "\"2026-07-04T14:30:00.000Z\"" }},
             "localOffsetHours": ${list { "0.0" }},
             "duration": ${list { "null" }},
             "city": ${list { "\"Amsterdam\"" }},
             "country": ${list { "\"Netherlands\"" }}}
        """.trimIndent()
    }

    private companion object {
        const val PERSON_ID = "44444444-4444-4444-4444-444444444444"
    }
}
