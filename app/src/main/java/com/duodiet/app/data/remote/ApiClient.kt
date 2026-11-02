package com.duodiet.app.data.remote

import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object ApiClient {
    // 10.0.2.2 points to localhost from Android Emulator.
    // 127.0.0.1 points to localhost on physical device via USB reverse (adb reverse tcp:3000 tcp:3000).
    // Or set to LAN IP (http://192.168.1.21:3000/) for Wi-Fi direct connection.
    private val isEmulator: Boolean = android.os.Build.FINGERPRINT.startsWith("generic") ||
            android.os.Build.MODEL.contains("google_sdk") ||
            android.os.Build.MODEL.contains("Emulator")

    var baseUrl: String = if (isEmulator) "http://10.0.2.2:3000/" else "http://127.0.0.1:3000/"
        set(value) {
            field = if (value.endsWith("/")) value else "$value/"
            service = buildService(field)
        }

    var customApiKey: String = ""
    var currentUserEmail: String = ""
    var isCurrentUserPremium: Boolean = false

    // Pełne logowanie treści (w tym zdjęć base64) spowalnia żądania — tylko w buildach debug
    private val logging = HttpLoggingInterceptor().apply {
        level = if (com.duodiet.app.BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
    }

    private val apiKeyInterceptor = okhttp3.Interceptor { chain ->
        val original = chain.request()
        val builder = original.newBuilder()
        if (customApiKey.isNotBlank()) {
            builder.header("x-gemini-api-key", customApiKey)
            builder.header("x-custom-api-key", customApiKey)
            builder.header("x-api-key", customApiKey)
        }
        if (currentUserEmail.isNotBlank()) {
            builder.header("x-user-email", currentUserEmail)
        }
        if (isCurrentUserPremium) {
            builder.header("x-is-premium", "true")
        }
        chain.proceed(builder.build())
    }

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .addInterceptor(apiKeyInterceptor)
        .addInterceptor(logging)
        .build()

    private fun buildService(url: String): DuoDietApiService {
        return Retrofit.Builder()
            .baseUrl(url)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(DuoDietApiService::class.java)
    }

    var service: DuoDietApiService = buildService(baseUrl)
        private set
}
