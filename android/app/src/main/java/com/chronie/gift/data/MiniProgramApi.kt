package com.chronie.gift.data

import android.content.Context
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.android.Android
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.URLEncoder

/** Manifest published by a mini-program's manifest.json on the event server. */
@Serializable
data class MiniProgramManifest(
    val id: String,
    val name: String,
    val description: String = "",
    val version: String = "",
    val entry: String = "index.html",
    val icon: String? = null,
    val category: String? = null,
    val author: String? = null,
    val permissions: List<String> = emptyList(),
) {
    /** Absolute URL of the mini-program entry page. */
    fun entryUrl(baseUrl: String): String =
        "$baseUrl/api/miniprograms/${encodeSegment(id)}/${entry.trimStart('/')}"

    /** Absolute URL of the optional icon, resolved inside the mini-program sandbox. */
    fun iconUrl(baseUrl: String): String? =
        icon?.takeIf { it.isNotBlank() }?.let { "$baseUrl/api/miniprograms/${encodeSegment(id)}/${it.trimStart('/')}" }

    private fun encodeSegment(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}

@Serializable
data class MiniProgramListResponse(
    val success: Boolean,
    val data: List<MiniProgramManifest>,
    val message: String? = null,
)

/** Fetches the hosted mini-program catalog from the configurable event server. */
object MiniProgramApi {
    private val client = HttpClient(Android) {
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true })
        }
        engine {
            connectTimeout = 10_000
            socketTimeout = 20_000
        }
    }

    /**
     * Loads the catalog from the server, caching it on success and falling back
     * to the cached catalog when the server is unreachable.
     */
    suspend fun fetchMiniPrograms(
        context: Context,
        baseUrl: String,
    ): List<MiniProgramManifest> = try {
        val response = client.get("$baseUrl/api/miniprograms").body<MiniProgramListResponse>()
        if (!response.success) {
            throw IllegalStateException(response.message ?: "Invalid server response")
        }
        MiniProgramOfflineCache.saveCatalog(context, baseUrl, response.data)
        response.data
    } catch (e: Exception) {
        MiniProgramOfflineCache.cachedCatalog(context, baseUrl).ifEmpty { throw e }
    }
}
