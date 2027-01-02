package com.calendarmods

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

internal const val EDITION = 2027
internal const val ANIMALS = "鼠牛虎兔龙蛇马羊猴鸡狗猪"
internal const val BRANCHES = "子丑寅卯辰巳午未申酉戌亥"
internal const val STEMS = "甲乙丙丁戊己庚辛壬癸"
internal const val DIGITS = "〇一二三四五六七八九"
internal val SIGNS = "山羊 水瓶 双鱼 白羊 金牛 双子 巨蟹 狮子 处女 天秤 天蝎 射手".split(" ")
internal val TERMS = ("小寒 大寒 立春 雨水 惊蛰 春分 清明 谷雨 立夏 小满 芒种 " +
    "夏至 小暑 大暑 立秋 处暑 白露 秋分 寒露 霜降 立冬 小雪 大雪 冬至").split(" ")
internal val WEEKDAYS = "SUNDAY MONDAY TUESDAY WEDNESDAY THURSDAY FRIDAY SATURDAY".split(" ")
internal val MONTHS = "JAN FEB MAR APR MAY JUN JUL AUG SEP OCT NOV DEC".split(" ")
internal const val SPRING_GUIDE = "喜神西南，贵神正西，财神正西，炷香宜用子、寅、巳、申时，出行宜用子、寅、申、酉时，向西南方迎喜神，正西方迎贵神，财神大吉。"
private val chineseDate = Regex("""(?:(\d{4})年)?(\d{1,2})月(\d{1,2})[日号]?""")
private val numericDate = Regex("""(?:(\d{4})[-/.])?(\d{1,2})[-/.](\d{1,2})""")
internal val firstDate: LocalDate = LocalDate.of(EDITION, 1, 1)
internal val lastDate: LocalDate = LocalDate.of(EDITION, 12, 31)

internal fun LocalDate.pageIndex() = coerceIn(firstDate, lastDate).dayOfYear - 1

internal fun lunarDate(day: Int): String = when (day) {
    in 1..9 -> "初" + DIGITS[day]
    10 -> "初十"
    in 11..19 -> "十" + DIGITS[day - 10]
    20 -> "二十"
    in 21..29 -> "廿" + DIGITS[day - 20]
    30 -> "三十"
    else -> error("无效农历日期 $day")
}

internal fun String.hhmm() = take(2) + ":" + takeLast(2)
internal fun String.pairs() = chunked(2).joinToString(" ")

/** Coordinates are local to the illustrated plate, ordinary page, or Spring Festival spread. */
internal class ArtBox(a: JSONArray) {
    val x = a.getInt(0)
    val y = a.getInt(1)
    val width = a.getInt(2)
    val height = a.getInt(3)
}

internal class Lettering(a: JSONArray) {
    val kind = a.getString(0)
    val x = a.getInt(1)
    val y = a.getInt(2)
    val width = a.getInt(3)
    val height = a.getInt(4)
    val text = a.getString(5)
}

private fun JSONObject.strings(key: String): List<String> = getJSONArray(key).let { a ->
    List(a.length()) { a.getString(it) }
}

internal class AlmanacGrid(json: JSONObject) {
    val directions = json.strings("dirs")
    val advice = json.strings("warnings")
    val lucky = json.getString("lucky")
    val stars = json.strings("stars")
    val pillars = json.getString("bazi")
    val fetus = json.strings("fetus")
    val center = json.getInt("nine")
    val age = json.getInt("age")
    val duty = json.getString("duty")
    val mansion = json.getString("mansion")
    val sound = json.getString("sound")
    val stemElement = json.getString("stemElement")
    val branchElement = json.getString("branchElement")
    val animal = json.getString("animal")
    val clash = json.getString("clash")
    val sha = json.getString("sha")
    val rise = json.getString("rise")
    val fall = json.getString("fall")
    val forecast = json.getString("forecast")
    val numbers = json.getString("numbers")
    val day get() = pillars.substring(4, 6)

    fun reading(): String = listOf(
        "吉神方位" + directions.joinToString("，"), "择吉须知" + advice.joinToString("，"),
        "吉祥生肖$lucky", "今日吉星" + stars.joinToString("，"), "今日八字" + pillars.pairs(),
        "天干" + day[0] + "属" + stemElement, "地支" + day[1] + "属" + branchElement,
        "纳音$sound", mansion + "宿", duty + "日", animal + "日冲" + clash + "生年",
        "正冲肖$clash" + age + "岁", "煞" + sha + "方", "今日胎神" + fetus.joinToString(""),
        "本日" + starName(center), "涨潮 " + rise.hhmm(), "落潮 " + fall.hhmm(),
        "四柱预测 " + forecast.pairs(), "今日吉数 " + numbers.pairs(),
    ).joinToString("。")
}

