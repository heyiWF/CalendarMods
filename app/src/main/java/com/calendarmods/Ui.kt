package com.calendarmods

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.util.LruCache
import java.util.concurrent.Executors

internal object Ui {
    private val main = Handler(Looper.getMainLooper())
    private val pool = Executors.newFixedThreadPool(2)
    private const val TAG = "CalendarMods"

    fun io(block: () -> Unit) {
        pool.execute {
            try {
                block()
            } catch (failure: Exception) {
                Log.w(TAG, "background task failed", failure)
            }
        }
    }

    fun post(block: () -> Unit) {
        main.post(block)
    }
}

/** Bitmap cache for chooser previews; a full page redraw is too slow per frame. */
internal object PreviewCache {
    data class Key(val theme: CalendarTheme, val date: PlainDate, val fontScale: Float,
        val dark: Boolean, val face: ClockFace, val width: Int, val height: Int)
    class Preview(val bitmap: Bitmap, val colonSlot: RectF)

    private val MAX_BYTES = minOf(24 * 1024 * 1024L, Runtime.getRuntime().maxMemory() / 8).toInt()
    private val cache = object : LruCache<Key, Preview>(MAX_BYTES) {
        override fun sizeOf(key: Key, value: Preview) = value.bitmap.rowBytes * value.bitmap.height
    }

    fun get(key: Key): Preview? = cache.get(key)

    fun render(key: Key, data: CalendarData) {
        if (cache.get(key) != null) return
        val width = key.width
        val height = key.height
        val bitmap = try {
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        } catch (_: OutOfMemoryError) {
            return
        }
        val canvas = Canvas(bitmap)
        val wide = width > height
        val unit = if (wide) minOf(width / 640f, height / 360f) else minOf(width / 360f, height / 600f)
        // Previews print one settled frame: no rotation and no midnight animation.
        val colonSlot = RectF()
        val page = DailyPage(key.theme.scheme(key.dark), data, key.face, wide, width / unit,
            height / unit,
            motion = false, now = 0L, userScale = key.fontScale, colonSlot = colonSlot)
        canvas.save()
        canvas.scale(unit, unit)
        page.draw(canvas)
        canvas.restore()
        colonSlot.set(colonSlot.left * unit, colonSlot.top * unit,
            colonSlot.right * unit, colonSlot.bottom * unit)
        cache.put(key, Preview(bitmap, colonSlot))
    }

    fun clear() = cache.evictAll()
}
