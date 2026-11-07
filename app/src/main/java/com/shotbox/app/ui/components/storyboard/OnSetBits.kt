package com.shotbox.app.ui.components.storyboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shotbox.app.R
import com.shotbox.app.data.local.entity.Scene
import com.shotbox.app.domain.model.CameraMove
import com.shotbox.app.domain.model.ShotSize
import com.shotbox.app.domain.model.ShotStatus
import com.shotbox.app.ui.components.shots.ShotMono
import com.shotbox.app.ui.components.shots.ShotStatusPill
import com.shotbox.app.ui.components.shots.displaySceneNumber
import com.shotbox.app.ui.components.shots.formatShotDuration
import com.shotbox.app.ui.theme.ShotBoxDimens
import com.shotbox.app.ui.theme.ShotBoxOutline

private val OnSetBlack = Color(0xFF05060A)

/** Immersive on-set top chrome: exit, project name and shot progress. */
@Composable
fun OnSetTopBar(
    projectName: String,
    index: Int,
    total: Int,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.78f),
                        Color.Black.copy(alpha = 0.32f),
                        Color.Transparent,
                    ),
                ),
            )
            .statusBarsPadding()
            .height(ShotBoxDimens.TopBarHeight)
            .padding(horizontal = ShotBoxDimens.Space8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        ) {
            IconButton(onClick = onExit, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.ui_onset_exit),
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = ShotBoxDimens.Space12),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = projectName,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.ui_onset_eyebrow),
                color = Color.White.copy(alpha = 0.55f),
                fontSize = 9.sp,
                lineHeight = 12.sp,
                letterSpacing = 1.6.sp,
                maxLines = 1,
            )
        }
        Text(
            text = stringResource(R.string.ui_onset_progress, index, total),
            modifier = Modifier.widthIn(min = 52.dp),
            color = Color.White.copy(alpha = 0.9f),
            fontFamily = ShotMono,
            fontSize = 12.sp,
            textAlign = TextAlign.End,
            maxLines = 1,
        )
    }
}

