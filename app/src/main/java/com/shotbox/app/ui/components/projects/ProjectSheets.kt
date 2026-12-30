package com.shotbox.app.ui.components.projects

import android.content.ActivityNotFoundException
import android.net.Uri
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shotbox.app.R
import com.shotbox.app.ShotBoxApplication
import com.shotbox.app.data.image.ImageImportResult
import com.shotbox.app.data.local.entity.Scene
import com.shotbox.app.domain.model.AspectRatio
import com.shotbox.app.ui.theme.ShotBoxDimens
import com.shotbox.app.ui.theme.ShotBoxError
import com.shotbox.app.ui.theme.ShotBoxOutline
import com.shotbox.app.ui.theme.ShotBoxPrimary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
private fun shotBoxTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
    cursorColor = ShotBoxPrimary,
    focusedBorderColor = ShotBoxPrimary,
    unfocusedBorderColor = ShotBoxOutline,
    errorBorderColor = ShotBoxError,
    focusedLabelColor = ShotBoxPrimary,
    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    focusedContainerColor = Color.Transparent,
    unfocusedContainerColor = Color.Transparent,
    errorContainerColor = Color.Transparent,
    focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
    unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
    focusedSupportingTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unfocusedSupportingTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
private fun ShotBoxTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    isError: Boolean = false,
    focusRequester: FocusRequester? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    val placeholderContent: (@Composable () -> Unit)? = if (placeholder != null) {
        { Text(placeholder) }
    } else {
        null
    }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = if (focusRequester != null) {
            modifier.focusRequester(focusRequester)
        } else {
            modifier
        },
        textStyle = MaterialTheme.typography.bodyMedium,
        label = { Text(label) },
        placeholder = placeholderContent,
        singleLine = singleLine,
        minLines = minLines,
        isError = isError,
        shape = RoundedCornerShape(10.dp),
        colors = shotBoxTextFieldColors(),
        keyboardOptions = keyboardOptions,
    )
}

