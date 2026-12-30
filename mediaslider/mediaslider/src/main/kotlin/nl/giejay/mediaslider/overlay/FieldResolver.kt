package nl.giejay.mediaslider.overlay

import nl.giejay.mediaslider.model.MetaDataType
import nl.giejay.mediaslider.model.SliderItem
import nl.giejay.mediaslider.model.SliderItemViewHolder

/** Resolves a display string for a single metadata field, or `null` when nothing should be shown. */
fun interface FieldResolver {
    suspend fun resolve(item: SliderItem, position: SlidePosition): String?
}

/** Resolved display entry ready to be rendered in an [OverlayZone]. */
sealed interface ResolvedOverlayEntry {
    val field: OverlayField

    data class LiveClock(override val field: OverlayField) : ResolvedOverlayEntry
    data class Spacer(override val field: OverlayField) : ResolvedOverlayEntry
    data class TextValue(override val field: OverlayField, val text: String) : ResolvedOverlayEntry
}

/** Maps each [MetaDataType] to its [FieldResolver] and resolves zones against single or paired slides. */
object FieldResolvers {

    private val resolvers: Map<MetaDataType, FieldResolver> = MetaDataType.entries.associateWith { type ->
        when (type) {
            // CLOCK is rendered live by OverlayZoneRenderer rather than resolved into a static string.
            MetaDataType.CLOCK -> FieldResolver { _, _ -> null }
            MetaDataType.MEDIA_COUNT -> FieldResolver { _, position ->
                if (position.totalCount > 0) "${position.index + 1}/${position.totalCount}" else null
            }
            else -> FieldResolver { item, _ ->
                item.get(type)?.trim()?.takeIf { it.isNotEmpty() }
            }
        }
    }

    fun resolverFor(type: MetaDataType): FieldResolver =
        resolvers.getValue(type)

    /**
     * Left and centre zones resolve against the main photo; right zones resolve against the
     * secondary photo when displaying a merged portrait pair (falling back to the main photo).
     * For a pair, render [OverlayLayout.forPortraitPair] so both photos get their fields.
     */
    fun targetItemForZone(zone: OverlayZone, holder: SliderItemViewHolder): SliderItem =
        when (zone) {
            OverlayZone.TOP_LEFT,
            OverlayZone.BOTTOM_LEFT,
            OverlayZone.BOTTOM_CENTER,
            -> holder.mainItem

            OverlayZone.TOP_RIGHT,
            OverlayZone.BOTTOM_RIGHT,
            -> holder.secondaryItem ?: holder.mainItem
        }

    suspend fun resolveZone(
        fields: List<OverlayField>,
        item: SliderItem,
        position: SlidePosition,
    ): List<ResolvedOverlayEntry> = fields.mapNotNull { field ->
        when (field.type) {
            MetaDataType.CLOCK -> ResolvedOverlayEntry.LiveClock(field)
            MetaDataType.SPACER -> ResolvedOverlayEntry.Spacer(field)
            else -> resolverFor(field.type).resolve(item, position)?.let { ResolvedOverlayEntry.TextValue(field, it) }
        }
    }.withoutLooseSpacers { it.field }
}
