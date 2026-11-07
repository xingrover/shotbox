package com.shotbox.app.ui.components.storyboard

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shotbox.app.R
import com.shotbox.app.domain.model.CameraMove
import com.shotbox.app.domain.model.ShotSize
import com.shotbox.app.ui.components.shots.ShotArtwork
import com.shotbox.app.ui.components.shots.ShotMono
import com.shotbox.app.ui.components.shots.displaySceneNumber
import com.shotbox.app.ui.components.shots.formatShotDuration
import com.shotbox.app.ui.theme.ShotBoxDimens
import com.shotbox.app.ui.theme.ShotBoxOutline
import com.shotbox.app.ui.theme.ShotBoxPrimary

/** Dark, centred storyboard top bar with animatic and overlay toggles. */
@Composable
fun StoryboardTopBar(
    title: String,
    eyebrow: String,
    isPlaying: Boolean,
    showOverlay: Boolean,
    onBack: () -> Unit,
    onTogglePlay: () -> Unit,
    onToggleOverlay: () -> Unit,
    modifier: Modifier = Modifier,
    actionsEnabled: Boolean = true,
) {
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(ShotBoxDimens.TopBarHeight)
                    .padding(horizontal = ShotBoxDimens.Space8),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = eyebrow,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 9.sp,
                        lineHeight = 12.sp,
                        letterSpacing = 1.5.sp,
                        maxLines = 1,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    PlayPauseButton(
                        isPlaying = isPlaying,
                        enabled = actionsEnabled,
                        onClick = onTogglePlay,
                    )
                    OverlayToggle(
                        showOverlay = showOverlay,
                        enabled = actionsEnabled,
                        onClick = onToggleOverlay,
                    )
                }
            }
            HorizontalDivider(color = ShotBoxOutline.copy(alpha = 0.6f))
        }
    }
}