@Composable
fun ProjectNameDialog(
    title: String,
    initialName: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    var showError by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(120)
        runCatching { focusRequester.requestFocus() }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Column {
                ShotBoxTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (it.isNotBlank()) showError = false
                    },
                    label = stringResource(R.string.ui_projects_field_name),
                    placeholder = stringResource(R.string.ui_projects_field_name_hint),
                    modifier = Modifier.fillMaxWidth(),
                    isError = showError,
                    focusRequester = focusRequester,
                )
                if (showError) {
                    Spacer(Modifier.height(ShotBoxDimens.Space4))
                    Text(
                        text = stringResource(R.string.ui_projects_name_required),
                        style = MaterialTheme.typography.bodySmall,
                        color = ShotBoxError,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isBlank()) {
                        showError = true
                    } else {
                        onConfirm(name.trim())
                    }
                },
                colors = ButtonDefaults.textButtonColors(contentColor = ShotBoxPrimary),
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            ) {
                Text(stringResource(R.string.ui_projects_action_cancel))
            }
        },
    )
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = ShotBoxError),
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            ) {
                Text(stringResource(R.string.ui_projects_action_cancel))
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewProjectSheet(
    onDismiss: () -> Unit,
    onCreate: (name: String, aspectRatio: AspectRatio, coverColor: Int, coverImageUri: String?) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val repository = remember(context) {
        (context.applicationContext as? ShotBoxApplication)?.repository
    }
    var name by rememberSaveable { mutableStateOf("") }
    var ratioName by rememberSaveable { mutableStateOf(AspectRatio.R16_9.name) }
    var coverColor by rememberSaveable { mutableStateOf(ProjectCoverPalette[3].color) }
    var coverImageUri by remember { mutableStateOf<String?>(null) }
    var importing by remember { mutableStateOf(false) }
    var importErrorRes by remember { mutableStateOf<Int?>(null) }
    var showError by rememberSaveable { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val ratio = AspectRatio.fromStorage(ratioName)
    val previewName = name.trim().ifBlank {
        stringResource(R.string.ui_projects_cover_untitled)
    }
    val coverPreviewDescription = stringResource(
        R.string.ui_projects_cover_preview_description,
        previewName,
    )

    fun handlePickedImage(uri: Uri?) {
        if (uri == null || importing) return
        val repo = repository ?: run {
            importErrorRes = R.string.ui_projects_cover_import_failed
            return
        }
        importErrorRes = null
        importing = true
        scope.launch {
            try {
                val result = try {
                    repo.importImage(uri)
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (error: Throwable) {
                    android.util.Log.e("NewProjectSheet", "Cover image import failed", error)
                    ImageImportResult.Unknown
                }
                when (result) {
                    is ImageImportResult.Success -> coverImageUri = result.uri
                    ImageImportResult.PermissionDenied ->
                        importErrorRes = R.string.ui_projects_cover_import_permission
                    ImageImportResult.UnsupportedFormat ->
                        importErrorRes = R.string.ui_projects_cover_import_unsupported
                    ImageImportResult.TooLarge ->
                        importErrorRes = R.string.ui_projects_cover_import_too_large
                    ImageImportResult.StorageFailure ->
                        importErrorRes = R.string.ui_projects_cover_import_storage
                    ImageImportResult.EmptyInput ->
                        importErrorRes = R.string.ui_projects_cover_import_empty
                    ImageImportResult.Timeout ->
                        importErrorRes = R.string.ui_projects_cover_import_timeout
                    ImageImportResult.Unknown ->
                        importErrorRes = R.string.ui_projects_cover_import_failed
                }
            } finally {
                importing = false
            }
        }
    }

    val pickVisualMedia = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri -> handlePickedImage(uri) }
    val pickFromFiles = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri -> handlePickedImage(uri) }

    fun openPicker() {
        if (importing) return
        try {
            pickVisualMedia.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
        } catch (notFound: ActivityNotFoundException) {
            runCatching { pickFromFiles.launch("image/*") }.onFailure {
                importErrorRes = R.string.ui_projects_cover_picker_unavailable
            }
        } catch (error: Exception) {
            runCatching { pickFromFiles.launch("image/*") }.onFailure {
                importErrorRes = R.string.ui_projects_cover_picker_unavailable
            }
        }
    }

    LaunchedEffect(Unit) {
        delay(260)
        runCatching { focusRequester.requestFocus() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = ShotBoxDimens.Space24),
        ) {
            Text(
                text = stringResource(R.string.ui_projects_new_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(ShotBoxDimens.Space16))
            ShotBoxTextField(
                value = name,
                onValueChange = {
                    name = it
                    if (it.isNotBlank()) showError = false
                },
                label = stringResource(R.string.ui_projects_field_name),
                placeholder = stringResource(R.string.ui_projects_field_name_hint),
                modifier = Modifier.fillMaxWidth(),
                isError = showError,
                focusRequester = focusRequester,
            )
            if (showError) {
                Spacer(Modifier.height(ShotBoxDimens.Space4))
                Text(
                    text = stringResource(R.string.ui_projects_name_required),
                    style = MaterialTheme.typography.bodySmall,
                    color = ShotBoxError,
                )
            }

            Spacer(Modifier.height(ShotBoxDimens.Space24))
            Text(
                text = stringResource(R.string.ui_projects_new_cover_preview),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(ShotBoxDimens.Space8))
            // Fixed 16:9 frame: the ratio chips below never resize this preview.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, ShotBoxOutline, RoundedCornerShape(12.dp))
                    .semantics { contentDescription = coverPreviewDescription },
            ) {
                ProjectCoverLayer(
                    coverColor = coverColor,
                    coverImageUri = coverImageUri,
                    seed = 0L,
                    modifier = Modifier.fillMaxSize(),
                )
                CoverTitleChip(
                    text = previewName,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                )
            }

            Spacer(Modifier.height(ShotBoxDimens.Space12))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ShotBoxDimens.Space8),
            ) {
                OutlinedButton(
                    onClick = { openPicker() },
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                    enabled = !importing,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ShotBoxOutline),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Text(
                        text = stringResource(
                            if (coverImageUri.isNullOrBlank()) {
                                R.string.ui_projects_cover_pick_image
                            } else {
                                R.string.ui_projects_cover_change_image
                            },
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                    )
                }
                if (!coverImageUri.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = {
                            coverImageUri = null
                            importErrorRes = null
                        },
                        modifier = Modifier.height(44.dp),
                        enabled = !importing,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ShotBoxOutline),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.ui_projects_cover_remove_image),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                        )
                    }
                }
            }
            if (importing) {
                Spacer(Modifier.height(ShotBoxDimens.Space8))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = ShotBoxPrimary,
                    )
                    Spacer(Modifier.width(ShotBoxDimens.Space8))
                    Text(
                        text = stringResource(R.string.ui_projects_cover_importing),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            importErrorRes?.let { errorRes ->
                Spacer(Modifier.height(ShotBoxDimens.Space4))
                Text(
                    text = stringResource(errorRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = ShotBoxError,
                )
            }

            Spacer(Modifier.height(ShotBoxDimens.Space24))
            Text(
                text = stringResource(R.string.ui_projects_field_cover),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(ShotBoxDimens.Space8))
            Row(horizontalArrangement = Arrangement.spacedBy(ShotBoxDimens.Space8)) {
                ProjectCoverPalette.forEach { swatch ->
                    val isSelected = coverColor == swatch.color
                    val colorLabel = stringResource(swatch.labelRes)
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .semantics {
                                selected = isSelected
                                contentDescription = colorLabel
                            }
                            .clickable { coverColor = swatch.color },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(swatch.color))
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        Color(0xFF161513).copy(alpha = 0.12f)
                                    },
                                    shape = CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(ShotBoxDimens.Space24))
            Text(
                text = stringResource(R.string.ui_projects_field_ratio),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(ShotBoxDimens.Space8))
            Row(horizontalArrangement = Arrangement.spacedBy(ShotBoxDimens.Space8)) {
                AspectRatio.entries.forEach { option ->
                    SelectableChip(
                        text = stringResource(option.labelRes),
                        selected = option == ratio,
                        onClick = { ratioName = option.name },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Spacer(Modifier.height(ShotBoxDimens.Space24))
            Button(
                onClick = {
                    if (name.isBlank()) {
                        showError = true
                    } else if (!importing) {
                        scope.launch { sheetState.hide() }
                        onCreate(name.trim(), ratio, coverColor, coverImageUri)
                    }
                },
                enabled = !importing,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ShotBoxPrimary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Text(
                    text = stringResource(R.string.ui_projects_action_create),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SceneEditSheet(
    scene: Scene?,
    suggestedNumber: String,
    onDismiss: () -> Unit,
    onSave: (
        number: String,
        title: String,
        location: String,
        timeOfDay: String,
        notes: String,
    ) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var number by rememberSaveable(scene?.id) {
        mutableStateOf(scene?.number ?: suggestedNumber)
    }
    var title by rememberSaveable(scene?.id) { mutableStateOf(scene?.title.orEmpty()) }
    var location by rememberSaveable(scene?.id) { mutableStateOf(scene?.location.orEmpty()) }
    var timeOfDay by rememberSaveable(scene?.id) {
        mutableStateOf(scene?.timeOfDay ?: SceneTimeOptions.first().value)
    }
    var notes by rememberSaveable(scene?.id) { mutableStateOf(scene?.notes.orEmpty()) }
    var showError by rememberSaveable(scene?.id) { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = ShotBoxDimens.Space24),
        ) {
            Text(
                text = stringResource(
                    if (scene == null) {
                        R.string.ui_projects_scene_new_title
                    } else {
                        R.string.ui_projects_scene_edit_title
                    },
                ),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(ShotBoxDimens.Space16))
            Row(horizontalArrangement = Arrangement.spacedBy(ShotBoxDimens.Space12)) {
                ShotBoxTextField(
                    value = number,
                    onValueChange = {
                        number = it
                        if (it.isNotBlank() && title.isNotBlank()) showError = false
                    },
                    label = stringResource(R.string.ui_projects_scene_field_number),
                    modifier = Modifier.width(104.dp),
                    isError = showError && number.isBlank(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                ShotBoxTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        if (it.isNotBlank() && number.isNotBlank()) showError = false
                    },
                    label = stringResource(R.string.ui_projects_scene_field_title),
                    placeholder = stringResource(R.string.ui_projects_scene_title_hint),
                    modifier = Modifier.weight(1f),
                    isError = showError && title.isBlank(),
                )
            }
            Spacer(Modifier.height(ShotBoxDimens.Space12))
            ShotBoxTextField(
                value = location,
                onValueChange = { location = it },
                label = stringResource(R.string.ui_projects_scene_field_location),
                placeholder = stringResource(R.string.ui_projects_scene_location_hint),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(ShotBoxDimens.Space16))
            Text(
                text = stringResource(R.string.ui_projects_scene_field_time),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(ShotBoxDimens.Space8))
            Row(horizontalArrangement = Arrangement.spacedBy(ShotBoxDimens.Space8)) {
                SceneTimeOptions.forEach { option ->
                    SelectableChip(
                        text = stringResource(option.labelRes),
                        selected = timeOfDay == option.value,
                        onClick = { timeOfDay = option.value },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(ShotBoxDimens.Space16))
            ShotBoxTextField(
                value = notes,
                onValueChange = { notes = it },
                label = stringResource(R.string.ui_projects_scene_field_notes),
                placeholder = stringResource(R.string.ui_projects_scene_notes_hint),
                modifier = Modifier.fillMaxWidth(),
                singleLine = false,
                minLines = 3,
            )
            if (showError) {
                Spacer(Modifier.height(ShotBoxDimens.Space8))
                Text(
                    text = stringResource(R.string.ui_projects_scene_required),
                    style = MaterialTheme.typography.bodySmall,
                    color = ShotBoxError,
                )
            }
            Spacer(Modifier.height(ShotBoxDimens.Space24))
            Button(
                onClick = {
                    if (number.isBlank() || title.isBlank()) {
                        showError = true
                    } else {
                        scope.launch { sheetState.hide() }
                        onSave(
                            number.trim(),
                            title.trim(),
                            location.trim(),
                            timeOfDay,
                            notes.trim(),
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ShotBoxPrimary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Text(
                    text = stringResource(R.string.ui_projects_action_save),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}
