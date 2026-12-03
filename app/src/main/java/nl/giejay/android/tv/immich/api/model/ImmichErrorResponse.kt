package nl.giejay.android.tv.immich.api.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

@Serializable
data class ImmichValidationError(
    val code: String? = null,
    val message: JsonElement? = null,
    val path: List<JsonElement>? = null,
)

@Serializable
data class ImmichErrorResponse(
    val message: JsonElement? = null,
    val error: String? = null,
    val statusCode: Int? = null,
    val errors: List<ImmichValidationError>? = null,
)

fun JsonElement?.toDisplayMessage(fallback: String = "Unknown error"): String =
    when (this) {
        null, is JsonNull -> fallback
        is JsonPrimitive -> content
        is JsonArray -> joinToString(", ") { it.toDisplayMessage(fallback) }
        else -> toString()
    }
