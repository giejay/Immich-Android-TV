package nl.giejay.android.tv.immich.partners

import arrow.core.Either
import nl.giejay.android.tv.immich.api.model.Partner

interface PartnersRepository {
    /** Users who share their library with the signed-in user. */
    suspend fun loadPartners(): Either<String, List<Partner>>
}
