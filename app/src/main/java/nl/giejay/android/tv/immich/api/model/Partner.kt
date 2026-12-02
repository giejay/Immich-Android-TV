package nl.giejay.android.tv.immich.api.model

import kotlinx.serialization.Serializable

/** A user who shares their library with the signed-in user (GET /partners?direction=shared-with). */
@Serializable
data class Partner(
    val id: String,
    val name: String,
    val email: String = "",
)
