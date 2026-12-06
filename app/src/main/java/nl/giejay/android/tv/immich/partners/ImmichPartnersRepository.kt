package nl.giejay.android.tv.immich.partners

import arrow.core.Either
import nl.giejay.android.tv.immich.api.ApiClient
import nl.giejay.android.tv.immich.api.model.Partner
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton

@Singleton
class ImmichPartnersRepository @Inject constructor(
    private val apiClientProvider: Provider<ApiClient>,
    private val preferences: AppPreferences,
) : PartnersRepository {

    override suspend fun loadPartners(): Either<String, List<Partner>> =
        if (!preferences.isLoggedIn()) {
            Either.Left("Not signed in")
        } else {
            apiClientProvider.get().listPartners()
        }
}
