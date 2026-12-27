package nl.giejay.android.tv.immich.folders

import arrow.core.Either
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.coroutines.CoroutinesTestRule
import nl.giejay.android.tv.immich.shared.prefs.FakeAppPreferences
import nl.giejay.android.tv.immich.shared.prefs.HOST_NAME
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_LOAD_EDITED_PHOTO
import org.junit.Rule
import org.junit.Test
import java.util.Date

@OptIn(ExperimentalCoroutinesApi::class)
class FoldersViewModelTest {

    @get:Rule
    val coroutinesRule = CoroutinesTestRule()

    private class FakeFoldersRepository(
        var paths: Either<String, List<String>> = Either.Right(emptyList()),
        private val assets: Map<String, List<Asset>> = emptyMap(),
    ) : FoldersRepository {
        val loadedPaths = mutableListOf<String>()

        override suspend fun loadFolderPaths(): Either<String, List<String>> = paths

        override suspend fun loadAssets(fullPath: String): Either<String, List<Asset>> {
            loadedPaths += fullPath
            return Either.Right(assets[fullPath].orEmpty())
        }
    }

    private fun asset(id: String): Asset = Asset(
        id = id,
        type = "IMAGE",
        fileCreatedAt = Date(1_000),
        deviceAssetId = "$id.jpg",
    )

    private fun preferences() = FakeAppPreferences(
        mapOf(HOST_NAME.key() to "https://photos.example.com"),
    )

    @Test
    fun openingAFolderListsItsSubfoldersAndStepsUpBackToTheParent() = runTest {
        val repository = FakeFoldersRepository(Either.Right(listOf("/usr/a", "/usr/b")))
        val viewModel = FoldersViewModel(repository, preferences())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }
        advanceUntilIdle()

        val root = viewModel.uiState.value
        assertThat(root.subfolders.map { it.fullPath }).containsExactly("/usr")
        assertThat(root.breadcrumbs).isEmpty()

        viewModel.onAction(FoldersAction.OpenFolder("/usr"))
        val opened = viewModel.uiState.value
        assertThat(opened.currentPath).isEqualTo("/usr")
        assertThat(opened.breadcrumbs.map { it.path }).containsExactly("/usr")
        // The library root has no name; the screen substitutes "all folders" for it.
        assertThat(opened.parentName).isEmpty()
        assertThat(opened.subfolders.map { it.fullPath }).containsExactly("/usr/a", "/usr/b").inOrder()
        // Opening a level puts focus on its first subfolder, so drilling down needs no extra presses.
        assertThat(opened.focusRequest).isEqualTo(FolderFocusRequest(FolderFocusTarget.Row("/usr/a")))

        viewModel.onAction(FoldersAction.OpenFolder("/usr/a"))
        // Nothing below this folder: only the "Up to …" row is left.
        assertThat(viewModel.uiState.value.focusRequest)
            .isEqualTo(FolderFocusRequest(FolderFocusTarget.Up))
        assertThat(viewModel.uiState.value.parentName).isEqualTo("usr")
        assertThat(viewModel.uiState.value.breadcrumbs.map { it.path })
            .containsExactly("/usr", "/usr/a").inOrder()

        viewModel.onAction(FoldersAction.StepUp)
        assertThat(viewModel.uiState.value.currentPath).isEqualTo("/usr")

