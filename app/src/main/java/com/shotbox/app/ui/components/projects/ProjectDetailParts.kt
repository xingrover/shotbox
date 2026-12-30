package com.shotbox.app.ui.components.projects

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.shotbox.app.R
import com.shotbox.app.data.local.entity.Project
import com.shotbox.app.data.local.entity.Scene
import com.shotbox.app.data.local.entity.Shot
import com.shotbox.app.data.local.relation.SceneWithShots
import com.shotbox.app.domain.model.AspectRatio
import com.shotbox.app.domain.model.CameraMove
import com.shotbox.app.domain.model.ShotSize
import com.shotbox.app.domain.model.ShotStatus
import com.shotbox.app.ui.theme.ShotBoxDimens
import com.shotbox.app.ui.theme.ShotBoxError
import com.shotbox.app.ui.theme.ShotBoxOutline
import com.shotbox.app.ui.theme.ShotBoxOutlineVariant
import com.shotbox.app.ui.theme.cardSurfaceBrush
import com.shotbox.app.ui.theme.ShotBoxPrimary
import com.shotbox.app.ui.theme.ShotBoxSecondary
import kotlin.math.roundToInt

@Composable
fun ProjectDetailTopBar(
    projectName: String,
    projectIndex: String,
    onBack: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onExport: () -> Unit,
    onChangeCover: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = ShotBoxDimens.Space8),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.Default.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = projectName,
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    text = stringResource(R.string.ui_projects_detail_subtitle, projectIndex),
                    style = MaterialTheme.typography.labelSmall.merge(MonoTextStyle).copy(
                        letterSpacing = 1.1.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.ui_projects_more_actions),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(stringResource(R.string.ui_projects_menu_change_cover))
                        },
                        onClick = {
                            menuOpen = false
                            onChangeCover()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.ui_projects_menu_rename)) },
                        onClick = {
                            menuOpen = false
                            onRename()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.ui_projects_menu_duplicate)) },
                        onClick = {
                            menuOpen = false
                            onDuplicate()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.ui_projects_menu_export)) },
                        onClick = {
                            menuOpen = false
                            onExport()
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.ui_projects_menu_delete),
                                color = ShotBoxError,
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onDelete()
                        },
                    )
                }
            }
        }
        HorizontalDivider(color = ShotBoxOutline.copy(alpha = 0.6f))
    }
}

/**
 * Detail hero: always the 16:9 project cover, using the custom picture when
 * present and the generated art otherwise. The stored aspect ratio is metadata
 * only and never resizes or crops this frame.
 */
@Composable
fun HeroPreview(
    project: Project,
    scene: Scene?,
    totalDurationSec: Int,
    modifier: Modifier = Modifier,
    onChangeCover: () -> Unit = {},
) {
    val shape = RoundedCornerShape(20.dp)
    val projectName = project.name.ifBlank {
        stringResource(R.string.ui_projects_cover_untitled)
    }
    val coverDescription = stringResource(
        R.string.ui_projects_cover_preview_description,
        projectName,
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 8.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.10f),
                spotColor = Color.Black.copy(alpha = 0.14f),
            )
            .clip(shape)
            .background(cardSurfaceBrush())
            .border(1.dp, ShotBoxOutlineVariant, shape)
            .padding(10.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFFF1EFEA))
                .clickable(onClick = onChangeCover)
                .semantics { contentDescription = coverDescription },
        ) {
            ProjectCoverLayer(
                coverColor = project.coverColor,
                coverImageUri = project.coverImageUri,
                seed = project.id,
                modifier = Modifier.fillMaxSize(),
            )
            CoverTitleChip(
                text = projectName,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 10.dp, end = 100.dp, bottom = 10.dp),
            )
            OverlayBadge(
                text = stringResource(R.string.ui_projects_detail_cover_frame),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp),
            )
            // Tapping the cover anywhere edits it; the pill advertises that.
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 10.dp, bottom = 10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.92f))
                    .clickable(onClick = onChangeCover)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = stringResource(R.string.ui_projects_cover_edit_short),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (scene != null) {
                Text(
                    text = stringResource(
                        R.string.ui_projects_detail_hero_scene,
                        formatSceneNumber(scene.number),
                        scene.title.ifBlank { stringResource(R.string.ui_projects_scene_untitled) },
                    ),
                    style = MaterialTheme.typography.labelSmall.merge(MonoTextStyle),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            } else {
                Text(
                    text = stringResource(R.string.ui_projects_detail_cover_frame),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = formatTimecode(totalDurationSec),
                style = MaterialTheme.typography.labelSmall.merge(MonoTextStyle),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(6.dp))
            Box(
                Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(ShotBoxError),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = stringResource(R.string.ui_projects_detail_rec),
                style = MaterialTheme.typography.labelSmall.merge(MonoTextStyle),
                color = ShotBoxError,
            )
        }
    }
}

