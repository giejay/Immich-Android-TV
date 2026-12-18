package nl.giejay.android.tv.immich.slider

import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.captureRoboImage
import com.google.common.truth.Truth.assertThat
import nl.giejay.android.tv.immich.ui.theme.AccentPreset
import nl.giejay.android.tv.immich.ui.theme.ImmichTvTheme
import nl.giejay.android.tv.immich.ui.theme.ThemeId
import nl.giejay.android.tv.immich.ui.theme.ThemeRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class PhotoDetailsSheetTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun richState(): PhotoDetailsUiState = PhotoDetailsUiState(
        isOpen = true,
        isPaused = true,
        wasPlayingBeforeOpen = true,
        isLoading = false,
        assetId = "asset-101",
        fileName = "IMG_4821.JPG",
        counterText = "14 / 48",
        dateTimeText = "Friday 14 July 2023, 18:42",
        relativeAgeText = "3 years ago",
        locationText = "Positano, Campania, Italy",
        coordinatesText = "40.6281° N, 14.4850° E",
        cameraTitle = "Sony ILCE-7CM2 · 24 mm",
        cameraSpecs = "ƒ/1.8 · 1/1250 s · ISO 100 · 6000 × 4000",
        people = listOf(
            PhotoDetailPerson(id = "p-1", name = "Emma", thumbnailUrl = null),
            PhotoDetailPerson(id = "p-2", name = "Lucas", thumbnailUrl = null),
        ),
        description = "Sunset over the cliffs after the hike down from Sentiero degli Dei.",
        albums = listOf(
            PhotoDetailAlbum(id = "alb-1", name = "Summer in Italy"),
            PhotoDetailAlbum(id = "alb-2", name = "Favorites 2023"),
        ),
        folderPath = "/2023/07/Italy",
    )

    @Test
    fun rendersMetadataSectionsAndTriggersActionCallbacksAndMatchesScreenshot() {
        var resumed = false
        val openedAlbums = mutableListOf<PhotoDetailAlbum>()
        val openedFolders = mutableListOf<String>()
        val openedPeople = mutableListOf<PhotoDetailPerson>()

        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                PhotoDetailsSheet(
                    state = richState(),
                    onResume = { resumed = true },
                    onOpenAlbum = { openedAlbums += it },
                    onShowFolder = { openedFolders += it },
                    onOpenPerson = { openedPeople += it },
                )
            }
        }

        composeRule.onNodeWithTag("photo_details_sheet").assertIsDisplayed()
        composeRule.onNodeWithText("Positano, Campania, Italy").assertIsDisplayed()
        composeRule.onNodeWithText("Sony ILCE-7CM2 · 24 mm").assertIsDisplayed()
        composeRule.onNodeWithText("Summer in Italy · Favorites 2023").assertIsDisplayed()

        composeRule.onRoot().captureRoboImage(File("src/test/screenshots/bento_photo_details.png"))

        composeRule.onNodeWithTag("details_resume_button").performClick()
        composeRule.onNodeWithTag("details_open_album_button").performClick()
        composeRule.onNodeWithTag("details_show_folder_button").performClick()
        composeRule.onNodeWithTag("details_more_person_button").performClick()

        assertThat(resumed).isTrue()
        assertThat(openedAlbums).containsExactly(PhotoDetailAlbum("alb-1", "Summer in Italy"))
        assertThat(openedFolders).containsExactly("/2023/07/Italy")
        assertThat(openedPeople.map { it.name }).containsExactly("Emma")
    }

    @Test
    fun initialFocusLandsOnResumeButton() {
        lateinit var inputModeManager: InputModeManager
        composeRule.setContent {
            inputModeManager = LocalInputModeManager.current
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                PhotoDetailsSheet(
                    state = richState(),
                    onResume = {},
                    onOpenAlbum = {},
                    onShowFolder = {},
                    onOpenPerson = {},
                )
            }
        }

        composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("details_resume_button").assertIsFocused()
    }
}
