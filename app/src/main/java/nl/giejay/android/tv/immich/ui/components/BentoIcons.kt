package nl.giejay.android.tv.immich.ui.components

import androidx.annotation.DrawableRes
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.home.HOME_OVERVIEW_ID
import nl.giejay.android.tv.immich.home.HomeSection

@DrawableRes
fun navIconForSection(id: String): Int = when (id) {
    HOME_OVERVIEW_ID -> R.drawable.ic_bento_home
    HomeSection.SEARCH.name -> R.drawable.ic_bento_search
    HomeSection.TIMELINE.name -> R.drawable.ic_bento_timeline
    HomeSection.ALBUMS.name -> R.drawable.ic_bento_albums
    HomeSection.PEOPLE.name -> R.drawable.ic_bento_people
    HomeSection.RECENT.name -> R.drawable.ic_bento_recent
    HomeSection.PHOTOS.name -> R.drawable.ic_bento_photos
    HomeSection.RANDOM.name -> R.drawable.ic_bento_random
    HomeSection.SEASONAL.name -> R.drawable.ic_bento_seasonal
    HomeSection.FOLDERS.name -> R.drawable.ic_bento_folders
    HomeSection.PARTNERS.name -> R.drawable.ic_bento_partners
    HomeSection.SETTINGS.name -> R.drawable.ic_bento_settings
    else -> R.drawable.ic_bento_home
}
