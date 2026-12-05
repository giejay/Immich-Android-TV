package nl.giejay.android.tv.immich.home

import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import nl.giejay.android.tv.immich.album.AlbumFragment
import nl.giejay.android.tv.immich.assets.AllAssetFragment
import nl.giejay.android.tv.immich.assets.FolderFragment
import nl.giejay.android.tv.immich.assets.RandomAssetsFragment
import nl.giejay.android.tv.immich.assets.RecentAssetsFragment
import nl.giejay.android.tv.immich.assets.SimilarTimeAssetsFragment
import nl.giejay.android.tv.immich.partners.PartnersFragment
import nl.giejay.android.tv.immich.people.PeopleFragment
import nl.giejay.android.tv.immich.settings.SettingsFragment
import nl.giejay.android.tv.immich.timeline.TimelineFragment

import nl.giejay.android.tv.immich.search.PhotoSearchFragment

fun HomeSection.createFragment(): Fragment? = when (this) {
    HomeSection.SEARCH -> PhotoSearchFragment()
    HomeSection.TIMELINE -> TimelineFragment()
    HomeSection.ALBUMS -> AlbumFragment().apply {
        arguments = bundleOf("selectionMode" to false)
    }
    HomeSection.PHOTOS -> AllAssetFragment()
    HomeSection.PEOPLE -> PeopleFragment()
    HomeSection.RANDOM -> RandomAssetsFragment()
    HomeSection.RECENT -> RecentAssetsFragment()
    HomeSection.SEASONAL -> SimilarTimeAssetsFragment()
    HomeSection.FOLDERS -> FolderFragment()
    HomeSection.PARTNERS -> PartnersFragment()
    HomeSection.SETTINGS -> SettingsFragment()
    HomeSection.MEMORIES -> null
}
