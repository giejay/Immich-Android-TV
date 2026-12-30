package nl.giejay.mediaslider.overlay

import nl.giejay.mediaslider.model.MetaDataType

/** Fields that describe the slide or the device rather than one photo, so a pair shows them once. */
private val SLIDE_LEVEL_TYPES = setOf(MetaDataType.CLOCK, MetaDataType.MEDIA_COUNT, MetaDataType.CURRENT_DATE)

/**
 * The layout to render over a merged portrait pair, where left zones describe the left photo and
 * right zones the right photo (see [FieldResolvers.targetItemForZone]).
 *
 * Users build one layout for single photos, so a pair must not drop the left photo's details just
 * because the fields were placed on the right. Every photo field therefore shows once per photo: a
 * field placed on one side is also shown in the mirrored zone on the other side, and photo fields
 * placed in the bottom centre move to the bottom left and right because the centre belongs to
 * neither photo. Slide-level fields (clock, media count, current date) stay where they were placed.
 * Spacers go along with both; those without a field on each side are dropped when the zone is resolved.
 */
fun OverlayLayout.forPortraitPair(): OverlayLayout {
    val centrePhotoFields = photoFieldsIn(OverlayZone.BOTTOM_CENTER)
    val pairedZones = OverlayZone.entries.associateWith { zone ->
        when (zone) {
            OverlayZone.BOTTOM_CENTER -> fieldsIn(zone).filter { it.type in SLIDE_LEVEL_TYPES || it.isSpacer }
            // A field that is in both zones is left out the second time.
            OverlayZone.TOP_LEFT, OverlayZone.TOP_RIGHT ->
                (fieldsIn(zone) + photoFieldsIn(zone.mirrored())).distinctBy { it.key }

            OverlayZone.BOTTOM_LEFT, OverlayZone.BOTTOM_RIGHT ->
                (fieldsIn(zone) + photoFieldsIn(zone.mirrored()) + centrePhotoFields).distinctBy { it.key }
        }
    }
    return copy(zones = pairedZones.filterValues { it.isNotEmpty() })
}

private fun OverlayLayout.photoFieldsIn(zone: OverlayZone): List<OverlayField> =
    fieldsIn(zone).filterNot { it.type in SLIDE_LEVEL_TYPES }

private fun OverlayZone.mirrored(): OverlayZone = when (this) {
    OverlayZone.TOP_LEFT -> OverlayZone.TOP_RIGHT
    OverlayZone.TOP_RIGHT -> OverlayZone.TOP_LEFT
    OverlayZone.BOTTOM_LEFT -> OverlayZone.BOTTOM_RIGHT
    OverlayZone.BOTTOM_RIGHT -> OverlayZone.BOTTOM_LEFT
    OverlayZone.BOTTOM_CENTER -> OverlayZone.BOTTOM_CENTER
}
