package com.calendarmods

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.util.AtomicFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.mods.themes.ThemeFeed
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.ByteBuffer
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

internal data class InstalledTheme(val theme: CalendarTheme, val imageFile: String? = null,
    val fontFiles: Map<String, String> = emptyMap(),
    val fontFamilies: Map<String, androidx.compose.ui.text.font.FontFamily> = emptyMap())
internal data class ThemeInventory(
    val installed: List<InstalledTheme> = emptyList(),
    val loadErrors: List<String> = emptyList(),
    val library: ThemeLibrary = ThemeLibrary(),
    val remote: RemoteThemes? = null,
    val downloadsEnabled: Boolean = BuildConfig.THEME_ORIGIN.isNotEmpty(),
) {
    // Keep the snapshot for revision checks, but never offer unavailable files in a local build.
    val offers = remote?.offers.orEmpty().filterValues { offer ->
        val needsDesign = !remote?.feed?.items?.get(offer.theme.id)?.details?.optString("design").isNullOrEmpty()
        offer.listed && (downloadsEnabled || (offer.assets.isEmpty() && !needsDesign))
    }
    val local = (CalendarTheme.entries + installed.map { it.theme }).associateBy { it.id }
    val catalog: List<CalendarTheme> = local.values + offers.values.map { it.theme }.filter { it.id !in local }
    val recommended = CalendarTheme.entries + offers.values.map { it.theme }
    fun hasUpdate(id: String) = (offers[id]?.theme?.version ?: 0) > (local[id]?.version ?: Int.MAX_VALUE)
    val byId = catalog.associateBy { it.id }
    // The installed tab keeps the selected version until the user explicitly applies an offer.
    val favorites = catalog.filter { it.id in library.favorites }.map { offers[it.id]?.theme ?: it }
    fun previewImage(theme: CalendarTheme): ThemeAsset? = offers[theme.id]
        ?.takeIf { it.theme == theme && local[theme.id]?.version != theme.version }
        ?.assets?.get("image")
    val themes: List<CalendarTheme> = library.order.mapNotNull(local::get)
}

/** Single-process durable catalog. Future download/import clients call install after acquisition.
 * Publication changes the observable inventory only after the atomic index is committed.
 */
internal class ThemeRepository private constructor(context: Context) {
    private val app = context.applicationContext as android.app.Application
    private val directory = File(context.filesDir, "themes-v1").apply { mkdirs() }
    private val index = AtomicFile(File(directory, "index.json"))
    private val mutex = Mutex()
    private val styleStore = ThemeStyleStore(context.applicationContext)
    private val mutableInventory = MutableStateFlow(readInventory())
    val inventory = mutableInventory.asStateFlow()

    fun imagePath(theme: CalendarTheme): String? = inventory.value.installed
        .firstOrNull { it.theme.id == theme.id }?.imageFile?.let { File(directory, it).absolutePath }

    private val refreshMutex = Mutex()

    suspend fun refresh(): Boolean = withContext(Dispatchers.IO) {
        if (BuildConfig.THEME_ORIGIN.isEmpty()) return@withContext false
        refreshMutex.withLock {
            val previous = inventory.value.remote?.feed
            val next = ThemeFeed.fetch(BuildConfig.THEME_ORIGIN, RemoteThemes.PRODUCT, previous)
            if (previous?.schema == next.schema && previous.revision == next.revision) return@withLock false
            publish(RemoteThemes(next))
            true
        }
    }

    internal suspend fun publish(remote: RemoteThemes) = modify { current ->
        remote.validate(current.installed)
        current.copy(remote = remote)
    }

    suspend fun applyOffer(id: String, report: (Float?) -> Unit) {
        val snapshot = inventory.value
        val offer = snapshot.offers[id]
        if (offer == null || (id in snapshot.local && (id !in snapshot.library.order || !snapshot.hasUpdate(id)))) {
            add(id)
            return
        }
        val assets = offer.acquire(report)
        val entry = snapshot.remote?.feed?.items?.get(id) ?: error("缺少主题版本")
        withContext(Dispatchers.IO) {
            org.mods.themes.StudioFiles.prepare(app, BuildConfig.THEME_ORIGIN, entry, "pro", assets)
        }
        installPackage(ThemeManifest.encode(offer.theme), assets["image"],
            offer.theme.fonts.associate { it.id to assets.getValue("font." + it.id) }, offer)
    }

    suspend fun install(manifest: String, image: ByteArray? = null,
        fonts: Map<String, ByteArray> = emptyMap()): CalendarTheme = installPackage(manifest, image, fonts, null)

