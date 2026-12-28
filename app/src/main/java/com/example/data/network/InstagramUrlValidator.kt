package com.example.data.network

import java.net.URI

data class ParsedInstagramUrl(
    val canonicalUrl: String,
    val shortcode: String,
    val kindHint: String // "reel", "p", "tv"
)

object InstagramUrlValidator {

    private val urlInTextRegex = Regex(
        pattern = """https?://(?:www\.|m\.)?instagram\.com/(?:share/)?(reel|reels|p|tv)/([A-Za-z0-9_-]+)/?[^\s]*""",
        option = RegexOption.IGNORE_CASE
    )

    private val shareOnlyRegex = Regex(
        pattern = """https?://(?:www\.|m\.)?instagram\.com/(?:[A-Za-z0-9._-]+/)?(reel|reels|p|tv)/([A-Za-z0-9_-]+)""",
        option = RegexOption.IGNORE_CASE
    )

    private val profileUrlInTextRegex = Regex(
        pattern = """https?://(?:www\.|m\.)?instagram\.com/([A-Za-z0-9._]{1,30})/?(?:\?[^\s]*)?(?=$|[\s#])""",
        option = RegexOption.IGNORE_CASE
    )

    private val profileBareRegex = Regex(
        pattern = """^(?:https?://)?(?:www\.|m\.)?instagram\.com/([A-Za-z0-9._]{1,30})/?(?:\?[^\s]*)?$""",
        option = RegexOption.IGNORE_CASE
    )

    private val handleOnlyRegex = Regex("""^@([A-Za-z0-9._]{1,30})$""")

    private val storiesRegex = Regex(
        pattern = """https?://(?:www\.|m\.)?instagram\.com/stories/""",
        option = RegexOption.IGNORE_CASE
    )

    private val reservedPaths = setOf(
        "p", "reel", "reels", "tv", "stories", "explore", "accounts",
        "direct", "share", "about", "legal", "developer", "directory",
        "topics", "tags", "locations", "challenge", "privacy", "terms",
        "emails", "web", "graphql", "api", "oauth", "lite", "press"
    )

    fun isStoryUrl(raw: String): Boolean = storiesRegex.containsMatchIn(raw)

    fun extractFirstInstagramUrl(text: String): String? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        val postMatch = urlInTextRegex.find(trimmed) ?: shareOnlyRegex.find(trimmed)
        if (postMatch != null) return postMatch.value

        val profileMatch = profileUrlInTextRegex.find(trimmed)
        if (profileMatch != null) {
            val candidate = profileMatch.groupValues[1].lowercase()
            if (candidate !in reservedPaths) return profileMatch.value
        }
        return null
    }

    fun parse(rawInput: String): ParsedInstagramUrl? {
        val candidate = extractFirstInstagramUrl(rawInput) ?: rawInput.trim()
        if (candidate.isEmpty() || isStoryUrl(candidate)) return null

        val match = shareOnlyRegex.find(candidate) ?: return null
        val rawKind = match.groupValues[1].lowercase()
        val kind = if (rawKind == "reels") "reel" else rawKind
        val shortcode = match.groupValues[2]
        if (shortcode.length < 5) return null

        val canonical = "https://www.instagram.com/$kind/$shortcode/"
        return ParsedInstagramUrl(
            canonicalUrl = canonical,
            shortcode = shortcode,
            kindHint = kind
        )
    }

    /**
     * Parses an Instagram profile URL or @handle into a clean lowercase username.
     * Returns null for post/reel/story/reserved paths.
     */
    fun parseProfileUsername(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty() || isStoryUrl(trimmed)) return null

        // If it's a post/reel/tv link, it is NOT a profile link.
        if (shareOnlyRegex.containsMatchIn(trimmed)) return null

        handleOnlyRegex.find(trimmed)?.let { match ->
            val username = match.groupValues[1].lowercase()
            return username.takeIf { it !in reservedPaths && !it.endsWith(".") }
        }

        val urlMatch = profileBareRegex.find(trimmed)
            ?: profileUrlInTextRegex.find(trimmed)
            ?: return null
        val username = urlMatch.groupValues[1].lowercase()
        if (username in reservedPaths || username.startsWith(".") || username.endsWith(".")) {
            return null
        }
        // Avoid trailing path segments like /username/following/ or /username/tagged/
        val after = trimmed.substring(urlMatch.range.first + urlMatch.value.length).trim()
        if (after.startsWith("/")) return null
        return username
    }

    fun isProfileUrl(rawInput: String): Boolean = parseProfileUsername(rawInput) != null

    fun canonicalProfileUrl(username: String): String {
        val clean = username.trim().removePrefix("@").lowercase()
        return "https://www.instagram.com/$clean/"
    }

    fun isValidApiBaseUrl(rawUrl: String): Boolean {
        val cleaned = rawUrl.trim()
        if (cleaned.isEmpty()) return false
        return try {
            val uri = URI(cleaned)
            val scheme = uri.scheme?.lowercase()
            scheme == "https" && !uri.host.isNullOrBlank()
        } catch (_: Exception) {
            false
        }
    }

    fun normalizeApiBaseUrl(rawUrl: String): String {
        return rawUrl.trim().trimEnd('/')
    }

    fun sanitizeFilename(base: String, ext: String): String {
        val safeBase = base
            .replace(Regex("""[^A-Za-z0-9._-]+"""), "_")
            .trim('_')
            .take(64)
            .ifBlank { "reelvault_${System.currentTimeMillis()}" }
        val cleanExt = ext.trimStart('.').lowercase().ifBlank { "mp4" }
        return if (safeBase.lowercase().endsWith(".$cleanExt")) safeBase else "$safeBase.$cleanExt"
    }
}
