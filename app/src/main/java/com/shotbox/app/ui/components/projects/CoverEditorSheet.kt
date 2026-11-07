package com.shotbox.app.ui.components.projects

import android.content.ActivityNotFoundException
import android.net.Uri
import android.util.Log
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shotbox.app.R
import com.shotbox.app.ShotBoxApplication
import com.shotbox.app.data.image.ImageImportResult
import com.shotbox.app.data.local.entity.Project
import com.shotbox.app.ui.theme.ShotBoxDimens
import com.shotbox.app.ui.theme.ShotBoxError
import com.shotbox.app.ui.theme.ShotBoxOutline
import com.shotbox.app.ui.theme.ShotBoxPrimary
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val TAG = "CoverEditorSheet"

/** #RRGGBB rendering used by the custom colour field. */
internal fun formatCoverHex(color: Int): String =
    String.format(Locale.US, "#%06X", color and 0xFFFFFF)

/**
 * Lenient #RRGGBB parser: the leading # is optional, whitespace is ignored and
 * any non-hex input is rejected instead of guessed at.
 */
internal fun parseCoverHex(input: String): Int? {
    val normalized = input.trim()
        .removePrefix("#")
        .removePrefix("＃")
        .replace(" ", "")
    if (normalized.length != 6) return null
    if (normalized.any { it !in '0'..'9' && it !in 'a'..'f' && it !in 'A'..'F' }) return null
    return (0xFF000000L or normalized.toLong(16)).toInt()
}

/** Keeps the field readable while typing: always a single leading '#'. */
private fun sanitizeCoverHexInput(raw: String): String {
    val trimmed = raw.trim().replace("＃", "#").replace(" ", "")
    val withHash = when {
        trimmed.isEmpty() -> ""
        trimmed.startsWith("#") -> trimmed
        else -> "#$trimmed"
    }
    return withHash.take(7).uppercase(Locale.US)
}

