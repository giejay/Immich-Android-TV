package nl.giejay.android.tv.immich.overlay

import android.content.Context
import android.view.View
import android.widget.TextView
import androidx.compose.ui.text.font.FontWeight
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_OVERLAY_LAYOUT
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_OVERLAY_LAYOUT
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_SHOW_DATE_TOP_LEFT
import nl.giejay.android.tv.immich.shared.prefs.SharedAppPreferences
import nl.giejay.mediaslider.model.MetaDataType
import nl.giejay.mediaslider.overlay.FieldSize
import nl.giejay.mediaslider.overlay.OverlayField
import nl.giejay.mediaslider.overlay.OverlayLayout
import nl.giejay.mediaslider.overlay.OverlayTextColor
import nl.giejay.mediaslider.overlay.OverlayZone
import nl.giejay.mediaslider.overlay.OverlayZoneRenderer
import nl.giejay.mediaslider.overlay.Readability
import nl.giejay.mediaslider.overlay.ResolvedOverlayEntry
import nl.giejay.mediaslider.overlay.SliderStyle
import nl.giejay.mediaslider.overlay.TextBrightness
import nl.giejay.mediaslider.view.SafeTextClock
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

class OverlayLayoutMigrationTest {

    @Test
    fun migratesLeftAndRightJsonListsMapsFontSizeDropsPaddingAndAddsTopLeftDate() {
        val leftJson = """
            [
              {"type":"ALBUM_NAME","align":"LEFT","fontSize":15,"padding":12},
              {"type":"PEOPLE","align":"LEFT","fontSize":20,"padding":8}
            ]
        """.trimIndent()
        val rightJson = """
            [
              {"type":"CLOCK","align":"RIGHT","fontSize":48,"padding":0},
              {"type":"CITY","align":"RIGHT","fontSize":28,"padding":6}
            ]
        """.trimIndent()

        val migrated = OverlayLayoutMigration.fromLegacyLists(
            leftJson = leftJson,
            rightJson = rightJson,
            fallbackRightFields = emptyList(),
            showDateTopLeft = true,
        )

        assertThat(migrated.fieldsIn(OverlayZone.TOP_LEFT)).containsExactly(
            OverlayField(MetaDataType.DATE, FieldSize.MEDIUM),
        )
        assertThat(migrated.fieldsIn(OverlayZone.BOTTOM_LEFT)).containsExactly(
            OverlayField(MetaDataType.ALBUM_NAME, FieldSize.SMALL),
            OverlayField(MetaDataType.PEOPLE, FieldSize.MEDIUM),
        ).inOrder()
        assertThat(migrated.fieldsIn(OverlayZone.BOTTOM_RIGHT)).containsExactly(
            OverlayField(MetaDataType.CLOCK, FieldSize.HEADLINE),
            OverlayField(MetaDataType.CITY, FieldSize.LARGE),
        ).inOrder()
    }

    @Test
    fun fallsBackToLegacyBooleanPrefsWhenNoStoredJsonExists() {
        val viewerFallback = OverlayLayoutMigration.buildViewerFallbackFields(
            OverlayLayoutMigration.LegacyViewerToggles(
                showDescription = false,
                showCity = true,
                showDate = true,
                showMediaCount = false,
                showDateTopLeft = false,
            ),
        )
        val layout = OverlayLayoutMigration.fromLegacyLists(
            leftJson = null,
            rightJson = null,
            fallbackRightFields = viewerFallback,
            showDateTopLeft = false,
        )

        assertThat(layout.zones.keys).containsExactly(OverlayZone.BOTTOM_RIGHT)
        assertThat(layout.fieldsIn(OverlayZone.BOTTOM_RIGHT)).containsExactly(
            OverlayField(MetaDataType.CITY, FieldSize.MEDIUM),
            OverlayField(MetaDataType.COUNTRY, FieldSize.MEDIUM),
            OverlayField(MetaDataType.DATE, FieldSize.MEDIUM),
        ).inOrder()
    }
}

