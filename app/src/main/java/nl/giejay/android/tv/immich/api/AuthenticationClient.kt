package nl.giejay.android.tv.immich.api

import nl.giejay.android.tv.immich.ImmichApplication
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.api.serializer.ApiJson
import android.os.Build
import nl.giejay.android.tv.immich.api.service.DeviceConfigResponse
import nl.giejay.android.tv.immich.api.service.DeviceRegisteredResponse
import nl.giejay.android.tv.immich.api.service.ImmichAuthenticationService
import nl.giejay.android.tv.immich.api.service.RegisterDeviceRequest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import timber.log.Timber

class AuthenticationClient {
    private val interceptor: Interceptor = Interceptor { chain ->
        val newRequest = chain.request().newBuilder()
            .addHeader(
                "x-api-key",
                ImmichApplication.appContext!!.resources.getString(R.string.api_key),
            )
            .build()
        chain.proceed(newRequest)
    }

    private val retrofit = Retrofit.Builder()
        .client(OkHttpClient.Builder().addInterceptor(interceptor).build())
        .addConverterFactory(ApiJson.asConverterFactory("application/json".toMediaType()))
        .baseUrl(ImmichApplication.appContext!!.resources.getString(R.string.authentication_url))
        .build()

    private val authService = retrofit.create(ImmichAuthenticationService::class.java)

    suspend fun registerDevice(): DeviceRegisteredResponse? =
        try {
            authService.registerDevice(RegisterDeviceRequest(Build.MODEL)).body()
        } catch (e: Exception) {
            Timber.e(e, "Error registering device")
            null
        }

    suspend fun getConfig(code: String): DeviceConfigResponse? =
        try {
            authService.getConfig(code).body()
        } catch (e: Exception) {
            Timber.e(e, "Error getting config for code $code")
            null
        }
}
