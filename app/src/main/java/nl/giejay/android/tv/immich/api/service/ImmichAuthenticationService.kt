package nl.giejay.android.tv.immich.api.service

import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

@Serializable
data class DeviceRegisteredResponse(val code: String)

// Reported so the companion can name the minted key after this device
// (ImmichAndroidTV-<model>-<code>). Older companions ignore the body.
@Serializable
data class RegisterDeviceRequest(val deviceModel: String)

@Serializable
data class DeviceConfig(
    val host: String,
    val apiKey: String,
    // Id of the companion-minted key, when known. Empty for payloads from companions
    // that predate OAuth minting (password/manual flows do not report it).
    val keyId: String = "",
)

@Serializable
data class DeviceConfigResponse(val configuration: DeviceConfig, val status: String)

interface ImmichAuthenticationService {
    @POST("register-device")
    suspend fun registerDevice(@Body request: RegisterDeviceRequest): Response<DeviceRegisteredResponse>

    @GET("config/{code}")
    suspend fun getConfig(@Path("code") code: String): Response<DeviceConfigResponse>
}
