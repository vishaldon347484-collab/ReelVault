package com.example.data.media

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.data.local.DownloadTaskDao
import com.example.data.local.DownloadTaskEntity
import com.example.data.local.LibraryItemDao
import com.example.data.local.LibraryItemEntity
import com.example.data.local.PreferencesRepository
import com.example.data.model.DownloadStatus
import com.example.data.model.MediaKind
import com.example.data.model.ResolvedMediaPost
import com.example.data.model.ResolvedMediaSlide
import com.example.data.network.InstagramUrlValidator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class DownloadQueueManager(
    private val context: Context,
    private val taskDao: DownloadTaskDao,
    private val libraryDao: LibraryItemDao,
    private val preferencesRepository: PreferencesRepository,
    private val mediaStoreWriter: MediaStoreWriter,
    private val audioExtractor: AudioExtractor,
    private val onEventMessage: (String) -> Unit
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val concurrencyLimit = Semaphore(2)
    private val activeJobs = ConcurrentHashMap<Long, Job>()

    private val downloadClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    init {
        createNotificationChannel()
        scope.launch {
            taskDao.requeueInterrupted()
            taskDao.getPendingTasks().forEach { scheduleTask(it.id) }
        }
    }

    fun enqueueSlides(
        post: ResolvedMediaPost,
        slides: List<ResolvedMediaSlide>,
        extractAudioOnly: Boolean = false
    ) {
        scope.launch {
            slides.forEach { slide ->
                val kind = when {
                    extractAudioOnly && slide.isVideo -> MediaKind.AUDIO
                    slide.isVideo -> MediaKind.VIDEO
                    else -> MediaKind.IMAGE
                }
                val task = DownloadTaskEntity(
                    postShortcode = post.shortcode,
                    sourceUrl = post.sourceUrl,
                    downloadUrl = slide.url,
                    title = slide.suggestedFilename,
                    authorHandle = post.authorHandle,
                    caption = post.caption,
                    thumbnailUrl = slide.thumbnailUrl ?: post.thumbnailUrl,
                    mediaKind = kind.name,
                    isFromCarousel = post.slides.size > 1,
                    slideIndex = slide.index,
                    durationMs = slide.durationMs,
                    extractAudioAfter = extractAudioOnly && slide.isVideo,
                    status = DownloadStatus.QUEUED.name
                )
                val id = taskDao.insertTask(task)
                scheduleTask(id)
            }
        }
    }

    fun enqueueCover(post: ResolvedMediaPost) {
        val coverUrl = post.thumbnailUrl ?: post.slides.firstOrNull()?.thumbnailUrl ?: return
        scope.launch {
            val filename = InstagramUrlValidator.sanitizeFilename(
                "${post.authorHandle}_${post.shortcode}_cover",
                "jpg"
            )
            val task = DownloadTaskEntity(
                postShortcode = post.shortcode,
                sourceUrl = post.sourceUrl,
                downloadUrl = coverUrl,
                title = filename,
                authorHandle = post.authorHandle,
                caption = post.caption,
                thumbnailUrl = coverUrl,
                mediaKind = MediaKind.THUMBNAIL.name,
                isFromCarousel = false,
                slideIndex = 0,
                durationMs = 0L,
                extractAudioAfter = false,
                status = DownloadStatus.QUEUED.name
            )
            val id = taskDao.insertTask(task)
            scheduleTask(id)
        }
    }

    fun cancelTask(taskId: Long) {
        activeJobs.remove(taskId)?.cancel()
        scope.launch {
            val task = taskDao.getById(taskId) ?: return@launch
            taskDao.updateProgress(
                id = taskId,
                status = DownloadStatus.CANCELLED.name,
                bytes = task.bytesDownloaded,
                total = task.totalBytes,
                error = "Cancelled by user"
            )
        }
    }

    fun retryTask(taskId: Long) {
        scope.launch {
            val task = taskDao.getById(taskId) ?: return@launch
            taskDao.updateProgress(
                id = taskId,
                status = DownloadStatus.QUEUED.name,
                bytes = 0L,
                total = task.totalBytes,
                error = null,
                completedAt = null
            )
            scheduleTask(taskId)
        }
    }

    fun removeTask(taskId: Long) {
        activeJobs.remove(taskId)?.cancel()
        scope.launch { taskDao.deleteById(taskId) }
    }

    fun clearFinished() {
        scope.launch { taskDao.clearFinished() }
    }

    fun clearFailed() {
        scope.launch { taskDao.clearFailed() }
    }

    private fun scheduleTask(taskId: Long) {
        if (activeJobs.containsKey(taskId)) return
        val job = scope.launch {
            concurrencyLimit.withPermit {
                executeTask(taskId)
            }
        }
        activeJobs[taskId] = job
        job.invokeOnCompletion { activeJobs.remove(taskId) }
    }

    private suspend fun executeTask(taskId: Long) {
        val task = taskDao.getById(taskId) ?: return
        if (task.status == DownloadStatus.CANCELLED.name) return

        val prefs = preferencesRepository.current()
        if (prefs.wifiOnlyDownloads && !isOnUnmeteredNetwork()) {
            taskDao.updateProgress(
                id = taskId,
                status = DownloadStatus.FAILED.name,
                bytes = 0L,
                total = task.totalBytes,
                error = "Waiting for Wi-Fi (Wi-Fi-only downloads enabled in Settings)."
            )
            return
        }

        val targetKind = when {
            task.extractAudioAfter -> MediaKind.VIDEO
            else -> runCatching { MediaKind.valueOf(task.mediaKind) }.getOrDefault(MediaKind.VIDEO)
        }

        val target = mediaStoreWriter.createTarget(task.title, targetKind)
        if (target == null) {
            taskDao.updateProgress(
                id = taskId,
                status = DownloadStatus.FAILED.name,
                bytes = 0L,
                total = -1L,
                error = "Unable to allocate storage file via MediaStore."
            )
            return
        }

        taskDao.updateProgress(
            id = taskId,
            status = DownloadStatus.DOWNLOADING.name,
            bytes = 0L,
            total = -1L,
            error = null
        )

        val request = Request.Builder()
            .url(task.downloadUrl)
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/131.0.0.0 Safari/537.36")
            .header("Referer", "https://www.instagram.com/")
            .get()
            .build()

        var bytesWritten = 0L
        var totalBytes = -1L

        try {
            downloadClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("Download server returned HTTP ${response.code}")
                }
                val body = response.body ?: throw IOException("Empty media stream.")
                totalBytes = body.contentLength()
                val outStream = mediaStoreWriter.openOutputStream(target)
                    ?: throw IOException("Failed to open output stream.")

                body.byteStream().use { input ->
                    outStream.use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var lastReported = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            bytesWritten += read
                            val now = System.currentTimeMillis()
                            if (now - lastReported >= 180L) {
                                lastReported = now
                                taskDao.updateProgress(
                                    id = taskId,
                                    status = DownloadStatus.DOWNLOADING.name,
                                    bytes = bytesWritten,
                                    total = totalBytes
                                )
                            }
                        }
                        output.flush()
                    }
                }
            }

            mediaStoreWriter.markComplete(target)

            if (task.extractAudioAfter) {
                taskDao.updateProgress(
                    id = taskId,
                    status = DownloadStatus.EXTRACTING_AUDIO.name,
                    bytes = bytesWritten,
                    total = totalBytes
                )
                val baseName = task.title.substringBeforeLast('.')
                val audioResult = audioExtractor.extractAudioToM4a(target.uri, baseName)
                // Remove temporary video file after extracting audio-only
                mediaStoreWriter.deleteSafely(target.uri.toString())

                audioResult.fold(
                    onSuccess = { extracted ->
                        libraryDao.insertItem(
                            LibraryItemEntity(
                                taskId = taskId,
                                mediaStoreUri = extracted.mediaStoreUri.toString(),
                                mimeType = "audio/mp4",
                                displayName = extracted.displayName,
                                authorHandle = task.authorHandle,
                                caption = task.caption,
                                sourceUrl = task.sourceUrl,
                                shortcode = task.postShortcode,
                                mediaKind = MediaKind.AUDIO.name,
                                isFromCarousel = task.isFromCarousel,
                                sizeBytes = extracted.sizeBytes,
                                durationMs = if (extracted.durationMs > 0L) extracted.durationMs else task.durationMs,
                                thumbnailUrl = task.thumbnailUrl
                            )
                        )
                        taskDao.updateProgress(
                            id = taskId,
                            status = DownloadStatus.COMPLETED.name,
                            bytes = extracted.sizeBytes,
                            total = extracted.sizeBytes,
                            completedAt = System.currentTimeMillis()
                        )
                        postCompletionNotification(extracted.displayName)
                        onEventMessage("Saved audio track: ${extracted.displayName}")
                    },
                    onFailure = { err ->
                        taskDao.updateProgress(
                            id = taskId,
                            status = DownloadStatus.FAILED.name,
                            bytes = bytesWritten,
                            total = totalBytes,
                            error = err.message ?: "Audio extraction failed."
                        )
                    }
                )
            } else {
                val finalKind = runCatching { MediaKind.valueOf(task.mediaKind) }.getOrDefault(MediaKind.VIDEO)
                val actualSize = if (bytesWritten > 0L) bytesWritten else mediaStoreWriter.queryFileSize(target.uri)
                libraryDao.insertItem(
                    LibraryItemEntity(
                        taskId = taskId,
                        mediaStoreUri = target.uri.toString(),
                        mimeType = target.mimeType,
                        displayName = target.displayName,
                        authorHandle = task.authorHandle,
                        caption = task.caption,
                        sourceUrl = task.sourceUrl,
                        shortcode = task.postShortcode,
                        mediaKind = finalKind.name,
                        isFromCarousel = task.isFromCarousel,
                        sizeBytes = actualSize,
                        durationMs = task.durationMs,
                        thumbnailUrl = task.thumbnailUrl
                    )
                )
                taskDao.updateProgress(
                    id = taskId,
                    status = DownloadStatus.COMPLETED.name,
                    bytes = actualSize,
                    total = actualSize,
                    completedAt = System.currentTimeMillis()
                )
                postCompletionNotification(target.displayName)
                onEventMessage("Saved to vault: ${target.displayName}")
            }
        } catch (ce: CancellationException) {
            mediaStoreWriter.deleteSafely(target.uri.toString())
            throw ce
        } catch (e: Exception) {
            mediaStoreWriter.deleteSafely(target.uri.toString())
            taskDao.updateProgress(
                id = taskId,
                status = DownloadStatus.FAILED.name,
                bytes = bytesWritten,
                total = totalBytes,
                error = e.message ?: "Transfer failed. Tap Retry to try again."
            )
        }
    }

    private fun isOnUnmeteredNetwork(): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Downloads",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "ReelVault download completion notifications"
            }
            val manager = context.getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun postCompletionNotification(filename: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("Saved to ReelVault")
            .setContentText(filename)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setAutoCancel(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(filename.hashCode(), notification)
        }
    }

    companion object {
        private const val CHANNEL_ID = "reelvault_downloads"
    }
}
