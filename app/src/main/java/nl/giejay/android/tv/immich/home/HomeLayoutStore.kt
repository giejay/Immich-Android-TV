package nl.giejay.android.tv.immich.home

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import nl.giejay.android.tv.immich.shared.prefs.HIDDEN_HOME_ITEMS
import nl.giejay.android.tv.immich.shared.prefs.HOME_LAYOUT
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HomeLayoutStore(
    private val preferences: AppPreferences,
    private val titleFor: (HomeSection) -> String,
) {
    @Inject
    constructor(
        @ApplicationContext context: Context,
        preferences: AppPreferences,
    ) : this(
        preferences = preferences,
        titleFor = { section -> context.getString(section.titleRes) },
    )

    fun load(): List<HomeSectionSetting> {
        val current = preferences.get(HOME_LAYOUT)
        if (!current.migratedFromLegacy) {
            val legacyHidden = preferences.get(HIDDEN_HOME_ITEMS)
            val migrated = HomeLayoutMigration.migrate(legacyHidden, titleFor)
            preferences.save(HOME_LAYOUT, HomeLayoutConfig(migrated, migratedFromLegacy = true))
            return migrated
        }
        return HomeLayoutMigration.normalize(current.sections)
    }

    fun observe(): Flow<List<HomeSectionSetting>> =
        preferences.observe(HOME_LAYOUT)
            .onStart { emit(HomeLayoutConfig(load(), migratedFromLegacy = true)) }
            .map { config ->
                if (config.migratedFromLegacy) {
                    HomeLayoutMigration.normalize(config.sections)
                } else {
                    load()
                }
            }

    fun save(sections: List<HomeSectionSetting>) {
        val normalized = HomeLayoutMigration.normalize(sections)
        preferences.save(HOME_LAYOUT, HomeLayoutConfig(normalized, migratedFromLegacy = true))
    }

    fun reset() {
        preferences.save(
            HOME_LAYOUT,
            HomeLayoutConfig(HomeLayoutDefaults.defaultLayout(), migratedFromLegacy = true),
        )
    }
}
