package com.s2by.files.ui.home

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import java.io.File

/** Used space split into the groups the dashboard ring shows. */
class StorageSplit(val images: Long, val video: Long, val audio: Long, val docs: Long, val apps: Long)

class HomeFile(val path: String, val name: String, val size: Long, val modified: Long, val mime: String)

object HomeData {

    /** The last result, so the home screen can draw straight away when it is shown again. */
    @Volatile var last: StorageSplit? = null

    private val FILES = MediaStore.Files.getContentUri("external")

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
