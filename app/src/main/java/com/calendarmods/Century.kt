package com.calendarmods

/** The bound-in 百岁图 counts nominal age from one, listing each cohort right to left. */
internal data class Cohort(val age: Int) {
    val year = EDITION + 1 - age
    val cycle = STEMS[(year - 4) % 10].toString() + BRANCHES[(year - 4) % 12]
    val animal = "鼠牛虎兔龙蛇马羊猴鸡犬猪"[(year - 4) % 12]
    val numerals = year.toString().map { DIGITS[it.digitToInt()] }.joinToString("")
    val label: String = when (age) {
        in 1..9 -> DIGITS[age].toString() + "岁"
        10 -> "十岁"
        in 11..19 -> "十" + DIGITS[age % 10]
        20 -> "二十"
        in 21..29 -> "廿" + DIGITS[age % 10]
        30 -> "三十"
        in 31..39 -> "卅" + DIGITS[age % 10]
        100 -> "一百"
        else -> DIGITS[age / 10].toString() + (if (age % 10 == 0) '十' else DIGITS[age % 10])
    }
}

private val harvestVerses = listOf(
    "适遇丁未羊出头" to "高中低田得半收",
    "猪瘟灾难妨六畜" to "疾病相缠忧民流",
    "过早禾苗皆得稔" to "不及时岁空用求",
    "桑叶前后方为贵" to "丝绵何处得讨究",
)
private val bearings = listOf("癸子壬", "寅艮丑", "乙卯甲", "巳巽辰", "丁午丙", "申坤未", "辛酉庚", "亥乾戌")
private val annualAdvice = listOf(
    "旁黄五黄旁黄", "天符小利岁破", "向煞金神向煞", "小利年克年克",
    "大利岁退大利", "劫煞年克太岁", "坐煞灾煞坐煞", "地符阴府岁煞",
)
private val trigrams = "坎艮震巽离坤兑乾"
private val annualStars = listOf("五黄", "三碧", "七赤", "八白", "四绿", "六白", "二黑", "一白")
private val corners = listOf("蚕室", "奏书", "力士", "博士")

internal fun centuryReading(): String = buildString {
    appendLine("丁未年春牛交节图")
    for ((a, b) in harvestVerses) appendLine("$a，$b。")
    appendLine()
    appendLine("丁未流年事款　大利东南，不利西方")
    appendLine("是年三煞在西，五黄占坎，岁破在丑。凡申庚酉辛戌壬子癸丑九山忌用，余各山利。")
    appendLine("太岁压祭主，丙辰、乙丑、甲戌、癸未、壬辰、辛丑六生人，下葬时避之吉。")
    appendLine()
    appendLine("年盘　中宫九紫")
    for (i in trigrams.indices) {
        val corner = if (i % 2 == 1) "　" + corners[i / 2] else ""
        appendLine(trigrams[i] + "　" + annualStars[i] + corner)
        appendLine(bearings[i].mapIndexed { j, b ->
            b.toString() + annualAdvice[i].substring(j * 2, j * 2 + 2)
        }.joinToString("　"))
    }
    appendLine()
    appendLine("天地有节　福满中华")
    appendLine("丁未年 2027 百岁图")
    for (age in 1..100) {
        val a = Cohort(age)
        appendLine()
        appendLine("${a.year} 年　${a.cycle}年　生肖${a.animal}　$age 岁")
    }
}

