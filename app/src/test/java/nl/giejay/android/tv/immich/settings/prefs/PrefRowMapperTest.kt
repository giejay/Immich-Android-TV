package nl.giejay.android.tv.immich.settings.prefs

import com.google.common.truth.Truth.assertThat
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.screensaver.ScreenSaverType
import nl.giejay.android.tv.immich.shared.prefs.DebugPrefScreen
import nl.giejay.android.tv.immich.shared.prefs.FakeAppPreferences
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_ALBUMS
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_INCLUDE_VIDEOS
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_INTERVAL
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_TYPE
import nl.giejay.android.tv.immich.shared.prefs.ScreensaverPrefScreen
import nl.giejay.android.tv.immich.shared.prefs.ViewGeneralPrefScreen
import nl.giejay.android.tv.immich.shared.prefs.ViewPrefScreen
import nl.giejay.android.tv.immich.shared.prefs.ViewSlideshowEffectsPrefScreen
import org.junit.Test

class PrefRowMapperTest {

    private fun rows(sections: List<PrefSection>): List<PrefRow> = sections.flatMap { it.rows }

    @Test
    fun mapsViewSubScreenLinksToInPaneLinksWithTheirTargets() {
        val links = rows(ViewPrefScreen.toSections(FakeAppPreferences())).filterIsInstance<PrefRow.Link>()

        assertThat(links.map { it.key })
            .containsExactly("view_general", "view_ordering", "view_slideshow", "view_content").inOrder()
        assertThat(links.first().target).isEqualTo(ViewGeneralPrefScreen)
        links.forEach { link -> assertThat(link.target.key).isEqualTo(link.key) }
    }

    @Test
    fun mapsEachScreensaverPrefTypeToItsRowWithCurrentValue() {
        val prefs = FakeAppPreferences(
            mapOf(
                SCREENSAVER_INCLUDE_VIDEOS.key() to true,
                SCREENSAVER_TYPE.key() to ScreenSaverType.ALBUMS,
                SCREENSAVER_INTERVAL.key() to 10,
                SCREENSAVER_ALBUMS.key() to setOf("a", "b"),
            ),
        )
        val byKey = rows(ScreensaverPrefScreen.toSections(prefs)).associateBy { it.key }

        assertThat((byKey.getValue(SCREENSAVER_INCLUDE_VIDEOS.key()) as PrefRow.Toggle).checked).isTrue()
        val type = byKey.getValue(SCREENSAVER_TYPE.key()) as PrefRow.Choice
        assertThat(type.selectedValue).isEqualTo(ScreenSaverType.ALBUMS.name)
        assertThat((type.options as ChoiceOptions.Labeled).options.map { it.value })
            .containsExactlyElementsIn(ScreenSaverType.entries.map { it.name }).inOrder()
        val interval = byKey.getValue(SCREENSAVER_INTERVAL.key()) as PrefRow.Choice
        assertThat(interval.selectedValue).isEqualTo("10")
        assertThat(interval.options).isEqualTo(
            ChoiceOptions.FromArrays(R.array.interval_titles, R.array.interval_values),
        )
        assertThat((byKey.getValue(SCREENSAVER_ALBUMS.key()) as PrefRow.Selection).selectedCount).isEqualTo(2)
        assertThat(byKey.getValue("screensaver_start_now")).isInstanceOf(PrefRow.Action::class.java)
    }

    @Test
    fun marksOnlyTheExpandedChoice() {
        val choices = rows(ScreensaverPrefScreen.toSections(FakeAppPreferences(), SCREENSAVER_TYPE.key()))
            .filterIsInstance<PrefRow.Choice>()

        assertThat(choices.filter { it.expanded }.map { it.key }).containsExactly(SCREENSAVER_TYPE.key())
    }

    @Test
    fun mapsSeekbarPrefsToPercentSteppers() {
        val steppers = rows(ViewSlideshowEffectsPrefScreen.toSections(FakeAppPreferences()))
            .filterIsInstance<PrefRow.Stepper>()

        assertThat(steppers).isNotEmpty()
        steppers.forEach { stepper ->
            assertThat(stepper.min).isEqualTo(0)
            assertThat(stepper.max).isEqualTo(100)
            assertThat(stepper.value).isIn(0..100)
        }
    }

    @Test
    fun showsStoredUserIdAsActionValue() {
        val prefs = FakeAppPreferences(mapOf("user_id" to "user-123"))
        val userId = rows(DebugPrefScreen.toSections(prefs)).single { it.key == "user_id" } as PrefRow.Action

        assertThat(userId.value).isEqualTo("user-123")
    }

    @Test
    fun storedValueRoundTripsThroughThePrefParser() {
        val prefs = FakeAppPreferences()

        saveStoredValue(SCREENSAVER_TYPE, ScreenSaverType.PEOPLE.name, prefs)
        saveStoredValue(SCREENSAVER_INTERVAL, "20", prefs)

        assertThat(prefs.get(SCREENSAVER_TYPE)).isEqualTo(ScreenSaverType.PEOPLE)
        assertThat(prefs.get(SCREENSAVER_INTERVAL)).isEqualTo(20)
        assertThat(storedValueOf(SCREENSAVER_INTERVAL, prefs)).isEqualTo("20")
    }
}
