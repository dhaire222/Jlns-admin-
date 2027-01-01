package com.example.ui.components

import android.view.Window
import android.view.WindowManager
import java.util.WeakHashMap

/**
 * Reference-counted guard for `WindowManager.LayoutParams.FLAG_SECURE`.
 * Ensures stacked protected screens (e.g., Messages + LiveAgoraCallScreen or Reels)
 * never prematurely clear `FLAG_SECURE` when an inner screen is disposed.
 * Strictly touches window flags only and never interacts with AudioManager / AudioContext.
 */
object SecureFlagGuard {
    private val refCounts = WeakHashMap<Window, Int>()

    @Synchronized
    fun acquire(window: Window?) {
        if (window == null) return
        val next = (refCounts[window] ?: 0) + 1
        refCounts[window] = next
        if (next == 1) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    @Synchronized
    fun release(window: Window?) {
        if (window == null) return
        val current = refCounts[window] ?: 0
        if (current <= 1) {
            refCounts.remove(window)
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            refCounts[window] = current - 1
        }
    }
}