    private suspend fun installPackage(manifest: String, image: ByteArray?, fonts: Map<String, ByteArray>,
        offer: ThemeOffer?): CalendarTheme = withContext(Dispatchers.IO) {
        mutex.withLock {
            check(inventory.value.loadErrors.isEmpty()) { "Resolve theme index errors before modifying the library" }
            val theme = ThemeManifest.decode(manifest)
            if (offer != null) require(inventory.value.offers[theme.id] == offer) { "主题已变更，请重试" }
            else require(!theme.id.startsWith("remote.calendar.")) { "Reserved store namespace" }
            val previous = inventory.value.installed
            ThemeCatalog.validateInstall(theme, previous.map { it.theme })
            require(theme.hasImageAsset == (image != null)) { "Image asset does not match manifest" }
            require(previous.any { it.theme.id == theme.id } || previous.size < 200) { "Theme limit reached" }
            require(fonts.keys == theme.fonts.map { it.id }.toSet()) { "Font assets do not match manifest" }
            require(fonts.values.all { it.size in 1..ThemeFonts.MAX_FILE_BYTES } &&
                fonts.values.sumOf { it.size.toLong() } <= ThemeFonts.MAX_PACKAGE_BYTES) { "Font assets are too large" }
            val imageFile = image?.let { importAsset(it) }
            val fontFiles = mutableMapOf<String, String>()
            try {
                val families = fonts.mapValues { (id, bytes) ->
                    val file = File(directory, "${UUID.randomUUID()}.font")
                    fontFiles[id] = file.name
                    file.writeBytes(bytes)
                    ThemeFonts.load(file)
                }
                val entry = InstalledTheme(theme, imageFile, fontFiles.toMap(), families)
                val updated = if (previous.any { it.theme.id == theme.id }) {
                    previous.map { if (it.theme.id == theme.id) entry else it }
                } else previous + entry
                val library = inventory.value.library.add(theme.id, System.currentTimeMillis())
                val next = inventory.value.copy(installed = updated, library = library)
                persist(next)
                mutableInventory.value = next
            } catch (failure: Exception) {
                imageFile?.let { File(directory, it).delete() }
                fontFiles.values.forEach { File(directory, it).delete() }
                throw failure
            }
            // Old immutable assets may still be rendered during an update. Prune on next startup.
            theme
        }
    }

    suspend fun add(id: String) = modify { current ->
        require(id in current.local) { "请先下载主题" }
        current.copy(library = current.library.add(id, System.currentTimeMillis()))
    }

    suspend fun uninstall(id: String) = modify { current ->
        current.copy(library = current.library.remove(id))
    }

    suspend fun toggleFavorite(id: String) = modify { current ->
        require(current.catalog.any { it.id == id })
        current.copy(library = current.library.favorite(id))
    }

    suspend fun setFavorites(values: Map<String, Boolean>) = modify { current ->
        require(values.all { (id, favorite) -> !favorite || id in current.byId }) { "主题不存在" }
        current.copy(library = current.library.setFavorites(values))
    }

    suspend fun reorder(ids: List<String>) = modify { current ->
        current.copy(library = current.library.reorder(ids))
    }

    private suspend fun modify(update: (ThemeInventory) -> ThemeInventory) = withContext(Dispatchers.IO) {
        mutex.withLock {
            check(inventory.value.loadErrors.isEmpty()) { "主题记录无法读取，暂时不能修改" }
            val next = update(inventory.value)
            if (next != inventory.value) {
                persist(next)
                // Tombstones survive a crash between the atomic membership write and preference cleanup.
                if (next.library.resetStyles != inventory.value.library.resetStyles) resetRemovedStyles(next)
                mutableInventory.value = next
            }
        }
    }

    private fun resetRemovedStyles(state: ThemeInventory) {
        val styles = styleStore
        state.catalog.filter { it.id in state.library.resetStyles }.forEach { theme ->
            val old = styles.read(theme)
            styles.reset(theme)
            styles.discard(old.imagePath)
        }
    }

