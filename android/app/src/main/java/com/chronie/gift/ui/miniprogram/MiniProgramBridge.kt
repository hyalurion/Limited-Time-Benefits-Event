package com.chronie.gift.ui.miniprogram

import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import org.json.JSONObject

/**
 * Single JavaScript interface exposed to hosted mini-programs as `window.GiftNative`.
 *
 * Using one entry point keeps the native surface small and R8 friendly: the SDK
 * (`_sdk/bridge.js`) maps every Promise-based API onto [call] and routes results
 * back through `window.__giftBridgeCallback`.
 */
class MiniProgramBridge(private val runtime: MiniProgramRuntime) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun call(method: String, argsJson: String, callbackId: String) {
        val args = runCatching { JSONObject(argsJson.ifBlank { "{}" }) }.getOrDefault(JSONObject())
        // WebView JavaScript interfaces run on a dedicated bridge thread; all
        // Compose state and Android UI calls must happen on the main thread.
        mainHandler.post {
            runtime.handleCall(method, args, callbackId)
        }
    }
}
