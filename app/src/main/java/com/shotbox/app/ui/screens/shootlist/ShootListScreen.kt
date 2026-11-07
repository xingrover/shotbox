package com.shotbox.app.ui.screens.shootlist

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shotbox.app.R
import com.shotbox.app.data.local.entity.Scene
import com.shotbox.app.data.local.entity.Shot
import com.shotbox.app.domain.model.AspectRatio
import com.shotbox.app.domain.model.CameraMove
import com.shotbox.app.domain.model.ShotSize
import com.shotbox.app.domain.model.ShotStatus
import com.shotbox.app.ui.common.rememberShotBoxViewModelFactory
import com.shotbox.app.ui.components.EmptyState
import com.shotbox.app.ui.components.LoadingScreen
import com.shotbox.app.ui.components.shots.ShotArtwork
import com.shotbox.app.ui.components.shots.ShotEyebrow
import com.shotbox.app.ui.components.shots.ShotFilterChip
import com.shotbox.app.ui.components.shots.ShotMono
import com.shotbox.app.ui.components.shots.ShotProgressRing
import com.shotbox.app.ui.components.shots.ShotSceneBadge
import com.shotbox.app.ui.components.shots.ShotSnackbarHost
import com.shotbox.app.ui.components.shots.ShotStatusDot
import com.shotbox.app.ui.components.shots.ShotSubtitleTopBar
import com.shotbox.app.ui.components.shots.ShotViewerDialog
import com.shotbox.app.ui.components.shots.ShootAllDoneCard
import com.shotbox.app.ui.components.shots.ShootEmptyState
import com.shotbox.app.ui.components.shots.displaySceneNumber
import com.shotbox.app.ui.components.shots.formatShotDuration
import com.shotbox.app.ui.components.shots.shotStatusColor
import com.shotbox.app.ui.theme.ShotBoxDimens
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ShootListScreen(
    projectId: Long,
    onBack: () -> Unit,
    onOpenOnSet: () -> Unit = {},
) {
    val viewModel: ShootListViewModel = viewModel(
        factory = rememberShotBoxViewModelFactory(projectId = projectId),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current

    var viewerShotId by remember { mutableStateOf<Long?>(null) }
    var batchSceneId by remember { mutableStateOf<Long?>(null) }

    val success = state as? ShootListUiState.Success
    val batchScene = success?.scenes?.firstOrNull { it.scene.id == batchSceneId }
    val batchCount = batchScene?.shots?.count {
        ShotStatus.fromStorage(it.status) != ShotStatus.DONE
    } ?: 0

    fun notifyStatus(messageRes: Int, undo: () -> Unit) {
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = context.getString(messageRes),
                actionLabel = context.getString(R.string.ui_shots_action_undo),
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) undo()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { ShotSnackbarHost(hostState = snackbarHostState) },
        topBar = {
            ShotSubtitleTopBar(
                title = success?.project?.name ?: stringResource(R.string.screen_shoot_list),
                subtitle = stringResource(R.string.ui_shots_list_subtitle),
                onBack = onBack,
                actions = {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                        ),
                    ) {
                        Row(
                            modifier = Modifier
                                .height(48.dp)
                                .clickable(onClick = onOpenOnSet)
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.ui_onset_entry),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        when (val current = state) {
            ShootListUiState.Loading -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                LoadingScreen()
            }

            is ShootListUiState.Error -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                EmptyState(
                    title = stringResource(current.messageRes),
                    description = stringResource(R.string.ui_shots_error_hint),
                )
            }

            is ShootListUiState.Success -> {
                val visibleScenes = current.visibleScenes
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .navigationBarsPadding(),
                    contentPadding = PaddingValues(bottom = ShotBoxDimens.Space24),
                ) {
                    item(key = "progress") {
                        ShootProgressCard(
                            stats = current.stats,
                            modifier = Modifier.padding(
                                start = ShotBoxDimens.Space16,
                                end = ShotBoxDimens.Space16,
                                top = ShotBoxDimens.Space8,
                                bottom = ShotBoxDimens.Space4,
                            ),
                        )
                    }
                    item(key = "filters") {
                        ShootFilterRow(
                            stats = current.stats,
                            selected = current.filter,
                            onSelect = viewModel::setFilter,
                        )
                    }
                    if (current.stats.allDone) {
                        item(key = "all-done") {
                            ShootAllDoneCard(
                                total = current.stats.total,
                                modifier = Modifier.padding(
                                    horizontal = ShotBoxDimens.Space16,
                                    vertical = ShotBoxDimens.Space8,
                                ),
                            )
                        }
                    }
                    if (visibleScenes.isEmpty()) {
                        item(key = "empty") {
                            ShootEmptyState(
                                title = stringResource(
                                    if (current.stats.total == 0) {
                                        R.string.ui_shots_no_shots_title
                                    } else {
                                        R.string.ui_shots_no_match_title
                                    },
                                ),
                                body = stringResource(
                                    if (current.stats.total == 0) {
                                        R.string.ui_shots_no_shots_body
                                    } else {
                                        R.string.ui_shots_no_match_body
                                    },
                                ),
                            )
                        }
                    } else {
                        visibleScenes.forEach { sceneWithShots ->
                            val fullScene = current.scenes.firstOrNull {
                                it.scene.id == sceneWithShots.scene.id
                            }
                            item(key = "scene-${sceneWithShots.scene.id}") {
                                SceneHeader(
                                    scene = sceneWithShots.scene,
                                    shots = fullScene?.shots ?: sceneWithShots.shots,
                                    onMarkSceneDone = {
                                        batchSceneId = sceneWithShots.scene.id
                                    },
                                )
                            }
                            items(
                                items = sceneWithShots.shots,
                                key = { shot -> "shot-${shot.id}" },
                            ) { shot ->
                                ShotRow(
                                    shot = shot,
                                    onToggle = {
                                        val previous = ShotStatus.fromStorage(shot.status)
                                        viewModel.toggleStatus(shot.id)
                                        notifyStatus(
                                            messageRes = if (previous == ShotStatus.DONE) {
                                                R.string.ui_shots_toggle_todo
                                            } else {
                                                R.string.ui_shots_toggle_done
                                            },
                                            undo = { viewModel.setStatus(shot.id, previous) },
                                        )
                                    },
                                    onLongPress = {
                                        val previous = ShotStatus.fromStorage(shot.status)
                                        viewModel.setStatus(shot.id, ShotStatus.RESHOOT)
                                        notifyStatus(
                                            messageRes = R.string.ui_shots_mark_reshoot,
                                            undo = { viewModel.setStatus(shot.id, previous) },
                                        )
                                    },
                                    onOpenViewer = { viewerShotId = shot.id },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (batchSceneId != null && success != null && batchScene != null) {
        AlertDialog(
            onDismissRequest = { batchSceneId = null },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = {
                Text(stringResource(R.string.ui_shots_batch_title, batchCount))
            },
            text = { Text(stringResource(R.string.ui_shots_batch_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val sceneId = batchSceneId
                        batchSceneId = null
                        if (sceneId != null) {
                            viewModel.batchMarkSceneDone(sceneId)
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    context.getString(R.string.ui_shots_batch_done),
                                    duration = SnackbarDuration.Short,
                                )
                            }
                        }
                    },
                ) {
                    Text(
                        text = stringResource(R.string.ui_shots_action_confirm),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { batchSceneId = null }) {
                    Text(
                        text = stringResource(R.string.ui_shots_action_cancel),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
        )
    }

    val viewerShots = success?.allShots.orEmpty()
    val viewerId = viewerShotId
    if (viewerId != null && viewerShots.isNotEmpty()) {
        ShotViewerDialog(
            shots = viewerShots,
            initialShotId = viewerId,
            aspectRatio = AspectRatio.fromStorage(success?.project?.aspectRatio),
            onDismiss = { viewerShotId = null },
            onMarkDone = { shotId -> viewModel.setStatus(shotId, ShotStatus.DONE) },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShootProgressCard(
    stats: ShootStats,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(colors.surface, colors.surface),
                ),
            )
            .border(1.dp, colors.outline, shape)
            .drawBehind {
                drawCircle(
                    color = colors.primary.copy(alpha = 0.05f),
                    radius = size.width * 0.55f,
                    center = Offset(size.width, 0f),
                )
            }
            .padding(ShotBoxDimens.Space16),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ShotProgressRing(done = stats.done, total = stats.total)
        Spacer(Modifier.width(ShotBoxDimens.Space16))
        Column(Modifier.weight(1f)) {
            ShotEyebrow(
                text = stringResource(R.string.ui_shots_progress_eyebrow, stats.percent),
                color = colors.primary.copy(alpha = 0.9f),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(
                    R.string.ui_shots_progress_headline,
                    stats.done,
                    stats.total,
                ),
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(
                    R.string.ui_shots_progress_remaining,
                    formatShotDuration(stats.remainingSec),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
            )
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                StatsItem(status = ShotStatus.TODO, count = stats.todo)
                StatsItem(status = ShotStatus.DONE, count = stats.done)
                StatsItem(status = ShotStatus.RESHOOT, count = stats.reshoot)
            }
        }
    }
}

@Composable
private fun StatsItem(status: ShotStatus, count: Int) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ShotStatusDot(status = status, size = 6.dp)
        Text(
            text = stringResource(status.labelRes),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            maxLines = 1,
        )
        Text(
            text = count.toString(),
            color = shotStatusColor(status),
            fontFamily = ShotMono,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun ShootFilterRow(
    stats: ShootStats,
    selected: ShootFilter,
    onSelect: (ShootFilter) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(
            horizontal = ShotBoxDimens.Space16,
            vertical = ShotBoxDimens.Space8,
        ),
        horizontalArrangement = Arrangement.spacedBy(ShotBoxDimens.Space8),
    ) {
        items(items = ShootFilter.entries, key = { it.name }) { filter ->
            val count = when (filter) {
                ShootFilter.ALL -> stats.total
                ShootFilter.TODO -> stats.todo
                ShootFilter.DONE -> stats.done
                ShootFilter.RESHOOT -> stats.reshoot
            }
            val label = if (filter == ShootFilter.ALL) {
                stringResource(R.string.ui_shots_filter_all)
            } else {
                stringResource(filter.status!!.labelRes)
            }
            ShotFilterChip(
                label = label,
                count = count,
                selected = selected == filter,
                onClick = { onSelect(filter) },
            )
        }
    }
}

@Composable
private fun SceneHeader(
    scene: Scene,
    shots: List<Shot>,
    onMarkSceneDone: () -> Unit,
) {
    val doneCount = shots.count { ShotStatus.fromStorage(it.status) == ShotStatus.DONE }
    val allDone = shots.isNotEmpty() && doneCount == shots.size
    val colors = MaterialTheme.colorScheme

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = ShotBoxDimens.Space16,
                end = ShotBoxDimens.Space16,
                top = ShotBoxDimens.Space16,
                bottom = ShotBoxDimens.Space4,
            )
            .heightIn(min = 44.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(
            modifier = Modifier
                .width(4.dp)
                .height(26.dp)
                .clip(RoundedCornerShape(1.dp))
                .background(colors.surfaceVariant),
        ) {
            val stripe = 2.dp.toPx()
            val step = 6.dp.toPx()
            var start = -size.height
            while (start < size.width + size.height) {
                drawLine(
                    color = colors.primary.copy(alpha = 0.35f),
                    start = Offset(start, size.height),
                    end = Offset(start + size.height, 0f),
                    strokeWidth = stripe,
                )
                start += step
            }
        }
        Spacer(Modifier.width(ShotBoxDimens.Space8))
        ShotSceneBadge(
            text = stringResource(
                R.string.ui_shots_scene_number,
                displaySceneNumber(scene.number),
            ),
        )
        Spacer(Modifier.width(ShotBoxDimens.Space8))
        Column(Modifier.weight(1f)) {
            Text(
                text = scene.title.ifBlank { scene.location },
                style = MaterialTheme.typography.titleSmall,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (scene.location.isNotBlank() && scene.title.isNotBlank()) {
                Text(
                    text = scene.location,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(ShotBoxDimens.Space8))
        Text(
            text = stringResource(R.string.ui_shots_scene_done, doneCount, shots.size),
            color = if (allDone) colors.secondary else colors.onSurfaceVariant,
            fontFamily = ShotMono,
            fontSize = 11.sp,
            maxLines = 1,
        )
        if (!allDone) {
            Spacer(Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onMarkSceneDone),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = stringResource(R.string.ui_shots_scene_mark_done),
                    tint = colors.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShotRow(
    shot: Shot,
    onToggle: () -> Unit,
    onLongPress: () -> Unit,
    onOpenViewer: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val status = ShotStatus.fromStorage(shot.status)
    val shape = RoundedCornerShape(12.dp)
    val statusLabel = stringResource(status.labelRes)
    val toggleDescription = stringResource(R.string.ui_shots_status_toggle) + " · " + statusLabel

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ShotBoxDimens.Space16, vertical = 3.dp)
            .combinedClickable(onClick = onToggle, onLongClick = onLongPress),
        shape = shape,
        color = if (status == ShotStatus.DONE) {
            colors.secondary.copy(alpha = 0.05f)
        } else {
            colors.surface
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (status == ShotStatus.RESHOOT) {
                colors.error.copy(alpha = 0.35f)
            } else {
                colors.outline
            },
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .semantics { contentDescription = toggleDescription }
                    .clickable(onClick = onToggle),
                contentAlignment = Alignment.Center,
            ) {
                StatusCircle(status = status)
            }
            Box(
                modifier = Modifier
                    .size(width = 72.dp, height = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenViewer),
            ) {
                ShotArtwork(
                    imageUri = shot.imageUri,
                    seed = shot.id.toInt(),
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = shot.shotNumber,
                        color = if (status == ShotStatus.DONE) {
                            colors.onSurface
                        } else {
                            colors.primary
                        },
                        fontFamily = ShotMono,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(ShotSize.fromStorage(shot.shotSize).labelRes) +
                            " · " +
                            stringResource(CameraMove.fromStorage(shot.cameraMove).labelRes),
                        color = colors.onSurfaceVariant,
                        fontSize = 11.sp,
                        maxLines = 1,
                    )
                    if (status == ShotStatus.RESHOOT) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = statusLabel,
                            color = colors.error,
                            fontSize = 10.sp,
                            maxLines = 1,
                        )
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = shot.description.ifBlank {
                        stringResource(R.string.ui_shots_shot_fallback)
                    },
                    color = colors.onSurface,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(ShotBoxDimens.Space8))
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = formatShotDuration(shot.durationSec),
                    color = colors.onSurfaceVariant,
                    fontFamily = ShotMono,
                    fontSize = 11.sp,
                    maxLines = 1,
                )
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable(onClick = onOpenViewer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = stringResource(R.string.ui_shots_view_reference),
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusCircle(status: ShotStatus) {
    val tint = shotStatusColor(status)
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(
                when (status) {
                    ShotStatus.DONE -> tint
                    ShotStatus.RESHOOT -> tint.copy(alpha = 0.12f)
                    ShotStatus.TODO -> Color.Transparent
                },
            )
            .border(
                width = 1.5.dp,
                color = when (status) {
                    ShotStatus.DONE -> tint
                    ShotStatus.RESHOOT -> tint.copy(alpha = 0.6f)
                    ShotStatus.TODO -> colors.onSurfaceVariant.copy(alpha = 0.45f)
                },
                shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        when (status) {
            ShotStatus.DONE -> Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = colors.background,
                modifier = Modifier.size(22.dp),
            )

            ShotStatus.RESHOOT -> Box(
                Modifier
                    .size(10.dp)
                    .background(tint, CircleShape),
            )

            ShotStatus.TODO -> Unit
        }
    }
}
