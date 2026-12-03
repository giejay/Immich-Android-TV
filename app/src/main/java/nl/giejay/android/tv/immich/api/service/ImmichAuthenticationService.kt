package nl.giejay.android.tv.immich.api.service

import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

@Serializable
data class DeviceRegisteredResponse(val code: String)

@Serializable
data class DeviceConfig(val host: String, val apiKey: String)

@Serializable
data class DeviceConfigResponse(val configuration: DeviceConfig, val status: String)

interface ImmichAuthenticationService {
    @POST("register-device")
    suspend fun registerDevice(): Response<DeviceRegisteredResponse>

    @GET("config/{code}")
    suspend fun getConfig(@Path("code") code: String): Response<DeviceConfigResponse>
}
