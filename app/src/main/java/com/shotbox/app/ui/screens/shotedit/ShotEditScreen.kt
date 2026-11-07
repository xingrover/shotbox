package com.shotbox.app.ui.screens.shotedit

import android.content.ActivityNotFoundException
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shotbox.app.R
import com.shotbox.app.data.local.entity.Shot
import com.shotbox.app.domain.model.AspectRatio
import com.shotbox.app.domain.model.CameraMove
import com.shotbox.app.domain.model.ShotSize
import com.shotbox.app.ui.common.rememberShotBoxViewModelFactory
import com.shotbox.app.ui.components.EmptyState
import com.shotbox.app.ui.components.LoadingScreen
import com.shotbox.app.ui.components.shots.ShotArtwork
import com.shotbox.app.ui.components.shots.ShotChoiceChip
import com.shotbox.app.ui.components.shots.ShotDurationStepper
import com.shotbox.app.ui.components.shots.ShotEyebrow
import com.shotbox.app.ui.components.shots.ShotMono
import com.shotbox.app.ui.components.shots.ShotSnackbarHost
import com.shotbox.app.ui.components.shots.ShotStatusSegmented
import com.shotbox.app.ui.components.shots.ShotSubtitleTopBar
import com.shotbox.app.ui.components.shots.displaySceneNumber
import com.shotbox.app.ui.components.shots.formatShotDuration
import com.shotbox.app.ui.components.shots.formatTotalDuration
import com.shotbox.app.ui.components.shots.frameRatio
import com.shotbox.app.ui.screens.drawing.DrawingDialog
import com.shotbox.app.ui.theme.ShotBoxDimens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val TAG = "ShotEditScreen"

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ShotEditScreen(
    shotId: Long,
    onBack: () -> Unit,
) {
    val viewModel: ShotEditViewModel = viewModel(
        factory = rememberShotBoxViewModelFactory(shotId = shotId),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val importing by viewModel.importing.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var showDiscardDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var drawingTarget by remember { mutableStateOf<DrawingTarget?>(null) }
    var showMenu by remember { mutableStateOf(false) }
    var attemptedSave by remember { mutableStateOf(false) }
    var navigated by remember { mutableStateOf(false) }
    var finishing by remember { mutableStateOf(false) }

    val success = state as? ShotEditUiState.Success
    val dirty = success?.isDirty == true

    fun leave() {
        if (!navigated) {
            navigated = true
            onBack()
        }
    }

    fun requestBack() {
        when {
            finishing -> leave()
            dirty -> showDiscardDialog = true
            else -> leave()
        }
    }

    BackHandler(
        enabled = !finishing &&
            dirty &&
            !showDiscardDialog &&
            !showDeleteDialog &&
            drawingTarget == null,
    ) {
        showDiscardDialog = true
    }

    val pickReference = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) viewModel.importImage(uri)
    }

    // GetContent is the fallback for devices/ROMs where the Photo Picker is
    // missing or returns unreadable URIs.
    val pickFromFiles = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) viewModel.importImage(uri)
    }

    fun showPickerUnavailable() {
        scope.launch {
            snackbarHostState.showSnackbar(
                message = context.getString(R.string.ui_shots_image_picker_unavailable),
                duration = SnackbarDuration.Short,
            )
        }
    }

    fun openFilePicker() {
        try {
            pickFromFiles.launch("image/*")
        } catch (notFound: ActivityNotFoundException) {
            Log.e(TAG, "No document picker available", notFound)
            showPickerUnavailable()
        } catch (error: Exception) {
            Log.e(TAG, "Unable to launch document picker", error)
            showPickerUnavailable()
        }
    }

    fun openPicker() {
        try {
            pickReference.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
        } catch (notFound: ActivityNotFoundException) {
            Log.w(TAG, "Photo Picker unavailable, using document picker", notFound)
            openFilePicker()
        } catch (error: Exception) {
            Log.e(TAG, "Unable to launch Photo Picker, using document picker", error)
            openFilePicker()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                ShotEditEvent.Saved -> {
                    finishing = true
                    launch {
                        snackbarHostState.showSnackbar(
                            message = context.getString(R.string.ui_shots_saved),
                            duration = SnackbarDuration.Short,
                        )
                    }
                    delay(650)
                    leave()
                }

                ShotEditEvent.Deleted -> {
                    finishing = true
                    launch {
                        snackbarHostState.showSnackbar(
                            message = context.getString(R.string.ui_shots_deleted),
                            duration = SnackbarDuration.Short,
                        )
                    }
                    delay(450)
                    leave()
                }

                is ShotEditEvent.Error -> {
                    launch {
                        snackbarHostState.showSnackbar(
                            message = context.getString(event.messageRes),
                            duration = SnackbarDuration.Short,
                        )
                    }
                }

                is ShotEditEvent.ImageImportFailed -> {
                    launch {
                        val result = snackbarHostState.showSnackbar(
                            message = context.getString(event.messageRes),
                            actionLabel = context.getString(R.string.ui_shots_image_retry),
                            withDismissAction = false,
                            duration = SnackbarDuration.Long,
                        )
                        if (result == SnackbarResult.ActionPerformed) {
                            openPicker()
                        }
                    }
                }
            }
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            ShotSnackbarHost(hostState = snackbarHostState)
        },
        topBar = {
            ShotSubtitleTopBar(
                title = stringResource(R.string.ui_shots_editor_title),
                subtitle = success?.scene?.number?.let { number ->
                    stringResource(R.string.ui_shots_editor_subtitle, displaySceneNumber(number))
                } ?: stringResource(R.string.ui_shots_editor_subtitle_empty),
                onBack = { requestBack() },
                actions = {
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = stringResource(R.string.ui_shots_more),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(R.string.ui_shots_delete_action),
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    showDeleteDialog = true
                                },
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (success != null) {
                ShotEditBottomBar(
                    busy = busy,
                    onDelete = { showDeleteDialog = true },
                    onSave = {
                        attemptedSave = true
                        if (success.draft.shotNumber.isBlank()) {
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    context.getString(R.string.ui_shots_validation_number),
                                )
                            }
                        } else if (success.draft.durationSec <= 0) {
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    context.getString(R.string.ui_shots_validation_duration),
                                )
                            }
                        } else {
                            viewModel.save()
                        }
                    },
                )
            }
        },
    ) { innerPadding ->
        when (val current = state) {
            ShotEditUiState.Loading -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                LoadingScreen()
            }

            is ShotEditUiState.Error -> Box(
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

            is ShotEditUiState.Success -> {
                val draft = current.draft
                val numberError = attemptedSave && draft.shotNumber.isBlank()
                val durationError = attemptedSave && draft.durationSec <= 0
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(
                        start = ShotBoxDimens.Space16,
                        end = ShotBoxDimens.Space16,
                        top = ShotBoxDimens.Space8,
                        bottom = ShotBoxDimens.Space24,
                    ),
                    verticalArrangement = Arrangement.spacedBy(ShotBoxDimens.Space12),
                ) {
                    item(key = "preview") {
                        ShotPreviewCard(
                            shotNumber = draft.shotNumber.ifBlank { current.shot.shotNumber },
                            imageUri = draft.imageUri,
                            seed = current.shot.id.toInt(),
                            sceneNumber = current.scene?.number,
                            sceneTitle = current.scene?.title,
                            sceneLocation = current.scene?.location,
                            lens = draft.lens,
                            durationSec = draft.durationSec,
                            aspectRatio = current.aspectRatio.frameRatio,
                        )
                    }
                    item(key = "reference") {
                        ReferenceImageRow(
                            imageUri = draft.imageUri,
                            seed = current.shot.id.toInt(),
                            hasImage = !draft.imageUri.isNullOrBlank(),
                            importing = importing,
                            onChange = { openPicker() },
                            onPickFromFile = { openFilePicker() },
                            onDraw = {
                                drawingTarget = DrawingTarget(
                                    shot = current.shot,
                                    aspectRatio = current.aspectRatio,
                                )
                            },
                            onRemove = { viewModel.removeImage() },
                        )
                    }
                    item(key = "form") {
                        ShotFormCard(
                            draft = draft,
                            sceneNumber = current.scene?.number,
                            sceneLocation = current.scene?.location,
                            numberError = numberError,
                            durationError = durationError,
                            onDraftChange = viewModel::updateDraft,
                        )
                    }
                    item(key = "text") {
                        ShotTextCard(
                            draft = draft,
                            onDraftChange = viewModel::updateDraft,
                        )
                    }
                }
            }
        }
    }

    drawingTarget?.let { target ->
        DrawingDialog(
            shot = target.shot,
            aspectRatio = target.aspectRatio,
            onDismiss = { drawingTarget = null },
            onSaved = { drawnUri ->
                drawingTarget = null
                // Apply the new URI to the in-memory draft immediately. The
                // previous async DB re-read could lose the race with a quick
                // 保存 and restore the old reference image.
                viewModel.applyDrawnImage(drawnUri)
                scope.launch {
                    snackbarHostState.showSnackbar(
                        message = context.getString(R.string.ui_drawing_saved),
                        duration = SnackbarDuration.Short,
                    )
                }
            },
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text(stringResource(R.string.ui_shots_discard_title)) },
            text = { Text(stringResource(R.string.ui_shots_discard_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        leave()
                    },
                ) {
                    Text(
                        text = stringResource(R.string.ui_shots_discard_confirm),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text(
                        text = stringResource(R.string.ui_shots_keep_editing),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
        )
    }

    if (showDeleteDialog && success != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = {
                Text(
                    stringResource(
                        R.string.ui_shots_delete_confirm_title,
                        success.shot.shotNumber,
                    ),
                )
            },
            text = { Text(stringResource(R.string.ui_shots_delete_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        viewModel.delete()
                    },
                ) {
                    Text(
                        text = stringResource(R.string.ui_shots_delete_action),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(
                        text = stringResource(R.string.ui_shots_action_cancel),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
        )
    }
}

@Composable
private fun ShotPreviewCard(
    shotNumber: String,
    imageUri: String?,
    seed: Int,
    sceneNumber: String?,
    sceneTitle: String?,
    sceneLocation: String?,
    lens: String,
    durationSec: Int,
    aspectRatio: Float,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface)
            .border(1.dp, colors.outline, RoundedCornerShape(16.dp))
            .aspectRatio(aspectRatio),
    ) {
        ShotArtwork(
            imageUri = imageUri,
            seed = seed,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            label = shotNumber,
            labelSize = 46.sp,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.55f to Color.Transparent,
                        1.0f to Color.Black.copy(alpha = 0.82f),
                    ),
                ),
        )
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(ShotBoxDimens.Space12),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ShotBoxDimens.Space8),
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color.Black.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
            ) {
                Text(
                    text = shotNumber,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    color = colors.primary,
                    fontFamily = ShotMono,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
            Text(
                text = stringResource(R.string.ui_shots_preview_caption),
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 10.sp,
                letterSpacing = 1.sp,
            )
        }
        Surface(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(ShotBoxDimens.Space12),
            shape = RoundedCornerShape(6.dp),
            color = Color.Black.copy(alpha = 0.55f),
        ) {
            Text(
                text = formatShotDuration(durationSec),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                color = Color.White.copy(alpha = 0.9f),
                fontFamily = ShotMono,
                fontSize = 11.sp,
            )
        }
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(ShotBoxDimens.Space12),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = sceneTitle ?: stringResource(R.string.ui_shots_preview_latin),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val sceneLabel = sceneNumber?.let {
                    stringResource(R.string.ui_shots_hud_scene_short, displaySceneNumber(it))
                }
                val sceneLine = listOfNotNull(
                    sceneLabel,
                    sceneLocation?.takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                if (sceneLine.isNotBlank()) {
                    Text(
                        text = sceneLine,
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(ShotBoxDimens.Space8))
            Text(
                text = if (lens.isBlank()) {
                    stringResource(R.string.ui_shots_hud_lens_empty)
                } else {
                    stringResource(R.string.ui_shots_hud_lens, lens)
                },
                color = Color.White.copy(alpha = 0.7f),
                fontFamily = ShotMono,
                fontSize = 11.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ReferenceImageRow(
    imageUri: String?,
    seed: Int,
    hasImage: Boolean,
    importing: Boolean,
    onChange: () -> Unit,
    onPickFromFile: () -> Unit,
    onDraw: () -> Unit,
    onRemove: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface)
            .border(1.dp, colors.outline, RoundedCornerShape(16.dp))
            .clickable(enabled = !importing, onClick = onChange)
            .padding(ShotBoxDimens.Space12),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(width = 64.dp, height = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.surfaceVariant),
            ) {
                ShotArtwork(
                    imageUri = imageUri,
                    seed = seed,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
                if (importing) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = colors.primary,
                            strokeWidth = 2.dp,
                        )
                    }
                }
            }
            Spacer(Modifier.width(ShotBoxDimens.Space12))
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(
                        R.string.ui_shots_reference_count,
                        if (hasImage) 1 else 0,
                        1,
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.onSurface,
                    maxLines = 1,
                )
                Spacer(Modifier.height(2.dp))
                if (importing) {
                    Text(
                        text = stringResource(R.string.ui_shots_reference_importing),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.primary,
                    )
                } else {
                    ShotEyebrow(
                        text = stringResource(
                            R.string.ui_shots_reference_meta,
                            if (hasImage) 1 else 0,
                            1,
                        ),
                    )
                }
            }
            Spacer(Modifier.width(ShotBoxDimens.Space8))
            if (importing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = colors.primary,
                    strokeWidth = 2.dp,
                )
            } else {
                OutlinedButton(
                    onClick = onChange,
                    modifier = Modifier.height(48.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, colors.outline),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = colors.onSurface,
                    ),
                ) {
                    Text(
                        text = stringResource(R.string.ui_shots_reference_change),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = onPickFromFile,
                enabled = !importing,
                contentPadding = PaddingValues(horizontal = 8.dp),
                colors = ButtonDefaults.textButtonColors(
                    contentColor = colors.onSurfaceVariant,
                ),
            ) {
                Text(
                    text = stringResource(R.string.ui_shots_reference_from_file),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            TextButton(
                onClick = onDraw,
                enabled = !importing,
                contentPadding = PaddingValues(horizontal = 8.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = colors.primary),
            ) {
                Icon(
                    imageVector = Icons.Filled.Create,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.ui_drawing_entry),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            Spacer(Modifier.weight(1f))
            if (hasImage) {
                TextButton(
                    onClick = onRemove,
                    enabled = !importing,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.error),
                ) {
                    Text(
                        text = stringResource(R.string.ui_shots_reference_remove),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShotFormCard(
    draft: ShotDraft,
    sceneNumber: String?,
    sceneLocation: String?,
    numberError: Boolean,
    durationError: Boolean,
    onDraftChange: ((ShotDraft) -> ShotDraft) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface)
            .border(1.dp, colors.outline, RoundedCornerShape(16.dp))
            .padding(ShotBoxDimens.Space16),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(Modifier.weight(1f)) {
                FieldLabel(
                    title = stringResource(R.string.ui_shots_shot_number),
                    latin = stringResource(R.string.ui_shots_latin_shot_number),
                )
                Spacer(Modifier.height(ShotBoxDimens.Space8))
                OutlinedTextField(
                    value = draft.shotNumber,
                    onValueChange = { value ->
                        onDraftChange { it.copy(shotNumber = value.take(12)) }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    isError = numberError,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.ui_shots_shot_number_hint),
                            color = colors.onSurfaceVariant.copy(alpha = 0.5f),
                        )
                    },
                    supportingText = if (numberError) {
                        {
                            Text(
                                text = stringResource(R.string.ui_shots_validation_number),
                                color = colors.error,
                                fontSize = 11.sp,
                            )
                        }
                    } else {
                        null
                    },
                    shape = RoundedCornerShape(12.dp),
                    textStyle = MaterialTheme.typography.bodyLarge,
                    colors = shotTextFieldColors(),
                )
            }
            Spacer(Modifier.width(ShotBoxDimens.Space12))
            SceneBadge(
                sceneNumber = sceneNumber,
                sceneLocation = sceneLocation,
            )
        }

        SectionDivider()

        FieldLabel(
            title = stringResource(R.string.ui_shots_shot_size),
            latin = stringResource(R.string.ui_shots_latin_shot_size),
        )
        Spacer(Modifier.height(ShotBoxDimens.Space4))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(ShotBoxDimens.Space8),
        ) {
            items(items = ShotSize.entries, key = { it.name }) { size ->
                ShotChoiceChip(
                    text = stringResource(size.labelRes),
                    selected = draft.shotSize == size,
                    onClick = { onDraftChange { it.copy(shotSize = size) } },
                )
            }
        }

        Spacer(Modifier.height(ShotBoxDimens.Space8))

        FieldLabel(
            title = stringResource(R.string.ui_shots_camera_move),
            latin = stringResource(R.string.ui_shots_latin_camera_move),
        )
        Spacer(Modifier.height(ShotBoxDimens.Space4))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(ShotBoxDimens.Space8),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            CameraMove.entries.forEach { move ->
                ShotChoiceChip(
                    text = stringResource(move.labelRes),
                    selected = draft.cameraMove == move,
                    onClick = { onDraftChange { it.copy(cameraMove = move) } },
                )
            }
        }

        SectionDivider()

        Row(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1.15f)) {
                FieldLabel(
                    title = stringResource(R.string.ui_shots_duration),
                    latin = stringResource(R.string.ui_shots_latin_duration),
                )
                Spacer(Modifier.height(ShotBoxDimens.Space8))
                ShotDurationStepper(
                    value = draft.durationSec.coerceIn(0, 60),
                    onValueChange = { value ->
                        onDraftChange { it.copy(durationSec = value) }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (durationError) {
                        stringResource(R.string.ui_shots_validation_duration)
                    } else {
                        stringResource(
                            R.string.ui_shots_duration_total,
                            formatTotalDuration(draft.durationSec.coerceAtLeast(0)),
                        )
                    },
                    color = if (durationError) colors.error else colors.onSurfaceVariant,
                    fontSize = 11.sp,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.width(ShotBoxDimens.Space12))
            Column(Modifier.weight(0.85f)) {
                FieldLabel(
                    title = stringResource(R.string.ui_shots_lens),
                    latin = stringResource(R.string.ui_shots_latin_lens),
                )
                Spacer(Modifier.height(ShotBoxDimens.Space8))
                OutlinedTextField(
                    value = draft.lens,
                    onValueChange = { value ->
                        onDraftChange { it.copy(lens = value.take(16)) }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    suffix = {
                        Text(
                            text = stringResource(R.string.ui_shots_lens_unit),
                            color = colors.onSurfaceVariant,
                            fontSize = 12.sp,
                        )
                    },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.ui_shots_lens_hint),
                            color = colors.onSurfaceVariant.copy(alpha = 0.5f),
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    textStyle = MaterialTheme.typography.bodyLarge,
                    colors = shotTextFieldColors(),
                )
            }
        }

        Spacer(Modifier.height(ShotBoxDimens.Space16))

        FieldLabel(
            title = stringResource(R.string.ui_shots_equipment),
            latin = stringResource(R.string.ui_shots_latin_equipment),
        )
        Spacer(Modifier.height(ShotBoxDimens.Space8))
        OutlinedTextField(
            value = draft.equipment,
            onValueChange = { value ->
                onDraftChange { it.copy(equipment = value.take(80)) }
            },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = {
                Text(
                    text = stringResource(R.string.ui_shots_equipment_hint),
                    color = colors.onSurfaceVariant.copy(alpha = 0.5f),
                )
            },
            shape = RoundedCornerShape(12.dp),
            textStyle = MaterialTheme.typography.bodyLarge,
            colors = shotTextFieldColors(),
        )

        SectionDivider()

        FieldLabel(
            title = stringResource(R.string.ui_shots_status),
            latin = stringResource(R.string.ui_shots_latin_status),
        )
        Spacer(Modifier.height(ShotBoxDimens.Space8))
        ShotStatusSegmented(
            selected = draft.status,
            onSelect = { status ->
                onDraftChange { it.copy(status = status) }
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ShotTextCard(
    draft: ShotDraft,
    onDraftChange: ((ShotDraft) -> ShotDraft) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface)
            .border(1.dp, colors.outline, RoundedCornerShape(16.dp))
            .padding(ShotBoxDimens.Space16),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.ui_shots_section_story),
                style = MaterialTheme.typography.titleSmall,
                color = colors.onSurface,
            )
            Spacer(Modifier.weight(1f))
            ShotEyebrow(text = stringResource(R.string.ui_shots_section_story_latin))
        }

        Spacer(Modifier.height(ShotBoxDimens.Space12))

        FieldLabel(
            title = stringResource(R.string.ui_shots_description),
            latin = null,
        )
        Spacer(Modifier.height(ShotBoxDimens.Space8))
        OutlinedTextField(
            value = draft.description,
            onValueChange = { value ->
                onDraftChange { it.copy(description = value.take(500)) }
            },
            modifier = Modifier.fillMaxWidth(),
            minLines = 4,
            maxLines = 6,
            placeholder = {
                Text(
                    text = stringResource(R.string.ui_shots_description_hint),
                    color = colors.onSurfaceVariant.copy(alpha = 0.5f),
                )
            },
            supportingText = {
                Text(
                    text = stringResource(
                        R.string.ui_shots_counter,
                        draft.description.length,
                        500,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    color = colors.onSurfaceVariant.copy(alpha = 0.7f),
                    fontSize = 11.sp,
                    textAlign = TextAlign.End,
                )
            },
            shape = RoundedCornerShape(12.dp),
            textStyle = MaterialTheme.typography.bodyLarge,
            colors = shotTextFieldColors(),
        )

        Spacer(Modifier.height(ShotBoxDimens.Space8))

        FieldLabel(title = stringResource(R.string.ui_shots_dialogue))
        Spacer(Modifier.height(ShotBoxDimens.Space8))
        OutlinedTextField(
            value = draft.dialogue,
            onValueChange = { value ->
                onDraftChange { it.copy(dialogue = value.take(300)) }
            },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2,
            maxLines = 4,
            placeholder = {
                Text(
                    text = stringResource(R.string.ui_shots_dialogue_hint),
                    color = colors.onSurfaceVariant.copy(alpha = 0.5f),
                )
            },
            shape = RoundedCornerShape(12.dp),
            textStyle = MaterialTheme.typography.bodyMedium,
            colors = shotTextFieldColors(),
        )

        Spacer(Modifier.height(ShotBoxDimens.Space16))

        FieldLabel(title = stringResource(R.string.ui_shots_notes))
        Spacer(Modifier.height(ShotBoxDimens.Space8))
        OutlinedTextField(
            value = draft.notes,
            onValueChange = { value ->
                onDraftChange { it.copy(notes = value.take(300)) }
            },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2,
            maxLines = 4,
            placeholder = {
                Text(
                    text = stringResource(R.string.ui_shots_notes_hint),
                    color = colors.onSurfaceVariant.copy(alpha = 0.5f),
                )
            },
            shape = RoundedCornerShape(12.dp),
            textStyle = MaterialTheme.typography.bodyMedium,
            colors = shotTextFieldColors(),
        )
    }
}

