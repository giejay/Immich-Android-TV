package nl.giejay.android.tv.immich.shared.util

import nl.giejay.mediaslider.model.SliderItem
import nl.giejay.mediaslider.model.SliderItemType
import nl.giejay.mediaslider.model.SliderItemViewHolder
import nl.giejay.android.tv.immich.api.util.ApiUtil
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.card.Card
import nl.giejay.android.tv.immich.shared.prefs.PreferenceManager
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_FORCE_ORIGINAL_VIDEO
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_LOAD_EDITED_PHOTO
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Turns photos and videos into slides, with two portraits side by side when [mergePortrait] is on.
 *
 * @param keepOrder true pairs only portraits that follow each other. False may bring a later
 * portrait forward to complete a pair; the slides themselves still follow the order of this list.
 */
fun List<Asset>.toSliderItems(
    keepOrder: Boolean,
    mergePortrait: Boolean,
    forceOriginalVideo: Boolean = PreferenceManager.get(SLIDER_FORCE_ORIGINAL_VIDEO),
    loadEditedPhoto: Boolean = PreferenceManager.get(SLIDER_LOAD_EDITED_PHOTO),
    hostName: String = PreferenceManager.hostName,
    apiKey: String? = null,
): List<SliderItemViewHolder> {
    if (!mergePortrait) {
        return this.map { SliderItemViewHolder(it.toSliderItem(forceOriginalVideo, loadEditedPhoto, hostName, apiKey)) }
    }
    if (!keepOrder) {
        return mergeUnorderedPortraits(forceOriginalVideo, loadEditedPhoto, hostName, apiKey)
    }

    val queue = this.toMutableList()
    val items = mutableListOf<SliderItemViewHolder>()

    while (queue.isNotEmpty()) {
        val first = queue.removeAt(0)
        val second = queue.firstOrNull()

        if (first.isPortraitImage() && second?.isPortraitImage() == true) {
            items.add(
                SliderItemViewHolder(
                    first.toSliderItem(forceOriginalVideo, loadEditedPhoto, hostName, apiKey),
                    second.toSliderItem(forceOriginalVideo, loadEditedPhoto, hostName, apiKey),
                ),
            )
            queue.remove(second)
        } else {
            items.add(SliderItemViewHolder(first.toSliderItem(forceOriginalVideo, loadEditedPhoto, hostName, apiKey)))
        }
    }
    return items
}

private fun List<Asset>.mergeUnorderedPortraits(
    forceOriginalVideo: Boolean,
    loadEditedPhoto: Boolean,
    hostName: String,
    apiKey: String? = null,
): List<SliderItemViewHolder> {
    val queue = this.toMutableList()
    val slides = mutableListOf<SliderItemViewHolder>()

    while (queue.isNotEmpty()) {
        val first = queue.removeAt(0)
        val second = if (first.isPortraitImage()) first.findPortraitPartner(queue) else null
        if (second != null) queue.remove(second)
        slides.add(
            SliderItemViewHolder(
                first.toSliderItem(forceOriginalVideo, loadEditedPhoto, hostName, apiKey),
                second?.toSliderItem(forceOriginalVideo, loadEditedPhoto, hostName, apiKey),
            ),
        )
    }
    return slides
}

/**
 * The portrait to show next to this one, in order of preference:
 * 1. the same person in the same city, with as many people in the photo;
 * 2. the same person;
 * 3. simply the next portrait.
 *
 * When several photos fit 1 or 2, the one furthest away in time is taken.
 */
private fun Asset.findPortraitPartner(candidates: List<Asset>): Asset? {
    val portraits = candidates.filter { it.isPortraitImage() }
    val person = people?.firstOrNull()
    val date = fileModifiedAt?.time
    if (person == null || date == null) return portraits.firstOrNull()

    val samePerson = portraits.filter {
        it.people?.firstOrNull()?.id == person.id && it.exifInfo?.dateTimeOriginal != null
    }
    val samePlace = samePerson.filter {
        it.people?.size == people.size && it.exifInfo?.city != null && it.exifInfo.city == exifInfo?.city
    }
    return samePlace.ifEmpty { samePerson }
        .maxByOrNull { abs(it.exifInfo!!.dateTimeOriginal!!.time - date) }
        ?: portraits.firstOrNull()
}

