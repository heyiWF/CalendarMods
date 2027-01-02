package com.calendarmods

import android.graphics.LinearGradient
import android.graphics.Shader

/** The type block is measured on a 2000 by 1144 rectified grid, twice the page scale. */
internal fun Letterpress.table(day: Leaf, g: AlmanacGrid) = saved {
    canvas.translate(25f, TABLE_TOP.toFloat())
    canvas.scale(.5f, .5f)
    heading(day)
    box(2, 282, 1994, 858, stroke = 7f)
    for (x in intArrayOf(105, 1895)) rule(x, 280, x, 1066, 8f)
    for (x in intArrayOf(800, 1200)) rule(x, 280, x, 1141, 8f)
    for (y in intArrayOf(565, 806)) {
        rule(105, y, 800, y)
        rule(1200, y, 1895, y)
    }
    rule(380, 806, 380, 1066)
    rule(1485, 280, 1485, 565)
    rule(0, 1066, 800, 1066, 7f)
    rule(1200, 1066, 1999, 1066, 7f)
    margin(g.lucky.take(3), false)
    margin(g.lucky.takeLast(3), true)
    capsule("宜", 135, 341, 166)
    activities(day.good)
    capsule("忌", 1226, 341, 166)
    rows(day.avoid, 1306, 309, 162, 224, maxHeight = 64)
    capsule("吉神方位", 1510, 315, 218)
    rows(g.directions, 1585, 298, 292, 250, maxHeight = 66)
    capsule("择吉须知", 135, 585, 203)
    if (g.advice.size == 2) {
        g.advice.forEachIndexed { i, line ->
            line.forEachIndexed { j, ch -> text(ch.toString(), 275 + j * 119, 600 + i * 100, 86, 66) }
        }
    } else {
        rows(g.advice, 236, 578, 526, 215)
    }
    capsule("时辰吉凶", 1225, 585, 204)
    hourTable(day.hours, 1295, 589, 587, 201)
    capsule("今日吉星", 134, 833, 205)
    rows(g.stars, 213, 824, 151, 229, maxHeight = 62)
    capsule("今日八字", 404, 833, 205)
    listOf("年", "月", "日", "起时").forEachIndexed { i, label ->
        val x = 485 + 76 * i
        text(label, x, 838, 72, 44, serif)
        column(g.pillars.substring(i * 2, i * 2 + 2), x, 896, 72, 157, fraction = .74f)
    }
    compass(g.center)
    box(1517, 807, 70, 260)
    column("煞" + g.sha + "方", 1520, 813, 64, 248, sans, WHITE, .63f)
    capsule("今日胎神", 1602, 833, 205)
    rows(g.fetus, 1680, 846, 197, 181, maxHeight = 59)
    spine(g)
    box(0, 1066, 260, 77)
    box(1739, 1066, 260, 77)
    text("涨潮", 9, 1082, 115, 43, sans, WHITE)
    text(g.rise.hhmm(), 131, 1083, 119, 39, sans, WHITE)
    text("四柱预测", 270, 1081, 202, 44)
    text(g.forecast.pairs(), 480, 1084, 305, 40)
    text("今日吉数", 1214, 1081, 198, 44)
    text(g.numbers.pairs(), 1423, 1084, 302, 40)
    text("落潮", 1748, 1082, 114, 43, sans, WHITE)
    text(g.fall.hhmm(), 1870, 1083, 117, 39, sans, WHITE)
}

private fun Letterpress.heading(day: Leaf) {
    box(0, 21, 2000, 262)
    box(14, 36, 249, 233, WHITE, 31)
    box(1728, 36, 249, 233, WHITE, 31)
    zodiac(day.sign)
    text(SIGNS[day.sign] + "座", 55, 226, 163, 34, sans, ink, 1.6f)
    seasonThumbnail(day.term)
    text(day.termDay + TERMS[day.term], 1750, 227, 206, 34, sans, ink, 1.6f)
    for (x in intArrayOf(281, 992, 1698)) box(x, 33, 15, 237, WHITE)
    blockType(lunarDate(day.lunarDay) + "日", 297, 26, 682, 174, WHITE)
    blockType("星期" + "日一二三四五六"[day.week], 1027, 26, 668, 173, WHITE)
    box(292, 203, 686, 66, WHITE)
    box(1020, 203, 684, 66, WHITE)
    text(day.lunarMonth, 305, 214, 662, 47, sans, ink, 2f)
    text(WEEKDAYS[day.week].toList().joinToString(" "), 1035, 217, 645, 38)
}

private fun Letterpress.margin(signs: String, right: Boolean) = saved {
    if (right) {
        canvas.translate(2000f, 0f)
        canvas.scale(-1f, 1f)
    }
    scrollFinial()
    saved {
        canvas.translate(0f, 1344f)
        canvas.scale(1f, -1f)
        scrollFinial()
    }
    saved {
        if (right) {
            canvas.translate(105f, 0f)
            canvas.scale(-1f, 1f)
        }
        column("吉祥生肖", 19, 439, 67, 166, brush)
    }
    signs.forEachIndexed { i, c ->
        animal(ANIMALS.indexOf(c), 8, 609 + i * 102, 90, 95)
    }
}

private fun Letterpress.capsule(name: String, x: Int, y: Int, h: Int) {
    box(x, y, 62, h, ink, 31, 4f)
    if (name.length == 1) text(name, x + 5, y + h / 2 - 32, 52, 64, heavy)
    else column(name, x + 5, y + 13, 52, h - 26, sans, fraction = .88f)
}

