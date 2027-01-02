package com.calendarmods

import android.app.Activity
import android.os.SystemClock
import android.view.ViewTreeObserver

/** Keep the platform splash until the first page is ready, with a deadline for slow devices. */
internal object LaunchSplash {
    fun install(activity: Activity): () -> Unit {
        var ready = false
        val decor = activity.window.decorView
        val deadline = SystemClock.uptimeMillis() + 1500L
        decor.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (!ready && SystemClock.uptimeMillis() < deadline) return false
                if (decor.viewTreeObserver.isAlive) decor.viewTreeObserver.removeOnPreDrawListener(this)
                return true
            }
        })
        return { ready = true; decor.invalidate() }
    }
}
