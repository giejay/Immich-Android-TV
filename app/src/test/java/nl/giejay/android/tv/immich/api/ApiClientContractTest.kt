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
        assertThat(albums[1].albumThumbnailAssetId).isNull()
        assertThat(albums[1].endDate).isNull()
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
    fun memoriesFoldersGetAssetUpdateFavoriteAndStructuredErrorWorkAgainstV3Payloads() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody(fixture("memories.json")))
        server.enqueue(MockResponse().setResponseCode(200).setBody(fixture("unique_paths.json")))
        server.enqueue(MockResponse().setResponseCode(200).setBody(fixture("asset_detail.json")))
        server.enqueue(MockResponse().setResponseCode(200).setBody(fixture("asset_detail.json")))
        server.enqueue(MockResponse().setResponseCode(400).setBody(fixture("error_validation.json")))

        val memories = client.getMemories().getOrNull()!!
        val rootFolder = client.listFolders().getOrNull()!!
        val asset = client.getAsset("asset-101").getOrNull()!!
        val updated = client.updateFavorite("asset-101", true).getOrNull()!!
        val errorResult = client.getAlbum("bad-id")

        assertThat(memories.single().data.year).isEqualTo(2023)
        assertThat(rootFolder.children.map { it.path }).containsExactly("2026", "2025")
        assertThat(asset.albumName).isEqualTo("Summer in Italy")
        assertThat(updated.isFavorite).isTrue()

        // Drain 4 successful requests, inspect the PUT and the 400 error.
        server.takeRequest()
        server.takeRequest()
        server.takeRequest()
        val putReq = server.takeRequest()
        assertThat(putReq.method).isEqualTo("PUT")
        assertThat(putReq.path).isEqualTo("/api/assets/asset-101")

        assertThat(errorResult.isLeft()).isTrue()
        assertThat(errorResult.leftOrNull()).contains("size must not be greater than 1000")
    }
}
