package nl.giejay.android.tv.immich.people

import arrow.core.Either
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import nl.giejay.android.tv.immich.album.SelectionType
import nl.giejay.android.tv.immich.api.model.Person
import nl.giejay.android.tv.immich.coroutines.CoroutinesTestRule
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import nl.giejay.android.tv.immich.shared.prefs.FakeAppPreferences
import nl.giejay.android.tv.immich.shared.prefs.HOST_NAME
import nl.giejay.android.tv.immich.shared.prefs.PhotosOrder
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_PEOPLE
import org.junit.Rule
import org.junit.Test
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class PeopleViewModelTest {

    @get:Rule
    val coroutinesRule = CoroutinesTestRule()

    private val zoeId = UUID.fromString("00000000-0000-0000-0000-000000000001")
    private val aliceId = UUID.fromString("00000000-0000-0000-0000-000000000002")
    private val unnamedId = UUID.fromString("00000000-0000-0000-0000-000000000003")
    private val hiddenId = UUID.fromString("00000000-0000-0000-0000-000000000004")

    private class FakePeopleRepository(
        var nextPeople: Either<String, PeoplePage>,
    ) : PeopleRepository {
        val requestedWithHidden = mutableListOf<Boolean>()

        override suspend fun loadPeople(withHidden: Boolean): Either<String, PeoplePage> {
            requestedWithHidden.add(withHidden)
            return nextPeople
        }

        override suspend fun loadPersonAssets(
            personId: UUID,
            page: Int,
            pageCount: Int,
            order: PhotosOrder,
            contentType: ContentType,
            favoritesOnly: Boolean,
        ): Either<String, PersonAssetPage> = Either.Right(PersonAssetPage(emptyList(), false))
    }

    private class TwoStepPeopleRepository(
        private val pageAfterReload: PeoplePage,
    ) : PeopleRepository {
        val requestedWithHidden = mutableListOf<Boolean>()
        private val firstResult = CompletableDeferred<PeoplePage>()

        fun completeFirstLoad(page: PeoplePage) {
            firstResult.complete(page)
        }

        override suspend fun loadPeople(withHidden: Boolean): Either<String, PeoplePage> {
            requestedWithHidden.add(withHidden)
            val page = if (requestedWithHidden.size == 1) firstResult.await() else pageAfterReload
            return Either.Right(page)
        }

        override suspend fun loadPersonAssets(
            personId: UUID,
            page: Int,
            pageCount: Int,
            order: PhotosOrder,
            contentType: ContentType,
            favoritesOnly: Boolean,
        ): Either<String, PersonAssetPage> = Either.Right(PersonAssetPage(emptyList(), false))
    }

    private fun samplePeople(): List<Person> = listOf(
        Person(name = "Zoe", id = zoeId),
        Person(name = "Alice", id = aliceId),
        Person(name = null, id = unnamedId),
        Person(name = "Hidden Guy", id = hiddenId, isHidden = true),
    )

    @Test
    fun loadsPeopleFiltersUnnamedSortsByNameAndBuildsThumbnailUrls() = runTest {
        val prefs = FakeAppPreferences(mapOf(HOST_NAME.key() to "https://photos.example.com"))
        val repo = FakePeopleRepository(Either.Right(PeoplePage(samplePeople(), hiddenCount = 1)))
        val viewModel = PeopleViewModel(repo, prefs)

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        assertThat(viewModel.uiState.value.isLoading).isFalse()
        assertThat(viewModel.uiState.value.totalCount).isEqualTo(2)
        assertThat(viewModel.uiState.value.unnamedCount).isEqualTo(1)
        assertThat(viewModel.uiState.value.hiddenCount).isEqualTo(1)
        // Default MOST_PHOTOS preserves server order.
        assertThat(viewModel.uiState.value.items.map { it.person.id })
            .containsExactly(zoeId.toString(), aliceId.toString())
            .inOrder()
        assertThat(viewModel.uiState.value.items.first().person.thumbnailUrl)
            .isEqualTo("https://photos.example.com/api/people/$zoeId/thumbnail")

        viewModel.onAction(PeopleAction.SelectSort(PeopleSortOrder.NAME_ASC))
        assertThat(viewModel.uiState.value.items.map { it.person.id })
            .containsExactly(aliceId.toString(), zoeId.toString())
            .inOrder()
    }

    @Test
    fun photoCountsDriveTheMostPhotosOrderAndAreShownOnTheCard() = runTest {
        val prefs = FakeAppPreferences(mapOf(HOST_NAME.key() to "https://photos.example.com"))
        val page = PeoplePage(
            people = listOf(
                Person(name = "Zoe", id = zoeId),
                Person(name = "Alice", id = aliceId),
            ),
            hiddenCount = 0,
            photoCounts = mapOf(zoeId to 12, aliceId to 340),
        )
        val viewModel = PeopleViewModel(FakePeopleRepository(Either.Right(page)), prefs)

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        assertThat(viewModel.uiState.value.items.map { it.person.name })
            .containsExactly("Alice", "Zoe")
            .inOrder()
        assertThat(viewModel.uiState.value.items.map { it.person.photoCount })
            .containsExactly(340, 12)
            .inOrder()
    }

    @Test
    fun toggleShowHiddenReloadsWithHiddenFlagAndIncludesHiddenPeople() = runTest {
        val prefs = FakeAppPreferences(mapOf(HOST_NAME.key() to "https://photos.example.com"))
        val repo = FakePeopleRepository(Either.Right(PeoplePage(samplePeople(), hiddenCount = 1)))
        val viewModel = PeopleViewModel(repo, prefs)

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        assertThat(viewModel.uiState.value.items.map { it.person.name }).doesNotContain("Hidden Guy")

        viewModel.onAction(PeopleAction.ToggleShowHidden)

        assertThat(repo.requestedWithHidden).containsExactly(false, true).inOrder()
        assertThat(viewModel.uiState.value.showHidden).isTrue()
        assertThat(viewModel.uiState.value.items.map { it.person.name }).contains("Hidden Guy")
        assertThat(viewModel.uiState.value.items.first { it.person.name == "Hidden Guy" }.isHidden).isTrue()
    }

    @Test
    fun pickerModeSortsSelectedPeopleFirstAndPersistsToggle() = runTest {
        val prefs = FakeAppPreferences(
            mapOf(
                SCREENSAVER_PEOPLE.key() to setOf(aliceId.toString()),
                HOST_NAME.key() to "https://photos.example.com",
            ),
        )
        val repo = FakePeopleRepository(Either.Right(PeoplePage(samplePeople(), hiddenCount = 1)))
        val viewModel = PeopleViewModel(repo, prefs)
        viewModel.configureSelection(SelectionType.SET_SCREENSAVER)

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        assertThat(viewModel.uiState.value.selectionType).isEqualTo(SelectionType.SET_SCREENSAVER)
        assertThat(viewModel.uiState.value.selectedCount).isEqualTo(1)
        // Selected Alice is sorted first, ahead of Zoe.
        assertThat(viewModel.uiState.value.items.map { it.person.id })
            .containsExactly(aliceId.toString(), zoeId.toString())
            .inOrder()
        assertThat(viewModel.uiState.value.items.first().person.selected).isTrue()

        val added = viewModel.toggleSelection(zoeId.toString())
        assertThat(added).isTrue()
        assertThat(prefs.get(SCREENSAVER_PEOPLE)).containsExactly(aliceId.toString(), zoeId.toString())
        assertThat(viewModel.uiState.value.selectedCount).isEqualTo(2)

        val removed = viewModel.toggleSelection(aliceId.toString())
        assertThat(removed).isFalse()
        assertThat(prefs.get(SCREENSAVER_PEOPLE)).containsExactly(zoeId.toString())
        // A toggle must not reshuffle the grid under the D-pad; the picker's order is fixed
        // when it opens.
        assertThat(viewModel.uiState.value.items.map { it.person.id })
            .containsExactly(aliceId.toString(), zoeId.toString())
            .inOrder()
        assertThat(viewModel.uiState.value.items.first().person.selected).isFalse()
    }

    @Test
    fun repeatedConfigureSelectionKeepsThePickerOrderFrozen() = runTest {
        val prefs = FakeAppPreferences(
            mapOf(
                SCREENSAVER_PEOPLE.key() to setOf(aliceId.toString()),
                HOST_NAME.key() to "https://photos.example.com",
            ),
        )
        val repo = FakePeopleRepository(Either.Right(PeoplePage(samplePeople(), hiddenCount = 1)))
        val viewModel = PeopleViewModel(repo, prefs)
        viewModel.configureSelection(SelectionType.SET_SCREENSAVER)

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        // Zoe joins the selection, but the picker's order stays as it was when it opened.
        viewModel.toggleSelection(zoeId.toString())
        assertThat(viewModel.uiState.value.items.map { it.person.id })
            .containsExactly(aliceId.toString(), zoeId.toString())
            .inOrder()

        // onCreateView calls configureSelection again; re-snapshotting here would move Zoe first.
        viewModel.configureSelection(SelectionType.SET_SCREENSAVER)
        assertThat(viewModel.uiState.value.items.map { it.person.id })
            .containsExactly(aliceId.toString(), zoeId.toString())
            .inOrder()
        assertThat(viewModel.uiState.value.selectedCount).isEqualTo(2)
    }

    @Test
    fun cancelledFirstLoadCannotOverwriteTheShowHiddenResult() = runTest {
        val prefs = FakeAppPreferences(mapOf(HOST_NAME.key() to "https://photos.example.com"))
        val repo = TwoStepPeopleRepository(
            pageAfterReload = PeoplePage(samplePeople(), hiddenCount = 1),
        )
        val viewModel = PeopleViewModel(repo, prefs)

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        // The first load is still in flight when show-hidden triggers a second one.
        viewModel.onAction(PeopleAction.ToggleShowHidden)

        assertThat(repo.requestedWithHidden).containsExactly(false, true).inOrder()
        assertThat(viewModel.uiState.value.items.map { it.person.name }).contains("Hidden Guy")

        repo.completeFirstLoad(PeoplePage(listOf(Person(name = "Stale", id = zoeId)), hiddenCount = 0))

        assertThat(viewModel.uiState.value.items.map { it.person.name }).contains("Hidden Guy")
        assertThat(viewModel.uiState.value.items.map { it.person.name }).doesNotContain("Stale")
        assertThat(viewModel.uiState.value.hiddenCount).isEqualTo(1)
    }

    @Test
    fun surfacesErrorAndRecoversOnRefresh() = runTest {
        val prefs = FakeAppPreferences()
        val repo = FakePeopleRepository(Either.Left("Network error"))
        val viewModel = PeopleViewModel(repo, prefs)

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        assertThat(viewModel.uiState.value.errorMessage).isEqualTo("Network error")

        repo.nextPeople = Either.Right(PeoplePage(samplePeople(), hiddenCount = 1))
        viewModel.onAction(PeopleAction.Refresh)

        assertThat(viewModel.uiState.value.errorMessage).isNull()
        assertThat(viewModel.uiState.value.totalCount).isEqualTo(2)
    }
}
