package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ReelVaultContainer
import com.example.data.local.DownloadTaskEntity
import com.example.data.local.LibraryItemEntity
import com.example.data.model.AppPreferences
import com.example.data.model.EndpointTestResult
import com.example.data.model.ExtractionErrorType
import com.example.data.model.ExtractionMode
import com.example.data.model.ExtractionResult
import com.example.data.model.ExtractorSource
import com.example.data.model.LibraryFilter
import com.example.data.model.LibraryLayout
import com.example.data.model.LoadedInstagramProfile
import com.example.data.model.MediaKind
import com.example.data.model.MediaPostType
import com.example.data.model.ProfileLoadResult
import com.example.data.model.ProfilePostItem
import com.example.data.model.ResolvedMediaPost
import com.example.data.network.InstagramUrlValidator
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FetchUiState(
    val urlInput: String = "",
    val isInspecting: Boolean = false,
    val resolvedPost: ResolvedMediaPost? = null,
    val selectedSlides: Set<Int> = emptySet(),
    val loadedProfile: LoadedInstagramProfile? = null,
    val selectedProfileShortcodes: Set<String> = emptySet(),
    val isLoadingMoreProfile: Boolean = false,
    val isBatchQueuing: Boolean = false,
    val batchStatusText: String? = null,
    val error: ExtractionResult.Failure? = null,
    val clipboardBannerUrl: String? = null
)

data class LibraryUiState(
    val searchQuery: String = "",
    val activeFilter: LibraryFilter = LibraryFilter.ALL,
    val items: List<LibraryItemEntity> = emptyList(),
    val layout: LibraryLayout = LibraryLayout.GRID
)

data class SettingsUiState(
    val preferences: AppPreferences = AppPreferences(),
    val apiDraftUrl: String = "",
    val isTestingApi: Boolean = false,
    val apiTestResult: EndpointTestResult? = null,
    val totalStorageBytes: Long = 0L,
    val totalSavedCount: Int = 0
)

