package com.calendarmods

/** The first three lunar days have their own full-height layout. */
internal fun Letterpress.springFestival(day: Leaf) = saved {
    // The three New Year pages use a separate 1150-unit typesetting grid.
    canvas.translate(-37f, 5f)
    val first = day.ordinal == 37
    val third = day.ordinal == 39
    saved {
        canvas.scale(1f, .97f, 0f, 81f)
        illustration(day)
        day.layers.forEach { lettering(it, day.number) }
    }
    holidayMark(915, if (third) 893 else 912, 147, 27)
    if (third) {
        weddingMark(87, 1120)
        text("开市吉日", 300, 1118, 127, 27, heavy)
        text("祈福吉日", 764, 1098, 158, 34, heavy)
    } else text("祈福吉日", 136, 908, 163, 34, heavy)
    DateFigures.draw(canvas, paint(), day.number, 466f, 896f, 197f, 242f)
    val y = if (third) 942 else 958
    blockType(lunarDate(day.lunarDay) + "日", 60, y, 309, 91)
    blockType("星期" + "日一二三四五六"[day.week], 757, y, 305, 91)
    box(66, y + 104, 302, 42, r = 4)
    box(757, y + 104, 305, 42, r = 4)
    text(day.lunarMonth, 71, y + 110, 292, 30, heavy, WHITE)
    text(WEEKDAYS[day.week].toList().joinToString(" "), 766, y + 113, 288, 25, serif, WHITE)
    newYearBorder()
    if (first) {
        "春节".forEachIndexed { i, c ->
            saved {
                canvas.translate(160f, 1210f + 74f * i)
                saved {
                    canvas.rotate(45f)
                    box(-24, -24, 48, 48)
                }
                text(c.toString(), -19, -16, 38, 32, serif, WHITE)
            }
        }
        paragraph(SPRING_GUIDE, 218, 1190, 774, 126, heavy)
    } else {
        rule(433, 1152, 433, 1350, 2.5f)
        rule(580, 1152, 580, 1350, 2.5f)
        for ((i, word) in listOf("宜", "忌", "时辰吉凶").withIndex()) {
            val x = intArrayOf(215, 463, 728)[i]
            val w = if (i == 2) 155 else 87
            box(x, 1176, w, 32, ink, 16)
            val pad = if (i == 2) 11 else 23
            text(word, x + pad, 1180, w - pad * 2, 24, sans, WHITE)
        }
        if (third) {
            day.good.forEachIndexed { i, t -> text(t, 106 + 106 * (i % 3), 1234 + (i / 3) * 55, 89, 35) }
        } else {
            text(day.good.joinToString("　"), 110, 1257, 275, 42)
        }
        rows(day.avoid, 465, 1223, 84, 111, maxHeight = 33)
        hourTable(day.hours, 596, 1219, 416, 122)
    }
}

private fun Letterpress.newYearBorder() {
    rule(143, 1152, 985, 1152)
    rule(67, 1228, 67, 1313)
    rule(1061, 1228, 1061, 1313)
    rule(103, 1350, 1025, 1350)
    for (right in listOf(false, true)) {
        saved {
            canvas.translate(if (right) 1061f else 67f, 1152f)
            if (right) canvas.scale(-1f, 1f)
            path(stroke = 4f) {
                moveTo(0f, 77f); lineTo(0f, 51f); lineTo(19f, 51f); lineTo(19f, 66f)
                lineTo(8f, 66f); lineTo(8f, 43f); lineTo(22f, 43f); lineTo(22f, 10f)
                lineTo(10f, 10f); lineTo(10f, 22f); lineTo(43f, 22f); lineTo(43f, 8f)
                lineTo(66f, 8f); lineTo(66f, 19f); lineTo(51f, 19f); lineTo(51f, 0f)
                lineTo(78f, 0f)
                moveTo(0f, 17f); lineTo(0f, 0f); lineTo(17f, 0f)
                moveTo(0f, 37f); lineTo(0f, 27f); lineTo(29f, 27f); lineTo(29f, 0f)
                lineTo(41f, 0f)
                moveTo(0f, 160f); lineTo(0f, 173f); lineTo(34f, 173f); lineTo(34f, 185f)
                lineTo(0f, 185f); lineTo(0f, 198f); lineTo(12f, 198f); lineTo(12f, 163f)
                lineTo(24f, 163f); lineTo(24f, 198f); lineTo(38f, 198f)
            }
        }
    }
}
