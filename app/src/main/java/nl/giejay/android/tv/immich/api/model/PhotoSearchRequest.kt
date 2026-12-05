package nl.giejay.android.tv.immich.api.model

import kotlinx.serialization.Serializable

@Serializable
data class PhotoSearchRequest(
    val page: Int = 1,
    val size: Int = 50,
    val query: String? = null,
    val originalFileName: String? = null,
    val description: String? = null,
    val originalPath: String? = null,
    val ocr: String? = null,
    val personIds: List<String>? = null,
    val takenAfter: String? = null,
    val takenBefore: String? = null,
    val country: String? = null,
    val state: String? = null,
    val city: String? = null,
    val type: String? = null,
)
