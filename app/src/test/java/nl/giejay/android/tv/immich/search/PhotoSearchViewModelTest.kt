package nl.giejay.android.tv.immich.search

import arrow.core.Either
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import nl.giejay.android.tv.immich.api.model.Asset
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
    fun loadsMoreForSubmittedQueryEvenAfterEditingFilters() = runTest {
        val repository = FakeRepository()
        val model = PhotoSearchViewModel(repository)
        model.edit { it.copy(text = "beach") }
        model.submit()
        advanceUntilIdle()
        model.edit { it.copy(text = "mountains") }
        model.loadMore()
        advanceUntilIdle()

        assertThat(repository.requests.map { it.page to it.query })
            .containsExactly(1 to "beach", 2 to "beach").inOrder()
        assertThat(model.state.value.assets.map(Asset::id)).containsExactly("first", "second").inOrder()
        assertThat(model.state.value.nextPage).isNull()
    }

    private class FakeRepository : PhotoSearchRepository {
        val requests = mutableListOf<PhotoSearchRequest>()

        override suspend fun listPeople(): Either<String, List<Person>> = Either.Right(emptyList())

        override suspend fun findPhotos(request: PhotoSearchRequest): Either<String, SearchAssetResponseDto> {
            requests += request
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
