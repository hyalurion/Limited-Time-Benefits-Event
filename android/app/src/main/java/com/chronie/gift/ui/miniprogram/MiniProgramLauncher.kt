package com.chronie.gift.ui.miniprogram

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.os.Build
import android.view.WindowManager
import com.chronie.gift.MiniProgramActivity

/**
 * Opens a mini-program in its own Activity window instead of pushing it onto
 * the main app's navigation stack.
 *
 * The runner declares an empty task affinity and is launched with
 * [Intent.FLAG_ACTIVITY_NEW_TASK] and [Intent.FLAG_ACTIVITY_MULTIPLE_TASK], so
 * every mini-program gets its own task/window and several can stay open at once.
 * On large screens, launch bounds request a side-by-side window so the main app
 * stays visible; on devices that ignore bounds the system falls back to a normal
 * separate task that can be used in split-screen or switched from Recents.
 */
object MiniProgramLauncher {
    const val EXTRA_ID = "mini_program_id"
    const val EXTRA_ENTRY = "mini_program_entry"

    fun open(context: Context, id: String, entry: String = "index.html") {
        if (id.isBlank()) return
        val intent = Intent(context, MiniProgramActivity::class.java).apply {
            putExtra(EXTRA_ID, id)
            putExtra(EXTRA_ENTRY, entry)
            // MULTIPLE_TASK is required so each launch creates its own task/window
            // instead of reusing and raising an already-running mini-program task.
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
        }

        val isLargeScreen = context.resources.configuration.smallestScreenWidthDp >= 600
        val options = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && isLargeScreen) {
            val windowManager = context.getSystemService(WindowManager::class.java)
            val displayBounds = windowManager?.currentWindowMetrics?.bounds
            if (displayBounds != null && displayBounds.width() > 0) {
                ActivityOptions.makeBasic().apply {
                    setLaunchBounds(
                        Rect(
                            displayBounds.left + displayBounds.width() * 2 / 5,
                            displayBounds.top,
                            displayBounds.right,
                            displayBounds.bottom,
                        )
                    )
                }
            } else {
                null
            }
        } else {
            null
        }

        try {
            context.startActivity(intent, options?.toBundle())
        } catch (_: RuntimeException) {
            // Some devices reject custom launch bounds; fall back to a standard task launch.
            context.startActivity(intent)
        }
    }
}
