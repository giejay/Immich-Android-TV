package nl.giejay.android.tv.immich.timeline

import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import com.github.takahirom.roborazzi.captureRoboImage
import com.google.common.truth.Truth.assertThat
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.Memory
import nl.giejay.android.tv.immich.api.model.MemoryData
import nl.giejay.android.tv.immich.api.model.TimeBucketSummary
import nl.giejay.android.tv.immich.api.model.TimelineAsset
import nl.giejay.android.tv.immich.home.HOME_OVERVIEW_ID
import nl.giejay.android.tv.immich.home.HomeSection
import nl.giejay.android.tv.immich.shared.prefs.NavPosition
import nl.giejay.android.tv.immich.ui.shell.AppScaffold
import nl.giejay.android.tv.immich.ui.theme.ImmichTvTheme
import nl.giejay.android.tv.immich.ui.theme.NavDestination
import nl.giejay.android.tv.immich.ui.theme.ThemeRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.Year
import java.util.Date

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TimelineScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun asset(id: String, createdAt: String, isFavorite: Boolean = false, duration: String? = null) =
        TimelineAsset(
            id = id,
            ratio = 1.5,
            isFavorite = isFavorite,
            isImage = duration == null,
            thumbhash = null,
            fileCreatedAt = OffsetDateTime.parse(createdAt),
            localOffsetHours = 0.0,
            duration = duration,
        )

    private fun fixtureState(): TimelineUiState {
        val dayOne = TimelineDay(
            dayKey = "2026-07-04",
            date = LocalDate.of(2026, 7, 4),
            assets = listOf(
                asset("a1", "2026-07-04T15:00:00Z", isFavorite = true),
                asset("a2", "2026-07-04T12:00:00Z", duration = "14500"),
                asset("a3", "2026-07-04T09:00:00Z"),
            ),
        )
        val dayTwo = TimelineDay(
            dayKey = "2026-06-15",
            date = LocalDate.of(2026, 6, 15),
            assets = listOf(
                asset("b1", "2026-06-15T18:00:00Z"),
                asset("b2", "2026-06-15T10:00:00Z"),
            ),
        )
        val mosaic = TimelineMosaicLayoutEngine.layout(
            days = listOf(dayOne, dayTwo),
            contentWidthPx = 760,
            rowHeightPx = 145,
            gapPx = 6,
            dayLabel = { day ->
                val month = day.date.month.name.lowercase().replaceFirstChar(Char::uppercase)
                "${day.date.dayOfMonth} $month"
            },
        )
        val memories = TimelineMosaicItem.MemoriesRow(
            listOf(
                Memory(
                    id = "mem-1",
                    type = "on_this_day",
                    memoryAt = Date(),
                    data = MemoryData(year = Year.now().value - 3),
                    assets = listOf(Asset(id = "m1", type = "IMAGE")),
                ),
            ),
        )
        return TimelineUiState(
            buckets = listOf(
                TimeBucketSummary("2026-07-01", 3),
                TimeBucketSummary("2026-06-01", 2),
                TimeBucketSummary("2025-12-01", 5),
            ),
            items = listOf(memories) + mosaic,
            neighbors = TimelineMosaicLayoutEngine.buildFocusNeighbors(mosaic),
            days = listOf(dayOne, dayTwo),
            activeMonthKey = "2026-07-01",
            isLoading = false,
        )
    }

    @Test
    fun timelineScreenRendersBentoAndMatchesRoborazziBaseline() {
        val state = fixtureState()
        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve()) {
                AppScaffold(
                    destinations = listOf(
                        NavDestination(HOME_OVERVIEW_ID, nl.giejay.android.tv.immich.R.string.home_overview),
                        NavDestination(HomeSection.TIMELINE.name, nl.giejay.android.tv.immich.R.string.timeline),
                    ),
                    selectedId = HomeSection.TIMELINE.name,
                    navPosition = NavPosition.LEFT,
                    onSelect = {},
                ) {
                    TimelineScreen(
                        state = state,
                        onAction = {},
                        onOpenAsset = {},
                        onOpenMemory = {},
                    )
                }
            }
        }

        composeRule.onNodeWithTag("timeline_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("timeline_memories_row").assertIsDisplayed()
        composeRule.onNodeWithTag("timeline_scrubber").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage(File("src/test/screenshots/bento_timeline.png"))
    }

    @Test
    fun partnerHeaderEmptyAndErrorRetryStatesWork() {
        val actions = mutableListOf<TimelineAction>()
        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve()) {
                TimelineScreen(
                    state = TimelineUiState(partnerName = "Alice", isLoading = false, errorMessage = "Offline"),
                    onAction = { actions += it },
                    onOpenAsset = {},
                    onOpenMemory = {},
                )
            }
        }

        composeRule.onNodeWithTag("timeline_partner_header").assertIsDisplayed()
        composeRule.onNodeWithText("Alice").assertIsDisplayed()
        composeRule.onNodeWithText("Retry").performClick()

        assertThat(actions).contains(TimelineAction.Refresh)
    }

    @Test
    fun scrubberPreviewMovesWithDpadAndCommitsOnCenterOrLeft() {
        val actions = mutableListOf<TimelineAction>()
        val state = fixtureState()
        lateinit var inputModeManager: InputModeManager

        composeRule.setContent {
            inputModeManager = LocalInputModeManager.current
            ImmichTvTheme(theme = ThemeRegistry.resolve()) {
                TimelineScreen(
                    state = state,
                    onAction = { actions += it },
                    onOpenAsset = {},
                    onOpenMemory = {},
                )
            }
        }

        composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        composeRule.onNodeWithTag("timeline_scrubber").performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.onNodeWithTag("timeline_scrubber").assertIsFocused()

        composeRule.onNodeWithTag("timeline_scrubber").performKeyInput {
            pressKey(Key.DirectionDown)
            pressKey(Key.DirectionCenter)
        }
        composeRule.onNodeWithTag("timeline_scrubber").assertIsFocused()

        composeRule.onNodeWithTag("timeline_scrubber").performKeyInput {
            pressKey(Key.DirectionDown)
            pressKey(Key.DirectionLeft)
        }

        assertThat(actions).containsAtLeast(
            TimelineAction.JumpToMonth("2026-06-01", focusMosaic = false),
            TimelineAction.JumpToMonth("2025-12-01", focusMosaic = true),
        ).inOrder()
    }

    @Test
    fun scrubberLeftWithoutMovingReturnsFocusDirectlyToMosaic() {
        val actions = mutableListOf<TimelineAction>()
        val state = fixtureState()
        lateinit var inputModeManager: InputModeManager

        composeRule.setContent {
            inputModeManager = LocalInputModeManager.current
            ImmichTvTheme(theme = ThemeRegistry.resolve()) {
                TimelineScreen(
                    state = state,
                    onAction = { actions += it },
                    onOpenAsset = {},
                    onOpenMemory = {},
                )
            }
        }

        composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        composeRule.onNodeWithTag("timeline_scrubber").performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.onNodeWithTag("timeline_scrubber").assertIsFocused()

        composeRule.onNodeWithTag("timeline_scrubber").performKeyInput { pressKey(Key.DirectionLeft) }

        composeRule.onNodeWithTag("timeline_cell_a1").assertIsFocused()
        assertThat(actions.filterIsInstance<TimelineAction.JumpToMonth>()).isEmpty()
    }
}
