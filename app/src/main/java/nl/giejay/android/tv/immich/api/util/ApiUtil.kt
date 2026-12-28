package nl.giejay.android.tv.immich.api.util

import arrow.core.Either
import nl.giejay.android.tv.immich.api.model.ImmichErrorResponse
import nl.giejay.android.tv.immich.api.model.toDisplayMessage
import nl.giejay.android.tv.immich.api.serializer.ApiJson
import nl.giejay.android.tv.immich.shared.prefs.API_KEY
import nl.giejay.android.tv.immich.shared.prefs.PreferenceManager
import retrofit2.HttpException
import retrofit2.Response
import timber.log.Timber
import java.util.UUID

object ApiUtil {

    fun getThumbnailUrl(
        assetId: String?,
        format: String,
        loadEdited: Boolean = false,
        includeApiKey: Boolean = false,
    ): String? = getThumbnailUrl(
        hostName = hostName(),
        assetId = assetId,
        format = format,
        loadEdited = loadEdited,
        // api key is added here for home screen channel poster art, since the launcher fetches it
        // in its own process, without our OkHttp interceptor
        apiKey = if (includeApiKey) PreferenceManager.get(API_KEY) else null,
    )

    fun getThumbnailUrl(
        hostName: String,
        assetId: String?,
        format: String,
        loadEdited: Boolean = false,
        apiKey: String? = null,
    ): String? {
        if (hostName.isBlank() || assetId.isNullOrBlank()) return null
        val base = "${hostName.lowercase()}/api/assets/$assetId/thumbnail?size=$format&edited=$loadEdited"
        return if (!apiKey.isNullOrBlank()) "$base&apiKey=$apiKey" else base
    }

    private fun hostName(): String {
        return PreferenceManager.hostName
    }

    fun getFileUrl(
        hostName: String,
        assetId: String?,
        type: String,
        forceOriginal: Boolean = false,
        loadEdited: Boolean = false,
        apiKey: String? = null,
    ): String? {
        if (hostName.isBlank() || assetId.isNullOrBlank()) return null
        val host = hostName.lowercase()
        val resolvedApiKey = apiKey ?: if ((forceOriginal || type == "VIDEO") && PreferenceManager.isInitialized()) {
            PreferenceManager.get(API_KEY)
        } else {
            ""
        }
        return when {
            forceOriginal -> "$host/api/assets/$assetId/original?apiKey=$resolvedApiKey"
            type == "VIDEO" -> "$host/api/assets/$assetId/video/playback?apiKey=$resolvedApiKey"
            else -> "$host/api/assets/$assetId/original?edited=$loadEdited"
        }
    }

    fun getFileUrl(
        assetId: String?,
        type: String,
        forceOriginal: Boolean = false,
        loadEdited: Boolean = false,
    ): String? = getFileUrl(hostName(), assetId, type, forceOriginal, loadEdited)

    fun getPersonThumbnail(personId: UUID): String =
        getPersonThumbnail(hostName(), personId.toString()).orEmpty()

    fun getPersonThumbnail(hostName: String, personId: String): String? {
        if (hostName.isBlank()) return null
        return "${hostName.lowercase()}/api/people/$personId/thumbnail"
    }

    const val STATUS_UNAUTHORIZED = 401
    const val STATUS_NOT_FOUND = 404

    /**
     * HTTP status embedded in an [executeAPICall] error string, in either rendered
     * form: "Invalid status (401) returned by Immich Server: …" or
     * "Could not fetch data from API, status: 401". Null when the message carries none.
     */
    fun errorStatusCode(error: String?): Int? {
        if (error == null) return null
        val invalidStatus = Regex("""Invalid status \((\d{3})\)""").find(error)
        val httpStatus = Regex("""status: (\d{3})(?![0-9])""").find(error)
        return (invalidStatus ?: httpStatus)?.groupValues?.get(1)?.toIntOrNull()
    }

    suspend fun <T> executeAPICall(expectedStatus: Int, handler: suspend () -> Response<T>): Either<String, T> {
        try {
            val res = handler()
            logCorrelationId(res)
            return when (val code = res.code()) {
                expectedStatus -> {
                    res.body()?.let { Either.Right(it) }
                        ?: Either.Left("Did not receive a input from the server")
                }
                else -> {
                    val bodyString: String? = res.errorBody()?.string()
                    if(bodyString?.contains("required permission: all") == true){
                        Either.Left("API key is missing the permission \"all\". Please adapt your permissions in the Immich web interface.")
                    } else {
                        val parsed = parseErrorBodySafely(bodyString)
                        val baseMessage = parsed?.message?.toDisplayMessage(bodyString ?: "Unknown error") ?: (bodyString ?: "Unknown error")
                        val validationErrors = parsed?.errors?.map { it.message.toDisplayMessage("") }?.filter { it.isNotBlank() }?.joinToString(", ")
                        val message = if (!validationErrors.isNullOrBlank()) {
                            "$baseMessage: $validationErrors"
                        } else {
                            baseMessage
                        }
                        Either.Left("Invalid status ($code) returned by Immich Server: $message")
                    }
                }
            }
        } catch (e: HttpException) {
            Timber.e(e, "Could not fetch items due to http error")
            return Either.Left("Could not fetch data from API, status: ${e.code()}")
        } catch (e: Exception) {
            Timber.e(e, "Could not fetch items, unknown error")
            return Either.Left("Could not fetch data from API, response: ${e.message}")
        }
    }

    private fun parseErrorBodySafely(body: String?): ImmichErrorResponse? {
        if (body.isNullOrBlank()) return null
        return try {
            ApiJson.decodeFromString<ImmichErrorResponse>(body)
        } catch (e: Exception) {
            Timber.w(e, "Could not parse structured error response, falling back to raw message")
            null
        }
    }

    private fun logCorrelationId(res: Response<*>) {
        val correlationId = res.headers()["X-Correlation-ID"]
        if (correlationId != null) {
            Timber.d("X-Correlation-ID: $correlationId")
        }
    }
}