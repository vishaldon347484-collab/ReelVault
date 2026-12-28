package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.LibraryItemEntity
import com.example.data.model.AppPreferences
import com.example.data.model.ExtractionResult
import com.example.data.model.MediaKind
import com.example.data.model.MediaPostType
import com.example.data.model.ResolvedMediaPost
import com.example.data.model.ResolvedMediaSlide
import com.example.ui.FetchUiState
import com.example.ui.FormatUtils
import com.example.ui.components.GradientActionButton
import com.example.ui.components.GradientIconTile
import com.example.ui.components.InspectionShimmerCard
import com.example.ui.components.StudioBadgePill
import com.example.ui.theme.BrandGradients
import com.example.ui.theme.DeepAmber
import com.example.ui.theme.ElectricIris
import com.example.ui.theme.SoftAmberContainer
import com.example.ui.theme.StudioWhite
import com.example.ui.theme.SunsetCoral
import com.example.ui.theme.VibrantTangerine

@Composable
fun FetchScreen(
    uiState: FetchUiState,
    preferences: AppPreferences,
    recentItems: List<LibraryItemEntity>,
    onUrlChange: (String) -> Unit,
    onClearUrl: () -> Unit,
    onInspect: () -> Unit,
    onApplyClipboard: () -> Unit,
    onDismissClipboard: () -> Unit,
    onToggleSlide: (Int) -> Unit,
    onSelectAllSlides: () -> Unit,
    onSelectPhotoSlides: () -> Unit,
    onSelectVideoSlides: () -> Unit,
    onClearSlideSelection: () -> Unit,
    onDownloadSelected: (extractAudioOnly: Boolean) -> Unit,
    onDownloadCover: () -> Unit,
    onToggleProfilePost: (String) -> Unit,
    onInspectProfilePost: (com.example.data.model.ProfilePostItem) -> Unit,
    onSelectAllProfilePosts: () -> Unit,
    onSelectProfileVideos: () -> Unit,
    onSelectProfileImages: () -> Unit,
    onSelectProfileCarousels: () -> Unit,
    onClearProfileSelection: () -> Unit,
    onLoadMoreProfilePosts: () -> Unit,
    onBatchDownloadProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenPlayer: (LibraryItemEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val keyboard = LocalSoftwareKeyboardController.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BrandGradients.softAuroraSurface),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Ultra-Rich Aurora Studio Hero Header
            item {
                StudioHeroHeader(
                    preferences = preferences,
                    onOpenSettings = onOpenSettings
                )
            }

            // Clipboard Quick-Detect Banner
            if (!uiState.clipboardBannerUrl.isNullOrBlank()) {
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        shape = RoundedCornerShape(18.dp),
                        color = StudioWhite,
                        border = BorderStroke(
                            1.5.dp,
                            BrandGradients.auroraHero
                        ),
                        shadowElevation = 6.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GradientIconTile(
                                icon = Icons.Default.Link,
                                brush = BrandGradients.sunsetPrimary,
                                size = 36.dp,
                                iconSize = 18.dp,
                                cornerRadius = 11.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Instagram link ready",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = uiState.clipboardBannerUrl,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(
                                onClick = onApplyClipboard,
                                modifier = Modifier.testTag("clipboard_inspect_button")
                            ) {
                                Text(
                                    text = "Fetch",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(onClick = onDismissClipboard) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Dismiss clipboard prompt",
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Elevated Frosted URL Composer Card
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    shape = RoundedCornerShape(26.dp),
                    color = StudioWhite,
                    border = BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outline
                    ),
                    shadowElevation = 8.dp
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        OutlinedTextField(
                            value = uiState.urlInput,
                            onValueChange = onUrlChange,
                            placeholder = {
                                Text(
                                    text = "Paste Reel, carousel, or @profile link…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Link,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            trailingIcon = {
                                if (uiState.urlInput.isNotEmpty()) {
                                    IconButton(
                                        onClick = onClearUrl,
                                        modifier = Modifier.testTag("clear_url_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = stringResource(R.string.action_clear)
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Search
                            ),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    keyboard?.hide()
                                    onInspect()
                                }
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("url_input_field")
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    val clip = cm?.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
                                    if (clip.isNotBlank()) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onUrlChange(clip.trim())
                                    }
                                },
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .height(50.dp)
                                    .testTag("paste_url_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentPaste,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.action_paste),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            GradientActionButton(
                                text = if (uiState.isInspecting) "Inspecting…" else stringResource(R.string.action_inspect),
                                onClick = {
                                    keyboard?.hide()
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onInspect()
                                },
                                enabled = !uiState.isInspecting,
                                brush = BrandGradients.auroraHero,
                                trailingIcon = if (!uiState.isInspecting) Icons.AutoMirrored.Filled.ArrowForward else null,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("inspect_link_button")
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Engine: ${preferences.extractionMode.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Reels · Carousels · @Profile",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }

            // Dynamic Inspection State (Post / Carousel / Profile Batch)
            item {
                AnimatedContent(
                    targetState = Triple(
                        uiState.isInspecting,
                        uiState.error,
                        uiState.resolvedPost to uiState.loadedProfile
                    ),
                    transitionSpec = { fadeIn(spring()) togetherWith fadeOut() },
                    label = "fetchResultState",
                    modifier = Modifier.padding(horizontal = 20.dp)
                ) { (loading, error, payload) ->
                    val (post, profile) = payload
                    when {
                        loading -> InspectionShimmerCard()
                        error != null -> ExtractionErrorCard(
                            error = error,
                            onRetry = onInspect,
                            onOpenSettings = onOpenSettings
                        )
                        profile != null -> ProfileBatchCard(
                            profile = profile,
                            selectedShortcodes = uiState.selectedProfileShortcodes,
                            isLoadingMore = uiState.isLoadingMoreProfile,
                            isBatchQueuing = uiState.isBatchQueuing,
                            batchStatusText = uiState.batchStatusText,
                            onTogglePost = onToggleProfilePost,
                            onInspectSinglePost = onInspectProfilePost,
                            onSelectAll = onSelectAllProfilePosts,
                            onSelectVideos = onSelectProfileVideos,
                            onSelectImages = onSelectProfileImages,
                            onSelectCarousels = onSelectProfileCarousels,
                            onClearSelection = onClearProfileSelection,
                            onLoadMore = onLoadMoreProfilePosts,
                            onBatchDownload = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onBatchDownloadProfile()
                            }
                        )
                        post != null -> ResolvedPostPreviewCard(
                            post = post,
                            selectedSlides = uiState.selectedSlides,
                            onToggleSlide = onToggleSlide,
                            onSelectAll = onSelectAllSlides,
                            onSelectPhotos = onSelectPhotoSlides,
                            onSelectVideos = onSelectVideoSlides,
                            onClearSelection = onClearSlideSelection,
                            onRetry = onInspect,
                            onOpenSettings = onOpenSettings,
                            onDownloadSelected = { extractAudio ->
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onDownloadSelected(extractAudio)
                                onOpenQueue()
                            },
                            onDownloadCover = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onDownloadCover()
                                onOpenQueue()
                            }
                        )
                        else -> QuickCapabilitiesRow()
                    }
                }
            }

            // Recent Vault Strip
            if (recentItems.isNotEmpty()) {
                item {
                    Column(modifier = Modifier.padding(top = 6.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Recent in Vault",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            TextButton(onClick = onOpenLibrary) {
                                Text(
                                    text = "View All",
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(recentItems, key = { it.id }) { item ->
                                RecentMediaTile(item = item, onClick = { onOpenPlayer(item) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioHeroHeader(
    preferences: AppPreferences,
    onOpenSettings: () -> Unit
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_studio_hero_1798443664555)
    } else {
        null
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
    ) {
        // High-res hero image backdrop
        AsyncImage(
            model = R.drawable.img_studio_hero_1798443664555,
            contentDescription = null,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(218.dp)
        )

        // Luminous Sunset Aurora Veil
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(218.dp)
                .background(BrandGradients.heroVeil)
        )

        // Crisp decorative geometric rings
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(218.dp)
        ) {
            drawCircle(
                color = SunsetCoral.copy(alpha = 0.16f),
                radius = size.width * 0.28f,
                center = Offset(size.width * 0.90f, size.height * 0.20f),
                style = Stroke(width = 2.dp.toPx())
            )
            drawCircle(
                color = ElectricIris.copy(alpha = 0.14f),
                radius = size.width * 0.42f,
                center = Offset(size.width * 0.92f, size.height * 0.16f),
                style = Stroke(width = 1.5.dp.toPx())
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StudioBadgePill(
                    label = if (preferences.customApiBaseUrl.isNotBlank()) "API Connected" else "ReelVault Pro",
                    icon = Icons.Default.AutoAwesome,
                    gradient = if (preferences.customApiBaseUrl.isNotBlank()) BrandGradients.audioTeal else BrandGradients.auroraHero
                )

                Surface(
                    shape = CircleShape,
                    color = StudioWhite.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shadowElevation = 4.dp
                ) {
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("hero_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "Extraction settings",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "Save Reels, Posts\n& Audio in HD",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.Bold,
                    brush = BrandGradients.headlineAccent
                )
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Paste an Instagram link or share straight from the app for instant preview & downloads.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2
            )
        }
    }
}

@Composable
private fun QuickCapabilitiesRow() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        CapabilityMiniCard(
            icon = Icons.Default.Videocam,
            brush = BrandGradients.sunsetPrimary,
            title = "Reels & HD",
            subtitle = "Crisp MP4 + cover",
            modifier = Modifier.weight(1f)
        )
        CapabilityMiniCard(
            icon = Icons.Default.Collections,
            brush = BrandGradients.carouselIris,
            title = "Carousels",
            subtitle = "Batch pick slides",
            modifier = Modifier.weight(1f)
        )
        CapabilityMiniCard(
            icon = Icons.Default.Audiotrack,
            brush = BrandGradients.audioTeal,
            title = "Audio M4A",
            subtitle = "On-device extract",
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun CapabilityMiniCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    brush: Brush,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = StudioWhite,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = 4.dp
    ) {
        Column(modifier = Modifier.padding(13.dp)) {
            GradientIconTile(
                icon = icon,
                brush = brush,
                size = 38.dp,
                iconSize = 19.dp,
                cornerRadius = 12.dp
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ExtractionErrorCard(
    error: ExtractionResult.Failure,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.25f)),
        shadowElevation = 3.dp
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = error.type.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = error.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onRetry,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = StudioWhite
                    ),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_retry))
                }
                if (error.canTryCustomApi) {
                    OutlinedButton(
                        onClick = onOpenSettings,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("API Settings")
                    }
                }
            }
        }
    }
}

@Composable
private fun ResolvedPostPreviewCard(
    post: ResolvedMediaPost,
    selectedSlides: Set<Int>,
    onToggleSlide: (Int) -> Unit,
    onSelectAll: () -> Unit,
    onSelectPhotos: () -> Unit,
    onSelectVideos: () -> Unit,
    onClearSelection: () -> Unit,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
    onDownloadSelected: (extractAudioOnly: Boolean) -> Unit,
    onDownloadCover: () -> Unit
) {
    val isCarousel = post.slides.size > 1
    val totalPhotos = post.slides.count { !it.isVideo }
    val totalVideos = post.slides.count { it.isVideo }
    val selectedList = if (isCarousel) {
        post.slides.filter { it.index in selectedSlides }
    } else {
        post.slides
    }
    val hasSelectedVideo = selectedList.any { it.isVideo }
    val allSelectedArePhotos = selectedList.isNotEmpty() && selectedList.none { it.isVideo }
    val selectedCount = selectedList.size

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("preview_post_card"),
        shape = RoundedCornerShape(26.dp),
        color = StudioWhite,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = 8.dp
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .shadow(6.dp, RoundedCornerShape(18.dp))
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    if (!post.thumbnailUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = post.thumbnailUrl,
                            contentDescription = "Post thumbnail",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (post.mediaType == MediaPostType.IMAGE) Icons.Default.Image else Icons.Default.Videocam,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (post.slides.firstOrNull()?.isVideo == true) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(BrandGradients.sunsetPrimary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = StudioWhite,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StudioBadgePill(
                            label = if (isCarousel) "${post.slides.size} Slides" else post.mediaType.label,
                            gradient = when (post.mediaType) {
                                MediaPostType.REEL -> BrandGradients.sunsetPrimary
                                MediaPostType.CAROUSEL -> BrandGradients.carouselIris
                                else -> BrandGradients.audioTeal
                            }
                        )
                        StudioBadgePill(
                            label = post.extractorUsed.label,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    Spacer(modifier = Modifier.height(7.dp))
                    Text(
                        text = "@${post.authorHandle}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (post.caption.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = post.caption,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val firstDuration = post.slides.firstOrNull()?.durationMs ?: 0L
                    when {
                        isCarousel -> {
                            val breakdown = buildList {
                                if (totalPhotos > 0) add("$totalPhotos ${if (totalPhotos == 1) "image" else "images"}")
                                if (totalVideos > 0) add("$totalVideos ${if (totalVideos == 1) "video" else "videos"}")
                            }.joinToString(" · ")
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "$breakdown · #${post.shortcode}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        firstDuration > 0L -> {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "${FormatUtils.formatDuration(firstDuration)} · #${post.shortcode}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }

            // Carousel Slide Selector
            AnimatedVisibility(visible = isCarousel) {
                Column(modifier = Modifier.padding(top = 16.dp)) {
                    Text(
                        text = "Carousel Slides (${selectedSlides.size}/${post.slides.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 10.dp)
                    ) {
                        item {
                            CarouselFilterChip(
                                label = "All (${post.slides.size})",
                                selected = selectedSlides.size == post.slides.size,
                                onClick = onSelectAll,
                                testTag = "carousel_select_all_chip"
                            )
                        }
                        if (totalPhotos > 0 && totalVideos > 0) {
                            item {
                                CarouselFilterChip(
                                    label = "Photos ($totalPhotos)",
                                    selected = allSelectedArePhotos && selectedSlides.size == totalPhotos,
                                    onClick = onSelectPhotos,
                                    testTag = "carousel_select_photos_chip"
                                )
                            }
                            item {
                                CarouselFilterChip(
                                    label = "Videos ($totalVideos)",
                                    selected = selectedSlides.size == totalVideos && selectedList.all { it.isVideo },
                                    onClick = onSelectVideos,
                                    testTag = "carousel_select_videos_chip"
                                )
                            }
                        }
                        item {
                            CarouselFilterChip(
                                label = "None",
                                selected = selectedSlides.isEmpty(),
                                onClick = onClearSelection,
                                testTag = "carousel_select_none_chip"
                            )
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(post.slides, key = { it.index }) { slide ->
                            CarouselSlideChip(
                                slide = slide,
                                selected = slide.index in selectedSlides,
                                onClick = { onToggleSlide(slide.index) }
                            )
                        }
                    }
                }
            }

            if (post.videoStreamMissing) {
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = SoftAmberContainer,
                    border = BorderStroke(1.dp, VibrantTangerine.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = DeepAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Video stream blocked — cover only found",
                                style = MaterialTheme.typography.titleSmall,
                                color = DeepAmber
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Instagram withheld the MP4 URL for direct on-device fetch. Retry or configure your self-hosted riad-azz API URL in Settings to download the full video.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onRetry,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Retry Video")
                            }
                            FilledTonalButton(
                                onClick = onOpenSettings,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("API Settings")
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            val primaryButtonText = when {
                isCarousel && selectedCount == 0 -> "Select Slides to Download"
                isCarousel && allSelectedArePhotos && selectedCount == post.slides.size ->
                    "Download All $selectedCount Images (JPG)"
                isCarousel && allSelectedArePhotos && selectedCount > 1 ->
                    "Download $selectedCount Images (JPG)"
                isCarousel && allSelectedArePhotos ->
                    "Download 1 Image (JPG)"
                isCarousel && selectedCount == post.slides.size ->
                    "Download All $selectedCount Slides"
                isCarousel ->
                    "Download Selected ($selectedCount)"
                post.slides.first().isVideo -> "Download Video (MP4)"
                post.videoStreamMissing -> "Save Cover Only (JPG)"
                else -> "Save Photo (JPG)"
            }

            GradientActionButton(
                text = primaryButtonText,
                onClick = { onDownloadSelected(false) },
                enabled = selectedCount > 0,
                leadingIcon = Icons.Default.Download,
                brush = if (post.videoStreamMissing) BrandGradients.amberGlow else BrandGradients.sunsetPrimary,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("download_primary_button")
            )

            if (hasSelectedVideo || (!post.thumbnailUrl.isNullOrBlank() && (hasSelectedVideo || isCarousel))) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (hasSelectedVideo) {
                        FilledTonalButton(
                            onClick = { onDownloadSelected(true) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("extract_audio_preview_button")
                        ) {
                            Icon(Icons.Default.Audiotrack, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Audio (M4A)")
                        }
                    }
                    if (!post.thumbnailUrl.isNullOrBlank() && (hasSelectedVideo || isCarousel)) {
                        OutlinedButton(
                            onClick = onDownloadCover,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("save_cover_button")
                        ) {
                            Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save Cover")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CarouselFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) ElectricIris else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .height(48.dp)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CarouselSlideChip(
    slide: ResolvedMediaSlide,
    selected: Boolean,
    onClick: () -> Unit
) {
    val borderBrush = if (selected) BrandGradients.carouselIris else Brush.linearGradient(
        listOf(MaterialTheme.colorScheme.outline, MaterialTheme.colorScheme.outline)
    )
    Box(
        modifier = Modifier
            .size(86.dp)
            .clip(RoundedCornerShape(16.dp))
            .border(width = if (selected) 2.5.dp else 1.dp, brush = borderBrush, shape = RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        AsyncImage(
            model = slide.thumbnailUrl ?: slide.url,
            contentDescription = "Slide ${slide.index + 1}",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (selected) ElectricIris.copy(alpha = 0.16f) else Color.Transparent)
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(5.dp)
                .size(23.dp)
                .clip(CircleShape)
                .background(
                    if (selected) BrandGradients.carouselIris
                    else Brush.linearGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Black.copy(alpha = 0.55f)))
                ),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Selected",
                    tint = StudioWhite,
                    modifier = Modifier.size(14.dp)
                )
            } else {
                Text(
                    text = "${slide.index + 1}",
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioWhite
                )
            }
        }
        if (slide.isVideo) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color.Black.copy(alpha = 0.65f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Videocam,
                    contentDescription = "Video slide",
                    tint = StudioWhite,
                    modifier = Modifier
                        .padding(3.dp)
                        .size(12.dp)
                )
            }
        }
    }
}

@Composable
private fun RecentMediaTile(
    item: LibraryItemEntity,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = StudioWhite,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = 4.dp,
        modifier = Modifier.width(124.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                val isAudio = item.mediaKind == MediaKind.AUDIO.name
                if (isAudio) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(BrandGradients.audioTeal),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Audiotrack,
                            contentDescription = item.displayName,
                            tint = StudioWhite,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                } else {
                    AsyncImage(
                        model = item.thumbnailUrl ?: item.mediaStoreUri,
                        contentDescription = item.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                if (item.mediaKind == MediaKind.VIDEO.name) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(BrandGradients.sunsetPrimary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = StudioWhite,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp)) {
                Text(
                    text = "@${item.authorHandle}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.mediaKind,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
