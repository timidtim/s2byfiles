package com.s2by.files.ui.home

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import java.io.File

/** Used space split into the groups the dashboard ring shows. */
class StorageSplit(val images: Long, val video: Long, val audio: Long, val docs: Long, val apps: Long)

class HomeFile(val path: String, val name: String, val size: Long, val modified: Long, val mime: String)

/** The groups on the Home categories card. [folder] is where that kind of file usually lives. */
enum class HomeKind(val label: String, val folder: String?) {
    IMAGES("Images", "Pictures"),
    VIDEOS("Videos", "Movies"),
    MUSIC("Music", "Music"),
    DOCS("Documents", "Documents"),
    APKS("APKs", "Download"),
    RECENT("Recent files", null),
}

object HomeData {

    /** Short names for the media index columns (a Java interface cannot be used as a value). */
    private object Col {
        const val DATA = MediaStore.Files.FileColumns.DATA
        const val SIZE = MediaStore.Files.FileColumns.SIZE
        const val DATE_MODIFIED = MediaStore.Files.FileColumns.DATE_MODIFIED
        const val MIME_TYPE = MediaStore.Files.FileColumns.MIME_TYPE
        const val MEDIA_TYPE = MediaStore.Files.FileColumns.MEDIA_TYPE
        const val MEDIA_TYPE_NONE = MediaStore.Files.FileColumns.MEDIA_TYPE_NONE
        const val MEDIA_TYPE_IMAGE = MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE
        const val MEDIA_TYPE_AUDIO = MediaStore.Files.FileColumns.MEDIA_TYPE_AUDIO
        const val MEDIA_TYPE_VIDEO = MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
    }

    /** The last result, so the home screen can draw straight away when it is shown again. */
    @Volatile var last: StorageSplit? = null

    private val FILES = MediaStore.Files.getContentUri("external")

