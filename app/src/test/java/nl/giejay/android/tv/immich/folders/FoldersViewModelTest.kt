package nl.giejay.android.tv.immich.folders

import arrow.core.Either
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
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
        // Opening a level puts focus on the "Up to …" row.
        assertThat(opened.focusRequest).isEqualTo(FolderFocusRequest(FolderFocusTarget.Up))

        viewModel.onAction(FoldersAction.OpenFolder("/usr/a"))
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
        assertThat(repository.loadedPaths).containsExactly("/usr", "/usr/a", "/usr/b").inOrder()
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
        assertThat(repository.loadedPaths).containsExactly("upload")
    }
}
