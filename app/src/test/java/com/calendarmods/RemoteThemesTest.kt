package com.calendarmods

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class RemoteThemesTest {
    private val theme = CalendarTheme.TEDDY.copy(id = "remote.calendar.test", schemaVersion = 3,
        defaultInteractive = true, defaultPageAnimation = false, defaultFill = "fit")

    private fun offer(value: CalendarTheme, assets: JSONObject = JSONObject()): RemoteThemes {
        val entry = JSONObject().put("listed", true).put("assets", assets)
            .put("manifest", JSONObject(ThemeManifest.encode(value)))
        return RemoteThemes.decode(JSONObject().put("schemaVersion", 1).put("product", "calendarmods")
            .put("revision", 1).put("items", JSONArray().put(entry)))
    }

    @Test fun backendSnapshotMatchesProRenderers() {
        val json = javaClass.getResourceAsStream("/calendarmods-catalog.json")!!.bufferedReader().use { it.readText() }
        val catalog = RemoteThemes.decode(JSONObject(json))
        assertEquals(2, catalog.offers.size)
        assertFalse(catalog.offers.getValue("remote.calendar.cinnabar").theme.defaultFestive)
        assertEquals("fit", catalog.offers.getValue("remote.calendar.lagoon").theme.defaultFill)
    }

    @Test fun strictRoundTripAndRendererDefaults() {
        assertEquals(theme, ThemeManifest.decode(ThemeManifest.encode(theme)))
        assertTrue(theme.defaultStyle().interactive)
        assertFalse(theme.defaultStyle().pageAnimation)
        val invalid = JSONObject(ThemeManifest.encode(theme))
        invalid.getJSONObject("defaults").put("festive", true)
        assertThrows(Exception::class.java) { ThemeManifest.decode(invalid.toString()) }
        assertThrows(Exception::class.java) { offer(CalendarTheme.PHOTO) }
        assertThrows(Exception::class.java) { offer(theme.copy(id = "org.example.import")) }
    }

    @Test fun assetsMatchManifestAndBudget() {
        val value = theme.copy(hasImageAsset = true)
        val image = JSONObject().put("size", 112).put("sha256", "a".repeat(64))
        val assets = JSONObject().put("image", image)
        assertTrue(offer(value, assets).offers.containsKey(value.id))
        assertThrows(Exception::class.java) { offer(value) }
        assertThrows(Exception::class.java) { offer(theme, assets) }
        image.put("size", 8388609)
        assertThrows(Exception::class.java) { offer(value, assets) }
        image.put("size", 12).put("sha256", "../image")
        assertThrows(Exception::class.java) { offer(value, assets) }
    }

    @Test fun previewUsesOnlyTheOfferedImageAndLeavesTheInstalledCardAlone() {
        val current = theme.copy(hasImageAsset = true)
        val latest = current.copy(version = current.version + 1)
        val assets = JSONObject().put("image", JSONObject().put("size", 900).put("sha256", "a".repeat(64)))
        val available = ThemeInventory(remote = offer(latest, assets), downloadsEnabled = true)
        val image = ThemeAsset("a".repeat(64), 900)
        assertEquals(image, available.previewImage(latest))
        val installed = available.copy(installed = listOf(InstalledTheme(current)),
            library = available.library.add(current.id, 1L).copy(favorites = setOf(current.id)))
        assertEquals(latest, installed.favorites.single())
        assertEquals(image, installed.previewImage(latest))
        assertNull(installed.previewImage(current))
        assertNull(installed.copy(installed = listOf(InstalledTheme(latest))).previewImage(latest))
    }

    @Test fun offlineBuildKeepsInstalledArtworkWithoutOfferingRemoteDownloads() {
        val current = theme.copy(hasImageAsset = true)
        val latest = current.copy(version = current.version + 1)
        val image = JSONObject().put("size", 123).put("sha256", "b".repeat(64))
        val cached = offer(latest, JSONObject().put("image", image))
        val offline = ThemeInventory(remote = cached, downloadsEnabled = false)
        assertFalse(latest in offline.recommended)
        assertNull(offline.previewImage(latest))
        val installed = offline.copy(installed = listOf(InstalledTheme(current)),
            library = offline.library.add(current.id, 7L).favorite(current.id))
        assertFalse(installed.hasUpdate(current.id))
        assertEquals(current, installed.themes.last())
        assertEquals(current, installed.favorites.single())
        assertTrue(installed.copy(downloadsEnabled = true).hasUpdate(current.id))
    }

    @Test fun listingIsNotAnInstallAndDoesNotReplaceTheActiveVersion() {
        val latest = theme.copy(version = 2)
        val online = offer(latest)
        val inventory = ThemeInventory(remote = online)
        assertTrue(latest in inventory.recommended)
        assertFalse(latest in inventory.themes)
        val installed = inventory.copy(installed = listOf(InstalledTheme(theme)), library = inventory.library.add(theme.id, 42L))
        assertTrue(installed.hasUpdate(theme.id))
        assertEquals(theme, installed.themes.last())
        assertThrows(Exception::class.java) { offer(theme).validate(listOf(InstalledTheme(latest))) }
    }
}
