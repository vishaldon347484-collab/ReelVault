package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadTaskDao {
    @Query("SELECT * FROM download_tasks ORDER BY createdAt DESC")
    fun observeAllTasks(): Flow<List<DownloadTaskEntity>>

    @Query("SELECT COUNT(*) FROM download_tasks WHERE status IN ('QUEUED', 'DOWNLOADING', 'EXTRACTING_AUDIO')")
    fun observeActiveCount(): Flow<Int>

    @Query("SELECT * FROM download_tasks WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): DownloadTaskEntity?

    @Query("SELECT * FROM download_tasks WHERE status = 'QUEUED' ORDER BY createdAt ASC")
    suspend fun getPendingTasks(): List<DownloadTaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: DownloadTaskEntity): Long

    @Query(
        "UPDATE download_tasks SET status = :status, bytesDownloaded = :bytes, totalBytes = :total, " +
            "errorMessage = :error, completedAt = :completedAt WHERE id = :id"
    )
    suspend fun updateProgress(
        id: Long,
        status: String,
        bytes: Long,
        total: Long,
        error: String? = null,
        completedAt: Long? = null
    )

    @Query("DELETE FROM download_tasks WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM download_tasks WHERE status IN ('COMPLETED', 'FAILED', 'CANCELLED')")
    suspend fun clearFinished()

    @Query("DELETE FROM download_tasks WHERE status = 'FAILED'")
    suspend fun clearFailed()

    @Query("UPDATE download_tasks SET status = 'QUEUED', bytesDownloaded = 0, errorMessage = NULL WHERE status = 'DOWNLOADING'")
    suspend fun requeueInterrupted()
}

@Dao
interface LibraryItemDao {
    @Query("SELECT * FROM library_items ORDER BY savedAt DESC")
    fun observeAllItems(): Flow<List<LibraryItemEntity>>

    @Query("SELECT * FROM library_items ORDER BY savedAt DESC LIMIT :limit")
    fun observeRecentItems(limit: Int): Flow<List<LibraryItemEntity>>

    @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM library_items")
    fun observeTotalStorageBytes(): Flow<Long>

    @Query("SELECT COUNT(*) FROM library_items")
    fun observeTotalCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: LibraryItemEntity): Long

    @Query("SELECT * FROM library_items WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): LibraryItemEntity?

    @Query("DELETE FROM library_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM library_items")
    suspend fun clearHistoryRecords()
}
