package com.chronie.gift.ui.miniprogram

import android.app.Activity
import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Environment
import android.view.HapticFeedbackConstants
import android.view.WindowManager
import android.webkit.WebView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.chronie.gift.data.MiniProgramManifest
import com.chronie.gift.data.MiniProgramStore
import com.chronie.gift.data.ServerConfig
import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpMethod
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.util.Locale

/** Native top-bar state configurable by the web page. */
data class NativeNavBarConfig(
    val title: String = "",
    val visible: Boolean = true,
    val showBackButton: Boolean = true,
    val rightText: String? = null,
    val backgroundColor: Color? = null,
    val titleColor: Color? = null,
)

/** Native container layout state configurable by the web page. */
data class NativeLayoutConfig(
    val fullscreen: Boolean = true,
    val cornerRadius: Dp = 24.dp,
    val backgroundColor: Color? = null,
    val statusBarStyle: String = "auto",
    val contentInsetTop: Dp = 0.dp,
    val contentInsetBottom: Dp = 0.dp,
    val contentInsetStart: Dp = 0.dp,
    val contentInsetEnd: Dp = 0.dp,
    val maxWidth: Dp? = null,
    val align: String = "stretch",
)

/** Native bottom tab bar state. */
data class NativeTabBarConfig(
    val visible: Boolean = false,
    val items: List<String> = emptyList(),
    val backgroundColor: Color? = null,
    val color: Color? = null,
    val selectedColor: Color? = null,
)

data class BridgeDialogRequest(
    val callbackId: String,
    val title: String,
    val content: String,
    val confirmText: String,
    val cancelText: String,
    val showCancel: Boolean,
)

data class BridgeActionSheetRequest(
    val callbackId: String,
    val title: String?,
    val items: List<String>,
    val cancelText: String,
)

data class BridgeToast(
    val message: String,
    val icon: String,
    val durationMs: Int,
    val token: Long,
)

/** A Web-declared native Miuix liquid-glass component rendered above the WebView. */
data class NativeGlassComponent(
    val id: String,
    val type: String,
    val dock: String = "bottom",
    val props: JSONObject = JSONObject(),
)

data class BridgeGlassSheetRequest(
    val callbackId: String,
    val title: String?,
    val items: List<String>,
)

/**
 * Owns all native state and operations reachable from a mini-program's WebView.
 *
 * The JS side never sees Android objects directly; it calls [MiniProgramBridge.call]
 * with a method name, JSON arguments and a callback id, and receives the result
 * through `window.__giftBridgeCallback`.
 */
