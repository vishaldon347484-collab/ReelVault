package com.example.data.network

import com.example.data.model.EndpointTestResult
import com.example.data.model.ExtractionErrorType
import com.example.data.model.ExtractionResult
import com.example.data.model.ExtractorSource
import com.example.data.model.MediaPostType
import com.example.data.model.ResolvedMediaPost
import com.example.data.model.ResolvedMediaSlide
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Compatible with riad-azz/instagram-video-downloader GET /api/video?url=... contract.
 * Also accepts flat or carousel response shapes gracefully.
 */
class SelfHostedApiClient(
    private val httpClient: OkHttpClient = defaultClient()
) {

    suspend fun fetchFromApi(
        baseUrl: String,
        parsedUrl: ParsedInstagramUrl
    ): ExtractionResult = withContext(Dispatchers.IO) {
        val normalizedBase = InstagramUrlValidator.normalizeApiBaseUrl(baseUrl)
        if (!InstagramUrlValidator.isValidApiBaseUrl(normalizedBase)) {
            return@withContext ExtractionResult.Failure(
                type = ExtractionErrorType.API_UNREACHABLE,
                message = "Custom API URL must start with https:// and include a valid host.",
                canTryCustomApi = false
            )
        }

        val encodedUrl = URLEncoder.encode(parsedUrl.canonicalUrl, Charsets.UTF_8.name())
        val endpoint = "$normalizedBase/api/video?url=$encodedUrl"

        val request = Request.Builder()
            .url(endpoint)
            .header("Accept", "application/json")
            .header("User-Agent", "ReelVault-Android/1.0")
            .get()
            .build()

        try {
            httpClient.newCall(request).execute().use { response ->
                val bodyString = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val serverMsg = extractServerMessage(bodyString)
                    val errType = when (response.code) {
                        429 -> ExtractionErrorType.RATE_LIMITED
                        404 -> ExtractionErrorType.PRIVATE_OR_UNAVAILABLE
                        else -> ExtractionErrorType.API_UNREACHABLE
                    }
                    return@withContext ExtractionResult.Failure(
                        type = errType,
                        message = serverMsg ?: "API responded with HTTP ${response.code}.",
                        canTryCustomApi = false
                    )
                }

                val post = parseApiResponse(bodyString, parsedUrl)
                if (post != null) {
                    ExtractionResult.Success(post)
                } else {
                    ExtractionResult.Failure(
                        type = ExtractionErrorType.PARSE_FAILED,
                        message = "The self-hosted API returned an unexpected payload without a videoUrl.",
                        canTryCustomApi = false
                    )
                }
            }
        } catch (e: IOException) {
            ExtractionResult.Failure(
                type = ExtractionErrorType.API_UNREACHABLE,
                message = e.message ?: "Could not connect to your self-hosted API server.",
                canTryCustomApi = false
            )
        }
    }

    suspend fun testEndpoint(baseUrl: String): EndpointTestResult = withContext(Dispatchers.IO) {
        val normalizedBase = InstagramUrlValidator.normalizeApiBaseUrl(baseUrl)
        if (!InstagramUrlValidator.isValidApiBaseUrl(normalizedBase)) {
            return@withContext EndpointTestResult(
                isSuccess = false,
                statusCode = null,
                latencyMs = 0L,
                message = "Enter a valid https:// base URL (e.g. https://your-host.example)."
            )
        }

        val probeUrl = "$normalizedBase/api/video"
        val request = Request.Builder()
            .url(probeUrl)
            .header("Accept", "application/json")
            .header("User-Agent", "ReelVault-Android/1.0")
            .get()
            .build()

        val startNs = System.nanoTime()
        try {
            httpClient.newCall(request).execute().use { response ->
                val elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)
                val code = response.code
                // A live riad-azz /api/video route without ?url= commonly returns 400 (bad request) or 200.
                val alive = code in 200..299 || code == 400 || code == 422
                val msg = when {
                    code in 200..299 -> "Endpoint online (HTTP $code)."
                    code == 400 || code == 422 -> "riad-azz API route detected (HTTP $code awaiting ?url=)."
                    code == 404 -> "Route /api/video not found (check enableServerAPI in server config)."
                    code == 403 || code == 401 -> "Server responded with HTTP $code (auth/firewall active)."
                    code == 429 -> "Endpoint reachable, currently rate-limited (HTTP 429)."
                    else -> "Server responded with HTTP $code."
                }
                EndpointTestResult(
                    isSuccess = alive,
                    statusCode = code,
                    latencyMs = elapsedMs,
                    message = msg
                )
            }
        } catch (e: IOException) {
            val elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)
            EndpointTestResult(
                isSuccess = false,
                statusCode = null,
                latencyMs = elapsedMs,
                message = e.message ?: "Connection failed. Verify domain and HTTPS certificate."
            )
        }
    }

    private fun parseApiResponse(rawJson: String, parsedUrl: ParsedInstagramUrl): ResolvedMediaPost? {
        if (rawJson.isBlank()) return null
        val root = try {
            JSONObject(rawJson)
        } catch (_: Exception) {
            return null
        }

        val dataObj = root.optJSONObject("data") ?: root
        val directVideoUrl = dataObj.optString("videoUrl")
            .ifBlank { dataObj.optString("video_url") }
            .ifBlank { dataObj.optString("url") }
        val filename = dataObj.optString("filename")
            .ifBlank { "instagram_${parsedUrl.shortcode}.mp4" }
        val thumb = dataObj.optString("thumbnailUrl")
            .ifBlank { dataObj.optString("thumbnail_url") }
            .ifBlank { dataObj.optString("displayUrl") }
            .ifBlank { dataObj.optString("display_url") }
            .ifBlank { null }
        val author = dataObj.optString("author")
            .ifBlank { dataObj.optString("username") }
            .ifBlank { "instagram_creator" }
        val caption = dataObj.optString("caption")
            .ifBlank { dataObj.optString("title") }
        val durationMs = normalizeDurationMs(dataObj.optDouble("duration", 0.0))

        val slidesArray: JSONArray? = dataObj.optJSONArray("media")
            ?: dataObj.optJSONArray("slides")
            ?: dataObj.optJSONArray("items")
            ?: dataObj.optJSONArray("images")
            ?: dataObj.optJSONArray("urls")
            ?: root.optJSONArray("media")
            ?: root.optJSONArray("images")

        val sidecarEdges = dataObj.optJSONObject("edge_sidecar_to_children")?.optJSONArray("edges")

        val slides = mutableListOf<ResolvedMediaSlide>()
        if (sidecarEdges != null && sidecarEdges.length() > 0) {
            for (i in 0 until sidecarEdges.length()) {
                val node = sidecarEdges.optJSONObject(i)?.optJSONObject("node") ?: continue
                val videoUrl = node.optString("video_url").ifBlank { null }
                val imgUrl = node.optString("display_url").ifBlank { null }
                val isVideo = node.optBoolean("is_video", false) && videoUrl != null
                val mediaUrl = if (isVideo) videoUrl!! else (imgUrl ?: continue)
                val ext = if (isVideo) "mp4" else "jpg"
                slides.add(
                    ResolvedMediaSlide(
                        index = i,
                        url = mediaUrl,
                        thumbnailUrl = imgUrl ?: mediaUrl,
                        isVideo = isVideo,
                        durationMs = normalizeDurationMs(node.optDouble("video_duration", 0.0)),
                        suggestedFilename = InstagramUrlValidator.sanitizeFilename(
                            "${parsedUrl.shortcode}_${i + 1}",
                            ext
                        )
                    )
                )
            }
        } else if (slidesArray != null && slidesArray.length() > 0) {
            for (i in 0 until slidesArray.length()) {
                val rawString = slidesArray.optString(i)
                val item = slidesArray.optJSONObject(i)
                if (item != null) {
                    val mediaUrl = item.optString("videoUrl")
                        .ifBlank { item.optString("video_url") }
                        .ifBlank { item.optString("url") }
                        .ifBlank { item.optString("displayUrl") }
                        .ifBlank { item.optString("display_url") }
                    if (mediaUrl.isBlank()) continue
                    val isVideo = item.optBoolean(
                        "isVideo",
                        !isLikelyImageOnlyUrl(mediaUrl) || item.has("videoUrl") || item.has("video_url")
                    )
                    val itemThumb = item.optString("thumbnailUrl")
                        .ifBlank { item.optString("thumbnail_url") }
                        .ifBlank { item.optString("displayUrl") }
                        .ifBlank { if (!isVideo) mediaUrl else thumb.orEmpty() }
                        .ifBlank { null }
                    val ext = if (isVideo) "mp4" else "jpg"
                    slides.add(
                        ResolvedMediaSlide(
                            index = i,
                            url = mediaUrl,
                            thumbnailUrl = itemThumb,
                            isVideo = isVideo,
                            durationMs = normalizeDurationMs(item.optDouble("duration", 0.0)),
                            width = item.optInt("width", 0),
                            height = item.optInt("height", 0),
                            suggestedFilename = InstagramUrlValidator.sanitizeFilename(
                                item.optString("filename").ifBlank { "${parsedUrl.shortcode}_${i + 1}" },
                                ext
                            )
                        )
                    )
                } else if (rawString.startsWith("http")) {
                    val isVideo = !isLikelyImageOnlyUrl(rawString)
                    val ext = if (isVideo) "mp4" else "jpg"
                    slides.add(
                        ResolvedMediaSlide(
                            index = i,
                            url = rawString,
                            thumbnailUrl = if (!isVideo) rawString else thumb,
                            isVideo = isVideo,
                            suggestedFilename = InstagramUrlValidator.sanitizeFilename(
                                "${parsedUrl.shortcode}_${i + 1}",
                                ext
                            )
                        )
                    )
                }
            }
        } else if (directVideoUrl.isNotBlank()) {
            val isVideo = !isLikelyImageOnlyUrl(directVideoUrl)
            val ext = if (isVideo) "mp4" else "jpg"
            slides.add(
                ResolvedMediaSlide(
                    index = 0,
                    url = directVideoUrl,
                    thumbnailUrl = thumb ?: if (!isVideo) directVideoUrl else null,
                    isVideo = isVideo,
                    durationMs = durationMs,
                    width = dataObj.optInt("width", 0),
                    height = dataObj.optInt("height", 0),
                    suggestedFilename = InstagramUrlValidator.sanitizeFilename(filename, ext)
                )
            )
        }

        if (slides.isEmpty()) return null

        val postType = when {
            slides.size > 1 -> MediaPostType.CAROUSEL
            parsedUrl.kindHint == "reel" && slides.first().isVideo -> MediaPostType.REEL
            slides.first().isVideo -> MediaPostType.VIDEO
            else -> MediaPostType.IMAGE
        }

        return ResolvedMediaPost(
            shortcode = parsedUrl.shortcode,
            sourceUrl = parsedUrl.canonicalUrl,
            authorHandle = author.removePrefix("@"),
            authorDisplayName = null,
            caption = caption,
            mediaType = postType,
            thumbnailUrl = thumb ?: slides.firstOrNull()?.thumbnailUrl,
            slides = slides,
            extractorUsed = ExtractorSource.SELF_HOSTED_API
        )
    }

    private fun extractServerMessage(body: String): String? {
        if (body.isBlank()) return null
        return try {
            val json = JSONObject(body)
            json.optString("message")
                .ifBlank { json.optString("error") }
                .ifBlank { null }
        } catch (_: Exception) {
            null
        }
    }

    private fun isLikelyImageOnlyUrl(url: String): Boolean {
        val pathOnly = url.substringBefore('?').substringBefore('#').lowercase()
        return pathOnly.endsWith(".jpg") ||
            pathOnly.endsWith(".jpeg") ||
            pathOnly.endsWith(".webp") ||
            pathOnly.endsWith(".png")
    }

    private fun normalizeDurationMs(raw: Double): Long {
        if (raw.isNaN() || raw <= 0.0) return 0L
        return if (raw < 600.0) (raw * 1000.0).toLong() else raw.toLong()
    }

    companion object {
        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }
}