/** Teal corner badge for a shot that is already done (red for a reshoot). */
@Composable
fun OnSetStatusBadge(
    status: ShotStatus,
    modifier: Modifier = Modifier,
) {
    if (status == ShotStatus.TODO) return
    val done = status == ShotStatus.DONE
    val tint = if (done) {
        MaterialTheme.colorScheme.secondary
    } else {
        MaterialTheme.colorScheme.error
    }
    val shape = RoundedCornerShape(6.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(Color.Black.copy(alpha = 0.42f))
            .border(1.dp, tint.copy(alpha = 0.55f), shape)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = if (done) Icons.Filled.Check else Icons.Filled.Refresh,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(12.dp),
        )
        Text(
            text = stringResource(
                if (done) R.string.ui_onset_badge_done else R.string.ui_onset_badge_reshoot,
            ),
            color = tint,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

/** Semi transparent bottom info block: number, scene, lens data, copy. */
@Composable
fun OnSetInfoPanel(
    frame: StoryFrame,
    modifier: Modifier = Modifier,
) {
    val shot = frame.shot
    val shotSize = stringResource(ShotSize.fromStorage(shot.shotSize).labelRes)
    val cameraMove = stringResource(CameraMove.fromStorage(shot.cameraMove).labelRes)
    val meta = stringResource(
        R.string.ui_onset_meta,
        shotSize,
        cameraMove,
        formatShotDuration(shot.durationSec),
    )
    val sceneTitle = frame.scene.title.ifBlank {
        stringResource(R.string.ui_projects_scene_untitled)
    }
    val scene = stringResource(
        R.string.ui_onset_scene,
        displaySceneNumber(frame.scene.number),
        sceneTitle,
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = ShotBoxDimens.Space16,
                end = ShotBoxDimens.Space16,
                top = ShotBoxDimens.Space16,
                bottom = ShotBoxDimens.Space4,
            ),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = shot.shotNumber,
                color = MaterialTheme.colorScheme.primary,
                fontFamily = ShotMono,
                fontSize = 26.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.5.sp,
                maxLines = 1,
            )
            Spacer(Modifier.width(ShotBoxDimens.Space12))
            Column(Modifier.weight(1f)) {
                Text(
                    text = scene,
                    color = Color.White.copy(alpha = 0.86f),
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = meta,
                    color = Color.White.copy(alpha = 0.6f),
                    fontFamily = ShotMono,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    maxLines = 1,
                )
            }
        }
        if (shot.description.isNotBlank()) {
            Spacer(Modifier.height(ShotBoxDimens.Space8))
            Text(
                text = shot.description,
                color = Color.White.copy(alpha = 0.9f),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (shot.dialogue.isNotBlank()) {
            Spacer(Modifier.height(ShotBoxDimens.Space4))
            Text(
                text = stringResource(R.string.ui_onset_dialogue_label) +
                    " · " + shot.dialogue,
                color = Color.White.copy(alpha = 0.62f),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Prev / status / next / list action row. */
@Composable
fun OnSetControls(
    status: ShotStatus,
    canPrev: Boolean,
    canNext: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToggleStatus: () -> Unit,
    onOpenList: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reshoot = status == ShotStatus.DONE
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = ShotBoxDimens.Space16,
                end = ShotBoxDimens.Space16,
                top = ShotBoxDimens.Space8,
                bottom = ShotBoxDimens.Space12,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ShotBoxDimens.Space8),
    ) {
        CircleAction(
            icon = Icons.Filled.KeyboardArrowLeft,
            contentDescription = stringResource(R.string.ui_onset_prev),
            enabled = canPrev,
            onClick = onPrev,
        )
        Button(
            onClick = onToggleStatus,
            modifier = Modifier
                .weight(1f)
                .height(48.dp),
            shape = RoundedCornerShape(12.dp),
            colors = if (reshoot) {
                ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.error,
                )
            } else {
                ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                )
            },
            contentPadding = PaddingValues(horizontal = 10.dp),
        ) {
            Icon(
                imageVector = if (reshoot) Icons.Filled.Refresh else Icons.Filled.Check,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(
                    if (reshoot) {
                        R.string.ui_onset_action_reshoot
                    } else {
                        R.string.ui_onset_action_done
                    },
                ),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        CircleAction(
            icon = Icons.Filled.KeyboardArrowRight,
            contentDescription = stringResource(R.string.ui_onset_next),
            enabled = canNext,
            onClick = onNext,
        )
        CircleAction(
            icon = Icons.Filled.List,
            contentDescription = stringResource(R.string.ui_onset_list),
            enabled = true,
            onClick = onOpenList,
        )
    }
}

@Composable
private fun CircleAction(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.45f),
        border = BorderStroke(
            width = 1.dp,
            color = Color.White.copy(alpha = if (enabled) 0.16f else 0.06f),
        ),
        modifier = Modifier.size(48.dp),
    ) {
        IconButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.fillMaxSize(),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color.White.copy(alpha = if (enabled) 0.9f else 0.28f),
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

/** Bottom sheet with every shot grouped by scene, for fast jumping. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnSetShotListSheet(
    frames: List<StoryFrame>,
    currentPage: Int,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit,
    onEditShot: (Long) -> Unit,
) {
    val groups = remember(frames) { frames.groupBy { it.scene.id }.values.toList() }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        dragHandle = { BottomSheetDefaults.DragHandle() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ShotBoxDimens.Space16, vertical = ShotBoxDimens.Space8),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.ui_onset_list_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.ui_onset_list_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = stringResource(R.string.ui_onset_list_total, frames.size),
                    fontFamily = ShotMono,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            HorizontalDivider(color = ShotBoxOutline)
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp),
                contentPadding = PaddingValues(bottom = ShotBoxDimens.Space24),
            ) {
                groups.forEach { sceneFrames ->
                    val scene = sceneFrames.first().scene
                    item(key = "sheet_scene_${scene.id}") {
                        SceneSheetHeader(scene = scene, shotCount = sceneFrames.size)
                    }
                    itemsIndexed(
                        items = sceneFrames,
                        key = { _, frame -> "sheet_${frame.id}" },
                    ) { _, frame ->
                        val index = frames.indexOfFirst { it.id == frame.id }
                        ShotSheetRow(
                            frame = frame,
                            selected = index == currentPage,
                            onClick = { onSelect(index) },
                            onEdit = { onEditShot(frame.shot.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SceneSheetHeader(
    scene: Scene,
    shotCount: Int,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = ShotBoxDimens.Space16,
                end = ShotBoxDimens.Space16,
                top = ShotBoxDimens.Space12,
                bottom = ShotBoxDimens.Space4,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(18.dp)
                .clip(RoundedCornerShape(1.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
        )
        Spacer(Modifier.width(ShotBoxDimens.Space8))
        Text(
            text = stringResource(
                R.string.ui_onset_list_scene,
                displaySceneNumber(scene.number),
                scene.title.ifBlank { stringResource(R.string.ui_projects_scene_untitled) },
            ),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = stringResource(R.string.ui_onset_list_total, shotCount),
            fontFamily = ShotMono,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ShotSheetRow(
    frame: StoryFrame,
    selected: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit,
) {
    val shot = frame.shot
    val meta = stringResource(
        R.string.ui_onset_list_meta,
        stringResource(ShotSize.fromStorage(shot.shotSize).labelRes),
        stringResource(CameraMove.fromStorage(shot.cameraMove).labelRes),
        formatShotDuration(shot.durationSec),
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                } else {
                    Color.Transparent
                },
            )
            .clickable(onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(start = ShotBoxDimens.Space16, end = ShotBoxDimens.Space4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = shot.shotNumber,
            modifier = Modifier.widthIn(min = 40.dp),
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            fontFamily = ShotMono,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
        Spacer(Modifier.width(ShotBoxDimens.Space8))
        Column(Modifier.weight(1f)) {
            Text(
                text = shot.description.ifBlank {
                    stringResource(R.string.ui_storyboard_shot_fallback)
                },
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = meta,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontFamily = ShotMono,
                fontSize = 10.sp,
                lineHeight = 14.sp,
                maxLines = 1,
            )
        }
        Spacer(Modifier.width(ShotBoxDimens.Space8))
        ShotStatusPill(status = frame.status)
        IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.Filled.Create,
                contentDescription = stringResource(R.string.ui_onset_edit_shot),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
