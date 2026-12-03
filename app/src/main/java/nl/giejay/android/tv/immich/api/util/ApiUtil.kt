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

    fun getFileUrl(assetId: String?, type: String, forceOriginal: Boolean = false, loadEdited: Boolean = false): String? {
        if(forceOriginal){
            return assetId?.let {
                // api key is added here if the user wants to open a video in an external video player, since the external player will not have access to the api key otherwise
                "${hostName().lowercase()}/api/assets/${it}/original?apiKey=${PreferenceManager.get(API_KEY)}"
            }
        }
        return when (type) {
            "VIDEO" ->
                assetId?.let {
                    // api key is added here if the user wants to open a video in an external video player, since the external player will not have access to the api key otherwise
                    "${hostName().lowercase()}/api/assets/${it}/video/playback?apiKey=${PreferenceManager.get(API_KEY)}"
                }

            else ->
                assetId?.let {
                    "${hostName().lowercase()}/api/assets/${it}/original?edited=${loadEdited}"
                }

        }
    }

    fun getPersonThumbnail(personId: UUID): String =
        getPersonThumbnail(hostName(), personId.toString()).orEmpty()

    fun getPersonThumbnail(hostName: String, personId: String): String? {
        if (hostName.isBlank()) return null
        return "${hostName.lowercase()}/api/people/$personId/thumbnail"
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