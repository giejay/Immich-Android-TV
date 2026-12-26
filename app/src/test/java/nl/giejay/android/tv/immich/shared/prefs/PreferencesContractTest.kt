package nl.giejay.android.tv.immich.shared.prefs

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import nl.giejay.android.tv.immich.ImmichApplication
import nl.giejay.android.tv.immich.screensaver.ScreenSaverType
import nl.giejay.android.tv.immich.ui.theme.ThemeId
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

class PreferencesJvmTest {

    @Test
    fun loadsAllPrefAndPrefScreenObjectsWithoutApplicationContext() {
        ImmichApplication.appContext = null

        val prefObjects = PreferenceManager.subclasses(Pref::class)
            .mapNotNull { it.objectInstance }
        val screenObjects = PreferenceManager.subclasses(PrefScreen::class)
            .mapNotNull { it.objectInstance }

        assertThat(prefObjects).isNotEmpty()
        assertThat(screenObjects).hasSize(10)
        assertThat(PHOTOS_SORTING_FOR_SPECIFIC_ALBUM("a1", "Holidays").key())
            .isEqualTo("photos_sorting_a1")
    }

    @Test
    fun storedClassicThemeFallsBackToBento() {
        // "CLASSIC" shipped before the Classic theme was deleted; a stored value must keep working.
        assertThat(APP_THEME.fromPrefValue("CLASSIC")).isEqualTo(ThemeId.BENTO)
        assertThat(APP_THEME.fromPrefValue("GALLERY")).isEqualTo(ThemeId.GALLERY)
    }

    @Test
    fun preservesShippedPreferenceKeys() {
        assertThat(API_KEY.key()).isEqualTo("apiKey")
        assertThat(API_KEY_ID.key()).isEqualTo("apiKeyId")
        assertThat(HOST_NAME.key()).isEqualTo("hostName")
        assertThat(DISABLE_SSL_VERIFICATION.key()).isEqualTo("disableSSLVerification")
        assertThat(DEBUG_MODE.key()).isEqualTo("debug_mode")
        assertThat(LOAD_BACKGROUND_IMAGE.key()).isEqualTo("load_background_image")
        assertThat(IMAGE_CACHE_SIZE_MB.key()).isEqualTo("image_cache_size_mb")
        assertThat(HIDDEN_HOME_ITEMS.key()).isEqualTo("hidden_home_items")
        assertThat(USER_ID.key()).isEqualTo("user_id")
        assertThat(SCREENSAVER_START_NOW.key()).isEqualTo("screensaver_start_now")
        assertThat(SCREENSAVER_ENABLED.key()).isEqualTo("screensaver_enabled")
        assertThat(SCREENSAVER_INTERVAL.key()).isEqualTo("screensaver_interval")
        assertThat(SCREENSAVER_TYPE.key()).isEqualTo("screensaver_type")
        assertThat(SLIDER_INTERVAL.key()).isEqualTo("slider_interval")
        assertThat(SLIDER_SHOW_DATE_TOP_LEFT.key()).isEqualTo("slider_show_date_top_left")
        assertThat(ALBUMS_SORTING.key()).isEqualTo("albums_sorting")
        assertThat(PHOTOS_SORTING.key()).isEqualTo("photos_sorting")
        assertThat(FILTER_CONTENT_TYPE.key()).isEqualTo("filter_content_type")
        assertThat(ALL_ASSETS_SORTING.key()).isEqualTo("all_assets_sorting")
    }
}

@RunWith(RobolectricTestRunner::class)
class SharedAppPreferencesRobolectricTest {

    @Test
    fun roundTripsPrefsAndResolvesLocalizedTitles() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sharedPrefs = context.getSharedPreferences("test_prefs", Context.MODE_PRIVATE)
        sharedPrefs.edit().clear().commit()
        val appPrefs = SharedAppPreferences(sharedPrefs)

        assertThat(appPrefs.get(API_KEY_ID)).isEqualTo("")

        appPrefs.save(HOST_NAME, "https://immich.example.com/")
        appPrefs.save(API_KEY_ID, "3c71f194-99c6-453d-9b5f-d70090d5e43a")
        appPrefs.save(SCREENSAVER_TYPE, ScreenSaverType.PEOPLE)
        appPrefs.save(SCREENSAVER_ENABLED, false)
        appPrefs.save(PHOTOS_SORTING, PhotosOrder.NEWEST_OLDEST)

        assertThat(appPrefs.hostName).isEqualTo("https://immich.example.com")
        assertThat(appPrefs.get(API_KEY_ID)).isEqualTo("3c71f194-99c6-453d-9b5f-d70090d5e43a")
        // Stored plain (unlike the encrypted API_KEY secret): an id cannot authenticate.
        assertThat(sharedPrefs.getString("apiKeyId", null))
            .isEqualTo("3c71f194-99c6-453d-9b5f-d70090d5e43a")
        assertThat(appPrefs.get(SCREENSAVER_TYPE)).isEqualTo(ScreenSaverType.PEOPLE)
        assertThat(appPrefs.get(SCREENSAVER_ENABLED)).isFalse()
        assertThat(appPrefs.observe(SCREENSAVER_TYPE).first()).isEqualTo(ScreenSaverType.PEOPLE)

        // Specific album sorting inherits global PHOTOS_SORTING until overridden.
        val albumSortPref = PHOTOS_SORTING_FOR_SPECIFIC_ALBUM("album-42", "Trip")
        assertThat(appPrefs.get(albumSortPref)).isEqualTo(PhotosOrder.NEWEST_OLDEST)
        appPrefs.save(albumSortPref, PhotosOrder.RANDOM)
        assertThat(appPrefs.get(albumSortPref)).isEqualTo(PhotosOrder.RANDOM)

        assertThat(ContentType.IMAGE.getTitle(context)).isEqualTo("Image")
    }
}