        viewModel.onAction(FoldersAction.StepUp)
        val steppedUp = viewModel.uiState.value
        assertThat(steppedUp.currentPath).isEmpty()
        // Stepping up lands on the row of the folder that was left.
        assertThat(steppedUp.focusRequest)
            .isEqualTo(FolderFocusRequest(FolderFocusTarget.Row("/usr")))
        assertThat(steppedUp.breadcrumbs).isEmpty()
    }

    @Test
    fun focusingARowPreviewsThatFolderAfterTheDebounceAndReusesTheSessionCache() = runTest {
        val repository = FakeFoldersRepository(
            paths = Either.Right(listOf("/usr/a", "/usr/b")),
            assets = mapOf("/usr/a" to listOf(asset("a1")), "/usr/b" to listOf(asset("b1"))),
        )
        val viewModel = FoldersViewModel(repository, preferences())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }
        viewModel.onAction(FoldersAction.OpenFolder("/usr"))
        advanceUntilIdle()

        viewModel.onAction(FoldersAction.FocusFolder("/usr/a"))
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.previewAssets.map { it.id }).containsExactly("a1")
        assertThat(viewModel.uiState.value.previewFolderName).isEqualTo("a")
        assertThat(viewModel.assetsForSlider().map { it.id }).containsExactly("a1")

        // Moving across two rows within the debounce window must only load the last one.
        viewModel.onAction(FoldersAction.FocusFolder("/usr/b"))
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.previewAssets.map { it.id }).containsExactly("b1")

        viewModel.onAction(FoldersAction.FocusFolder("/usr/a"))
        advanceUntilIdle()
        // The level's rows are summarised as soon as the level opens, so every folder is fetched
        // once; the preview then reuses those assets instead of asking again.
        assertThat(repository.loadedPaths).containsExactly("/usr", "/usr/a", "/usr/b")
        assertThat(repository.loadedPaths.count { it == "/usr/a" }).isEqualTo(1)
    }

    @Test
    fun includeSubfoldersAggregatesDescendantsAndPlayingUsesTheAggregate() = runTest {
        val repository = FakeFoldersRepository(
            paths = Either.Right(listOf("/usr/a/2023", "/usr/b")),
            assets = mapOf(
                "/usr" to listOf(asset("own")),
                "/usr/a" to listOf(asset("a1")),
                "/usr/a/2023" to listOf(asset("a2")),
                "/usr/b" to listOf(asset("b1")),
            ),
        )
        val viewModel = FoldersViewModel(repository, preferences())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }
        viewModel.onAction(FoldersAction.OpenFolder("/usr"))
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.previewAssets.map { it.id }).containsExactly("own")

        viewModel.onAction(FoldersAction.ToggleIncludeSubfolders)
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.includeSubfolders).isTrue()
        assertThat(viewModel.uiState.value.previewAssets.map { it.id })
            .containsExactly("own", "a1", "a2", "b1").inOrder()
        assertThat(viewModel.uiState.value.canPlay).isTrue()
        assertThat(viewModel.assetsForSlider().map { it.id })
            .containsExactly("own", "a1", "a2", "b1").inOrder()
    }

    @Test
    fun aFailedTreeLoadShowsTheErrorAndRefreshRecovers() = runTest {
        val repository = FakeFoldersRepository(Either.Left("Network down"))
        val viewModel = FoldersViewModel(repository, preferences())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.errorMessage).isEqualTo("Network down")
        assertThat(viewModel.uiState.value.isLoadingTree).isFalse()

        repository.paths = Either.Right(listOf("upload/x"))
        viewModel.onAction(FoldersAction.Refresh)
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.errorMessage).isNull()
        assertThat(viewModel.uiState.value.subfolders.map { it.name }).containsExactly("upload")
    }

    @Test
    fun theEditedPhotoPrefRepaintsThumbnailsWithoutRefetching() = runTest {
        val repository = FakeFoldersRepository(
            paths = Either.Right(listOf("upload/x")),
            assets = mapOf("upload" to listOf(asset("a1"))),
        )
        val prefs = preferences()
        val viewModel = FoldersViewModel(repository, prefs)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }
        viewModel.onAction(FoldersAction.OpenFolder("upload"))
        advanceUntilIdle()
        val before = viewModel.uiState.value.previewAssets.single().thumbnailUrl

        prefs.save(SLIDER_LOAD_EDITED_PHOTO, true)
        advanceUntilIdle()

        assertThat(before)
            .isEqualTo("https://photos.example.com/api/assets/a1/thumbnail?size=thumbnail&edited=false")
        assertThat(viewModel.uiState.value.previewAssets.single().thumbnailUrl)
            .isEqualTo("https://photos.example.com/api/assets/a1/thumbnail?size=thumbnail&edited=true")
        // A pref change repaints the existing assets; it must not refetch the folder.
        assertThat(repository.loadedPaths.count { it == "upload" }).isEqualTo(1)
    }

    @Test
    fun rowsShowEachFoldersPhotoAndVideoCountsAndItsFirstPhotoAsCover() = runTest {
        val repository = FakeFoldersRepository(
            paths = Either.Right(listOf("/usr/a", "/usr/b", "/usr/c")),
            assets = mapOf(
                "/usr/a" to listOf(asset("a1"), asset("a-video").copy(type = "VIDEO")),
                "/usr/b" to listOf(asset("b-video").copy(type = "VIDEO")),
                "/usr/c" to emptyList(),
            ),
        )
        val viewModel = FoldersViewModel(repository, preferences())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }
        viewModel.onAction(FoldersAction.OpenFolder("/usr"))
        advanceUntilIdle()

        val rows = viewModel.uiState.value.subfolders.associateBy { it.fullPath }
        assertThat(rows.getValue("/usr/a").photoCount).isEqualTo(1)
        assertThat(rows.getValue("/usr/a").videoCount).isEqualTo(1)
        assertThat(rows.getValue("/usr/a").thumbnailUrl)
            .isEqualTo("https://photos.example.com/api/assets/a1/thumbnail?size=thumbnail&edited=false")

        // A folder of only videos still gets a cover; an empty one keeps the glyph.
        assertThat(rows.getValue("/usr/b").videoCount).isEqualTo(1)
        assertThat(rows.getValue("/usr/b").thumbnailUrl)
            .isEqualTo("https://photos.example.com/api/assets/b-video/thumbnail?size=thumbnail&edited=false")
        assertThat(rows.getValue("/usr/c").hasCounts).isTrue()
        assertThat(rows.getValue("/usr/c").photoCount).isEqualTo(0)
        assertThat(rows.getValue("/usr/c").thumbnailUrl).isNull()

        // One request per row, and no repetition while stepping around the same level.
        assertThat(repository.loadedPaths.size).isEqualTo(repository.loadedPaths.distinct().size)
    }

    @Test
    fun openPathWhenReadyResolvesClosestFolderAcrossTreePrefixes() = runTest {
        val repository = FakeFoldersRepository(
            paths = Either.Right(listOf("/demo-library/2025/Longs Peak")),
            assets = mapOf("/demo-library/2025/Longs Peak" to listOf(asset("peak-1"))),
        )
        val viewModel = FoldersViewModel(repository, preferences())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        viewModel.openPathWhenReady("/2025/Longs Peak")
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.currentPath).isEqualTo("/demo-library/2025/Longs Peak")
        assertThat(viewModel.uiState.value.previewAssets.map { it.id }).containsExactly("peak-1")
    }

    @Test
    fun folderWithSubfoldersCalculatesSubfolderCountsAndAggregatesWhenIncludeSubfoldersActive() = runTest {
        val repository = FakeFoldersRepository(
            paths = Either.Right(listOf("/usr/13/1e", "/usr/13/2f")),
            assets = mapOf(
                "/usr/13" to emptyList(),
                "/usr/13/1e" to listOf(asset("e1"), asset("e2")),
                "/usr/13/2f" to listOf(asset("f1")),
            ),
        )
        val viewModel = FoldersViewModel(repository, preferences())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }
        viewModel.onAction(FoldersAction.OpenFolder("/usr"))
        advanceUntilIdle()

        val rowsBefore = viewModel.uiState.value.subfolders.associateBy { it.fullPath }
        val folder13Before = rowsBefore.getValue("/usr/13")
        assertThat(folder13Before.photoCount).isEqualTo(0)
        assertThat(folder13Before.subfolderCount).isEqualTo(2)

        viewModel.onAction(FoldersAction.ToggleIncludeSubfolders)
        advanceUntilIdle()

        val rowsAfter = viewModel.uiState.value.subfolders.associateBy { it.fullPath }
        val folder13After = rowsAfter.getValue("/usr/13")
        assertThat(folder13After.photoCount).isEqualTo(3)
        assertThat(folder13After.subfolderCount).isEqualTo(2)
    }

    @Test
    fun sliderLoadMoreStreamsRemainingDescendantFoldersPastPreviewCap() = runTest {
        val childPaths = (1..15).map { "/root/sub-$it" }
        val assetsByFolder = buildMap<String, List<Asset>> {
            put("/root", emptyList())
            childPaths.forEachIndexed { index, path ->
                put(path, (1..40).map { asset("f$index-$it") })
            }
        }
        val repository = FakeFoldersRepository(
            paths = Either.Right(childPaths),
            assets = assetsByFolder,
        )
        val viewModel = FoldersViewModel(repository, preferences())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        viewModel.onAction(FoldersAction.OpenFolder("/root"))
        viewModel.onAction(FoldersAction.ToggleIncludeSubfolders)
        advanceUntilIdle()

        val initialAssets = viewModel.assetsForSlider()
        assertThat(initialAssets).hasSize(240)

        val loadMore = viewModel.sliderLoadMore()
        assertThat(loadMore).isNotNull()

        val collected = initialAssets.map { it.id }.toMutableList()
        var hasMore = true
        while (hasMore) {
            val (nextAssets, more) = loadMore!!()
            collected += nextAssets.map { it.id }
            hasMore = more
        }

        assertThat(collected).hasSize(600)
        assertThat(collected.distinct()).hasSize(600)
    }

    private fun TestScope.viewModelPreviewing(folder: String?): FoldersViewModel {
        val repository = FakeFoldersRepository(
            paths = Either.Right(listOf("/usr/a", "/usr/b")),
            assets = mapOf("/usr" to listOf(asset("own")), "/usr/a" to listOf(asset("a1"), asset("a2"))),
        )
        val viewModel = FoldersViewModel(repository, preferences())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }
        viewModel.onAction(FoldersAction.OpenFolder("/usr"))
        viewModel.onAction(FoldersAction.ConsumeFocusRequest)
        viewModel.onAction(FoldersAction.FocusFolder(folder))
        advanceUntilIdle()
        return viewModel
    }

    @Test
    fun theAssetLastShownInTheSliderGetsFocusBack() = runTest {
        val viewModel = viewModelPreviewing("/usr/a")

        viewModel.onAction(FoldersAction.RestoreFocusTo("a1"))
        viewModel.onAction(FoldersAction.RestoreFocusTo("a2"))

        assertThat(viewModel.uiState.value.focusRequest)
            .isEqualTo(FolderFocusRequest(FolderFocusTarget.Asset("a2")))
        assertThat(viewModel.uiState.value.focusedFolderPath).isEqualTo("/usr/a")
    }

    @Test
    fun anAssetPastThePreviewGivesFocusToThePreviewedFolder() = runTest {
        val onSubfolder = viewModelPreviewing("/usr/a")
        onSubfolder.onAction(FoldersAction.RestoreFocusTo("streamed-later"))
        assertThat(onSubfolder.uiState.value.focusRequest)
            .isEqualTo(FolderFocusRequest(FolderFocusTarget.Row("/usr/a")))

        val onOpenFolder = viewModelPreviewing(null)
        onOpenFolder.onAction(FoldersAction.RestoreFocusTo("streamed-later"))
        assertThat(onOpenFolder.uiState.value.focusRequest)
            .isEqualTo(FolderFocusRequest(FolderFocusTarget.Up))
    }

    @Test
    fun showInFolderWinsOverTheAssetLastShownInTheSlider() = runTest {
        val viewModel = viewModelPreviewing("/usr/a")

        viewModel.onAction(FoldersAction.RestoreFocusTo("a1"))
        viewModel.openPathWhenReady("/usr")
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.currentPath).isEqualTo("/usr")
        // Not the first subfolder: the preview has to show the folder that holds the photo.
        assertThat(viewModel.uiState.value.focusRequest)
            .isEqualTo(FolderFocusRequest(FolderFocusTarget.Up))
        assertThat(viewModel.uiState.value.previewAssets.map { it.id }).containsExactly("own")
    }
}
