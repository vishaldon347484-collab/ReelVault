package com.example.data.model

enum class ExtractionMode(val label: String, val subtitle: String) {
    AUTO(
        label = "Auto Fallback",
        subtitle = "Try custom API first, then built-in parser"
    ),
    BUILTIN_ONLY(
        label = "Built-in Parser",
        subtitle = "Parse public Instagram links directly on-device"
    ),
    SELF_HOSTED_ONLY(
        label = "Self-Hosted API",
        subtitle = "Use only your riad-azz /api/video server"
    )
}

enum class MediaPostType(val label: String) {
    REEL("Reel"),
    VIDEO("Video Post"),
    IMAGE("Photo Post"),
    CAROUSEL("Carousel")
}

enum class MediaKind(val label: String) {
    VIDEO("Video"),
    IMAGE("Image"),
    AUDIO("Audio"),
    THUMBNAIL("Cover")
}

enum class DownloadStatus(val label: String) {
    QUEUED("Queued"),
    DOWNLOADING("Downloading"),
    EXTRACTING_AUDIO("Extracting Audio"),
    COMPLETED("Completed"),
    FAILED("Failed"),
    CANCELLED("Cancelled")
}

enum class ExtractorSource(val label: String) {
    SELF_HOSTED_API("Self-Hosted API"),
    BUILTIN_GRAPHQL("Built-in GraphQL"),
    BUILTIN_HTML("Built-in Web Parser"),
    BUILTIN_EMBED("Built-in Embed Parser")
}

enum class ExtractionErrorType(val title: String) {
    INVALID_URL("Invalid Instagram Link"),
    PRIVATE_OR_UNAVAILABLE("Post Unavailable"),
    RATE_LIMITED("Temporarily Blocked"),
    API_UNREACHABLE("API Server Unreachable"),
    PARSE_FAILED("Couldn't Extract Media"),
    NETWORK_ERROR("No Connection")
}

enum class LibraryFilter(val label: String) {
    ALL("All"),
    VIDEOS("Videos"),
    CAROUSELS("Carousels"),
    IMAGES("Images"),
    AUDIO("Audio")
}

enum class LibraryLayout {
    GRID,
    LIST
}

data class ResolvedMediaSlide(
    val index: Int,
    val url: String,
    val thumbnailUrl: String?,
    val isVideo: Boolean,
    val durationMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val suggestedFilename: String
)

data class ResolvedMediaPost(
    val shortcode: String,
    val sourceUrl: String,
    val authorHandle: String,
    val authorDisplayName: String?,
    val caption: String,
    val mediaType: MediaPostType,
    val thumbnailUrl: String?,
    val slides: List<ResolvedMediaSlide>,
    val extractorUsed: ExtractorSource,
    val videoStreamMissing: Boolean = false
)

sealed interface ExtractionResult {
    data class Success(val post: ResolvedMediaPost) : ExtractionResult
    data class Failure(
        val type: ExtractionErrorType,
        val message: String,
        val canTryCustomApi: Boolean = true
    ) : ExtractionResult
}

data class EndpointTestResult(
    val isSuccess: Boolean,
    val statusCode: Int?,
    val latencyMs: Long,
    val message: String
)

data class ProfilePostItem(
    val shortcode: String,
    val postUrl: String,
    val thumbnailUrl: String?,
    val caption: String,
    val isVideo: Boolean,
    val isCarousel: Boolean,
    val carouselCount: Int = 1,
    val directSlides: List<ResolvedMediaSlide> = emptyList(),
    val authorHandle: String = ""
)

data class LoadedInstagramProfile(
    val username: String,
    val fullName: String,
    val bio: String,
    val avatarUrl: String?,
    val userId: String,
    val isVerified: Boolean,
    val isPrivate: Boolean,
    val followersCount: Long,
    val followingCount: Long,
    val postsCount: Long,
    val posts: List<ProfilePostItem>,
    val hasNextPage: Boolean = false,
    val endCursor: String? = null
)

sealed interface ProfileLoadResult {
    data class Success(val profile: LoadedInstagramProfile) : ProfileLoadResult
    data class Failure(
        val type: ExtractionErrorType,
        val message: String,
        val canTryCustomApi: Boolean = true
    ) : ProfileLoadResult
}

data class AppPreferences(
    val extractionMode: ExtractionMode = ExtractionMode.AUTO,
    val customApiBaseUrl: String = "",
    val autoPasteClipboard: Boolean = true,
    val wifiOnlyDownloads: Boolean = false,
    val libraryLayout: LibraryLayout = LibraryLayout.GRID
)
