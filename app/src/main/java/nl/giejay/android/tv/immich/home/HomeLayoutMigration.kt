package nl.giejay.android.tv.immich.home

object HomeLayoutMigration {

    fun migrate(
        hiddenLegacyTitles: Set<String>,
        titleFor: (HomeSection) -> String,
    ): List<HomeSectionSetting> =
        HomeLayoutDefaults.defaultLayout().map { entry ->
            val shouldHide = entry.section.canHide && hiddenLegacyTitles.contains(titleFor(entry.section))
            entry.copy(visible = !shouldHide)
        }

    fun normalize(saved: List<HomeSectionSetting>): List<HomeSectionSetting> {
        val seen = LinkedHashSet<HomeSection>()
        val cleaned = mutableListOf<HomeSectionSetting>()
        for (item in saved) {
            if (seen.add(item.section)) {
                cleaned += if (item.section.canHide) item else item.copy(visible = true)
            }
        }
        val missing = HomeSection.entries
            .filterNot { seen.contains(it) }
            .map { HomeSectionSetting(section = it, visible = true) }
        if (missing.isEmpty()) return cleaned

        val settingsIndex = cleaned.indexOfFirst { it.section == HomeSection.SETTINGS }
        return if (settingsIndex >= 0) {
            cleaned.toMutableList().apply { addAll(settingsIndex, missing) }
        } else {
            cleaned + missing
        }
    }
}
