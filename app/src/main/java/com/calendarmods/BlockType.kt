package com.calendarmods

import android.graphics.Paint
import android.graphics.Path

/** Rounded display type on the two wide bands. Each glyph has a 100-unit square em. */
internal fun Letterpress.blockType(word: String, x: Int, y: Int, w: Int, h: Int, color: Int = ink) = saved {
    require(word.length == 3)
    val reverse = if (color == WHITE) ink else WHITE
    canvas.translate(x.toFloat(), y.toFloat())
    canvas.scale(w / 336f, h / 108f)
    canvas.translate(6f, 4f)
    val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    fun draw(weight: Float = 21f, shade: Int = color, trace: Path.() -> Unit) {
        pen.color = shade
        pen.strokeWidth = weight
        canvas.drawPath(Path().apply(trace), pen)
    }
    fun bar(x1: Int, y1: Int, x2: Int, y2: Int, weight: Float = 21f, shade: Int = color) {
        draw(weight, shade) { moveTo(x1.toFloat(), y1.toFloat()); lineTo(x2.toFloat(), y2.toFloat()) }
    }

    for (ch in word) {
        when (ch) {
            '日' -> {
                box(7, 1, 86, 98, color, 13)
                for (row in listOf(21, 60)) box(28, row, 44, 19, reverse, 2)
            }
            '一' -> bar(12, 50, 88, 50, 24f)
            '二' -> {
                bar(18, 17, 82, 17, 23f)
                bar(12, 83, 88, 83, 23f)
            }
            '三' -> {
                bar(15, 13, 85, 13)
                bar(21, 50, 79, 50)
                bar(12, 87, 88, 87)
            }
            '四' -> {
                box(2, 2, 96, 96, color, 13)
                for ((weight, tone) in listOf(26f to reverse, 18f to color)) {
                    draw(weight, tone) { moveTo(36f, 28f); quadTo(36f, 51f, 23f, 70f) }
                    draw(weight, tone) { moveTo(64f, 28f); lineTo(64f, 68f); lineTo(78f, 68f) }
                }
            }
            '五' -> {
                bar(16, 12, 84, 12, 18f)
                bar(39, 15, 28, 83, 22f)
                draw(19f) { moveTo(20f, 47f); lineTo(75f, 47f); lineTo(75f, 85f) }
                bar(10, 88, 90, 88, 19f)
            }
            '六' -> {
                bar(50, 11, 50, 24, 23f)
                bar(11, 28, 89, 28, 20f)
                bar(33, 57, 14, 88, 22f)
                bar(67, 57, 86, 88, 22f)
            }
            '七' -> {
                bar(11, 44, 87, 28, 20f)
                draw(22f) {
                    moveTo(42f, 12f); lineTo(42f, 74f)
                    quadTo(42f, 87f, 54f, 87f); lineTo(77f, 87f)
                    quadTo(88f, 87f, 88f, 73f)
                }
            }
            '八' -> {
                draw(24f) { moveTo(34f, 24f); quadTo(29f, 66f, 14f, 87f) }
                draw(24f) { moveTo(61f, 13f); quadTo(68f, 59f, 87f, 87f) }
            }
            '九' -> {
                draw(19f) {
                    moveTo(12f, 32f); lineTo(71f, 32f); lineTo(71f, 79f)
                    quadTo(71f, 89f, 81f, 89f); quadTo(90f, 89f, 90f, 76f)
                }
                draw(21f) { moveTo(36f, 11f); quadTo(36f, 67f, 13f, 89f) }
            }
            '十' -> {
                bar(12, 42, 88, 42, 22f)
                bar(50, 12, 50, 88, 24f)
            }
            '廿' -> {
                bar(10, 36, 90, 36, 19f)
                draw(21f) { moveTo(24f, 12f); lineTo(24f, 87f); lineTo(76f, 87f); lineTo(76f, 12f) }
            }
            '初' -> {
                bar(19, 10, 23, 20, 18f)
                draw(17f) { moveTo(10f, 26f); lineTo(38f, 26f); lineTo(9f, 59f) }
                bar(23, 46, 23, 91, 17f)
                draw(17f) {
                    moveTo(48f, 12f); lineTo(90f, 12f); lineTo(87f, 79f)
                    quadTo(87f, 94f, 73f, 90f)
                }
                draw(16f) { moveTo(62f, 14f); quadTo(62f, 73f, 44f, 91f) }
                bar(38, 56, 44, 48, 23f, reverse)
                bar(38, 56, 44, 48, 16f)
            }
            '星' -> {
                box(6, 2, 88, 43, color, 11)
                for (oy in listOf(14, 27)) box(26, oy, 48, 4, reverse, 2)
                bar(12, 63, 27, 49, 21f, reverse)
                bar(12, 63, 27, 49, 15f)
                bar(22, 56, 88, 56, 13f)
                bar(26, 75, 85, 75, 13f)
                bar(10, 93, 91, 93, 12f)
                bar(55, 48, 55, 91, 19f)
            }
            '期' -> {
                bar(8, 18, 50, 18, 13f)
                bar(17, 9, 17, 64, 14f)
                bar(40, 9, 40, 64, 14f)
                for (oy in listOf(34, 49)) box(15, oy, 26, 11, color)
                bar(8, 69, 48, 69, 14f)
                bar(9, 91, 21, 84, 22f, reverse)
                bar(9, 91, 21, 84, 16f)
                bar(39, 85, 47, 91, 20f, reverse)
                bar(39, 85, 47, 91, 14f)
                draw(16f) {
                    moveTo(58f, 91f); quadTo(66f, 78f, 66f, 55f)
                    lineTo(66f, 11f); lineTo(91f, 11f); lineTo(91f, 85f)
                    quadTo(91f, 94f, 78f, 91f)
                }
                for (oy in listOf(35, 57)) box(65, oy, 24, 15, color)
            }
            else -> error("未刻字形 $ch")
        }
        canvas.translate(112f, 0f)
    }
}
