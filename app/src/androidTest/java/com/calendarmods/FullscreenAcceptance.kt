package com.calendarmods

import android.app.ActivityManager
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Build
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager

/** Exercise window dispatch, including the exit hold that sits above the individual calendar views. */
internal fun CompatAcceptance.verifyFullscreen(host: MainActivity, checks: MutableList<String>) {
    fun field(name: String) = MainActivity::class.java.getDeclaredField(name).apply { isAccessible = true }
    fun call(name: String) = MainActivity::class.java.getDeclaredMethod(name).apply { isAccessible = true }.invoke(host)
    val fullscreen = field("immersive")
    val indicator = field("exitHold").get(host) as View
    val root = field("root").get(host) as ViewGroup
    val style = field("style")
    val previous = style.get(host)
    val policy = host.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
    val owner = Build.VERSION.SDK_INT >= 21 && policy?.isDeviceOwnerApp(host.packageName) == true
    val manager = host.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    @Suppress("DEPRECATION")
    fun locked() = when {
        Build.VERSION.SDK_INT >= 23 -> manager.lockTaskModeState == ActivityManager.LOCK_TASK_MODE_LOCKED
        Build.VERSION.SDK_INT >= 21 -> manager.isInLockTaskMode
        else -> false
    }
    fun awaitState(message: String, timeout: Long = 8_000, condition: () -> Boolean) {
        val end = SystemClock.uptimeMillis() + timeout
        var done = false
        while (!done && SystemClock.uptimeMillis() < end) {
            checkedMain { done = condition() }
            if (!done) Thread.sleep(40)
        }
        check(done) { message }
    }
    var start = 0L
    fun touch(action: Int, x: Float = root.width * .5f) {
        val now = SystemClock.uptimeMillis()
        if (action == MotionEvent.ACTION_DOWN) start = now
        val event = MotionEvent.obtain(start, now, action, x, root.height * .3f, 0)
        try { host.dispatchTouchEvent(event) } finally { event.recycle() }
    }
    fun checkBackBlocked() {
        for (key in listOf(KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_HOME, KeyEvent.KEYCODE_APP_SWITCH)) {
            check(host.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key)))
            check(host.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, key)))
        }
        host.onBackPressed()
        check(fullscreen.getBoolean(host) && !host.isFinishing)
    }
    try {
        checkedMain { if (fullscreen.getBoolean(host)) call("exitImmersive") }
        if (owner) awaitState("Restored fullscreen did not unlock") { !locked() }
        checkedMain {
            style.set(host, ThemeStyle(interactive = true, screensaver = true))
            call("enterImmersive")
            checkBackBlocked()
            call("showScreensaver")
            checkBackBlocked()
            check(field("screenSaver").get(host) != null)
            call("dismissScreensaver")
        }
        awaitState("Fullscreen did not gain focus") { host.hasWindowFocus() && indicator.width > 0 }
        if (owner) awaitState("Device owner did not lock the fullscreen task") { locked() }
        checkedMain { touch(MotionEvent.ACTION_DOWN) }
        awaitState("Hold did not reveal the pie") { indicator.isShown }
        checkedMain {
            check(indicator.left > 0 && indicator.left < indicator.width)
            check(root.height - indicator.bottom in 1..indicator.height)
            touch(MotionEvent.ACTION_UP)
            check(!indicator.isShown && fullscreen.getBoolean(host))
            touch(MotionEvent.ACTION_DOWN)
        }
        awaitState("Second hold did not start") { indicator.isShown }
        checkedMain {
            touch(MotionEvent.ACTION_MOVE, root.width * .8f)
            check(!indicator.isShown)
            touch(MotionEvent.ACTION_CANCEL)
            touch(MotionEvent.ACTION_DOWN)
        }
        awaitState("Third hold did not start") { indicator.isShown }
        checkedMain {
            touch(MotionEvent.ACTION_CANCEL)
            check(!indicator.isShown && fullscreen.getBoolean(host))
            touch(MotionEvent.ACTION_DOWN)
        }
        Thread.sleep(1_800L)
        checkedMain {
            check(indicator.isShown && fullscreen.getBoolean(host))
            val bitmap = Bitmap.createBitmap(indicator.width, indicator.height, Bitmap.Config.ARGB_8888)
            try {
                indicator.draw(Canvas(bitmap))
                val filled = bitmap.getPixel(bitmap.width * 3 / 4, bitmap.height / 2)
                val empty = bitmap.getPixel(bitmap.width / 4, bitmap.height / 2)
                check(Color.alpha(filled) in 1..254 && Color.red(filled) > Color.red(empty))
                check(bitmap.getPixel(0, 0) == Color.TRANSPARENT)
            } finally { bitmap.recycle() }
        }
        while (SystemClock.uptimeMillis() - start < 3_800L) {
            checkedMain { check(fullscreen.getBoolean(host)) { "Exited before four seconds" } }
            Thread.sleep(60)
        }
        awaitState("Holding still did not exit without an UP event") { !fullscreen.getBoolean(host) }
        check(SystemClock.uptimeMillis() - start >= 4_000L)
        checkedMain {
            touch(MotionEvent.ACTION_UP)
            check(indicator.parent == null && !fullscreen.getBoolean(host))
            check(host.window.attributes.flags and WindowManager.LayoutParams.FLAG_FULLSCREEN == 0)
            check(host.window.decorView.systemUiVisibility and View.SYSTEM_UI_FLAG_HIDE_NAVIGATION == 0)
        }
        checks += "fullscreen ignores delivered navigation keys, cancels interrupted holds, draws a translucent" +
            " bottom-left pie, exits after four seconds without release and restores window flags"
        if (owner) {
            awaitState("Preview remained locked") { !locked() }
            checkedMain { call("enterImmersive") }
            awaitState("Second entry failed to lock") { locked() }
            checkedMain { call("exitImmersive") }
            awaitState("Second exit failed to unlock") { !locked() }
            checks += "device owner locks and unlocks on successive fullscreen visits"
        }
    } finally {
        checkedMain {
            call("exitImmersive")
            style.set(host, previous)
        }
    }
}
