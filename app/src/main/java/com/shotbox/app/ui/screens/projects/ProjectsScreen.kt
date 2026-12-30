package com.shotbox.app.ui.screens.projects

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shotbox.app.R
import com.shotbox.app.data.local.relation.ProjectSummary
import com.shotbox.app.ui.common.rememberShotBoxViewModelFactory
import com.shotbox.app.ui.components.projects.CoverEditorSheet
import com.shotbox.app.ui.components.projects.EmptyArtState
import com.shotbox.app.ui.components.projects.NewProjectSheet
import com.shotbox.app.ui.components.projects.ProjectCard
import com.shotbox.app.ui.components.projects.ProjectNameDialog
import com.shotbox.app.ui.components.projects.ProjectSearchField
import com.shotbox.app.ui.components.projects.ProjectsBrandHeader
import com.shotbox.app.ui.components.projects.ProjectsLoadingSkeleton
import com.shotbox.app.ui.components.projects.SearchEmptyState
import com.shotbox.app.ui.components.projects.SectionHeading
import com.shotbox.app.ui.components.projects.ConfirmDialog
import com.shotbox.app.ui.theme.ShotBoxBrushes
import com.shotbox.app.ui.theme.ShotBoxDimens
import kotlinx.coroutines.launch

@Composable
fun ProjectsScreen(onOpenProject: (Long) -> Unit) {
    val viewModel: ProjectsViewModel = viewModel(
        factory = rememberShotBoxViewModelFactory(),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()

    var query by rememberSaveable { mutableStateOf("") }
    var showCreateSheet by rememberSaveable { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<ProjectSummary?>(null) }
    var deleteTarget by remember { mutableStateOf<ProjectSummary?>(null) }
    var coverTarget by remember { mutableStateOf<ProjectSummary?>(null) }

    LaunchedEffect(Unit) {
        viewModel.onQueryChange(query)
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is ProjectsEvent.Message -> {
                    snackbarHostState.showSnackbar(
                        message = context.getString(event.messageRes),
                        withDismissAction = true,
                        duration = SnackbarDuration.Short,
                    )
                }

                ProjectsEvent.ProjectCreated -> {
                    query = ""
                    viewModel.onQueryChange("")
                    focusManager.clearFocus()
                    listState.animateScrollToItem(0)
                }
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(horizontal = ShotBoxDimens.Space16),
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    actionColor = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.padding(bottom = ShotBoxDimens.Space8),
                )
            }
        },
        floatingActionButton = {
            val fabShape = RoundedCornerShape(18.dp)
            // Gradient fill drawn by the wrapper; the FAB itself is transparent
            // so Material's tonal elevation does not grey out the amber.
            Box(
                modifier = Modifier
                    .shadow(
                        elevation = 10.dp,
                        shape = fabShape,
                        ambientColor = Color.Black.copy(alpha = 0.16f),
                        spotColor = Color.Black.copy(alpha = 0.22f),
                    )
                    .clip(fabShape)
                    .background(ShotBoxBrushes.Amber),
            ) {
                ExtendedFloatingActionButton(
                    onClick = { showCreateSheet = true },
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = fabShape,
                    elevation = FloatingActionButtonDefaults.elevation(
                        defaultElevation = 0.dp,
                        pressedElevation = 0.dp,
                        hoveredElevation = 0.dp,
                    ),
                    modifier = Modifier.background(Color.Transparent),
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                        )
                    },
                    text = {
                        Text(
                            text = stringResource(R.string.ui_projects_new_title),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    },
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (val current = state) {
                ProjectsUiState.Loading -> ProjectsLoadingSkeleton()

                is ProjectsUiState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .padding(horizontal = ShotBoxDimens.Space16),
                        contentAlignment = Alignment.Center,
                    ) {
                        EmptyArtState(
                            title = stringResource(current.messageRes),
                            description = stringResource(R.string.ui_projects_error_description),
                            actionLabel = stringResource(R.string.ui_projects_error_retry),
                            onAction = viewModel::retry,
                        )
                    }
                }

                is ProjectsUiState.Success -> {
                    ProjectsList(
                        projects = current.projects,
                        query = query,
                        listState = listState,
                        onQueryChange = {
                            query = it
                            viewModel.onQueryChange(it)
                        },
                        onOpenProject = onOpenProject,
                        onCreateProject = { showCreateSheet = true },
                        onRenameProject = { renameTarget = it },
                        onDuplicateProject = { viewModel.duplicateProject(it.project.id) },
                        onDeleteProject = { deleteTarget = it },
                        onChangeCover = { coverTarget = it },
                    )
                }
            }
        }
    }

    if (showCreateSheet) {
        NewProjectSheet(
            onDismiss = { showCreateSheet = false },
            onCreate = { name, ratio, coverColor, coverImageUri ->
                showCreateSheet = false
                viewModel.createProject(name, ratio, coverColor, coverImageUri)
            },
        )
    }

    coverTarget?.let { target ->
        CoverEditorSheet(
            project = target.project,
            onDismiss = { coverTarget = null },
            onSaved = {
                coverTarget = null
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

    renameTarget?.let { target ->
        ProjectNameDialog(
            title = stringResource(R.string.ui_projects_rename_title),
            initialName = target.project.name,
            confirmLabel = stringResource(R.string.ui_projects_action_save),
            onDismiss = { renameTarget = null },
            onConfirm = { name ->
                viewModel.renameProject(target.project.id, name)
                renameTarget = null
            },
        )
    }

    deleteTarget?.let { target ->
        ConfirmDialog(
            title = stringResource(R.string.ui_projects_delete_title, target.project.name),
            message = stringResource(
                R.string.ui_projects_delete_message,
                target.sceneCount,
                target.shotCount,
            ),
            confirmLabel = stringResource(R.string.ui_projects_action_delete),
            onDismiss = { deleteTarget = null },
            onConfirm = {
                viewModel.deleteProject(target.project.id)
                deleteTarget = null
            },
        )
    }
}

@Composable
private fun ProjectsList(
    projects: List<ProjectSummary>,
    query: String,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onQueryChange: (String) -> Unit,
    onOpenProject: (Long) -> Unit,
    onCreateProject: () -> Unit,
    onRenameProject: (ProjectSummary) -> Unit,
    onDuplicateProject: (ProjectSummary) -> Unit,
    onDeleteProject: (ProjectSummary) -> Unit,
    onChangeCover: (ProjectSummary) -> Unit,
) {
    val coverTitles = stringArrayResource(R.array.ui_projects_cover_titles)

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = ShotBoxDimens.Space16,
            end = ShotBoxDimens.Space16,
            top = ShotBoxDimens.Space8,
            bottom = 104.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(ShotBoxDimens.Space16),
    ) {
        item(key = "header") {
            Column {
                ProjectsBrandHeader()
                Spacer(Modifier.height(ShotBoxDimens.Space16))
                ProjectSearchField(
                    query = query,
                    onQueryChange = onQueryChange,
                )
            }
        }

        item(key = "section") {
            SectionHeading(
                title = stringResource(R.string.ui_projects_section_recent),
                trailing = stringResource(R.string.ui_projects_section_count, projects.size),
                modifier = Modifier.padding(top = ShotBoxDimens.Space4),
            )
        }

        when {
            projects.isEmpty() && query.isBlank() -> {
                item(key = "empty") {
                    EmptyArtState(
                        title = stringResource(R.string.ui_projects_empty_title),
                        description = stringResource(R.string.ui_projects_empty_description),
                        actionLabel = stringResource(R.string.ui_projects_empty_action),
                        onAction = onCreateProject,
                    )
                }
            }

            projects.isEmpty() -> {
                item(key = "search_empty") {
                    SearchEmptyState(
                        title = stringResource(R.string.ui_projects_search_empty_title),
                        description = stringResource(R.string.ui_projects_search_empty_description),
                    )
                }
            }

            else -> {
                itemsIndexed(
                    items = projects,
                    key = { _, summary -> "project_${summary.project.id}" },
                ) { index, summary ->
                    // Staggered first appearance: each card fades and rises a
                    // little, top cards first. Once shown it stays shown while
                    // scrolling, so the list never feels busy.
                    var appeared by rememberSaveable(summary.project.id) { mutableStateOf(false) }
                    LaunchedEffect(summary.project.id) { appeared = true }
                    val stagger = index.coerceAtMost(6) * 45
                    AnimatedVisibility(
                        visible = appeared,
                        enter = fadeIn(tween(durationMillis = 280, delayMillis = stagger)) +
                            slideInVertically(tween(durationMillis = 280, delayMillis = stagger)) {
                                it / 5
                            },
                    ) {
                        ProjectCard(
                            summary = summary,
                            index = index,
                            coverTitle = coverTitles[index % coverTitles.size],
                            onOpen = { onOpenProject(summary.project.id) },
                            onRename = { onRenameProject(summary) },
                            onDuplicate = { onDuplicateProject(summary) },
                            onDelete = { onDeleteProject(summary) },
                            onChangeCover = { onChangeCover(summary) },
                        )
                    }
                }
            }
        }

        item(key = "bottom") {
            Spacer(Modifier.height(ShotBoxDimens.Space8))
        }
    }
}
