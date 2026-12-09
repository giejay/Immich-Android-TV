package nl.giejay.android.tv.immich.home

import com.google.common.truth.Truth.assertThat
import nl.giejay.android.tv.immich.shared.prefs.FakeAppPreferences
import nl.giejay.android.tv.immich.shared.prefs.HIDDEN_HOME_ITEMS
import nl.giejay.android.tv.immich.shared.prefs.HOME_LAYOUT
import org.junit.Test

class HomeLayoutMigrationTest {

    private val englishTitles: (HomeSection) -> String = { section ->
        when (section) {
            HomeSection.MEMORIES -> "Memories"
            HomeSection.SEARCH -> "Search"
            HomeSection.TIMELINE -> "Timeline"
            HomeSection.ALBUMS -> "Albums"
            HomeSection.PEOPLE -> "People"
            HomeSection.RECENT -> "Recent"
            HomeSection.PHOTOS -> "Photos"
            HomeSection.RANDOM -> "Random"
            HomeSection.SEASONAL -> "Seasonal"
            HomeSection.FOLDERS -> "Folders"
            HomeSection.PARTNERS -> "Partners"
            HomeSection.SETTINGS -> "Settings"
        }
    }

    @Test
    fun migratesHiddenLegacyTitlesToInvisibleSections() {
        val migrated = HomeLayoutMigration.migrate(
            hiddenLegacyTitles = setOf("Random", "Folders"),
            titleFor = englishTitles,
        )

        val visibilityBySection = migrated.associate { it.section to it.visible }
        assertThat(visibilityBySection[HomeSection.RANDOM]).isFalse()
        assertThat(visibilityBySection[HomeSection.FOLDERS]).isFalse()
        assertThat(visibilityBySection[HomeSection.ALBUMS]).isTrue()
        assertThat(visibilityBySection[HomeSection.TIMELINE]).isTrue()
    }

    @Test
    fun neverHidesSettingsEvenWhenPresentInLegacySet() {
        val migrated = HomeLayoutMigration.migrate(
            hiddenLegacyTitles = setOf("Settings", "Partners"),
            titleFor = englishTitles,
        )

        val visibilityBySection = migrated.associate { it.section to it.visible }
        assertThat(visibilityBySection[HomeSection.SETTINGS]).isTrue()
        assertThat(visibilityBySection[HomeSection.PARTNERS]).isFalse()
    }

    @Test
    fun normalizeAppendsMissingSectionsAndDeduplicates() {
        val partial = listOf(
            HomeSectionSetting(HomeSection.ALBUMS, visible = true),
            HomeSectionSetting(HomeSection.ALBUMS, visible = false),
            HomeSectionSetting(HomeSection.SETTINGS, visible = false),
        )

        val normalized = HomeLayoutMigration.normalize(partial)

        assertThat(normalized.map { it.section }.distinct()).hasSize(HomeSection.entries.size)
        assertThat(normalized.first()).isEqualTo(HomeSectionSetting(HomeSection.ALBUMS, visible = true))
        assertThat(normalized.last()).isEqualTo(HomeSectionSetting(HomeSection.SETTINGS, visible = true))
    }

    @Test
    fun homeLayoutStoreMigratesOnceAndPreservesLegacyPref() {
        val legacyHidden = setOf("Partners", "Seasonal")
        val prefs = FakeAppPreferences(
            mapOf(HIDDEN_HOME_ITEMS.key() to legacyHidden),
        )
        val store = HomeLayoutStore(preferences = prefs, titleFor = englishTitles)

        val loaded = store.load()
        val storedConfig = prefs.get(HOME_LAYOUT)

        assertThat(storedConfig.migratedFromLegacy).isTrue()
        assertThat(loaded.first { it.section == HomeSection.PARTNERS }.visible).isFalse()
        assertThat(loaded.first { it.section == HomeSection.SEASONAL }.visible).isFalse()
        assertThat(loaded.first { it.section == HomeSection.SETTINGS }.visible).isTrue()
        assertThat(prefs.get(HIDDEN_HOME_ITEMS)).isEqualTo(legacyHidden)
    }
}
