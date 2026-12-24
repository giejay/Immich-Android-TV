package nl.giejay.android.tv.immich.album.details

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AlbumItemCountTest {

    @Test
    fun givesTheServersTotalWhilePagesAreMissing() {
        val count = countAlbumItems(photosOn("2026-10-24", 1..50), hasMorePages = true, albumTotal = 60)

        assertThat(count).isEqualTo(AlbumItemCount.Items(60))
    }

    @Test
    fun givesALowerBoundWithoutATotal() {
        val count = countAlbumItems(photosOn("2026-10-24", 1..50), hasMorePages = true, albumTotal = null)

        assertThat(count).isEqualTo(AlbumItemCount.AtLeast(50))
    }

    @Test
    fun neverGivesLessThanWhatIsLoaded() {
        // Items can be added to the album after its details were loaded.
        val count = countAlbumItems(photosOn("2026-10-24", 1..100), hasMorePages = true, albumTotal = 60)

        assertThat(count).isEqualTo(AlbumItemCount.Items(100))
    }

    @Test
    fun splitsTheLoadedItemsOnceThereAreNoMorePages() {
        // The server also counts items the app leaves out, such as those tagged exclude_immich_tv.
        val assets = photosOn("2026-10-24", 1..58) + photosOn("2026-10-25", 1..20, type = "VIDEO")

        val count = countAlbumItems(assets, hasMorePages = false, albumTotal = 80)

        assertThat(count).isEqualTo(AlbumItemCount.PhotosAndVideos(photos = 58, videos = 20))
    }
}