fun Asset.toSliderItem(
    forceOriginalVideo: Boolean = PreferenceManager.get(SLIDER_FORCE_ORIGINAL_VIDEO),
    loadEditedPhoto: Boolean = PreferenceManager.get(SLIDER_LOAD_EDITED_PHOTO),
    hostName: String = PreferenceManager.hostName,
    apiKey: String? = null,
): SliderItem {
    val itemType = SliderItemType.valueOf(this.type.uppercase())
    return SliderItem(
        this.id,
        ApiUtil.getFileUrl(
            hostName,
            this.id,
            this.type,
            forceOriginalVideo,
            loadEditedPhoto,
            apiKey,
        ),
        itemType,
        this.exifInfo?.orientation ?: if (itemType == SliderItemType.IMAGE) 1 else 6,
        AssetMetaDataMapping.providersFor(this),
        ApiUtil.getThumbnailUrl(hostName, this.id, "preview", loadEditedPhoto),
        isPanorama = this.isPanoramaImage(),
        isFavorite = this.isFavorite,
    )
}

internal fun formatAssetDate(date: Date): String {
    val calendar = Calendar.getInstance()
    calendar.time = date
    val locale = Locale.getDefault(Locale.Category.FORMAT)
    val isEnglish = locale.language == "en"
    val day = calendar[Calendar.DATE]
    val formatString = if (isEnglish) {
        // English: Friday, 7th April 2006
        when (day) {
            1, 21, 31 -> "EEEE, d'st' MMMM yyyy"
            2, 22 -> "EEEE, d'nd' MMMM yyyy"
            3, 23 -> "EEEE, d'rd' MMMM yyyy"
            else -> "EEEE, d'th' MMMM yyyy"
        }
    } else {
        // All other locales: Freitag, 7. April 2006
        "EEEE, d. MMMM yyyy"
    }
    return SimpleDateFormat(formatString, locale).format(date)
}

internal fun formatAssetTime(date: Date): String {
    val calendar = Calendar.getInstance()
    calendar.time = date
    val locale = Locale.getDefault(Locale.Category.FORMAT)
    val formatString = "H:mm:ss"
    return SimpleDateFormat(formatString, locale).format(date)
}

fun Asset.isPortraitImage(): Boolean {
    val aspectRatio = this.getAspectRatio()
    return (this.exifInfo?.orientation == 6 || this.exifInfo?.orientation == 8 || (aspectRatio != null && aspectRatio > 0.56 && aspectRatio <= 1.1)) && this.type == SliderItemType.IMAGE.toString()
}

fun Asset.isPanoramaImage(): Boolean {
    val aspectRatio = this.getAspectRatio()
    return (aspectRatio != null && (aspectRatio <= 0.56 || aspectRatio > 2.0)) && this.type == SliderItemType.IMAGE.toString()
}

fun Asset.getAspectRatio(): Double? {
    return if(this.exifInfo != null && this.exifInfo.exifImageHeight != null && this.exifInfo.exifImageWidth != null && this.exifInfo.exifImageHeight > 0)
        this.exifInfo.exifImageWidth.toDouble() / this.exifInfo.exifImageHeight.toDouble()
    else
        null
}

fun List<Asset>.toCards(): List<Card> {
    return this.map {
        it.toCard()
    }
}

fun Asset.toCard(): Card {
    return Card(this.originalFileName ?: this.deviceAssetId ?: "",
        this.exifInfo?.description ?: "",
        this.id,
        ApiUtil.getThumbnailUrl(this.id, "thumbnail"),
        ApiUtil.getThumbnailUrl(this.id, "preview"))
}
