package nl.giejay.android.tv.immich.partners

import arrow.core.Either
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import nl.giejay.android.tv.immich.api.model.Partner
import nl.giejay.android.tv.immich.coroutines.CoroutinesTestRule
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PartnersViewModelTest {

    @get:Rule
    val coroutinesRule = CoroutinesTestRule()

    private class FakePartnersRepository(
        var nextPartners: Either<String, List<Partner>>,
    ) : PartnersRepository {
        var loadCount = 0

        override suspend fun loadPartners(): Either<String, List<Partner>> {
            loadCount++
            return nextPartners
        }
    }

    @Test
    fun mapsPartnersToCardsWithoutProfileImages() = runTest {
        val repo = FakePartnersRepository(
            Either.Right(listOf(Partner("p1", "Zoe"), Partner("p2", "Alex"))),
        )
        val viewModel = PartnersViewModel(repo)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        assertThat(viewModel.uiState.value.isLoading).isFalse()
        assertThat(viewModel.uiState.value.errorMessage).isNull()
        assertThat(viewModel.uiState.value.partners.map { it.id }).containsExactly("p1", "p2").inOrder()
        assertThat(viewModel.uiState.value.partners.map { it.name }).containsExactly("Zoe", "Alex").inOrder()
        // Profile images need a permission the required API key lacks; the cards show a monogram.
        assertThat(viewModel.uiState.value.partners.map { it.thumbnailUrl }).containsExactly(null, null)
    }

    @Test
    fun noPartnersIsAnEmptyLoadedStateNotAnError() = runTest {
        val viewModel = PartnersViewModel(FakePartnersRepository(Either.Right(emptyList())))
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        assertThat(viewModel.uiState.value.isLoading).isFalse()
        assertThat(viewModel.uiState.value.errorMessage).isNull()
        assertThat(viewModel.uiState.value.partners).isEmpty()
    }

    @Test
    fun errorSurfacesAndRefreshRecovers() = runTest {
        val repo = FakePartnersRepository(Either.Left("Network error"))
        val viewModel = PartnersViewModel(repo)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        assertThat(viewModel.uiState.value.errorMessage).isEqualTo("Network error")

        repo.nextPartners = Either.Right(listOf(Partner("p1", "Zoe")))
        viewModel.onAction(PartnersAction.Refresh)

        assertThat(viewModel.uiState.value.errorMessage).isNull()
        assertThat(viewModel.uiState.value.partners.map { it.name }).containsExactly("Zoe")
        assertThat(repo.loadCount).isEqualTo(2)
    }
}