@Composable
fun ProjectStatsStrip(
    shotCount: Int,
    totalDurationSec: Int,
    doneCount: Int,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(20.dp)
    val fraction = if (shotCount == 0) 0f else doneCount.toFloat() / shotCount
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 8.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.10f),
                spotColor = Color.Black.copy(alpha = 0.14f),
            )
            .clip(shape)
            .background(cardSurfaceBrush())
            .border(1.dp, ShotBoxOutlineVariant, shape),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatCell(
                value = shotCount.toString(),
                label = stringResource(R.string.ui_projects_detail_stats_shots),
                modifier = Modifier.weight(1f),
            )
            StatDivider()
            StatCell(
                value = formatDuration(totalDurationSec),
                label = stringResource(R.string.ui_projects_detail_stats_duration),
                modifier = Modifier.weight(1f),
            )
            StatDivider()
            StatCell(
                value = doneCount.toString(),
                label = stringResource(R.string.ui_projects_detail_stats_done),
                accent = true,
                modifier = Modifier.weight(1f),
            )
        }
        ThinProgressBar(
            fraction = fraction,
            modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp),
        )
    }
}

@Composable
private fun StatCell(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall.merge(MonoTextStyle),
            color = if (accent) ShotBoxPrimary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun StatDivider() {
    Box(
        Modifier
            .width(1.dp)
            .height(28.dp)
            .background(ShotBoxOutline),
    )
}

@Composable
fun DetailQuickActions(
    doneCount: Int,
    shotCount: Int,
    onOpenShootList: () -> Unit,
    onExport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ShotBoxDimens.Space12),
    ) {
        OutlinedButton(
            onClick = onOpenShootList,
            modifier = Modifier
                .weight(1.1f)
                .height(48.dp),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, ShotBoxOutlineVariant),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
            contentPadding = PaddingValues(horizontal = 12.dp),
        ) {
            Icon(
                imageVector = Icons.Default.List,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.ui_projects_detail_action_shoot_list),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.ui_projects_detail_shoot_count, doneCount, shotCount),
                style = MaterialTheme.typography.labelSmall.merge(MonoTextStyle),
                color = ShotBoxSecondary,
                maxLines = 1,
            )
        }
        Button(
            onClick = onExport,
            modifier = Modifier
                .weight(1f)
                .height(48.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ShotBoxPrimary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            contentPadding = PaddingValues(horizontal = 12.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Share,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.ui_projects_detail_action_export),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun StoryboardHeader(
    sceneCount: Int,
    shotCount: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.ui_projects_detail_storyboard),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = stringResource(
                R.string.ui_projects_detail_storyboard_count,
                sceneCount,
                shotCount,
            ),
            style = MaterialTheme.typography.labelSmall.merge(MonoTextStyle),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun SceneHeader(
    scene: SceneWithShots,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onAddShot: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember(scene.scene.id) { mutableStateOf(false) }
    val done = scene.shots.count { ShotStatus.fromStorage(it.status) == ShotStatus.DONE }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ClapperStripe(
            Modifier
                .width(4.dp)
                .height(40.dp),
        )
        Spacer(Modifier.width(10.dp))
        SceneNumberBadge(scene.scene.number)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(
                    R.string.ui_projects_scene_title,
                    formatSceneNumber(scene.scene.number),
                    scene.scene.title.ifBlank {
                        stringResource(R.string.ui_projects_scene_untitled)
                    },
                ),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(12.dp),
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    text = scene.scene.location.ifBlank {
                        stringResource(R.string.ui_projects_scene_location_unknown)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(6.dp))
                ClockGlyph(
                    modifier = Modifier.size(11.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                )
                Spacer(Modifier.width(3.dp))
                SceneTimeChip(stringResource(sceneTimeLabelRes(scene.scene.timeOfDay)))
            }
        }
        Spacer(Modifier.width(6.dp))
        SceneDonePill(done = done, total = scene.shots.size)
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = stringResource(R.string.ui_projects_more_actions),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.ui_projects_scene_menu_edit)) },
                    onClick = {
                        menuOpen = false
                        onEdit()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.ui_projects_scene_menu_add_shot)) },
                    onClick = {
                        menuOpen = false
                        onAddShot()
                    },
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            text = stringResource(R.string.ui_projects_scene_menu_delete),
                            color = ShotBoxError,
                        )
                    },
                    onClick = {
                        menuOpen = false
                        onDelete()
                    },
                )
            }
        }
    }
}

