package com.calendarmods

import android.graphics.Rect
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// Full-resolution cell bounds. The engravings have different amounts of white space.
private val beasts = arrayOf(
    Rect(16, 17, 502, 491), Rect(541, 8, 965, 501), Rect(1009, 24, 1523, 504),
    Rect(12, 554, 491, 996), Rect(527, 510, 1018, 1011), Rect(1058, 549, 1512, 1009),
    Rect(12, 15, 499, 477), Rect(518, 30, 1007, 476), Rect(1077, 40, 1500, 477),
    Rect(14, 522, 457, 1003), Rect(520, 528, 996, 994), Rect(1031, 621, 1528, 990),
)

private val signs = arrayOf(
    Rect(54, 26, 475, 497), Rect(519, 25, 997, 480), Rect(1052, 25, 1476, 468),
    Rect(42, 541, 443, 981), Rect(542, 536, 992, 985), Rect(1045, 544, 1494, 980),
    Rect(40, 20, 471, 484), Rect(506, 28, 984, 459), Rect(1054, 17, 1515, 503),
    Rect(52, 529, 467, 1001), Rect(537, 537, 954, 980), Rect(1057, 541, 1481, 993),
)

private val names = "CAPRICORN AQUARIUS PISCES ARIES TAURUS GEMINI CANCER LEO VIRGO LIBRA SCORPIO SAGITTARIUS".split(' ')

internal fun Letterpress.animal(index: Int, x: Int, y: Int, w: Int, h: Int, mirrored: Boolean = false) = saved {
    val cell = beasts[index]
    val factor = minOf(w.toFloat() / cell.width(), h.toFloat() / cell.height())
    val width = (cell.width() * factor).roundToInt()
    val height = (cell.height() * factor).roundToInt()
    if (mirrored) canvas.scale(-1f, 1f, x + w / 2f, y + h / 2f)
    cut(if (index < 6) "beasts-a" else "beasts-b",
        x + (w - width) / 2, y + (h - height) / 2, width, height, source = cell,
        sample = if (w <= 100) { if (canvas.width > 1650) 2 else 4 } else if (canvas.width > 1650) 1 else 2,
        fineLines = w <= 100)
}

internal fun Letterpress.zodiac(index: Int) {
    val name = names[index]
    val sample = if (canvas.width > 1650) 1 else 2
    cut(if (index < 6) "signs-a" else "signs-b", 47, 42, 182, 155, source = signs[index], sample = sample, fineLines = true)
    val w = 9 * name.length
    val left = if (index in 0..1 || index == 4 || index == 11) 27 else 225 - w
    text(name, left, 202, w, 13, heavy)
    saved {
        canvas.translate(left + w + 4f, 199f)
        canvas.scale(.83f, .83f)
        signSymbol(index)
    }
}

