package com.calendarmods

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.time.LocalDate

class PaperBookTest {
    private val assets = File("src/main/assets/almanac")
    private val book by lazy { PaperBook(assets.resolve("2027.json").readText()) }
    private fun leaf(ordinal: Int) = book.days[ordinal - 1]

    @Test fun oneChronologicalLeafPerDay() {
        assertEquals(365, book.days.size)
        assertEquals(56, book.days.count { it.plate })
        assertEquals(81, book.days.count { it.red })
        assertEquals(69, book.days.count { it.holiday })
        assertEquals(258, book.days.count { it.fortune.isNotEmpty() })
        assertEquals(79, book.days.count { it.wedding })
        assertEquals(74, book.days.count { it.opening })
        assertEquals(listOf(23, 26, 30), book.days.filter { it.cleaning }.map { it.ordinal })
        assertEquals(309, book.days.count { it.sidebar.isNotEmpty() })
        assertEquals(37, book.days.count { d -> d.layers.any { it.kind == "prayer" } })
        assertTrue(leaf(293).matches("祈福吉日"))
        assertTrue(book.days.none { it.fortune.isNotEmpty() && (it.wedding || it.opening || it.cleaning) })
        assertEquals(75, book.days.count { it.sidebar == "本日修造大利" })
        assertTrue(book.days.all { it.red || !it.holiday })
        assertTrue(book.days.all { it.week != 0 || it.holiday })
        assertEquals(0, LocalDate.parse("2026-12-31").pageIndex())
        assertEquals(364, LocalDate.parse("2028-02-29").pageIndex())
        for ((a, b) in book.days.zipWithNext()) {
            assertEquals(a.date.plusDays(1), b.date)
            assertEquals(if (a.lunarDay == (if (a.lunarMonth.endsWith("大")) 30 else 29)) 1 else a.lunarDay + 1, b.lunarDay)
        }
    }

    @Test fun allTwelveHoursStayInPrintedOrder() {
        assertEquals(4368, book.days.sumOf { it.hours.length })
        for (d in book.days) if (d.ordinal != 37) assertTrue(d.hours.matches(Regex("[吉中凶]{12}")))
        // These three disagree with the generic calculation. The app follows the original print.
        assertEquals("吉凶中凶吉吉吉吉中中中凶", leaf(210).hours)
        assertEquals("吉凶吉吉吉中吉凶凶吉中中", leaf(233).hours)
        assertEquals("中吉凶吉吉凶吉中吉凶中中", leaf(292).hours)
        assertEquals("中凶中凶中吉吉吉凶吉吉凶", leaf(38).hours)
        assertEquals("凶凶凶吉中吉中吉凶吉中中", leaf(39).hours)
    }

    @Test fun springAndTermTransitionsFollowPaper() {
        assertEquals("农历丙午年十二月小", leaf(34).lunarMonth)
        assertEquals("农历丁未年十二月小", leaf(35).lunarMonth)
        assertEquals(listOf(37, 38, 39), book.days.filter { it.spring }.map { it.ordinal })
        assertEquals("农历丁未年正月初一", leaf(37).lunar)
        assertTrue(leaf(37).good.isEmpty() && leaf(37).hours.isEmpty() && leaf(37).contents.contains("炷香"))
        assertEquals(listOf("祈福", "会亲友"), leaf(38).good)
        assertTrue(leaf(39).wedding && leaf(39).opening)
        val days = book.days.filter { it.termDay == "是日" }
        assertEquals(TERMS, days.map { it.caption })
        assertEquals(24, book.days.count { it.termDay == "明天" })
        for (d in days) {
            assertEquals("明天", leaf(d.ordinal - 1).termDay)
            assertEquals(d.caption, TERMS[d.term])
            assertTrue(d.layers.any { it.kind == "poem" && '/' in it.text })
            assertTrue(d.layers.any { it.kind == "time" && it.text.matches(Regex("[0-9]{1,2}时[0-5][0-9]分")) })
        }
        assertTrue(leaf(5).contents.contains("22时10分"))
        assertEquals("初十", leaf(365).termDay)
        assertEquals(0, leaf(365).term)
    }

    @Test fun everyTableIsCompleteAndConsistent() {
        for (d in book.days.filterNot { it.spring }) {
            val g = requireNotNull(d.grid)
            val key = d.date.toString()
            assertTrue(key, d.grade in listOf("大吉", "吉日", "平日"))
            assertEquals(key, d.fortune.isEmpty(), d.opening || d.cleaning || d.wedding)
            assertTrue(key, d.good.size in listOf(1, 2, 3, 4, 6, 9))
            assertEquals(key, 2, d.avoid.size)
            assertTrue(key, g.advice.size in 2..3 && g.directions.size in 2..3)
            assertTrue(key, g.center in 1..9 && g.age in 10..69)
            assertTrue(key, g.stars.size in 0..3 && g.fetus.size == 2)
            assertTrue(key, g.lucky.length == 6 && g.lucky.all { it in ANIMALS })
            assertEquals(key, 3, g.sound.length)
            assertEquals(key, 8, g.pillars.length)
            assertTrue(key, g.pillars.withIndex().all { (i, c) -> c in if (i % 2 == 0) STEMS else BRANCHES })
            assertEquals(key, ANIMALS[BRANCHES.indexOf(g.day[1])].toString(), g.animal)
            assertEquals(key, ANIMALS[(ANIMALS.indexOf(g.animal) + 6) % 12].toString(), g.clash)
            for (value in listOf(g.rise, g.fall)) {
                assertEquals(4, value.length)
                assertTrue(key, value.take(2).toInt() in 1..12 && value.takeLast(2).toInt() in 0..59)
            }
            for (value in listOf(g.forecast, g.numbers)) {
                assertTrue(key, value.length == 10 && value.chunked(2).all { it.toInt() in 1..49 })
            }
            assertFalse(key, d.contents.contains('_'))
        }
    }

