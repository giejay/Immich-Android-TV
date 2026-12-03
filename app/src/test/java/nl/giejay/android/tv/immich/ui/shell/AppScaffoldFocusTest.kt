package nl.giejay.android.tv.immich.ui.shell

import android.view.KeyEvent
import android.view.View
import android.widget.LinearLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.leanback.widget.ArrayObjectAdapter
import androidx.leanback.widget.FocusHighlight
import androidx.leanback.widget.VerticalGridPresenter
import androidx.leanback.widget.VerticalGridView
import com.google.common.truth.Truth.assertThat
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.card.Card
import nl.giejay.android.tv.immich.card.CardPresenter
import nl.giejay.android.tv.immich.home.HOME_OVERVIEW_ID
import nl.giejay.android.tv.immich.home.HomeSection
import nl.giejay.android.tv.immich.shared.prefs.NavPosition
import nl.giejay.android.tv.immich.ui.components.tvSelectable
import nl.giejay.android.tv.immich.ui.theme.AccentPreset
import nl.giejay.android.tv.immich.ui.theme.ImmichTvTheme
import nl.giejay.android.tv.immich.ui.theme.NavDestination
import nl.giejay.android.tv.immich.ui.theme.ThemeId
import nl.giejay.android.tv.immich.ui.theme.ThemeRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class AppScaffoldFocusTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun destinations(): List<NavDestination> = listOf(
        NavDestination(HOME_OVERVIEW_ID, R.string.home_overview),
        NavDestination(HomeSection.ALBUMS.name, R.string.albums),
        NavDestination(HomeSection.PEOPLE.name, R.string.people),
        NavDestination(HomeSection.RECENT.name, R.string.recent),
        NavDestination(HomeSection.PHOTOS.name, R.string.photos),
        NavDestination(HomeSection.RANDOM.name, R.string.random),
        NavDestination(HomeSection.SETTINGS.name, R.string.settings),
    )

    @Test
    fun pressingLeftFromContentFocusesSelectedNavItemAndAllowsMovingWithinRail() {
        val contentRequester = FocusRequester()
        lateinit var focusManager: FocusManager
        lateinit var inputModeManager: InputModeManager
        composeRule.setContent {
            focusManager = LocalFocusManager.current
            inputModeManager = LocalInputModeManager.current
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                AppScaffold(
                    destinations = destinations(),
                    selectedId = HomeSection.PEOPLE.name,
                    navPosition = NavPosition.LEFT,
                    onSelect = {},
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .padding(start = 24.dp)
                                .size(120.dp)
                                .focusRequester(contentRequester)
                                .testTag("content_item")
                                .tvSelectable(onClick = {}),
                        )
                    }
                }
            }
        }

        composeRule.runOnIdle {
            inputModeManager.requestInputMode(InputMode.Keyboard)
            contentRequester.requestFocus()
        }
        composeRule.onNodeWithTag("content_item").assertIsFocused()

        composeRule.runOnIdle { focusManager.moveFocus(FocusDirection.Left) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_item_${HomeSection.PEOPLE.name}").assertIsFocused()

        // Moving down inside the rail should move to RECENT, not stay stuck on PEOPLE
        composeRule.runOnIdle { focusManager.moveFocus(FocusDirection.Down) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_item_${HomeSection.RECENT.name}").assertIsFocused()
    }

    @Test
    fun pressingRightFromContentFocusesSelectedNavItemWhenRailIsOnRight() {
        val contentRequester = FocusRequester()
        lateinit var focusManager: FocusManager
        lateinit var inputModeManager: InputModeManager
        composeRule.setContent {
            focusManager = LocalFocusManager.current
            inputModeManager = LocalInputModeManager.current
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                AppScaffold(
                    destinations = destinations(),
                    selectedId = HomeSection.ALBUMS.name,
                    navPosition = NavPosition.RIGHT,
                    onSelect = {},
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 24.dp, bottom = 24.dp)
                                .size(120.dp)
                                .focusRequester(contentRequester)
                                .testTag("content_item")
                                .tvSelectable(onClick = {}),
                        )
                    }
                }
            }
        }

        composeRule.runOnIdle {
            inputModeManager.requestInputMode(InputMode.Keyboard)
            contentRequester.requestFocus()
        }
        composeRule.onNodeWithTag("content_item").assertIsFocused()

        composeRule.runOnIdle { focusManager.moveFocus(FocusDirection.Right) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_item_${HomeSection.ALBUMS.name}").assertIsFocused()
    }

    @Test
    fun pressingUpFromContentFocusesSelectedNavItemWhenNavIsOnTop() {
        val contentRequester = FocusRequester()
        lateinit var focusManager: FocusManager
        lateinit var inputModeManager: InputModeManager
        composeRule.setContent {
            focusManager = LocalFocusManager.current
            inputModeManager = LocalInputModeManager.current
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                AppScaffold(
                    destinations = destinations(),
                    selectedId = HomeSection.PHOTOS.name,
                    navPosition = NavPosition.TOP,
                    onSelect = {},
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(start = 24.dp, top = 24.dp)
                                .size(120.dp)
                                .focusRequester(contentRequester)
                                .testTag("content_item")
                                .tvSelectable(onClick = {}),
                        )
                    }
                }
            }
        }

        composeRule.runOnIdle {
            inputModeManager.requestInputMode(InputMode.Keyboard)
            contentRequester.requestFocus()
        }
        composeRule.onNodeWithTag("content_item").assertIsFocused()

        composeRule.runOnIdle { focusManager.moveFocus(FocusDirection.Up) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_item_${HomeSection.PHOTOS.name}").assertIsFocused()
    }

    @Test
    fun pressingLeftFromFourthColumnInVerticalGridMovesToThirdColumn() {
        var gridView: VerticalGridView? = null
        lateinit var inputModeManager: InputModeManager
        val presenter = VerticalGridPresenter(FocusHighlight.ZOOM_FACTOR_SMALL).apply {
            numberOfColumns = 4
        }
        composeRule.setContent {
            inputModeManager = LocalInputModeManager.current
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                AppScaffold(
                    destinations = destinations(),
                    selectedId = HomeSection.ALBUMS.name,
                    navPosition = NavPosition.LEFT,
                    onSelect = {},
                ) {
                    AndroidView(
                        factory = { ctx ->
                            val container = FocusPreservingHost(ctx)
                            val vh = presenter.onCreateViewHolder(container)
                            container.addView(vh.view)
                            val adapter = ArrayObjectAdapter(CardPresenter(ctx))
                            repeat(8) { idx ->
                                adapter.add(Card("Album $idx", "", "id-$idx", null, null))
                            }
                            presenter.onBindViewHolder(vh, adapter)
                            gridView = vh.gridView
                            container
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        composeRule.waitForIdle()
        val gv = requireNotNull(gridView)
        composeRule.runOnUiThread {
            inputModeManager.requestInputMode(InputMode.Keyboard)
            gv.selectedPosition = 3
            gv.findViewHolderForAdapterPosition(3)?.itemView?.requestFocus()
        }
        composeRule.waitForIdle()

        val focusedBefore = gv.findFocus()
        assertThat(focusedBefore).isNotNull()
        val itemBefore = gv.findContainingItemView(focusedBefore!!)!!
        assertThat(gv.getChildAdapterPosition(itemBefore)).isEqualTo(3)

        composeRule.runOnUiThread {
            val root = gv.rootView
            root.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_LEFT))
            root.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_LEFT))
        }
        composeRule.waitForIdle()

        val focusedAfter = gv.findFocus()
        assertThat(focusedAfter).isNotNull()
        val itemAfter = gv.findContainingItemView(focusedAfter!!)!!
        assertThat(gv.getChildAdapterPosition(itemAfter)).isEqualTo(2)
    }

    @Test
    fun focusPreservingHostConsumesInternalDirectionalMoveAndAllowsBoundaryExit() {
        var host: FocusPreservingHost? = null
        var first: View? = null
        var second: View? = null
        composeRule.setContent {
            AndroidView(
                factory = { ctx ->
                    FocusPreservingHost(ctx).also { container ->
                        val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
                        val v1 = View(ctx).apply { isFocusable = true; isFocusableInTouchMode = true }
                        val v2 = View(ctx).apply { isFocusable = true; isFocusableInTouchMode = true }
                        row.addView(v1, LinearLayout.LayoutParams(100, 100))
                        row.addView(v2, LinearLayout.LayoutParams(100, 100))
                        container.addView(row)
                        host = container
                        first = v1
                        second = v2
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
        composeRule.waitForIdle()
        val container = requireNotNull(host)
        val leftView = requireNotNull(first)
        val rightView = requireNotNull(second)

        composeRule.runOnUiThread {
            rightView.requestFocus()
            assertThat(rightView.isFocused).isTrue()

            // Internal move from rightView -> leftView is consumed by FocusPreservingHost
            val internalHandled = container.dispatchKeyEvent(
                KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_LEFT),
            )
            assertThat(internalHandled).isTrue()
            assertThat(leftView.isFocused).isTrue()

            // Boundary move from leftView -> outside is NOT consumed so Compose can move to NavRail
            val boundaryHandled = container.dispatchKeyEvent(
                KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_LEFT),
            )
            assertThat(boundaryHandled).isFalse()

            // KeyUp is never intercepted
            val keyUpHandled = container.dispatchKeyEvent(
                KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_RIGHT),
            )
            assertThat(keyUpHandled).isFalse()
        }
    }

    @Test
    fun focusPreservingHostReturnsFocusToTheViewFocusedLastWhenEnteredFromOutside() {
        var host: FocusPreservingHost? = null
        var outside: View? = null
        var lower: View? = null
        composeRule.setContent {
            AndroidView(
                factory = { ctx ->
                    LinearLayout(ctx).apply {
                        orientation = LinearLayout.HORIZONTAL
                        val nav = View(ctx).apply { isFocusable = true; isFocusableInTouchMode = true }
                        val container = FocusPreservingHost(ctx)
                        val column = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
                        val top = View(ctx).apply { isFocusable = true; isFocusableInTouchMode = true }
                        val bottom = View(ctx).apply { isFocusable = true; isFocusableInTouchMode = true }
                        column.addView(top, LinearLayout.LayoutParams(100, 100))
                        column.addView(bottom, LinearLayout.LayoutParams(100, 100))
                        container.addView(column)
                        addView(nav, LinearLayout.LayoutParams(100, 100))
                        addView(container)
                        host = container
                        outside = nav
                        lower = bottom
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
        composeRule.waitForIdle()

        composeRule.runOnUiThread {
            requireNotNull(lower).requestFocus()
            requireNotNull(outside).requestFocus()
            assertThat(requireNotNull(outside).isFocused).isTrue()

            // Entering from the left would pick the nearest (top) view without the host's memory.
            assertThat(requireNotNull(host).requestFocus(View.FOCUS_RIGHT)).isTrue()
            assertThat(requireNotNull(lower).isFocused).isTrue()
        }
    }
}