/** Stroke symbols so that astrology glyphs cannot be substituted with colored emoji. */
private fun Letterpress.signSymbol(index: Int) {
    path(stroke = 2.5f) {
        when (index) {
            0 -> {
                moveTo(1f, 5f); quadTo(6f, -4f, 7f, 16f); lineTo(11f, 5f)
                cubicTo(14f, -3f, 16f, 8f, 14f, 13f)
                cubicTo(20f, 4f, 25f, 17f, 18f, 17f); lineTo(14f, 14f); quadTo(13f, 21f, 7f, 22f)
            }
            1 -> for (y in listOf(8f, 16f)) {
                moveTo(1f, y); lineTo(6f, y - 4); lineTo(9f, y)
                lineTo(14f, y - 4); lineTo(17f, y); lineTo(22f, y - 4)
            }
            2 -> {
                moveTo(2f, 2f); quadTo(13f, 12f, 2f, 22f)
                moveTo(22f, 2f); quadTo(11f, 12f, 22f, 22f)
                moveTo(2f, 12f); lineTo(22f, 12f)
            }
            3 -> {
                moveTo(12f, 22f); cubicTo(12f, -11f, -4f, 4f, 5f, 11f)
                moveTo(12f, 22f); cubicTo(12f, -11f, 28f, 4f, 19f, 11f)
            }
            4 -> {
                moveTo(2f, 2f); quadTo(12f, 15f, 22f, 2f)
                addCircle(12f, 15f, 6.5f, android.graphics.Path.Direction.CW)
            }
            5 -> {
                moveTo(2f, 2f); quadTo(12f, 6f, 22f, 2f)
                moveTo(2f, 22f); quadTo(12f, 18f, 22f, 22f)
                moveTo(8f, 4f); lineTo(8f, 20f); moveTo(16f, 4f); lineTo(16f, 20f)
            }
            6 -> {
                moveTo(22f, 6f); quadTo(9f, -1f, 3f, 8f)
                addCircle(6f, 10f, 3.5f, android.graphics.Path.Direction.CW)
                moveTo(2f, 18f); quadTo(15f, 25f, 21f, 16f)
                addCircle(18f, 14f, 3.5f, android.graphics.Path.Direction.CW)
            }
            7 -> {
                addCircle(6f, 14f, 4f, android.graphics.Path.Direction.CW)
                moveTo(9f, 11f); cubicTo(0f, 0f, 22f, -3f, 17f, 9f)
                cubicTo(9f, 25f, 20f, 23f, 22f, 17f)
            }
            8, 10 -> {
                for (x in listOf(2f, 8f, 14f)) {
                    moveTo(x - 1, 4f); quadTo(x + 3, 0f, x + 3, 7f); lineTo(x + 3, 18f)
                }
                if (index == 8) {
                    moveTo(16f, 9f); cubicTo(22f, -1f, 26f, 13f, 11f, 22f)
                    moveTo(17f, 17f); lineTo(22f, 22f)
                } else {
                    moveTo(17f, 17f); quadTo(18f, 22f, 23f, 19f)
                    moveTo(21f, 16f); lineTo(23f, 19f); lineTo(20f, 22f)
                }
            }
            9 -> {
                moveTo(1f, 19f); lineTo(23f, 19f)
                moveTo(1f, 13f); lineTo(8f, 13f); cubicTo(-1f, -1f, 25f, -1f, 16f, 13f); lineTo(23f, 13f)
            }
            11 -> {
                moveTo(2f, 22f); lineTo(21f, 3f); lineTo(21f, 12f)
                moveTo(21f, 3f); lineTo(12f, 3f); moveTo(4f, 10f); lineTo(14f, 20f)
            }
        }
    }
}

internal fun Letterpress.bauhinia(x: Int, y: Int, size: Int, color: Int = ink) = saved {
    canvas.translate(x.toFloat(), y.toFloat())
    canvas.scale(size / 100f, size / 100f)
    oval(4, 4, 92, 92, color, 5f)
    repeat(5) {
        path(color) {
            moveTo(50f, 50f); cubicTo(29f, 39f, 35f, 7f, 62f, 10f)
            cubicTo(47f, 17f, 70f, 37f, 50f, 50f)
        }
        oval(44, 23, 5, 5, if (color == WHITE) ink else WHITE)
        canvas.rotate(72f, 50f, 50f)
    }
}

/** A cloud fret and a small flower cap each edge of the printed frame. */
internal fun Letterpress.scrollFinial() = saved {
    canvas.translate(5f, 294f)
    box(0, 0, 97, 136)
    box(0, 73, 97, 13, WHITE)
    repeat(3) { i ->
        saved {
            canvas.translate(48.5f, 40f)
            canvas.rotate(120f * i)
            path(WHITE, 4f) {
                moveTo(0f, 0f); cubicTo(-4f, -12f, 19f, -6f, 12f, 5f)
                cubicTo(2f, 19f, -22f, 5f, -13f, -15f)
                cubicTo(-9f, -28f, 12f, -34f, 26f, -23f)
            }
        }
    }
    for (flip in listOf(1f, -1f)) {
        saved {
            canvas.translate(48.5f, 131f)
            canvas.scale(flip, 1f)
            path(WHITE, 4f) {
                moveTo(0f, 0f); cubicTo(-8f, -16f, -9f, -29f, 0f, -37f)
                moveTo(0f, 0f); cubicTo(0f, -14f, 7f, -29f, 25f, -30f)
                cubicTo(24f, -15f, 16f, -5f, 0f, 0f)
                moveTo(7f, -1f); quadTo(25f, -16f, 41f, -11f); quadTo(29f, 0f, 7f, -1f)
            }
        }
    }
}

internal fun Letterpress.risingSun() = saved {
    canvas.translate(1439f, 256f)
    repeat(36) { i ->
        val theta = 2.0 * PI * i / 36
        rule((cos(theta) * 42).roundToInt(), (sin(theta) * 42).roundToInt(),
            (cos(theta) * 130 + 27).roundToInt(), (sin(theta) * 83).roundToInt(), 4.5f)
    }
    oval(-44, -44, 88, 88)
    text("日", -24, -22, 48, 46, brush, WHITE, 2f)
}
