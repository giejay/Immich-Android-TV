package nl.giejay.android.tv.immich.partners

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import nl.giejay.android.tv.immich.ui.theme.PersonModel
import javax.inject.Inject

@HiltViewModel
class PartnersViewModel @Inject constructor(
    private val repository: PartnersRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PartnersUiState())
    val uiState: StateFlow<PartnersUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        refresh()
    }

    fun onAction(action: PartnersAction) {
        when (action) {
            PartnersAction.Refresh -> refresh()
        }
    }

    private fun refresh() {
        loadJob?.cancel()
        _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
        loadJob = viewModelScope.launch {
            repository.loadPartners().fold(
                ifLeft = { error ->
                    _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = error)
                },
                ifRight = { partners ->
                    _uiState.value = PartnersUiState(
                        // Profile images need the userProfileImage.read permission, which the
                        // required API key does not have, so the cards show a monogram instead.
                        partners = partners.map { PersonModel(id = it.id, name = it.name) },
                        isLoading = false,
                    )
                },
            )
        }
    }
}
