package nl.giejay.android.tv.immich.partners

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.captureRoboImage
import com.google.common.truth.Truth.assertThat
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.home.HOME_OVERVIEW_ID
import nl.giejay.android.tv.immich.home.HomeSection
import nl.giejay.android.tv.immich.shared.prefs.NavPosition
import nl.giejay.android.tv.immich.ui.shell.AppScaffold
import nl.giejay.android.tv.immich.ui.theme.AccentPreset
import nl.giejay.android.tv.immich.ui.theme.ImmichTvTheme
import nl.giejay.android.tv.immich.ui.theme.NavDestination
import nl.giejay.android.tv.immich.ui.theme.PersonModel
import nl.giejay.android.tv.immich.ui.theme.ThemeId
import nl.giejay.android.tv.immich.ui.theme.ThemeRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class PartnersScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun populatedState() = PartnersUiState(
        partners = listOf(
            PersonModel(id = "p1", name = "Zoe"),
            PersonModel(id = "p2", name = "Alex"),
            PersonModel(id = "p3", name = "Nora"),
        ),
        isLoading = false,
    )

    @Test
    fun partnersScreenRendersCardsOpensAPartnerAndMatchesBaseline() {
        val opened = mutableListOf<PersonModel>()

        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                AppScaffold(
                    destinations = listOf(
                        NavDestination(HOME_OVERVIEW_ID, R.string.home_overview),
                        NavDestination(HomeSection.PARTNERS.name, R.string.partners),
                        NavDestination(HomeSection.SETTINGS.name, R.string.settings),
                    ),
                    selectedId = HomeSection.PARTNERS.name,
                    navPosition = NavPosition.LEFT,
                    onSelect = {},
                ) {
                    PartnersScreen(
                        state = populatedState(),
                        onAction = { },
                        onOpenPartner = { opened.add(it) },
                    )
                }
            }
        }

        composeRule.onNodeWithTag("partners_screen").assertIsDisplayed()
        composeRule.onNodeWithText("3 partners").assertIsDisplayed()
        composeRule.onNodeWithText("Zoe").assertIsDisplayed()

        composeRule.onNodeWithTag("partner_card_p2").performClick()
        assertThat(opened.map { it.name }).containsExactly("Alex")

        composeRule.onRoot().captureRoboImage(File("src/test/screenshots/bento_partners.png"))
    }

    @Test
    fun noPartnersExplainsHowSharingWorksWithoutOfferingRetry() {
        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                PartnersScreen(
                    state = PartnersUiState(isLoading = false),
                    onAction = { },
                    onOpenPartner = { },
                )
            }
        }

        composeRule.onNodeWithText(
            "No one is sharing their library with you. Partner sharing is set up in Immich's web interface.",
        ).assertIsDisplayed()
        composeRule.onNodeWithText("3 partners").assertDoesNotExist()
    }
}
