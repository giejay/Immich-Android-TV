package nl.giejay.android.tv.immich.homescreenchannels

import android.content.ContentProvider
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.tvprovider.media.tv.TvContractCompat.Channels
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import nl.giejay.android.tv.immich.shared.prefs.API_KEY
import nl.giejay.android.tv.immich.shared.prefs.CHANNEL_ALBUMS
import nl.giejay.android.tv.immich.shared.prefs.HOST_NAME
import nl.giejay.android.tv.immich.shared.prefs.PreferenceManager
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

/** When a sync starts the cooldown; no channel exists yet, so every sync loads the default one. */
@RunWith(RobolectricTestRunner::class)
class HomeScreenChannelSyncTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val server = MockWebServer()

    @Before
    fun setUp() {
        server.start()
        PreferenceManager.init(context)
        PreferenceManager.save(HOST_NAME, server.url("").toString().removeSuffix("/"))
        PreferenceManager.save(API_KEY, "test-api-key")
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun retriesOnTheNextForegroundAfterAFailedSync() = runTest {
        server.enqueue(MockResponse().setResponseCode(503))
        server.enqueue(recentAssets())

        HomeScreenChannelManager.syncAll(context, force = false)
        HomeScreenChannelManager.syncAll(context, force = false)

        assertThat(server.requestCount).isEqualTo(2)
    }

    @Test
    fun skipsTheNextForegroundAfterASuccessfulSync() = runTest {
        server.enqueue(recentAssets())

        HomeScreenChannelManager.syncAll(context, force = false)
        HomeScreenChannelManager.syncAll(context, force = false)

        assertThat(server.requestCount).isEqualTo(1)
    }

    @Test
    fun failedForcedSyncEndsTheCooldownOfAnEarlierSync() = runTest {
        ChannelRegistryStore.recordSync(System.currentTimeMillis())
        server.enqueue(MockResponse().setResponseCode(503))
        server.enqueue(recentAssets())

        HomeScreenChannelManager.syncAll(context, force = true)
        HomeScreenChannelManager.syncAll(context, force = false)

        assertThat(server.requestCount).isEqualTo(2)
    }

    @Test
    fun syncsRightAfterSigningInAgain() = runTest {
        ChannelRegistryStore.recordSync(System.currentTimeMillis())
        PreferenceManager.save(API_KEY, "")
        HomeScreenChannelManager.syncAll(context, force = false)

        PreferenceManager.save(API_KEY, "other-api-key")
        server.enqueue(recentAssets())
        HomeScreenChannelManager.syncAll(context, force = false)

        assertThat(server.requestCount).isEqualTo(1)
        assertThat(server.takeRequest().getHeader("x-api-key")).isEqualTo("other-api-key")
    }

    @Test
    fun retriesOnTheNextForegroundWhenOnlyAnAlbumChannelFailed() = runTest {
        Robolectric.buildContentProvider(OneAlbumChannelProvider::class.java).create("android.media.tv")
        PreferenceManager.save(CHANNEL_ALBUMS, setOf("album-1"))
        repeat(2) {
            server.enqueue(recentAssets())
            server.enqueue(MockResponse().setResponseCode(503))
        }

        HomeScreenChannelManager.syncAll(context, force = false)
        HomeScreenChannelManager.syncAll(context, force = false)

        assertThat(List(server.requestCount) { server.takeRequest().path })
            .containsExactly("/api/search/metadata", "/api/albums", "/api/search/metadata", "/api/albums")
            .inOrder()
    }

    private fun recentAssets(): MockResponse {
        val body = checkNotNull(javaClass.classLoader?.getResource("fixtures/v3/search_metadata.json")).readText()
        return MockResponse().setResponseCode(200).setBody(body)
    }
}

/** Stands in for the TV provider: it holds one approved album channel and ignores changes. */
class OneAlbumChannelProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<String>?,
        selection: String?,
        selectionArgs: Array<String>?,
        sortOrder: String?,
    ): Cursor {
        val cursor = MatrixCursor(
            arrayOf(Channels._ID, Channels.COLUMN_INTERNAL_PROVIDER_ID, Channels.COLUMN_BROWSABLE),
        )
        if (uri == Channels.CONTENT_URI) cursor.addRow(arrayOf<Any>(1L, "album:album-1", 1))
        return cursor
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri = ContentUris.withAppendedId(uri, 2L)

    override fun update(uri: Uri, values: ContentValues?, where: String?, args: Array<String>?): Int = 0

    override fun delete(uri: Uri, where: String?, args: Array<String>?): Int = 0

    override fun getType(uri: Uri): String? = null
}
