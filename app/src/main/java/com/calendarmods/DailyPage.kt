package com.calendarmods

internal fun Letterpress.leaf(day: Leaf) {
    masthead(day)
    if (day.spring) {
        springFestival(day)
        return
    }
    if (day.plate) {
        saved {
            canvas.translate(14f, 108f)
            canvas.scale(1022f / 414, 629f / 255)
            illustration(day)
            day.layers.forEach { lettering(it, day.number) }
        }
    } else {
        val width = DateFigures.largeWidth(day.number)
        DateFigures.draw(canvas, paint(), day.number, (PAGE_WIDTH - width) / 2, 133f, width, 580f)
        day.layers.forEach { lettering(it, day.number) }
        advice(day.sidebar)
    }
    if (day.holiday) holidayMark(890, 711, 135, 25)
    ribbon(day)
    table(day, requireNotNull(day.grid))
}

private fun Letterpress.masthead(day: Leaf) {
    box(37, 30, 232, 49)
    box(274, 30, 6, 49)
    box(285, 30, 489, 49)
    path(WHITE) {
        moveTo(307f, 32f); lineTo(750f, 32f); lineTo(766f, 54f)
        lineTo(750f, 77f); lineTo(307f, 77f); lineTo(292f, 54f); close()
    }
    box(779, 30, 6, 49)
    box(791, 30, 225, 49)
    saved {
        canvas.skew(-.19f, 0f)
        text(EDITION.toString(), 68, 35, 191, 38, serif, WHITE)
        text(MONTHS[day.date.monthValue - 1], 927, 37, 93, 35, serif, WHITE)
    }
    text("中国风生水起正宗日历系列", 313, 39, 431, 30, serif)
    val size = when (day.date.lengthOfMonth()) { 31 -> "大"; 30 -> "小"; else -> "平" }
    text(day.date.monthValue.toString() + "月" + size, 800, 37, 108, 35, heavy, WHITE)
}

private fun Letterpress.advice(s: String) {
    val work = s == "本日修造大利"
    val y = if (work) 217 else 164
    val mist = (ink and 0xffffff) or 0x46000000
    canvas.drawArc(923f, y.toFloat(), 1012f, y + 94f, 216f, 273f, false, paint(mist, 8f))
    path(mist) {
        moveTo(924f, y + 26f); quadTo(920f, y - 4f, 985f, y + 1f)
        lineTo(1001f, y + 12f); quadTo(957f, y + 4f, 924f, y + 26f)
    }
    text("风", 919, y + 13, 61, 53, script)
    text("水", 946, y + 50, 65, 42, script)
    if (work) {
        workMark(936, 343, 63, 212)
        return
    }
    box(971, y + 1, 32, 53, ink, 5)
    column("家居", 972, y + 3, 30, 50, brush, WHITE, .93f)
    val columns = s.split('/')
    val line = minOf(32, 380 / columns.maxOf { it.length })
    val center = 474
    columns.forEachIndexed { i, words ->
        val w = minOf(35, line + 7)
        val cx = if (columns.size == 1) 968 else if (i == 0) 985 else 951
        val h = line * words.length
        column(words, cx - w / 2, center - h / 2, w, h, brush, fraction = .92f, outline = .8f)
    }
}

private fun Letterpress.ribbon(day: Leaf) {
    box(25, 776, 1000, 5)
    if (day.fortune.isNotEmpty()) {
        val heading = day.fortune.substringBefore("——")
        val x = 25 + (heading.length + 1) * 28
        text(heading, 25, 745, x - 38, 25, sans, ink, 2f)
        rule(x, 758, x + 51, 758, 2.6f)
        text(day.fortune.substringAfter("——"), x + 64, 745, 272, 25)
    }
    if (day.wedding) weddingMark(26, 750)
    if (day.opening) text("开市吉日", if (day.cleaning) 297 else 462, 744, 126, 29, heavy)
    if (day.cleaning) text("今日大扫除大吉", if (day.opening) 509 else 376, 735, 296, 39, brush, ink, 1.6f)
    path {
        moveTo(837f, 778f); cubicTo(861f, 775f, 866f, 741f, 899f, 741f)
        lineTo(1025f, 741f); lineTo(1025f, 779f); close()
    }
    text("今日" + day.grade, 886, 747, 129, 27, heavy, WHITE)
}

internal fun Letterpress.holidayMark(x: Int, y: Int, width: Int, height: Int) {
    bauhinia(x, y, height)
    text("香港公众假期", x + height + 2, y + height / 5, width - height - 2, height * 2 / 3, brush, ink, 3f)
}

internal fun Letterpress.weddingMark(x: Int, y: Int) = saved {
    canvas.translate(x.toFloat(), y.toFloat())
    path {
        moveTo(8f, -9f); lineTo(145f, -9f); cubicTo(170f, -9f, 186f, 27f, 216f, 27f)
        lineTo(8f, 27f); close()
    }
    text("嫁娶吉日", 44, -2, 119, 26, heavy, WHITE)
    oval(-20, -29, 62, 62, WHITE)
    oval(-18, -27, 58, 58, ink, 2.8f)
    text("囍", -12, -17, 46, 39, heavy)
}

private fun Letterpress.workMark(x: Int, y: Int, w: Int, h: Int) {
    text("本日", x, y, w, h / 9, heavy)
    val base = y + h * 16 / 100
    val weight = w * .051f
    rule(x, base, x + w, base, weight)
    rule(x, base + h / 42, x + w, base + h / 42, weight)
    val top = y + h * 28 / 100
    box(x + 1, top, w - 2, h * 70 / 100, ink, stroke = weight)
    box(x - 2, y + h * 58 / 100, w + 4, h / 10, WHITE)
    column("修造大利", x + w / 5, top + h / 25, w * 3 / 5, h * 62 / 100, heavy)
}

