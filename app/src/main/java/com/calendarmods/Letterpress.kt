package com.calendarmods

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.graphics.createBitmap
import android.util.LruCache
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

internal const val PAGE_WIDTH = 1050
internal const val PAGE_HEIGHT = 1374
internal const val TABLE_TOP = 780
internal val VERMILION = Color.rgb(204, 26, 21)
internal val PINE = Color.rgb(0, 103, 52)
internal const val WHITE = Color.WHITE

/** Master units are independent of the screen density, font scale and system locale. */
internal class PrintShop(private val assets: AssetManager) {
    private fun type(name: String) = Typeface.createFromAsset(assets, "almanac/type/$name.ttf")
    val regular = type("Sans")
    val bold = type("Heavy")
    val serif = type("Serif")
    val brush = type("Brush")
    val script = type("Ink")
    private val cache = object : LruCache<String, Bitmap>(20 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
    }

    @Synchronized
    fun illustration(name: String, sample: Int): Bitmap {
        val key = "$name-$sample"
        return cache[key] ?: assets.open("almanac/illustrations/$name.webp").use {
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            requireNotNull(BitmapFactory.decodeStream(it, null, options)) { name }.also { bitmap ->
                cache.put(key, bitmap)
            }
        }
    }

    /** Never scale an already composited page to create the magnified copy. */
    fun print(day: Leaf?, width: Int): Bitmap {
        val height = (width.toFloat() / PAGE_WIDTH * PAGE_HEIGHT).roundToInt()
        val image = createBitmap(width, height)
        val canvas = Canvas(image)
        canvas.drawColor(WHITE)
        canvas.scale(width.toFloat() / PAGE_WIDTH, height.toFloat() / PAGE_HEIGHT)
        val press = Letterpress(this, canvas, if (day == null || day.red) VERMILION else PINE)
        if (day == null) press.century() else press.leaf(day)
        return image
    }
}