@Composable
private fun SceneBadge(sceneNumber: String?, sceneLocation: String?) {
    val colors = MaterialTheme.colorScheme
    val sceneLabel = sceneNumber?.let {
        stringResource(R.string.ui_shots_hud_scene_short, displaySceneNumber(it))
    }
    val label = listOfNotNull(
        sceneLabel,
        sceneLocation?.takeIf { it.isNotBlank() },
    ).joinToString(" · ")
    if (label.isBlank()) return
    Row(
        modifier = Modifier
            .height(52.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surfaceVariant)
            .border(1.dp, colors.outline, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.LocationOn,
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            color = colors.onSurfaceVariant,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 120.dp),
        )
    }
}

@Composable
private fun FieldLabel(title: String, latin: String? = null) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (latin != null) {
            Spacer(Modifier.weight(1f))
            ShotEyebrow(text = latin)
        }
    }
}

@Composable
private fun SectionDivider() {
    Spacer(Modifier.height(ShotBoxDimens.Space16))
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
    )
    Spacer(Modifier.height(ShotBoxDimens.Space16))
}

@Composable
private fun shotTextFieldColors(): TextFieldColors {
    val colors = MaterialTheme.colorScheme
    return OutlinedTextFieldDefaults.colors(
        focusedTextColor = colors.onSurface,
        unfocusedTextColor = colors.onSurface,
        errorTextColor = colors.onSurface,
        focusedContainerColor = colors.background,
        unfocusedContainerColor = colors.background,
        errorContainerColor = colors.background,
        cursorColor = colors.primary,
        errorCursorColor = colors.error,
        focusedBorderColor = colors.primary,
        unfocusedBorderColor = colors.outline,
        errorBorderColor = colors.error,
        focusedPlaceholderColor = colors.onSurfaceVariant.copy(alpha = 0.5f),
        unfocusedPlaceholderColor = colors.onSurfaceVariant.copy(alpha = 0.5f),
        focusedSupportingTextColor = colors.onSurfaceVariant,
        unfocusedSupportingTextColor = colors.onSurfaceVariant,
        focusedSuffixColor = colors.onSurfaceVariant,
        unfocusedSuffixColor = colors.onSurfaceVariant,
    )
}

