package com.example.data.media

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.model.MediaKind
import java.io.File
import java.io.OutputStream

data class PendingMediaTarget(
    val uri: Uri,
    val displayName: String,
    val mimeType: String
)

class MediaStoreWriter(private val context: Context) {

    fun createTarget(
        displayName: String,
        kind: MediaKind
    ): PendingMediaTarget? {
        val resolver = context.contentResolver
        val (collection, mimeType, relativeDir) = when (kind) {
            MediaKind.VIDEO -> Triple(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                },
                "video/mp4",
                "${Environment.DIRECTORY_MOVIES}/ReelVault"
            )
            MediaKind.IMAGE, MediaKind.THUMBNAIL -> Triple(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                },
                if (displayName.lowercase().endsWith(".png")) "image/png" else "image/jpeg",
                "${Environment.DIRECTORY_PICTURES}/ReelVault"
            )
            MediaKind.AUDIO -> Triple(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                },
                "audio/mp4",
                "${Environment.DIRECTORY_MUSIC}/ReelVault"
            )
        }

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativeDir)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            } else {
                val baseDir = when (kind) {
                    MediaKind.VIDEO -> context.getExternalFilesDir(Environment.DIRECTORY_MOVIES)
                    MediaKind.AUDIO -> context.getExternalFilesDir(Environment.DIRECTORY_MUSIC)
                    else -> context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
                } ?: context.filesDir
                val targetDir = File(baseDir, "ReelVault").apply { mkdirs() }
                val targetFile = File(targetDir, displayName)
                put(MediaStore.MediaColumns.DATA, targetFile.absolutePath)
            }
        }

        val uri = resolver.insert(collection, values) ?: return null
        return PendingMediaTarget(uri = uri, displayName = displayName, mimeType = mimeType)
    }

    fun openOutputStream(target: PendingMediaTarget): OutputStream? {
        return context.contentResolver.openOutputStream(target.uri)
    }

    fun markComplete(target: PendingMediaTarget) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }
            runCatching {
                context.contentResolver.update(target.uri, values, null, null)
            }
        }
    }

    fun deleteSafely(uriString: String) {
        runCatching {
            val uri = Uri.parse(uriString)
            context.contentResolver.delete(uri, null, null)
        }
    }

    fun queryFileSize(uri: Uri): Long {
        return runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
        }.getOrDefault(0L).coerceAtLeast(0L)
    }
}
