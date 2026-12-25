package com.chronie.gift.data

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.android.Android
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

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
        "$baseUrl/api/miniprograms/$id/${entry.trimStart('/')}"

    /** Absolute URL of the optional icon, resolved inside the mini-program sandbox. */
    fun iconUrl(baseUrl: String): String? =
        icon?.takeIf { it.isNotBlank() }?.let { "$baseUrl/api/miniprograms/$id/${it.trimStart('/')}" }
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

    suspend fun fetchMiniPrograms(baseUrl: String): List<MiniProgramManifest> {
        val response = client.get("$baseUrl/api/miniprograms").body<MiniProgramListResponse>()
        if (!response.success) {
            throw IllegalStateException(response.message ?: "Invalid server response")
        }
        return response.data
    }
}