@Composable
fun ShotCard(
    shot: Shot,
    coverColor: Int,
    index: Int,
    shotCount: Int,
    onOpen: () -> Unit,
    onMoveTo: (Int) -> Unit,
    modifier: Modifier = Modifier,
    /** Small chip naming the owning scene; only shown in the flat 剪辑顺序 list. */
    sceneLabel: String? = null,
    /** Badge with the final-cut position (e.g. `剪辑 03`); timeline list only. */
    orderLabel: String? = null,
) {
    val shape = RoundedCornerShape(16.dp)
    val haptics = LocalHapticFeedback.current
    val moveUpLabel = stringResource(R.string.ui_projects_shot_move_up)
    val moveDownLabel = stringResource(R.string.ui_projects_shot_move_down)
    var dragOffsetY by remember(shot.id) { mutableFloatStateOf(0f) }
    var dragging by remember(shot.id) { mutableStateOf(false) }
    var itemHeightPx by remember(shot.id) { mutableIntStateOf(0) }
    val elevation by animateDpAsState(
        targetValue = if (dragging) 10.dp else 0.dp,
        label = "shotCardElevation",
    )
    val status = ShotStatus.fromStorage(shot.status)
    val shotSize = ShotSize.fromStorage(shot.shotSize)
    val cameraMove = CameraMove.fromStorage(shot.cameraMove)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { itemHeightPx = it.height }
            .zIndex(if (dragging) 1f else 0f)
            .graphicsLayer {
                translationY = dragOffsetY
                val scale = if (dragging) 1.015f else 1f
                scaleX = scale
                scaleY = scale
            }
            .shadowCompat(elevation, shape)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(
                width = 1.dp,
                color = if (dragging) ShotBoxPrimary.copy(alpha = 0.7f) else ShotBoxOutline,
                shape = shape,
            )
            .pointerInput(shot.id, index, shotCount) {
                detectDragGesturesAfterLongPress(
                    onDragStart = {
                        dragging = true
                        dragOffsetY = 0f
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        dragOffsetY += dragAmount.y
                    },
                    onDragEnd = {
                        val stepHeight = itemHeightPx.coerceAtLeast(1)
                        val steps = (dragOffsetY / stepHeight).roundToInt()
                        dragOffsetY = 0f
                        dragging = false
                        if (steps != 0) {
                            val target = (index + steps)
                                .coerceIn(0, (shotCount - 1).coerceAtLeast(0))
                            if (target != index) onMoveTo(target)
                        }
                    },
                    onDragCancel = {
                        dragOffsetY = 0f
                        dragging = false
                    },
                )
            }
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction(moveUpLabel) {
                        if (index > 0) {
                            onMoveTo(index - 1)
                            true
                        } else {
                            false
                        }
                    },
                    CustomAccessibilityAction(moveDownLabel) {
                        if (index < shotCount - 1) {
                            onMoveTo(index + 1)
                            true
                        } else {
                            false
                        }
                    },
                )
            }
            .clickable(onClick = onOpen),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f),
            ) {
                ShotArtwork(
                    coverColor = coverColor,
                    seed = shot.id,
                    modifier = Modifier.fillMaxSize(),
                )
                if (!shot.imageUri.isNullOrBlank()) {
                    AsyncImage(
                        model = shot.imageUri,
                        contentDescription = stringResource(
                            R.string.ui_projects_shot_image_description,
                            shot.shotNumber,
                        ),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                if (!shot.imageUri.isNullOrBlank()) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Black.copy(alpha = 0.3f),
                                    0.42f to Color.Transparent,
                                    1f to Color.Black.copy(alpha = 0.45f),
                                ),
                            ),
                    )
                }
                OverlayBadge(
                    text = shot.shotNumber,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(ShotBoxDimens.Space8),
                )
                StatusPill(
                    status = status,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(ShotBoxDimens.Space8),
                )
                if (orderLabel != null) {
                    OverlayBadge(
                        text = orderLabel,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(ShotBoxDimens.Space8),
                    )
                }
                OverlayBadge(
                    text = formatDuration(shot.durationSec),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(ShotBoxDimens.Space8),
                )
            }
            Column(
                modifier = Modifier.padding(
                    start = ShotBoxDimens.Space12,
                    end = ShotBoxDimens.Space12,
                    top = ShotBoxDimens.Space12,
                    bottom = ShotBoxDimens.Space12,
                ),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!sceneLabel.isNullOrBlank()) {
                        TagChip(text = sceneLabel)
                    }
                    TagChip(text = stringResource(shotSize.labelRes), accent = true)
                    TagChip(text = stringResource(cameraMove.labelRes))
                    if (shot.lens.isNotBlank()) {
                        TagChip(text = shot.lens)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = shot.description.ifBlank {
                        stringResource(R.string.ui_projects_shot_no_description)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (shot.description.isBlank()) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f)
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun AddShotButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.5f))
            .border(1.dp, ShotBoxOutline, shape)
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Default.Add,
            contentDescription = null,
            tint = ShotBoxPrimary,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label ?: stringResource(R.string.ui_projects_scene_add_shot),
            style = MaterialTheme.typography.labelLarge,
            color = ShotBoxPrimary,
        )
    }
}

/** Shadow helper that keeps the theme's "border + elevation" language. */
private fun Modifier.shadowCompat(elevation: Dp, shape: RoundedCornerShape): Modifier =
    if (elevation > 0.dp) {
        this.then(
            Modifier.graphicsLayer {
                shadowElevation = elevation.toPx()
                this.shape = shape
                clip = false
            },
        )
    } else {
        this
    }