    private val DOC_EXT = listOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "odt", "ods", "odp", "csv", "rtf", "epub", "md")

    private val DOC_MIMES = listOf("pdf", "msword", "officedocument", "ms-excel", "ms-powerpoint", "opendocument", "rtf", "epub")

    /** One pass over the media index; cheap enough to run once when the home screen opens. */
    fun split(context: Context): StorageSplit = runCatching {
        var img = 0L; var vid = 0L; var aud = 0L; var doc = 0L; var app = 0L
        val proj = arrayOf(MediaStore.Files.FileColumns.MEDIA_TYPE, MediaStore.Files.FileColumns.SIZE, MediaStore.Files.FileColumns.MIME_TYPE)
        context.contentResolver.query(FILES, proj, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val size = c.getLong(1)
                when (c.getInt(0)) {
                    MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE -> img += size
                    MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO -> vid += size
                    MediaStore.Files.FileColumns.MEDIA_TYPE_AUDIO -> aud += size
                    else -> {
                        val mime = c.getString(2).orEmpty()
                        when {
                            mime == "application/vnd.android.package-archive" -> app += size
                            mime.startsWith("text/") || DOC_MIMES.any { it in mime } -> doc += size
                        }
                    }
                }
            }
        }
        StorageSplit(img, vid, aud, doc, app).also { last = it }
    }.getOrDefault(StorageSplit(0, 0, 0, 0, 0))

    /** Every file of one kind on the device, newest first. Reads the media index, so it is quick even for thousands of files. */
    fun category(context: Context, kind: HomeKind): List<ScanFile> = runCatching {
        val c = Col
        val noise = "${c.SIZE} > 0 AND ${c.DATA} NOT LIKE '%/.%' AND ${c.DATA} NOT LIKE '%/Android/data/%' AND ${c.DATA} NOT LIKE '%/Android/obb/%'"
        val kindWhere = when (kind) {
            HomeKind.IMAGES -> "${c.MEDIA_TYPE} = ${c.MEDIA_TYPE_IMAGE}"
            HomeKind.VIDEOS -> "${c.MEDIA_TYPE} = ${c.MEDIA_TYPE_VIDEO}"
            HomeKind.MUSIC -> "${c.MEDIA_TYPE} = ${c.MEDIA_TYPE_AUDIO}"
            HomeKind.APKS -> "(${c.MIME_TYPE} = 'application/vnd.android.package-archive' OR ${c.DATA} LIKE '%.apk')"
            // Android 13 files documents under their own media type, so do not require "none"; go by mime and extension.
            HomeKind.DOCS -> "(${c.MEDIA_TYPE} NOT IN (${c.MEDIA_TYPE_IMAGE}, ${c.MEDIA_TYPE_AUDIO}, ${c.MEDIA_TYPE_VIDEO}) AND (${c.MIME_TYPE} LIKE 'text/%' OR " +
                DOC_MIMES.joinToString(" OR ") { "${c.MIME_TYPE} LIKE '%$it%'" } + " OR " +
                DOC_EXT.joinToString(" OR ") { "${c.DATA} LIKE '%.$it'" } + "))"
            HomeKind.RECENT -> "${c.MIME_TYPE} IS NOT NULL"
        }
        val limit = if (kind == HomeKind.RECENT) 500 else Int.MAX_VALUE
        val proj = arrayOf(c.DATA, c.SIZE, c.DATE_MODIFIED)
        val out = ArrayList<ScanFile>()
        context.contentResolver.query(FILES, proj, "$kindWhere AND $noise", null, "${c.DATE_MODIFIED} DESC")?.use {
            while (it.moveToNext() && out.size < limit) {
                val path = it.getString(0) ?: continue
                if (!File(path).isFile) continue
                out += ScanFile(path, it.getLong(1), it.getLong(2) * 1000L)
            }
        }
        out
    }.getOrDefault(emptyList())

    fun recent(context: Context, count: Int): List<HomeFile> = query(context, MediaStore.Files.FileColumns.DATE_MODIFIED, count)

    fun largest(context: Context, count: Int): List<HomeFile> = query(context, MediaStore.Files.FileColumns.SIZE, count)

    private fun query(context: Context, orderBy: String, count: Int): List<HomeFile> = runCatching {
        val proj = arrayOf(MediaStore.Files.FileColumns.DATA, MediaStore.Files.FileColumns.DISPLAY_NAME, MediaStore.Files.FileColumns.SIZE, MediaStore.Files.FileColumns.DATE_MODIFIED, MediaStore.Files.FileColumns.MIME_TYPE)
        // Folders have no size; hidden files and app data are noise on a dashboard.
        val selection = "${MediaStore.Files.FileColumns.SIZE} > 0 AND ${MediaStore.Files.FileColumns.DATA} NOT LIKE '%/.%' AND ${MediaStore.Files.FileColumns.DATA} NOT LIKE '%/Android/data/%' AND ${MediaStore.Files.FileColumns.DATA} NOT LIKE '%/Android/obb/%'"
        val out = ArrayList<HomeFile>()
        val cursor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val args = Bundle().apply {
                putString(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION, selection)
                putStringArray(android.content.ContentResolver.QUERY_ARG_SORT_COLUMNS, arrayOf(orderBy))
                putInt(android.content.ContentResolver.QUERY_ARG_SORT_DIRECTION, android.content.ContentResolver.QUERY_SORT_DIRECTION_DESCENDING)
                putInt(android.content.ContentResolver.QUERY_ARG_LIMIT, count * 3)
            }
            context.contentResolver.query(FILES, proj, args, null)
        } else {
            context.contentResolver.query(FILES, proj, selection, null, "$orderBy DESC LIMIT ${count * 3}")
        }
        cursor?.use {
            while (it.moveToNext() && out.size < count) {
                val path = it.getString(0) ?: continue
                if (!File(path).isFile) continue
                out += HomeFile(path, it.getString(1) ?: File(path).name, it.getLong(2), it.getLong(3) * 1000L, it.getString(4).orEmpty())
            }
        }
        out
    }.getOrDefault(emptyList())
}