@RunWith(RobolectricTestRunner::class)
class OverlayPrefsAndRendererRobolectricTest {

    @Test
    fun existingLayoutKeepsBoldThemeTextAndRoundTripsNewStyles() {
        val oldJson = """{"zones":{"TOP_RIGHT":[{"type":"CITY","size":"LARGE"}]},"readability":"GLASS"}"""
        val layout = SLIDER_OVERLAY_LAYOUT.fromPrefValue(oldJson)
        val city = layout.fieldsIn(OverlayZone.TOP_RIGHT).single()
        assertThat(city.type).isEqualTo(MetaDataType.CITY)
        assertThat(city.size).isEqualTo(FieldSize.LARGE)
        assertThat(city.bold).isTrue()
        assertThat(city.color).isEqualTo(OverlayTextColor.DEFAULT)
        assertThat(layout.hasShadow(city)).isFalse()
        assertThat(layout.textBrightness).isEqualTo(TextBrightness.FULL)
        assertThat(layout.readability).isEqualTo(Readability.GLASS)

        val edited = layout.copy(
            zones = mapOf(
                OverlayZone.TOP_RIGHT to listOf(
                    city.copy(bold = false, color = OverlayTextColor.SKY, shadow = true),
                    layout.newSpacer().copy(size = FieldSize.HEADLINE),
                    OverlayField(MetaDataType.DATE),
                ),
            ),
            textBrightness = TextBrightness.DIM,
        )
        val saved = SLIDER_OVERLAY_LAYOUT.toPrefValue(edited)
        assertThat(SLIDER_OVERLAY_LAYOUT.fromPrefValue(saved)).isEqualTo(edited)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun fieldsKeepIndependentTextStylesWhenTheLiveClockIsReused() {
        val renderer = OverlayZoneRenderer(ApplicationProvider.getApplicationContext())
        val zone = OverlayZone.BOTTOM_RIGHT
        val layout = OverlayLayout(readability = Readability.GLASS, textBrightness = TextBrightness.SOFT)
        val style = SliderStyle(primaryTextColor = 0xC8FAC896.toInt())
        val clock = OverlayField(MetaDataType.CLOCK)
        val city = OverlayField(MetaDataType.CITY, bold = false)
        val entries = listOf(
            ResolvedOverlayEntry.LiveClock(clock),
            ResolvedOverlayEntry.TextValue(city, "Amsterdam"),
        )
        renderer.renderZone(zone, entries, layout, style)
        val views = renderer.zoneView(zone)
        val clockView = views.getChildAt(0) as SafeTextClock
        val cityView = views.getChildAt(1) as TextView
        assertThat(clockView.currentTextColor).isEqualTo(0xC8C8A078.toInt())
        assertThat(clockView.typeface.isBold).isTrue()
        assertThat(cityView.currentTextColor).isEqualTo(clockView.currentTextColor)
        assertThat(cityView.typeface.isBold).isFalse()
        assertThat(cityView.typeface.weight).isEqualTo(FontWeight.Normal.weight)

        renderer.clearDynamicText()
        val regularClock = ResolvedOverlayEntry.LiveClock(clock.copy(bold = false))
        renderer.renderZone(zone, listOf(regularClock), layout.copy(textBrightness = TextBrightness.DIM), style)
        assertThat(views.getChildAt(0)).isSameInstanceAs(clockView)
        assertThat(clockView.currentTextColor).isEqualTo(0xC896785A.toInt())
        assertThat(clockView.typeface.isBold).isFalse()
        assertThat(views.background).isNotNull()
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun rendersTheColorAndShadowOfEachFieldAndTheHeightOfASpacer() {
        val renderer = OverlayZoneRenderer(ApplicationProvider.getApplicationContext())
        val zone = OverlayZone.BOTTOM_RIGHT
        val layout = OverlayLayout(readability = Readability.GLASS, textBrightness = TextBrightness.DIM)
        val clock = OverlayField(MetaDataType.CLOCK)
        val spacer = OverlayField(MetaDataType.SPACER, FieldSize.LARGE, number = 1)
        val album = OverlayField(MetaDataType.ALBUM_NAME, color = OverlayTextColor.PALE_YELLOW, shadow = true)
        val entries = listOf(
            ResolvedOverlayEntry.LiveClock(clock),
            ResolvedOverlayEntry.Spacer(spacer),
            ResolvedOverlayEntry.TextValue(album, "Italy"),
        )
        renderer.renderZone(zone, entries, layout)
        // The next photo has the same clock, and must not get a second spacer.
        renderer.renderZone(zone, entries, layout)

        val views = renderer.zoneView(zone)
        assertThat(views.childCount).isEqualTo(3)
        val clockView = views.getChildAt(0) as SafeTextClock
        val albumView = views.getChildAt(2) as TextView
        val density = views.resources.displayMetrics.density
        assertThat(views.getChildAt(1).layoutParams.height).isEqualTo((FieldSize.LARGE.spacerDp * density).toInt())
        assertThat(albumView.currentTextColor).isEqualTo(0xFF999064.toInt())
        assertThat(albumView.shadowRadius).isGreaterThan(0f)
        assertThat(clockView.shadowRadius).isEqualTo(0f)

        renderer.clearDynamicText()
        assertThat(views.childCount).isEqualTo(1)
    }

    @Test
    fun jsonPrefMigratesFromLegacySharedPreferencesWithoutDeletingOldKeys() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("overlay_migration_test", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        val legacyRightJson = """[{"type":"DESCRIPTION","align":"RIGHT","fontSize":18,"padding":4}]"""
        prefs.edit()
            .putString("meta_data_VIEWER_RIGHT", legacyRightJson)
            .putBoolean(SLIDER_SHOW_DATE_TOP_LEFT.key(), true)
            .commit()

        val appPrefs = SharedAppPreferences(prefs)
        val migrated = appPrefs.get(SLIDER_OVERLAY_LAYOUT)

        assertThat(migrated.fieldsIn(OverlayZone.TOP_LEFT))
            .containsExactly(OverlayField(MetaDataType.DATE, FieldSize.MEDIUM))
        assertThat(migrated.fieldsIn(OverlayZone.BOTTOM_RIGHT))
            .containsExactly(OverlayField(MetaDataType.DESCRIPTION, FieldSize.MEDIUM))
        assertThat(prefs.contains(SLIDER_OVERLAY_LAYOUT.key())).isTrue()
        // Old keys must stay untouched for one release so a downgrade still works.
        assertThat(prefs.getString("meta_data_VIEWER_RIGHT", null)).isEqualTo(legacyRightJson)

        val screensaverDefault = appPrefs.get(SCREENSAVER_OVERLAY_LAYOUT)
        assertThat(screensaverDefault.fieldsIn(OverlayZone.BOTTOM_RIGHT).first().type)
            .isEqualTo(MetaDataType.CLOCK)
    }

    @Test
    fun overlayZoneRendererMountsClockAndTextViewsWithReadabilityTreatment() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val renderer = OverlayZoneRenderer(context)
        val layout = OverlayLayout(readability = Readability.GLASS)

        renderer.renderZone(
            zone = OverlayZone.BOTTOM_RIGHT,
            entries = listOf(
                ResolvedOverlayEntry.LiveClock(OverlayField(MetaDataType.CLOCK, FieldSize.HEADLINE)),
                ResolvedOverlayEntry.TextValue(OverlayField(MetaDataType.CITY, FieldSize.MEDIUM), "Amsterdam"),
            ),
            layout = layout,
        )

        val zoneView = renderer.zoneView(OverlayZone.BOTTOM_RIGHT)
        assertThat(zoneView.visibility).isEqualTo(View.VISIBLE)
        assertThat(zoneView.background).isNotNull()
        assertThat(zoneView.childCount).isEqualTo(2)
        assertThat(zoneView.getChildAt(0)).isInstanceOf(SafeTextClock::class.java)
        assertThat((zoneView.getChildAt(1) as TextView).text.toString()).isEqualTo("Amsterdam")
    }
}
