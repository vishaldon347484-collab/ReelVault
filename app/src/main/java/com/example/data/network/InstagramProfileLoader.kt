package com.example.data.network

import com.example.data.local.PreferencesRepository
import com.example.data.model.ExtractionErrorType
import com.example.data.model.LoadedInstagramProfile
import com.example.data.model.ProfileLoadResult
import com.example.data.model.ProfilePostItem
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
 * Loads public Instagram profiles and their recent media grid for batch downloading.
 * Strategies:
 * 1) Optional custom self-hosted API endpoint (GET {baseUrl}/api/profile?username=...)
 * 2) Instagram web_profile_info API (i.instagram.com/api/v1/users/web_profile_info/)
 * 3) Direct profile HTML page fallback parsing embedded user JSON
 *
 * Supports pagination via GraphQL user timeline query when end_cursor is returned.
 */
class InstagramProfileLoader(
    private val preferencesRepository: PreferencesRepository,
    private val httpClient: OkHttpClient = defaultClient()
) {

    suspend fun loadProfile(rawUsername: String): ProfileLoadResult = withContext(Dispatchers.IO) {
        val username = rawUsername.trim().removePrefix("@").lowercase()
        if (username.isBlank()) {
            return@withContext ProfileLoadResult.Failure(
                type = ExtractionErrorType.INVALID_URL,
                message = "Enter a valid Instagram profile link or @username.",
                canTryCustomApi = false
            )
        }

        val prefs = preferencesRepository.current()
        val hasCustomApi = InstagramUrlValidator.isValidApiBaseUrl(prefs.customApiBaseUrl)

        var sawRateLimit = false
        var sawNotFound = false
        var hadNetworkError = false

        // Strategy 1: Optional custom API /api/profile endpoint if configured
        if (hasCustomApi) {
            try {
                val base = InstagramUrlValidator.normalizeApiBaseUrl(prefs.customApiBaseUrl)
                val encoded = URLEncoder.encode(username, Charsets.UTF_8.name())
                val request = Request.Builder()
                    .url("$base/api/profile?username=$encoded")
                    .header("Accept", "application/json")
                    .header("User-Agent", "ReelVault-Android/1.0")
                    .get()
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val body = response.body?.string().orEmpty()
                        parseProfileInfoJson(body, username)?.let {
                            return@withContext ProfileLoadResult.Success(it)
                        }
                    }
                }
            } catch (_: Exception) {
                // Fall through to native profile fetch
            }
        }

        // Strategy 2: Official web client endpoint web_profile_info
        for (url in listOf(
            "https://i.instagram.com/api/v1/users/web_profile_info/?username=$username",
            "https://www.instagram.com/api/v1/users/web_profile_info/?username=$username"
        )) {
            try {
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", DESKTOP_USER_AGENT)
                    .header("Accept", "application/json")
                    .header("Accept-Language", "en-US,en;q=0.9")
                    .header("X-IG-App-ID", IG_APP_ID)
                    .header("X-ASBD-ID", "129477")
                    .header("Referer", "https://www.instagram.com/$username/")
                    .get()
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    when (response.code) {
                        429 -> sawRateLimit = true
                        404 -> sawNotFound = true
                        in 200..299 -> {
                            val body = response.body?.string().orEmpty()
                            parseProfileInfoJson(body, username)?.let { profile ->
                                return@withContext ProfileLoadResult.Success(profile)
                            }
                        }
                    }
                }
            } catch (_: IOException) {
                hadNetworkError = true
            } catch (_: Exception) {
                // Fall through
            }
        }

        // Strategy 3: Profile embed page with crawler UA (bypasses login wall & returns contextJSON + graphql_media)
        var embedProfile: LoadedInstagramProfile? = null
        try {
            val request = Request.Builder()
                .url("https://www.instagram.com/$username/embed/")
                .header("User-Agent", CRAWLER_USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "en-US,en;q=0.9")
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                when (response.code) {
                    429 -> sawRateLimit = true
                    404 -> sawNotFound = true
                    in 200..299 -> {
                        val html = response.body?.string().orEmpty()
                        embedProfile = parseProfileEmbedHtml(html, username)
                    }
                }
            }
        } catch (_: IOException) {
            hadNetworkError = true
        } catch (_: Exception) {
            // Fall through
        }

        if (embedProfile != null) {
            val enriched = enrichProfileWithMeta(embedProfile!!, username)
            return@withContext ProfileLoadResult.Success(enriched)
        }

        // Strategy 4: Direct profile HTML embedded JSON fallback
        try {
            val request = Request.Builder()
                .url("https://www.instagram.com/$username/")
                .header("User-Agent", DESKTOP_USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "en-US,en;q=0.9")
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                when (response.code) {
                    429 -> sawRateLimit = true
                    404 -> sawNotFound = true
                    in 200..299 -> {
                        val html = response.body?.string().orEmpty()
                        parseProfileFromHtml(html, username)?.let { profile ->
                            return@withContext ProfileLoadResult.Success(profile)
                        }
                    }
                }
            }
        } catch (_: IOException) {
            hadNetworkError = true
        } catch (_: Exception) {
            // Fall through
        }

        when {
            sawNotFound -> ProfileLoadResult.Failure(
                type = ExtractionErrorType.PRIVATE_OR_UNAVAILABLE,
                message = "Profile @$username was not found. Double-check the username and ensure the account is public.",
                canTryCustomApi = false
            )
            sawRateLimit -> ProfileLoadResult.Failure(
                type = ExtractionErrorType.RATE_LIMITED,
                message = "Instagram temporarily rate-limited profile loading. Retry shortly or use a self-hosted API server.",
                canTryCustomApi = true
            )
            hadNetworkError -> ProfileLoadResult.Failure(
                type = ExtractionErrorType.NETWORK_ERROR,
                message = "Unable to reach Instagram. Check your connection and try again.",
                canTryCustomApi = false
            )
            else -> ProfileLoadResult.Failure(
                type = ExtractionErrorType.PARSE_FAILED,
                message = "Instagram blocked unauthenticated profile browsing for @$username on this network. Paste an individual post/carousel link or connect a self-hosted API in Settings.",
                canTryCustomApi = true
            )
        }
    }

    suspend fun loadMorePosts(
        existing: LoadedInstagramProfile
    ): Result<LoadedInstagramProfile> = withContext(Dispatchers.IO) {
        val cursor = existing.endCursor
        if (!existing.hasNextPage || cursor.isNullOrBlank() || existing.userId.isBlank()) {
            return@withContext Result.success(existing.copy(hasNextPage = false))
        }

        try {
            val variables = JSONObject().apply {
                put("id", existing.userId)
                put("first", 12)
                put("after", cursor)
            }.toString()
            val encodedVars = URLEncoder.encode(variables, Charsets.UTF_8.name())
            val url = "https://www.instagram.com/graphql/query/?query_hash=$TIMELINE_QUERY_HASH&variables=$encodedVars"

            val request = Request.Builder()
                .url(url)
                .header("User-Agent", DESKTOP_USER_AGENT)
                .header("Accept", "application/json")
                .header("X-IG-App-ID", IG_APP_ID)
                .header("Referer", "https://www.instagram.com/${existing.username}/")
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IOException("Instagram returned HTTP ${response.code}"))
                }
                val body = response.body?.string().orEmpty()
                val root = JSONObject(body)
                val timeline = root.optJSONObject("data")
                    ?.optJSONObject("user")
                    ?.optJSONObject("edge_owner_to_timeline_media")
                    ?: return@withContext Result.failure(IllegalStateException("No timeline data returned."))

                val newPosts = parseTimelineEdges(timeline.optJSONArray("edges"), existing.username)
                val pageInfo = timeline.optJSONObject("page_info")
                val hasNext = pageInfo?.optBoolean("has_next_page", false) ?: false
                val nextCursor = pageInfo?.optString("end_cursor")?.ifBlank { null }

                val merged = (existing.posts + newPosts).distinctBy { it.shortcode }
                Result.success(
                    existing.copy(
                        posts = merged,
                        hasNextPage = hasNext,
                        endCursor = nextCursor
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    internal fun parseProfileInfoJson(
        rawJson: String,
        fallbackUsername: String
    ): LoadedInstagramProfile? {
        if (rawJson.isBlank() || !rawJson.trimStart().startsWith("{")) return null
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return null
        val user = root.optJSONObject("data")?.optJSONObject("user")
            ?: root.optJSONObject("user")
            ?: root.optJSONObject("data")
            ?: return null

        val username = user.optString("username").ifBlank { fallbackUsername }
        val userId = user.optString("id")
        val fullName = user.optString("full_name").ifBlank { username }
        val bio = user.optString("biography")
        val avatarUrl = user.optString("profile_pic_url_hd")
            .ifBlank { user.optString("profile_pic_url") }
            .ifBlank { null }
        val isVerified = user.optBoolean("is_verified", false)
        val isPrivate = user.optBoolean("is_private", false)

        val followers = user.optJSONObject("edge_followed_by")?.optLong("count", 0L)
            ?: user.optLong("follower_count", 0L)
        val following = user.optJSONObject("edge_follow")?.optLong("count", 0L)
            ?: user.optLong("following_count", 0L)
        val timeline = user.optJSONObject("edge_owner_to_timeline_media")
        val postsCount = timeline?.optLong("count", 0L)
            ?: user.optLong("media_count", 0L)

        val pageInfo = timeline?.optJSONObject("page_info")
        val hasNext = pageInfo?.optBoolean("has_next_page", false) ?: false
        val endCursor = pageInfo?.optString("end_cursor")?.ifBlank { null }

        val posts = if (timeline != null) {
            parseTimelineEdges(timeline.optJSONArray("edges"), username)
        } else {
            parseDirectPostsArray(user.optJSONArray("posts"), username)
        }

        return LoadedInstagramProfile(
            username = username,
            fullName = fullName,
            bio = bio,
            avatarUrl = avatarUrl,
            userId = userId,
            isVerified = isVerified,
            isPrivate = isPrivate,
            followersCount = followers,
            followingCount = following,
            postsCount = postsCount,
            posts = posts,
            hasNextPage = hasNext,
            endCursor = endCursor
        )
    }

    internal fun parseProfileFromHtml(
        html: String,
        fallbackUsername: String
    ): LoadedInstagramProfile? {
        if (html.isBlank()) return null

        val marker = "\"edge_owner_to_timeline_media\":"
        val idx = html.indexOf(marker)
        if (idx >= 0) {
            val timelineSlice = extractBalancedJsonObject(html, idx + marker.length)
            if (timelineSlice != null) {
                runCatching {
                    val timeline = JSONObject(timelineSlice)
                    val posts = parseTimelineEdges(timeline.optJSONArray("edges"), fallbackUsername)
                    if (posts.isNotEmpty()) {
                        val pageInfo = timeline.optJSONObject("page_info")
                        val ogImg = extractMetaContent(html, "og:image")
                        val ogTitle = extractMetaContent(html, "og:title").orEmpty()
                        val ogDesc = extractMetaContent(html, "og:description").orEmpty()
                        return LoadedInstagramProfile(
                            username = fallbackUsername,
                            fullName = ogTitle.substringBefore("(@").trim().ifBlank { fallbackUsername },
                            bio = ogDesc,
                            avatarUrl = ogImg,
                            userId = "",
                            isVerified = false,
                            isPrivate = false,
                            followersCount = 0L,
                            followingCount = 0L,
                            postsCount = timeline.optLong("count", posts.size.toLong()),
                            posts = posts,
                            hasNextPage = pageInfo?.optBoolean("has_next_page", false) ?: false,
                            endCursor = pageInfo?.optString("end_cursor")?.ifBlank { null }
                        )
                    }
                }
            }
        }
        return null
    }

    internal fun parseProfileEmbedHtml(
        html: String,
        fallbackUsername: String
    ): LoadedInstagramProfile? {
        if (html.isBlank()) return null
        val contextRoot = extractContextJsonObject(html) ?: return null
        val ctx = contextRoot.optJSONObject("context") ?: return null

        val username = ctx.optString("username").ifBlank { fallbackUsername }
        val fullName = ctx.optString("full_name").ifBlank { username }
        val userId = ctx.optString("owner_id").ifBlank { ctx.optString("id") }
        val avatarUrl = ctx.optString("profile_pic_url").ifBlank { null }
        val isVerified = ctx.optBoolean("is_verified", false) || ctx.optBoolean("verified", false)
        val followers = ctx.optLong("followers_count", 0L)
        val postsCount = ctx.optLong("posts_count", 0L)

        val graphqlMedia = ctx.optJSONArray("graphql_media")
        val posts = mutableListOf<ProfilePostItem>()
        if (graphqlMedia != null) {
            for (i in 0 until graphqlMedia.length()) {
                val entry = graphqlMedia.optJSONObject(i) ?: continue
                val node = entry.optJSONObject("shortcode_media") ?: entry
                parseMediaNode(node, username)?.let(posts::add)
            }
        }

        if (posts.isEmpty() && postsCount == 0L && followers == 0L) return null

        return LoadedInstagramProfile(
            username = username,
            fullName = fullName,
            bio = ctx.optString("biography"),
            avatarUrl = avatarUrl,
            userId = userId,
            isVerified = isVerified,
            isPrivate = ctx.optBoolean("is_private", false),
            followersCount = followers,
            followingCount = ctx.optLong("following_count", 0L),
            postsCount = if (postsCount > 0L) postsCount else posts.size.toLong(),
            posts = posts,
            hasNextPage = false,
            endCursor = null
        )
    }

    private fun enrichProfileWithMeta(
        profile: LoadedInstagramProfile,
        username: String
    ): LoadedInstagramProfile {
        if (profile.followingCount > 0L && profile.avatarUrl?.contains("s150x150") == false) {
            return profile
        }
        return try {
            val request = Request.Builder()
                .url("https://www.instagram.com/$username/")
                .header("User-Agent", TWITTER_BOT_USER_AGENT)
                .header("Accept", "text/html")
                .get()
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use profile
                val html = response.body?.string().orEmpty()
                val ogDesc = extractMetaContent(html, "og:description").orEmpty()
                val ogImage = extractMetaContent(html, "og:image")
                val counts = parseMetaCounts(ogDesc)
                profile.copy(
                    followersCount = if (profile.followersCount > 0L) profile.followersCount else counts.followers,
                    followingCount = if (profile.followingCount > 0L) profile.followingCount else counts.following,
                    postsCount = if (profile.postsCount > 0L) profile.postsCount else counts.posts,
                    avatarUrl = if (!ogImage.isNullOrBlank() && !ogImage.contains("s150x150")) ogImage else profile.avatarUrl
                )
            }
        } catch (_: Exception) {
            profile
        }
    }

    private data class MetaCounts(val followers: Long = 0L, val following: Long = 0L, val posts: Long = 0L)

    private fun parseMetaCounts(desc: String): MetaCounts {
        fun parseNumber(token: String?): Long {
            if (token.isNullOrBlank()) return 0L
            val clean = token.replace(",", "").trim().uppercase()
            val multiplier = when {
                clean.endsWith("B") -> 1_000_000_000.0
                clean.endsWith("M") -> 1_000_000.0
                clean.endsWith("K") -> 1_000.0
                else -> 1.0
            }
            val num = clean.trimEnd('K', 'M', 'B').toDoubleOrNull() ?: return 0L
            return (num * multiplier).toLong()
        }
        val followers = Regex("""([\d.,]+[KMB]?)\s+Followers""", RegexOption.IGNORE_CASE).find(desc)?.groupValues?.get(1)
        val following = Regex("""([\d.,]+[KMB]?)\s+Following""", RegexOption.IGNORE_CASE).find(desc)?.groupValues?.get(1)
        val posts = Regex("""([\d.,]+[KMB]?)\s+Posts""", RegexOption.IGNORE_CASE).find(desc)?.groupValues?.get(1)
        return MetaCounts(
            followers = parseNumber(followers),
            following = parseNumber(following),
            posts = parseNumber(posts)
        )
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

    private fun parseTimelineEdges(edges: JSONArray?, username: String): List<ProfilePostItem> {
        if (edges == null || edges.length() == 0) return emptyList()
        val result = mutableListOf<ProfilePostItem>()
        for (i in 0 until edges.length()) {
            val node = edges.optJSONObject(i)?.optJSONObject("node") ?: continue
            parseMediaNode(node, username)?.let(result::add)
        }
        return result
    }

    private fun parseMediaNode(node: JSONObject, username: String): ProfilePostItem? {
        val shortcode = node.optString("shortcode").ifBlank { return null }
        val typeName = node.optString("__typename")
        val isVideo = node.optBoolean("is_video", false) || typeName == "GraphVideo"
        val sidecarEdges = node.optJSONObject("edge_sidecar_to_children")?.optJSONArray("edges")
        val isCarousel = typeName == "GraphSidecar" || (sidecarEdges != null && sidecarEdges.length() > 1)
        val thumbnail = extractBestDisplayResource(node)
            ?: node.optString("display_url").ifBlank { node.optString("thumbnail_src") }.ifBlank { null }
        val caption = node.optJSONObject("edge_media_to_caption")
            ?.optJSONArray("edges")
            ?.optJSONObject(0)
            ?.optJSONObject("node")
            ?.optString("text")
            .orEmpty()

        val directSlides = mutableListOf<ResolvedMediaSlide>()
        if (sidecarEdges != null && sidecarEdges.length() > 0) {
            for (s in 0 until sidecarEdges.length()) {
                val sNode = sidecarEdges.optJSONObject(s)?.optJSONObject("node") ?: continue
                val sVideoUrl = sNode.optString("video_url").ifBlank { null }
                val sDisplayUrl = extractBestDisplayResource(sNode)
                    ?: sNode.optString("display_url").ifBlank { null }
                val sIsVideo = sNode.optBoolean("is_video", false) && sVideoUrl != null
                val sUrl = if (sIsVideo) sVideoUrl else (sDisplayUrl ?: continue)
                directSlides.add(
                    ResolvedMediaSlide(
                        index = s,
                        url = sUrl,
                        thumbnailUrl = sDisplayUrl ?: sUrl,
                        isVideo = sIsVideo,
                        durationMs = (sNode.optDouble("video_duration", 0.0) * 1000.0).toLong().coerceAtLeast(0L),
                        suggestedFilename = InstagramUrlValidator.sanitizeFilename(
                            "${username}_${shortcode}_${s + 1}",
                            if (sIsVideo) "mp4" else "jpg"
                        )
                    )
                )
            }
        } else {
            val singleVideoUrl = node.optString("video_url").ifBlank { null }
            if (isVideo && singleVideoUrl != null) {
                directSlides.add(
                    ResolvedMediaSlide(
                        index = 0,
                        url = singleVideoUrl,
                        thumbnailUrl = thumbnail,
                        isVideo = true,
                        durationMs = (node.optDouble("video_duration", 0.0) * 1000.0).toLong().coerceAtLeast(0L),
                        suggestedFilename = InstagramUrlValidator.sanitizeFilename("${username}_$shortcode", "mp4")
                    )
                )
            } else if (!isVideo && !isCarousel && thumbnail != null) {
                directSlides.add(
                    ResolvedMediaSlide(
                        index = 0,
                        url = thumbnail,
                        thumbnailUrl = thumbnail,
                        isVideo = false,
                        suggestedFilename = InstagramUrlValidator.sanitizeFilename("${username}_$shortcode", "jpg")
                    )
                )
            }
        }

        val carouselCount = when {
            directSlides.isNotEmpty() -> directSlides.size
            sidecarEdges != null && sidecarEdges.length() > 0 -> sidecarEdges.length()
            isCarousel -> 2
            else -> 1
        }

        val postKind = if (isVideo && !isCarousel) "reel" else "p"
        return ProfilePostItem(
            shortcode = shortcode,
            postUrl = "https://www.instagram.com/$postKind/$shortcode/",
            thumbnailUrl = thumbnail,
            caption = caption,
            isVideo = isVideo,
            isCarousel = isCarousel,
            carouselCount = carouselCount,
            directSlides = directSlides,
            authorHandle = username
        )
    }

    private fun extractBestDisplayResource(node: JSONObject): String? {
        val resources = node.optJSONArray("display_resources") ?: return null
        var bestUrl: String? = null
        var bestWidth = -1
        for (i in 0 until resources.length()) {
            val obj = resources.optJSONObject(i) ?: continue
            val src = obj.optString("src").ifBlank { continue }
            val w = obj.optInt("config_width", 0)
            if (w > bestWidth || bestUrl == null) {
                bestWidth = w
                bestUrl = src
            }
        }
        return bestUrl
    }

    private fun parseDirectPostsArray(posts: JSONArray?, username: String): List<ProfilePostItem> {
        if (posts == null || posts.length() == 0) return emptyList()
        val result = mutableListOf<ProfilePostItem>()
        for (i in 0 until posts.length()) {
            val obj = posts.optJSONObject(i) ?: continue
            val shortcode = obj.optString("shortcode").ifBlank { "post_$i" }
            val postUrl = obj.optString("postUrl").ifBlank { "https://www.instagram.com/p/$shortcode/" }
            val thumb = obj.optString("thumbnailUrl").ifBlank { obj.optString("displayUrl") }.ifBlank { null }
            val isVideo = obj.optBoolean("isVideo", false)
            val isCarousel = obj.optBoolean("isCarousel", false)
            result.add(
                ProfilePostItem(
                    shortcode = shortcode,
                    postUrl = postUrl,
                    thumbnailUrl = thumb,
                    caption = obj.optString("caption"),
                    isVideo = isVideo,
                    isCarousel = isCarousel,
                    carouselCount = obj.optInt("carouselCount", if (isCarousel) 2 else 1),
                    authorHandle = username
                )
            )
        }
        return result
    }

    private fun extractMetaContent(html: String, property: String): String? {
        val p1 = Regex("""<meta[^>]+property=["']${Regex.escape(property)}["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        return p1.find(html)?.groupValues?.get(1)
            ?.replace("&amp;", "&")
            ?.replace("&quot;", "\"")
            ?.replace("&#x27;", "'")
            ?.takeIf { it.isNotBlank() }
    }

    private fun extractBalancedJsonObject(source: String, startFrom: Int): String? {
        val openIdx = source.indexOf('{', startFrom)
        if (openIdx < 0) return null
        var depth = 0
        var inString = false
        var escaped = false
        for (i in openIdx until source.length.coerceAtMost(openIdx + 800_000)) {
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

    companion object {
        private const val IG_APP_ID = "936619743392459"
        private const val TIMELINE_QUERY_HASH = "e769aa130647d2354c40ea6a439bfc08"
        private const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        private const val CRAWLER_USER_AGENT =
            "facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)"
        private const val TWITTER_BOT_USER_AGENT = "Twitterbot/1.0"

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }
}
