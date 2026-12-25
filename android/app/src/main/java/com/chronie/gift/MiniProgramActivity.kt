package com.chronie.gift

import android.app.ActivityManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.toBitmap
import com.chronie.gift.data.LanguageManager
import com.chronie.gift.data.MiniProgramManifest
import com.chronie.gift.data.MiniProgramOfflineCache
import com.chronie.gift.data.ServerConfig
import com.chronie.gift.data.ThemeManager
import com.chronie.gift.ui.miniprogram.MiniProgramLauncher
import com.chronie.gift.ui.navigation.MiniProgramRunnerKey
import com.chronie.gift.ui.screens.MiniProgramRunnerScreen
import com.chronie.gift.ui.theme.GiftTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Dedicated window for a hosted mini-program.
 *
 * Keeping the runner in its own Activity gives each mini-program an independent
 * window and task, separate from the main app, while reusing the exact same
 * Compose runner, WebView bridge and native glass components. The window title
 * and Recents/task-switcher icon are updated from the mini-program's manifest
 * so the window identifies the mini-program rather than the host app.
 */
class MiniProgramActivity : ComponentActivity() {

    private var themeMode by mutableStateOf("auto")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val languageManager = LanguageManager(this)
        languageManager.applyLanguage(languageManager.getSavedLanguage())

        val id = intent.getStringExtra(MiniProgramLauncher.EXTRA_ID).orEmpty()
        val entry = intent.getStringExtra(MiniProgramLauncher.EXTRA_ENTRY) ?: "index.html"
        if (id.isBlank()) {
            finish()
            return
        }

        themeMode = ThemeManager(this).getSavedTheme()
        val runnerKey = MiniProgramRunnerKey(id, entry)
        val baseUrl = ServerConfig.getApiBaseUrl(this)

        setContent {
            GiftTheme(themeMode = themeMode) {
                MiniProgramRunnerScreen(
                    navKey = runnerKey,
                    onBack = { finish() },
                    onOpenMiniProgram = { nextId ->
                        MiniProgramLauncher.open(this, nextId)
                    },
                    onManifestResolved = { manifest ->
                        applyWindowIdentity(manifest, baseUrl)
                    },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Pick up a theme change made in the main window while this window was backgrounded.
        themeMode = ThemeManager(this).getSavedTheme()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val languageManager = LanguageManager(this)
        languageManager.applyLanguage(languageManager.getSavedLanguage())
    }

    /** Applies the mini-program's name and icon to this window's system identity. */
    private fun applyWindowIdentity(manifest: MiniProgramManifest, baseUrl: String) {
        val name = manifest.name.ifBlank { manifest.id }
        title = name
        applyTaskDescription(name)

        val iconUrl = manifest.iconUrl(baseUrl) ?: return
        val iconPath = manifest.icon?.trimStart('/') ?: return
        lifecycleScope.launch(Dispatchers.IO) {
            val bytes = MiniProgramOfflineCache.fetchAndCache(
                applicationContext, iconUrl, baseUrl, manifest.id, iconPath,
            ) ?: MiniProgramOfflineCache.readFile(applicationContext, baseUrl, manifest.id, iconPath)
            val bitmap = if (bytes != null) {
                val request = ImageRequest.Builder(applicationContext)
                    .data(bytes)
                    .size(ICON_SIZE)
                    .build()
                runCatching {
                    SingletonImageLoader.get(applicationContext)
                        .execute(request)
                        .image
                        ?.toBitmap(ICON_SIZE, ICON_SIZE)
                }.getOrNull()
            } else {
                null
            }
            withContext(Dispatchers.Main) {
                if (!isFinishing && !isDestroyed && bitmap != null) {
                    applyTaskDescription(name, bitmap)
                }
            }
        }
    }

    private fun applyTaskDescription(name: String, icon: Bitmap? = null) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val builder = ActivityManager.TaskDescription.Builder().setLabel(name)
            if (icon != null) builder.setIcon(android.graphics.drawable.Icon.createWithBitmap(icon))
            setTaskDescription(builder.build())
        } else {
            @Suppress("DEPRECATION")
            setTaskDescription(
                if (icon != null) ActivityManager.TaskDescription(name, icon)
                else ActivityManager.TaskDescription(name)
            )
        }
    }

    private companion object {
        const val ICON_SIZE = 256
    }
}
