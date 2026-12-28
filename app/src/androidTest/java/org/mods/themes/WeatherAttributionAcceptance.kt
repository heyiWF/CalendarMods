package org.mods.themes

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.key
import com.calendarmods.CalendarTheme
import com.calendarmods.MainActivity
import com.calendarmods.ThemeStyle
import com.calendarmods.ThemeStyleSheet
import com.calendarmods.ThemeStyleStore
import java.util.UUID

/** Offline regression for the style sheet, using an isolated test application id. */
class WeatherAttributionAcceptance : Instrumentation() {
    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        start()
    }

    override fun onStart() {
        val report = Bundle()
        var activity: MainActivity? = null
        val context = targetContext
        val id = "remote.calendar.test." + UUID.randomUUID()
        val theme = CalendarTheme.GOLDEN.copy(id = id, title = "天气测试")
        val other = theme.copy(id = "$id.other", title = "普通主题")
        val fixtures = listOf(theme, other, theme.copy(version = 2))
        try {
            check(context.packageName.startsWith("org.mods.accept."))
            val host = startActivitySync(Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as MainActivity
            activity = host
            val store = ThemeStyleStore(host)
            fun verify(item: CalendarTheme, expected: Int) {
                runOnMainSync {
                    host.setContent {
                        MaterialTheme {
                            // Reopen the sheet, as the app does after leaving the full-screen theme.
                            key(item.id, item.version, expected) {
                                ThemeStyleSheet(item, ThemeStyle(), store, {}, {}, {})
                            }
                        }
                    }
                }
                val title = item.title.substringBefore(" · ") + "样式"
                val text = mutableListOf<String>()
                repeat(40) {
                    SystemClock.sleep(100)
                    text.clear()
                    fun visit(node: AccessibilityNodeInfo?) {
                        node ?: return
                        node.text?.let { text.add(it.toString()) }
                        for (index in 0 until node.childCount) visit(node.getChild(index))
                    }
                    visit(uiAutomation.rootInActiveWindow)
                    if (title in text && "完成" in text && text.count { it == "天气" } == expected &&
                        text.count { "和风天气" in it } == expected) return
                }
                error("Expected $expected weather credits on ${item.id} v${item.version}, got $text")
            }

            check(StudioFiles.folder(context).let { it.isDirectory || it.mkdirs() })
            for (item in fixtures) {
                StudioFiles.header(context, item.id, item.version)
                    .writeText("""{"doc":{"layers":[]}}""")
            }
            verify(CalendarTheme.GOLDEN, 0)
            StudioFiles.recordWeatherRequest(context, null, 0)
            StudioWeather(context).snapshot(Uri.parse("https://appassets.androidplatform.net/studio/weather.json?parts=current"), id, 1)
            check(!StudioFiles.weatherRequested(context, id, 1)) // No city selected.
            verify(theme, 0)
            StudioFiles.recordWeatherRequest(context, id, 1)
            check(StudioFiles.weatherRequested(context, theme.id, theme.version))
            verify(theme, 1)
            verify(other, 0)
            verify(theme.copy(version = 2), 0)
            StudioFiles.recordWeatherRequest(context, other.id, 1)
            verify(other, 1)
            verify(theme, 1)
            report.putString("stream", "PASS built-in, preview, unconfigured, independent themes and versions\n")
        } catch (failure: Throwable) {
            report.putString("stream", "FAIL " + android.util.Log.getStackTraceString(failure))
        } finally {
            activity?.let { runOnMainSync(it::finish) }
            val editor = StudioFiles.preferences(context).edit()
            for (item in fixtures) {
                StudioFiles.header(context, item.id, item.version).delete()
                editor.remove("weather.${item.id}.${item.version}").remove("options.${item.id}.${item.version}")
            }
            editor.apply()
            finish(if (report.getString("stream", "").startsWith("PASS")) Activity.RESULT_OK
                else Activity.RESULT_CANCELED, report)
        }
    }
}
