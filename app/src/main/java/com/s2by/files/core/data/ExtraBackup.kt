package com.s2by.files.core.data

import android.content.Context
import android.util.Base64
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.File

/**
 * Settings that live outside the main settings store: the Home screen (cards, colours, order, glass, pictures), the icon styles, the
 * slider and switch styles, the language and the logging switch. They are saved into the same backup file and put back
 * on restore. Card pictures are embedded in the file so they come back too.
 */
object ExtraBackup {

    private val FILES = listOf("home_card", "controls", "strata_locale", "perf", "icons")

    /** Folders under the app files folder that hold pictures chosen in Appearance (wallpaper, folder picture, file type pictures). */
    private val IMAGE_DIRS = listOf("backgrounds", "folder-icons", "type-icons")

    /** The picture exactly as it is, as text for the backup. No size limit and no shrinking. Null only for a missing file. */
    private fun encodeImage(file: File): String? {
        if (!file.isFile) return null
        return runCatching { Base64.encodeToString(file.readBytes(), Base64.NO_WRAP) }.getOrNull()
    }

    private fun typed(type: String, value: JsonElement): JsonElement =
        JsonObject(mapOf("t" to JsonPrimitive(type), "v" to value))

    private fun paths(values: Map<String, Any>): List<String> {
        val out = ArrayList<String>()
        (values["bg_image"] as? String)?.let { out.add(it) }
        (values["folder_image"] as? String)?.let { out.add(it) }
        (values["type_icons"] as? String)?.split(';')?.forEach { e -> e.substringAfter('=', "").takeIf { it.isNotBlank() }?.let { out.add(it) } }
        return out
    }

    /** "dir/name" of a picture inside one of [IMAGE_DIRS], or null for any other path. */
    private fun dirKey(path: String): String? {
        val f = File(path)
        val dir = f.parentFile?.name ?: return null
        return if (dir in IMAGE_DIRS) "$dir/${f.name}" else null
    }

    /**
     * Puts the saved pictures from the Appearance folders back and returns where each one now lives, keyed by "dir/name".
     * Call this before the main settings are restored, then run the saved paths through [remap].
     */
    fun restoreDirImages(context: Context, extra: JsonObject?): Map<String, String> {
        val images = extra?.get("dirImages") as? JsonObject ?: return emptyMap()
        val moved = HashMap<String, String>()
        for ((key, value) in images) {
            val dir = key.substringBefore('/')
            val name = key.substringAfter('/')
            if (dir !in IMAGE_DIRS || name.isEmpty() || File(name).name != name) continue
            val data = (value as? JsonPrimitive)?.takeIf { it.isString }?.content ?: continue
            runCatching {
                val folder = File(context.filesDir, dir).apply { mkdirs() }
                val file = File(folder, name)
                file.writeBytes(Base64.decode(data, Base64.DEFAULT))
                moved[key] = file.path
            }
        }
        return moved
    }

    /** A saved picture path pointing at where the picture was put back on this device. Unknown paths stay as they were. */
    fun remap(path: String, moved: Map<String, String>): String {
        if (path.isBlank() || moved.isEmpty()) return path
        val key = dirKey(path) ?: return path
        return moved[key] ?: path
    }

    fun remapTypeIcons(text: String, moved: Map<String, String>): String =
        if (moved.isEmpty()) text else text.split(';').joinToString(";") { e ->
            val i = e.indexOf('=')
            if (i <= 0) e else e.substring(0, i + 1) + remap(e.substring(i + 1), moved)
        }

    private fun homePaths(context: Context): List<String> {
        val home = context.getSharedPreferences("home_card", Context.MODE_PRIVATE)
        val out = ArrayList<String>()
        home.getString("icon", "")?.let { out.add(it) }
        for (entry in home.getString("looks", "").orEmpty().split(";")) {
            val f = entry.split("|")
            if (f.size == 5) out.add(f[2])
        }
        return out.filter { it.isNotEmpty() }
    }

    /** The pictures a backup needs, as files for a zip: entry name -> file. "images/<name>" and "pictures/<dir>/<name>". */
    fun imageFiles(context: Context, values: Map<String, Any>): Map<String, File> {
        val out = LinkedHashMap<String, File>()
        for (path in homePaths(context)) File(path).takeIf { it.isFile }?.let { out["images/" + it.name] = it }
        for (path in paths(values)) {
            val key = dirKey(path) ?: continue
            File(path).takeIf { it.isFile }?.let { out["pictures/$key"] = it }
        }
        return out
    }

