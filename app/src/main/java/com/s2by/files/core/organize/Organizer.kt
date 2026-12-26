package com.s2by.files.core.organize

import android.content.Context
import com.s2by.files.core.fs.Conflict
import com.s2by.files.core.fs.FsUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.File
import java.util.UUID
import kotlin.coroutines.coroutineContext

/** Files whose extension is in [extensions] (typed as the user wrote them) go to [destination]. */
data class OrganizeRule(val name: String = "", val extensions: String = "", val destination: String = "")

/** One folder to keep tidy, and where each kind of file in it should go. */
data class FolderOrganizer(
    val id: String = UUID.randomUUID().toString(),
    val source: String = "",
    val rules: List<OrganizeRule> = emptyList(),
    val subfolders: Boolean = false,
    val conflict: Conflict = Conflict.KEEP_BOTH,
)

data class PlannedMove(val path: String, val name: String, val destDir: String, val rule: String)

object Organizer {

    /** A file touched this recently may still be downloading, so it is left alone. */
    private const val QUIET_MS = 60_000L
    private val PARTIAL = setOf("crdownload", "part", "tmp", "temp", "download", "partial", "opdownload", "aria2")

    val DEFAULT_RULES = listOf(
        OrganizeRule("Images", "jpg jpeg png gif webp bmp heic heif svg dng raw", "Images"),
        OrganizeRule("Videos", "mp4 mkv webm avi mov 3gp flv m4v", "Videos"),
        OrganizeRule("Audio", "mp3 m4a aac wav flac ogg opus wma", "Audio"),
        OrganizeRule("Documents", "pdf doc docx xls xlsx ppt pptx txt odt rtf csv epub", "Documents"),
        OrganizeRule("Archives", "zip rar 7z tar gz bz2 xz", "Archives"),
        OrganizeRule("APKs", "apk apks xapk apkm", "APKs"),
    )

    fun parseExtensions(text: String): Set<String> =
        text.split(Regex("[,;\\s]+")).map { it.trim().trimStart('.', '*').lowercase() }.filter { it.isNotEmpty() }.toSet()

    /** A destination starting with "/" is used as it is, anything else is a folder name inside the organised folder. */
    fun destinationOf(o: FolderOrganizer, rule: OrganizeRule): String? {
        val d = rule.destination.trim()
        if (d.isEmpty()) return null
        return if (d.startsWith("/")) d.trimEnd('/').ifEmpty { "/" } else File(o.source, d).path
    }

    suspend fun plan(o: FolderOrganizer): List<PlannedMove> = withContext(Dispatchers.IO) {
        val rules = o.rules.mapNotNull { r ->
            val dest = destinationOf(o, r) ?: return@mapNotNull null
            val ext = parseExtensions(r.extensions)
            if (ext.isEmpty()) null else Triple(ext, dest, r.name.ifBlank { File(dest).name })
        }
        val destinations = rules.map { it.second }
        val now = System.currentTimeMillis()
        val out = ArrayList<PlannedMove>()
        val pending = ArrayDeque<File>()
        pending.add(File(o.source))
        while (pending.isNotEmpty()) {
            coroutineContext.ensureActive()
            val dir = pending.removeLast()
            for (k in dir.listFiles().orEmpty()) {
                if (k.name.startsWith('.') || FsUtil.isSymlink(k)) continue
                if (k.isDirectory) {
                    if (o.subfolders && destinations.none { k.path == it || k.path.startsWith("$it/") }) pending.add(k)
                    continue
                }
                val ext = k.extension.lowercase()
                if (ext in PARTIAL || now - k.lastModified() < QUIET_MS) continue
                val rule = rules.firstOrNull { ext in it.first } ?: continue
                if (k.parent == rule.second) continue
                out.add(PlannedMove(k.path, k.name, rule.second, rule.third))
            }
        }
        out
    }
}

object OrganizerStore {
    private fun file(context: Context) = File(context.filesDir, "organizers.json")

    fun load(context: Context): List<FolderOrganizer> = try {
        val f = file(context)
        if (!f.isFile) {
            emptyList()
        } else {
            Json.parseToJsonElement(f.readText()).jsonArray.map { e ->
                val o = e.jsonObject
                FolderOrganizer(
                    id = o["id"]?.jsonPrimitive?.contentOrNull ?: UUID.randomUUID().toString(),
                    source = o["source"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    subfolders = o["subfolders"]?.jsonPrimitive?.booleanOrNull ?: false,
                    conflict = runCatching { Conflict.valueOf(o["conflict"]?.jsonPrimitive?.contentOrNull.orEmpty()) }.getOrDefault(Conflict.KEEP_BOTH),
                    rules = o["rules"]?.jsonArray?.map { r ->
                        val ro = r.jsonObject
                        OrganizeRule(
                            name = ro["name"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                            extensions = ro["extensions"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                            destination = ro["destination"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        )
                    }.orEmpty(),
                )
            }
        }
    } catch (e: Exception) {
        emptyList()
    }

    fun save(context: Context, list: List<FolderOrganizer>) {
        val json = buildJsonArray {
            list.forEach { o ->
                add(
                    buildJsonObject {
                        put("id", o.id)
                        put("source", o.source)
                        put("subfolders", o.subfolders)
                        put("conflict", o.conflict.name)
                        put(
                            "rules",
                            buildJsonArray {
                                o.rules.forEach { r ->
                                    add(
                                        buildJsonObject {
                                            put("name", r.name)
                                            put("extensions", r.extensions)
                                            put("destination", r.destination)
                                        },
                                    )
                                }
                            },
                        )
                    },
                )
            }
        }
        try {
            file(context).writeText(json.toString())
        } catch (e: Exception) {
            // Best effort: the list stays in memory for this session.
        }
    }
}