    private fun importAsset(bytes: ByteArray): String {
        require(bytes.size in 1..8 * 1024 * 1024) { "Image must be at most 8 MiB" }
        val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(bytes))) { decoder, info, _ ->
            require(info.size.width.toLong() * info.size.height <= 64_000_000) { "Image dimensions are too large" }
            val factor = (2048f / max(info.size.width, info.size.height)).coerceAtMost(1f)
            decoder.setTargetSize((info.size.width * factor).roundToInt().coerceAtLeast(1),
                (info.size.height * factor).roundToInt().coerceAtLeast(1))
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        val file = File(directory, "${UUID.randomUUID()}.png")
        try {
            file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            return file.name
        } catch (failure: Exception) {
            file.delete(); throw failure
        } finally { bitmap.recycle() }
    }

    private fun persist(state: ThemeInventory) {
        val packages = JSONArray().apply {
            state.installed.forEach { entry -> put(JSONObject().apply {
                put("manifest", JSONObject(ThemeManifest.encode(entry.theme)))
                entry.imageFile?.let { put("imageFile", it) }
                if (entry.fontFiles.isNotEmpty()) put("fontFiles", JSONObject(entry.fontFiles))
            }) }
        }
        val json = JSONObject().apply {
            put("schemaVersion", 2)
            put("packages", packages)
            state.remote?.let { put("store", JSONObject(it.feed.json)) }
            put("order", JSONArray(state.library.order))
            put("addedAt", JSONObject(state.library.addedAt))
            put("favorites", JSONArray(state.library.favorites.toList()))
            put("resetStyles", JSONArray(state.library.resetStyles.toList()))
        }.toString().toByteArray(Charsets.UTF_8)
        require(json.size <= 8 * 1024 * 1024) { "Theme index is too large" }
        val output = index.startWrite()
        try { output.write(json); index.finishWrite(output) }
        catch (failure: Exception) { index.failWrite(output); throw failure }
    }

    private fun readInventory(): ThemeInventory {
        val entries = mutableListOf<InstalledTheme>()
        val errors = mutableListOf<String>()
        var library: ThemeLibrary? = null
        var stored: JSONObject? = null
        try {
            val bytes = index.openRead().use {
                require(it.channel.size() <= 8 * 1024 * 1024) { "Theme index is too large" }
                it.readBytes()
            }
            require(bytes.size <= 8 * 1024 * 1024)
            val text = bytes.toString(Charsets.UTF_8)
            stored = if (text.trimStart().startsWith("{")) JSONObject(text) else null
            stored?.let { require(it.getInt("schemaVersion") == 2) { "Unsupported library version" } }
            val json = stored?.getJSONArray("packages") ?: JSONArray(text)
            require(json.length() <= 200)
            for (position in 0 until json.length()) {
                try {
                    val record = json.getJSONObject(position)
                    val theme = ThemeManifest.decode(record.getJSONObject("manifest").toString())
                    require(entries.none { it.theme.id == theme.id }) { "Duplicate theme ID" }
                    ThemeCatalog.validateInstall(theme, emptyList())
                    val image = if (record.has("imageFile")) record.getString("imageFile") else null
                    require(theme.hasImageAsset == (image != null))
                    if (image != null) {
                        require(image.matches(Regex("[a-f0-9-]{36}\\.png")))
                        require(File(directory, image).isFile) { "Missing theme image" }
                    }
                    val fontRecord = if (record.has("fontFiles")) record.getJSONObject("fontFiles") else JSONObject()
                    require(fontRecord.keys().asSequence().toSet() == theme.fonts.map { it.id }.toSet()) {
                        "Missing or unexpected theme fonts"
                    }
                    val fonts = theme.fonts.associate { font ->
                        val name = fontRecord.get(font.id) as? String ?: error("Invalid font file")
                        require(name.matches(Regex("[a-f0-9-]{36}\\.font"))) { "Invalid font path" }
                        font.id to name
                    }
                    require(fonts.values.sumOf { File(directory, it).length() } <= ThemeFonts.MAX_PACKAGE_BYTES)
                    entries += InstalledTheme(theme, image, fonts, fonts.mapValues { ThemeFonts.load(File(directory, it.value)) })
                } catch (failure: Exception) { errors += "Theme ${position + 1}: ${failure.message}" }
            }
        } catch (_: java.io.FileNotFoundException) {
            // First launch has no installed themes.
        } catch (failure: Exception) { errors += "Theme index: ${failure.message}" }
        if (errors.isEmpty()) {
            try {
                val catalogIds = (CalendarTheme.entries + entries.map { it.theme }).map { it.id }.toSet()
                library = stored?.let { root ->
                    fun ids(key: String): List<String> = root.getJSONArray(key).let { array ->
                        (0 until array.length()).map { array.getString(it) }.also { values ->
                            require(values.distinct().size == values.size && values.all {
                                it in catalogIds || (key == "favorites" && it.startsWith("remote.calendar."))
                            })
                        }
                    }
                    val order = ids("order")
                    val times = root.getJSONObject("addedAt")
                    ThemeLibrary(order, order.associateWith { times.getLong(it) }, ids("favorites").toSet(), ids("resetStyles").toSet())
                } ?: ThemeLibrary(order = catalogIds.toList())
            } catch (failure: Exception) { errors += "Theme library: ${failure.message}" }
        }
        val remote = stored?.optJSONObject("store")?.let { snapshot ->
            // A disposable listing must never block access to unrelated installed packages.
            runCatching { RemoteThemes.decode(snapshot).also { it.validate(entries) } }.getOrNull()
        }
        val state = ThemeInventory(entries, errors, library ?: ThemeLibrary(), remote)
        if (errors.isEmpty()) {
            if (stored == null) try { persist(state) }
            catch (failure: Exception) { return state.copy(loadErrors = listOf("Theme migration: ${failure.message}")) }
            resetRemovedStyles(state)
            val used = entries.flatMap { listOfNotNull(it.imageFile) + it.fontFiles.values }.toSet()
            directory.listFiles()?.filter { it.extension in listOf("png", "font") && it.name !in used }?.forEach { it.delete() }
        }
        return state
    }

    companion object {
        @Volatile private var instance: ThemeRepository? = null
        fun get(context: Context): ThemeRepository = instance ?: synchronized(this) {
            instance ?: ThemeRepository(context.applicationContext).also { instance = it }
        }
        /** Test persistence using a fresh reader; production shares one observable catalog. */
        internal fun reopen(context: Context): ThemeRepository = ThemeRepository(context.applicationContext)
    }
}
