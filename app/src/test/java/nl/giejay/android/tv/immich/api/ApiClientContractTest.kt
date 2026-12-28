package nl.giejay.android.tv.immich.api

import arrow.core.Some
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import nl.giejay.android.tv.immich.api.model.PhotoSearchRequest
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.time.OffsetDateTime
import java.time.temporal.ChronoUnit
import java.util.UUID

class ApiClientContractTest {

    private lateinit var server: MockWebServer
    private lateinit var client: ApiClient

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val baseUrl = server.url("").toString().removeSuffix("/")
        client = ApiClient(
            ApiClientConfig(
                hostName = baseUrl,
                apiKey = "test-v3-api-key",
                disableSslVerification = false,
                debugMode = false,
            ),
        )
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
    fun contextualPhotoSearchSendsQueryAndCombinedFilters() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody(fixture("search_metadata.json")))
        val request = PhotoSearchRequest(
            page = 2,
            query = "dogs at the beach",
            personIds = listOf("e59f7191-c37d-4fed-95ec-db7c13480982"),
            takenAfter = "2026-01-01T00:00:00Z",
            takenBefore = "2026-12-31T23:59:59Z",
            city = "Nice",
            type = "IMAGE",
        )

        assertThat(client.searchPhotos(request).isRight()).isTrue()

        val recorded = server.takeRequest()
        assertThat(recorded.path).isEqualTo("/api/search/smart")
        assertThat(recorded.getHeader("x-api-key")).isEqualTo("test-v3-api-key")
        val body = Json.parseToJsonElement(recorded.body.readUtf8()).jsonObject
        assertThat(body["page"]?.jsonPrimitive?.intOrNull).isEqualTo(2)
        assertThat(body["query"]?.jsonPrimitive?.content).isEqualTo(request.query)
        assertThat(body["personIds"].toString()).contains(request.personIds.orEmpty().single())
        assertThat(body["takenAfter"]?.jsonPrimitive?.content).isEqualTo(request.takenAfter)
        assertThat(body["takenBefore"]?.jsonPrimitive?.content).isEqualTo(request.takenBefore)
        assertThat(body["city"]?.jsonPrimitive?.content).isEqualTo("Nice")
        assertThat(body["type"]?.jsonPrimitive?.content).isEqualTo("IMAGE")
    }

    @Test
    fun photoMetadataSearchSendsOcrToMetadataEndpoint() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody(fixture("search_metadata.json")))

        assertThat(client.searchPhotos(PhotoSearchRequest(ocr = "Paris")).isRight()).isTrue()

        val recorded = server.takeRequest()
        assertThat(recorded.path).isEqualTo("/api/search/metadata")
        val body = Json.parseToJsonElement(recorded.body.readUtf8()).jsonObject
        assertThat(body["ocr"]?.jsonPrimitive?.content).isEqualTo("Paris")
    }

    @Test
    fun listAlbumsParsesV3ResponseAndSendsApiKeyAndAssetFilter() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody(fixture("albums.json")))

        val result = client.listAlbums(Some("asset-101"))

        val recorded = server.takeRequest()
        assertThat(recorded.method).isEqualTo("GET")
        assertThat(recorded.path).isEqualTo("/api/albums?assetId=asset-101")
        assertThat(recorded.getHeader("x-api-key")).isEqualTo("test-v3-api-key")

        val albums = result.getOrNull()
        assertThat(albums).hasSize(2)
        assertThat(albums!![0].albumName).isEqualTo("Summer in Italy")
        assertThat(albums[0].assetCount).isEqualTo(2)
        assertThat(albums[0].shared).isTrue()
        assertThat(albums[0].startDate).isNotNull()
        assertThat(albums[1].albumThumbnailAssetId).isNull()
        assertThat(albums[1].endDate).isNull()
        assertThat(albums[1].shared).isFalse()
    }

    @Test
    fun listAssetsFromAlbumPaginatesAndExcludesTaggedAssets() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody(fixture("album_detail.json")))
        server.enqueue(MockResponse().setResponseCode(200).setBody(fixture("search_metadata.json")))

        val result = client.listAssetsFromAlbum(
            albumIds = listOf("album-1"),
            contentType = ContentType.IMAGE,
            pageCount = 100,
            isFavorite = true,
        )

        val albumReq = server.takeRequest()
        assertThat(albumReq.path).isEqualTo("/api/albums/album-1")

        val searchReq = server.takeRequest()
        assertThat(searchReq.method).isEqualTo("POST")
        assertThat(searchReq.path).isEqualTo("/api/search/metadata")
        val bodyJson = Json.parseToJsonElement(searchReq.body.readUtf8()).jsonObject
        assertThat(bodyJson["page"]?.jsonPrimitive?.intOrNull).isEqualTo(1)
        assertThat(bodyJson["type"]?.jsonPrimitive?.content).isEqualTo("IMAGE")
        assertThat(bodyJson["isFavorite"]?.jsonPrimitive?.booleanOrNull).isTrue()

        val response = result.getOrNull()!!
        // Second asset in search_metadata.json carries exclude_immich_tv tag and must be filtered out.
        assertThat(response.assets).hasSize(1)
        assertThat(response.assets.single().id).isEqualTo("asset-101")
        assertThat(response.assets.single().exifInfo?.city).isEqualTo("Positano")
        assertThat(response.assets.single().width).isEqualTo(4032)
        assertThat(response.assets.single().height).isEqualTo(3024)
    }

    @Test
    fun randomAssetsStripsPageAndOrderFromV3Payload() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody(fixture("search_random.json")))

        val personId = UUID.fromString("11111111-1111-1111-1111-111111111111")
        val result = client.listAssets(
            page = 1,
            pageCount = 25,
            random = true,
            personIds = listOf(personId),
            contentType = ContentType.ALL,
        )

        val recorded = server.takeRequest()
        assertThat(recorded.method).isEqualTo("POST")
        assertThat(recorded.path).isEqualTo("/api/search/random")
        val bodyJson = Json.parseToJsonElement(recorded.body.readUtf8()).jsonObject
        assertThat(bodyJson.containsKey("page")).isFalse()
        assertThat(bodyJson.containsKey("order")).isFalse()
        assertThat(bodyJson.containsKey("isFavorite")).isFalse()
        assertThat(bodyJson["visibility"]?.jsonPrimitive?.content).isEqualTo("timeline")

        val assets = result.getOrNull()!!.assets
        assertThat(assets).hasSize(1)
        assertThat(assets.single().id).isEqualTo("asset-random-1")
    }

    @Test
    fun listPeopleFiltersUnnamedEntriesAndListPartnersSortsAlphabetically() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody(fixture("people.json")))
        server.enqueue(MockResponse().setResponseCode(200).setBody(fixture("partners.json")))

        val people = client.listPeople().getOrNull()!!
        val partners = client.listPartners().getOrNull()!!

        assertThat(server.takeRequest().path).isEqualTo("/api/people")
        assertThat(server.takeRequest().path).isEqualTo("/api/partners?direction=shared-with")

        assertThat(people.map { it.name }).containsExactly("Alice", "Bob").inOrder()
        assertThat(partners.map { it.id }).containsExactly("partner-alex", "partner-zoe").inOrder()
    }

    @Test
    fun listPeopleResponseParsesHiddenFieldsWhenRequested() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody(fixture("people_with_hidden.json")))

        val response = client.listPeopleResponse(withHidden = true).getOrNull()!!

        assertThat(server.takeRequest().path).isEqualTo("/api/people?withHidden=true")

        assertThat(response.total).isEqualTo(4)
        assertThat(response.hidden).isEqualTo(1)
        assertThat(response.people).hasSize(4)
        assertThat(response.people[0].birthDate).isEqualTo("1985-03-12")
        assertThat(response.people.first { it.name.isNullOrBlank() }.id)
            .isEqualTo(UUID.fromString("22222222-2222-2222-2222-222222222222"))
        assertThat(response.people.last().isHidden).isTrue()
        assertThat(response.people.last().name).isEqualTo("Hidden Person")
    }

    @Test
    fun timelineBucketsAndBucketAssetsUnzipV3StructOfArrays() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody(fixture("time_buckets.json")))
        server.enqueue(MockResponse().setResponseCode(200).setBody(fixture("time_bucket_assets.json")))

        val buckets = client.getTimeBuckets(showPartnerPhotos = true).getOrNull()!!
        val assets = client.getTimeBucket("2026-07-01T00:00:00.000Z", showPartnerPhotos = false).getOrNull()!!

        assertThat(server.takeRequest().path)
            .isEqualTo("/api/timeline/buckets?order=desc&visibility=timeline&withPartners=true")
        assertThat(server.takeRequest().path)
            .contains("/api/timeline/bucket?timeBucket=2026-07-01T00%3A00%3A00.000Z&order=desc&visibility=timeline")

        assertThat(buckets).hasSize(2)
        assertThat(assets).hasSize(2)
        assertThat(assets[0].isImage).isTrue()
        assertThat(assets[0].duration).isNull()
        assertThat(assets[1].isImage).isFalse()
        assertThat(assets[1].duration).isEqualTo("14500")
    }

    @Test
    fun recentAndSeasonalFeedsSendTheirConfiguredWindows() = runTest {
        // Both feeds use /search/random, whose response is a bare asset array.
        repeat(3) {
            server.enqueue(MockResponse().setResponseCode(200).setBody(fixture("search_random.json")))
        }

        client.recentAssets(
            page = 1,
            pageCount = 10,
            contentType = ContentType.ALL,
            monthsBack = 3,
        ).getOrNull()!!

        val recent = Json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject
        val recentFrom = OffsetDateTime.parse(recent["takenAfter"]!!.jsonPrimitive.content)
        val recentTo = OffsetDateTime.parse(recent["takenBefore"]!!.jsonPrimitive.content)
        assertThat(ChronoUnit.MONTHS.between(recentFrom, recentTo)).isEqualTo(3L)

        client.similarAssets(
            page = 1,
            pageCount = 10,
            contentType = ContentType.ALL,
            yearsBack = 2,
            periodDays = 4,
        ).getOrNull()!!

        val (nearestYear, previousYear) = List(2) {
            Json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject
        }.sortedByDescending { OffsetDateTime.parse(it["takenAfter"]!!.jsonPrimitive.content) }
        val nearestFrom = OffsetDateTime.parse(nearestYear["takenAfter"]!!.jsonPrimitive.content)
        val nearestTo = OffsetDateTime.parse(nearestYear["takenBefore"]!!.jsonPrimitive.content)
        val previousFrom = OffsetDateTime.parse(previousYear["takenAfter"]!!.jsonPrimitive.content)

        // Whole calendar days centered on today, once per requested year.
        assertThat(ChronoUnit.DAYS.between(nearestFrom, nearestTo)).isEqualTo(4L)
        assertThat(ChronoUnit.YEARS.between(previousFrom, nearestFrom)).isEqualTo(1L)
    }

    @Test
    fun similarAssetsWithZeroYearsBackMakesNoRequests() = runTest {
        val result = client.similarAssets(
            page = 1,
            pageCount = 10,
            contentType = ContentType.IMAGE,
            yearsBack = 0,
            periodDays = 30,
        )

        assertThat(result.getOrNull()?.assets).isEmpty()
        assertThat(result.getOrNull()?.canLoadMore).isFalse()
        assertThat(server.requestCount).isEqualTo(0)
    }

    @Test
    fun similarAssetsWithOneDayPeriodCoversFullCalendarDayForEachYear() = runTest {
        repeat(2) {
            server.enqueue(MockResponse().setResponseCode(200).setBody(fixture("search_random.json")))
        }

        client.similarAssets(
            page = 1,
            pageCount = 10,
            contentType = ContentType.IMAGE,
            yearsBack = 2,
            periodDays = 1,
        ).getOrNull()!!

        val (nearestYear, previousYear) = List(2) {
            Json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject
        }.sortedByDescending { OffsetDateTime.parse(it["takenAfter"]!!.jsonPrimitive.content) }
        val nearestFrom = OffsetDateTime.parse(nearestYear["takenAfter"]!!.jsonPrimitive.content)
        val nearestTo = OffsetDateTime.parse(nearestYear["takenBefore"]!!.jsonPrimitive.content)
        val previousFrom = OffsetDateTime.parse(previousYear["takenAfter"]!!.jsonPrimitive.content)
        val previousTo = OffsetDateTime.parse(previousYear["takenBefore"]!!.jsonPrimitive.content)

        assertThat(nearestFrom.toLocalTime().toSecondOfDay()).isEqualTo(0)
        assertThat(ChronoUnit.DAYS.between(nearestFrom, nearestTo)).isEqualTo(1L)
        assertThat(ChronoUnit.DAYS.between(previousFrom, previousTo)).isEqualTo(1L)
        assertThat(ChronoUnit.YEARS.between(previousFrom, nearestFrom)).isEqualTo(1L)
    }

    @Test
    fun similarAssetsWithOddPeriodCoversRequestedFullDays() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody(fixture("search_random.json")))

        client.similarAssets(
            page = 1,
            pageCount = 10,
            contentType = ContentType.IMAGE,
            yearsBack = 1,
            periodDays = 3,
        ).getOrNull()!!

        val request = Json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject
        val from = OffsetDateTime.parse(request["takenAfter"]!!.jsonPrimitive.content)
        val to = OffsetDateTime.parse(request["takenBefore"]!!.jsonPrimitive.content)

        assertThat(from.toLocalTime().toSecondOfDay()).isEqualTo(0)
        assertThat(ChronoUnit.DAYS.between(from, to)).isEqualTo(3L)
    }

    @Test
    fun memoriesFoldersGetAssetUpdateFavoriteAndStructuredErrorWorkAgainstV3Payloads() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody(fixture("memories.json")))
        server.enqueue(MockResponse().setResponseCode(200).setBody(fixture("unique_paths.json")))
        server.enqueue(MockResponse().setResponseCode(200).setBody(fixture("asset_detail.json")))
        // Immich v3 has no PATCH /assets/{id}: the PATCH attempt 404s, then PUT succeeds.
        server.enqueue(
            MockResponse().setResponseCode(404)
                .setBody("""{"message":"Cannot PATCH /api/assets/asset-101","statusCode":404}"""),
        )
        server.enqueue(MockResponse().setResponseCode(200).setBody(fixture("asset_detail.json")))
        server.enqueue(MockResponse().setResponseCode(400).setBody(fixture("error_validation.json")))

        val memories = client.getMemories().getOrNull()!!
        val folderPaths = client.listFolderPaths().getOrNull()!!
        val asset = client.getAsset("asset-101").getOrNull()!!
        val updated = client.updateFavorite("asset-101", true).getOrNull()!!
        val errorResult = client.getAlbum("bad-id")

        assertThat(memories.single().data.year).isEqualTo(2023)
        assertThat(folderPaths).containsExactly("2026/07/Italy", "2026/08/Weekend", "2025/12/Holidays").inOrder()
        assertThat(asset.albumName).isEqualTo("Summer in Italy")
        assertThat(asset.exifInfo?.state).isEqualTo("Campania")
        assertThat(asset.exifInfo?.latitude).isEqualTo(40.6281)
        assertThat(asset.exifInfo?.fNumber).isEqualTo(1.8)
        assertThat(asset.exifInfo?.iso).isEqualTo(100)
        assertThat(updated.isFavorite).isTrue()

        // Drain the first 3 requests, then inspect the PATCH attempt and its PUT fallback.
        server.takeRequest()
        server.takeRequest()
        server.takeRequest()
        val patchReq = server.takeRequest()
        assertThat(patchReq.method).isEqualTo("PATCH")
        assertThat(patchReq.path).isEqualTo("/api/assets/asset-101")
        val putReq = server.takeRequest()
        assertThat(putReq.method).isEqualTo("PUT")
        assertThat(putReq.path).isEqualTo("/api/assets/asset-101")

        assertThat(errorResult.isLeft()).isTrue()
        assertThat(errorResult.leftOrNull()).contains("size must not be greater than 1000")
    }

    @Test
    fun updateFavoriteUsesPatchWhenServerSupportsIt() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody(fixture("asset_detail.json")))

        val updated = client.updateFavorite("asset-101", true).getOrNull()!!

        assertThat(updated.isFavorite).isTrue()
        val patchReq = server.takeRequest()
        assertThat(patchReq.method).isEqualTo("PATCH")
        assertThat(patchReq.path).isEqualTo("/api/assets/asset-101")
    }

    @Test
    fun folderPathsAreReturnedVerbatimSoAbsoluteAndRelativePathsBothMatch() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody(fixture("unique_paths_mixed.json")))

        val paths = client.listFolderPaths().getOrNull()!!

        assertThat(server.takeRequest().path).isEqualTo("/api/view/folder/unique-paths")
        // The server matches /view/folder?path= verbatim, so neither form may be normalised.
        assertThat(paths).containsExactly("/usr/photos/2023", "upload/user1/ab/cd").inOrder()
    }

    @Test
    fun personStatisticsReadsTheAssetsFieldFromImmich2() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody(fixture("person_statistics.json")))

        val count = client.getPersonPhotoCount("person-1").getOrNull()

        assertThat(server.takeRequest().path).isEqualTo("/api/people/person-1/statistics")
        assertThat(count).isEqualTo(1204)
    }

    @Test
    fun listAssetsAndListAssetsFromAlbumOmitIsFavoriteWhenFalseAndSendTrueWhenEnabled() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody(fixture("search_metadata.json")))
        server.enqueue(MockResponse().setResponseCode(200).setBody(fixture("search_metadata.json")))
        server.enqueue(MockResponse().setResponseCode(200).setBody(fixture("album_detail.json")))
        server.enqueue(MockResponse().setResponseCode(200).setBody(fixture("search_metadata.json")))

        client.listAssets(
            page = 1,
            pageCount = 50,
            albumIds = listOf("album-1"),
            contentType = ContentType.ALL,
            isFavorite = false,
        )
        client.listAssets(
            page = 1,
            pageCount = 50,
            albumIds = listOf("album-1"),
            contentType = ContentType.ALL,
            isFavorite = true,
        )
        client.listAssetsFromAlbum(
            albumIds = listOf("album-1"),
            contentType = ContentType.ALL,
            pageCount = 100,
            isFavorite = false,
        )

        val unfilteredListReq = server.takeRequest()
        val unfilteredListJson = Json.parseToJsonElement(unfilteredListReq.body.readUtf8()).jsonObject
        assertThat(unfilteredListJson.containsKey("isFavorite")).isFalse()

        val favoritesListReq = server.takeRequest()
        val favoritesListJson = Json.parseToJsonElement(favoritesListReq.body.readUtf8()).jsonObject
        assertThat(favoritesListJson["isFavorite"]?.jsonPrimitive?.booleanOrNull).isTrue()

        val albumDetailReq = server.takeRequest()
        assertThat(albumDetailReq.path).isEqualTo("/api/albums/album-1")

        val unfilteredAlbumReq = server.takeRequest()
        val unfilteredAlbumJson = Json.parseToJsonElement(unfilteredAlbumReq.body.readUtf8()).jsonObject
        assertThat(unfilteredAlbumJson.containsKey("isFavorite")).isFalse()
    }
}

