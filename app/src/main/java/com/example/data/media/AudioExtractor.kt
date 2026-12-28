package com.example.data.media

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import com.example.data.model.MediaKind
import com.example.data.network.InstagramUrlValidator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer

data class ExtractedAudioResult(
    val mediaStoreUri: Uri,
    val displayName: String,
    val sizeBytes: Long,
    val durationMs: Long
)

/**
 * Pure Android SDK audio extractor (MediaExtractor + MediaMuxer).
 * Demuxes the AAC/MP4A audio track from a downloaded MP4 into a standalone .m4a file
 * stored in Music/ReelVault — zero native FFmpeg bloat or dynamic code loading.
 */
class AudioExtractor(
    private val context: Context,
    private val mediaStoreWriter: MediaStoreWriter
) {

    suspend fun extractAudioToM4a(
        sourceVideoUri: Uri,
        baseName: String
    ): Result<ExtractedAudioResult> = withContext(Dispatchers.IO) {
        val tempFile = File(context.cacheDir, "extract_${System.currentTimeMillis()}.m4a")
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null

        try {
            val afd = context.contentResolver.openAssetFileDescriptor(sourceVideoUri, "r")
                ?: return@withContext Result.failure(IllegalStateException("Could not open source video file."))

            afd.use {
                extractor.setDataSource(it.fileDescriptor, it.startOffset, it.length)
            }

            var audioTrackIndex = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    audioFormat = format
                    break
                }
            }

            if (audioTrackIndex < 0 || audioFormat == null) {
                return@withContext Result.failure(IllegalStateException("This video does not contain an audio track."))
            }

            extractor.selectTrack(audioTrackIndex)
            val durationUs = if (audioFormat.containsKey(MediaFormat.KEY_DURATION)) {
                audioFormat.getLong(MediaFormat.KEY_DURATION)
            } else {
                0L
            }

            val maxInputSize = if (audioFormat.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                audioFormat.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE).coerceAtLeast(128 * 1024)
            } else {
                256 * 1024
            }

            muxer = MediaMuxer(tempFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val muxTrackIndex = muxer.addTrack(audioFormat)
            muxer.start()

            val buffer = ByteBuffer.allocate(maxInputSize)
            val bufferInfo = MediaCodec.BufferInfo()

            while (true) {
                buffer.clear()
                val sampleSize = extractor.readSampleData(buffer, 0)
                if (sampleSize < 0) break

                bufferInfo.offset = 0
                bufferInfo.size = sampleSize
                bufferInfo.presentationTimeUs = extractor.sampleTime
                val flags = extractor.sampleFlags
                bufferInfo.flags = if ((flags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                    MediaCodec.BUFFER_FLAG_KEY_FRAME
                } else {
                    0
                }

                muxer.writeSampleData(muxTrackIndex, buffer, bufferInfo)
                extractor.advance()
            }

            muxer.stop()
            muxer.release()
            muxer = null

            val cleanName = InstagramUrlValidator.sanitizeFilename("${baseName}_audio", "m4a")
            val target = mediaStoreWriter.createTarget(cleanName, MediaKind.AUDIO)
                ?: return@withContext Result.failure(IllegalStateException("Could not create MediaStore audio entry."))

            val outStream = mediaStoreWriter.openOutputStream(target)
            if (outStream == null) {
                mediaStoreWriter.deleteSafely(target.uri.toString())
                return@withContext Result.failure(IllegalStateException("Failed to open output stream for audio."))
            }

            var writtenBytes = 0L
            outStream.use { output ->
                FileInputStream(tempFile).use { input ->
                    val copyBuf = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(copyBuf)
                        if (read < 0) break
                        output.write(copyBuf, 0, read)
                        writtenBytes += read
                    }
                    output.flush()
                }
            }
            mediaStoreWriter.markComplete(target)

            Result.success(
                ExtractedAudioResult(
                    mediaStoreUri = target.uri,
                    displayName = cleanName,
                    sizeBytes = writtenBytes,
                    durationMs = (durationUs / 1000L).coerceAtLeast(0L)
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
            runCatching { if (tempFile.exists()) tempFile.delete() }
        }
    }
}
