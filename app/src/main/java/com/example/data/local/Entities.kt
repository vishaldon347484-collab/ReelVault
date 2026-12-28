package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "download_tasks",
    indices = [Index(value = ["postShortcode"]), Index(value = ["status"])]
)
data class DownloadTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val postShortcode: String,
    val sourceUrl: String,
    val downloadUrl: String,
    val title: String,
    val authorHandle: String,
    val caption: String,
    val thumbnailUrl: String?,
    val mediaKind: String,
    val isFromCarousel: Boolean,
    val slideIndex: Int,
    val durationMs: Long,
    val extractAudioAfter: Boolean,
    val status: String,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = -1L,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null
)

@Entity(
    tableName = "library_items",
    indices = [
        Index(value = ["shortcode"]),
        Index(value = ["mediaKind"]),
        Index(value = ["savedAt"])
    ]
)
data class LibraryItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long?,
    val mediaStoreUri: String,
    val mimeType: String,
    val displayName: String,
    val authorHandle: String,
    val caption: String,
    val sourceUrl: String,
    val shortcode: String,
    val mediaKind: String,
    val isFromCarousel: Boolean,
    val sizeBytes: Long,
    val durationMs: Long,
    val thumbnailUrl: String?,
    val savedAt: Long = System.currentTimeMillis()
)