@Composable
private fun ShotEditBottomBar(
    busy: Boolean,
    onDelete: () -> Unit,
    onSave: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.background) {
        Column(Modifier.fillMaxWidth()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(colors.outline.copy(alpha = 0.7f)),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = ShotBoxDimens.Space16, vertical = ShotBoxDimens.Space12),
                horizontalArrangement = Arrangement.spacedBy(ShotBoxDimens.Space12),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = onDelete,
                    enabled = !busy,
                    modifier = Modifier
                        .weight(0.9f)
                        .height(56.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.error.copy(alpha = 0.75f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.error),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.ui_shots_action_delete),
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                    )
                }
                Button(
                    onClick = onSave,
                    enabled = !busy,
                    modifier = Modifier
                        .weight(1.6f)
                        .height(56.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                        disabledContainerColor = colors.primary.copy(alpha = 0.5f),
                        disabledContentColor = colors.onPrimary.copy(alpha = 0.7f),
                    ),
                ) {
                    if (busy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = colors.onPrimary,
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.ui_shots_saving),
                            style = MaterialTheme.typography.titleSmall,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.ui_shots_action_save),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Snapshot of what the hand-drawing dialog needs. Keeping the shot and project
 * ratio at open time prevents DB refreshes during saving from changing the
 * dialog's canvas mid-session.
 */
private data class DrawingTarget(
    val shot: Shot,
    val aspectRatio: AspectRatio,
)