@Composable
private fun PlayPauseButton(
    isPlaying: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val label = stringResource(
        if (isPlaying) R.string.ui_storyboard_action_pause else R.string.ui_storyboard_action_play,
    )
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .size(48.dp)
            .semantics { contentDescription = label },
    ) {
        if (isPlaying) {
            PauseGlyph(
                tint = MaterialTheme.colorScheme.primary.copy(
                    alpha = if (enabled) 1f else 0.4f,
                ),
                modifier = Modifier.size(20.dp),
            )
        } else {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(
                    alpha = if (enabled) 1f else 0.4f,
                ),
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

/** Pause glyph drawn locally: material-icons-core ships no pause icon. */
@Composable
private fun PauseGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val barWidth = size.width * 0.17f
        val top = size.height * 0.12f
        val bottom = size.height * 0.88f
        drawLine(
            color = tint,
            start = Offset(size.width * 0.32f, top),
            end = Offset(size.width * 0.32f, bottom),
            strokeWidth = barWidth,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(size.width * 0.68f, top),
            end = Offset(size.width * 0.68f, bottom),
            strokeWidth = barWidth,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun OverlayToggle(
    showOverlay: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val label = stringResource(
        if (showOverlay) {
            R.string.ui_storyboard_overlay_hide
        } else {
            R.string.ui_storyboard_overlay_show
        },
    )
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = Modifier
            .size(48.dp)
            .semantics { contentDescription = label }
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .height(28.dp)
                .width(40.dp)
                .clip(shape)
                .background(
                    if (showOverlay) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                    } else {
                        Color.Transparent
                    },
                )
                .border(
                    width = 1.dp,
                    color = when {
                        !enabled -> MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                        showOverlay -> MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
                        else -> MaterialTheme.colorScheme.outline
                    },
                    shape = shape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.ui_storyboard_overlay_label),
                color = when {
                    !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    showOverlay -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                fontSize = 11.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

/** Thin animatic progress line under the top bar. */
@Composable
fun StoryboardProgressLine(
    progress: () -> Float,
    modifier: Modifier = Modifier,
) {
    val track = MaterialTheme.colorScheme.outline
    val fill = MaterialTheme.colorScheme.primary
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(2.dp),
    ) {
        // Read the animation value in the draw phase: playback then only
        // invalidates this 2dp bar instead of recomposing the whole screen 60x/s.
        drawRect(color = track.copy(alpha = 0.55f))
        val width = size.width * progress().coerceIn(0f, 1f)
        if (width > 0f) {
            drawRect(color = fill, size = Size(width, size.height))
        }
    }
}

/** HUD painted on top of the animatic frame. */
@Composable
fun StoryboardFrameHud(
    frame: StoryFrame,
    ratioLabel: String,
    showOverlay: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!showOverlay) return
    val shot = frame.shot
    val shotSize = stringResource(ShotSize.fromStorage(shot.shotSize).labelRes)
    val cameraMove = stringResource(CameraMove.fromStorage(shot.cameraMove).labelRes)
    val meta = stringResource(
        R.string.ui_storyboard_meta,
        shotSize,
        cameraMove,
        formatShotDuration(shot.durationSec),
    )
    val sceneTitle = frame.scene.title.ifBlank {
        stringResource(R.string.ui_projects_scene_untitled)
    }
    val scene = stringResource(
        R.string.ui_storyboard_scene,
        displaySceneNumber(frame.scene.number),
        sceneTitle,
    )
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.55f),
                    0.35f to Color.Transparent,
                    0.65f to Color.Transparent,
                    1f to Color.Black.copy(alpha = 0.82f),
                ),
            )
            .padding(12.dp),
    ) {
        Column(Modifier.align(Alignment.TopStart)) {
            Text(
                text = shot.shotNumber,
                color = ShotBoxPrimary,
                fontFamily = ShotMono,
                fontSize = 18.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.5.sp,
                maxLines = 1,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = scene,
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 10.sp,
                lineHeight = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = ratioLabel,
            modifier = Modifier.align(Alignment.TopEnd),
            color = Color.White.copy(alpha = 0.6f),
            fontFamily = ShotMono,
            fontSize = 9.sp,
            maxLines = 1,
        )
        Column(Modifier.align(Alignment.BottomStart)) {
            Text(
                text = meta,
                color = Color.White.copy(alpha = 0.9f),
                fontFamily = ShotMono,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                maxLines = 1,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = shot.description.ifBlank {
                    stringResource(R.string.ui_storyboard_shot_fallback)
                },
                color = if (shot.description.isBlank()) {
                    Color.White.copy(alpha = 0.45f)
                } else {
                    Color.White.copy(alpha = 0.82f)
                },
                fontSize = 12.sp,
                lineHeight = 16.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Bottom film strip: 16:9 thumbnails, amber outline on the current frame. */
@Composable
fun StoryboardFilmStrip(
    frames: List<StoryFrame>,
    currentPage: Int,
    listState: LazyListState,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            horizontal = ShotBoxDimens.Space16,
            vertical = ShotBoxDimens.Space8,
        ),
        horizontalArrangement = Arrangement.spacedBy(ShotBoxDimens.Space8),
    ) {
        itemsIndexed(
            items = frames,
            key = { _, frame -> "strip_${frame.id}" },
        ) { index, frame ->
            val selected = index == currentPage
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (frame.isSceneStart) {
                    Text(
                        text = stringResource(
                            R.string.ui_storyboard_filter_scene,
                            displaySceneNumber(frame.scene.number),
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        fontFamily = ShotMono,
                        fontSize = 9.sp,
                        lineHeight = 12.sp,
                        maxLines = 1,
                    )
                } else {
                    Spacer(Modifier.height(12.dp))
                }
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .width(96.dp)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(6.dp))
                        .border(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                ShotBoxOutline
                            },
                            shape = RoundedCornerShape(6.dp),
                        )
                        .clickable { onSelect(index) },
                ) {
                    ShotArtwork(
                        imageUri = frame.shot.imageUri,
                        seed = frame.shot.id.toInt(),
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)),
                                ),
                            ),
                    )
                    Text(
                        text = frame.shot.shotNumber,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            Color.White.copy(alpha = 0.85f)
                        },
                        fontFamily = ShotMono,
                        fontSize = 9.sp,
                        lineHeight = 11.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * Three project shortcuts laid out on two rows so 360dp stays comfortable:
 * shoot list + storyboard on the first row, export full width below.
 */
@Composable
fun DetailEntryActions(
    onOpenShootList: () -> Unit,
    onOpenStoryboard: () -> Unit,
    onExport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ShotBoxDimens.Space8),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ShotBoxDimens.Space12),
        ) {
            OutlinedButton(
                onClick = onOpenShootList,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, ShotBoxOutline),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
                contentPadding = PaddingValues(horizontal = 10.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.List,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.ui_projects_detail_action_shoot_list),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            OutlinedButton(
                onClick = onOpenStoryboard,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary,
                ),
                contentPadding = PaddingValues(horizontal = 10.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.ui_storyboard_entry),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Button(
            onClick = onExport,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            contentPadding = PaddingValues(horizontal = 12.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Share,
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
