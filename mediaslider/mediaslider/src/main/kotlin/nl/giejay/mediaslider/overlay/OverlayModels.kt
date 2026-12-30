package nl.giejay.mediaslider.overlay

import android.graphics.Color
import androidx.annotation.ColorInt
import kotlinx.serialization.Serializable
import nl.giejay.mediaslider.model.MetaDataType
import kotlin.math.roundToInt

private const val SMALL_TEXT_SP = 14f
private const val MEDIUM_TEXT_SP = 18f
private const val LARGE_TEXT_SP = 26f
private const val HEADLINE_TEXT_SP = 44f
private const val SMALL_SPACER_DP = 8
private const val MEDIUM_SPACER_DP = 16
private const val LARGE_SPACER_DP = 32
private const val HEADLINE_SPACER_DP = 64
private const val SCALE_SMALL = 0.85f
private const val SCALE_MEDIUM = 1.0f
private const val SCALE_LARGE = 1.2f
private const val SCALE_XLARGE = 1.45f
private const val SMALL_FONT_MAX_SP = 16
private const val MEDIUM_FONT_MAX_SP = 20
private const val LARGE_FONT_MAX_SP = 32
private const val BRIGHTNESS_SOFT = 0.8f
private const val BRIGHTNESS_DIM = 0.6f

/** Five screen regions where photo metadata fields can be placed. */
@Serializable
enum class OverlayZone {
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_CENTER,
    BOTTOM_RIGHT,
}

/** Semantic size tiers: the font size of a text field, or the height of a spacer. */
@Serializable
enum class FieldSize(val sp: Float, val spacerDp: Int) {
    SMALL(SMALL_TEXT_SP, SMALL_SPACER_DP),
    MEDIUM(MEDIUM_TEXT_SP, MEDIUM_SPACER_DP),
    LARGE(LARGE_TEXT_SP, LARGE_SPACER_DP),
    HEADLINE(HEADLINE_TEXT_SP, HEADLINE_SPACER_DP),
    ;

    companion object {
        fun fromLegacyFontSize(fontSize: Int): FieldSize = when {
            fontSize <= SMALL_FONT_MAX_SP -> SMALL
            fontSize <= MEDIUM_FONT_MAX_SP -> MEDIUM
            fontSize <= LARGE_FONT_MAX_SP -> LARGE
            else -> HEADLINE
        }

        fun defaultFor(type: MetaDataType): FieldSize =
            if (type == MetaDataType.CLOCK) HEADLINE else MEDIUM
    }
}

/** Scale the theme's text colour without letting bright photos shine through the letters. */
@Serializable
enum class TextBrightness(val factor: Float) {
    DIM(BRIGHTNESS_DIM),
    SOFT(BRIGHTNESS_SOFT),
    FULL(1f),
    ;

    /** Darkens [color] itself. Its alpha stays the same, so the photo does not shine through the text. */
    @ColorInt
    fun applyTo(@ColorInt color: Int): Int = Color.argb(
        Color.alpha(color),
        (Color.red(color) * factor).roundToInt(),
        (Color.green(color) * factor).roundToInt(),
        (Color.blue(color) * factor).roundToInt(),
    )
}

/** Global multiplier applied to every field's [FieldSize]. */
@Serializable
enum class TextScale(val factor: Float) {
    S(SCALE_SMALL),
    M(SCALE_MEDIUM),
    L(SCALE_LARGE),
    XL(SCALE_XLARGE),
}

/** Background/contrast treatment behind overlay text. */
@Serializable
enum class Readability {
    SHADOW,
    GLASS,
    NONE,
}

/** When the photo overlay is shown during playback. */
@Serializable
enum class OverlayVisibility {
    ALWAYS,
    ON_PAUSE,
    NEVER,
}

/**
 * Single metadata field or spacer placed inside an [OverlayZone].
 *
 * @property shadow null follows the [Readability] of the layout.
 * @property number tells the spacers of a layout apart; 0 for every other field.
 */
@Serializable
data class OverlayField(
    val type: MetaDataType,
    val size: FieldSize = FieldSize.defaultFor(type),
    val bold: Boolean = true,
    val color: OverlayTextColor = OverlayTextColor.DEFAULT,
    val shadow: Boolean? = null,
    val number: Int = 0,
) {
    val isSpacer: Boolean
        get() = type == MetaDataType.SPACER

    /** Identifies this field within its layout. */
    val key: String
        get() = if (isSpacer) "${type.name}_$number" else type.name
}

/** Complete zone-based photo overlay configuration for slideshow or screensaver. */
@Serializable
data class OverlayLayout(
    val zones: Map<OverlayZone, List<OverlayField>> = emptyMap(),
    val textScale: TextScale = TextScale.M,
    val readability: Readability = Readability.SHADOW,
    val visibility: OverlayVisibility = OverlayVisibility.ALWAYS,
    val textBrightness: TextBrightness = TextBrightness.FULL,
) {
    val hasAnyFields: Boolean
        get() = visibility != OverlayVisibility.NEVER && zones.values.any { it.hasData() }

    val hasBottomFields: Boolean
        get() = listOf(OverlayZone.BOTTOM_LEFT, OverlayZone.BOTTOM_CENTER, OverlayZone.BOTTOM_RIGHT)
            .any { fieldsIn(it).hasData() }

    fun fieldsIn(zone: OverlayZone): List<OverlayField> = zones[zone].orEmpty()

    fun withoutField(type: MetaDataType): OverlayLayout = without { it.type == type }

    fun withoutField(field: OverlayField): OverlayLayout = without { it.key == field.key }

    /** A new spacer for this layout, with a number that no other spacer has. */
    fun newSpacer(): OverlayField {
        val highestNumber = zones.values.flatten().maxOfOrNull { it.number } ?: 0
        return OverlayField(MetaDataType.SPACER, number = highestNumber + 1)
    }

    fun hasShadow(field: OverlayField): Boolean = field.shadow ?: (readability == Readability.SHADOW)

    /** Turns the shadow of [field] on or off; back at the layout's own setting it follows that again. */
    fun toggleShadow(field: OverlayField): OverlayField {
        val shadow = !hasShadow(field)
        val layoutShadow = readability == Readability.SHADOW
        // Null instead of the same value as the layout, so that the field follows a later change of readability.
        return field.copy(shadow = shadow.takeIf { it != layoutShadow })
    }

    private fun without(predicate: (OverlayField) -> Boolean): OverlayLayout =
        copy(zones = zones.mapValues { (_, fields) -> fields.filterNot(predicate) }.filterValues { it.isNotEmpty() })
}

private fun List<OverlayField>.hasData(): Boolean = any { !it.isSpacer }

/** Current slide index and total item count for resolving positional fields like [MetaDataType.MEDIA_COUNT]. */
data class SlidePosition(
    val index: Int,
    val totalCount: Int,
) {
    /** How far this slide is through the collection; the last one is 1. */
    val fraction: Float
        get() = if (totalCount <= 0) 0f else (index + 1).coerceIn(1, totalCount).toFloat() / totalCount
}
