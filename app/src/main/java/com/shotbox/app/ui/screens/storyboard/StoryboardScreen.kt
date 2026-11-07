package com.shotbox.app.ui.screens.storyboard

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shotbox.app.R
import com.shotbox.app.domain.model.AspectRatio
import com.shotbox.app.ui.common.rememberShotBoxViewModelFactory
import com.shotbox.app.ui.components.EmptyState
import com.shotbox.app.ui.components.LoadingScreen
import com.shotbox.app.ui.components.shots.ShotArtwork
import com.shotbox.app.ui.components.shots.ShotFilterChip
import com.shotbox.app.ui.components.shots.ShotMono
import com.shotbox.app.ui.components.shots.displaySceneNumber
import com.shotbox.app.ui.components.shots.frameRatio
import com.shotbox.app.ui.components.storyboard.StoryFrame
import com.shotbox.app.ui.components.storyboard.StorySceneFilter
import com.shotbox.app.ui.components.storyboard.StoryboardFilmStrip
import com.shotbox.app.ui.components.storyboard.StoryboardFrameHud
import com.shotbox.app.ui.components.storyboard.StoryboardProgressLine
import com.shotbox.app.ui.components.storyboard.StoryboardTopBar
import com.shotbox.app.ui.components.storyboard.buildSceneFilters
import com.shotbox.app.ui.components.storyboard.buildStoryFrames
import com.shotbox.app.ui.screens.projectdetail.ProjectDetailUiState
import com.shotbox.app.ui.screens.projectdetail.ProjectDetailViewModel
import com.shotbox.app.ui.theme.ShotBoxOutline
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Storyboard animatic: swipe frames, play them back using each shot's duration,
 * jump from the film strip and filter by scene. Reuses ProjectDetailViewModel.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StoryboardScreen(
    projectId: Long,
    onBack: () -> Unit,
    onOpenShot: (Long) -> Unit,
) {
    val viewModel: ProjectDetailViewModel = viewModel(
        factory = rememberShotBoxViewModelFactory(projectId = projectId),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val detail = (state as? ProjectDetailUiState.Success)?.detail
    val allFrames = remember(detail) { detail?.let(::buildStoryFrames).orEmpty() }
    val filters = remember(allFrames) { buildSceneFilters(allFrames) }

    var selectedSceneId by remember(projectId) { mutableStateOf<Long?>(null) }
    val effectiveSceneId = selectedSceneId?.takeIf { id -> filters.any { it.sceneId == id } }
    val frames = remember(allFrames, effectiveSceneId) {
        if (effectiveSceneId == null) {
            allFrames
        } else {
            allFrames.filter { it.scene.id == effectiveSceneId }
        }
    }

    val pagerState = rememberPagerState(pageCount = { frames.size })
    val stripState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(0f) }

    var isPlaying by remember(projectId) { mutableStateOf(false) }
    var showOverlay by remember(projectId) { mutableStateOf(true) }
    var progressPage by remember(projectId) { mutableIntStateOf(-1) }
    var lastPage by remember(projectId) { mutableIntStateOf(0) }

    val page = if (frames.isEmpty()) 0 else pagerState.currentPage.coerceIn(0, frames.lastIndex)
    val ratio = AspectRatio.fromStorage(detail?.project?.aspectRatio)
    val canPlay = frames.isNotEmpty()

    // Scene filter switch: stop playback and go back to the first frame.
    LaunchedEffect(effectiveSceneId, frames.isEmpty()) {
        isPlaying = false
        progressPage = -1
        lastPage = 0
        progress.snapTo(0f)
        if (frames.isNotEmpty()) {
            pagerState.scrollToPage(0)
            stripState.scrollToItem(0)
        }
    }

    // Manual swipes while paused reset the animatic progress for that frame.
    LaunchedEffect(page) {
        if (page != lastPage) {
            if (!isPlaying) {
                progress.snapTo(0f)
                progressPage = -1
            }
            lastPage = page
        }
    }

    // Animatic playback: one shot per effect run, then advance the pager.
    LaunchedEffect(isPlaying, page, frames) {
        if (!isPlaying || frames.isEmpty()) return@LaunchedEffect
        val frame = frames[page]
        if (progressPage != page) {
            progress.snapTo(0f)
            progressPage = page
        }
        val durationMs = (frame.shot.durationSec * 1000L).coerceAtLeast(600L)
        val remainingMs = ((1f - progress.value.coerceIn(0f, 1f)) * durationMs)
            .roundToInt()
            .coerceAtLeast(1)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = remainingMs, easing = LinearEasing),
        )
        if (!isPlaying) return@LaunchedEffect
        if (page < frames.lastIndex) {
            pagerState.animateScrollToPage(page + 1)
        } else {
            // End of the reel: stop, reset progress and rewind to the first frame.
            progress.snapTo(0f)
            progressPage = -1
            pagerState.scrollToPage(0)
            isPlaying = false
        }
    }

    // Keep the current thumbnail visible in the film strip.
    LaunchedEffect(page, frames.size) {
        if (frames.isNotEmpty()) {
            stripState.animateScrollToItem(page)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding(),
    ) {
        StoryboardTopBar(
            title = stringResource(R.string.screen_storyboard),
            eyebrow = stringResource(R.string.ui_storyboard_eyebrow),
            isPlaying = isPlaying,
            showOverlay = showOverlay,
            onBack = onBack,
            onTogglePlay = { if (canPlay) isPlaying = !isPlaying },
            onToggleOverlay = { showOverlay = !showOverlay },
            actionsEnabled = canPlay,
        )

        when (val current = state) {
            ProjectDetailUiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    LoadingScreen()
                }
            }

            is ProjectDetailUiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyState(
                        title = stringResource(current.messageRes),
                        description = stringResource(R.string.ui_storyboard_error_description),
                        action = {
                            TextButton(onClick = viewModel::retry) {
                                Text(
                                    text = stringResource(R.string.ui_storyboard_retry),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        },
                    )
                }
            }

            is ProjectDetailUiState.Success -> {
                if (allFrames.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        EmptyState(
                            title = stringResource(R.string.ui_storyboard_empty_title),
                            description = stringResource(R.string.ui_storyboard_empty_description),
                            action = {
                                TextButton(onClick = onBack) {
                                    Text(
                                        text = stringResource(R.string.ui_storyboard_empty_action),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            },
                        )
                    }
                } else {
                    StoryboardContent(
                        frames = frames,
                        filters = filters,
                        selectedSceneId = effectiveSceneId,
                        pagerState = pagerState,
                        stripState = stripState,
                        page = page,
                        progress = { progress.value },
                        showOverlay = showOverlay,
                        isPlaying = isPlaying,
                        ratio = ratio,
                        onSelectScene = { sceneId ->
                            if (sceneId != effectiveSceneId) {
                                selectedSceneId = sceneId
                            }
                        },
                        onOpenShot = onOpenShot,
                        onSelectFrame = { index ->
                            isPlaying = false
                            scope.launch {
                                pagerState.animateScrollToPage(
                                    index.coerceIn(0, frames.lastIndex),
                                )
                            }
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ColumnScope.StoryboardContent(
    frames: List<StoryFrame>,
    filters: List<StorySceneFilter>,
    selectedSceneId: Long?,
    pagerState: PagerState,
    stripState: LazyListState,
    page: Int,
    progress: () -> Float,
    showOverlay: Boolean,
    isPlaying: Boolean,
    ratio: AspectRatio,
    onSelectScene: (Long?) -> Unit,
    onOpenShot: (Long) -> Unit,
    onSelectFrame: (Int) -> Unit,
) {
    StoryboardProgressLine(progress = progress)

    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 4.dp,
            bottom = 4.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(items = filters, key = { filter -> filter.sceneId ?: -1L }) { filter ->
            val selected = selectedSceneId == filter.sceneId
            val label = if (filter.sceneId == null) {
                stringResource(R.string.ui_storyboard_filter_all)
            } else {
                stringResource(
                    R.string.ui_storyboard_filter_scene,
                    displaySceneNumber(filter.number),
                )
            }
            ShotFilterChip(
                label = label,
                count = filter.count,
                selected = selected,
                onClick = { onSelectScene(filter.sceneId) },
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            key = { index -> frames.getOrNull(index)?.id ?: index },
            userScrollEnabled = !isPlaying,
        ) { pageIndex ->
            val frame = frames.getOrNull(pageIndex) ?: return@HorizontalPager
            StoryFramePage(
                frame = frame,
                ratio = ratio,
                showOverlay = showOverlay,
                onOpenShot = onOpenShot,
            )
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(
                R.string.ui_storyboard_counter,
                page + 1,
                frames.size,
            ),
            color = MaterialTheme.colorScheme.primary,
            fontFamily = ShotMono,
            fontSize = 11.sp,
            maxLines = 1,
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = stringResource(R.string.ui_storyboard_swipe_hint),
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }

    StoryboardFilmStrip(
        frames = frames,
        currentPage = page,
        listState = stripState,
        onSelect = onSelectFrame,
    )
}

@Composable
private fun StoryFramePage(
    frame: StoryFrame,
    ratio: AspectRatio,
    showOverlay: Boolean,
    onOpenShot: (Long) -> Unit,
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        val ratioValue = ratio.frameRatio
        val frameWidth: Dp
        val frameHeight: Dp
        if (maxWidth / ratioValue <= maxHeight) {
            frameWidth = maxWidth
            frameHeight = maxWidth / ratioValue
        } else {
            frameHeight = maxHeight
            frameWidth = maxHeight * ratioValue
        }
        val shape = RoundedCornerShape(8.dp)
        Box(
            modifier = Modifier
                .size(frameWidth, frameHeight)
                .clip(shape)
                .background(Color(0xFF05060A))
                .border(1.dp, ShotBoxOutline, shape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { onOpenShot(frame.shot.id) },
                ),
        ) {
            ShotArtwork(
                imageUri = frame.shot.imageUri,
                seed = frame.shot.id.toInt(),
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
                label = frame.shot.shotNumber,
                labelSize = 32.sp,
            )
            StoryboardFrameHud(
                frame = frame,
                ratioLabel = stringResource(ratio.labelRes),
                showOverlay = showOverlay,
                modifier = Modifier.fillMaxSize(),
            )
            FrameCorners(Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun FrameCorners(modifier: Modifier = Modifier) {
    val color = Color.White.copy(alpha = 0.26f)
    Canvas(modifier) {
        val length = 14.dp.toPx()
        val inset = 8.dp.toPx()
        val stroke = 1.2.dp.toPx()
        fun corner(x: Float, y: Float, dx: Float, dy: Float) {
            drawLine(
                color = color,
                start = Offset(x, y),
                end = Offset(x + dx, y),
                strokeWidth = stroke,
            )
            drawLine(
                color = color,
                start = Offset(x, y),
                end = Offset(x, y + dy),
                strokeWidth = stroke,
            )
        }
        corner(inset, inset, length, length)
        corner(size.width - inset, inset, -length, length)
        corner(inset, size.height - inset, length, -length)
        corner(size.width - inset, size.height - inset, -length, -length)
    }
}