/**
 * Full-width cover editor shared by the project list and the project detail
 * screen. The cover frame is always 16:9 regardless of [Project.aspectRatio].
 *
 * Saving goes through [com.shotbox.app.data.repository.StoryboardRepository.updateProjectCover]
 * and only touches the cover columns; dismissing never writes to the database.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoverEditorSheet(
    project: Project,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val application = LocalContext.current.applicationContext
    val repository = remember(application) {
        (application as? ShotBoxApplication)?.repository
    }

    val defaultColor = project.coverColor
    var coverColor by rememberSaveable(project.id) { mutableStateOf(project.coverColor) }
    var coverImageUri by remember(project.id) { mutableStateOf(project.coverImageUri) }
    var hexInput by rememberSaveable(project.id) { mutableStateOf(formatCoverHex(project.coverColor)) }
    var hexTouched by rememberSaveable(project.id) { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }
    var importErrorRes by remember { mutableStateOf<Int?>(null) }
    var saving by remember { mutableStateOf(false) }
    var saveErrorRes by remember { mutableStateOf<Int?>(null) }

    val parsedHex = parseCoverHex(hexInput)
    val hexInvalid = hexTouched && hexInput.isNotBlank() && parsedHex == null
    // The preview follows the custom field live; the last valid colour otherwise.
    val previewColor = parsedHex ?: coverColor
    val projectName = project.name.ifBlank {
        stringResource(R.string.ui_projects_cover_untitled)
    }
    val coverPreviewDescription = stringResource(
        R.string.ui_projects_cover_preview_description,
        projectName,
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
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Throwable) {
                    Log.e(TAG, "Cover image import failed", error)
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

    // Fallback for devices/ROMs without a working Photo Picker.
    val pickFromFiles = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri -> handlePickedImage(uri) }

    fun openFilePicker() {
        try {
            pickFromFiles.launch("image/*")
        } catch (notFound: ActivityNotFoundException) {
            Log.e(TAG, "No document picker available", notFound)
            importErrorRes = R.string.ui_projects_cover_picker_unavailable
        } catch (error: Exception) {
            Log.e(TAG, "Unable to launch document picker", error)
            importErrorRes = R.string.ui_projects_cover_picker_unavailable
        }
    }

    fun openPicker() {
        if (importing || saving) return
        try {
            pickVisualMedia.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
        } catch (notFound: ActivityNotFoundException) {
            Log.w(TAG, "Photo Picker unavailable, using document picker", notFound)
            openFilePicker()
        } catch (error: Exception) {
            Log.w(TAG, "Unable to launch Photo Picker, using document picker", error)
            openFilePicker()
        }
    }

    fun save() {
        if (saving) return
        hexTouched = true
        val parsed = parseCoverHex(hexInput)
        if (hexInput.isNotBlank() && parsed == null) return
        if (importing) {
            saveErrorRes = R.string.ui_projects_cover_importing
            return
        }
        val repo = repository ?: run {
            saveErrorRes = R.string.ui_projects_snack_cover_failed
            return
        }
        saveErrorRes = null
        saving = true
        scope.launch {
            try {
                repo.updateProjectCover(
                    projectId = project.id,
                    coverColor = parsed ?: coverColor,
                    coverImageUri = coverImageUri?.takeIf { it.isNotBlank() },
                )
                onSaved()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                Log.e(TAG, "Saving project cover failed", error)
                saving = false
                saveErrorRes = R.string.ui_projects_snack_cover_failed
            }
        }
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
                .imePadding()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.ui_projects_cover_editor_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.ui_projects_cover_editor_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.ui_projects_action_cancel),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(ShotBoxDimens.Space12))

            // Pinned 16:9 preview: the same layer the card and hero use.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, ShotBoxOutline, RoundedCornerShape(12.dp))
                    .semantics {
                        contentDescription = coverPreviewDescription
                    },
            ) {
                ProjectCoverLayer(
                    coverColor = previewColor,
                    coverImageUri = coverImageUri,
                    seed = project.id,
                    modifier = Modifier.fillMaxSize(),
                    imageContentDescription = coverPreviewDescription,
                )
                Text(
                    text = projectName,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
                    style = MaterialTheme.typography.labelLarge.copy(
                        letterSpacing = 0.4.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = Color.White.copy(alpha = 0.92f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(top = ShotBoxDimens.Space16, bottom = ShotBoxDimens.Space24),
            ) {
                Text(
                    text = stringResource(R.string.ui_projects_field_cover),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(ShotBoxDimens.Space8))
                Row(horizontalArrangement = Arrangement.spacedBy(ShotBoxDimens.Space8)) {
                    ProjectCoverPalette.forEach { swatch ->
                        val isSelected = previewColor == swatch.color
                        val colorLabel = stringResource(swatch.labelRes)
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .semantics {
                                    selected = isSelected
                                    contentDescription = colorLabel
                                }
                                .clickable {
                                    coverColor = swatch.color
                                    hexInput = formatCoverHex(swatch.color)
                                    hexTouched = false
                                },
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
                                            ShotBoxPrimary
                                        } else {
                                            Color.White.copy(alpha = 0.18f)
                                        },
                                        shape = CircleShape,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = Color(0xFF0B0C0F),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(ShotBoxDimens.Space16))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(Color(previewColor))
                            .border(1.dp, ShotBoxOutline, CircleShape),
                    )
                    Spacer(Modifier.width(ShotBoxDimens.Space8))
                    Text(
                        text = stringResource(R.string.ui_projects_cover_custom_color),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(ShotBoxDimens.Space8))
                OutlinedTextField(
                    value = hexInput,
                    onValueChange = { raw ->
                        val sanitized = sanitizeCoverHexInput(raw)
                        hexInput = sanitized
                        hexTouched = true
                        parseCoverHex(sanitized)?.let { coverColor = it }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.bodyMedium,
                    singleLine = true,
                    isError = hexInvalid,
                    shape = RoundedCornerShape(10.dp),
                    placeholder = { Text(stringResource(R.string.ui_projects_cover_hex_hint)) },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Ascii,
                        capitalization = KeyboardCapitalization.Characters,
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        cursorColor = ShotBoxPrimary,
                        focusedBorderColor = ShotBoxPrimary,
                        unfocusedBorderColor = ShotBoxOutline,
                        errorBorderColor = ShotBoxError,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        errorContainerColor = Color.Transparent,
                        focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant
                            .copy(alpha = 0.6f),
                        unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant
                            .copy(alpha = 0.6f),
                    ),
                )
                if (hexInvalid) {
                    Spacer(Modifier.height(ShotBoxDimens.Space4))
                    Text(
                        text = stringResource(R.string.ui_projects_cover_hex_invalid),
                        style = MaterialTheme.typography.bodySmall,
                        color = ShotBoxError,
                    )
                }

                Spacer(Modifier.height(ShotBoxDimens.Space24))
                Text(
                    text = stringResource(R.string.ui_projects_cover_section_image),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(ShotBoxDimens.Space8))
                Row(horizontalArrangement = Arrangement.spacedBy(ShotBoxDimens.Space8)) {
                    OutlinedButton(
                        onClick = { openPicker() },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        enabled = !importing && !saving,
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
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            enabled = !importing && !saving,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, ShotBoxOutline),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.ui_projects_cover_remove_image),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(ShotBoxDimens.Space8))
                Text(
                    text = stringResource(R.string.ui_projects_cover_image_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (importing) {
                    Spacer(Modifier.height(ShotBoxDimens.Space8))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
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
                    Spacer(Modifier.height(ShotBoxDimens.Space8))
                    Text(
                        text = stringResource(errorRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = ShotBoxError,
                    )
                }

                Spacer(Modifier.height(ShotBoxDimens.Space8))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Spacer(Modifier.weight(1f))
                    TextButton(
                        onClick = {
                            coverColor = defaultColor
                            hexInput = formatCoverHex(defaultColor)
                            hexTouched = false
                            coverImageUri = null
                            importErrorRes = null
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                        enabled = !importing && !saving,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    ) {
                        Text(stringResource(R.string.ui_projects_cover_restore_default))
                    }
                }

                saveErrorRes?.let { errorRes ->
                    Text(
                        text = stringResource(errorRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = ShotBoxError,
                    )
                    Spacer(Modifier.height(ShotBoxDimens.Space8))
                }

                Button(
                    onClick = { save() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    enabled = !saving && !importing,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ShotBoxPrimary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    if (saving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(Modifier.width(ShotBoxDimens.Space8))
                        Text(
                            text = stringResource(R.string.ui_projects_cover_saving),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.ui_projects_action_save),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}
