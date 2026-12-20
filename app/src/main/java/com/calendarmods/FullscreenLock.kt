package com.calendarmods

import android.app.Activity
import android.app.ActivityManager
import android.app.KeyguardManager
import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher

/** Optional device owner for dedicated displays. A normal installation never requests activation. */
class CalendarDeviceAdmin : DeviceAdminReceiver()

internal class FullscreenLock(private val activity: Activity, restoredTask: Boolean) {
    var startedTask = restoredTask
        private set
    private var unregisterBack: (() -> Unit)? = null

    fun enter() {
        if (Build.VERSION.SDK_INT >= 33 && unregisterBack == null) {
            val dispatcher = activity.onBackInvokedDispatcher
            val callback = OnBackInvokedCallback { /* Only a completed hold returns to the preview. */ }
            dispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback)
            unregisterBack = { dispatcher.unregisterOnBackInvokedCallback(callback) }
        }
        if (activity.hasWindowFocus()) lockIfAllowed()
    }

    @Suppress("DEPRECATION")
    private fun lockIfAllowed() {
        if (Build.VERSION.SDK_INT < 21) return
        val policy = activity.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager ?: return
        val manager = activity.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val keyguard = activity.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        val name = activity.packageName
        try {
            // Never take ownership of a task pinned by the user or locked by another controller.
            if (manager.isInLockTaskMode || keyguard.isKeyguardLocked) return
            startedTask = false
            if (!policy.isLockTaskPermitted(name) && policy.isDeviceOwnerApp(name)) {
                policy.setLockTaskPackages(ComponentName(activity, CalendarDeviceAdmin::class.java), arrayOf(name))
            }
            // Otherwise startLockTask would show the system screen-pinning dialog.
            if (policy.isLockTaskPermitted(name)) {
                try {
                    activity.startLockTask()
                } catch (error: IllegalArgumentException) {
                    // On Marshmallow a blocked Home/Recents press can leave the launcher stack
                    // focused even though this activity is resumed and still owns input. Reassert
                    // only our already focused task, once, before retrying the system's check.
                    if (Build.VERSION.SDK_INT > 23 || !activity.hasWindowFocus()) throw error
                    // Reusing the existing top activity also selects its stack. AppTask.moveToFront
                    // on Android 6 can leave the launcher stack selected.
                    activity.startActivity(Intent(activity, activity.javaClass).addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or
                            Intent.FLAG_ACTIVITY_NO_ANIMATION))
                    activity.startLockTask()
                }
                startedTask = true
            }
        } catch (error: RuntimeException) {
            Log.w("FullscreenLock", "Device policy did not permit lock task", error)
        }
    }

    fun leave() {
        unregisterBack?.invoke()
        unregisterBack = null
        if (Build.VERSION.SDK_INT >= 21 && startedTask) {
            try {
                activity.stopLockTask()
                startedTask = false
            } catch (error: RuntimeException) {
                Log.w("FullscreenLock", "Could not stop lock task", error)
            }
        }
    }
}
