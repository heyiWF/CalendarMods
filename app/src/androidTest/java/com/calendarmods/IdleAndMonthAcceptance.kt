package com.calendarmods

import android.app.Instrumentation
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.os.Build
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View

/** Exercise real font metrics and the gesture/lifecycle paths added with month paging and idle mode. */
internal fun Instrumentation.verifyIdleAndMonth(host: MainActivity, checks: MutableList<String>) {
    var failure: Throwable? = null
    runOnMainSync {
        try {
            val saver = ScreenSaverView(host)
            if (Build.VERSION.SDK_INT <= 22) check(saver.layerType == View.LAYER_TYPE_SOFTWARE)
            for ((w, h) in listOf(1920 to 1200, 1200 to 1920, 640 to 360)) {
                saver.layout(0, 0, w, h)
                val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                try {
                    for ((hour, minute) in listOf(0 to 0, 11 to 11, 12 to 34, 16 to 57, 20 to 28, 23 to 59)) {
                        saver.drawClock(Canvas(bitmap), formatClock(true, hour, minute))
                        fun ink(x: Int, y: Int) = bitmap.getPixel(x, y) != Color.BLACK
                        fun rowInk(y: Int) = (0 until w).any { x -> ink(x, y) }
                        fun firstColumn(from: Int, to: Int) = (0 until w).firstOrNull { x ->
                            (from..to).any { y -> ink(x, y) }
                        } ?: -1
                        fun lastColumn(from: Int, to: Int) = (w - 1 downTo 0).firstOrNull { x ->
                            (from..to).any { y -> ink(x, y) }
                        } ?: -1
                        // The date line sits under the reading: walk up over it to isolate the
                        // rows the reading itself occupies.
                        var row = h - 1
                        while (row >= 0 && !rowInk(row)) row--
                        val dateBottom = row
                        while (row >= 0 && rowInk(row)) row--
                        val dateTop = row + 1
                        while (row >= 0 && !rowInk(row)) row--
                        val readingBottom = row
                        // Every digit and the colon must leave its own ink band. A blank glyph
                        // makes this fail even when the rest of the reading still looks plausible.
                        var bands = 0
                        var previousInk = false
                        for (x in 0 until w) {
                            val columnInk = (0..readingBottom).any { y -> ink(x, y) }
                            if (columnInk && !previousInk) bands++
                            previousInk = columnInk
                        }
                        check(bands == 5) { "Clock $hour:$minute has $bands ink bands at $w x $h" }
                        // The date prints under the reading, its numerals flush with the reading's
                        // left ink and its weekday flush with the reading's right edge. Digits and
                        // Chinese characters carry different side bearings, so the two edges meet
                        // within a share of the width rather than on the pixel.
                        val tolerance = (w / 100).coerceAtLeast(2)
                        val edge = w - 1
                        check(firstColumn(dateTop, dateBottom) in
                            (firstColumn(0, readingBottom) - tolerance)..(firstColumn(0, readingBottom) + tolerance)) {
                            "The date line did not start on the reading's left edge at $w x $h"
                        }
                        check(lastColumn(dateTop, dateBottom) in
                            (lastColumn(0, readingBottom) - tolerance)..(lastColumn(0, readingBottom) + tolerance)) {
                            "The weekday did not end on the reading's right edge at $w x $h"
                        }
                        for (x in 0 until w) {
                            check(bitmap.getPixel(x, 0) == Color.BLACK)
                            check(bitmap.getPixel(x, h - 1) == Color.BLACK)
                        }
                        for (y in 0 until h) {
                            check(bitmap.getPixel(0, y) == Color.BLACK)
                            check(bitmap.getPixel(edge, y) == Color.BLACK)
                        }
                    }
                    saver.drawClock(Canvas(bitmap), formatClock(false, 12, 34))
                    check((0 until h / 2).any { y ->
                        (0 until w).any { x -> bitmap.getPixel(x, y) != Color.BLACK }
                    }) { "12-hour period/reading did not render" }
                } finally { bitmap.recycle() }
            }
            checks += "large clocks retain all four digits and colon in portrait/landscape with margins"

            verifyClockInk(saver)
            checks += "blinking removes only the two dots and date numerals match weekday ink"

            val page = PaperView(host)
            val date = PlainDate.of(2026, 11, 14)
            val data = CalendarData.create(date)
            val next = CalendarData.create(PlainDate.of(2026, 12, 1))
            page.layout(0, 0, 640, 360)
            val bitmap = Bitmap.createBitmap(640, 360, Bitmap.Config.ARGB_8888)
            fun load(animated: Boolean) {
                page.setPage(CalendarTheme.DAILY, data,
                    ThemeStyle(interactive = true, pageAnimation = animated), false, false)
                page.draw(Canvas(bitmap))
            }
            fun value(name: String): Float = PaperView::class.java.getDeclaredField(name)
                .apply { isAccessible = true }.getFloat(page)
            fun field(name: String) = PaperView::class.java.getDeclaredField(name).apply { isAccessible = true }
            val now = SystemClock.uptimeMillis()
            fun send(action: Int, x: Float, y: Float) {
                MotionEvent.obtain(now, SystemClock.uptimeMillis(), action, x, y, 0).let {
                    page.onTouchEvent(it)
                    it.recycle()
                }
            }
            try {
                load(false)
                var picks = 0
                var steps = 0
                page.onPickDate = { picks++ }
                page.onMonthStep = { steps++ }
                page.monthPage = { next }
                val x = value("gridLeft") + value("gridCellW") * 3.5f
                val headerY = value("gridTop") + value("gridHeaderH") / 2f
                val y = value("gridTop") + value("gridHeaderH") + value("gridCellH") / 2f
                send(MotionEvent.ACTION_DOWN, x, headerY)
                send(MotionEvent.ACTION_UP, x, headerY)
                check(picks == 0) { "Weekday header selected a date" }
                send(MotionEvent.ACTION_DOWN, x, y)
                send(MotionEvent.ACTION_UP, x, y)
                check(picks == 1) { "First row could not be selected" }
                send(MotionEvent.ACTION_DOWN, x, y)
                send(MotionEvent.ACTION_MOVE, x - 200f, y)
                check(field("sheet").get(page) == null) { "Disabled animations still allocated a turning sheet" }
                send(MotionEvent.ACTION_UP, x - 200f, y)
                check(steps == 1)

                if (MotionSettings.enabled(host)) {
                    load(true)
                    send(MotionEvent.ACTION_DOWN, x, y)
                    send(MotionEvent.ACTION_MOVE, x - 260f, y)
                    check(field("turned").get(page) == next)
                    send(MotionEvent.ACTION_CANCEL, x - 260f, y)
                    (field("turnAnimator").get(page) as? android.animation.ValueAnimator)?.end()
                    check(page.data?.today == date) { "Cancelled drag changed month" }
                    page.draw(Canvas(bitmap))
                    page.monthPage = { CalendarData.create(PlainDate.of(2027, 1, 1)) }
                    send(MotionEvent.ACTION_DOWN, x, y)
                    send(MotionEvent.ACTION_MOVE, x - 260f, y)
                    check(field("turned").get(page) == null) { "Stale neighbour cache skipped a month" }
                    send(MotionEvent.ACTION_CANCEL, x - 260f, y)
                }
            } finally { bitmap.recycle() }
            checks += "grid header taps, disabled animations, cancelled drags and stale neighbours are safe"

            fun hostField(name: String) = MainActivity::class.java.getDeclaredField(name).apply { isAccessible = true }
            fun call(name: String) = MainActivity::class.java.getDeclaredMethod(name).apply { isAccessible = true }.invoke(host)
            val oldStyle = hostField("style").get(host)
            val wasResumed = hostField("resumed").getBoolean(host)
            try {
                hostField("style").set(host, ThemeStyle(screensaver = true, interactive = true, blinkColon = true))
                call("enterImmersive")
                hostField("resumed").setBoolean(host, false)
                call("showScreensaver")
                check(hostField("screenSaver").get(host) == null) { "Background activity opened idle clock" }
                hostField("resumed").setBoolean(host, true)
                hostField("touching").setBoolean(host, true)
                call("showScreensaver")
                check(hostField("screenSaver").get(host) == null) { "Clock interrupted a held gesture" }
                hostField("touching").setBoolean(host, false)
                call("showScreensaver")
                check((hostField("screenSaver").get(host) as ScreenSaverView).blinkColon)
                check((hostField("paper").get(host) as View).visibility == View.INVISIBLE)
                call("dismissScreensaver")
                check((hostField("paper").get(host) as View).visibility == View.VISIBLE)
            } finally {
                call("exitImmersive")
                hostField("style").set(host, oldStyle)
                hostField("resumed").setBoolean(host, wasResumed)
                hostField("touching").setBoolean(host, false)
            }
            checks += "idle clock respects foreground/touch state and suspends the covered calendar"
        } catch (error: Throwable) { failure = error }
    }
    failure?.let { throw it }
}

