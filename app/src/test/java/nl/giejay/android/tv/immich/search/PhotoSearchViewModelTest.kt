package nl.giejay.android.tv.immich.search

import arrow.core.Either
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.MapMarker
import nl.giejay.android.tv.immich.api.model.Person
import nl.giejay.android.tv.immich.api.model.PhotoSearchRequest
import nl.giejay.android.tv.immich.api.model.SearchAssetResponseDto
import nl.giejay.android.tv.immich.coroutines.CoroutinesTestRule
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PhotoSearchViewModelTest {
    @get:Rule
    val coroutines = CoroutinesTestRule(StandardTestDispatcher())

    @Test
    fun loadsPlacesOnlyOnceThePlacesSheetAsksForThem() = runTest {
        val repository = FakeRepository()
        repository.markerResults += Either.Right(listOf(MapMarker("g1", "Gdynia", "Pomerania", "Poland")))
        val model = PhotoSearchViewModel(repository)
        advanceUntilIdle()
        assertThat(repository.markerCalls).isEqualTo(0)

        model.loadPlaces()
        model.loadPlaces()
        advanceUntilIdle()
        model.loadPlaces()
        advanceUntilIdle()

        assertThat(repository.markerCalls).isEqualTo(1)
        assertThat(model.state.value.places?.cities?.map { it.city }).containsExactly("Gdynia")
    }

    @Test
    fun retriesPlacesAfterAFailedLoad() = runTest {
        val repository = FakeRepository()
        repository.markerResults += Either.Left("Server unreachable")
        val model = PhotoSearchViewModel(repository)

        model.loadPlaces()
        advanceUntilIdle()
        assertThat(model.state.value.placesError).isEqualTo("Server unreachable")

        model.loadPlaces()
        advanceUntilIdle()
        assertThat(repository.markerCalls).isEqualTo(2)
        assertThat(model.state.value.placesError).isNull()
    }

    @Test
    fun loadsMoreForSubmittedQueryEvenAfterEditingFilters() = runTest {
        val repository = FakeRepository()
        val model = PhotoSearchViewModel(repository)
        model.edit { it.copy(text = "beach") }
        model.submit()
        advanceUntilIdle()
        model.edit { it.copy(text = "mountains") }
        model.loadMore()
        runCurrent()

        assertThat(repository.requests.map { it.page to it.query })
            .containsExactly(1 to "beach", 2 to "beach").inOrder()
        assertThat(model.state.value.assets.map(Asset::id)).containsExactly("first", "second").inOrder()
        assertThat(model.state.value.nextPage).isNull()
    }

    @Test
    fun stopsPagingAfterAFailedPageUntilTheNextSearch() = runTest {
        val repository = FakeRepository()
        repository.failingPage = 2
        val model = PhotoSearchViewModel(repository)
        model.edit { it.copy(text = "beach") }
        model.submit()
        advanceUntilIdle()

        model.loadMore()
        advanceUntilIdle()
        model.loadMore()
        model.loadMore()
        advanceUntilIdle()

        assertThat(repository.requests.map { it.page }).containsExactly(1, 2).inOrder()
        assertThat(model.state.value.error).isEqualTo("Server error")
    }

    @Test
    fun deletingTheQueryDropsThePreviousResults() = runTest {
        val repository = FakeRepository()
        val model = PhotoSearchViewModel(repository)
        model.edit { it.copy(text = "beach") }
        advanceUntilIdle()
        assertThat(model.state.value.assets).isNotEmpty()

        model.edit { it.copy(text = "") }
        model.loadMore()
        advanceUntilIdle()

        assertThat(model.state.value.assets).isEmpty()
        assertThat(model.state.value.searched).isFalse()
        assertThat(repository.requests).hasSize(1)
    }

    @Test
    fun clearingTheLastFilterWithoutAQueryDoesNotSearchTheWholeLibrary() = runTest {
        val repository = FakeRepository()
        val model = PhotoSearchViewModel(repository)
        model.edit { it.copy(media = SearchMedia.VIDEO) }
        advanceUntilIdle()

        model.edit { it.copy(media = SearchMedia.ALL) }
        advanceUntilIdle()

        assertThat(repository.requests.map { it.type }).containsExactly("VIDEO")
        assertThat(model.state.value.searched).isFalse()
        assertThat(model.state.value.assets).isEmpty()
    }

    @Test
    fun searchesOnlyAfterFiveHundredMillisecondsWithoutTextChanges() = runTest {
        val repository = FakeRepository()
        val model = PhotoSearchViewModel(repository)
        model.edit { it.copy(text = "bea") }
        advanceTimeBy(300)
        model.edit { it.copy(text = "beach") }
        advanceTimeBy(499)
        runCurrent()
        assertThat(repository.requests).isEmpty()

        advanceTimeBy(1)
        runCurrent()
        assertThat(repository.requests.map { it.query }).containsExactly("beach")
    }

    @Test
    fun submittingManuallyCancelsPendingAutomaticSearch() = runTest {
        val repository = FakeRepository()
        val model = PhotoSearchViewModel(repository)
        model.edit { it.copy(text = "beach") }
        model.submit()
        runCurrent()
        assertThat(repository.requests).hasSize(1)

        advanceUntilIdle()
        assertThat(repository.requests).hasSize(1)
    }

    @Test
    fun clearingTextCancelsPendingSearch() = runTest {
        val repository = FakeRepository()
        val model = PhotoSearchViewModel(repository)
        model.edit { it.copy(text = "beach") }
        model.edit { it.copy(text = "") }
        advanceUntilIdle()

        assertThat(repository.requests).isEmpty()
    }

    @Test
    fun changingAFilterAutomaticallySearchesAfterPause() = runTest {
        val repository = FakeRepository()
        val model = PhotoSearchViewModel(repository)
        model.edit { it.copy(media = SearchMedia.VIDEO) }
        advanceTimeBy(500)
        runCurrent()

        assertThat(repository.requests).hasSize(1)
        assertThat(repository.requests.single().type).isEqualTo("VIDEO")
    }

    private class FakeRepository : PhotoSearchRepository {
        val requests = mutableListOf<PhotoSearchRequest>()

        override suspend fun listPeople(): Either<String, List<Person>> = Either.Right(emptyList())

        val markerResults = ArrayDeque<Either<String, List<MapMarker>>>()
        var markerCalls = 0

        override suspend fun listMapMarkers(): Either<String, List<MapMarker>> {
            markerCalls++
            return markerResults.removeFirstOrNull() ?: Either.Right(emptyList())
        }

        var failingPage: Int? = null

        override suspend fun findPhotos(request: PhotoSearchRequest): Either<String, SearchAssetResponseDto> {
            requests += request
            if (request.page == failingPage) return Either.Left("Server error")
            val first = Asset(id = "first", type = "IMAGE")
            val result = if (request.page == 1) {
                SearchAssetResponseDto(items = listOf(first), nextPage = "2")
            } else {
                SearchAssetResponseDto(items = listOf(first, Asset(id = "second", type = "IMAGE")))
            }
            return Either.Right(result)
        }
    }
}
