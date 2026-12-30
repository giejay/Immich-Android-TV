package nl.giejay.android.tv.immich.screensaver

import androidx.test.core.app.ApplicationProvider
import arrow.core.Either
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.api.ApiClient
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.AssetResponse
import nl.giejay.android.tv.immich.shared.prefs.EXCLUDE_ASSETS_IN_ALBUM
import nl.giejay.android.tv.immich.shared.prefs.PreferenceManager
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_ALBUMS
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_PEOPLE
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_TYPE
import nl.giejay.mediaslider.config.MediaSliderConfiguration
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner
import java.util.UUID

/** What the screensaver does while the server is unreachable or has no photos, and when that ends. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ScreenSaverRecoveryTest {
    private val host = mock<ScreenSaverAssetLoader.Host>()
    private val apiClient = mock<ApiClient>()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        PreferenceManager.init(ApplicationProvider.getApplicationContext())
        PreferenceManager.save(EXCLUDE_ASSETS_IN_ALBUM, emptySet())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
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
        PreferenceManager.save(SCREENSAVER_TYPE, ScreenSaverType.ALBUMS)
        PreferenceManager.save(SCREENSAVER_ALBUMS, emptySet())

        ScreenSaverAssetLoader(this, apiClient, host, mock(), retryDelayMillis = 0).start().join()

        verify(host).showScreenSaverMessage(R.string.set_albums_screensaver_error)
        verify(host).exitScreenSaver()
        verify(host, never()).showScreenSaverError(any())
    }

    @Test
    fun `excluded photos stay hidden when the server comes back while loading`() {
        val excluded = Either.Right(AssetResponse(listOf(asset("hidden")), false))

        assertThat(shownPhotos(Either.Left("Timeout"), excluded)).containsExactly("visible")
    }

    @Test
    fun `an excluded album that is gone does not stop the screensaver`() {
        val gone = Either.Left("Album not found")

        assertThat(shownPhotos(gone, gone)).containsExactly("visible", "hidden")
    }

    /** The photos the screensaver starts with, given the answers to the requests for the excluded album. */
    private fun shownPhotos(vararg excludedAlbum: Either<String, AssetResponse>): List<String> {
        PreferenceManager.save(SCREENSAVER_TYPE, ScreenSaverType.RANDOM)
        PreferenceManager.save(EXCLUDE_ASSETS_IN_ALBUM, setOf("excluded-album"))
        val configuration = argumentCaptor<MediaSliderConfiguration>()
        val answers = excludedAlbum.iterator()
        runTest {
            whenever(apiClient.listAssetsFromAlbum(any(), any(), any(), any())).thenAnswer { answers.next() }
            answerPhotos { Either.Right(AssetResponse(listOf(asset("visible"), asset("hidden")), false)) }
            ScreenSaverAssetLoader(this, apiClient, host, mock(), retryDelayMillis = 0).start().join()
            verify(host).onScreenSaverConfigurationReady(configuration.capture())
        }
        return configuration.firstValue.items.flatMap { it.ids() }
    }

    private fun runRecoveryTest(
        type: ScreenSaverType,
        first: Either<String, AssetResponse>,
        expectedError: Int,
    ) = runTest {
        PreferenceManager.save(SCREENSAVER_TYPE, type)
        PreferenceManager.save(SCREENSAVER_PEOPLE, setOf(UUID.randomUUID().toString()))
        // The server only answers with photos after the error was shown.
        var errorShown = false
        whenever(host.showScreenSaverError(any())).thenAnswer { errorShown = true }
        answerPhotos { if (errorShown) Either.Right(AssetResponse(listOf(asset("photo")), false)) else first }

        ScreenSaverAssetLoader(this, apiClient, host, mock(), retryDelayMillis = 0).start().join()

        inOrder(host) {
            verify(host).showScreenSaverError(expectedError)
            verify(host).onScreenSaverConfigurationReady(any())
        }
        verify(host, never()).exitScreenSaver()
    }

    private suspend fun answerPhotos(answer: () -> Either<String, AssetResponse>) {
        whenever(
            apiClient.listAssets(any(), any(), any(), any(), any(), anyOrNull(), anyOrNull(), any(), any(), any()),
        ).thenAnswer { answer() }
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
        isFavorite = false,
    )
}
