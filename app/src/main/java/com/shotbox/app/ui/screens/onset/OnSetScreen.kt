package com.shotbox.app.ui.screens.onset

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shotbox.app.R
import com.shotbox.app.ShotBoxApplication
import com.shotbox.app.domain.model.ShotStatus
import com.shotbox.app.ui.common.rememberShotBoxViewModelFactory
import com.shotbox.app.ui.components.EmptyState
import com.shotbox.app.ui.components.LoadingScreen
import com.shotbox.app.ui.components.shots.ShotArtwork
import com.shotbox.app.ui.components.storyboard.OnSetControls
import com.shotbox.app.ui.components.storyboard.OnSetInfoPanel
import com.shotbox.app.ui.components.storyboard.OnSetShotListSheet
import com.shotbox.app.ui.components.storyboard.OnSetStatusBadge
import com.shotbox.app.ui.components.storyboard.OnSetTopBar
import com.shotbox.app.ui.components.storyboard.buildStoryFrames
import com.shotbox.app.ui.components.storyboard.firstUnfinishedIndex
import com.shotbox.app.ui.screens.projectdetail.ProjectDetailUiState
import com.shotbox.app.ui.screens.projectdetail.ProjectDetailViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private val OnSetBackground = Color(0xFF05060A)

/**
 * Immersive on-set reference viewer. Hides system bars (restores on exit), keeps
 * the screen on, shows each shot full screen and writes shot status through the
 * repository so the ProjectDetail flow keeps everything in sync.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OnSetScreen(
    projectId: Long,
    onBack: () -> Unit,
    onOpenShot: (Long) -> Unit,
) {
    val viewModel: ProjectDetailViewModel = viewModel(
        factory = rememberShotBoxViewModelFactory(projectId = projectId),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val detail = (state as? ProjectDetailUiState.Success)?.detail
    val frames = remember(detail) { detail?.let(::buildStoryFrames).orEmpty() }
    val pagerState = rememberPagerState(pageCount = { frames.size })
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val application = remember(context) {
        context.applicationContext as ShotBoxApplication
    }

    var chromeVisible by remember { mutableStateOf(true) }
    var showList by remember { mutableStateOf(false) }
    var positioned by remember(projectId) { mutableStateOf(false) }

    ImmersiveOnSetEffect()

    // Open on the first not-yet-shot frame, unless every shot is done.
    LaunchedEffect(frames.size) {
        if (!positioned && frames.isNotEmpty()) {
            pagerState.scrollToPage(frames.firstUnfinishedIndex())
            positioned = true
        }
    }

    val page = if (frames.isEmpty()) 0 else pagerState.currentPage.coerceIn(0, frames.lastIndex)
    val currentFrame = frames.getOrNull(page)

    val updateStatus: (Long, ShotStatus) -> Unit = { shotId, target ->
        scope.launch {
            try {
                application.repository.updateShotStatus(shotId, target)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Toast.makeText(
                    context,
                    context.getString(R.string.ui_onset_status_failed),
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OnSetBackground),
    ) {
        when (val current = state) {
            ProjectDetailUiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    LoadingScreen()
                }
                OnSetExitButton(onExit = onBack, modifier = Modifier.align(Alignment.TopStart))
            }

            is ProjectDetailUiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyState(
                        title = stringResource(current.messageRes),
                        description = stringResource(R.string.ui_storyboard_error_description),
                    )
                }
                OnSetExitButton(onExit = onBack, modifier = Modifier.align(Alignment.TopStart))
            }

            is ProjectDetailUiState.Success -> {
                if (currentFrame == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        EmptyState(
                            title = stringResource(R.string.ui_onset_empty_title),
                            description = stringResource(R.string.ui_onset_empty_description),
                            action = {
                                Button(
                                    onClick = onBack,
                                    modifier = Modifier.size(height = 48.dp, width = 132.dp),
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                ) {
                                    Text(stringResource(R.string.ui_onset_empty_action))
                                }
                            },
                        )
                    }
                    OnSetExitButton(onExit = onBack, modifier = Modifier.align(Alignment.TopStart))
                } else {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                        key = { index -> frames.getOrNull(index)?.id ?: index },
                    ) { pageIndex ->
                        val frame = frames.getOrNull(pageIndex) ?: return@HorizontalPager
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
                            ShotArtwork(
                                imageUri = frame.shot.imageUri,
                                seed = frame.shot.id.toInt(),
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Fit,
                                label = frame.shot.shotNumber,
                                labelSize = 40.sp,
                            )
                        }
                    }

                    // Cinematic vignette, never intercepts touches.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.42f),
                                    ),
                                ),
                            ),
                    )

                    val badgeTop by animateDpAsState(
                        targetValue = if (chromeVisible) 72.dp else 10.dp,
                        animationSpec = tween(200),
                        label = "onSetBadgeTop",
                    )
                    OnSetStatusBadge(
                        status = currentFrame.status,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(top = badgeTop, end = 16.dp),
                    )

                    AnimatedVisibility(
                        visible = chromeVisible,
                        modifier = Modifier.align(Alignment.TopCenter),
                        enter = fadeIn(tween(200)),
                        exit = fadeOut(tween(200)),
                    ) {
                        OnSetTopBar(
                            projectName = detail?.project?.name.orEmpty(),
                            index = page + 1,
                            total = frames.size,
                            onExit = onBack,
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
                                            Color.Black.copy(alpha = 0.88f),
                                            Color.Black.copy(alpha = 0.97f),
                                        ),
                                    ),
                                ),
                        ) {
                            OnSetInfoPanel(frame = currentFrame)
                            OnSetControls(
                                status = currentFrame.status,
                                canPrev = page > 0,
                                canNext = page < frames.lastIndex,
                                onPrev = {
                                    scope.launch {
                                        pagerState.animateScrollToPage(
                                            (page - 1).coerceAtLeast(0),
                                        )
                                    }
                                },
                                onNext = {
                                    scope.launch {
                                        pagerState.animateScrollToPage(
                                            (page + 1).coerceAtMost(frames.lastIndex),
                                        )
                                    }
                                },
                                onToggleStatus = {
                                    val next = when (currentFrame.status) {
                                        ShotStatus.DONE -> ShotStatus.RESHOOT
                                        else -> ShotStatus.DONE
                                    }
                                    updateStatus(currentFrame.shot.id, next)
                                },
                                onOpenList = { showList = true },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showList && frames.isNotEmpty()) {
        OnSetShotListSheet(
            frames = frames,
            currentPage = page,
            onDismiss = { showList = false },
            onSelect = { index ->
                showList = false
                scope.launch {
                    pagerState.animateScrollToPage(index.coerceIn(0, frames.lastIndex))
                }
            },
            onEditShot = { shotId ->
                showList = false
                onOpenShot(shotId)
            },
        )
    }
}

@Composable
private fun OnSetExitButton(
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.4f),
        modifier = modifier
            .statusBarsPadding()
            .padding(8.dp)
            .size(48.dp),
    ) {
        IconButton(onClick = onExit, modifier = Modifier.fillMaxSize()) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = stringResource(R.string.ui_onset_exit),
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** Hides system bars + keeps the screen awake while the on-set screen is alive. */
@Composable
private fun ImmersiveOnSetEffect() {
    val view = LocalView.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val activity = remember(context) { context.findActivity() }
    val window = activity?.window

    DisposableEffect(view, window, lifecycleOwner) {
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val previousKeepScreenOn = view.keepScreenOn
        view.keepScreenOn = true
        controller?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())

        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                controller?.hide(WindowInsetsCompat.Type.systemBars())
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            view.keepScreenOn = previousKeepScreenOn
            controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
