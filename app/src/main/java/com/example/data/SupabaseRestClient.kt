package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.InetAddress
import java.util.concurrent.TimeUnit

sealed interface SupabaseResult<out T> {
    data class Success<T>(val data: T) : SupabaseResult<T>
    data class Error(val message: String) : SupabaseResult<Nothing>
}

class SupabaseRestClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    /**
     * Validates that the Supabase URL uses HTTPS and points to a public non-local host.
     */
    fun validateSupabaseUrl(rawUrl: String): Result<HttpUrl> {
        val cleaned = rawUrl.trim().trimEnd('/')
        val parsed = cleaned.toHttpUrlOrNull()
            ?: return Result.failure(IllegalArgumentException("Enter a valid HTTPS Supabase Project URL (e.g. https://xyz.supabase.co)."))

        if (!parsed.isHttps) {
            return Result.failure(IllegalArgumentException("Supabase URL must start with https://"))
        }

        val host = parsed.host.lowercase()
        if (host.isBlank() ||
            host == "localhost" ||
            host.endsWith(".local") ||
            host == "0.0.0.0" ||
            host.startsWith("127.") ||
            host.startsWith("10.") ||
            host.startsWith("192.168.") ||
            host.startsWith("169.254.") ||
            isPrivate172Host(host) ||
            host == "::1"
        ) {
            return Result.failure(IllegalArgumentException("Local or private network URLs are not allowed."))
        }

        return Result.success(parsed)
    }

    private fun isPrivate172Host(host: String): Boolean {
        if (!host.startsWith("172.")) return false
        val secondOctet = host.removePrefix("172.").substringBefore('.').toIntOrNull() ?: return false
        return secondOctet in 16..31
    }

    suspend fun testConnection(rawUrl: String, anonKey: String): SupabaseResult<String> =
        withContext(Dispatchers.IO) {
            val baseUrl = validateSupabaseUrl(rawUrl).getOrElse {
                return@withContext SupabaseResult.Error(it.message ?: "Invalid URL")
            }
            if (anonKey.trim().length < 20) {
                return@withContext SupabaseResult.Error("Please enter a valid Supabase Anon Key.")
            }

            try {
                // Additional DNS safety check to prevent connecting to loopback/link-local addresses
                val resolved = runCatching { InetAddress.getByName(baseUrl.host) }.getOrNull()
                if (resolved != null && (resolved.isLoopbackAddress || resolved.isSiteLocalAddress || resolved.isLinkLocalAddress)) {
                    return@withContext SupabaseResult.Error("Blocked connection to a private network address.")
                }

                val url = baseUrl.newBuilder()
                    .addPathSegments("rest/v1/platform_settings")
                    .addQueryParameter("select", "id,commission_percent,search_radius_km,bank_upi_id")
                    .addQueryParameter("limit", "1")
                    .build()

                val request = Request.Builder()
                    .url(url)
                    .get()
                    .addHeader("apikey", anonKey.trim())
                    .addHeader("Authorization", "Bearer ${anonKey.trim()}")
                    .addHeader("Accept", "application/json")
                    .build()

                client.newCall(request).execute().use { response ->
                    when {
                        response.isSuccessful -> {
                            SupabaseResult.Success("Connected to Supabase (${baseUrl.host}). Live sync enabled.")
                        }
                        response.code == 404 -> {
                            SupabaseResult.Error("Reached Supabase, but tables were not found. Run the SQL Schema tab first.")
                        }
                        response.code == 401 || response.code == 403 -> {
                            SupabaseResult.Error("Authentication rejected (${response.code}). Verify your Supabase Anon Key and RLS policies.")
                        }
                        else -> {
                            SupabaseResult.Error("Supabase returned HTTP ${response.code}. Falling back to demo data.")
                        }
                    }
                }
            } catch (e: Exception) {
                SupabaseResult.Error("Could not reach Supabase: ${e.localizedMessage ?: "Network error"}. Demo data remains active.")
            }
        }

    suspend fun syncPlatformSettings(
        rawUrl: String,
        anonKey: String,
        settings: PlatformSettings
    ): SupabaseResult<Unit> = withContext(Dispatchers.IO) {
        val baseUrl = validateSupabaseUrl(rawUrl).getOrElse {
            return@withContext SupabaseResult.Error(it.message ?: "Invalid URL")
        }
        try {
            val url = baseUrl.newBuilder()
                .addPathSegments("rest/v1/platform_settings")
                .addQueryParameter("id", "eq.1")
                .build()

            val payload = JSONObject().apply {
                put("bank_upi_id", settings.bankUpiId)
                put("bank_account_label", settings.bankAccountLabel)
                if (!settings.bankUpiQrUri.isNullOrBlank() && settings.bankUpiQrUri.startsWith("https://")) {
                    put("bank_upi_qr_url", settings.bankUpiQrUri)
                }
                put("commission_percent", settings.commissionPercent)
                put("search_radius_km", settings.searchRadiusKm)
            }

            val request = Request.Builder()
                .url(url)
                .patch(payload.toString().toRequestBody(jsonMediaType))
                .addHeader("apikey", anonKey.trim())
                .addHeader("Authorization", "Bearer ${anonKey.trim()}")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "return=minimal")
                .build()

            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    SupabaseResult.Success(Unit)
                } else {
                    SupabaseResult.Error("Settings sync HTTP ${response.code}")
                }
            }
        } catch (e: Exception) {
            SupabaseResult.Error(e.localizedMessage ?: "Sync error")
        }
    }

    suspend fun fetchRemotePlatformSettings(
        rawUrl: String,
        anonKey: String
    ): SupabaseResult<JSONObject?> = withContext(Dispatchers.IO) {
        val baseUrl = validateSupabaseUrl(rawUrl).getOrElse {
            return@withContext SupabaseResult.Error(it.message ?: "Invalid URL")
        }
        try {
            val url = baseUrl.newBuilder()
                .addPathSegments("rest/v1/platform_settings")
                .addQueryParameter("select", "*")
                .addQueryParameter("id", "eq.1")
                .build()

            val request = Request.Builder()
                .url(url)
                .get()
                .addHeader("apikey", anonKey.trim())
                .addHeader("Authorization", "Bearer ${anonKey.trim()}")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext SupabaseResult.Error("HTTP ${response.code}")
                }
                val body = response.body?.string().orEmpty()
                val arr = JSONArray(body)
                if (arr.length() > 0) {
                    SupabaseResult.Success(arr.getJSONObject(0))
                } else {
                    SupabaseResult.Success(null)
                }
            }
        } catch (e: Exception) {
            SupabaseResult.Error(e.localizedMessage ?: "Fetch error")
        }
    }
}
