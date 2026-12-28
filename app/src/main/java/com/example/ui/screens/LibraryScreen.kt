package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.LibraryItemEntity
import com.example.data.model.LibraryFilter
import com.example.data.model.LibraryLayout
import com.example.data.model.MediaKind
import com.example.ui.FormatUtils
import com.example.ui.LibraryUiState
import com.example.ui.components.StudioEmptyState
import com.example.ui.theme.BrandGradients
import com.example.ui.theme.StudioWhite

@Composable
fun LibraryScreen(
    uiState: LibraryUiState,
    onSearchChange: (String) -> Unit,
    onFilterSelected: (LibraryFilter) -> Unit,
    onToggleLayout: () -> Unit,
    onOpenItem: (LibraryItemEntity) -> Unit,
    onExtractAudio: (LibraryItemEntity) -> Unit,
    onShareItem: (LibraryItemEntity) -> Unit,
    onDeleteItem: (LibraryItemEntity) -> Unit,
    onGoToFetch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BrandGradients.softAuroraSurface)
    ) {
        // Header Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, top = 18.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Vault Library",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold,
                        brush = BrandGradients.headlineAccent
                    )
                )
                Text(
                    text = "${uiState.items.size} archived item${if (uiState.items.size == 1) "" else "s"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = CircleShape,
                color = StudioWhite,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shadowElevation = 2.dp
            ) {
                IconButton(
                    onClick = onToggleLayout,
                    modifier = Modifier.testTag("library_layout_toggle")
                ) {
                    Icon(
                        imageVector = if (uiState.layout == LibraryLayout.GRID) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                        contentDescription = "Toggle grid or list view",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Elevated Search Bar
        OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = onSearchChange,
            placeholder = {
                Text(
                    text = stringResource(R.string.search_library_hint),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
            },
            trailingIcon = {
                if (uiState.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                focusedContainerColor = StudioWhite,
                unfocusedContainerColor = StudioWhite
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .testTag("library_search_field")
        )

        // Vivid Filter Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(LibraryFilter.entries) { filter ->
                val selected = filter == uiState.activeFilter
                val (selectedBg, selectedFg) = when (filter) {
                    LibraryFilter.AUDIO -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                    LibraryFilter.CAROUSELS -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                    else -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                }
                FilterChip(
                    selected = selected,
                    onClick = { onFilterSelected(filter) },
                    label = { Text(filter.label, style = MaterialTheme.typography.labelMedium) },
                    shape = RoundedCornerShape(50),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = StudioWhite,
                        selectedContainerColor = selectedBg,
                        selectedLabelColor = selectedFg
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier.testTag("library_filter_${filter.name.lowercase()}")
                )
            }
        }

        if (uiState.items.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                val filteredOut = uiState.searchQuery.isNotBlank() || uiState.activeFilter != LibraryFilter.ALL
                StudioEmptyState(
                    illustrationRes = R.drawable.img_empty_vault_1798443710046,
                    title = if (filteredOut) "No matching saves" else stringResource(R.string.empty_library_title),
                    subtitle = if (filteredOut) "Try a different search keyword or switch filter chips."
                    else stringResource(R.string.empty_library_subtitle),
                    actionLabel = if (filteredOut) "Show All" else "Go to Fetch",
                    onActionClick = {
                        if (filteredOut) {
                            onSearchChange("")
                            onFilterSelected(LibraryFilter.ALL)
                        } else {
                            onGoToFetch()
                        }
                    }
                )
            }
        } else if (uiState.layout == LibraryLayout.GRID) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 160.dp),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(uiState.items, key = { it.id }) { item ->
                    LibraryGridCard(
                        item = item,
                        onOpen = { onOpenItem(item) },
                        onExtractAudio = { onExtractAudio(item) },
                        onShare = { onShareItem(item) },
                        onOpenSource = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.sourceUrl)))
                            }
                        },
                        onDelete = { onDeleteItem(item) }
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(uiState.items, key = { it.id }) { item ->
                    LibraryListRow(
                        item = item,
                        onOpen = { onOpenItem(item) },
                        onExtractAudio = { onExtractAudio(item) },
                        onShare = { onShareItem(item) },
                        onOpenSource = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.sourceUrl)))
                            }
                        },
                        onDelete = { onDeleteItem(item) }
                    )
                }
            }
        }
    }
}

