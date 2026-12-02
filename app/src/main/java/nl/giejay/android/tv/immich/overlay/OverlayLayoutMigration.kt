package nl.giejay.android.tv.immich.overlay

import android.content.SharedPreferences
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import nl.giejay.android.tv.immich.shared.prefs.MetaDataScreen
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_SHOW_ALBUM_NAME
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_SHOW_CLOCK
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_SHOW_DATE
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_SHOW_DATE_TOP_LEFT
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_SHOW_DESCRIPTION
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_SHOW_CITY
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_SHOW_DATE
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_SHOW_DATE_TOP_LEFT
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_SHOW_DESCRIPTION
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_SHOW_MEDIA_COUNT
import nl.giejay.mediaslider.model.MetaDataType
import nl.giejay.mediaslider.overlay.FieldSize
import nl.giejay.mediaslider.overlay.OverlayField
import nl.giejay.mediaslider.overlay.OverlayLayout
import nl.giejay.mediaslider.overlay.OverlayZone

/**
 * Pure, unit-tested migration from legacy `meta_data_<SCREEN>_LEFT/RIGHT` JSON and boolean flags
 * into the zone-based [OverlayLayout] model (P5 / ADR 0004).
 *
 * Legacy keys are intentionally left untouched so a one-release downgrade still works.
 */
object OverlayLayoutMigration {

    data class LegacyViewerToggles(
        val showDescription: Boolean = true,
        val showCity: Boolean = true,
        val showDate: Boolean = false,
        val showMediaCount: Boolean = true,
        val showDateTopLeft: Boolean = true,
    )

    data class LegacyScreensaverToggles(
        val showClock: Boolean = true,
        val showDescription: Boolean = true,
        val showAlbumName: Boolean = true,
        val showDate: Boolean = true,
        val showDateTopLeft: Boolean = false,
    )

    fun defaultViewerLayout(): OverlayLayout =
        fromLegacyLists(
            leftJson = null,
            rightJson = null,
            fallbackRightFields = buildViewerFallbackFields(LegacyViewerToggles()),
            showDateTopLeft = LegacyViewerToggles().showDateTopLeft,
        )

    fun defaultScreensaverLayout(): OverlayLayout =
        fromLegacyLists(
            leftJson = null,
            rightJson = null,
            fallbackRightFields = buildScreensaverFallbackFields(LegacyScreensaverToggles()),
            showDateTopLeft = LegacyScreensaverToggles().showDateTopLeft,
        )

    fun migrateViewer(prefs: SharedPreferences): OverlayLayout {
        val leftKey = legacyKey(MetaDataScreen.VIEWER, "LEFT")
        val rightKey = legacyKey(MetaDataScreen.VIEWER, "RIGHT")
        val hasStoredJson = prefs.contains(leftKey) || prefs.contains(rightKey)
        val toggles = LegacyViewerToggles(
            showDescription = SLIDER_SHOW_DESCRIPTION.getValue(prefs),
            showCity = SLIDER_SHOW_CITY.getValue(prefs),
            showDate = SLIDER_SHOW_DATE.getValue(prefs),
            showMediaCount = SLIDER_SHOW_MEDIA_COUNT.getValue(prefs),
            showDateTopLeft = SLIDER_SHOW_DATE_TOP_LEFT.getValue(prefs),
        )
        return fromLegacyLists(
            leftJson = if (hasStoredJson) prefs.getString(leftKey, "[]") else null,
            rightJson = if (hasStoredJson) prefs.getString(rightKey, "[]") else null,
            fallbackRightFields = buildViewerFallbackFields(toggles),
            showDateTopLeft = toggles.showDateTopLeft,
        )
    }

    fun migrateScreensaver(prefs: SharedPreferences): OverlayLayout {
        val leftKey = legacyKey(MetaDataScreen.SCREENSAVER, "LEFT")
        val rightKey = legacyKey(MetaDataScreen.SCREENSAVER, "RIGHT")
        val hasStoredJson = prefs.contains(leftKey) || prefs.contains(rightKey)
        val toggles = LegacyScreensaverToggles(
            showClock = SCREENSAVER_SHOW_CLOCK.getValue(prefs),
            showDescription = SCREENSAVER_SHOW_DESCRIPTION.getValue(prefs),
            showAlbumName = SCREENSAVER_SHOW_ALBUM_NAME.getValue(prefs),
            showDate = SCREENSAVER_SHOW_DATE.getValue(prefs),
            showDateTopLeft = SCREENSAVER_SHOW_DATE_TOP_LEFT.getValue(prefs),
        )
        return fromLegacyLists(
            leftJson = if (hasStoredJson) prefs.getString(leftKey, "[]") else null,
            rightJson = if (hasStoredJson) prefs.getString(rightKey, "[]") else null,
            fallbackRightFields = buildScreensaverFallbackFields(toggles),
            showDateTopLeft = toggles.showDateTopLeft,
        )
    }

