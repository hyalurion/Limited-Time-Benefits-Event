package com.chronie.gift.data

import android.content.Context
import android.net.Uri
import androidx.core.content.edit

/**
 * Persisted LAN server endpoints.
 *
 * The event API (answers, food list, APK updates) and the LiteMonitor dashboard run on
 * different ports, so both base URLs are configurable independently from Settings.
 */
object ServerConfig {
    private const val PREF_NAME = "app_preferences"
    private const val KEY_API_BASE_URL = "server_api_base_url"
    private const val KEY_MONITOR_BASE_URL = "server_monitor_base_url"

    const val DEFAULT_API_BASE_URL = "http://192.168.10.9:3002"
    const val DEFAULT_MONITOR_BASE_URL = "http://192.168.10.9:5000"

    private fun preferences(context: Context) =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun getApiBaseUrl(context: Context): String =
        normalize(preferences(context).getString(KEY_API_BASE_URL, null)) ?: DEFAULT_API_BASE_URL

    fun saveApiBaseUrl(context: Context, url: String) {
        preferences(context).edit {
            putString(KEY_API_BASE_URL, normalize(url) ?: DEFAULT_API_BASE_URL)
        }
    }

    fun getMonitorBaseUrl(context: Context): String =
        normalize(preferences(context).getString(KEY_MONITOR_BASE_URL, null)) ?: DEFAULT_MONITOR_BASE_URL

    fun saveMonitorBaseUrl(context: Context, url: String) {
        preferences(context).edit {
            putString(KEY_MONITOR_BASE_URL, normalize(url) ?: DEFAULT_MONITOR_BASE_URL)
        }
    }

    /** Removes both overrides so the built-in defaults apply again. */
    fun reset(context: Context) {
        preferences(context).edit {
            remove(KEY_API_BASE_URL)
            remove(KEY_MONITOR_BASE_URL)
        }
    }

    /** Trims whitespace and trailing slashes, or returns null for an unsupported URL. */
    fun normalize(raw: String?): String? {
        val trimmed = raw?.trim()?.trimEnd('/') ?: return null
        if (trimmed.isEmpty()) return null
        return try {
            val uri = Uri.parse(trimmed)
            val scheme = uri.scheme
            val host = uri.host
            if ((scheme != "http" && scheme != "https") || host.isNullOrEmpty()) {
                null
            } else {
                val port = uri.port
                if (port > 65535) null else trimmed
            }
        } catch (_: Exception) {
            null
        }
    }
}