private fun verifyClockInk(saver: ScreenSaverView) {
    val date = CalendarData.create(PlainDate.of(2026, 12, 26))
    val line = ScreenSaver.dateLine(date.today)
    for ((w, h) in listOf(640 to 360, 360 to 640)) {
        saver.layout(0, 0, w, h)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val lit = IntArray(w * h)
        val hidden = IntArray(w * h)
        fun checkBlink(background: Int, draw: (Boolean) -> Unit) {
            draw(true)
            bitmap.getPixels(lit, 0, w, 0, 0, w, h)
            draw(false)
            bitmap.getPixels(hidden, 0, w, 0, 0, w, h)
            var bands = 0
            var previous = false
            for (y in 0 until h) {
                var changed = false
                for (x in 0 until w) {
                    val i = y * w + x
                    if (lit[i] != hidden[i]) {
                        check(hidden[i] == background) { "Blink moved ink at ($x, $y)" }
                        changed = true
                    }
                }
                if (changed && !previous) bands++
                previous = changed
            }
            check(bands == 2) { "Expected the two dots of the colon, found $bands bands" }
        }
        try {
            for (hour24 in listOf(false, true)) {
                val face = formatClock(hour24, 9, 5)
                for (dark in listOf(false, true)) {
                    val scheme = CalendarTheme.DAILY.scheme(dark)
                    checkBlink(scheme.paper.toInt()) { visible ->
                        DailyPage(scheme, date, face, w > h, w.toFloat(), h.toFloat(), false, 0L,
                            colonVisible = visible).draw(canvas)
                    }
                }
                checkBlink(Color.BLACK) { visible -> saver.drawClock(canvas, face, line, visible) }
                // Isolate the date below the gap, then compare the first numeral and last glyph.
                fun hasInk(y: Int) = (0 until w).any { x -> hidden[y * w + x] != Color.BLACK }
                val bottom = (h - 1 downTo 0).first { hasInk(it) }
                val top = (bottom downTo 0).first { !hasInk(it) } + 1
                val runs = mutableListOf<Rect>()
                var run: Rect? = null
                for (x in 0 until w) {
                    val first = (top..bottom).firstOrNull { hidden[it * w + x] != Color.BLACK }
                    if (first == null) { run = null; continue }
                    val last = (bottom downTo first).first { hidden[it * w + x] != Color.BLACK }
                    if (run == null) run = Rect(x, first, x + 1, last + 1).also { runs += it }
                    else run.union(x, first, x + 1, last + 1)
                }
                check(runs.size == 7) { "Date runs overlap or are missing: $runs" }
                val weekday = runs.last()
                val tolerance = (weekday.height() / 10).coerceAtLeast(2)
                for (digit in listOf(runs[0], runs[1], runs[3], runs[4])) {
                    check(kotlin.math.abs(digit.top - weekday.top) <= tolerance &&
                        kotlin.math.abs(digit.bottom - weekday.bottom) <= tolerance) {
                        "Date numeral $digit and weekday $weekday at ${w}x$h"
                    }
                }
            }
        } finally { bitmap.recycle() }
    }
}
