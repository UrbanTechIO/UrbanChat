/*
 * UrbanChat extras: what UrbanChat keeps on the phone, and a way to clear each part.
 */

package io.element.android.libraries.urbanextras.storage

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import java.io.File

/** One part of what UrbanChat stores: [bytes] used by [count] files. */
data class StorageCategory(val kind: Kind, val label: String, val bytes: Long, val count: Int) {
    enum class Kind { ReceivedPhotos, ReceivedVideos, SentPhotos, SentVideos, Files, Stickers, Cache }
}

object StorageUsage {
    private const val ROOT = "UrbanChat"

    private class GalleryPlace(val kind: StorageCategory.Kind, val label: String, val collection: Uri, val path: String)

    private val places = listOf(
        GalleryPlace(StorageCategory.Kind.ReceivedPhotos, "Received photos", MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "DCIM/$ROOT/UrbanImages/UrbanImages Received/"),
        GalleryPlace(StorageCategory.Kind.ReceivedVideos, "Received videos", MediaStore.Video.Media.EXTERNAL_CONTENT_URI, "DCIM/$ROOT/UrbanVideos/UrbanVideos Received/"),
        GalleryPlace(StorageCategory.Kind.SentPhotos, "Sent photos", MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "DCIM/$ROOT/UrbanImages/UrbanImages Sent/"),
        GalleryPlace(StorageCategory.Kind.SentVideos, "Sent videos", MediaStore.Video.Media.EXTERNAL_CONTENT_URI, "DCIM/$ROOT/UrbanVideos/UrbanVideos Sent/"),
        GalleryPlace(StorageCategory.Kind.Files, "Downloaded files", MediaStore.Downloads.EXTERNAL_CONTENT_URI, "Download/$ROOT/"),
    )

    /** Measures every part. Slow, so call it off the main thread. */
    fun scan(context: Context): List<StorageCategory> {
        val result = mutableListOf<StorageCategory>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            places.forEach { place ->
                var bytes = 0L
                var count = 0
                forEachEntry(context, place) { _, size -> bytes += size; count++ }
                result.add(StorageCategory(place.kind, place.label, bytes, count))
            }
        }
        val stickers = File(context.filesDir, "stickers")
        result.add(StorageCategory(StorageCategory.Kind.Stickers, "Stickers", sizeOf(stickers), stickers.listFiles()?.size ?: 0))
        result.add(StorageCategory(StorageCategory.Kind.Cache, "App cache (previews, temporary downloads)", sizeOf(context.cacheDir), 0))
        return result
    }

    /** Deletes what [kind] holds. Returns how many files could not be removed (files from an earlier install need the owner). */
    fun clear(context: Context, kind: StorageCategory.Kind): Int {
        var failed = 0
        when (kind) {
            StorageCategory.Kind.Cache -> context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
            StorageCategory.Kind.Stickers -> Unit // The sticker tray is the person's own collection: remove stickers there.
            else -> {
                val place = places.first { it.kind == kind }
                val uris = mutableListOf<Uri>()
                forEachEntry(context, place) { uri, _ -> uris.add(uri) }
                uris.forEach { uri ->
                    val deleted = runCatching { context.contentResolver.delete(uri, null, null) }.getOrDefault(0)
                    if (deleted == 0) failed++
                }
            }
        }
        return failed
    }

    private fun forEachEntry(context: Context, place: GalleryPlace, action: (Uri, Long) -> Unit) {
        val projection = arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.SIZE)
        // RELATIVE_PATH ends with a slash; the match also takes the folders below it.
        val selection = "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
        runCatching {
            context.contentResolver.query(place.collection, projection, selection, arrayOf(place.path + "%"), null)?.use { cursor ->
                val idColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                while (cursor.moveToNext()) {
                    action(ContentUris.withAppendedId(place.collection, cursor.getLong(idColumn)), cursor.getLong(sizeColumn))
                }
            }
        }
    }

    private fun sizeOf(file: File): Long =
        if (file.isFile) file.length() else file.listFiles()?.sumOf { sizeOf(it) } ?: 0L
}