@Composable
private fun LibraryGridCard(
    item: LibraryItemEntity,
    onOpen: () -> Unit,
    onExtractAudio: () -> Unit,
    onShare: () -> Unit,
    onOpenSource: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val isAudio = item.mediaKind == MediaKind.AUDIO.name
    val isVideo = item.mediaKind == MediaKind.VIDEO.name

    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(22.dp),
        color = StudioWhite,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = 5.dp
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 5f)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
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
                            modifier = Modifier.size(52.dp)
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

                if (isVideo) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(BrandGradients.sunsetPrimary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Play video",
                            tint = StudioWhite,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                if (item.durationMs > 0L) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.Black.copy(alpha = 0.7f),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = FormatUtils.formatDuration(item.durationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioWhite,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }

                Box(modifier = Modifier.align(Alignment.TopEnd)) {
                    IconButton(onClick = { menuExpanded = true }) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.48f),
                            modifier = Modifier.size(30.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "More options",
                                    tint = StudioWhite,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    ItemActionMenu(
                        expanded = menuExpanded,
                        isVideo = isVideo,
                        onDismiss = { menuExpanded = false },
                        onPlay = onOpen,
                        onExtractAudio = onExtractAudio,
                        onShare = onShare,
                        onOpenSource = onOpenSource,
                        onDelete = onDelete
                    )
                }
            }

            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                Text(
                    text = "@${item.authorHandle}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${item.mediaKind} · ${FormatUtils.formatBytes(item.sizeBytes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isAudio) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun LibraryListRow(
    item: LibraryItemEntity,
    onOpen: () -> Unit,
    onExtractAudio: () -> Unit,
    onShare: () -> Unit,
    onOpenSource: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val isAudio = item.mediaKind == MediaKind.AUDIO.name
    val isVideo = item.mediaKind == MediaKind.VIDEO.name

    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(20.dp),
        color = StudioWhite,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = 3.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isAudio) BrandGradients.audioTeal else BrandGradients.sunsetPrimary),
                contentAlignment = Alignment.Center
            ) {
                if (isAudio) {
                    Icon(
                        imageVector = Icons.Default.Audiotrack,
                        contentDescription = item.displayName,
                        tint = StudioWhite,
                        modifier = Modifier.size(28.dp)
                    )
                } else {
                    AsyncImage(
                        model = item.thumbnailUrl ?: item.mediaStoreUri,
                        contentDescription = item.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "@${item.authorHandle} · ${FormatUtils.formatRelativeDate(item.savedAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${item.mediaKind} · ${FormatUtils.formatBytes(item.sizeBytes)}" +
                        if (item.durationMs > 0L) " · ${FormatUtils.formatDuration(item.durationMs)}" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isAudio) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                )
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "More options"
                    )
                }
                ItemActionMenu(
                    expanded = menuExpanded,
                    isVideo = isVideo,
                    onDismiss = { menuExpanded = false },
                    onPlay = onOpen,
                    onExtractAudio = onExtractAudio,
                    onShare = onShare,
                    onOpenSource = onOpenSource,
                    onDelete = onDelete
                )
            }
        }
    }
}

@Composable
private fun ItemActionMenu(
    expanded: Boolean,
    isVideo: Boolean,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    onExtractAudio: () -> Unit,
    onShare: () -> Unit,
    onOpenSource: () -> Unit,
    onDelete: () -> Unit
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text("Open / Play") },
            leadingIcon = { Icon(if (isVideo) Icons.Default.PlayArrow else Icons.Default.Image, contentDescription = null) },
            onClick = {
                onDismiss()
                onPlay()
            }
        )
        if (isVideo) {
            DropdownMenuItem(
                text = { Text("Extract Audio (M4A)") },
                leadingIcon = { Icon(Icons.Default.Audiotrack, contentDescription = null) },
                onClick = {
                    onDismiss()
                    onExtractAudio()
                }
            )
        }
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_share)) },
            leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
            onClick = {
                onDismiss()
                onShare()
            }
        )
        DropdownMenuItem(
            text = { Text("Open on Instagram") },
            leadingIcon = { Icon(Icons.Default.OpenInBrowser, contentDescription = null) },
            onClick = {
                onDismiss()
                onOpenSource()
            }
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_delete)) },
            leadingIcon = {
                Icon(
                    Icons.Default.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            onClick = {
                onDismiss()
                onDelete()
            }
        )
    }
}
