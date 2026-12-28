package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.DownloadTaskEntity
import com.example.data.model.DownloadStatus
import com.example.data.model.MediaKind
import com.example.ui.FormatUtils
import com.example.ui.components.StudioBadgePill
import com.example.ui.components.StudioEmptyState
import com.example.ui.theme.BrandGradients
import com.example.ui.theme.EmeraldMist
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.StudioWhite

@Composable
fun QueueScreen(
    tasks: List<DownloadTaskEntity>,
    onCancelTask: (Long) -> Unit,
    onRetryTask: (Long) -> Unit,
    onRemoveTask: (Long) -> Unit,
    onClearFinished: () -> Unit,
    onGoToFetch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeTasks = tasks.filter {
        it.status == DownloadStatus.QUEUED.name ||
            it.status == DownloadStatus.DOWNLOADING.name ||
            it.status == DownloadStatus.EXTRACTING_AUDIO.name
    }
    val finishedTasks = tasks.filterNot { it in activeTasks }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BrandGradients.softAuroraSurface),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Download Queue",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            brush = BrandGradients.headlineAccent
                        )
                    )
                    Text(
                        text = if (activeTasks.isEmpty()) "All transfers settled"
                        else "${activeTasks.size} active transfer${if (activeTasks.size > 1) "s" else ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (finishedTasks.isNotEmpty()) {
                    TextButton(
                        onClick = onClearFinished,
                        modifier = Modifier.testTag("queue_clear_finished_button")
                    ) {
                        Text("Clear Done", color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            if (tasks.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    StudioEmptyState(
                        illustrationRes = R.drawable.img_empty_queue_1798443666699,
                        title = stringResource(R.string.empty_queue_title),
                        subtitle = stringResource(R.string.empty_queue_subtitle),
                        actionLabel = "Inspect a Link",
                        onActionClick = onGoToFetch
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (activeTasks.isNotEmpty()) {
                        item {
                            Text(
                                text = "Active Transfers",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        items(activeTasks, key = { it.id }) { task ->
                            QueueTaskCard(
                                task = task,
                                onCancel = { onCancelTask(task.id) },
                                onRetry = { onRetryTask(task.id) },
                                onRemove = { onRemoveTask(task.id) }
                            )
                        }
                    }

                    if (finishedTasks.isNotEmpty()) {
                        item {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Completed & History",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        items(finishedTasks, key = { it.id }) { task ->
                            QueueTaskCard(
                                task = task,
                                onCancel = { onCancelTask(task.id) },
                                onRetry = { onRetryTask(task.id) },
                                onRemove = { onRemoveTask(task.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueTaskCard(
    task: DownloadTaskEntity,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onRemove: () -> Unit
) {
    val status = runCatching { DownloadStatus.valueOf(task.status) }.getOrDefault(DownloadStatus.QUEUED)
    val kind = runCatching { MediaKind.valueOf(task.mediaKind) }.getOrDefault(MediaKind.VIDEO)

    val progressFraction = if (task.totalBytes > 0L) {
        (task.bytesDownloaded.toFloat() / task.totalBytes.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val animatedProgress by animateFloatAsState(targetValue = progressFraction, label = "downloadProgress")

    val (badgeBg, badgeFg) = when (status) {
        DownloadStatus.COMPLETED -> EmeraldMist to EmeraldSuccess
        DownloadStatus.FAILED, DownloadStatus.CANCELLED ->
            MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.error
        DownloadStatus.EXTRACTING_AUDIO ->
            MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("queue_task_card_${task.id}"),
        shape = RoundedCornerShape(22.dp),
        color = StudioWhite,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = 4.dp
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            when (kind) {
                                MediaKind.AUDIO -> BrandGradients.audioTeal
                                MediaKind.IMAGE, MediaKind.THUMBNAIL -> BrandGradients.carouselIris
                                MediaKind.VIDEO -> BrandGradients.sunsetPrimary
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (!task.thumbnailUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = task.thumbnailUrl,
                            contentDescription = task.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = when (kind) {
                                MediaKind.AUDIO -> Icons.Default.Audiotrack
                                MediaKind.IMAGE, MediaKind.THUMBNAIL -> Icons.Default.Image
                                MediaKind.VIDEO -> Icons.Default.Videocam
                            },
                            contentDescription = null,
                            tint = StudioWhite
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StudioBadgePill(
                            label = status.label,
                            containerColor = badgeBg,
                            contentColor = badgeFg,
                            icon = when (status) {
                                DownloadStatus.COMPLETED -> Icons.Default.CheckCircle
                                DownloadStatus.FAILED -> Icons.Default.ErrorOutline
                                else -> null
                            }
                        )
                        Text(
                            text = "@${task.authorHandle}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                when (status) {
                    DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING, DownloadStatus.EXTRACTING_AUDIO -> {
                        IconButton(onClick = onCancel) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.action_cancel)
                            )
                        }
                    }
                    DownloadStatus.FAILED, DownloadStatus.CANCELLED -> {
                        IconButton(onClick = onRetry) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = stringResource(R.string.action_retry),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = onRemove) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Remove task",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    DownloadStatus.COMPLETED -> {
                        IconButton(onClick = onRemove) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Dismiss completed task",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (status == DownloadStatus.DOWNLOADING || status == DownloadStatus.EXTRACTING_AUDIO || status == DownloadStatus.QUEUED) {
                Spacer(modifier = Modifier.height(12.dp))
                if (status == DownloadStatus.DOWNLOADING && task.totalBytes > 0L) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animatedProgress.coerceIn(0.03f, 1f))
                                .height(7.dp)
                                .clip(RoundedCornerShape(50))
                                .background(BrandGradients.progressRainbow)
                        )
                    }
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(50)),
                        color = if (status == DownloadStatus.EXTRACTING_AUDIO) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (task.totalBytes > 0L) {
                            "${FormatUtils.formatBytes(task.bytesDownloaded)} / ${FormatUtils.formatBytes(task.totalBytes)}"
                        } else {
                            FormatUtils.formatBytes(task.bytesDownloaded)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (status == DownloadStatus.DOWNLOADING && task.totalBytes > 0L) {
                        Text(
                            text = "${(animatedProgress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            } else if (status == DownloadStatus.COMPLETED) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${FormatUtils.formatBytes(task.bytesDownloaded)} · ${FormatUtils.formatRelativeDate(task.completedAt ?: task.createdAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldSuccess
                )
            } else if (!task.errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = task.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
