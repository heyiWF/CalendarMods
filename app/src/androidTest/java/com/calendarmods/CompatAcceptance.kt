package com.calendarmods

import android.app.Instrumentation
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.TextView
import java.io.File

/** Runs against framework widgets and real font/resource implementations, including API 14. */
class CompatAcceptance : Instrumentation() {
    private var faceOnly = false
    private var fullscreenOnly = false
    private var testHome = false
    override fun onCreate(arguments: Bundle?) {
        faceOnly = arguments?.getString("face") == "true"
        fullscreenOnly = arguments?.getString("fullscreen") == "true"
        testHome = arguments?.getString("home") == "true"
        super.onCreate(arguments); start()
    }
    override fun onStart() {
        val checks = mutableListOf<String>()
        var activity: MainActivity? = null
        try {
            activity = startActivitySync(Intent(targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as MainActivity
            val host = activity
            val loaded = MainActivity::class.java.getDeclaredField("loaded").apply { isAccessible = true }
            // First launch on the ARM software emulator can spend over ten seconds reading data.
            val loadDeadline = android.os.SystemClock.uptimeMillis() + 60_000L
            var ready = false
            while (!ready && android.os.SystemClock.uptimeMillis() < loadDeadline) {
                checkedMain { ready = loaded.getBoolean(host) }
                if (!ready) Thread.sleep(100)
            }
            check(ready) { "Calendar did not load" }
            if (testHome) verifyHome(host, checks)
            if (fullscreenOnly) {
                verifyFullscreen(host, checks)
                finish(android.app.Activity.RESULT_OK, Bundle().apply { putString("stream", "PASS: " + checks.joinToString("; ")) })
                return
            }
            if (faceOnly) {
                verifyFaceBrightness(host, checks)
                verifyFaceRotation(host, checks)
                finish(android.app.Activity.RESULT_OK, Bundle().apply { putString("stream", "PASS: " + checks.joinToString("; ")) })
                return
            }
            val external = targetContext.getExternalFilesDir(null)?.let { File(it, "acceptance") }
            val output = external?.takeIf { (it.isDirectory || it.mkdirs()) && it.canWrite() }
                ?: File(targetContext.filesDir, "acceptance").apply { check(isDirectory || mkdirs()) }
            val data = CalendarData.create(PlainDate.of(2026, 12, 16))
            check(data.fromMasterSung && data.recommends.isEmpty() &&
                data.avoids == listOf("日值岁破大事勿用")) { "Missing bundled almanac warning" }
            check(CalendarData.create(PlainDate.of(2028, 1, 31)).avoids == listOf("动土", "开渠", "栽种"))
            check(!CalendarData.create(PlainDate.of(2028, 2, 1)).fromMasterSung)
            checks += "the APK reads Master Sung entries and falls back after the last published day"
            // A throwaway surface: the measuring plate only needs real font metrics.
            val probeBitmap = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
            checkedMain {
                val scales = listOf(ThemeStyle.MIN_FONT_SCALE, ThemeStyle.DEFAULT_FONT_SCALE,
                    ThemeStyle.MAX_FONT_SCALE)
                for ((w, h) in listOf(360 to 640, 640 to 360)) {
                    for (dark in listOf(false, true)) {
                        val scheme = CalendarTheme.DAILY.scheme(dark)
                        for (scale in scales) {
                            val page = PaperView(host)
                            page.setPage(CalendarTheme.DAILY, data, ThemeStyle(fontScale = scale),
                                false, dark)
                            page.layout(0, 0, w, h)
                            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            page.draw(Canvas(bitmap))
                            val paper = scheme.paper.toInt()
                            var ink = 0
                            for (y in 0 until h step 2) for (x in 0 until w step 2) {
                                if (bitmap.getPixel(x, y) != paper) ink++
                            }
                            check(ink > w * h / 200) {
                                "Page printed almost nothing at $w x $h, scale $scale, dark $dark ($ink pixels)"
                            }
                            // The page keeps its bottom border: nothing is clipped off the screen.
                            for (y in h - 3 until h) for (x in 0 until w) {
                                check(bitmap.getPixel(x, y) == paper) {
                                    "Ink reached the bottom edge at $w x $h, scale $scale, dark $dark (row $y)"
                                }
                            }
                            check(bitmap.getPixel(0, 0) == paper) {
                                "Page did not fill its top-left corner at $w x $h, dark $dark"
                            }
                            // The date line ends inside the page edge instead of running past it.
                            for (y in 2 until 34) for (x in w - 8 until w) {
                                check(bitmap.getPixel(x, y) == paper) {
                                    "The date line ran past its right margin at $w x $h," +
                                        " scale $scale, dark $dark (column $x)"
                                }
                            }
                            // Landscape keeps one separator under the date line: the month grid
                            // must not add a second, fainter rule of its own above the weekday row.
                            // Anti-aliasing spreads one rule over two rows, so count rule bands.
                            if (w > h) {
                                var rules = 0
                                var inRule = false
                                for (y in 0 until h / 3) {
                                    val solid = (w * 55 / 100 until w).count { x ->
                                        bitmap.getPixel(x, y) != paper
                                    } > (w - w * 55 / 100) * 17 / 20
                                    if (solid && !inRule) rules++
                                    inRule = solid
                                }
                                check(rules == 1) {
                                    "The landscape page printed $rules horizontal rules above the" +
                                        " month grid at $w x $h, scale $scale (expected 1)"
                                }
                            }
                            File(output, "daily-$w-${(scale * 100).toInt()}-${if (dark) "dark" else "light"}.png")
                                .outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                            bitmap.recycle()
                        }
                    }
                }
                checks += "portrait and landscape pages print date, clock, 宜忌 and the month grid" +
                    " at 85%, 100% and 140% on both sheets without clipping the page edge," +
                    " and landscape keeps a single separator under the date line"

                // The lunar run can carry a three-character festival on top of a six-character
                // lunar name. Measure the date line instead of trusting the render: the weekday
                // run must stop before the lunar run starts, at every size and both orientations.
                var tightest = 1f
                for (date in listOf(PlainDate.of(2026, 1, 26), PlainDate.of(2026, 10, 18),
                    PlainDate.of(2026, 9, 25), PlainDate.of(2026, 11, 6))) {
                    val day = CalendarData.create(date)
                    for ((w, h) in listOf(360 to 640, 640 to 360)) {
                        for (scale in listOf(ThemeStyle.MIN_FONT_SCALE, ThemeStyle.DEFAULT_FONT_SCALE,
                            ThemeStyle.MAX_FONT_SCALE)) {
                            val page = DailyPage(CalendarTheme.DAILY.scheme(false), day,
                                clockFace(true), w > h, w.toFloat(), h.toFloat(), false, 0L, scale)
                            val plate = Plate(Canvas(probeBitmap), 0)
                            val span = page.headerSpan(plate, scale)
                            check(span.leftEnd < span.lunarLeft) {
                                "The date line collided on ${day.lunarHeadline} at $w x $h," +
                                    " scale $scale (${span.leftEnd} vs ${span.lunarLeft})"
                            }
                            tightest = minOf(tightest, span.size / (DailyPage.HEADER_SIZE * scale))
                        }
                    }
                }
                // Nine characters is the longest a name, a term and a festival can make together.
                val worst = DailyPage(CalendarTheme.DAILY.scheme(false),
                    CalendarData.create(PlainDate.of(2026, 11, 6)), clockFace(true), false,
                    360f, 640f, false, 0L, ThemeStyle.MAX_FONT_SCALE)
                for (headline in listOf("十一月三十重阳节", "十一月三十腊八节", "十二月初八平安夜")) {
                    val span = worst.headerSpan(Plate(Canvas(probeBitmap), 0),
                        ThemeStyle.MAX_FONT_SCALE, headline)
                    check(span.leftEnd < span.lunarLeft) {
                        "A nine-character headline collided at 140% ($headline:" +
                            " ${span.leftEnd} vs ${span.lunarLeft})"
                    }
                    tightest = minOf(tightest, span.size / (DailyPage.HEADER_SIZE * ThemeStyle.MAX_FONT_SCALE))
                }
                checks += "the date line keeps its gap when the lunar run carries a term or a" +
                    " three-character festival: it shrinks to ${(tightest * 100).toInt()}% of the" +
                    " date size at worst, and the weekday run stops short of the lunar run"

                // The 12-hour reading is wider than 24-hour: it must still fit the same column.
                for (hour24 in listOf(true, false)) {
                    val page = PaperView(host)
                    page.setPage(CalendarTheme.DAILY, data, ThemeStyle(hour24 = hour24), false, false)
                    page.layout(0, 0, 360, 640)
                    val bitmap = Bitmap.createBitmap(360, 640, Bitmap.Config.ARGB_8888)
                    page.draw(Canvas(bitmap))
                    val paper = CalendarTheme.DAILY.scheme(false).paper.toInt()
                    for (y in 637 until 640) for (x in 0 until 360) {
                        check(bitmap.getPixel(x, y) == paper) {
                            "The ${if (hour24) "24" else "12"}-hour page was clipped at the bottom (row $y)"
                        }
                    }
                    File(output, "daily-360-${if (hour24) "24h" else "12h"}.png").outputStream().use {
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                    }
                    bitmap.recycle()
                }
                checks += "both clock readings print inside the page"

                // Fixed AM/PM readings, weekends, long headlines and both orientations.
                for (date in listOf(PlainDate.of(2026, 11, 6), PlainDate.of(2026, 11, 7),
                    PlainDate.of(2026, 11, 8), PlainDate.of(2026, 1, 26))) {
                    for ((w, h) in listOf(360 to 640, 640 to 360)) {
                        for (scale in scales) for (period in listOf("上午", "下午")) {
                            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            val scheme = CalendarTheme.DAILY.scheme(false)
                            val page = DailyPage(scheme, CalendarData.create(date),
                                ClockFace(period, "12", "58"), w > h, w.toFloat(), h.toFloat(),
                                false, 0L, scale)
                            page.draw(Canvas(bitmap))
                            val paper = scheme.paper.toInt()
                            for (y in 0 until h) for (x in listOf(0, 1, w - 2, w - 1)) {
                                // Landscape's separator intentionally runs to both edges.
                                if (w < h) check(bitmap.getPixel(x, y) == paper) {
                                    "12-hour content escaped its column at $w/$h/$scale/$period"
                                }
                            }
                            for (y in h - 3 until h) for (x in 0 until w) {
                                check(bitmap.getPixel(x, y) == paper)
                            }
                            val redPixels = (0 until 48).sumOf { y ->
                                (0 until w).count { x -> bitmap.getPixel(x, y) == scheme.accent.toInt() }
                            }
                            check((redPixels > 0) == (date.dayOfWeek >= 6)) {
                                "Header weekend colour does not match $date"
                            }
                            if (scale == 1f && date.dayOfMonth == 8) {
                                File(output, "type-$w-$period.png").outputStream().use {
                                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                                }
                            }
                            bitmap.recycle()
                        }
                    }
                }
                checks += "AM/PM, weekend header colours and typography fit across orientations and scales"

                var value = ThemeStyle()
                lateinit var dialog: StyleSheetDialog
                dialog = StyleSheetDialog(host, CalendarTheme.DAILY, value, object : StyleSheetDialog.Listener {
                    override fun onChanged(style: ThemeStyle) { value = style; dialog.update(value) }
                })
                dialog.show()
                val decor = dialog.window!!.decorView
                val labels = descendants(decor).filterIsInstance<TextView>()
                val homeRow = labels.first { it.text.toString() == "开机启动" }.parent.parent as ViewGroup
                check(descendants(homeRow).filterIsInstance<CheckBox>().single().isChecked == HomeLauncher.enabled(host))
                val label = labels.first { it.text.toString() == "翻页动画" }
                val row = label.parent.parent as ViewGroup
                val box = descendants(row).filterIsInstance<CheckBox>().single()
                check(box.isChecked)
                row.performClick()
                check(!value.pageAnimation && !box.isChecked)
                check(descendants(decor).any { it === label }) { "Setting rebuilt its controls" }
                box.performClick()
                check(value.pageAnimation && box.isChecked)
                // The font slider mirrors the stored scale and the sheet keeps its controls.
                val sliders = descendants(decor).filterIsInstance<android.widget.SeekBar>()
                val slider = sliders.first { it.tag == "font" }
                check(slider.max > 0)
                dialog.update(value.copy(fontScale = ThemeStyle.MAX_FONT_SCALE))
                check(slider.progress == slider.max) {
                    "Font slider did not follow the stored scale (${slider.progress} of ${slider.max})"
                }
                dialog.update(value.copy(fontScale = ThemeStyle.MIN_FONT_SCALE))
                check(slider.progress == 0) { "Font slider did not reach its minimum" }
                check(descendants(decor).any { it === label }) { "Font slider rebuilt its controls" }

                // 24-hour switch: on by default, bound both ways and persisted through the style.
                val hourLabel = labels.first { it.text.toString() == "24小时制" }
                val hourRow = hourLabel.parent.parent as ViewGroup
                val hourBox = descendants(hourRow).filterIsInstance<CheckBox>().single()
                check(hourBox.isChecked && value.hour24)
                hourRow.performClick()
                check(!value.hour24 && !hourBox.isChecked) { "The 24-hour switch did not reach the style" }
                hourRow.performClick()
                check(value.hour24 && hourBox.isChecked) { "The 24-hour switch did not come back" }
                check(descendants(decor).any { it === hourLabel }) { "The 24-hour switch rebuilt its row" }

                val blinkRow = labels.first { it.text.toString() == "时钟冒号闪烁" }.parent.parent as ViewGroup
                val blinkBox = descendants(blinkRow).filterIsInstance<CheckBox>().single()
                val styles = ThemeStyleStore(host)
                val previous = styles.read()
                try {
                    check(!value.blinkColon && !blinkBox.isChecked)
                    blinkRow.performClick()
                    styles.save(value)
                    check(blinkBox.isChecked && ThemeStyleStore(host).read().blinkColon)
                    blinkBox.performClick()
                    check(!value.blinkColon && !blinkBox.isChecked)
                } finally { styles.save(previous) }

                // Dark mode: four exclusive choices, exactly one selected, bound two ways.
                val darkLabel = labels.first { it.text.toString() == "始终深色" }
                val darkRow = darkLabel.parent.parent as ViewGroup
                val darkRadio = descendants(darkRow).filterIsInstance<android.widget.RadioButton>().single()
                check(!darkRadio.isChecked && value.darkMode == DarkMode.OFF)
                darkRadio.performClick()
                check(value.darkMode == DarkMode.ON && darkRadio.isChecked) {
                    "Dark mode radio did not reach the stored style"
                }
                check(descendants(decor).filterIsInstance<android.widget.RadioButton>().count { it.isChecked } == 1) {
                    "Dark mode choices are not exclusive"
                }
                dialog.update(value.copy(darkMode = DarkMode.SCHEDULE))
                val hourBars = sliders.filter { it.tag == "dark-hours" }
                val windowRows = descendants(decor).first { it.tag == "dark-window" }
                check(hourBars.size == 2 && windowRows.visibility == View.VISIBLE) {
                    "The night window only shows while 定时切换 is in use"
                }
                check(hourBars[0].progress == ThemeStyle.DEFAULT_DARK_FROM)
                check(hourBars[1].progress == ThemeStyle.DEFAULT_DARK_TO)
                dialog.update(value.copy(darkMode = DarkMode.ON))
                check(windowRows.visibility == View.GONE) {
                    "The night window stayed visible for a fixed source"
                }
                dialog.update(value.copy(darkMode = DarkMode.OFF))
                dialog.dismiss()
                checks += "style sheet: label/checkbox parity, font slider binding, the 24-hour switch," +
                    " exclusive dark mode choices and the night-window rows"
            }
            // A forced dark style must reach the window, the chooser and the retained page.
            val applyStyle = MainActivity::class.java
                .getDeclaredMethod("applyStyle", ThemeStyle::class.java).apply { isAccessible = true }
            val darkField = MainActivity::class.java.getDeclaredField("dark").apply { isAccessible = true }
            val chooserField = MainActivity::class.java.getDeclaredField("chooser").apply { isAccessible = true }
            val paperField = MainActivity::class.java.getDeclaredField("paper").apply { isAccessible = true }
            val page = paperField.get(host) as PaperView
            checkedMain { applyStyle.invoke(host, ThemeStyle(darkMode = DarkMode.ON)) }
            Thread.sleep(250)
            checkedMain {
                check(darkField.getBoolean(host)) { "Dark mode did not reach the window" }
                check((chooserField.get(host) as ChooserView).dark) { "The chooser kept the light sheet" }
            }
            checkedMain { applyStyle.invoke(host, ThemeStyle()) }
            Thread.sleep(250)
            checkedMain {
                check(!darkField.getBoolean(host)) { "The light sheet did not come back" }
                check(!(chooserField.get(host) as ChooserView).dark)
            }
            checks += "forced dark mode reaches the window and the chooser, and reverts cleanly"
            val enter = MainActivity::class.java.getDeclaredMethod("enterImmersive").apply { isAccessible = true }
            val exit = MainActivity::class.java.getDeclaredMethod("exitImmersive").apply { isAccessible = true }
            checkedMain {
                enter.invoke(host)
                val motion = MotionSettings.enabled(host)
                if (motion) {
                    val animator = MainActivity::class.java.getDeclaredField("screenAnimation")
                        .apply { isAccessible = true }.get(host) as android.animation.ValueAnimator
                    animator.currentPlayTime = animator.duration / 2
                    check(page.alpha > 0f && page.alpha < 1f)
                }
            }
            waitForIdleSync()
            checkedMain {
                // Fullscreen owns the whole display: when the navigation bar hides, the page
                // reaches the physical bottom instead of leaving a strip of window colour.
                if (android.os.Build.VERSION.SDK_INT >= 17) {
                    val real = android.graphics.Point()
                    @Suppress("DEPRECATION")
                    host.windowManager.defaultDisplay.getRealSize(real)
                    val decor = host.window.decorView
                    check(decor.height == real.y && page.height >= decor.height) {
                        "The page stopped at the system-bar gap: page ${page.height}," +
                            " decor ${decor.height}, display ${real.y}"
                    }
                }
                exit.invoke(host)
                check((page.parent != null) == MotionSettings.enabled(host)) {
                    "Page attachment did not follow the exit animation setting"
                }
            }
            val deadline = android.os.SystemClock.uptimeMillis() + 10_000L
            var detached = false
            while (!detached && android.os.SystemClock.uptimeMillis() < deadline) {
                checkedMain { detached = page.parent == null }
                if (!detached) Thread.sleep(50)
            }
            check(detached) { "Fullscreen exit did not remove the page" }
            checks += "fullscreen entry/exit animate and interrupted entry retains the outgoing page," +
                " and the fullscreen page reaches the bottom of the display"
            verifyHistoryRegressions(host, checks)
            verifyIdleAndMonth(host, checks)
            verifyFullscreen(host, checks)
            val result = Bundle().apply { putString("stream", "PASS: ${checks.joinToString("; ")}\n") }
            finish(android.app.Activity.RESULT_OK, result)
        } catch (failure: Throwable) {
            finish(android.app.Activity.RESULT_CANCELED, Bundle().apply { putString("stream", "FAIL: ${android.util.Log.getStackTraceString(failure)}") })
        } finally { activity?.let { checkedMain { it.finish() } } }
    }
    // Only opt in on an isolated emulator. Changing HOME candidates may reset a user's preference.
    private fun verifyHome(host: MainActivity, checks: MutableList<String>) {
        fun entries(category: String): List<String> {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(category).setPackage(host.packageName)
            val flags = if (category == Intent.CATEGORY_HOME) PackageManager.MATCH_DEFAULT_ONLY else 0
            return host.packageManager.queryIntentActivities(intent, flags).map { it.activityInfo.name }
        }
        fun checkEntries(enabled: Boolean) {
            check(entries(Intent.CATEGORY_LAUNCHER) == listOf(MainActivity::class.java.name))
            val expected = if (enabled) listOf("com.calendarmods.HomeAlias") else emptyList()
            check(entries(Intent.CATEGORY_HOME) == expected)
            check(HomeLauncher.enabled(host) == enabled)
        }
        val picker = IntentFilter(android.provider.Settings.ACTION_HOME_SETTINGS)
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            val roles = host.getSystemService(android.app.role.RoleManager::class.java)
            roles?.createRequestRoleIntent(android.app.role.RoleManager.ROLE_HOME)?.action?.let { picker.addAction(it) }
        }
        val monitor = addMonitor(picker, ActivityResult(android.app.Activity.RESULT_CANCELED, null), true)
        try {
            checkedMain {
                checkEntries(false)
                val dialog = StyleSheetDialog(host, CalendarTheme.DAILY, ThemeStyle(), object : StyleSheetDialog.Listener {
                    override fun onChanged(style: ThemeStyle) = error("Home setting changed the calendar style")
                })
                try {
                    dialog.show()
                    val label = descendants(dialog.window!!.decorView).filterIsInstance<TextView>()
                        .first { it.text.toString() == "开机启动" }
                    val row = label.parent.parent as ViewGroup
                    val box = descendants(row).filterIsInstance<CheckBox>().single()
                    check(!box.isChecked)
                    row.performClick()
                    check(box.isChecked)
                    checkEntries(true)
                    if (android.os.Build.VERSION.SDK_INT >= 21) check(monitor.hits == 1)
                    box.performClick()
                    check(!box.isChecked)
                    checkEntries(false)
                } finally {
                    dialog.dismiss()
                    if (HomeLauncher.enabled(host)) HomeLauncher.setEnabled(host, false)
                }
            }
        } finally { removeMonitor(monitor) }
        checks += "boot switch adds and removes only the Home entry and keeps the app icon"
    }

    internal fun checkedMain(block: () -> Unit) {
        var failure: Throwable? = null
        runOnMainSync { try { block() } catch (error: Throwable) { failure = error } }
        failure?.let { throw it }
    }
    private fun descendants(view: View): List<View> = listOf(view) +
        if (view is ViewGroup) (0 until view.childCount).flatMap { descendants(view.getChildAt(it)) } else emptyList()
}
