package nl.giejay.android.tv.immich.shared.util

import com.google.common.truth.Truth.assertThat
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.AssetExifInfo
import nl.giejay.android.tv.immich.api.model.Person
import org.junit.Test
import java.util.Date
import java.util.UUID

class PortraitMergingTest {

    private val anna = Person(id = UUID.nameUUIDFromBytes("anna".toByteArray()))

    @Test
    fun keepsSlidesInOrderAndPairsAPortraitWithTheNextOne() {
        val slides = slidesOf(landscape("l1"), portrait("p1"), landscape("l2"), portrait("p2"), landscape("l3"))

        assertThat(slides).containsExactly(listOf("l1"), listOf("p1", "p2"), listOf("l2"), listOf("l3")).inOrder()
    }

    @Test
    fun showsAPortraitWithoutAPartnerInItsOwnPlace() {
        val slides = slidesOf(landscape("l1"), portrait("p1"), landscape("l2"))

        assertThat(slides).containsExactly(listOf("l1"), listOf("p1"), listOf("l2")).inOrder()
    }

    @Test
    fun prefersAPartnerWithTheSamePerson() {
        val slides = slidesOf(portrait("anna1", anna), portrait("p1"), portrait("anna2", anna), landscape("l1"))

        assertThat(slides).containsExactly(listOf("anna1", "anna2"), listOf("p1"), listOf("l1")).inOrder()
    }

    private fun slidesOf(vararg assets: Asset): List<List<String>> = assets.toList()
        .toSliderItems(
            keepOrder = false,
            mergePortrait = true,
            forceOriginalVideo = false,
            loadEditedPhoto = false,
            hostName = "https://photos.example.com",
        )
        .map { it.ids() }

    private fun landscape(id: String) = asset(id, width = 4000, height = 3000, person = null)

    private fun portrait(id: String, person: Person? = null) = asset(id, width = 3000, height = 4000, person = person)

    private fun asset(id: String, width: Int, height: Int, person: Person?) = Asset(
        id = id,
        type = "IMAGE",
        exifInfo = AssetExifInfo(exifImageWidth = width, exifImageHeight = height, dateTimeOriginal = Date(0)),
        fileModifiedAt = Date(0),
        people = listOfNotNull(person),
    )
}
