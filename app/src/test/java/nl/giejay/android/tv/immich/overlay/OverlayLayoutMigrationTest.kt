package nl.giejay.android.tv.immich.overlay

import android.content.Context
import android.view.View
import android.widget.TextView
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
import nl.giejay.mediaslider.overlay.OverlayZone
import nl.giejay.mediaslider.overlay.OverlayZoneRenderer
import nl.giejay.mediaslider.overlay.Readability
import nl.giejay.mediaslider.overlay.ResolvedOverlayEntry
import nl.giejay.mediaslider.view.SafeTextClock
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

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
