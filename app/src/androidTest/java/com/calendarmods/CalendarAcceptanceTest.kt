package com.calendarmods

import android.accessibilityservice.AccessibilityService
import android.app.Activity
import android.app.Instrumentation
import android.app.UiAutomation
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.runtime.key
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** Exercises the actual Android font rasterizer, bitmap decoders, system bars and touch dispatch. */
class CalendarAcceptanceInstrumentation : Instrumentation() {
    private lateinit var arguments: Bundle
    private lateinit var activities: ActivityMonitor
    private val results = mutableListOf<String>()
    private val output by lazy { File(targetContext.cacheDir, "proofs").apply { mkdirs() } }

    override fun onCreate(arguments: Bundle?) {
        this.arguments = arguments ?: Bundle()
        super.onCreate(arguments)
        start()
    }

    override fun onStart() {
        val report = Bundle()
        val preferences = targetContext.getSharedPreferences("calendar", 0)
        val hadSetting = preferences.contains("immersive")
        val immersive = preferences.getBoolean("immersive", false)
        var code = Activity.RESULT_OK
        try {
            if (arguments.getString("uiOnly") != "true") verifyPrints()
            if (arguments.getString("printOnly") != "true") {
                preferences.edit().putBoolean("immersive", false).commit()
                verifyReader()
            }
        } catch (problem: Throwable) {
            code = Activity.RESULT_CANCELED
            results += problem.stackTraceToString()
        } finally {
            if (::activities.isInitialized) {
                runOnMainSync { activities.lastActivity?.finish() }
                removeMonitor(activities)
            }
            val edit = preferences.edit()
            if (hadSetting) edit.putBoolean("immersive", immersive) else edit.remove("immersive")
            edit.commit()
            report.putString("stream", results.joinToString("\n", "\n", "\n"))
            finish(code, report)
        }
    }

    private fun verifyPrints() {
        val assets = targetContext.assets
        val edition = PaperBook(assets.open("almanac/2027.json").bufferedReader().use { it.readText() })
        val shop = PrintShop(assets)
        val names = requireNotNull(assets.list("almanac/illustrations"))
        check(names.size == 65)
        for (name in names) {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            assets.open("almanac/illustrations/$name").use { BitmapFactory.decodeStream(it, null, options) }
            check(options.outWidth * options.outHeight >= 1_500_000) { name }
        }
        val proofs = arguments.getString("proofs") == "all"
        val width = arguments.getString("width")?.toIntOrNull()?.coerceIn(840, 2800) ?: PAGE_WIDTH
        for (day in edition.days + listOf<Leaf?>(null)) {
            val bitmap = shop.print(day, width)
            val name = day?.date?.toString() ?: "century"
            try {
                val red = day == null || day.red
                var upper = 0
                var lower = 0
                var green = 0
                var vermilion = 0
                for (y in 0 until bitmap.height step 7) {
                    for (x in 0 until bitmap.width step 7) {
                        val c = bitmap.getPixel(x, y)
                        val strength = Color.red(c) - Color.green(c)
                        if (strength > 60) vermilion++
                        if (strength < -50) green++
                        if (strength > 60 || strength < -50) {
                            if (y < bitmap.height * .56) upper++ else lower++
                        }
                        if (day != null) check(if (red) strength >= 0 else strength <= 0) { "$name wrong ink at $x,$y" }
                    }
                }
                val area = bitmap.width * bitmap.height / 49
                if (day == null) {
                    check(green > area / 30 && vermilion > area / 30) { "Chart inks $green/$vermilion" }
                }
                check(upper > area / 80 && lower > area / 28) { "$name missing ink $upper/$lower" }
                if (proofs || day == null || day.ordinal in listOf(1, 2, 37, 38, 39, 71, 281, 365)) {
                    File(output, "$name.png").outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                }
            } finally {
                bitmap.recycle()
            }
            if (day != null && day.ordinal % 50 == 0) sendStatus(0, Bundle().apply {
                putString("stream", "Rendered ${day.ordinal} daily pages\n")
            })
        }
        results += "65 high-resolution plates and all 365 dates plus the century chart rendered at $width px"
    }