    fun fromLegacyLists(
        leftJson: String?,
        rightJson: String?,
        fallbackRightFields: List<OverlayField>,
        showDateTopLeft: Boolean,
    ): OverlayLayout {
        val hasStoredLists = leftJson != null || rightJson != null
        val bottomLeft = if (hasStoredLists) parseLegacyList(leftJson.orEmpty()) else emptyList()
        val bottomRight = if (hasStoredLists) parseLegacyList(rightJson.orEmpty()) else fallbackRightFields
        val topLeft = if (showDateTopLeft) {
            listOf(OverlayField(MetaDataType.DATE, FieldSize.MEDIUM))
        } else {
            emptyList()
        }

        val zones = buildMap {
            if (topLeft.isNotEmpty()) put(OverlayZone.TOP_LEFT, topLeft)
            if (bottomLeft.isNotEmpty()) put(OverlayZone.BOTTOM_LEFT, bottomLeft)
            if (bottomRight.isNotEmpty()) put(OverlayZone.BOTTOM_RIGHT, bottomRight)
        }
        return OverlayLayout(zones = zones)
    }

    /** Parses legacy Gson-serialized `List<MetaDataItem>` JSON using `kotlinx.serialization.json`. */
    fun parseLegacyList(rawJson: String): List<OverlayField> {
        val array = rawJson.takeIf { it.isNotBlank() }
            ?.let { runCatching { Json.parseToJsonElement(it) }.getOrNull() as? JsonArray }
            ?: return emptyList()
        return array.mapNotNull { entry ->
            val obj = runCatching { entry.jsonObject }.getOrNull() ?: return@mapNotNull null
            val typeName = obj["type"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val type = MetaDataType.entries.find { it.name == typeName } ?: return@mapNotNull null
            val fontSize = obj["fontSize"]?.jsonPrimitive?.intOrNull ?: type.defaultFontSize
            OverlayField(
                type = type,
                size = FieldSize.fromLegacyFontSize(fontSize),
            )
        }
    }

    fun buildViewerFallbackFields(toggles: LegacyViewerToggles): List<OverlayField> = buildList {
        if (toggles.showDescription) {
            add(OverlayField(MetaDataType.DESCRIPTION, FieldSize.MEDIUM))
        }
        if (toggles.showCity) {
            add(OverlayField(MetaDataType.CITY, FieldSize.MEDIUM))
            add(OverlayField(MetaDataType.COUNTRY, FieldSize.MEDIUM))
        }
        if (toggles.showDate) {
            add(OverlayField(MetaDataType.DATE, FieldSize.MEDIUM))
        }
        if (toggles.showMediaCount) {
            add(OverlayField(MetaDataType.MEDIA_COUNT, FieldSize.MEDIUM))
        }
    }

    fun buildScreensaverFallbackFields(toggles: LegacyScreensaverToggles): List<OverlayField> = buildList {
        if (toggles.showClock) {
            add(OverlayField(MetaDataType.CLOCK, FieldSize.HEADLINE))
        }
        if (toggles.showDescription) {
            add(OverlayField(MetaDataType.DESCRIPTION, FieldSize.MEDIUM))
            add(OverlayField(MetaDataType.CITY, FieldSize.MEDIUM))
            add(OverlayField(MetaDataType.COUNTRY, FieldSize.MEDIUM))
        }
        if (toggles.showAlbumName) {
            add(OverlayField(MetaDataType.ALBUM_NAME, FieldSize.MEDIUM))
        }
        if (toggles.showDate) {
            add(OverlayField(MetaDataType.DATE, FieldSize.MEDIUM))
        }
    }

    private fun legacyKey(screen: MetaDataScreen, align: String): String =
        "meta_data_${screen}_${align}"
}