internal fun Letterpress.lettering(layer: Lettering, day: Int) {
    val x = layer.x
    val y = layer.y
    val w = layer.width
    val h = layer.height
    val t = layer.text
    when (layer.kind) {
        "date" -> {
            oval(x, y, w, h, WHITE)
            oval(x, y, w, h, ink, 1.85f)
            // Reserve the same clear margin at square corners (especially 12, 21 and 22).
            val width = w * when (day) { 1 -> .42f; in 2..9 -> .59f; in 10..19 -> .642f; else -> .678f }
            val height = h * if (day < 10) .72f else .648f
            DateFigures.draw(canvas, paint(), day, x + (w - width) / 2, y + (h - height) / 2, width, height)
        }
        "seal" -> seal(t, x, y, w, h)
        "text" -> text(t, x, y, w, h, sans, ink, 1.3f)
        "white" -> text(t, x, y, w, h, serif, WHITE)
        "vertical" -> {
            column(t, x, y, w, h, brush, WHITE, .79f, 7f)
            column(t, x, y, w, h, brush, fraction = .79f, outline = 1.2f)
        }
        "column" -> column(t, x, y, w, h)
        "prose" -> {
            box(x - 2, y - 1, w + 4, h + 2, 0xEEFFFFFF.toInt(), 2)
            paragraph(t, x, y, w, h)
        }
        "work" -> workMark(x, y, w, h)
        "festival" -> {
            oval(x, y, w, h)
            column(t, x + 11, y + 9, w - 22, h - 18, sans, WHITE)
        }
        "headline" -> {
            text(t, x, y, w, h, brush, WHITE, 13f)
            text(t, x, y, w, h, brush, ink, 1.8f)
        }
        "season" -> {
            text(t.take(1), x - 6, y, 47, 38, script, ink, 1.3f)
            text(t.takeLast(1), x + 20, y + 34, 48, 40, script, ink, 1f)
            saved {
                canvas.translate(x + 10f, y + 42f)
                path(stroke = .52f) {
                    moveTo(18f, 2f); cubicTo(13f, 0f, 9f, 8f, 4f, 5f)
                    cubicTo(-3f, 2f, 1f, -2f, 5f, 0f); cubicTo(8f, -4f, 11f, 1f, 18f, 2f)
                    moveTo(9f, 2f); cubicTo(-1f, 6f, 2f, 0f, 6f, 2f)
                }
            }
        }
        "motto" -> {
            val span = maxOf(h, t.length * 10)
            rule(x, y, x + w, y, .7f)
            rule(x, y + span, x + w, y + span, .7f)
            column(t, x, y + 2, w, span - 4, serif)
        }
        "time" -> text(t, x, y, w, h, sans, ink, 1f)
        "poem" -> {
            val lines = t.split('/')
            val maxLength = lines.maxOf(String::length)
            lines.forEachIndexed { i, verse ->
                val right = x + w - i * w / lines.size
                val left = x + w - (i + 1) * w / lines.size
                column(verse, left, y, right - left, h * verse.length / maxLength, brush, fraction = .78f, outline = 1.8f)
            }
        }
        "story" -> {
            val lines = t.split('/').flatMap { ("　　" + it).chunked(11) }
            lines.forEachIndexed { i, line ->
                column(line, x + w - (i + 1) * w / lines.size, y, w / lines.size, h * line.length / 11, sans, fraction = .94f)
            }
        }
        "lantern" -> {
            t.forEachIndexed { i, c ->
                val left = x + i * w / t.length
                val span = w / t.length
                val cx = left + span / 2
                val radius = minOf(span * 42 / 100, 26)
                rule(cx, y, cx, y + h, 1f)
                box(cx - 6, y + 2, 12, h - 7, r = 1)
                for (j in -2..2) rule(cx + j * 2, y + h - 6, cx + j * 3, y + h, .71f)
                oval(cx - radius, y + 4, 2 * radius, h - 12)
                oval(cx - radius * 2 / 3, y + 5, radius * 4 / 3, h - 14, 0x87FFFFFF.toInt(), .55f)
                text(c.toString(), cx - 12, y + 9, 24, h - 22, brush, WHITE, 1.3f)
            }
        }
        "prayer" -> {
            val caption = h * 31 / 100
            val size = w * 24 / 100
            column(t.take(2), x, y, size, caption * 56 / 100, serif)
            column(t.takeLast(2), x + size / 5, y + caption * 56 / 100, size * 3 / 5, caption * 44 / 100, heavy)
            cut("prayer", x, y + caption, w, h - caption, sample = 2)
        }
        "placard" -> saved {
            canvas.rotate(-9f, x + w / 2f, y + h / 2f)
            column(t, x, y, w, h, brush, WHITE, .81f, 1.8f)
        }
        "greeting" -> column(t, x, y, w, h, brush, ink, .91f, 5f)
        "couplet" -> {
            column(t, x, y, w, h, brush, ink, .73f, 8f)
            column(t, x, y, w, h, brush, WHITE, .73f, 4.5f)
            column(t, x, y, w, h, brush, ink, .73f, 1.7f)
        }
        "arch" -> t.forEachIndexed { i, ch ->
            saved {
                canvas.translate(x + i * w / 3f, y + if (i == 1) 0f else 7f)
                canvas.rotate((i - 1) * 10f, w / 6f, h / 2f)
                text(ch.toString(), 2, 4, w / 3 - 5, h - 12, brush, ink, 1.2f)
            }
        }
        else -> error("未知排版 " + layer.kind)
    }
}
