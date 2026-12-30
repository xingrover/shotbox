package com.shotbox.app.ui.screens.projectdetail

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shotbox.app.R
import com.shotbox.app.data.local.entity.Scene
import com.shotbox.app.data.local.relation.ProjectDetail
import com.shotbox.app.data.local.relation.SceneWithShots
import com.shotbox.app.data.local.relation.shotCount
import com.shotbox.app.data.local.relation.timelineEntries
import com.shotbox.app.data.local.relation.totalDurationSec
import com.shotbox.app.domain.model.AspectRatio
import com.shotbox.app.domain.model.ShotOrder
import com.shotbox.app.domain.model.ShotStatus
import com.shotbox.app.ui.common.rememberShotBoxViewModelFactory
import com.shotbox.app.ui.components.EmptyState
import com.shotbox.app.ui.components.LoadingScreen
import com.shotbox.app.ui.components.projects.AddShotButton
import com.shotbox.app.ui.components.projects.ConfirmDialog
import com.shotbox.app.ui.components.projects.CoverEditorSheet
import com.shotbox.app.ui.components.projects.EmptyArtState
import com.shotbox.app.ui.components.projects.HeroPreview
import com.shotbox.app.ui.components.projects.ProjectDetailTopBar
import com.shotbox.app.ui.components.projects.ProjectNameDialog
import com.shotbox.app.ui.components.projects.ProjectStatsStrip
import com.shotbox.app.ui.components.projects.RatioSegmentedControl
import com.shotbox.app.ui.components.projects.SceneEditSheet
import com.shotbox.app.ui.components.projects.SceneHeader
import com.shotbox.app.ui.components.projects.SceneNumberBadge
import com.shotbox.app.ui.components.projects.ShotCard
import com.shotbox.app.ui.components.projects.ShotOrderSwitch
import com.shotbox.app.ui.components.projects.StoryboardHeader
import com.shotbox.app.ui.components.projects.TimelineSectionHint
import com.shotbox.app.ui.components.projects.nextSceneNumber
import com.shotbox.app.ui.components.storyboard.DetailEntryActions
import com.shotbox.app.ui.theme.ShotBoxDimens
import com.shotbox.app.ui.theme.ShotBoxOutline
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun ProjectDetailScreen(
    projectId: Long,
    onBack: () -> Unit,
    onOpenShot: (Long) -> Unit,
    onOpenShootList: () -> Unit,
    onOpenStoryboard: () -> Unit = {},
    onExportProject: ((Long) -> Unit)? = null,
    onOpenDuplicatedProject: (Long) -> Unit = {},
) {
    val viewModel: ProjectDetailViewModel = viewModel(
        factory = rememberShotBoxViewModelFactory(projectId = projectId),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteProjectDialog by remember { mutableStateOf(false) }
    var showCoverEditor by remember { mutableStateOf(false) }
    var showSceneSheet by remember { mutableStateOf(false) }
    var editingScene by remember { mutableStateOf<Scene?>(null) }
    var deletingScene by remember { mutableStateOf<SceneWithShots?>(null) }
    var showScenePicker by remember { mutableStateOf(false) }
    // "按场次" / "剪辑顺序": persisted across rotation for this project.
    var orderName by rememberSaveable(projectId) { mutableStateOf(ShotOrder.SCENE.name) }
    val shotOrder = ShotOrder.valueOf(orderName)

    val detail = (state as? ProjectDetailUiState.Success)?.detail
    val project = detail?.project
    val projectIndex = String.format(Locale.US, "%02d", projectId % 100)

    val handleExport: () -> Unit = {
        val callback = onExportProject
        if (callback != null) {
            callback(projectId)
        } else {
            scope.launch {
                snackbarHostState.showSnackbar(
                    message = context.getString(R.string.ui_projects_detail_export_soon),
                    withDismissAction = true,
                    duration = SnackbarDuration.Short,
                )
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is ProjectDetailEvent.Message -> {
                    snackbarHostState.showSnackbar(
                        message = context.getString(event.messageRes),
                        withDismissAction = true,
                        duration = SnackbarDuration.Short,
                    )
                }

                is ProjectDetailEvent.OpenShot -> onOpenShot(event.shotId)
                ProjectDetailEvent.ProjectDeleted -> onBack()
                is ProjectDetailEvent.ProjectDuplicated ->
                    onOpenDuplicatedProject(event.projectId)
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            if (project != null) {
                ProjectDetailTopBar(
                    projectName = project.name,
                    projectIndex = projectIndex,
                    onBack = onBack,
                    onRename = { showRenameDialog = true },
                    onDuplicate = viewModel::duplicateProject,
                    onDelete = { showDeleteProjectDialog = true },
                    onExport = handleExport,
                    onChangeCover = { showCoverEditor = true },
                )
            } else {
                SimpleDetailTopBar(onBack = onBack)
            }
        },
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(horizontal = ShotBoxDimens.Space16),
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    actionColor = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(12.dp),
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
        ) {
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
                            .padding(horizontal = ShotBoxDimens.Space16),
                        contentAlignment = Alignment.Center,
                    ) {
                        EmptyState(
                            title = stringResource(current.messageRes),
                            description = stringResource(R.string.ui_projects_error_description),
                            action = {
                                androidx.compose.material3.TextButton(onClick = viewModel::retry) {
                                    Text(
                                        text = stringResource(R.string.ui_projects_error_retry),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            },
                        )
                    }
                }

                is ProjectDetailUiState.Success -> {
                    DetailContent(
                        detail = current.detail,
                        order = shotOrder,
                        onOrderChange = { shotOrderNext -> orderName = shotOrderNext.name },
                        onRatioSelect = viewModel::updateAspectRatio,
                        onOpenShot = onOpenShot,
                        onOpenShootList = onOpenShootList,
                        onOpenStoryboard = onOpenStoryboard,
                        onExport = handleExport,
                        onCreateScene = {
                            editingScene = null
                            showSceneSheet = true
                        },
                        onEditScene = { scene ->
                            editingScene = scene
                            showSceneSheet = true
                        },
                        onDeleteScene = { sceneWithShots -> deletingScene = sceneWithShots },
                        onAddShot = viewModel::createShot,
                        onMoveShot = viewModel::moveShot,
                        onMoveTimelineShot = viewModel::moveTimelineShot,
                        onRequestPickSceneForShot = { showScenePicker = true },
                        onCoverChange = { showCoverEditor = true },
                    )
                }
            }
        }
    }

    if (showSceneSheet) {
        SceneEditSheet(
            scene = editingScene,
            suggestedNumber = nextSceneNumber(
                detail?.scenes?.map { it.scene.number }.orEmpty(),
            ),
            onDismiss = {
                showSceneSheet = false
                editingScene = null
            },
            onSave = { number, title, location, timeOfDay, notes ->
                val scene = editingScene
                if (scene == null) {
                    viewModel.createScene(number, title, location, timeOfDay, notes)
                } else {
                    viewModel.updateScene(scene, number, title, location, timeOfDay, notes)
                }
                showSceneSheet = false
                editingScene = null
            },
        )
    }

    if (showScenePicker && detail != null) {
        ScenePickerDialog(
            scenes = detail.scenes.map { it.scene },
            onDismiss = { showScenePicker = false },
            onPick = { sceneId ->
                showScenePicker = false
                detail.scenes.firstOrNull { it.scene.id == sceneId }
                    ?.let(viewModel::createShot)
            },
            onCreateScene = {
                showScenePicker = false
                editingScene = null
                showSceneSheet = true
            },
        )
    }

    if (showCoverEditor && project != null) {
        CoverEditorSheet(
            project = project,
            onDismiss = { showCoverEditor = false },
            onSaved = {
                showCoverEditor = false
                scope.launch {
                    snackbarHostState.showSnackbar(
                        message = context.getString(R.string.ui_projects_snack_cover_updated),
                        withDismissAction = true,
                        duration = SnackbarDuration.Short,
                    )
                }
            },
        )
    }

    if (showRenameDialog && project != null) {
        ProjectNameDialog(
            title = stringResource(R.string.ui_projects_rename_title),
            initialName = project.name,
            confirmLabel = stringResource(R.string.ui_projects_action_save),
            onDismiss = { showRenameDialog = false },
            onConfirm = { name ->
                viewModel.renameProject(name)
                showRenameDialog = false
            },
        )
    }

    if (showDeleteProjectDialog && project != null) {
        ConfirmDialog(
            title = stringResource(R.string.ui_projects_delete_title, project.name),
            message = stringResource(
                R.string.ui_projects_delete_message,
                detail?.scenes?.size ?: 0,
                detail?.shotCount ?: 0,
            ),
            confirmLabel = stringResource(R.string.ui_projects_action_delete),
            onDismiss = { showDeleteProjectDialog = false },
            onConfirm = {
                showDeleteProjectDialog = false
                viewModel.deleteProject()
            },
        )
    }

    deletingScene?.let { target ->
        ConfirmDialog(
            title = stringResource(
                R.string.ui_projects_scene_delete_title,
                target.scene.title.ifBlank {
                    stringResource(R.string.ui_projects_scene_untitled)
                },
            ),
            message = stringResource(
                R.string.ui_projects_scene_delete_message,
                target.shots.size,
            ),
            confirmLabel = stringResource(R.string.ui_projects_action_delete),
            onDismiss = { deletingScene = null },
            onConfirm = {
                viewModel.deleteScene(target.scene.id)
                deletingScene = null
            },
        )
    }
}