internal fun Letterpress.century() = saved {
    // The two square charts and the ruled table share a 2220-unit measure.
    canvas.translate(22f, 24f)
    canvas.scale(1006f / 2220f, 1326f / 2930f)
    box(0, 0, 1090, 864, stroke = 4f)
    box(1130, 0, 1090, 864, stroke = 4f)
    rule(0, 143, 1090, 143)
    rule(1130, 143, 2220, 143)
    text("丁未流年事款大利东南不利西方".reversed(), 31, 26, 1030, 93, serif)
    text("丁未年春牛交节图".reversed(), 1149, 22, 1050, 103, serif)
    for (x in intArrayOf(177, 913, 1307, 2043)) rule(x, 143, x, 864)
    column("是年三煞在西五黄占坎岁破在丑凡申", 96, 155, 67, 697, serif)
    column("庚酉辛戌壬子癸丑九山忌用余各山利", 12, 155, 67, 697, serif)
    column("太岁压祭主", 934, 150, 134, 243, serif)
    column("丙辰乙丑甲戌", 1010, 395, 63, 205, serif)
    column("癸未壬辰辛丑", 930, 395, 63, 205, serif)
    column("六生人", 934, 605, 134, 144, serif)
    column("下葬时", 1010, 750, 65, 106, serif)
    column("避之吉", 930, 750, 65, 106, serif)
    annualCompass()
    cut("pasture", 1313, 148, 723, 710, color = null)
    risingSun()
    harvestVerses.forEachIndexed { i, v ->
        val x = intArrayOf(2140, 2055, 1225, 1142)[i]
        column(v.first, x, 156, 67, 335, serif)
        column(v.second, x, 517, 67, 335, serif)
    }
    box(0, 882, 2220, 162)
    scroll(23, "天地有节")
    scroll(1792, "福满中华")
    text("丁未年", 464, 914, 481, 99, brush, WHITE, 2f)
    text(EDITION.toString(), 957, 925, 326, 88, heavy, WHITE)
    text("百岁图", 1299, 914, 457, 99, brush, WHITE, 2f)
    box(0, 1064, 2220, 1865, stroke = 4f)
    box(10, 1074, 2200, 1845, stroke = 2f, r = 28)
    for (i in 0..3) saved {
        canvas.translate(if (i % 2 == 0) 0f else 2220f, if (i < 2) 1064f else 2929f)
        canvas.scale(if (i % 2 == 0) 1f else -1f, if (i < 2) 1f else -1f)
        for (j in 0..2) {
            oval(5 + 15 * j, 4, 15, 15, ink, 3f)
            oval(4, 5 + 15 * j, 15, 15, ink, 3f)
        }
    }
    for (r in 0..2) {
        val top = 1080 + r * 612
        val count = if (r == 2) 34 else 33
        if (r > 0) {
            for (k in 0..43) {
                val x = 16 + k * 50
                rule(x, top, x + 27, top, 5f)
                rule(x + 34, top, x + 40, top, 5f)
            }
        }
        for (i in 0 until count) {
            val cohort = Cohort(r * 33 + i + 1)
            val x = 23 + (count - i - 1) * 2174 / count
            column(cohort.label + cohort.cycle + "年肖" + cohort.animal, x + 5, top + 18, 56, 361, serif, PINE)
            column(cohort.numerals, x + 6, top + 397, 54, 191, serif)
        }
    }
}

private fun Letterpress.scroll(x: Int, label: String) {
    box(x, 895, 405, 134, WHITE, 33)
    box(x + 14, 906, 377, 112, PINE, 21, 7f)
    box(x + 21, 915, 363, 94, PINE, 12, 3f)
    for (j in listOf(0, 1)) saved {
        canvas.translate(x + 7f + 390f * j, 901f)
        if (j == 1) canvas.scale(-1f, 1f)
        for (i in 0..2) {
            oval(0, 6 + 37 * i, 34, 36, PINE, 6f)
            oval(9, 16 + 37 * i, 16, 17, PINE, 3f)
        }
    }
    text(label, x + 55, 930, 295, 64, serif)
}

private fun Letterpress.annualCompass() = saved {
    canvas.translate(545f, 504f)
    canvas.scale(1f, .978f)
    column("南九紫北", -34, -75, 68, 150, serif)
    text("东", -82, -22, 44, 45, serif)
    text("西", 38, -22, 44, 45, serif)
    for (i in 0..7) saved {
        canvas.rotate(45f * i)
        for (radius in intArrayOf(88, 144, 202, 262, 368)) {
            val end = (radius * .414214f).toInt()
            rule(-end, radius, end, radius, 3f)
        }
        rule(36, 87, 153, 368, 3f)
        text(trigrams[i].toString(), -44, 98, 88, 40, sans, PINE)
        text(annualStars[i].reversed(), -59, 155, 118, 37)
        text(bearings[i], -87, 211, 174, 39, sans, PINE)
        for (j in 0..2) column(annualAdvice[i].substring(2 * j, 2 * j + 2), -99 + 67 * j, 270, 63, 86)
        if (i % 2 == 1) column(corners[i / 2], -50, 377, 100, 111, sans, PINE)
    }
}