class MiniProgramRuntime(
    private val activity: Activity,
    private val manifest: MiniProgramManifest,
    private val baseUrl: String,
    private val store: MiniProgramStore,
    private val darkTheme: Boolean = false,
    private val onNavigateTo: (String) -> Unit,
    private val onNavigateBack: () -> Unit,
) {
    /** Active host theme; authoritative for getSystemInfo() and the Web theme contract. */
    var isDarkTheme by mutableStateOf(darkTheme)
        private set
    var navBar by mutableStateOf(NativeNavBarConfig(title = manifest.name))
        private set
    var layout by mutableStateOf(NativeLayoutConfig())
        private set
    var tabBar by mutableStateOf(NativeTabBarConfig())
        private set
    var selectedTabIndex by mutableIntStateOf(0)
        private set
    var pullToRefreshEnabled by mutableStateOf(false)
        private set
    var isRefreshing by mutableStateOf(false)
        private set
    var loadingMessage by mutableStateOf<String?>(null)
        private set
    var toast by mutableStateOf<BridgeToast?>(null)
        private set
    var dialogRequest by mutableStateOf<BridgeDialogRequest?>(null)
        private set
    var actionSheetRequest by mutableStateOf<BridgeActionSheetRequest?>(null)
        private set
    var interceptBack by mutableStateOf(false)
        private set
    var statusBarVisible by mutableStateOf(true)
        private set
    var glassComponents by mutableStateOf<List<NativeGlassComponent>>(emptyList())
        private set
    var glassSheetRequest by mutableStateOf<BridgeGlassSheetRequest?>(null)
        private set

    var webView: WebView? = null

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val httpClient = HttpClient(Android)
    private var toastToken = 0L

    fun dispose() {
        scope.cancel()
        httpClient.close()
    }

    /** Runs a JS→native call on the main thread and resolves its Promise. */
    fun handleCall(method: String, args: JSONObject, callbackId: String) {
        try {
            when (method) {
                "getSystemInfo" -> resolve(callbackId, systemInfo())
                "getLaunchOptions" -> resolve(callbackId, mapOf("id" to manifest.id, "entry" to manifest.entry))
                "getServerConfig" -> resolve(callbackId, mapOf(
                    "apiBaseUrl" to ServerConfig.getApiBaseUrl(activity),
                    "monitorBaseUrl" to ServerConfig.getMonitorBaseUrl(activity),
                    "miniProgramsBaseUrl" to baseUrl,
                ))

                "setNavigationBar" -> {
                    navBar = navBar.copy(
                        title = if (args.has("title")) args.optString("title") else navBar.title,
                        visible = if (args.has("visible")) args.optBoolean("visible") else navBar.visible,
                        showBackButton = if (args.has("showBackButton")) args.optBoolean("showBackButton") else navBar.showBackButton,
                        rightText = if (args.has("rightText")) args.optString("rightText").ifBlank { null } else navBar.rightText,
                        backgroundColor = if (args.has("backgroundColor")) parseColor(args.optString("backgroundColor")) else navBar.backgroundColor,
                        titleColor = if (args.has("titleColor")) parseColor(args.optString("titleColor")) else navBar.titleColor,
                    )
                    resolve(callbackId, true)
                }
                "showToast" -> {
                    toastToken++
                    toast = BridgeToast(
                        message = args.optString("title"),
                        icon = args.optString("icon", "none"),
                        durationMs = args.optInt("duration", 1800).coerceIn(500, 5000),
                        token = toastToken,
                    )
                    resolve(callbackId, true)
                }
                "hideToast" -> {
                    toast = null
                    resolve(callbackId, true)
                }
                "showLoading" -> {
                    loadingMessage = args.optString("title").ifBlank { null }
                    resolve(callbackId, true)
                }
                "hideLoading" -> {
                    loadingMessage = null
                    resolve(callbackId, true)
                }
                "showDialog" -> {
                    dialogRequest = BridgeDialogRequest(
                        callbackId = callbackId,
                        title = args.optString("title"),
                        content = args.optString("content"),
                        confirmText = args.optString("confirmText", "OK"),
                        cancelText = args.optString("cancelText", "Cancel"),
                        showCancel = args.optBoolean("showCancel", true),
                    )
                }
                "showActionSheet" -> {
                    val items = mutableListOf<String>()
                    args.optJSONArray("items")?.let { array ->
                        for (i in 0 until array.length()) items.add(array.optString(i))
                    }
                    actionSheetRequest = BridgeActionSheetRequest(
                        callbackId = callbackId,
                        title = args.optString("title").ifBlank { null },
                        items = items,
                        cancelText = args.optString("cancelText", "Cancel"),
                    )
                }
                "setTabBar" -> {
                    val items = mutableListOf<String>()
                    args.optJSONArray("list")?.let { array ->
                        for (i in 0 until array.length()) {
                            val entry = array.optJSONObject(i)
                            items.add(entry?.optString("text") ?: array.optString(i))
                        }
                    }
                    tabBar = NativeTabBarConfig(
                        visible = args.optBoolean("visible", items.isNotEmpty()),
                        items = items,
                        backgroundColor = if (args.has("backgroundColor")) parseColor(args.optString("backgroundColor")) else null,
                        color = if (args.has("color")) parseColor(args.optString("color")) else null,
                        selectedColor = if (args.has("selectedColor")) parseColor(args.optString("selectedColor")) else null,
                    )
                    selectedTabIndex = selectedTabIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
                    resolve(callbackId, true)
                }
                "selectTabBar" -> {
                    val index = args.optInt("index", 0)
                    if (index in tabBar.items.indices) {
                        selectedTabIndex = index
                        dispatchEvent("tabBarTap", mapOf("index" to index, "text" to tabBar.items[index]))
                    }
                    resolve(callbackId, true)
                }
                "setPullToRefresh" -> {
                    pullToRefreshEnabled = args.optBoolean("enabled", true)
                    resolve(callbackId, true)
                }
                "stopPullToRefresh" -> {
                    isRefreshing = false
                    resolve(callbackId, true)
                }

                // Web-callable Miuix liquid-glass component layer.
                "setGlassComponents" -> {
                    val list = args.optJSONArray("components")?.let { array ->
                        (0 until array.length()).mapNotNull { i ->
                            val entry = array.optJSONObject(i) ?: return@mapNotNull null
                            val id = entry.optString("id").ifBlank { "glass_$i" }
                            val props = entry.optJSONObject("props") ?: entry
                            NativeGlassComponent(
                                id = id,
                                type = entry.optString("type"),
                                dock = entry.optString("dock", "bottom"),
                                props = props,
                            )
                        }
                    }.orEmpty()
                    glassComponents = list
                    resolve(callbackId, mapOf("count" to list.size))
                }
                "updateGlassComponent" -> {
                    val id = args.optString("id")
                    val patch = args.optJSONObject("props") ?: JSONObject()
                    var found = false
                    glassComponents = glassComponents.map { component ->
                        if (component.id != id) {
                            component
                        } else {
                            found = true
                            val merged = JSONObject(component.props.toString())
                            patch.keys().forEach { key -> merged.put(key, patch.opt(key)) }
                            component.copy(
                                dock = if (args.has("dock")) args.optString("dock", component.dock)
                                       else if (patch.has("dock")) patch.optString("dock", component.dock)
                                       else component.dock,
                                props = merged,
                            )
                        }
                    }
                    resolve(callbackId, found)
                }
                "removeGlassComponent" -> {
                    val id = args.optString("id")
                    val before = glassComponents.size
                    glassComponents = glassComponents.filterNot { it.id == id }
                    resolve(callbackId, glassComponents.size != before)
                }
                "clearGlassComponents" -> {
                    glassComponents = emptyList()
                    resolve(callbackId, true)
                }
                "showGlassBottomSheet" -> {
                    val items = mutableListOf<String>()
                    args.optJSONArray("items")?.let { array ->
                        for (i in 0 until array.length()) items.add(array.optString(i))
                    }
                    glassSheetRequest = BridgeGlassSheetRequest(
                        callbackId = callbackId,
                        title = args.optString("title").ifBlank { null },
                        items = items,
                    )
                }

                "navigateTo" -> {
                    val id = args.optString("id")
                    if (id.isNotBlank()) onNavigateTo(id)
                    resolve(callbackId, id.isNotBlank())
                }
                "navigateBack" -> {
                    onNavigateBack()
                    resolve(callbackId, true)
                }
                "reload" -> {
                    webView?.reload()
                    resolve(callbackId, true)
                }
                "setStorage" -> {
                    val key = args.optString("key")
                    if (key.isBlank()) {
                        reject(callbackId, "Storage key must not be empty")
                    } else {
                        val data = args.opt("data")
                        val serialized = when (data) {
                            is String -> JSONObject.quote(data)
                            null -> "null"
                            else -> data.toString()
                        }
                        // commit=true flushes to disk before resolving, so data is not
                        // lost when the user closes the mini-program right after saving.
                        store.storageFor(manifest.id).edit(commit = true) { putString(key, serialized) }
                        resolve(callbackId, true)
                    }
                }
                "getStorage" -> {
                    val raw = store.storageFor(manifest.id).getString(args.optString("key"), null)
                    val value = raw?.let { runCatching { JSONTokener(it).nextValue() }.getOrNull() }
                        ?.takeIf { it != JSONObject.NULL }
                    resolve(callbackId, value)
                }
                "removeStorage" -> {
                    store.storageFor(manifest.id).edit(commit = true) { remove(args.optString("key")) }
                    resolve(callbackId, true)
                }
                "clearStorage" -> {
                    store.storageFor(manifest.id).edit(commit = true) { clear() }
                    resolve(callbackId, true)
                }
                "setClipboard" -> {
                    val manager = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    manager.setPrimaryClip(ClipData.newPlainText(manifest.name, args.optString("text")))
                    resolve(callbackId, true)
                }
                "getClipboard" -> {
                    val manager = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    val text = manager.primaryClip?.getItemAt(0)?.text?.toString()
                    resolve(callbackId, text)
                }
                "share" -> {
                    val text = listOfNotNull(
                        args.optString("title").ifBlank { null },
                        args.optString("text").ifBlank { null },
                        args.optString("url").ifBlank { null },
                    ).joinToString("\n")
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, text)
                        putExtra(Intent.EXTRA_SUBJECT, args.optString("title"))
                    }
                    val launched = runCatching {
                        activity.startActivity(Intent.createChooser(intent, manifest.name))
                    }.isSuccess
                    resolve(callbackId, launched)
                }
                "openUrl" -> {
                    val url = args.optString("url")
                    val opened = if (url.startsWith("http://") || url.startsWith("https://")) {
                        runCatching {
                            activity.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)))
                            true
                        }.getOrDefault(false)
                    } else false
                    resolve(callbackId, opened)
                }
                "vibrate" -> {
                    webView?.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    resolve(callbackId, true)
                }
                "downloadFile" -> {
                    val url = resolveUrl(args.optString("url"))
                    val fileName = args.optString("fileName").ifBlank { "download" }
                    val request = DownloadManager.Request(android.net.Uri.parse(url))
                        .setTitle(fileName)
                        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                        .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                        .setAllowedOverMetered(true)
                    val downloadId = runCatching {
                        (activity.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
                    }.getOrElse {
                        reject(callbackId, it.message ?: "Download failed")
                        return
                    }
                    resolve(callbackId, mapOf("downloadId" to downloadId))
                }
                "request" -> nativeRequest(args, callbackId)
                "setStar" -> {
                    val starred = args.optBoolean("starred", true)
                    store.setStar(manifest.id, starred)
                    resolve(callbackId, mapOf("starred" to starred))
                }
                "getStar" -> resolve(callbackId, mapOf("starred" to store.isStarred(manifest.id)))
                "setBackIntercept" -> {
                    interceptBack = args.optBoolean("enabled", false)
                    resolve(callbackId, true)
                }

                "setLayout" -> {
                    val inset = args.optJSONObject("contentInset")
                    layout = layout.copy(
                        fullscreen = if (args.has("fullscreen")) args.optBoolean("fullscreen") else layout.fullscreen,
                        cornerRadius = if (args.has("cornerRadius")) args.optDouble("cornerRadius").dp.coerceAtLeast(0.dp) else layout.cornerRadius,
                        backgroundColor = if (args.has("backgroundColor")) parseColor(args.optString("backgroundColor")) else layout.backgroundColor,
                        statusBarStyle = if (args.has("statusBarStyle")) args.optString("statusBarStyle") else layout.statusBarStyle,
                        contentInsetTop = inset?.optDouble("top")?.dp ?: layout.contentInsetTop,
                        contentInsetBottom = inset?.optDouble("bottom")?.dp ?: layout.contentInsetBottom,
                        contentInsetStart = inset?.optDouble("left")?.dp ?: layout.contentInsetStart,
                        contentInsetEnd = inset?.optDouble("right")?.dp ?: layout.contentInsetEnd,
                        maxWidth = if (args.has("maxWidth")) args.optDouble("maxWidth").dp.coerceAtLeast(1.dp) else layout.maxWidth,
                        align = if (args.has("align")) args.optString("align") else layout.align,
                    )
                    dispatchEvent("layoutChange", safeAreaInsets())
                    resolve(callbackId, safeAreaInsets())
                }
                "getSafeAreaInsets" -> resolve(callbackId, safeAreaInsets())
                "setStatusBarVisible" -> {
                    val visible = args.optBoolean("visible", true)
                    statusBarVisible = visible
                    val controller = WindowInsetsControllerCompat(activity.window, webView ?: activity.window.decorView)
                    if (visible) controller.show(WindowInsetsCompat.Type.statusBars())
                    else controller.hide(WindowInsetsCompat.Type.statusBars())
                    resolve(callbackId, true)
                }
                "setScreenOrientation" -> {
                    activity.requestedOrientation = when (args.optString("orientation")) {
                        "landscape" -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                        "portrait" -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                        else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    }
                    resolve(callbackId, true)
                }
                "setSoftInputMode" -> {
                    @Suppress("DEPRECATION")
                    val adjustResize = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                    activity.window.setSoftInputMode(
                        when (args.optString("mode")) {
                            "adjustPan" -> WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN
                            "adjustNothing" -> WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
                            else -> adjustResize
                        }
                    )
                    resolve(callbackId, true)
                }
                else -> reject(callbackId, "Unknown method: $method")
            }
        } catch (error: Exception) {
            reject(callbackId, error.message ?: "Native call failed")
        }
    }

    fun clearToast() {
        toast = null
    }

    fun resolveDialog(confirmed: Boolean) {
        val request = dialogRequest ?: return
        dialogRequest = null
        resolve(request.callbackId, mapOf("confirm" to confirmed))
    }

    fun resolveActionSheet(index: Int) {
        val request = actionSheetRequest ?: return
        actionSheetRequest = null
        resolve(request.callbackId, mapOf("index" to index))
    }

    fun resolveGlassSheet(index: Int) {
        val request = glassSheetRequest ?: return
        glassSheetRequest = null
        resolve(request.callbackId, mapOf("index" to index))
    }

    fun notifyTabBarTap(index: Int) {
        if (index !in tabBar.items.indices) return
        selectedTabIndex = index
        dispatchEvent("tabBarTap", mapOf("index" to index, "text" to tabBar.items[index]))
    }

    fun notifyPullToRefresh() {
        isRefreshing = true
        dispatchEvent("pullToRefresh", emptyMap<String, Any>())
    }

    fun dispatchEvent(event: String, data: Any) {
        val payload = toJsonValue(data).toString().replace("'", "\\'")
        evaluateJavascript("window.__giftBridgeEvent && window.__giftBridgeEvent('$event', $payload)")
    }

    /**
     * Synchronizes the host theme into the WebView. Android WebView's
     * prefers-color-scheme does not follow app-level theme overrides, so the
     * runtime publishes an explicit `data-gift-theme` attribute and
     * `color-scheme` on the root element, plus a `themeChange` event on change.
     */
    fun syncTheme(dark: Boolean) {
        if (isDarkTheme == dark) return
        isDarkTheme = dark
        applyThemeToWebView()
        dispatchEvent("themeChange", mapOf("theme" to if (dark) "dark" else "light"))
    }

    /** Re-applies the current theme to a freshly loaded document. */
    fun applyThemeToWebView() {
        val theme = if (isDarkTheme) "dark" else "light"
        evaluateJavascript(
            "(function(){var d=document.documentElement;if(!d)return;" +
                "d.setAttribute('data-gift-theme','$theme');" +
                "d.style.colorScheme='$theme';})()"
        )
    }

    private fun nativeRequest(args: JSONObject, callbackId: String) {
        val url = resolveUrl(args.optString("url"))
        val method = runCatching { HttpMethod.parse(args.optString("method", "GET")) }
            .getOrDefault(HttpMethod.Get)
        val headers = args.optJSONObject("headers")
        val body = args.optString("data").takeIf { args.has("data") && it.isNotBlank() }
        val timeout = args.optInt("timeout", 15_000).coerceIn(1_000, 60_000)

        scope.launch {
            try {
                val (statusCode, responseBody, responseHeaders) = withContext(Dispatchers.IO) {
                    val response = httpClient.request(url) {
                        this.method = method
                        headers?.keys()?.forEach { key ->
                            header(key, headers.optString(key))
                        }
                        if (body != null) setBody(body)
                    }
                    val headerMap = JSONObject()
                    response.headers.entries().forEach { (key, values) ->
                        headerMap.put(key, values.joinToString(", "))
                    }
                    Triple(response.status.value, response.bodyAsText(), headerMap)
                }
                val parsed = runCatching { JSONTokener(responseBody).nextValue() }.getOrDefault(responseBody)
                resolve(callbackId, mapOf(
                    "statusCode" to statusCode,
                    "data" to (parsed ?: ""),
                    "headers" to responseHeaders,
                ))
            } catch (error: Exception) {
                reject(callbackId, error.message ?: "Request failed")
            }
        }
    }

    private fun systemInfo(): Map<String, Any> {
        val metrics = activity.resources.displayMetrics
        val config = activity.resources.configuration
        val dark = isDarkTheme
        val versionName = runCatching {
            activity.packageManager.getPackageInfo(activity.packageName, 0).versionName
        }.getOrDefault("1.0.0") ?: "1.0.0"
        val insets = safeAreaInsets()
        return mapOf<String, Any>(
            "platform" to "android",
            "osVersion" to Build.VERSION.RELEASE,
            "model" to Build.MODEL,
            "appVersion" to versionName,
            "language" to Locale.getDefault().language,
            "theme" to if (dark) "dark" else "light",
            "deviceWidth" to config.screenWidthDp,
            "deviceHeight" to config.screenHeightDp,
            "pixelRatio" to metrics.density.toDouble(),
            "statusBarHeight" to (insets["top"] ?: 0.0),
            "navigationBarHeight" to (insets["bottom"] ?: 0.0),
            "safeArea" to insets,
            "baseUrl" to baseUrl,
            "miniProgramId" to manifest.id,
        )
    }

    /** Safe-area insets in dp, read from the WebView's root window insets. */
    fun safeAreaInsets(): Map<String, Double> {
        val view = webView
        val insets = view?.let { ViewCompat.getRootWindowInsets(it) }
            ?.getInsets(WindowInsetsCompat.Type.systemBars())
        val density = activity.resources.displayMetrics.density.coerceAtLeast(0.01f)
        return if (insets == null) {
            mapOf("top" to 0.0, "bottom" to 0.0, "left" to 0.0, "right" to 0.0)
        } else {
            mapOf(
                "top" to (insets.top / density).toDouble(),
                "bottom" to (insets.bottom / density).toDouble(),
                "left" to (insets.left / density).toDouble(),
                "right" to (insets.right / density).toDouble(),
            )
        }
    }

    private fun resolveUrl(url: String): String = when {
        url.isBlank() -> baseUrl
        url.startsWith("http://") || url.startsWith("https://") -> url
        url.startsWith("/") -> baseUrl + url
        else -> "$baseUrl/api/miniprograms/${manifest.id}/$url"
    }

    private fun evaluateJavascript(script: String) {
        webView?.post { webView?.evaluateJavascript(script, null) }
    }

    private fun resolve(callbackId: String, data: Any?) {
        val payload = JSONObject().put("ok", true)
        if (data != null) payload.put("data", toJsonValue(data))
        evaluateJavascript("window.__giftBridgeCallback && window.__giftBridgeCallback(${JSONObject.quote(callbackId)}, ${payload})")
    }

    private fun reject(callbackId: String, message: String) {
        val payload = JSONObject().put("ok", false).put("error", message)
        evaluateJavascript("window.__giftBridgeCallback && window.__giftBridgeCallback(${JSONObject.quote(callbackId)}, ${payload})")
    }

    private fun toJsonValue(value: Any?): Any = when (value) {
        JSONObject.NULL -> JSONObject.NULL
        is JSONObject, is JSONArray, is String, is Number, is Boolean -> value
        is Map<*, *> -> JSONObject().apply {
            value.forEach { (k, v) -> put(k.toString(), toJsonValue(v)) }
        }
        is Iterable<*> -> JSONArray().apply {
            value.forEach { put(toJsonValue(it)) }
        }
        else -> value?.toString() ?: JSONObject.NULL
    }

    private fun parseColor(raw: String?): Color? =
        runCatching { Color(AndroidColor.parseColor(raw)) }.getOrNull()
}
