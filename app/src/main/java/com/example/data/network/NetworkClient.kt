package com.example.data.network

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.BackendInfo
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import org.json.JSONObject
import retrofit2.Retrofit
import java.util.concurrent.TimeUnit

object NetworkClient {
    private const val PREFS_NAME = "ultrashot_prefs"
    private const val KEY_BACKEND_URL = "backend_url"
    
    // Default development server URL
    const val DEFAULT_BASE_URL = "https://ais-dev-oqsh63z36bt3foqf2db7zs-900641153110.asia-east1.run.app/"

    private var currentBaseUrl: String = DEFAULT_BASE_URL
    private var cachedApiService: UltraShotApiService? = null
    private var cachedOkHttpClient: OkHttpClient? = null

    fun initialize(context: Context) {
        val prefs = getPrefs(context)
        val savedUrl = prefs.getString(KEY_BACKEND_URL, null)
        currentBaseUrl = if (!savedUrl.isNullOrBlank()) {
            ensureTrailingSlash(savedUrl)
        } else {
            DEFAULT_BASE_URL
        }
    }

    fun getBaseUrl(): String = currentBaseUrl

    fun setBaseUrl(context: Context, newUrl: String) {
        val formatted = ensureTrailingSlash(newUrl.trim())
        currentBaseUrl = formatted
        getPrefs(context).edit().putString(KEY_BACKEND_URL, formatted).apply()
        // Invalidate cached service so next call creates with new URL
        cachedApiService = null
    }

    private fun ensureTrailingSlash(url: String): String {
        return if (url.endsWith("/")) url else "$url/"
    }

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun getOkHttpClient(): OkHttpClient {
        cachedOkHttpClient?.let { return it }

        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.HEADERS
        }

        val client = OkHttpClient.Builder()
            .connectTimeout(60, TimeUnit.SECONDS)
            .readTimeout(75, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addInterceptor(logging)
            .build()

        cachedOkHttpClient = client
        return client
    }

    fun getApiService(): UltraShotApiService {
        cachedApiService?.let { return it }

        val retrofit = Retrofit.Builder()
            .baseUrl(currentBaseUrl)
            .client(getOkHttpClient())
            .build()

        val service = retrofit.create(UltraShotApiService::class.java)
        cachedApiService = service
        return service
    }

    suspend fun testConnection(): BackendInfo {
        val startTime = System.currentTimeMillis()
        return try {
            val service = getApiService()
            val response = service.getBackendInfo()
            val ping = System.currentTimeMillis() - startTime

            if (response.isSuccessful && response.body() != null) {
                val jsonString = response.body()!!.string()
                val json = JSONObject(jsonString)
                val privacy = json.optJSONObject("privacyAndRetention")

                BackendInfo(
                    name = json.optString("name", "UltraShot AI Backend"),
                    version = json.optString("version", "1.0.0"),
                    provider = "CodeFormer & Real-ESRGAN (Zero-Retention Cloud)",
                    maxUploadSizeMb = json.optInt("maxUploadSizeMb", 15),
                    zeroRetention = privacy?.optBoolean("zeroRetention", true) ?: true,
                    isReachable = true,
                    pingMs = ping
                )
            } else {
                BackendInfo(
                    name = "UltraShot Backend (Status ${response.code()})",
                    version = "Unknown",
                    provider = "Remote Service",
                    maxUploadSizeMb = 15,
                    zeroRetention = true,
                    isReachable = false,
                    pingMs = ping
                )
            }
        } catch (e: Exception) {
            BackendInfo(
                name = "Server Unreachable: ${e.message}",
                version = "None",
                provider = "Offline / Connection Error",
                maxUploadSizeMb = 15,
                zeroRetention = true,
                isReachable = false,
                pingMs = System.currentTimeMillis() - startTime
            )
        }
    }
}
