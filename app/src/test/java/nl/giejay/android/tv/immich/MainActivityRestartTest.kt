package nl.giejay.android.tv.immich

import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import nl.giejay.android.tv.immich.auth.AuthFragmentStep1Directions
import nl.giejay.android.tv.immich.shared.prefs.PreferenceManager
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Android restarts the activity on a rotation, and when it reclaimed the app in the background. */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, qualifiers = "w960dp-h540dp-television-xhdpi")
class MainActivityRestartTest {

    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @Before
    fun setUp() {
        PreferenceManager.init(ApplicationProvider.getApplicationContext())
    }

    @Test
    fun aScreenCanBeOpenedAfterARestart() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.recreate()

            scenario.onActivity { activity ->
                activity.navController().navigate(AuthFragmentStep1Directions.actionAuthToAuth2())

                assertThat(activity.navController().currentDestination?.id).isEqualTo(R.id.authFragmentStep2)
            }
        }
    }

    @Test
    fun aRestartKeepsTheOpenScreenAndTheWayBack() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { it.navController().navigate(AuthFragmentStep1Directions.actionAuthToAuth2()) }

            scenario.recreate()

            scenario.onActivity { activity ->
                val navController = activity.navController()
                assertThat(navController.currentDestination?.id).isEqualTo(R.id.authFragmentStep2)
                assertThat(navController.popBackStack()).isTrue()
                assertThat(navController.currentDestination?.id).isEqualTo(R.id.authFragment)
            }
        }
    }

    private fun MainActivity.navController(): NavController =
        (supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as NavHostFragment).navController
}