    /** With [embed] false the pictures are left out of the text (a zip carries them as files). */
    fun collect(context: Context, values: Map<String, Any> = emptyMap(), embed: Boolean = true): JsonObject {
        val prefs = LinkedHashMap<String, JsonElement>()
        for (name in FILES) {
            val all = context.getSharedPreferences(name, Context.MODE_PRIVATE).all
            if (all.isEmpty()) continue
            val entries = LinkedHashMap<String, JsonElement>()
            for ((key, value) in all) {
                val element: JsonElement = when (value) {
                    is Boolean -> typed("b", JsonPrimitive(value))
                    is Int -> typed("i", JsonPrimitive(value))
                    is Long -> typed("l", JsonPrimitive(value))
                    is Float -> typed("f", JsonPrimitive(value))
                    is String -> typed("s", JsonPrimitive(value))
                    is Set<*> -> typed("set", JsonArray(value.filterIsInstance<String>().map { JsonPrimitive(it) }))
                    else -> continue
                }
                entries[key] = element
            }
            prefs[name] = JsonObject(entries)
        }
        val images = LinkedHashMap<String, JsonElement>()
        val home = context.getSharedPreferences("home_card", Context.MODE_PRIVATE)
        val paths = ArrayList<String>()
        home.getString("icon", "")?.let { paths.add(it) }
        for (entry in home.getString("looks", "").orEmpty().split(";")) {
            val f = entry.split("|")
            if (f.size == 5) paths.add(f[2])
        }
        if (embed) for (path in paths) {
            if (path.isEmpty()) continue
            val file = File(path)
            encodeImage(file)?.let { images[file.name] = JsonPrimitive(it) }
        }
        val dirImages = LinkedHashMap<String, JsonElement>()
        if (embed) for (path in paths(values)) {
            val key = dirKey(path) ?: continue
            encodeImage(File(path))?.let { dirImages[key] = JsonPrimitive(it) }
        }
        return JsonObject(mapOf("prefs" to JsonObject(prefs), "images" to JsonObject(images), "dirImages" to JsonObject(dirImages)))
    }

    /** Puts the saved settings back. Returns how many were restored. */
    fun restore(context: Context, extra: JsonObject?): Int {
        val prefs = extra?.get("prefs") as? JsonObject ?: return 0
        val moved = HashMap<String, String>()
        val images = extra?.get("images") as? JsonObject
        if (images != null) {
            for ((name, value) in images) {
                val data = (value as? JsonPrimitive)?.takeIf { it.isString }?.content ?: continue
                if (name.isEmpty() || File(name).name != name) continue
                runCatching {
                    val file = File(context.filesDir, name)
                    file.writeBytes(Base64.decode(data, Base64.DEFAULT))
                    moved[name] = file.path
                }
            }
        }
        fun remap(path: String): String = moved[File(path).name] ?: ""
        var count = 0
        for (file in FILES) {
            val entries = prefs[file] as? JsonObject ?: continue
            val editor = context.getSharedPreferences(file, Context.MODE_PRIVATE).edit().clear()
            for ((key, element) in entries) {
                val o = element as? JsonObject ?: continue
                val type = (o["t"] as? JsonPrimitive)?.content ?: continue
                val v = o["v"] ?: continue
                try {
                    when (type) {
                        "b" -> editor.putBoolean(key, (v as JsonPrimitive).content.toBoolean())
                        "i" -> editor.putInt(key, (v as JsonPrimitive).content.toInt())
                        "l" -> editor.putLong(key, (v as JsonPrimitive).content.toLong())
                        "f" -> editor.putFloat(key, (v as JsonPrimitive).content.toFloat())
                        "s" -> {
                            val text = (v as JsonPrimitive).content
                            editor.putString(
                                key,
                                when {
                                    file == "home_card" && key == "icon" -> if (text.isEmpty()) "" else remap(text)
                                    file == "home_card" && key == "looks" -> text.split(";").joinToString(";") { e ->
                                        val f = e.split("|")
                                        if (f.size == 5 && f[2].isNotEmpty()) (f.take(2) + remap(f[2]) + f.drop(3)).joinToString("|") else e
                                    }
                                    else -> text
                                },
                            )
                        }
                        "set" -> editor.putStringSet(key, (v as JsonArray).map { (it as JsonPrimitive).content }.toSet())
                        else -> continue
                    }
                    count++
                } catch (_: Exception) {
                }
            }
            editor.commit()
        }
        return count
    }
}