class ReelVaultViewModel(
    private val container: ReelVaultContainer
) : ViewModel() {

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private val _fetchState = MutableStateFlow(FetchUiState())
    val fetchState: StateFlow<FetchUiState> = _fetchState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    private val _activeFilter = MutableStateFlow(LibraryFilter.ALL)

    private val _playerItem = MutableStateFlow<LibraryItemEntity?>(null)
    val playerItem: StateFlow<LibraryItemEntity?> = _playerItem.asStateFlow()

    private val _isExtractingAudio = MutableStateFlow(false)
    val isExtractingAudio: StateFlow<Boolean> = _isExtractingAudio.asStateFlow()

    private val _apiDraftUrl = MutableStateFlow("")
    private val _isTestingApi = MutableStateFlow(false)
    private val _apiTestResult = MutableStateFlow<EndpointTestResult?>(null)

    val preferences: StateFlow<AppPreferences> = container.preferencesRepository.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AppPreferences()
        )

    val queueTasks: StateFlow<List<DownloadTaskEntity>> = container.database.downloadTaskDao()
        .observeAllTasks()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val activeQueueCount: StateFlow<Int> = container.database.downloadTaskDao()
        .observeActiveCount()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0
        )

    val recentLibraryItems: StateFlow<List<LibraryItemEntity>> = container.database.libraryItemDao()
        .observeRecentItems(6)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val libraryState: StateFlow<LibraryUiState> = combine(
        _searchQuery,
        _activeFilter,
        container.database.libraryItemDao().observeAllItems(),
        container.preferencesRepository.preferencesFlow
    ) { query, filter, allItems, prefs ->
        val trimmed = query.trim().lowercase()
        val filtered = allItems.filter { item ->
            val matchesFilter = when (filter) {
                LibraryFilter.ALL -> true
                LibraryFilter.VIDEOS -> item.mediaKind == MediaKind.VIDEO.name
                LibraryFilter.CAROUSELS -> item.isFromCarousel
                LibraryFilter.IMAGES -> item.mediaKind == MediaKind.IMAGE.name || item.mediaKind == MediaKind.THUMBNAIL.name
                LibraryFilter.AUDIO -> item.mediaKind == MediaKind.AUDIO.name
            }
            val matchesQuery = trimmed.isEmpty() ||
                item.authorHandle.lowercase().contains(trimmed) ||
                item.caption.lowercase().contains(trimmed) ||
                item.displayName.lowercase().contains(trimmed) ||
                item.shortcode.lowercase().contains(trimmed)
            matchesFilter && matchesQuery
        }
        LibraryUiState(
            searchQuery = query,
            activeFilter = filter,
            items = filtered,
            layout = prefs.libraryLayout
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = LibraryUiState()
    )

    val settingsState: StateFlow<SettingsUiState> = combine(
        container.preferencesRepository.preferencesFlow,
        _apiDraftUrl,
        _isTestingApi,
        _apiTestResult,
        container.database.libraryItemDao().observeTotalStorageBytes(),
        container.database.libraryItemDao().observeTotalCount()
    ) { values ->
        val prefs = values[0] as AppPreferences
        val draft = values[1] as String
        val testing = values[2] as Boolean
        val testRes = values[3] as EndpointTestResult?
        val bytes = values[4] as Long
        val count = values[5] as Int
        SettingsUiState(
            preferences = prefs,
            apiDraftUrl = draft,
            isTestingApi = testing,
            apiTestResult = testRes,
            totalStorageBytes = bytes,
            totalSavedCount = count
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SettingsUiState()
    )

    init {
        viewModelScope.launch {
            container.events.collect { msg -> _snackbarMessages.tryEmit(msg) }
        }
        viewModelScope.launch {
            val initial = container.preferencesRepository.current()
            _apiDraftUrl.value = initial.customApiBaseUrl
        }
    }

    // ---- Fetch / Inspect (Post, Reel, Carousel, OR Profile!) ----

    fun onUrlInputChange(value: String) {
        _fetchState.update {
            it.copy(
                urlInput = value,
                error = if (value.isBlank()) null else it.error
            )
        }
    }

    fun clearUrlInput() {
        _fetchState.update {
            it.copy(
                urlInput = "",
                resolvedPost = null,
                selectedSlides = emptySet(),
                loadedProfile = null,
                selectedProfileShortcodes = emptySet(),
                error = null,
                batchStatusText = null
            )
        }
    }

    fun onClipboardDetected(rawText: String?) {
        if (rawText.isNullOrBlank()) return
        val prefs = preferences.value
        if (!prefs.autoPasteClipboard) return
        val found = InstagramUrlValidator.extractFirstInstagramUrl(rawText) ?: return
        if (found == _fetchState.value.urlInput || found == _fetchState.value.clipboardBannerUrl) return
        _fetchState.update { it.copy(clipboardBannerUrl = found) }
    }

    fun applyClipboardUrl() {
        val url = _fetchState.value.clipboardBannerUrl ?: return
        _fetchState.update { it.copy(urlInput = url, clipboardBannerUrl = null) }
        inspectLink(url)
    }

    fun dismissClipboardBanner() {
        _fetchState.update { it.copy(clipboardBannerUrl = null) }
    }

    fun handleSharedText(rawText: String) {
        val extracted = InstagramUrlValidator.extractFirstInstagramUrl(rawText) ?: rawText.trim()
        if (extracted.isBlank()) return
        _fetchState.update {
            it.copy(urlInput = extracted, clipboardBannerUrl = null, error = null)
        }
        inspectLink(extracted)
    }

    fun inspectLink(overrideUrl: String? = null) {
        val target = (overrideUrl ?: _fetchState.value.urlInput).trim()
        if (target.isEmpty()) {
            _fetchState.update {
                it.copy(
                    error = ExtractionResult.Failure(
                        type = ExtractionErrorType.INVALID_URL,
                        message = "Paste a public Instagram Reel, post, carousel, or profile link first.",
                        canTryCustomApi = false
                    )
                )
            }
            return
        }

        // Detect profile link or @username and route straight to profile batch loader!
        val profileUsername = InstagramUrlValidator.parseProfileUsername(target)
        if (profileUsername != null) {
            loadProfile(profileUsername)
            return
        }

        viewModelScope.launch {
            _fetchState.update {
                it.copy(
                    isInspecting = true,
                    error = null,
                    resolvedPost = null,
                    selectedSlides = emptySet(),
                    loadedProfile = null,
                    selectedProfileShortcodes = emptySet(),
                    batchStatusText = null
                )
            }
            when (val result = container.extractionCoordinator.inspect(target)) {
                is ExtractionResult.Success -> {
                    val allIndices = result.post.slides.map { it.index }.toSet()
                    _fetchState.update {
                        it.copy(
                            isInspecting = false,
                            resolvedPost = result.post,
                            selectedSlides = allIndices,
                            error = null
                        )
                    }
                }
                is ExtractionResult.Failure -> {
                    _fetchState.update {
                        it.copy(
                            isInspecting = false,
                            resolvedPost = null,
                            selectedSlides = emptySet(),
                            error = result
                        )
                    }
                }
            }
        }
    }

    // ---- Profile Batch Loading & Selection ----

    private fun loadProfile(username: String) {
        viewModelScope.launch {
            _fetchState.update {
                it.copy(
                    isInspecting = true,
                    error = null,
                    resolvedPost = null,
                    selectedSlides = emptySet(),
                    loadedProfile = null,
                    selectedProfileShortcodes = emptySet(),
                    batchStatusText = null
                )
            }
            when (val result = container.profileLoader.loadProfile(username)) {
                is ProfileLoadResult.Success -> {
                    val profile = result.profile
                    val defaultSelection = profile.posts.map { it.shortcode }.toSet()
                    _fetchState.update {
                        it.copy(
                            isInspecting = false,
                            loadedProfile = profile,
                            selectedProfileShortcodes = defaultSelection,
                            error = null
                        )
                    }
                }
                is ProfileLoadResult.Failure -> {
                    _fetchState.update {
                        it.copy(
                            isInspecting = false,
                            loadedProfile = null,
                            selectedProfileShortcodes = emptySet(),
                            error = ExtractionResult.Failure(
                                type = result.type,
                                message = result.message,
                                canTryCustomApi = result.canTryCustomApi
                            )
                        )
                    }
                }
            }
        }
    }

    fun loadMoreProfilePosts() {
        val current = _fetchState.value.loadedProfile ?: return
        if (_fetchState.value.isLoadingMoreProfile || !current.hasNextPage) return
        viewModelScope.launch {
            _fetchState.update { it.copy(isLoadingMoreProfile = true) }
            val res = container.profileLoader.loadMorePosts(current)
            res.fold(
                onSuccess = { updated ->
                    val oldCodes = current.posts.map { it.shortcode }.toSet()
                    val addedCodes = updated.posts.filter { it.shortcode !in oldCodes }.map { it.shortcode }
                    _fetchState.update { state ->
                        state.copy(
                            loadedProfile = updated,
                            selectedProfileShortcodes = state.selectedProfileShortcodes + addedCodes,
                            isLoadingMoreProfile = false
                        )
                    }
                    if (addedCodes.isNotEmpty()) {
                        _snackbarMessages.tryEmit("Loaded ${addedCodes.size} more posts from @${updated.username}")
                    }
                },
                onFailure = { err ->
                    _fetchState.update { it.copy(isLoadingMoreProfile = false) }
                    _snackbarMessages.tryEmit(err.message ?: "Could not load additional posts.")
                }
            )
        }
    }

    fun toggleProfilePost(shortcode: String) {
        _fetchState.update { state ->
            val updated = state.selectedProfileShortcodes.toMutableSet()
            if (!updated.add(shortcode)) updated.remove(shortcode)
            state.copy(selectedProfileShortcodes = updated)
        }
    }

    fun selectAllProfilePosts() {
        val profile = _fetchState.value.loadedProfile ?: return
        _fetchState.update { it.copy(selectedProfileShortcodes = profile.posts.map { p -> p.shortcode }.toSet()) }
    }

    fun selectProfileVideosOnly() {
        val profile = _fetchState.value.loadedProfile ?: return
        _fetchState.update {
            it.copy(selectedProfileShortcodes = profile.posts.filter { p -> p.isVideo }.map { p -> p.shortcode }.toSet())
        }
    }

    fun selectProfileImagesOnly() {
        val profile = _fetchState.value.loadedProfile ?: return
        _fetchState.update {
            it.copy(selectedProfileShortcodes = profile.posts.filter { p -> !p.isVideo }.map { p -> p.shortcode }.toSet())
        }
    }

    fun selectProfileCarouselsOnly() {
        val profile = _fetchState.value.loadedProfile ?: return
        _fetchState.update {
            it.copy(selectedProfileShortcodes = profile.posts.filter { p -> p.isCarousel }.map { p -> p.shortcode }.toSet())
        }
    }

    fun clearProfileSelection() {
        _fetchState.update { it.copy(selectedProfileShortcodes = emptySet()) }
    }

    fun inspectSingleFromProfile(item: ProfilePostItem) {
        _fetchState.update { it.copy(urlInput = item.postUrl) }
        inspectLink(item.postUrl)
    }

    fun batchDownloadSelectedProfilePosts(onNavigateToQueue: () -> Unit) {
        val state = _fetchState.value
        val profile = state.loadedProfile ?: return
        val selectedPosts = profile.posts.filter { it.shortcode in state.selectedProfileShortcodes }
        if (selectedPosts.isEmpty() || state.isBatchQueuing) {
            _snackbarMessages.tryEmit("Select at least one post to batch download.")
            return
        }

        viewModelScope.launch {
            _fetchState.update {
                it.copy(isBatchQueuing = true, batchStatusText = "Preparing ${selectedPosts.size} posts…")
            }

            var totalSlidesQueued = 0
            var unresolvedCount = 0

            selectedPosts.forEachIndexed { index, post ->
                _fetchState.update {
                    it.copy(batchStatusText = "Resolving post ${index + 1} of ${selectedPosts.size} (@${profile.username})…")
                }

                // Use direct slides immediately when already complete (e.g. single photos or pre-expanded carousels)
                val resolvedPost = if (post.directSlides.isNotEmpty() && (!post.isCarousel || post.directSlides.size > 1)) {
                    ResolvedMediaPost(
                        shortcode = post.shortcode,
                        sourceUrl = post.postUrl,
                        authorHandle = profile.username,
                        authorDisplayName = profile.fullName,
                        caption = post.caption,
                        mediaType = when {
                            post.directSlides.size > 1 -> MediaPostType.CAROUSEL
                            post.directSlides.first().isVideo -> MediaPostType.REEL
                            else -> MediaPostType.IMAGE
                        },
                        thumbnailUrl = post.thumbnailUrl,
                        slides = post.directSlides,
                        extractorUsed = ExtractorSource.BUILTIN_GRAPHQL
                    )
                } else {
                    when (val res = container.extractionCoordinator.inspect(post.postUrl)) {
                        is ExtractionResult.Success -> res.post
                        is ExtractionResult.Failure -> null
                    }
                }

                if (resolvedPost != null && resolvedPost.slides.isNotEmpty()) {
                    container.downloadQueueManager.enqueueSlides(resolvedPost, resolvedPost.slides, false)
                    totalSlidesQueued += resolvedPost.slides.size
                } else {
                    unresolvedCount++
                }
            }

            _fetchState.update { it.copy(isBatchQueuing = false, batchStatusText = null) }

            val msg = when {
                totalSlidesQueued > 0 && unresolvedCount == 0 ->
                    "Queued $totalSlidesQueued media files from ${selectedPosts.size} posts!"
                totalSlidesQueued > 0 ->
                    "Queued $totalSlidesQueued files ($unresolvedCount post${if (unresolvedCount > 1) "s" else ""} skipped)."
                else ->
                    "Couldn't resolve selected posts. Try individual links or configure a custom API in Settings."
            }
            _snackbarMessages.tryEmit(msg)
            if (totalSlidesQueued > 0) {
                onNavigateToQueue()
            }
        }
    }

    // ---- Carousel / Single Post Slide Selection ----

    fun toggleSlideSelection(index: Int) {
        _fetchState.update { state ->
            val updated = state.selectedSlides.toMutableSet()
            if (!updated.add(index)) updated.remove(index)
            state.copy(selectedSlides = updated)
        }
    }

    fun selectAllSlides() {
        val post = _fetchState.value.resolvedPost ?: return
        _fetchState.update { it.copy(selectedSlides = post.slides.map { s -> s.index }.toSet()) }
    }

    fun selectPhotoSlidesOnly() {
        val post = _fetchState.value.resolvedPost ?: return
        _fetchState.update {
            it.copy(selectedSlides = post.slides.filter { s -> !s.isVideo }.map { s -> s.index }.toSet())
        }
    }

    fun selectVideoSlidesOnly() {
        val post = _fetchState.value.resolvedPost ?: return
        _fetchState.update {
            it.copy(selectedSlides = post.slides.filter { s -> s.isVideo }.map { s -> s.index }.toSet())
        }
    }

    fun clearSlideSelection() {
        _fetchState.update { it.copy(selectedSlides = emptySet()) }
    }

    fun downloadSelected(extractAudioOnly: Boolean = false) {
        val state = _fetchState.value
        val post = state.resolvedPost ?: return
        val chosen = if (post.slides.size == 1) {
            post.slides
        } else {
            post.slides.filter { it.index in state.selectedSlides }
        }
        val filtered = if (extractAudioOnly) chosen.filter { it.isVideo } else chosen
        if (filtered.isEmpty()) {
            _snackbarMessages.tryEmit(
                if (extractAudioOnly) "Select at least one video slide to extract audio."
                else "Select at least one slide to download."
            )
            return
        }
        container.downloadQueueManager.enqueueSlides(post, filtered, extractAudioOnly)
        val label = when {
            extractAudioOnly -> "Queued ${filtered.size} audio extraction${if (filtered.size > 1) "s" else ""}"
            else -> "Added ${filtered.size} media item${if (filtered.size > 1) "s" else ""} to queue"
        }
        _snackbarMessages.tryEmit(label)
    }

    fun downloadCoverThumbnail() {
        val post = _fetchState.value.resolvedPost ?: return
        container.downloadQueueManager.enqueueCover(post)
        _snackbarMessages.tryEmit("Cover thumbnail queued")
    }

    // ---- Queue ----

    fun cancelTask(id: Long) = container.downloadQueueManager.cancelTask(id)
    fun retryTask(id: Long) = container.downloadQueueManager.retryTask(id)
    fun removeTask(id: Long) = container.downloadQueueManager.removeTask(id)
    fun clearFinishedTasks() = container.downloadQueueManager.clearFinished()
    fun clearFailedTasks() = container.downloadQueueManager.clearFailed()

    // ---- Library & Player ----

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun onLibraryFilterSelected(filter: LibraryFilter) {
        _activeFilter.value = filter
    }

    fun toggleLibraryLayout() {
        viewModelScope.launch {
            val next = if (preferences.value.libraryLayout == LibraryLayout.GRID) {
                LibraryLayout.LIST
            } else {
                LibraryLayout.GRID
            }
            container.preferencesRepository.setLibraryLayout(next)
        }
    }

    fun openPlayer(item: LibraryItemEntity) {
        _playerItem.value = item
    }

    fun closePlayer() {
        _playerItem.value = null
    }

    fun deleteLibraryItem(item: LibraryItemEntity) {
        viewModelScope.launch {
            container.mediaStoreWriter.deleteSafely(item.mediaStoreUri)
            container.database.libraryItemDao().deleteById(item.id)
            if (_playerItem.value?.id == item.id) {
                _playerItem.value = null
            }
            _snackbarMessages.tryEmit("Deleted ${item.displayName}")
        }
    }

    fun extractAudioFromLibraryItem(item: LibraryItemEntity) {
        if (item.mediaKind != MediaKind.VIDEO.name) {
            _snackbarMessages.tryEmit("Audio extraction is available for saved videos.")
            return
        }
        if (_isExtractingAudio.value) return
        viewModelScope.launch {
            _isExtractingAudio.value = true
            _snackbarMessages.tryEmit("Extracting M4A audio on-device…")
            val baseName = item.displayName.substringBeforeLast('.')
            val result = container.audioExtractor.extractAudioToM4a(
                sourceVideoUri = Uri.parse(item.mediaStoreUri),
                baseName = baseName
            )
            result.fold(
                onSuccess = { extracted ->
                    container.database.libraryItemDao().insertItem(
                        LibraryItemEntity(
                            taskId = null,
                            mediaStoreUri = extracted.mediaStoreUri.toString(),
                            mimeType = "audio/mp4",
                            displayName = extracted.displayName,
                            authorHandle = item.authorHandle,
                            caption = item.caption,
                            sourceUrl = item.sourceUrl,
                            shortcode = item.shortcode,
                            mediaKind = MediaKind.AUDIO.name,
                            isFromCarousel = item.isFromCarousel,
                            sizeBytes = extracted.sizeBytes,
                            durationMs = if (extracted.durationMs > 0L) extracted.durationMs else item.durationMs,
                            thumbnailUrl = item.thumbnailUrl
                        )
                    )
                    _snackbarMessages.tryEmit("Saved ${extracted.displayName} to Music/ReelVault")
                },
                onFailure = { err ->
                    _snackbarMessages.tryEmit(err.message ?: "Could not extract audio from this video.")
                }
            )
            _isExtractingAudio.value = false
        }
    }

    // ---- Settings ----

    fun setExtractionMode(mode: ExtractionMode) {
        viewModelScope.launch { container.preferencesRepository.setExtractionMode(mode) }
    }

    fun onApiDraftUrlChange(url: String) {
        _apiDraftUrl.value = url
        _apiTestResult.value = null
    }

    fun saveCustomApiUrl() {
        val cleaned = InstagramUrlValidator.normalizeApiBaseUrl(_apiDraftUrl.value)
        viewModelScope.launch {
            if (cleaned.isNotEmpty() && !InstagramUrlValidator.isValidApiBaseUrl(cleaned)) {
                _snackbarMessages.tryEmit("URL must start with https:// (e.g. https://your-host.example)")
                return@launch
            }
            container.preferencesRepository.setCustomApiBaseUrl(cleaned)
            _apiDraftUrl.value = cleaned
            _snackbarMessages.tryEmit(
                if (cleaned.isEmpty()) "Cleared custom API URL" else "Saved self-hosted API URL"
            )
        }
    }

    fun testCustomApiEndpoint() {
        val url = _apiDraftUrl.value.trim()
        if (url.isEmpty()) {
            _apiTestResult.value = EndpointTestResult(
                isSuccess = false,
                statusCode = null,
                latencyMs = 0L,
                message = "Enter your riad-azz API base URL first."
            )
            return
        }
        viewModelScope.launch {
            _isTestingApi.value = true
            _apiTestResult.value = null
            val res = container.extractionCoordinator.testCustomApi(url)
            _apiTestResult.value = res
            _isTestingApi.value = false
        }
    }

    fun setAutoPasteClipboard(enabled: Boolean) {
        viewModelScope.launch { container.preferencesRepository.setAutoPasteClipboard(enabled) }
    }

    fun setWifiOnlyDownloads(enabled: Boolean) {
        viewModelScope.launch { container.preferencesRepository.setWifiOnlyDownloads(enabled) }
    }

    fun clearHistoryRecordsOnly() {
        viewModelScope.launch {
            container.database.libraryItemDao().clearHistoryRecords()
            container.database.downloadTaskDao().clearFinished()
            _snackbarMessages.tryEmit("Cleared history records (saved files stay in Gallery)")
        }
    }

    class Factory(private val container: ReelVaultContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ReelVaultViewModel(container) as T
        }
    }
}
