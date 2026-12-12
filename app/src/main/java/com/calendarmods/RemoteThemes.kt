package com.calendarmods

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.mods.themes.ThemeFeed

internal data class ThemeAsset(val digest: String, val size: Int)
internal data class ThemeOffer(val theme: CalendarTheme, val assets: Map<String, ThemeAsset>, val listed: Boolean) {
    suspend fun acquire(report: (Float?) -> Unit): Map<String, ByteArray> = withContext(Dispatchers.IO) {
        val total = assets.values.sumOf { it.size }
        var done = 0
        val bytes = assets.mapValues { (_, asset) ->
            ensureActive()
            ThemeFeed.asset(BuildConfig.THEME_ORIGIN, asset.digest, asset.size) { count ->
                ensureActive()
                report((done + count).toFloat() / total)
            }.also { done += it.size }
        }
        report(null)
        bytes
    }
}

/** A listing describes a package. Only a verified, locally installed package can become a page. */
internal class RemoteThemes(val feed: ThemeFeed) {
    val offers = feed.items.mapValues { (_, item) ->
        val theme = ThemeManifest.decode(item.manifest.toString())
        require(theme.id.startsWith("remote.calendar."))
        ThemeCatalog.validateInstall(theme, emptyList())
        val slots = theme.fonts.map { "font." + it.id }.toMutableSet()
        if (theme.hasImageAsset) slots += "image"
        require(item.assets.keys().asSequence().toSet() == slots)
        val assets = slots.associateWith { key ->
            val data = item.assets.getJSONObject(key)
            ThemeFeed.only(data, "sha256", "size")
            val size = data.get("size") as Int
            require(size in 1..(if (key == "image") 8 * 1024 * 1024 else ThemeFonts.MAX_FILE_BYTES))
            val hash = data.get("sha256") as String
            require(hash.matches(Regex("[0-9a-f]{64}")))
            ThemeAsset(hash, size)
        }
        require(assets.filterKeys { it != "image" }.values.sumOf { it.size } <= ThemeFonts.MAX_PACKAGE_BYTES)
        ThemeOffer(theme, assets, item.listed)
    }

    fun validate(installed: List<InstalledTheme>) {
        installed.forEach { entry ->
            offers[entry.theme.id]?.let { offer ->
                require(offer.theme.renderer == entry.theme.renderer && offer.theme.version >= entry.theme.version)
                if (offer.theme.version == entry.theme.version) require(offer.theme == entry.theme)
            }
        }
    }

    companion object {
        const val PRODUCT = "calendarmods"
        fun decode(json: JSONObject) = RemoteThemes(ThemeFeed(PRODUCT, json.toString(), null))
    }
}
