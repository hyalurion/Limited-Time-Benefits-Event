package com.chronie.gift.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.security.MessageDigest
import java.util.Locale

/**
 * Disk cache for the mini-program catalog and its static web assets.
 *
 * Mini-programs are fetched from the on-LAN event server, which is unavailable
 * whenever the phone leaves the event network. Caching both the manifest list
 * and every static resource the WebView loads lets already-opened mini-programs
 * keep working offline; resources are refreshed from the server whenever it is
 * reachable.
 */
object MiniProgramOfflineCache {
    private const val PREFS_NAME = "mini_program_offline_cache"
    private const val CATALOG_PREFIX = "catalog_"
    private const val CONNECT_TIMEOUT_MS = 3000
    private const val READ_TIMEOUT_MS = 8000
    private val json = Json { ignoreUnknownKeys = true }

    fun saveCatalog(context: Context, baseUrl: String, manifests: List<MiniProgramManifest>) {
        try {
            val encoded = json.encodeToString(ListSerializer(MiniProgramManifest.serializer()), manifests)
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
                putString(CATALOG_PREFIX + keyOf(baseUrl), encoded)
            }
        } catch (_: Exception) {
            // Catalog caching is best-effort; the live response is still returned.
        }
    }

    fun cachedCatalog(context: Context, baseUrl: String): List<MiniProgramManifest> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(CATALOG_PREFIX + keyOf(baseUrl), null) ?: return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(MiniProgramManifest.serializer()), raw)
        }.getOrDefault(emptyList())
    }

    /** Extracts the relative asset path from a mini-program sandbox URL. */
    fun relativePathOf(url: String, baseUrl: String, id: String): String? {
        // Compare decoded paths so ids containing spaces ("%20" in the URL)
        // still match the offline cache prefix.
        val withoutQuery = url.substringBefore('?').substringBefore('#')
        val decodedUrl = runCatching {
            URLDecoder.decode(withoutQuery.replace("+", "%2B"), "UTF-8")
        }.getOrDefault(withoutQuery)
        val prefix = "$baseUrl/api/miniprograms/$id/"
        if (!decodedUrl.startsWith(prefix)) return null
        val pathPart = decodedUrl.substring(prefix.length)
        return pathPart.takeIf { isSafeRelativePath(it) }
    }

    /** Reads a cached asset, or null when it has never been downloaded. */
    fun readFile(context: Context, baseUrl: String, id: String, relativePath: String): ByteArray? {
        if (!isSafeRelativePath(relativePath)) return null
        return runCatching { fileFor(context, baseUrl, id, relativePath).readBytes() }.getOrNull()
    }

    /**
     * Fetches a mini-program asset from the server and caches it on success.
     * Returns null when the server is unreachable, so the caller can fall back
     * to [readFile].
     */
    fun fetchAndCache(
        context: Context,
        url: String,
        baseUrl: String,
        id: String,
        relativePath: String,
    ): ByteArray? {
        if (!isSafeRelativePath(relativePath)) return null
        val connection = runCatching {
            (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = false
                requestMethod = "GET"
            }
        }.getOrNull() ?: return null

        return try {
            val code = connection.responseCode
            if (code !in 200..299) return null
            val bytes = connection.inputStream.use { it.readBytes() }
            saveFile(context, baseUrl, id, relativePath, bytes)
            bytes
        } catch (_: Exception) {
            null
        } finally {
            connection.disconnect()
        }
    }

    private fun saveFile(
        context: Context,
        baseUrl: String,
        id: String,
        relativePath: String,
        bytes: ByteArray,
    ) {
        val target = fileFor(context, baseUrl, id, relativePath)
        val temp = File(target.parentFile, "${target.name}.tmp")
        temp.writeBytes(bytes)
        if (!target.delete() && target.exists()) {
            temp.delete()
            return
        }
        if (!temp.renameTo(target)) temp.delete()
    }

    private fun fileFor(
        context: Context,
        baseUrl: String,
        id: String,
        relativePath: String,
    ): File = File(File(File(context.filesDir, "mini_programs"), keyOf(baseUrl)), "$id/$relativePath")

    private fun isSafeRelativePath(path: String): Boolean {
        if (path.isEmpty() || path.startsWith("/") || path.startsWith("\\")) return false
        if (path.contains('\\') || path.contains('\u0000')) return false
        return path.split('/').none { it == "." || it == ".." }
    }

    private fun keyOf(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(24)
    }

    /** Maps a cached asset path to its WebView MIME type. */
    fun mimeTypeOf(path: String): String = when (
        path.substringAfterLast('.', "").lowercase(Locale.ROOT)
    ) {
        "html", "htm" -> "text/html"
        "css" -> "text/css"
        "js", "mjs" -> "application/javascript"
        "json" -> "application/json"
        "svg" -> "image/svg+xml"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "gif" -> "image/gif"
        "webp" -> "image/webp"
        "ico" -> "image/x-icon"
        "woff" -> "font/woff"
        "woff2" -> "font/woff2"
        "ttf" -> "font/ttf"
        "txt", "md" -> "text/plain"
        "wasm" -> "application/wasm"
        else -> "application/octet-stream"
    }
}
