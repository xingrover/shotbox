package com.shotbox.app.ui.components.shots

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.shotbox.app.R
import com.shotbox.app.data.local.entity.Shot
import com.shotbox.app.domain.model.AspectRatio
import com.shotbox.app.domain.model.CameraMove
import com.shotbox.app.domain.model.ShotSize
import com.shotbox.app.domain.model.ShotStatus
import com.shotbox.app.ui.theme.ShotBoxDimens
import kotlinx.coroutines.launch

/**
 * Full-screen reference viewer: swipe or use the side arrows to move inside the
 * project, tap the frame to hide the chrome. Uses foundation pager only.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ShotViewerDialog(
    shots: List<Shot>,
    initialShotId: Long,
    aspectRatio: AspectRatio,
    onDismiss: () -> Unit,
    onMarkDone: (Long) -> Unit,
) {
    if (shots.isEmpty()) return
    val initialPage = remember(initialShotId, shots.size) {
        shots.indexOfFirst { it.id == initialShotId }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { shots.size })
    val scope = rememberCoroutineScope()
    var chromeVisible by remember { mutableStateOf(true) }
    val page = pagerState.currentPage.coerceIn(0, shots.lastIndex)
    val shot = shots[page]
    val status = ShotStatus.fromStorage(shot.status)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF05060A)),
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
            ) { pageIndex ->
                val pageShot = shots[pageIndex]
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { chromeVisible = !chromeVisible },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(aspectRatio.frameRatio),
                    ) {
                        ShotArtwork(
                            imageUri = pageShot.imageUri,
                            seed = pageShot.id.toInt(),
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit,
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = chromeVisible,
                modifier = Modifier.align(Alignment.TopCenter),
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(200)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = ShotBoxDimens.Space12, vertical = ShotBoxDimens.Space8),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.45f),
                    ) {
                        IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.ui_shots_close),
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = stringResource(
                                R.string.ui_shots_viewer_counter,
                                page + 1,
                                shots.size,
                            ),
                            color = Color.White,
                            fontFamily = ShotMono,
                            fontSize = 12.sp,
                            letterSpacing = 1.sp,
                        )
                        Text(
                            text = stringResource(R.string.ui_shots_viewer_hint),
                            color = Color.White.copy(alpha = 0.55f),
                            fontSize = 10.sp,
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Box(Modifier.size(48.dp))
                }
            }

            AnimatedVisibility(
                visible = chromeVisible && page > 0,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = ShotBoxDimens.Space8),
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(200)),
            ) {
                ViewerPagerButton(
                    icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = stringResource(R.string.ui_shots_viewer_prev),
                    onClick = {
                        scope.launch { pagerState.animateScrollToPage((page - 1).coerceAtLeast(0)) }
                    },
                )
            }
            AnimatedVisibility(
                visible = chromeVisible && page < shots.lastIndex,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = ShotBoxDimens.Space8),
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(200)),
            ) {
                ViewerPagerButton(
                    icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = stringResource(R.string.ui_shots_viewer_next),
                    onClick = {
                        scope.launch {
                            pagerState.animateScrollToPage((page + 1).coerceAtMost(shots.lastIndex))
                        }
                    },
                )
            }

            AnimatedVisibility(
                visible = chromeVisible,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(200)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.82f),
                                    Color.Black.copy(alpha = 0.94f),
                                ),
                            ),
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = ShotBoxDimens.Space16, vertical = ShotBoxDimens.Space16),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = shot.shotNumber,
                            color = MaterialTheme.colorScheme.primary,
                            fontFamily = ShotMono,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.width(ShotBoxDimens.Space12))
                        Text(
                            text = stringResource(ShotSize.fromStorage(shot.shotSize).labelRes) +
                                " · " +
                                stringResource(CameraMove.fromStorage(shot.cameraMove).labelRes),
                            color = Color.White.copy(alpha = 0.86f),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = formatShotDuration(shot.durationSec),
                            color = Color.White.copy(alpha = 0.86f),
                            fontFamily = ShotMono,
                            fontSize = 13.sp,
                        )
                    }
                    val dialogue = shot.dialogue.ifBlank { shot.description }
                    if (dialogue.isNotBlank()) {
                        Spacer(Modifier.height(ShotBoxDimens.Space8))
                        Text(
                            text = dialogue,
                            color = Color.White.copy(alpha = 0.78f),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(ShotBoxDimens.Space12))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ShotStatusPill(status = status)
                        Spacer(Modifier.weight(1f))
                        if (status == ShotStatus.DONE) {
                            Text(
                                text = stringResource(R.string.ui_shots_viewer_done),
                                color = MaterialTheme.colorScheme.secondary,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        } else {
                            Button(
                                onClick = { onMarkDone(shot.id) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                modifier = Modifier.height(48.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.ui_shots_viewer_mark_done))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ViewerPagerButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.42f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
    ) {
        IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(22.dp),
            )
        }
    }
}