    private fun verifyReader() {
        activities = addMonitor(MainActivity::class.java.name, null, false)
        startActivitySync(Intent(targetContext, MainActivity::class.java).addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK,
        ))
        await("initial page") { nodes().any { it.tag?.startsWith("paper-") == true } }
        val rotate = arguments.getString("rotate") == "true"
        fun rotationSetting(key: String) = uiAutomation.executeShellCommand("settings get system $key").let {
            android.os.ParcelFileDescriptor.AutoCloseInputStream(it).bufferedReader().use { input -> input.readText().trim() }
        }
        val rotation = rotationSetting("user_rotation").toIntOrNull() ?: activities.lastActivity.display.rotation
        val autoRotate = rotationSetting("accelerometer_rotation")
        try {
            if (rotate) rotate(0)
            testControls()
            if (rotate) {
                rotate(1)
                awaitTag("paper-37")
                capture("landscape")
                if (has("nav-rail")) {
                    press("toggle-rail")
                    await("navigation expanded") { tagged("toggle-rail")?.stateDescription == "已展开" }
                    capture("expanded")
                    press("toggle-rail")
                    await("navigation collapsed") { tagged("toggle-rail")?.stateDescription == "已收起" }
                }
                press("nav-Century")
                awaitTag("paper-century")
                capture("chart-landscape")
                press("nav-Day")
                awaitTag("paper-37")
                press("today")
                awaitTag("paper-" + (LocalDate.now().pageIndex() + 1))
                capture("landscape-day")
                press("nav-Year")
                awaitTag("date-picker")
                capture("landscape-index")
                press("nav-Day")
                rotate(0)
            }
            verifyMidnight()
        } finally {
            if (rotate) {
                uiAutomation.setRotation(rotation)
                if (autoRotate != "0") uiAutomation.setRotation(UiAutomation.ROTATION_UNFREEZE)
            }
        }
    }

    private fun testControls() {
        awaitTag("nav-Day")
        await("navigation") { has("bottom-bar") || has("nav-rail") }
        arguments.getString("navigation")?.let { awaitTag(it) }
        val initial = LocalDate.now().pageIndex() + 1
        awaitTag("paper-$initial")
        verifyTitle()
        capture("initial")
        press("nav-Year")
        awaitTag("date-picker")
        capture("year")
        val month = firstDate.plusDays(initial - 1L).monthValue
        val alternate = if (month == 12) 11 else month + 1
        press("month-$alternate")
        await("month chip") { nodes().any { it.isVisibleToUser && it.text?.toString() == "2027年${alternate}月" } }
        SystemClock.sleep(680)
        capture("month")
        val date = LocalDate.of(EDITION, alternate, 8)
        fun cell() = nodes().firstOrNull {
            it.isVisibleToUser && (it.text?.contains("${alternate}月8日") == true || it.text?.toString() == "8" ||
                it.contentDescription?.contains("${alternate}月8日") == true)
        }
        await("8th day of the month") { cell() != null }
        tap(area(checkNotNull(cell())))
        awaitTag("paper-" + date.dayOfYear)
        press("today")
        awaitTag("paper-$initial")
        press("nav-Find")
        awaitTag("query")
        capture("search")
        pressText("普庵祖师诞")
        awaitTag("result-4")
        awaitTag("result-358")
        capture("two-observances")
        press("result-358")
        awaitTag("paper-358")
        verifyTitle()
        capture("long-date")
        press("nav-Find")
        press("result-4")
        awaitTag("paper-4")
        press("read")
        awaitTag("text-reading")
        capture("reading")
        back()
        awaitTag("paper-4")
        press("nav-Find")
        pressText("春节")
        awaitTag("result-37")
        checkSearchInput()
        press("result-37")
        awaitTag("paper-37")
        capture("new-year")
        press("fullscreen")
        bars(true)
        capture("immersive")
        swipe("paper-37", true)
        awaitTag("paper-38")
        doubleTap("paper-38")
        await("zoom") { tagged("paper-38")?.stateDescription == "已放大" }
        capture("zoom")
        back()
        await("reset zoom") { tagged("paper-38")?.stateDescription == "整页" }
        bars(true)
        back()
        bars(false)
        swipe("paper-38", false)
        awaitTag("paper-37")
        press("nav-Century")
        awaitTag("paper-century")
        capture("chart")
        press("paper-century", long = true)
        awaitTag("text-reading")
        back()
        awaitTag("paper-century")
        back()
        awaitTag("paper-37")
        results += "Navigation, date index, search, both observances, reading, swipes, zoom, immersive mode and Back passed"
    }

    private fun verifyTitle() {
        for (tag in listOf("app-title", "app-subtitle")) {
            awaitTag(tag)
            val value = checkNotNull(tagged(tag))
            check(!value.contentDescription.isNullOrBlank() && !value.text.isNullOrBlank()) { "Empty $tag" }
            check(!value.text.contains('…')) { "Truncated $tag" }
        }
    }

    private fun checkSearchInput() {
        press("query")
        fun input() = nodes().firstOrNull { it.isEditable && it.isFocused && it.isVisibleToUser }
        await("focused search") { input() != null }
        SystemClock.sleep(550)
        val action = AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_TEXT
        check(checkNotNull(input()).performAction(action.id, Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, "2027-02-06")
        }))
        await("date query results") { has("result-37") && !has("result-38") }
        results += "Expanded search accepted a typed ISO date and filtered the selected festival"
    }

    private fun verifyMidnight() {
        val initial = ZonedDateTime.of(2027, 6, 30, 23, 59, 56, 0, ZoneId.systemDefault())
        val start = SystemClock.elapsedRealtime()
        val clock = CalendarClock { initial.plusNanos((SystemClock.elapsedRealtime() - start) * 1_000_000) }
        runOnMainSync { (activities.lastActivity as MainActivity).setContent { key(clock) { CalendarApp(clock) } } }
        awaitTag("paper-" + initial.dayOfYear)
        awaitTag("paper-" + initial.plusDays(1).dayOfYear)
        capture("midnight")
        val secondStart = SystemClock.elapsedRealtime()
        val second = CalendarClock { initial.plusNanos((SystemClock.elapsedRealtime() - secondStart) * 1_000_000) }
        runOnMainSync { (activities.lastActivity as MainActivity).setContent { key(second) { CalendarApp(second) } } }
        awaitTag("paper-" + initial.dayOfYear)
        swipe("paper-" + initial.dayOfYear, false)
        val manual = "paper-" + initial.minusDays(1).dayOfYear
        awaitTag(manual)
        check(second.now().dayOfYear == initial.dayOfYear)
        await("second simulated midnight") { second.now().dayOfYear != initial.dayOfYear }
        SystemClock.sleep(950)
        check(has(manual))
        press("today")
        awaitTag("paper-" + initial.plusDays(1).dayOfYear)
        results += "The app followed a simulated midnight on today and kept a manually selected date across midnight"
    }

    private val AccessibilityNodeInfo.tag get() = viewIdResourceName
    private fun tagged(tag: String) = nodes().firstOrNull { it.tag == tag && it.isVisibleToUser }
    private fun has(tag: String) = tagged(tag) != null
    private fun awaitTag(tag: String) = await(tag) { has(tag) }

    private fun nodes(): List<AccessibilityNodeInfo> {
        if (Build.VERSION.SDK_INT >= 34) uiAutomation.clearCache()
        val result = mutableListOf<AccessibilityNodeInfo>()
        fun visit(node: AccessibilityNodeInfo?) {
            if (node == null || (Build.VERSION.SDK_INT < 34 && !node.refresh())) return
            result += node
            repeat(node.childCount) { visit(node.getChild(it)) }
        }
        visit(uiAutomation.rootInActiveWindow)
        return result
    }

    private fun await(label: String, predicate: () -> Boolean) {
        val end = SystemClock.uptimeMillis() + 15_000
        while (SystemClock.uptimeMillis() < end) {
            if (predicate()) return
            SystemClock.sleep(110)
        }
        error("Timed out waiting for $label. Visible UI " + nodes().filter {
            it.packageName == targetContext.packageName
        }.mapNotNull { it.tag ?: it.text?.take(30) })
    }

    private fun rotate(rotation: Int) {
        check(uiAutomation.setRotation(rotation))
        await("rotation $rotation") {
            activities.lastActivity?.display?.rotation == rotation && has("nav-Day")
        }
        SystemClock.sleep(800)
    }

    private fun bars(hidden: Boolean) = await("system bars hidden=$hidden") {
        var matches = false
        runOnMainSync {
            val window = activities.lastActivity?.window
            val insets = window?.decorView?.rootWindowInsets
            if (insets != null) {
                val status = insets.isVisible(WindowInsets.Type.statusBars())
                val navigation = insets.isVisible(WindowInsets.Type.navigationBars())
                val keepOn = window.attributes.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON != 0
                matches = if (hidden) !status && !navigation && keepOn else status && !keepOn
            }
        }
        matches && has("nav-Day") != hidden
    }

    private fun back() {
        check(uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK))
        SystemClock.sleep(550)
    }

    private fun area(node: AccessibilityNodeInfo) = Rect().also {
        check(node.packageName == targetContext.packageName)
        node.getBoundsInScreen(it)
        check(!it.isEmpty)
    }

    private fun inject(down: Long, action: Int, x: Float, y: Float) {
        val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, x, y, 0)
        try {
            event.source = InputDevice.SOURCE_TOUCHSCREEN
            check(uiAutomation.injectInputEvent(event, true))
        } finally {
            event.recycle()
        }
    }

    private fun tap(rect: Rect, long: Boolean = false) {
        val down = SystemClock.uptimeMillis()
        inject(down, MotionEvent.ACTION_DOWN, rect.exactCenterX(), rect.exactCenterY())
        SystemClock.sleep(if (long) ViewConfiguration.getLongPressTimeout().toLong() + 240 else 60)
        inject(down, MotionEvent.ACTION_UP, rect.exactCenterX(), rect.exactCenterY())
    }

    private fun pressText(text: String) {
        fun find() = nodes().firstOrNull { it.text?.toString() == text && it.isVisibleToUser }
        await(text) { find() != null }
        SystemClock.sleep(300)
        tap(area(requireNotNull(find())))
    }

    private fun press(tag: String, long: Boolean = false) {
        awaitTag(tag)
        SystemClock.sleep(300)
        tap(area(requireNotNull(tagged(tag))), long)
    }

    private fun doubleTap(tag: String) {
        val bounds = area(checkNotNull(tagged(tag)))
        tap(bounds)
        SystemClock.sleep(70)
        tap(bounds)
    }

    private fun swipe(tag: String, left: Boolean) {
        val bounds = area(checkNotNull(tagged(tag)))
        val delta = bounds.width() * if (left) -.63f else .63f
        val x = bounds.exactCenterX() - delta / 2
        val y = bounds.exactCenterY()
        val down = SystemClock.uptimeMillis()
        inject(down, MotionEvent.ACTION_DOWN, x, y)
        for (step in 1..20) {
            SystemClock.sleep(16)
            inject(down, MotionEvent.ACTION_MOVE, x + delta * step / 20, y)
        }
        inject(down, MotionEvent.ACTION_UP, x + delta, y)
        SystemClock.sleep(800)
    }

    private fun capture(name: String) {
        SystemClock.sleep(720)
        check(uiAutomation.rootInActiveWindow?.packageName == targetContext.packageName)
        val bitmap = checkNotNull(uiAutomation.takeScreenshot())
        try {
            File(output, "$name.png").outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        } finally {
            bitmap.recycle()
        }
    }
}
