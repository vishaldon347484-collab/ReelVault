package com.example.data.network

import com.example.data.model.ExtractionErrorType
import com.example.data.model.ExtractionResult
import com.example.data.model.ExtractorSource
import com.example.data.model.MediaPostType
import com.example.data.model.ResolvedMediaPost
import com.example.data.model.ResolvedMediaSlide
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Multi-strategy native Instagram parser modeled after riad-azz/instagram-video-downloader.
 *
 * Key behavior: NEVER stops early on an image-only fallback (e.g. og:image cover thumbnail)
 * before exhausting all video-capable strategies! If a video URL is found anywhere, it is
 * always preferred over a cover image.
 */
class NativeInstagramParser(
    private val httpClient: OkHttpClient = defaultClient()
) {

    suspend fun parsePublicPost(parsedUrl: ParsedInstagramUrl): ExtractionResult =
        withContext(Dispatchers.IO) {
            var sawRateLimit = false
            var sawPrivate = false
            var hadNetworkError = false
            var imageOnlyFallback: ResolvedMediaPost? = null

            fun considerCandidate(candidate: ResolvedMediaPost?): ResolvedMediaPost? {
                if (candidate == null) return null
                if (candidate.slides.any { it.isVideo }) {
                    return candidate
                }
                if (imageOnlyFallback == null) {
                    imageOnlyFallback = candidate
                }
                return null
            }

            fun recordError(e: Exception) {
                when (e) {
                    is HttpStatusException -> when (e.code) {
                        429 -> sawRateLimit = true
                        404 -> sawPrivate = true
                    }
                    is IOException -> hadNetworkError = true
                }
            }

            // Strategy 1: GraphQL endpoints with current + legacy persisted doc_ids
            for ((endpoint, docId) in GRAPHQL_TARGETS) {
                try {
                    val result = tryGraphQl(parsedUrl, endpoint, docId)
                    considerCandidate(result)?.let { return@withContext ExtractionResult.Success(it) }
                } catch (e: Exception) {
                    recordError(e)
                }
            }

            // Strategy 2: Legacy public JSON endpoint (?__a=1&__d=dis)
            try {
                val jsonPost = tryLegacyJsonEndpoint(parsedUrl)
                considerCandidate(jsonPost)?.let { return@withContext ExtractionResult.Success(it) }
            } catch (e: Exception) {
                recordError(e)
            }

            // Strategy 3: Embed captioned pages (try both /reel/ and /p/ paths for maximum hit rate)
            val embedPaths = if (parsedUrl.kindHint == "reel") {
                listOf(
                    "https://www.instagram.com/reel/${parsedUrl.shortcode}/embed/captioned/",
                    "https://www.instagram.com/p/${parsedUrl.shortcode}/embed/captioned/",
                    "https://www.instagram.com/reel/${parsedUrl.shortcode}/embed/"
                )
            } else {
                listOf(
                    "https://www.instagram.com/p/${parsedUrl.shortcode}/embed/captioned/",
                    "https://www.instagram.com/reel/${parsedUrl.shortcode}/embed/captioned/"
                )
            }
            for (embedUrl in embedPaths) {
                try {
                    val embedPost = tryEmbedPage(parsedUrl, embedUrl)
                    considerCandidate(embedPost)?.let { return@withContext ExtractionResult.Success(it) }
                } catch (e: Exception) {
                    recordError(e)
                }
            }

            // Strategy 4: Full HTML page with desktop browser UA
            try {
                val htmlPost = tryHtmlPage(parsedUrl, DESKTOP_USER_AGENT)
                considerCandidate(htmlPost)?.let { return@withContext ExtractionResult.Success(it) }
            } catch (e: Exception) {
                recordError(e)
            }

            // Strategy 5: Crawler UA (often exposes og:video:secure_url / JSON-LD contentUrl)
            try {
                val crawlerPost = tryHtmlPage(parsedUrl, CRAWLER_USER_AGENT)
                considerCandidate(crawlerPost)?.let { return@withContext ExtractionResult.Success(it) }
            } catch (e: Exception) {
                recordError(e)
            }

            // Only fall back to image-only AFTER every video strategy was exhausted.
            val fallback = imageOnlyFallback
            if (fallback != null) {
                val expectsVideo = parsedUrl.kindHint == "reel" || parsedUrl.kindHint == "tv"
                return@withContext ExtractionResult.Success(
                    fallback.copy(videoStreamMissing = expectsVideo)
                )
            }

            when {
                sawRateLimit -> ExtractionResult.Failure(
                    type = ExtractionErrorType.RATE_LIMITED,
                    message = "Instagram temporarily rate-limited direct requests. Retry shortly or connect a self-hosted riad-azz API URL in Settings."
                )
                sawPrivate -> ExtractionResult.Failure(
                    type = ExtractionErrorType.PRIVATE_OR_UNAVAILABLE,
                    message = "This post appears private, deleted, or region-restricted. Only public Reels and posts are supported."
                )
                hadNetworkError -> ExtractionResult.Failure(
                    type = ExtractionErrorType.NETWORK_ERROR,
                    message = "Unable to reach Instagram. Check your internet connection and try again."
                )
                else -> ExtractionResult.Failure(
                    type = ExtractionErrorType.PARSE_FAILED,
                    message = "Instagram returned a login wall or changed layout for this link. Try connecting a self-hosted riad-azz API endpoint in Settings."
                )
            }
        }

    private fun tryGraphQl(
        parsedUrl: ParsedInstagramUrl,
        endpoint: String,
        docId: String
    ): ResolvedMediaPost? {
        val variables = JSONObject().apply {
            put("shortcode", parsedUrl.shortcode)
            put("fetch_comment_count", 0)
            put("fetch_related_profile_media_count", 0)
            put("parent_comment_count", 0)
            put("child_comment_count", 0)
            put("fetch_like_count", 0)
            put("fetch_tagged_user_count", JSONObject.NULL)
            put("fetch_preview_comment_count", 0)
            put("has_threaded_comments", false)
            put("hoisted_comment_id", JSONObject.NULL)
            put("hoisted_reply_id", JSONObject.NULL)
        }.toString()

        val formBody = FormBody.Builder()
            .add("variables", variables)
            .add("doc_id", docId)
            .add("lsd", "AVqbxe3J_YA")
            .build()

        val request = Request.Builder()
            .url(endpoint)
            .post(formBody)
            .header("User-Agent", DESKTOP_USER_AGENT)
            .header("Accept", "*/*")
            .header("Accept-Language", "en-US,en;q=0.9")
            .header("Content-Type", "application/x-www-form-urlencoded")
            .header("X-IG-App-ID", IG_APP_ID)
            .header("X-FB-LSD", "AVqbxe3J_YA")
            .header("X-ASBD-ID", "129477")
            .header("Referer", parsedUrl.canonicalUrl)
            .header("Origin", "https://www.instagram.com")
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw HttpStatusException(response.code)
            val body = response.body?.string().orEmpty()
            return parseGraphQlJson(body, parsedUrl, ExtractorSource.BUILTIN_GRAPHQL)
        }
    }

    internal fun parseGraphQlJson(
        body: String,
        parsedUrl: ParsedInstagramUrl,
        source: ExtractorSource
    ): ResolvedMediaPost? {
        if (body.isBlank() || !body.trimStart().startsWith("{")) return null
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return null
        val data = root.optJSONObject("data")
        val media = data?.optJSONObject("xdt_shortcode_media")
            ?: data?.optJSONObject("shortcode_media")
            ?: root.optJSONObject("graphql")?.optJSONObject("shortcode_media")
        if (media != null) {
            return parseShortcodeMediaObject(media, parsedUrl, source)
        }

        val items = root.optJSONArray("items")
        if (items != null && items.length() > 0) {
            val firstItem = items.optJSONObject(0)
            if (firstItem != null) {
                return parseV1MediaItem(firstItem, parsedUrl, source)
            }
        }
        return null
    }

    private fun tryLegacyJsonEndpoint(parsedUrl: ParsedInstagramUrl): ResolvedMediaPost? {
        val url = "${parsedUrl.canonicalUrl}?__a=1&__d=dis"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", DESKTOP_USER_AGENT)
            .header("Accept", "application/json")
            .header("X-IG-App-ID", IG_APP_ID)
            .header("Referer", parsedUrl.canonicalUrl)
            .get()
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw HttpStatusException(response.code)
            val body = response.body?.string().orEmpty()
            return parseGraphQlJson(body, parsedUrl, ExtractorSource.BUILTIN_GRAPHQL)
        }
    }

    private fun tryHtmlPage(
        parsedUrl: ParsedInstagramUrl,
        userAgent: String
    ): ResolvedMediaPost? {
        val request = Request.Builder()
            .url(parsedUrl.canonicalUrl)
            .header("User-Agent", userAgent)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Accept-Language", "en-US,en;q=0.9")
            .header("Sec-Fetch-Dest", "document")
            .header("Sec-Fetch-Mode", "navigate")
            .header("Sec-Fetch-Site", "none")
            .get()
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw HttpStatusException(response.code)
            val html = response.body?.string().orEmpty()
            return parseHtmlPayload(html, parsedUrl, ExtractorSource.BUILTIN_HTML)
        }
    }

    private fun tryEmbedPage(
        parsedUrl: ParsedInstagramUrl,
        embedUrl: String
    ): ResolvedMediaPost? {
        for (ua in listOf(CRAWLER_USER_AGENT, DESKTOP_USER_AGENT)) {
            val request = Request.Builder()
                .url(embedUrl)
                .header("User-Agent", ua)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "en-US,en;q=0.9")
                .header("Referer", "https://www.instagram.com/")
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    if (ua == DESKTOP_USER_AGENT) throw HttpStatusException(response.code)
                    return@use
                }
                val html = response.body?.string().orEmpty()
                val parsed = parseEmbedPayload(html, parsedUrl)
                if (parsed != null && (parsed.slides.any { it.isVideo } || parsed.slides.size > 1 || ua == DESKTOP_USER_AGENT)) {
                    return parsed
                }
            }
        }
        return null
    }

    internal fun parseEmbedPayload(
        html: String,
        parsedUrl: ParsedInstagramUrl
    ): ResolvedMediaPost? {
        if (html.isBlank()) return null

        // Strategy A: Embedded contextJSON inside embed script tag (double-encoded JSON string)
        extractContextJsonObject(html)?.let { contextObj ->
            val gql = contextObj.optJSONObject("gql_data")
            val media = gql?.optJSONObject("shortcode_media")
                ?: gql?.optJSONObject("xdt_shortcode_media")
            if (media != null) {
                parseShortcodeMediaObject(media, parsedUrl, ExtractorSource.BUILTIN_EMBED)?.let {
                    return it
                }
            }
        }

        val embedHandle = Regex("""class="UsernameText"[^>]*>([^<]+)<""").find(html)
            ?.groupValues?.get(1)?.trim()?.removePrefix("@")?.ifBlank { null }

        // Strategy B: Embedded JSON blocks / multi-image carousels / video_versions / <video src="...">
        parseHtmlPayload(html, parsedUrl, ExtractorSource.BUILTIN_EMBED)?.let { candidate ->
            if (candidate.slides.any { it.isVideo } || candidate.slides.size > 1) {
                val fixedHandle = if (candidate.authorHandle == "instagram_creator" && embedHandle != null) {
                    embedHandle
                } else candidate.authorHandle
                return candidate.copy(authorHandle = fixedHandle)
            }
        }

        // Strategy C: Regex fallback extracting multiple distinct carousel display_url images in embed HTML
        val multiImageUrls = extractMultipleEmbedImageUrls(html)
        if (multiImageUrls.size > 1) {
            val slides = multiImageUrls.mapIndexed { idx, imgUrl ->
                ResolvedMediaSlide(
                    index = idx,
                    url = imgUrl,
                    thumbnailUrl = imgUrl,
                    isVideo = false,
                    suggestedFilename = InstagramUrlValidator.sanitizeFilename(
                        "${embedHandle ?: "reelvault"}_${parsedUrl.shortcode}_${idx + 1}",
                        "jpg"
                    )
                )
            }
            return ResolvedMediaPost(
                shortcode = parsedUrl.shortcode,
                sourceUrl = parsedUrl.canonicalUrl,
                authorHandle = embedHandle ?: "instagram_creator",
                authorDisplayName = null,
                caption = "",
                mediaType = MediaPostType.CAROUSEL,
                thumbnailUrl = slides.first().thumbnailUrl,
                slides = slides,
                extractorUsed = ExtractorSource.BUILTIN_EMBED
            )
        }

        val videoUrl = extractBestVideoUrlFromText(html)
        val imageUrl = extractEscapedJsonField(html, "display_url")
            ?: Regex("""class="EmbeddedMediaImage"[^>]*src="([^"]+)"""").find(html)
                ?.groupValues?.get(1)?.let(::decodeHtmlEntities)

        if (videoUrl.isNullOrBlank() && imageUrl.isNullOrBlank()) return null

        val isVideo = !videoUrl.isNullOrBlank()
        val handle = embedHandle ?: "instagram_creator"
        val caption = Regex("""class="Caption"[^>]*>.*?</span>(.*?)</div>""", setOf(RegexOption.DOT_MATCHES_ALL))
            .find(html)?.groupValues?.get(1)
            ?.replace(Regex("""<[^>]+>"""), " ")
            ?.let(::decodeHtmlEntities)
            ?.replace(Regex("""\s+"""), " ")
            ?.trim()
            .orEmpty()

        val targetUrl = videoUrl ?: imageUrl!!
        val slide = ResolvedMediaSlide(
            index = 0,
            url = targetUrl,
            thumbnailUrl = imageUrl,
            isVideo = isVideo,
            suggestedFilename = InstagramUrlValidator.sanitizeFilename(
                "reelvault_${parsedUrl.shortcode}",
                if (isVideo) "mp4" else "jpg"
            )
        )
        val type = when {
            parsedUrl.kindHint == "reel" && isVideo -> MediaPostType.REEL
            isVideo -> MediaPostType.VIDEO
            else -> MediaPostType.IMAGE
        }

        return ResolvedMediaPost(
            shortcode = parsedUrl.shortcode,
            sourceUrl = parsedUrl.canonicalUrl,
            authorHandle = handle.removePrefix("@"),
            authorDisplayName = null,
            caption = caption,
            mediaType = type,
            thumbnailUrl = imageUrl,
            slides = listOf(slide),
            extractorUsed = ExtractorSource.BUILTIN_EMBED
        )
    }

    internal fun parseHtmlPayload(
        html: String,
        parsedUrl: ParsedInstagramUrl,
        source: ExtractorSource
    ): ResolvedMediaPost? {
        if (html.isBlank()) return null

        // Check structured embedded JSON blocks first (best support for carousels + video_versions)
        extractMediaJsonFromHtml(html, parsedUrl, source)?.let { structured ->
            if (structured.slides.any { it.isVideo } || structured.slides.size > 1) {
                return structured
            }
            // Keep looking for video URL in meta/regex before accepting a single image
            val extraVideo = extractBestVideoUrlFromText(html)
            if (!extraVideo.isNullOrBlank()) {
                return structured.copy(
                    mediaType = if (parsedUrl.kindHint == "reel") MediaPostType.REEL else MediaPostType.VIDEO,
                    slides = listOf(
                        structured.slides.first().copy(
                            url = extraVideo,
                            isVideo = true,
                            suggestedFilename = InstagramUrlValidator.sanitizeFilename(
                                "${structured.authorHandle}_${parsedUrl.shortcode}",
                                "mp4"
                            )
                        )
                    )
                )
            }
            return structured
        }

        val videoUrl = extractMetaContent(html, "og:video:secure_url")
            ?: extractMetaContent(html, "og:video:url")
            ?: extractMetaContent(html, "og:video")
            ?: extractBestVideoUrlFromText(html)
        val imageUrl = extractMetaContent(html, "og:image")
            ?: extractEscapedJsonField(html, "display_url")
        val description = extractMetaContent(html, "og:description").orEmpty()
        val title = extractMetaContent(html, "og:title").orEmpty()

        if (videoUrl.isNullOrBlank() && imageUrl.isNullOrBlank()) return null

        val isVideo = !videoUrl.isNullOrBlank()
        val targetUrl = videoUrl ?: imageUrl!!
        val handle = parseAuthorFromMeta(title, description)
        val caption = parseCaptionFromMeta(description)
        val ext = if (isVideo) "mp4" else "jpg"

        val slide = ResolvedMediaSlide(
            index = 0,
            url = targetUrl,
            thumbnailUrl = imageUrl ?: if (!isVideo) targetUrl else null,
            isVideo = isVideo,
            suggestedFilename = InstagramUrlValidator.sanitizeFilename(
                "${handle}_${parsedUrl.shortcode}",
                ext
            )
        )
        val type = when {
            parsedUrl.kindHint == "reel" && isVideo -> MediaPostType.REEL
            isVideo -> MediaPostType.VIDEO
            else -> MediaPostType.IMAGE
        }

        return ResolvedMediaPost(
            shortcode = parsedUrl.shortcode,
            sourceUrl = parsedUrl.canonicalUrl,
            authorHandle = handle,
            authorDisplayName = null,
            caption = caption,
            mediaType = type,
            thumbnailUrl = imageUrl,
            slides = listOf(slide),
            extractorUsed = source
        )
    }

    private fun extractMediaJsonFromHtml(
        html: String,
        parsedUrl: ParsedInstagramUrl,
        source: ExtractorSource
    ): ResolvedMediaPost? {
        val markers = listOf("\"xdt_shortcode_media\":", "\"shortcode_media\":")
        for (marker in markers) {
            var searchFrom = 0
            while (true) {
                val idx = html.indexOf(marker, searchFrom)
                if (idx < 0) break
                val startIdx = idx + marker.length
                val jsonSlice = extractBalancedJsonObject(html, startIdx)
                if (jsonSlice != null) {
                    val parsed = runCatching {
                        parseShortcodeMediaObject(JSONObject(jsonSlice), parsedUrl, source)
                    }.getOrNull()
                    if (parsed != null) return parsed
                }
                searchFrom = startIdx + 1
            }
        }
        return null
    }

    private fun extractMultipleEmbedImageUrls(text: String): List<String> {
        val urls = linkedSetOf<String>()
        val sidecarIdx = text.indexOf("edge_sidecar_to_children")
        val slice = if (sidecarIdx >= 0) text.substring(sidecarIdx, (sidecarIdx + 120_000).coerceAtMost(text.length)) else text
        val regex = Regex(""""display_url"\s*:\s*"(https?:[^"]+)"""")
        regex.findAll(slice).forEach { match ->
            val clean = unescapeJsonString(match.groupValues[1])
            if (clean.startsWith("http") && !clean.contains("s150x150") && !clean.contains("s320x320")) {
                urls.add(clean)
            }
        }
        return urls.toList().take(20)
    }

    private fun extractBestVideoUrlFromText(text: String): String? {
        // 1. Direct video_url / playback_url / contentUrl fields
        listOf("video_url", "playback_url", "contentUrl").forEach { field ->
            extractEscapedJsonField(text, field)?.let { url ->
                if (url.startsWith("http") && !isLikelyImageUrl(url)) return url
            }
        }

        // 2. video_versions array: {"video_versions":[{"width":...,"url":"https://..."}]}
        val vvRegex = Regex(""""video_versions"\s*:\s*\[(.*?)\]""", setOf(RegexOption.DOT_MATCHES_ALL))
        vvRegex.find(text)?.groupValues?.get(1)?.let { block ->
            val urlRegex = Regex(""""url"\s*:\s*"(https?:[^"]+)"""")
            urlRegex.find(block)?.groupValues?.get(1)?.let { raw ->
                val clean = unescapeJsonString(raw)
                if (clean.startsWith("http") && !isLikelyImageUrl(clean)) return clean
            }
        }

        // 3. Direct HTML5 <video ... src="..."> tag
        Regex("""<video[^>]+src=["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.get(1)?.let { return decodeHtmlEntities(it) }

        // 4. <source type="video/mp4" src="...">
        Regex("""<source[^>]+src=["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.get(1)?.let { return decodeHtmlEntities(it) }

        return null
    }

    private fun parseShortcodeMediaObject(
        media: JSONObject,
        parsedUrl: ParsedInstagramUrl,
        source: ExtractorSource
    ): ResolvedMediaPost? {
        val owner = media.optJSONObject("owner") ?: media.optJSONObject("user")
        val authorHandle = owner?.optString("username").orEmpty().ifBlank { "instagram_creator" }
        val authorFullName = owner?.optString("full_name")?.ifBlank { null }

        val caption = media.optJSONObject("edge_media_to_caption")
            ?.optJSONArray("edges")
            ?.optJSONObject(0)
            ?.optJSONObject("node")
            ?.optString("text")
            ?.ifBlank { null }
            ?: media.optJSONObject("caption")?.optString("text")
            .orEmpty()

        val displayUrl = media.optString("display_url")
            .ifBlank { media.optString("thumbnail_src") }
            .ifBlank { extractBestImageFromVersions(media) }
            .ifBlank { null }

        val slides = mutableListOf<ResolvedMediaSlide>()
        val sidecarEdges: JSONArray? = media.optJSONObject("edge_sidecar_to_children")?.optJSONArray("edges")
        val carouselMedia: JSONArray? = media.optJSONArray("carousel_media")

        if (sidecarEdges != null && sidecarEdges.length() > 0) {
            for (i in 0 until sidecarEdges.length()) {
                val node = sidecarEdges.optJSONObject(i)?.optJSONObject("node") ?: continue
                val videoUrl = extractVideoFromNode(node)
                val nodeDisplay = node.optString("display_url")
                    .ifBlank { extractBestImageFromVersions(node) }
                    .ifBlank { null }
                val isVideo = node.optBoolean("is_video", false) || videoUrl != null
                val url = if (isVideo && videoUrl != null) videoUrl else nodeDisplay
                if (url.isNullOrBlank()) continue
                val dims = node.optJSONObject("dimensions")
                slides.add(
                    ResolvedMediaSlide(
                        index = i,
                        url = url,
                        thumbnailUrl = nodeDisplay,
                        isVideo = isVideo && videoUrl != null,
                        durationMs = (node.optDouble("video_duration", 0.0) * 1000.0).toLong().coerceAtLeast(0L),
                        width = dims?.optInt("width", 0) ?: 0,
                        height = dims?.optInt("height", 0) ?: 0,
                        suggestedFilename = InstagramUrlValidator.sanitizeFilename(
                            "${authorHandle}_${parsedUrl.shortcode}_${i + 1}",
                            if (isVideo && videoUrl != null) "mp4" else "jpg"
                        )
                    )
                )
            }
        } else if (carouselMedia != null && carouselMedia.length() > 0) {
            for (i in 0 until carouselMedia.length()) {
                val node = carouselMedia.optJSONObject(i) ?: continue
                val slide = buildSlideFromV1Node(node, authorHandle, parsedUrl.shortcode, i) ?: continue
                slides.add(slide)
            }
        } else {
            val videoUrl = extractVideoFromNode(media)
            val isVideo = media.optBoolean("is_video", false) || videoUrl != null
            val url = if (isVideo && videoUrl != null) videoUrl else displayUrl
            if (!url.isNullOrBlank()) {
                val dims = media.optJSONObject("dimensions")
                slides.add(
                    ResolvedMediaSlide(
                        index = 0,
                        url = url,
                        thumbnailUrl = displayUrl,
                        isVideo = isVideo && videoUrl != null,
                        durationMs = (media.optDouble("video_duration", 0.0) * 1000.0).toLong().coerceAtLeast(0L),
                        width = dims?.optInt("width", 0) ?: 0,
                        height = dims?.optInt("height", 0) ?: 0,
                        suggestedFilename = InstagramUrlValidator.sanitizeFilename(
                            "${authorHandle}_${parsedUrl.shortcode}",
                            if (isVideo && videoUrl != null) "mp4" else "jpg"
                        )
                    )
                )
            }
        }

        if (slides.isEmpty()) return null

        val type = when {
            slides.size > 1 -> MediaPostType.CAROUSEL
            (parsedUrl.kindHint == "reel" || media.optString("product_type") == "clips") && slides.first().isVideo -> MediaPostType.REEL
            slides.first().isVideo -> MediaPostType.VIDEO
            else -> MediaPostType.IMAGE
        }

        return ResolvedMediaPost(
            shortcode = parsedUrl.shortcode,
            sourceUrl = parsedUrl.canonicalUrl,
            authorHandle = authorHandle,
            authorDisplayName = authorFullName,
            caption = caption,
            mediaType = type,
            thumbnailUrl = displayUrl ?: slides.firstOrNull()?.thumbnailUrl,
            slides = slides,
            extractorUsed = source
        )
    }

    private fun parseV1MediaItem(
        item: JSONObject,
        parsedUrl: ParsedInstagramUrl,
        source: ExtractorSource
    ): ResolvedMediaPost? {
        val user = item.optJSONObject("user")
        val handle = user?.optString("username").orEmpty().ifBlank { "instagram_creator" }
        val fullName = user?.optString("full_name")?.ifBlank { null }
        val caption = item.optJSONObject("caption")?.optString("text").orEmpty()
        val thumb = extractBestImageFromVersions(item).ifBlank { null }

        val slides = mutableListOf<ResolvedMediaSlide>()
        val carousel = item.optJSONArray("carousel_media")
        if (carousel != null && carousel.length() > 0) {
            for (i in 0 until carousel.length()) {
                val node = carousel.optJSONObject(i) ?: continue
                buildSlideFromV1Node(node, handle, parsedUrl.shortcode, i)?.let(slides::add)
            }
        } else {
            buildSlideFromV1Node(item, handle, parsedUrl.shortcode, 0)?.let(slides::add)
        }

        if (slides.isEmpty()) return null

        val type = when {
            slides.size > 1 -> MediaPostType.CAROUSEL
            parsedUrl.kindHint == "reel" && slides.first().isVideo -> MediaPostType.REEL
            slides.first().isVideo -> MediaPostType.VIDEO
            else -> MediaPostType.IMAGE
        }

        return ResolvedMediaPost(
            shortcode = parsedUrl.shortcode,
            sourceUrl = parsedUrl.canonicalUrl,
            authorHandle = handle,
            authorDisplayName = fullName,
            caption = caption,
            mediaType = type,
            thumbnailUrl = thumb ?: slides.firstOrNull()?.thumbnailUrl,
            slides = slides,
            extractorUsed = source
        )
    }

    private fun buildSlideFromV1Node(
        node: JSONObject,
        handle: String,
        shortcode: String,
        index: Int
    ): ResolvedMediaSlide? {
        val videoUrl = extractVideoFromNode(node)
        val imageUrl = extractBestImageFromVersions(node).ifBlank { null }
        val isVideo = videoUrl != null
        val url = videoUrl ?: imageUrl ?: return null
        val suffix = if (index > 0) "_${index + 1}" else ""
        return ResolvedMediaSlide(
            index = index,
            url = url,
            thumbnailUrl = imageUrl,
            isVideo = isVideo,
            durationMs = (node.optDouble("video_duration", 0.0) * 1000.0).toLong().coerceAtLeast(0L),
            width = node.optInt("original_width", 0),
            height = node.optInt("original_height", 0),
            suggestedFilename = InstagramUrlValidator.sanitizeFilename(
                "${handle}_${shortcode}$suffix",
                if (isVideo) "mp4" else "jpg"
            )
        )
    }

    private fun extractVideoFromNode(node: JSONObject): String? {
        val direct = node.optString("video_url").ifBlank { null }
        if (direct != null) return direct
        val versions = node.optJSONArray("video_versions")
        if (versions != null && versions.length() > 0) {
            var bestUrl: String? = null
            var bestArea = -1
            for (i in 0 until versions.length()) {
                val obj = versions.optJSONObject(i) ?: continue
                val url = obj.optString("url").ifBlank { continue }
                val area = obj.optInt("width", 0) * obj.optInt("height", 0)
                if (area > bestArea || bestUrl == null) {
                    bestArea = area
                    bestUrl = url
                }
            }
            return bestUrl
        }
        return null
    }

    private fun extractBestImageFromVersions(node: JSONObject): String {
        val candidates = node.optJSONObject("image_versions2")?.optJSONArray("candidates")
        if (candidates != null && candidates.length() > 0) {
            var bestUrl = ""
            var bestArea = -1
            for (i in 0 until candidates.length()) {
                val obj = candidates.optJSONObject(i) ?: continue
                val url = obj.optString("url").ifBlank { continue }
                val area = obj.optInt("width", 0) * obj.optInt("height", 0)
                if (area > bestArea || bestUrl.isEmpty()) {
                    bestArea = area
                    bestUrl = url
                }
            }
            if (bestUrl.isNotEmpty()) return bestUrl
        }
        return node.optString("display_url")
    }

    private fun extractMetaContent(html: String, property: String): String? {
        val p1 = Regex("""<meta[^>]+property=["']${Regex.escape(property)}["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        val p2 = Regex("""<meta[^>]+content=["']([^"']+)["'][^>]+property=["']${Regex.escape(property)}["']""", RegexOption.IGNORE_CASE)
        val raw = p1.find(html)?.groupValues?.get(1) ?: p2.find(html)?.groupValues?.get(1)
        return raw?.let(::decodeHtmlEntities)?.takeIf { it.isNotBlank() }
    }

    private fun extractEscapedJsonField(html: String, fieldName: String): String? {
        val regex = Regex(""""$fieldName"\s*:\s*"(https?:[^"]+)"""")
        val raw = regex.find(html)?.groupValues?.get(1) ?: return null
        return unescapeJsonString(raw).takeIf { it.startsWith("http") }
    }

    private fun extractBalancedJsonObject(source: String, startFrom: Int): String? {
        val openIdx = source.indexOf('{', startFrom)
        if (openIdx < 0) return null
        var depth = 0
        var inString = false
        var escaped = false
        for (i in openIdx until source.length.coerceAtMost(openIdx + 700_000)) {
            val ch = source[i]
            if (escaped) {
                escaped = false
                continue
            }
            if (ch == '\\' && inString) {
                escaped = true
                continue
            }
            if (ch == '"') {
                inString = !inString
                continue
            }
            if (!inString) {
                if (ch == '{') depth++
                else if (ch == '}') {
                    depth--
                    if (depth == 0) return source.substring(openIdx, i + 1)
                }
            }
        }
        return null
    }

    private fun extractContextJsonObject(html: String): JSONObject? {
        val marker = "\"contextJSON\":"
        val idx = html.indexOf(marker)
        if (idx < 0) return null
        val quoteStart = html.indexOf('"', idx + marker.length)
        if (quoteStart < 0) return null
        var i = quoteStart + 1
        var escaped = false
        while (i < html.length) {
            val ch = html[i]
            if (escaped) {
                escaped = false
            } else if (ch == '\\') {
                escaped = true
            } else if (ch == '"') {
                val literal = html.substring(quoteStart, i + 1)
                return runCatching {
                    val decoded = JSONObject("{\"v\":$literal}").getString("v")
                    JSONObject(decoded)
                }.getOrNull()
            }
            i++
        }
        return null
    }

    private fun unescapeJsonString(raw: String): String {
        return raw
            .replace("""\/""", "/")
            .replace("""\\u0026""", "&")
            .replace("""\u0026""", "&")
            .replace("""\\u0025""", "%")
            .replace("""\u0025""", "%")
            .replace("""\\u003d""", "=")
            .replace("""\u003d""", "=")
            .replace("""\\u002F""", "/")
            .replace("""\u002F""", "/")
            .replace("""\\u002f""", "/")
            .replace("""\u002f""", "/")
            .replace("""\\""", "\\")
            .replace("""\"""", "\"")
            .replace("""\n""", "\n")
    }

    private fun decodeHtmlEntities(input: String): String {
        return input
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#x27;", "'")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&#064;", "@")
    }

    private fun isLikelyImageUrl(url: String): Boolean {
        val pathOnly = url.substringBefore('?').substringBefore('#').lowercase()
        return pathOnly.endsWith(".jpg") || pathOnly.endsWith(".jpeg") ||
            pathOnly.endsWith(".webp") || pathOnly.endsWith(".png")
    }

    private fun parseAuthorFromMeta(title: String, description: String): String {
        val descHandle = Regex("""-\s*([A-Za-z0-9._]+)\s+on\s+""").find(description)?.groupValues?.get(1)
        if (!descHandle.isNullOrBlank()) return descHandle
        val titleHandle = Regex("""@([A-Za-z0-9._]+)""").find(title)?.groupValues?.get(1)
        if (!titleHandle.isNullOrBlank()) return titleHandle
        return "instagram_creator"
    }

    private fun parseCaptionFromMeta(description: String): String {
        val quoted = Regex(""":\s*"(.+)"\.?$""", RegexOption.DOT_MATCHES_ALL).find(description)?.groupValues?.get(1)
        return (quoted ?: description).trim()
    }

    private class HttpStatusException(val code: Int) : Exception("HTTP $code")

    companion object {
        private const val IG_APP_ID = "936619743392459"
        private val GRAPHQL_TARGETS = listOf(
            "https://www.instagram.com/graphql/query" to "8845758582119845",
            "https://www.instagram.com/api/graphql" to "8845758582119845",
            "https://www.instagram.com/api/graphql" to "10015901848480474",
            "https://www.instagram.com/graphql/query" to "10015901848480474"
        )
        private const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        private const val CRAWLER_USER_AGENT =
            "facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)"

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }
}