@Composable
private fun SimpleDetailTopBar(onBack: () -> Unit) {
    Column(
        modifier = Modifier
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
            Text(
                text = stringResource(R.string.screen_project_detail),
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.size(48.dp))
        }
        HorizontalDivider(color = ShotBoxOutline.copy(alpha = 0.6f))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DetailContent(
    detail: ProjectDetail,
    order: ShotOrder,
    onOrderChange: (ShotOrder) -> Unit,
    onRatioSelect: (AspectRatio) -> Unit,
    onOpenShot: (Long) -> Unit,
    onOpenShootList: () -> Unit,
    onOpenStoryboard: () -> Unit,
    onExport: () -> Unit,
    onCreateScene: () -> Unit,
    onEditScene: (Scene) -> Unit,
    onDeleteScene: (SceneWithShots) -> Unit,
    onAddShot: (SceneWithShots) -> Unit,
    onMoveShot: (Long, Int) -> Unit,
    onMoveTimelineShot: (Long, Int) -> Unit,
    onRequestPickSceneForShot: () -> Unit,
    onCoverChange: () -> Unit,
) {
    val ratio = AspectRatio.fromStorage(detail.project.aspectRatio)
    val firstScene = detail.scenes.firstOrNull()
    val shotCount = detail.shotCount
    val totalDuration = detail.totalDurationSec
    val doneCount = detail.scenes.sumOf { sceneWithShots ->
        sceneWithShots.shots.count { ShotStatus.fromStorage(it.status) == ShotStatus.DONE }
    }
    val timeline = remember(detail) { detail.timelineEntries() }
    val sceneListState = rememberLazyListState()
    val timelineListState = rememberLazyListState()

    // 220 ms cross-fade between "按场次" and "剪辑顺序"; each mode keeps its
    // own scroll position so flipping back and forth does not lose place.
    Crossfade(
        targetState = order,
        animationSpec = tween(durationMillis = 220),
        label = "shotOrderContent",
    ) { mode ->
        LazyColumn(
            state = if (mode == ShotOrder.SCENE) sceneListState else timelineListState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = ShotBoxDimens.Space16,
                end = ShotBoxDimens.Space16,
                top = ShotBoxDimens.Space12,
                bottom = ShotBoxDimens.Space32,
            ),
        ) {
            item(key = "overview") {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(ShotBoxDimens.Space12),
                    ) {
                        Text(
                            text = stringResource(R.string.ui_projects_detail_ratio),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        RatioSegmentedControl(
                            selected = ratio,
                            onSelect = onRatioSelect,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(ShotBoxDimens.Space8))
                    Text(
                        text = stringResource(R.string.ui_projects_detail_ratio_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(ShotBoxDimens.Space16))
                    HeroPreview(
                        project = detail.project,
                        scene = firstScene?.scene,
                        totalDurationSec = totalDuration,
                        onChangeCover = onCoverChange,
                    )
                    Spacer(Modifier.height(ShotBoxDimens.Space16))
                    ProjectStatsStrip(
                        shotCount = shotCount,
                        totalDurationSec = totalDuration,
                        doneCount = doneCount,
                    )
                    Spacer(Modifier.height(ShotBoxDimens.Space16))
                    DetailEntryActions(
                        onOpenShootList = onOpenShootList,
                        onOpenStoryboard = onOpenStoryboard,
                        onExport = onExport,
                    )
                    Spacer(Modifier.height(ShotBoxDimens.Space24))
                    ShotOrderSwitch(
                        selected = order,
                        onSelect = onOrderChange,
                        sceneCount = detail.scenes.size,
                        shotCount = shotCount,
                    )
                    Spacer(Modifier.height(ShotBoxDimens.Space16))
                    StoryboardHeader(
                        sceneCount = detail.scenes.size,
                        shotCount = shotCount,
                    )
                    Spacer(Modifier.height(ShotBoxDimens.Space8))
                }
            }

            when {
                detail.scenes.isEmpty() -> {
                    item(key = "no_scenes") {
                        EmptyArtState(
                            title = stringResource(R.string.ui_projects_scene_empty_title),
                            description = stringResource(R.string.ui_projects_scene_empty_description),
                            actionLabel = stringResource(R.string.ui_projects_scene_empty_action),
                            onAction = onCreateScene,
                        )
                    }
                }

                mode == ShotOrder.SCENE -> {
                    detail.scenes.forEach { sceneWithShots ->
                        item(key = "scene_${sceneWithShots.scene.id}") {
                            Column {
                                SceneHeader(
                                    scene = sceneWithShots,
                                    onEdit = { onEditScene(sceneWithShots.scene) },
                                    onDelete = { onDeleteScene(sceneWithShots) },
                                    onAddShot = { onAddShot(sceneWithShots) },
                                )
                                Spacer(Modifier.height(ShotBoxDimens.Space12))
                            }
                        }
                        itemsIndexed(
                            items = sceneWithShots.shots,
                            key = { _, shot -> "shot_${shot.id}" },
                        ) { index, shot ->
                            Column(modifier = Modifier.animateItemPlacement()) {
                                ShotCard(
                                    shot = shot,
                                    coverColor = detail.project.coverColor,
                                    index = index,
                                    shotCount = sceneWithShots.shots.size,
                                    onOpen = { onOpenShot(shot.id) },
                                    onMoveTo = { targetIndex -> onMoveShot(shot.id, targetIndex) },
                                )
                                Spacer(Modifier.height(ShotBoxDimens.Space12))
                            }
                        }
                        item(key = "add_shot_${sceneWithShots.scene.id}") {
                            Column {
                                AddShotButton(onClick = { onAddShot(sceneWithShots) })
                                Spacer(Modifier.height(ShotBoxDimens.Space24))
                            }
                        }
                    }
                }

                timeline.isEmpty() -> {
                    item(key = "timeline_empty") {
                        EmptyArtState(
                            title = stringResource(R.string.ui_projects_timeline_empty_title),
                            description = stringResource(R.string.ui_projects_timeline_empty_desc),
                            actionLabel = stringResource(R.string.ui_projects_timeline_empty_action),
                            onAction = { onOrderChange(ShotOrder.SCENE) },
                        )
                    }
                }

                else -> {
                    item(key = "timeline_hint") {
                        Column {
                            TimelineSectionHint()
                            Spacer(Modifier.height(ShotBoxDimens.Space12))
                        }
                    }
                    itemsIndexed(
                        items = timeline,
                        key = { _, entry -> "timeline_${entry.shot.id}" },
                    ) { index, entry ->
                        val sceneTitle = entry.scene.title.ifBlank {
                            stringResource(R.string.ui_projects_scene_untitled)
                        }
                        val sceneNumber = entry.scene.number.ifBlank { "—" }
                        Column(modifier = Modifier.animateItemPlacement()) {
                            ShotCard(
                                shot = entry.shot,
                                coverColor = detail.project.coverColor,
                                index = index,
                                shotCount = timeline.size,
                                sceneLabel = stringResource(
                                    R.string.ui_projects_scene_label_card,
                                    sceneNumber,
                                    sceneTitle,
                                ),
                                orderLabel = stringResource(
                                    R.string.ui_projects_timeline_badge,
                                    index + 1,
                                ),
                                onOpen = { onOpenShot(entry.shot.id) },
                                onMoveTo = { targetIndex ->
                                    onMoveTimelineShot(entry.shot.id, targetIndex)
                                },
                            )
                            Spacer(Modifier.height(ShotBoxDimens.Space12))
                        }
                    }
                    item(key = "timeline_add") {
                        Column {
                            AddShotButton(
                                onClick = onRequestPickSceneForShot,
                                label = stringResource(R.string.ui_projects_timeline_add),
                            )
                            Spacer(Modifier.height(ShotBoxDimens.Space24))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScenePickerDialog(
    scenes: List<Scene>,
    onDismiss: () -> Unit,
    onPick: (Long) -> Unit,
    onCreateScene: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = stringResource(R.string.ui_projects_scene_picker_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                scenes.forEach { scene ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onPick(scene.id) }
                            .padding(horizontal = 4.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SceneNumberBadge(scene.number)
                        Spacer(Modifier.width(ShotBoxDimens.Space12))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = scene.title.ifBlank {
                                    stringResource(R.string.ui_projects_scene_untitled)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                            if (scene.location.isNotBlank()) {
                                Text(
                                    text = scene.location,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onCreateScene) {
                Text(
                    text = stringResource(R.string.ui_projects_scene_picker_new),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.ui_projects_action_cancel),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    )
}
