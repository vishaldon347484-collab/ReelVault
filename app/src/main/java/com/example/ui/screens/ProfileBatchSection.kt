package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.LoadedInstagramProfile
import com.example.data.model.ProfilePostItem
import com.example.ui.FormatUtils
import com.example.ui.components.GradientActionButton
import com.example.ui.components.StudioBadgePill
import com.example.ui.theme.BrandGradients
import com.example.ui.theme.ElectricIris
import com.example.ui.theme.StudioWhite

@Composable
fun ProfileBatchCard(
    profile: LoadedInstagramProfile,
    selectedShortcodes: Set<String>,
    isLoadingMore: Boolean,
    isBatchQueuing: Boolean,
    batchStatusText: String?,
    onTogglePost: (String) -> Unit,
    onInspectSinglePost: (ProfilePostItem) -> Unit,
    onSelectAll: () -> Unit,
    onSelectVideos: () -> Unit,
    onSelectImages: () -> Unit,
    onSelectCarousels: () -> Unit,
    onClearSelection: () -> Unit,
    onLoadMore: () -> Unit,
    onBatchDownload: () -> Unit,
    modifier: Modifier = Modifier
) {
    val videoCount = profile.posts.count { it.isVideo }
    val imageCount = profile.posts.count { !it.isVideo }
    val carouselCount = profile.posts.count { it.isCarousel }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("profile_batch_card"),
        shape = RoundedCornerShape(26.dp),
        color = StudioWhite,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = 8.dp
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            // Profile Header Row
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(BrandGradients.auroraHero)
                        .padding(3.dp)
                        .clip(CircleShape)
                        .background(StudioWhite)
                        .padding(2.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    if (!profile.avatarUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = profile.avatarUrl,
                            contentDescription = "@${profile.username} avatar",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "@${profile.username}",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (profile.isVerified) {
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = "Verified",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (profile.fullName.isNotBlank() && profile.fullName != profile.username) {
                        Text(
                            text = profile.fullName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    StudioBadgePill(
                        label = "${profile.posts.size} loaded · ${selectedShortcodes.size} selected",
                        gradient = BrandGradients.carouselIris
                    )
                }
            }

            if (profile.bio.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = profile.bio,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Stats Strip
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ProfileStatPill(
                    label = "Posts",
                    value = FormatUtils.formatCompactCount(profile.postsCount),
                    modifier = Modifier.weight(1f)
                )
                ProfileStatPill(
                    label = "Followers",
                    value = FormatUtils.formatCompactCount(profile.followersCount),
                    modifier = Modifier.weight(1f)
                )
                ProfileStatPill(
                    label = if (profile.followingCount > 0L) "Following" else "Loaded",
                    value = FormatUtils.formatCompactCount(
                        if (profile.followingCount > 0L) profile.followingCount else profile.posts.size.toLong()
                    ),
                    modifier = Modifier.weight(1f)
                )
            }

            if (profile.isPrivate || profile.posts.isEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = if (profile.isPrivate) {
                                "This account is private. Only public Instagram profiles can be loaded for batch downloads."
                            } else {
                                "No public posts were returned for @${profile.username}."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(14.dp))

                // Quick Select Filter Chips
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    item {
                        QuickSelectChip(
                            label = "All (${profile.posts.size})",
                            selected = selectedShortcodes.size == profile.posts.size,
                            onClick = onSelectAll,
                            testTag = "profile_select_all"
                        )
                    }
                    if (imageCount > 0) {
                        item {
                            QuickSelectChip(
                                label = "Photos ($imageCount)",
                                selected = false,
                                onClick = onSelectImages,
                                testTag = "profile_select_images"
                            )
                        }
                    }
                    if (videoCount > 0) {
                        item {
                            QuickSelectChip(
                                label = "Videos ($videoCount)",
                                selected = false,
                                onClick = onSelectVideos,
                                testTag = "profile_select_videos"
                            )
                        }
                    }
                    if (carouselCount > 0) {
                        item {
                            QuickSelectChip(
                                label = "Carousels ($carouselCount)",
                                selected = false,
                                onClick = onSelectCarousels,
                                testTag = "profile_select_carousels"
                            )
                        }
                    }
                    item {
                        QuickSelectChip(
                            label = "None",
                            selected = selectedShortcodes.isEmpty(),
                            onClick = onClearSelection,
                            testTag = "profile_select_none"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Tap to select · Long-press any post to inspect slides",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))

                // 3-Column Selectable Media Grid (nested cleanly inside LazyColumn)
                val rows = profile.posts.chunked(3)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { post ->
                                ProfilePostGridCell(
                                    post = post,
                                    selected = post.shortcode in selectedShortcodes,
                                    onToggle = { onTogglePost(post.shortcode) },
                                    onLongClick = { onInspectSinglePost(post) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(3 - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                // Load More Pagination Button or Public Embed Cap Notice
                if (profile.hasNextPage) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = onLoadMore,
                        enabled = !isLoadingMore,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("profile_load_more_button")
                    ) {
                        if (isLoadingMore) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Loading more posts…")
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Load More Posts")
                        }
                    }
                } else if (profile.postsCount > profile.posts.size) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Showing the latest ${profile.posts.size} of ${profile.postsCount} public posts exposed by Instagram without login.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Batch Queuing Progress Feedback
                if (isBatchQueuing && !batchStatusText.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = batchStatusText,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = MaterialTheme.colorScheme.secondary,
                                trackColor = StudioWhite
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                GradientActionButton(
                    text = if (isBatchQueuing) {
                        "Queueing Batch…"
                    } else {
                        "Batch Download (${selectedShortcodes.size})"
                    },
                    onClick = onBatchDownload,
                    enabled = selectedShortcodes.isNotEmpty() && !isBatchQueuing,
                    leadingIcon = Icons.Default.Download,
                    brush = BrandGradients.auroraHero,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_batch_download_button")
                )
            }
        }
    }
}

@Composable
private fun ProfileStatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 9.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun QuickSelectChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
        shape = RoundedCornerShape(50),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = StudioWhite,
            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier.testTag(testTag)
    )
}

@Composable
private fun ProfilePostGridCell(
    post: ProfilePostItem,
    selected: Boolean,
    onToggle: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderBrush = if (selected) {
        BrandGradients.carouselIris
    } else {
        Brush.linearGradient(listOf(MaterialTheme.colorScheme.outline, MaterialTheme.colorScheme.outline))
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(14.dp))
            .border(
                width = if (selected) 2.5.dp else 1.dp,
                brush = borderBrush,
                shape = RoundedCornerShape(14.dp)
            )
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .combinedClickable(
                onClick = onToggle,
                onLongClick = onLongClick
            )
            .testTag("profile_post_${post.shortcode}")
    ) {
        if (!post.thumbnailUrl.isNullOrBlank()) {
            AsyncImage(
                model = post.thumbnailUrl,
                contentDescription = post.caption.ifBlank { "Instagram post ${post.shortcode}" },
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (selected) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ElectricIris.copy(alpha = 0.22f))
            )
        }

        // Top-left selection check
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(5.dp)
                .size(22.dp)
                .clip(CircleShape)
                .background(
                    if (selected) BrandGradients.carouselIris
                    else Brush.linearGradient(listOf(Color.Black.copy(alpha = 0.45f), Color.Black.copy(alpha = 0.45f)))
                ),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Selected",
                    tint = StudioWhite,
                    modifier = Modifier.size(13.dp)
                )
            }
        }

        // Top-right media type indicator (Carousel count / Video badge)
        if (post.isCarousel) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color.Black.copy(alpha = 0.68f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Collections,
                        contentDescription = "Carousel post",
                        tint = StudioWhite,
                        modifier = Modifier.size(11.dp)
                    )
                    if (post.carouselCount > 1) {
                        Text(
                            text = "${post.carouselCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioWhite
                        )
                    }
                }
            }
        } else if (post.isVideo) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color.Black.copy(alpha = 0.68f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Videocam,
                    contentDescription = "Video post",
                    tint = StudioWhite,
                    modifier = Modifier
                        .padding(3.dp)
                        .size(12.dp)
                )
            }
        }
    }
}
