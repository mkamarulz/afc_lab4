package com.example.data.remote

import com.example.domain.EcdsaPublicKeyParser
import com.example.domain.IssuedTicket
import com.example.domain.TicketPayload
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

data class ServerHealth(
    val status: String,
    val stationCount: Int,
    val algorithm: String,
)

data class PublicKeyResponse(
    val algorithm: String,
    val curve: String,
    val spkiBase64: String,
    val fingerprint: String,
)

sealed class ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>()
    data class Error(val message: String) : ApiResult<Nothing>()
}

class TicketApiClient {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .build()

    private fun validateBaseUrl(baseUrl: String): String {
        val clean = baseUrl.trim().trimEnd('/')
        require(clean.startsWith("http://") || clean.startsWith("https://")) {
            "Server URL must start with http:// or https://"
        }
        return clean
    }

    suspend fun checkHealth(baseUrl: String): ApiResult<ServerHealth> = withContext(Dispatchers.IO) {
        try {
            val url = "${validateBaseUrl(baseUrl)}/health"
            val request = Request.Builder().url(url).get().build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext ApiResult.Error(parseErrorMessage(body, response.code))
                }
                val json = JSONObject(body)
                ApiResult.Success(
                    ServerHealth(
                        status = json.optString("status", "ok"),
                        stationCount = json.optInt("station_count", 0),
                        algorithm = json.optString("algorithm", "SHA256withECDSA"),
                    )
                )
            }
        } catch (e: IOException) {
            ApiResult.Error(friendlyNetworkError(baseUrl, e))
        } catch (e: Exception) {
            ApiResult.Error(e.message ?: "Failed to reach signing server.")
        }
    }

    suspend fun fetchPublicKey(baseUrl: String): ApiResult<PublicKeyResponse> = withContext(Dispatchers.IO) {
        try {
            val url = "${validateBaseUrl(baseUrl)}/public-key"
            val request = Request.Builder().url(url).get().build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext ApiResult.Error(parseErrorMessage(body, response.code))
                }
                val json = JSONObject(body)
                val rawKey = json.optString("public_key_spki_b64").ifBlank {
                    json.optString("public_key_pem")
                }
                val normalized = EcdsaPublicKeyParser.normalizeToSpkiBase64(rawKey)
                val fingerprint = EcdsaPublicKeyParser.fingerprintHex(normalized)
                ApiResult.Success(
                    PublicKeyResponse(
                        algorithm = json.optString("algorithm", "SHA256withECDSA"),
                        curve = json.optString("curve", "P-256"),
                        spkiBase64 = normalized,
                        fingerprint = fingerprint,
                    )
                )
            }
        } catch (e: IOException) {
            ApiResult.Error(friendlyNetworkError(baseUrl, e))
        } catch (e: Exception) {
            ApiResult.Error(e.message ?: "Invalid public key response from server.")
        }
    }

    suspend fun issueTicket(
        baseUrl: String,
        originCode: String,
        destinationCode: String,
        fareSen: Int,
    ): ApiResult<IssuedTicket> = withContext(Dispatchers.IO) {
        try {
            val url = "${validateBaseUrl(baseUrl)}/issue-ticket"
            val requestJson = JSONObject().apply {
                put("origin", originCode)
                put("destination", destinationCode)
                put("fare_sen", fareSen)
            }
            val request = Request.Builder()
                .url(url)
                .post(requestJson.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext ApiResult.Error(parseErrorMessage(body, response.code))
                }
                val json = JSONObject(body)
                val payloadObj = json.getJSONObject("payload")
                val payload = TicketPayload(
                    ticketId = payloadObj.getString("ticket_id"),
                    origin = payloadObj.getString("origin"),
                    destination = payloadObj.getString("destination"),
                    fareSen = payloadObj.getInt("fare_sen"),
                    issuedAt = payloadObj.getLong("issued_at"),
                    expiresAt = payloadObj.getLong("expires_at"),
                )
                val qrContent = json.getString("qr_content")
                ApiResult.Success(
                    IssuedTicket(
                        payload = payload,
                        qrContent = qrContent,
                        algorithm = json.optString("algorithm", "SHA256withECDSA"),
                        curve = json.optString("curve", "P-256"),
                        stops = json.optInt("stops", 0),
                    )
                )
            }
        } catch (e: IOException) {
            ApiResult.Error(friendlyNetworkError(baseUrl, e))
        } catch (e: Exception) {
            ApiResult.Error(e.message ?: "Failed to issue ticket from server.")
        }
    }

    private fun parseErrorMessage(body: String, statusCode: Int): String {
        return try {
            val json = JSONObject(body)
            json.optString("message").ifBlank { "Server returned HTTP $statusCode." }
        } catch (_: Exception) {
            "Server returned HTTP $statusCode."
        }
    }

    private fun friendlyNetworkError(baseUrl: String, e: IOException): String {
        val hint = if (baseUrl.contains("10.0.2.2")) {
            "Ensure server/app.py is running on your host computer (port 5000)."
        } else {
            "Check that your phone and computer share the same Wi-Fi and port 5000 is open."
        }
        return "Cannot reach $baseUrl (${e.javaClass.simpleName}). $hint"
    }
}