internal fun starName(n: Int): String = DIGITS[n].toString() + " 白黑碧绿黄白赤白紫"[n]

internal class Leaf(json: JSONObject) {
    val date: LocalDate = LocalDate.parse(json.getString("date"))
    val number get() = date.dayOfMonth
    val ordinal get() = date.dayOfYear
    val week get() = date.dayOfWeek.value % 7
    val red = json.getBoolean("red")
    val holiday = json.getBoolean("holiday")
    val lunarMonth = json.getString("lunarMonth")
    val lunarDay = json.getInt("lunarDay")
    val lunar = lunarMonth.dropLast(1) + lunarDate(lunarDay)
    val plate = json.getBoolean("plate")
    val art = if (plate) ArtBox(json.getJSONArray("image")) else null
    val layers = json.getJSONArray("layers").let { a -> List(a.length()) { Lettering(a.getJSONArray(it)) } }
    val sidebar = json.optString("sidebar")
    val sign = json.optInt("sign", -1)
    val term = json.optInt("term", -1)
    val termDay = json.optString("termDay")
    val grade = json.optString("grade")
    val fortune = json.optString("fortune")
    val good = json.strings("yi")
    val avoid = json.strings("ji")
    val hours = json.getString("hours")
    val wedding = json.getBoolean("wedding")
    val opening = json.getBoolean("opening")
    val cleaning = json.getBoolean("cleaning")
    val grid = json.optJSONObject("grid")?.let(::AlmanacGrid)
    val spring get() = grid == null
    val caption: String = if (spring) "春节" else layers.firstOrNull {
        it.kind in listOf("season", "vertical", "headline", "lantern", "festival")
    }?.text ?: ""
    val label = "$EDITION 年 " + date.monthValue + " 月 $number 日　星期" + "日一二三四五六"[week]
    val contents: String by lazy(LazyThreadSafetyMode.NONE) {
        buildList {
            add(lunar)
            if (spring) add("春节，祈福吉日")
            if (ordinal == 37) add("迎春，恭禧发财。$SPRING_GUIDE")
            if (ordinal == 38) add("福宁康寿")
            if (ordinal == 39) add("聚宝盆，吉祥如意")
            layers.filter { it.text.isNotBlank() && (!spring || it.kind !in setOf("white", "greeting", "text")) }
                .forEach { add(it.text.replace("/", "")) }
            if (sidebar.isNotEmpty()) add(sidebar.replace("/", ""))
            if (holiday) add("香港公众假期")
            if (wedding) add("嫁娶吉日")
            if (opening) add("开市吉日")
            if (cleaning) add("今日大扫除大吉")
            if (fortune.isNotEmpty()) add(fortune)
            if (grade.isNotEmpty()) add("今日$grade")
            if (sign >= 0) add(SIGNS[sign] + "座")
            if (term >= 0 && termDay != "是日") add(termDay + TERMS[term])
            if (good.isNotEmpty()) add("宜" + good.joinToString("、"))
            if (avoid.isNotEmpty()) add("忌" + avoid.joinToString("、"))
            if (hours.isNotEmpty()) add("时辰吉凶" + hours.mapIndexed { i, ch -> BRANCHES[i].toString() + "时" + ch }.joinToString("，"))
            grid?.let { add(it.reading()) }
        }.joinToString("。")
    }

    fun matches(query: String): Boolean {
        val compact = query.filterNot(Char::isWhitespace)
        val civil = chineseDate.matchEntire(compact) ?: numericDate.matchEntire(compact)
        if (civil != null) {
            val (year, month, day) = civil.destructured
            return (year.isEmpty() || year.toInt() == EDITION) &&
                month.toInt() == date.monthValue && day.toInt() == number
        }
        return date.toString().contains(compact) || label.filterNot(Char::isWhitespace).contains(compact) ||
            contents.contains(query) || (query.contains("诞") && contents.contains(query.replace('诞', '旦'))) ||
            (query.contains("摩羯") && sign == 0 && contents.contains(query.replace("摩羯", "山羊")))
    }
}

internal class PaperBook(data: String) {
    val days = JSONArray(data).let { rows ->
        List(rows.length()) { Leaf(rows.getJSONObject(it)) }
    }

    init {
        require(days.size == lastDate.dayOfYear && days.indices.all { days[it].date == firstDate.plusDays(it.toLong()) })
    }
}