private fun Letterpress.activities(list: List<String>) {
    val columns = when (list.size) {
        1 -> 1
        2, 4 -> 2
        else -> 3
    }
    val rows = list.size / columns
    val stepX = if (columns == 3) 188 else 224
    val stepY = if (rows == 3) 87 else 105
    val width = when (columns) { 3 -> 148; 2 -> 167; else -> 250 }
    val height = if (rows == 3) 61 else 69
    list.forEachIndexed { i, word ->
        val x = 495 + (2 * (i % columns) - columns + 1) * stepX / 2
        val y = 424 + (2 * (i / columns) - rows + 1) * stepY / 2
        text(word, x - width / 2, y - height / 2, width, height)
    }
}

internal fun Letterpress.hourTable(hours: String, x: Int, y: Int, w: Int, h: Int) {
    val intervals = listOf("23~1", "1~3", "3~5", "5~7", "7~9", "9~11", "11~13", "13~15", "15~17", "17~19", "19~21", "21~23")
    for (i in 0..11) {
        val left = x + i * w / 12
        val cell = x + (i + 1) * w / 12 - left
        text(BRANCHES[i].toString(), left, y + h / 30, cell, h * 28 / 100)
        text(intervals[i], left + 1, y + h * 43 / 100, cell - 2, h * 14 / 100, sans, ink, 2f)
        text(hours[i].toString(), left, y + h * 68 / 100, cell, h * 28 / 100)
    }
}

private fun Letterpress.spine(g: AlmanacGrid) {
    box(799, 279, 404, 115)
    text("风生水起", 807, 296, 387, 77, brush, WHITE, 1.5f)
    val tint = paint(ink)
    tint.shader = LinearGradient(0f, 394f, 0f, 628f, (ink and 0xffffff) or 0x45000000,
        ink and 0xffffff, Shader.TileMode.CLAMP)
    canvas.drawRect(804f, 394f, 1196f, 628f, tint)
    tint.shader = null
    listOf("天干", "地支", "纳音", "廿八宿", "十二神").forEachIndexed { i, field ->
        val y = 395 + 74 * i
        text(if (i < 3) field.toList().joinToString("　") else field, 814, y + 15, 121, 41)
        if (i < 3) {
            text("属", 1065, y + 16, 50, 42, heavy)
            text(listOf(g.stemElement, g.branchElement, g.sound.last().toString())[i], 1130, y + 16, 59, 42)
        } else {
            text(if (i == 3) "宿" else "日", 1099, y + 16, 58, 42)
        }
        if (i < 4) {
            rule(815, y + 73, 936, y + 73, 3f)
            rule(1066, y + 73, 1186, y + 73, 3f)
        }
    }
    text(g.day[0].toString(), 939, 404, 122, 60, heavy)
    text(g.day[1].toString(), 939, 478, 122, 60, heavy)
    text(g.sound.take(2), 944, 542, 112, 27, heavy)
    text(g.sound.last().toString(), 937, 574, 126, 43, heavy)
    text(g.mansion, 938, 624, 124, 63, heavy)
    text(g.duty, 938, 698, 124, 61, heavy)
    animal(ANIMALS.indexOf(g.animal), 812, 766, 233, 232)
    animal(ANIMALS.indexOf(g.clash), 1050, 886, 139, 135, mirrored = true)
    text((g.animal + "日冲" + g.clash + "生年").toList().joinToString(" "), 811, 1026, 377, 46)
    text("正 冲 肖 " + g.clash + g.age + " 岁", 811, 1083, 377, 46)
}

private fun Letterpress.compass(center: Int) = saved {
    canvas.translate(1358f, 937f)
    val corner = "本日" + starName(center)
    corner.forEachIndexed { i, c ->
        text(c.toString(), if (i % 2 == 0) -149 else 106, if (i < 2) -116 else 83, 43, 37)
    }
    val pale = (ink and 0xffffff) or 0x5a000000
    val dirs = listOf("南", "西南", "西", "西北", "北", "东北", "东", "东南")
    dirs.forEachIndexed { i, direction ->
        saved {
            canvas.rotate(45f * i)
            path(pale) { moveTo(-34f, -82f); lineTo(34f, -82f); lineTo(21f, -48f); lineTo(-21f, -48f); close() }
            rule(20, -47, 34, -81, 1.6f)
            box(-35, -119, 70, 30, if (i % 2 == 0) ink else pale, 5)
            val w = if (i % 2 == 0) 35 else 67
            saved {
                if (i in 3..5) canvas.rotate(180f, 0f, -104f)
                if (i == 2 || i == 6) canvas.rotate(-45f * i, 0f, -104f)
                text(direction, -w / 2, -116, w, 24, sans, if (i % 2 == 0) WHITE else ink)
            }
            canvas.rotate(-45f * i, 0f, -65f)
            text("离坤兑乾坎艮震巽"[i].toString(), -14, -77, 29, 24, heavy)
        }
    }
    path {
        moveTo(-21f, -49f); lineTo(21f, -49f); lineTo(50f, -21f); lineTo(50f, 21f)
        lineTo(21f, 49f); lineTo(-21f, 49f); lineTo(-50f, 21f); lineTo(-50f, -21f); close()
    }
    intArrayOf(-1, 4, -3, -2, 0, 2, 3, -4, 1).forEachIndexed { i, offset ->
        val x = (i % 3 - 1) * 29
        val y = (i / 3 - 1) * 29
        oval(x - 14, y - 14, 28, 28, WHITE)
        text(((center + offset + 8) % 9 + 1).toString(), x - 10, y - 10, 20, 20, serif)
    }
}
