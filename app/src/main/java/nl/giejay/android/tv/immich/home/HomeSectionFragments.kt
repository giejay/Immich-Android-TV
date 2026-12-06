package nl.giejay.android.tv.immich.home

import androidx.fragment.app.Fragment
import nl.giejay.android.tv.immich.assets.FolderFragment
import nl.giejay.android.tv.immich.timeline.TimelineFragment

/**
 * Sections that are still hosted as a Leanback fragment inside [SectionFragmentHost]. Everything
 * else is rendered by a Compose screen in [HomeFragment.SectionContent]; returning `null` here keeps
 * the two lists in sync — a section must have exactly one renderer.
 */
fun HomeSection.createFragment(): Fragment? = when (this) {
    HomeSection.TIMELINE -> TimelineFragment()
    HomeSection.FOLDERS -> FolderFragment()
    HomeSection.ALBUMS,
    HomeSection.PEOPLE,
    HomeSection.PHOTOS,
    HomeSection.RANDOM,
    HomeSection.RECENT,
    HomeSection.SEASONAL,
    HomeSection.PARTNERS,
    HomeSection.SETTINGS,
    HomeSection.MEMORIES,
    -> null
}
