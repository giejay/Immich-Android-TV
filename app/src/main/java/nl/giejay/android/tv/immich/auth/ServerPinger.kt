package nl.giejay.android.tv.immich.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import nl.giejay.android.tv.immich.api.util.UnsafeOkHttpClient
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber
import java.io.IOException
import java.util.concurrent.TimeUnit

/** What `GET <server>/api/server/ping` told us about the address typed on the sign-in screen. */
sealed interface ServerCheck {
    data object Reachable : ServerCheck

    /**
     * The address answered, but not with Immich's `{"res":"pong"}`. Typically the address carries a
     * path (copied from the browser) and the web front end answered with its HTML page instead.
     */
    data object NotImmich : ServerCheck

    data class HttpError(val code: Int) : ServerCheck

    data object Unreachable : ServerCheck
}

private val SUCCESS_CODES = 200..299

internal fun interpretPingResponse(code: Int, body: String?): ServerCheck {
    if (code !in SUCCESS_CODES) return ServerCheck.HttpError(code)
    val res = runCatching {
        (Json.parseToJsonElement(body.orEmpty()) as? JsonObject)?.get("res")?.jsonPrimitive?.contentOrNull
    }.getOrNull()
    return if (res == "pong") ServerCheck.Reachable else ServerCheck.NotImmich
}

/**
 * Asks the server for its unauthenticated ping so a wrong address is reported on the sign-in
 * screen rather than as a parse error on the first screen that loads data (#301).
 */
class ServerPinger(
    private val clientFor: (disableSsl: Boolean) -> OkHttpClient = ::defaultClient,
) {
    suspend fun check(hostName: String, disableSsl: Boolean): ServerCheck = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder().url("$hostName/api/server/ping").build()
            clientFor(disableSsl).newCall(request).execute().use { response ->
                interpretPingResponse(response.code, response.body?.string())
            }
        } catch (e: IOException) {
            Timber.w(e, "Server ping failed for %s", hostName)
            ServerCheck.Unreachable
        }
    }

    private companion object {
        const val TIMEOUT_SECONDS = 10L

        fun defaultClient(disableSsl: Boolean): OkHttpClient =
            (if (disableSsl) UnsafeOkHttpClient.unsafeOkHttpClient() else OkHttpClient.Builder())
                .callTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .build()
    }
}
