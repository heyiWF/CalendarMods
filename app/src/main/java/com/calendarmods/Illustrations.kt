package com.calendarmods

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// 三个节气与节日同页。小图单独取景，保留原书的节气图案。
internal val seasonArt = listOf(
    "5", "20", "35", "50", "65", "80", "95", "110", "126", "141", "157", "172",
    "188", "204", "early-autumn", "235", "251", "drying-grain", "cranes", "296", "311", "326", "341", "356",
)

internal fun Letterpress.seasonThumbnail(index: Int) {
    cut(seasonArt[index], 1736, 44, 231, 171, sample = if (canvas.width > 1600) 4 else 8, fineLines = true)
}

internal fun Letterpress.illustration(day: Leaf) {
    val rect = requireNotNull(day.art)
    cut(day.ordinal.toString(), rect.x, rect.y, rect.width, rect.height)
    when (day.ordinal) {
        37 -> newYearDecorations()
        182 -> {
            oval(106, 65, 43, 43, WHITE)
            oval(109, 68, 37, 37)
            bauhinia(112, 71, 31, WHITE)
        }
        220 -> cut("early-autumn", 140, 12, 170, 110)
        258 -> moon()
        281 -> cut("cranes", 119, 13, 189, 101)
    }
}

private fun Letterpress.moon() {
    oval(151, 26, 44, 44)
    oval(152, 27, 42, 42, WHITE)
    for (i in 0..2) {
        path(stroke = .65f) {
            val x = 138f + i * 12f
            val y = 47f + i * 8f
            moveTo(x, y)
            cubicTo(x - 43f, y - 2f, x - 49f, y + 9f, x, y + 6f)
            cubicTo(x + 58f, y + 1f, x + 69f, y + 13f, x + 110f, y + 7f)
        }
    }
    repeat(35) { i ->
        val angle = 2.0 * PI * i / 35
        canvas.drawLine(173f + 24 * cos(angle).toFloat(), 48f + 24 * sin(angle).toFloat(),
            173f + 26 * cos(angle).toFloat(), 48f + 26 * sin(angle).toFloat(), paint(ink, .48f))
    }
}

private fun Letterpress.newYearDecorations() {
    fun firework(x: Int, y: Int, radius: Int, rays: Int) = saved {
        canvas.translate(x.toFloat(), y.toFloat())
        canvas.scale(radius / 100f, radius / 100f)
        repeat(rays) { i ->
            val a = 2.0 * PI * i / rays
            val r = if (i % 2 == 0) 99f else 80f
            val dx = r * cos(a).toFloat()
            val dy = r * sin(a).toFloat()
            path {
                moveTo(0f, 0f)
                quadTo(dx * .77f - 3f, dy * .85f - 11f, dx, dy + 20f)
                quadTo(dx * .77f + 4f, dy * .85f - 8f, 0f, 5f)
            }
        }
        oval(-8, -7, 16, 16)
    }
    firework(532, 242, 121, 33)
    firework(262, 381, 49, 22)
    firework(365, 342, 42, 22)
    firework(635, 530, 27, 18)
    for (i in 0..7) firework(661 + i * 22, 206 - (i % 3) * 16, 7 + i % 4, 7)
    path(stroke = 6f) {
        moveTo(709f, 137f); cubicTo(751f, 170f, 750f, 86f, 781f, 111f)
        cubicTo(836f, 159f, 778f, 90f, 847f, 111f); lineTo(928f, 154f)
        cubicTo(1047f, 166f, 1069f, 241f, 1008f, 279f)
    }
    lantern(170, 171, 1f, 0f, "迎")
    lantern(331, 171, 1f, 0f, "春")
    lantern(885, 151, .72f, 28f, "福")
    lantern(986, 182, .69f, 9f, "福")
}

private fun Letterpress.lantern(cx: Int, cy: Int, factor: Float, angle: Float, character: String) = saved {
    canvas.translate(cx.toFloat(), cy.toFloat())
    canvas.rotate(angle)
    canvas.scale(factor, factor)
    oval(-29, -76, 58, 35, ink, 3f)
    box(-35, -62, 70, 130, ink, 5)
    oval(-87, -61, 174, 122)
    for (width in listOf(121, 66)) {
        oval(-width / 2, -58, width, 116, WHITE, 2.5f)
    }
    for (x in -3..3) {
        oval(x * 17 - 6, -52, 12, 10, WHITE)
        oval(x * 17 - 6, 42, 12, 10, WHITE)
    }
    box(-32, 56, 64, 15, WHITE, 3)
    box(-33, 55, 66, 17, ink, 4, 3f)
    oval(-8, 72, 16, 13)
    repeat(7) { i ->
        path(stroke = 2f) {
            moveTo(i * 1.4f - 5f, 82f)
            cubicTo(i * 2f - 12f, 98f, -40f, 94f + i * 3f, -54f + i * 3f, 108f + i * 2f)
        }
    }
    text(character, -37, -30, 74, 60, brush, WHITE, 12f)
    text(character, -37, -30, 74, 60, brush, ink, 1.8f)
}