    @Test fun datesMatchWholeMonthsAndDays() {
        for (key in listOf("1月4日", "01月04号", "2027 年 1 月 4 日", "01/04", "1.4", "2027-01-04")) {
            assertEquals(key, listOf(4), book.days.filter { it.matches(key) }.map { it.ordinal })
        }
        for (key in listOf("2027-02-29", "2028-02-06", "4月31号")) {
            assertFalse(key, book.days.any { it.matches(key) })
        }
        for (d in book.days) assertTrue(d.matches(d.date.toString()))
    }

    @Test fun printedExceptionsAndSearch() {
        assertEquals(listOf(4, 358), book.days.filter { it.matches("普庵祖师诞") }.map { it.ordinal })
        assertTrue(leaf(74).matches("消费者权益日"))
        assertTrue(leaf(219).matches("乾金命"))
        assertTrue(leaf(4).matches("摩羯座"))
        assertEquals("戊辰龙十一月运程——时来运转 厚德载福", leaf(2).fortune)
        assertEquals("白镴金", leaf(1).grid!!.sound)
        assertEquals("井泉水", leaf(5).grid!!.sound)
        assertEquals("0413203444", leaf(1).grid!!.forecast)
        assertEquals("0514283340", leaf(1).grid!!.numbers)
        assertEquals("12:20", leaf(2).grid!!.rise.hhmm())
        assertEquals("05:40", leaf(2).grid!!.fall.hhmm())
        assertEquals(listOf(52, 199), book.days.filter { "半月食" in it.good }.map { it.ordinal })
        assertEquals(listOf(100, 112), book.days.filter { it.grid?.stars?.isEmpty() == true }.map { it.ordinal })
        assertEquals("尾建", leaf(320).grid!!.let { it.mansion + it.duty })
        assertEquals("女定", leaf(324).grid!!.let { it.mansion + it.duty })
        assertEquals("平日", leaf(101).grade)
        assertEquals("平日", leaf(279).grade)
    }

    @Test fun allReferencedArtAndFontsAreShipped() {
        val files = buildSet {
            for (name in listOf("prayer", "pasture", "signs-a", "signs-b", "beasts-a", "beasts-b") + seasonArt) {
                add("illustrations/$name.webp")
            }
            for (day in book.days.filter { it.plate }) add("illustrations/" + day.ordinal + ".webp")
            for (face in listOf("Sans", "Heavy", "Serif", "Brush", "Ink")) add("type/$face.ttf")
            add("2027.json")
        }
        assertEquals(files, assets.walkTopDown().filter { it.isFile }.map { it.relativeTo(assets).invariantSeparatorsPath }.toSet())
        for (d in book.days) {
            d.art?.let { art ->
                val (w, h) = if (d.spring) 1150 to 913 else 414 to 255
                assertTrue(d.date.toString(), art.x >= 0 && art.y >= 0 && art.width > 0 && art.height > 0 &&
                    art.x + art.width <= w && art.y + art.height <= h)
            }
            for (part in d.layers) {
                val (w, h) = when { d.spring -> 1150 to 1374; d.plate -> 414 to 255; else -> 1050 to 780 }
                assertTrue(d.date.toString(), part.x >= 0 && part.y >= 0 && part.width > 0 && part.height > 0 &&
                    part.x + part.width <= w && part.y + part.height <= h)
            }
        }
    }

    @Test fun eachSeasonHasTheRightVignette() {
        val separate = mapOf(220 to "early-autumn", 266 to "drying-grain", 281 to "cranes")
        assertEquals(24, seasonArt.distinct().size)
        for (d in book.days.filter { it.termDay == "是日" }) {
            assertEquals(separate[d.ordinal] ?: d.ordinal.toString(), seasonArt[d.term])
        }
        assertEquals(65, assets.resolve("illustrations").listFiles()!!.size)
    }

    @Test fun highResolutionArtworkMatchesTheIllustrationRegister() {
        val register = org.json.JSONObject(File("../docs/illustrations.json").readText()).getJSONObject("images")
        val files = assets.resolve("illustrations").listFiles()!!
        assertEquals(files.size, register.length())
        for (file in files) {
            val entry = register.getJSONObject(file.nameWithoutExtension)
            val bytes = file.readBytes()
            val hash = java.security.MessageDigest.getInstance("SHA-256").digest(bytes)
                .joinToString("") { "%02x".format(it) }
            assertEquals(file.name, entry.getString("webp"), hash)
            assertEquals("RIFF", String(bytes, 0, 4))
            assertEquals("WEBP", String(bytes, 8, 4))
            val width = entry.getInt("width")
            val height = entry.getInt("height")
            assertTrue(file.name, width * height >= 1_500_000)
            assertTrue(file.name, entry.getString("prompt").isNotBlank())
        }
    }

    @Test fun hundredAgesAreContiguous() {
        assertEquals("丁未", Cohort(1).cycle)
        assertEquals("二〇二七", Cohort(1).numerals)
        assertEquals("戊辰", Cohort(100).cycle)
        assertEquals("一九二八", Cohort(100).numerals)
        assertEquals("一百", Cohort(100).label)
        assertTrue(centuryReading().contains("丁未年春牛交节图"))
        assertTrue(centuryReading().contains("1928 年　戊辰年　生肖龙　100 岁"))
        for (i in 1..100) {
            assertEquals(2, Cohort(i).label.length)
            if (i <= 40) assertEquals(Cohort(i).cycle, Cohort(i + 60).cycle)
        }
    }
}
