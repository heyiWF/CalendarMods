package com.calendarmods

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import kotlin.math.abs

/** A small, passive overlay. Only its own bounds need repainting while the finger is down. */
internal class ExitHoldView(context: Context) : View(context) {
    var onComplete: (() -> Unit)? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pie = RectF()
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var started = -1L
    private val reveal = Runnable { visibility = VISIBLE }
    private val finish = Runnable {
        cancel()
        onComplete?.invoke()
    }

    init { visibility = INVISIBLE }

    /** Return true to cancel the child's click when a stationary hold is released. */
    fun observe(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                cancel()
                started = event.eventTime
                downX = event.x
                downY = event.y
                // Avoid flashing the indicator for taps and normal swipes.
                postDelayed(reveal, TAP_MS)
            }
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_CANCEL -> cancel()
            MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP -> {
                if (started < 0) return false
                if (event.pointerCount != 1 || moved(event.x, event.y) ||
                    (0 until event.historySize).any { moved(event.getHistoricalX(it), event.getHistoricalY(it)) }) {
                    cancel()
                } else if (event.actionMasked == MotionEvent.ACTION_UP) {
                    val elapsed = event.eventTime - started
                    // A release at the deadline can arrive just before the final frame.
                    if (elapsed < HOLD_MS) cancel()
                    return elapsed >= TAP_MS
                }
            }
        }
        return false
    }

    private fun moved(x: Float, y: Float) = abs(x - downX) > slop || abs(y - downY) > slop

    fun cancel() {
        removeCallbacks(reveal)
        removeCallbacks(finish)
        started = -1L
        visibility = INVISIBLE
    }

    override fun onDraw(canvas: Canvas) {
        if (started < 0) return
        val elapsed = SystemClock.uptimeMillis() - started
        val progress = (elapsed.toFloat() / HOLD_MS).coerceIn(0f, 1f)
        val radius = minOf(width, height) / 2f
        paint.color = 0x8020231E.toInt()
        canvas.drawCircle(radius, radius, radius, paint)
        val inset = radius * .16f
        pie.set(inset, inset, width - inset, height - inset)
        paint.color = 0x44FFFFFF
        canvas.drawOval(pie, paint)
        paint.color = 0xCCFFFFFF.toInt()
        canvas.drawArc(pie, -90f, 360f * progress, true, paint)
        // Submit the full pie before changing pages. Animator duration settings don't affect time.
        if (elapsed >= HOLD_MS) post(finish) else postInvalidateDelayed(16L)
    }

    override fun onDetachedFromWindow() {
        cancel()
        super.onDetachedFromWindow()
    }

    private companion object {
        const val TAP_MS = 250L
        const val HOLD_MS = 4_000L
    }
}
