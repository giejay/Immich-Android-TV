package nl.giejay.android.tv.immich.album.details

import com.google.common.truth.Truth.assertThat
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.TimeBucketSummary
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import org.junit.Test

class AlbumItemCounterTest {

    private val september = TimeBucketSummary("2026-09-01", 40)
    private val october = TimeBucketSummary("2026-10-01T00:00:00.000Z", 80)

    private val octoberOnly = AlbumMonths(
        months = listOf(october),
        itemsByMonth = mapOf(
            october.timeBucket to
                timelineOn("2026-10-24", 1..60) + timelineOn("2026-10-25", 1..20, isImage = false),
        ),
    )

    private fun counter(
        assets: List<Asset>,
        months: AlbumMonths?,
        hasMore: Boolean = true,
        contentType: ContentType = ContentType.ALL,
    ) = AlbumItemCounter(assets, hasMore, contentType, months)

    private fun groupsOf(assets: List<Asset>) =
        AlbumDayGrouper.group(assets, groupByDay = true, thumbnailUrlFor = { null })

    @Test
    fun splitsPhotosAndVideosWhenEveryMonthIsKnown() {
        assertThat(counter(photosOn("2026-10-24", 1..50), octoberOnly).albumCount())
            .isEqualTo(AlbumItemCount.PhotosAndVideos(photos = 60, videos = 20))
    }

    @Test
    fun countsOnlyItemsOfTheChosenType() {
        assertThat(counter(photosOn("2026-10-24", 1..50), octoberOnly, contentType = ContentType.IMAGE).albumCount())
            .isEqualTo(AlbumItemCount.PhotosAndVideos(photos = 60, videos = 0))
    }

    @Test
    fun givesTheTotalWithoutASplitWhenSomeMonthsAreNotLoaded() {
        val months = AlbumMonths(months = listOf(september, october))

        assertThat(counter(photosOn("2026-09-02", 1..50), months).albumCount()).isEqualTo(AlbumItemCount.Items(120))
    }

    @Test
    fun givesALowerBoundWhenTheTotalCannotBeKnown() {
        val assets = photosOn("2026-09-02", 1..50)
        val months = AlbumMonths(months = listOf(september, october))

        assertThat(counter(assets, months, contentType = ContentType.VIDEO).albumCount())
            .isEqualTo(AlbumItemCount.AtLeast(50))
        assertThat(counter(assets, months = null).albumCount()).isEqualTo(AlbumItemCount.AtLeast(50))
    }

    @Test
    fun trustsTheLoadedItemsOnceThereAreNoMorePages() {
        // The server also counts items the app leaves out, such as those tagged exclude_immich_tv.
        val months = AlbumMonths(listOf(october), mapOf(october.timeBucket to timelineOn("2026-10-24", 1..80)))
        val assets = photosOn("2026-10-24", 1..78)
        val counter = counter(assets, months, hasMore = false)

        assertThat(counter.albumCount()).isEqualTo(AlbumItemCount.PhotosAndVideos(photos = 78, videos = 0))
        assertThat(counter.withLastDayCount(groupsOf(assets)).single().itemCount).isEqualTo(78)
    }

    @Test
    fun completesOnlyTheLastLoadedDay() {
        val months = AlbumMonths(
            months = listOf(september, october),
            itemsByMonth = mapOf(
                october.timeBucket to
                    timelineOn("2026-10-23", 1..20) + timelineOn("2026-10-24", 1..45) + timelineOn("2026-10-25", 1..15),
            ),
        )
        val assets = photosOn("2026-10-23", 1..20) + photosOn("2026-10-24", 1..30)

        val groups = counter(assets, months).withLastDayCount(groupsOf(assets))

        assertThat(groups.map { it.itemCount }).containsExactly(20, 45).inOrder()
    }

    @Test
    fun leavesTheLastDayOpenWhileItsMonthIsNotLoaded() {
        val assets = photosOn("2026-10-23", 1..20) + photosOn("2026-10-24", 1..30)

        val groups = counter(assets, AlbumMonths(listOf(september, october))).withLastDayCount(groupsOf(assets))

        assertThat(groups.map { it.itemCount }).containsExactly(20, null).inOrder()
    }
}
