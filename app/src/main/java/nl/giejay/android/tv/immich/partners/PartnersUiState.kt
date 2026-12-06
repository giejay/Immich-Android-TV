package nl.giejay.android.tv.immich.partners

import androidx.compose.runtime.Immutable
import nl.giejay.android.tv.immich.ui.theme.PersonModel

@Immutable
data class PartnersUiState(
    val partners: List<PersonModel> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
)

sealed interface PartnersAction {
    data object Refresh : PartnersAction
}