internal class Letterpress(val shop: PrintShop, val canvas: Canvas, val ink: Int) {
    val sans get() = shop.regular
    val heavy get() = shop.bold
    val serif get() = shop.serif
    val brush get() = shop.brush
    val script get() = shop.script
    private val shape = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glyph = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG).apply {
        textSize = 100f
        hinting = Paint.HINTING_OFF
        textLocale = Locale.SIMPLIFIED_CHINESE
    }
    private val masks = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val filters = mutableMapOf<Pair<Int, Boolean>, ColorMatrixColorFilter>()
    private val lines = mutableMapOf<Pair<Typeface, Boolean>, Rect>()
    private val target = RectF()

    inline fun saved(block: () -> Unit) {
        val checkpoint = canvas.save()
        try { block() } finally { canvas.restoreToCount(checkpoint) }
    }

    fun paint(color: Int = ink, stroke: Float = 0f): Paint = shape.apply {
        this.color = color
        style = if (stroke == 0f) Paint.Style.FILL else Paint.Style.STROKE
        strokeWidth = stroke
    }

    /** A monochrome print plate stores luminance. Invert to coverage for either ink or knockout type. */
    fun cut(
        name: String, x: Int, y: Int, w: Int, h: Int, color: Int? = ink,
        source: Rect? = null, sample: Int = 1, fineLines: Boolean = false,
    ) {
        masks.colorFilter = if (color == null) null else filters.getOrPut(color to fineLines) {
            val contrast = if (fineLines) 1.48f else 1.025f
            ColorMatrixColorFilter(floatArrayOf(
                0f, 0f, 0f, 0f, Color.red(color).toFloat(),
                0f, 0f, 0f, 0f, Color.green(color).toFloat(),
                0f, 0f, 0f, 0f, Color.blue(color).toFloat(),
                -contrast, 0f, 0f, 0f, 251f * contrast,
            ))
        }
        target.set(x.toFloat(), y.toFloat(), (x + w).toFloat(), (y + h).toFloat())
        val rect = if (source == null || sample == 1) source else Rect(
            source.left / sample, source.top / sample, (source.right + sample - 1) / sample, (source.bottom + sample - 1) / sample,
        )
        canvas.drawBitmap(shop.illustration(name, sample), rect, target, masks)
    }

    fun box(x: Int, y: Int, w: Int, h: Int, color: Int = ink, r: Int = 0, stroke: Float = 0f) {
        target.set(x.toFloat(), y.toFloat(), (x + w).toFloat(), (y + h).toFloat())
        canvas.drawRoundRect(target, r.toFloat(), r.toFloat(), paint(color, stroke))
    }

    fun rule(x: Int, y: Int, endX: Int, endY: Int, weight: Float = 4f, color: Int = ink) =
        canvas.drawLine(x.toFloat(), y.toFloat(), endX.toFloat(), endY.toFloat(), paint(color, weight))

    fun path(color: Int = ink, stroke: Float = 0f, build: Path.() -> Unit) =
        canvas.drawPath(Path().apply(build), paint(color, stroke))

    fun oval(x: Int, y: Int, w: Int, h: Int, color: Int = ink, stroke: Float = 0f) {
        target.set(x.toFloat(), y.toFloat(), (x + w).toFloat(), (y + h).toFloat())
        canvas.drawOval(target, paint(color, stroke))
    }

    // Fit using a common em box. Measuring the ink of each character separately distorts 一 and 二.
    fun text(s: String, x: Int, y: Int, w: Int, h: Int, face: Typeface = sans, color: Int = ink, outline: Float = 0f) {
        if (s.isEmpty() || w <= 0 || h <= 0) return
        val latin = s.all { it.code < 128 }
        glyph.typeface = face
        glyph.color = color
        val bounds = lines.getOrPut(face to latin) {
            Rect().also { glyph.getTextBounds(if (latin) "H8" else "国", 0, if (latin) 2 else 1, it) }
        }
        val width = glyph.measureText(s)
        if (width <= 0f) return
        saved {
            canvas.translate(x.toFloat(), y.toFloat())
            canvas.scale(w / width, h.toFloat() / bounds.height())
            glyph.style = if (outline > 0f) Paint.Style.FILL_AND_STROKE else Paint.Style.FILL
            glyph.strokeWidth = outline
            glyph.strokeJoin = Paint.Join.ROUND
            canvas.drawText(s, 0f, -bounds.top.toFloat(), glyph)
        }
    }

    fun column(s: String, x: Int, y: Int, w: Int, h: Int, face: Typeface = sans, color: Int = ink,
               fraction: Float = .83f, outline: Float = 0f) {
        val cell = h.toFloat() / s.length.coerceAtLeast(1)
        val height = (cell * fraction).roundToInt()
        s.forEachIndexed { i, ch ->
            val top = (y + cell * (i + .5f) - height * .5f).roundToInt()
            when (ch) {
                '，', '。', '、' -> text(ch.toString(), x + w / 4, top - height / 4, w, height, face, color)
                '【', '】', '“', '”' -> saved {
                    canvas.rotate(90f, x + w / 2f, top + height / 2f)
                    text(ch.toString(), x, top, w, height, face, color)
                }
                else -> text(ch.toString(), x, top, w, height, face, color, outline)
            }
        }
    }

    fun rows(words: List<String>, x: Int, y: Int, w: Int, h: Int, face: Typeface = sans,
             color: Int = ink, maxHeight: Int = h) {
        val step = h.toFloat() / words.size.coerceAtLeast(1)
        val line = min((step * .76f).roundToInt(), maxHeight)
        words.forEachIndexed { i, word ->
            text(word, x, (y + (i + .5f) * step - line / 2f).roundToInt(), w, line, face, color)
        }
    }

    fun seal(s: String, x: Int, y: Int, w: Int, h: Int) {
        oval(x, y, w, h)
        val parts = s.split('/')
        val margin = if (parts.size > 1) h / 9 else h / 6
        val step = (h - margin * 2) / parts.size
        parts.forEachIndexed { i, part ->
            val width = min(w * 76 / 100, (w * 78 / 100) * part.length / parts.maxOf { it.length })
            text(part, x + (w - width) / 2, y + margin + i * step + step / 10, width, step * 8 / 10, sans, WHITE, 1f)
        }
    }

    /** Choose a whole number of lines before drawing, leaving two ems for the first-line indent. */
    fun paragraph(s: String, x: Int, y: Int, w: Int, h: Int, face: Typeface = sans) {
        glyph.typeface = face
        val ems = glyph.measureText(s) / 100f + 2
        val size = sqrt(w * h / (ems * 1.23f))
        val n = (h / (size * 1.23f)).roundToInt().coerceAtLeast(1)
        val step = h.toFloat() / n
        var span = ceil(ems / n).toInt().coerceAtLeast(4)
        val wrap = ArrayList<String>()
        do {
            wrap.clear()
            var start = 0
            while (start < s.length) {
                val units = span - if (start == 0) 2 else 0
                var end = start + glyph.breakText(s, start, s.length, true, units * 100f, null).coerceAtLeast(1)
                if (end < s.length && s[end] in "。、，）”》；") end++
                if (end < s.length && end > start + 1 && s[end - 1] in "（“《") end--
                wrap.add(s.substring(start, end))
                start = end
            }
            if (wrap.size > n) span++
        } while (wrap.size > n)
        val cell = w.toFloat() / span
        val line = min(step * .78f, cell * 1.02f).roundToInt()
        wrap.forEachIndexed { i, word ->
            val dx = if (i == 0) (2 * cell).toInt() else 0
            val width = (glyph.measureText(word) / 100f * cell).roundToInt().coerceAtMost(w - dx)
            text(word, x + dx, y + (i * step + (step - line) / 2).toInt(), width, line, face)
        }
    }
}
