package com.calendarmods

import android.graphics.Typeface
import android.graphics.fonts.Font
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.font.FontFamily
import java.io.File

internal val LocalThemeFonts = staticCompositionLocalOf<Map<String, Map<String, FontFamily>>> { emptyMap() }
internal val LocalCalendarFont = staticCompositionLocalOf<FontFamily?> { null }

/** Validate with Android's font parser; never accept a silently substituted default Typeface. */
internal object ThemeFonts {
    const val MAX_FILE_BYTES = 16 * 1024 * 1024
    const val MAX_PACKAGE_BYTES = 32 * 1024 * 1024

    fun load(file: File): FontFamily {
        require(file.length() in 1..MAX_FILE_BYTES.toLong()) { "Font must be at most 16 MiB" }
        val signature = ByteArray(4).also { bytes ->
            java.io.DataInputStream(file.inputStream()).use { it.readFully(bytes) }
        }.toList()
        require(signature == listOf<Byte>(0, 1, 0, 0) || signature == "OTTO".toByteArray().toList()) {
            "Only TTF and OTF fonts are supported"
        }
        val font = Font.Builder(file).build()
        val family = android.graphics.fonts.FontFamily.Builder(font).build()
        return FontFamily(Typeface.CustomFallbackBuilder(family).setSystemFallback("sans-serif").build())
    }
}

// A null pair means the author still controls every layer. Empty entries explicitly select system.
internal data class ScriptFaces(val chinese: String, val other: String) {
    companion object {
        fun read(context: android.content.Context, id: String): ScriptFaces? =
            if (!org.mods.themes.StudioFiles.custom(context,id)) null else ScriptFaces(
                org.mods.themes.StudioFiles.choice(context,id,true),
                org.mods.themes.StudioFiles.choice(context,id,false))
    }
}

internal val LocalOtherFont = staticCompositionLocalOf<FontFamily?> { null }
internal fun han(cp: Int) = cp in 0x2E80..0x303F || cp in 0x31C0..0x31EF ||
    cp in 0x3400..0x4DBF || cp in 0x4E00..0x9FFF || cp in 0xF900..0xFAFF ||
    cp in 0xFF01..0xFF60 || cp in 0x20000..0x323AF

internal inline fun scriptRuns(text: String, block: (Int, Int, Boolean) -> Unit) {
    var start = 0
    while (start < text.length) {
        val chinese = han(text.codePointAt(start))
        var end = start
        do {
            end += Character.charCount(text.codePointAt(end))
        } while (end < text.length && han(text.codePointAt(end)) == chinese)
        block(start,end,chinese)
        start = end
    }
}

@androidx.compose.runtime.Composable
internal fun themedText(value: String): androidx.compose.ui.text.AnnotatedString {
    val other = LocalOtherFont.current ?: return androidx.compose.ui.text.AnnotatedString(value)
    return androidx.compose.ui.text.buildAnnotatedString {
        append(value)
        scriptRuns(value) { start,end,chinese ->
            if (!chinese) addStyle(androidx.compose.ui.text.SpanStyle(fontFamily = other),start,end)
        }
    }
}
