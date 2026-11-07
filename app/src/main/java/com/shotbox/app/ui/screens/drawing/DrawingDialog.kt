package com.shotbox.app.ui.screens.drawing

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.shotbox.app.R
import com.shotbox.app.ShotBoxApplication
import com.shotbox.app.data.image.ImageStore
import com.shotbox.app.data.local.entity.Shot
import com.shotbox.app.domain.model.AspectRatio
import com.shotbox.app.ui.components.drawing.DrawingCanvas
import com.shotbox.app.ui.components.drawing.DrawingPalette
import com.shotbox.app.ui.components.drawing.DrawingRedoIcon
import com.shotbox.app.ui.components.drawing.DrawingSessionState
import com.shotbox.app.ui.components.drawing.DrawingUndoIcon
import com.shotbox.app.ui.components.drawing.EraserGlyph
import com.shotbox.app.ui.components.drawing.renderDrawing
import com.shotbox.app.ui.components.shots.ShotSnackbarHost
import com.shotbox.app.ui.components.shots.frameRatio
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "DrawingDialog"

/**
 * Full-screen hand-drawn storyboard editor.
 *
 * Draws over the shot's current reference image (letterboxed) or over warm
 * storyboard paper when the shot has no image. Saving composites the reference
 * and the ink layer into a 1280px JPEG, persists it through [ImageStore] and
 * writes the new URI back to [Shot] via the app repository.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun DrawingDialog(
    shot: Shot,
    aspectRatio: AspectRatio = AspectRatio.R16_9,
    onDismiss: () -> Unit,
    onSaved: (String) -> Unit,
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val application = appContext as? ShotBoxApplication
    val imageStore = remember(appContext) { ImageStore(appContext) }
    val session = remember(shot.id) { DrawingSessionState() }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var brushColor by remember { mutableStateOf(DrawingPalette.Amber) }
    var brushWidth by remember { mutableStateOf(DrawingPalette.MEDIUM_DP.dp) }
    var eraser by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }

    // The dialog is launched with the persisted shot; keep the reference URI
    // captured so a DB refresh after saving cannot reload the composite.
    val referenceUri = remember(shot.id) { shot.imageUri }
    var baseBitmap by remember(shot.id) { mutableStateOf<Bitmap?>(null) }
    var baseLoading by remember(shot.id) {
        mutableStateOf(!referenceUri.isNullOrBlank())
    }

    LaunchedEffect(referenceUri) {
        if (referenceUri.isNullOrBlank()) {
            baseBitmap = null
            baseLoading = false
            return@LaunchedEffect
        }
        baseLoading = true
        baseBitmap = loadReferenceBitmap(context, referenceUri)
        baseLoading = false
    }
    val baseImage: ImageBitmap? = remember(baseBitmap) { baseBitmap?.asImageBitmap() }

    fun requestClose() {
        if (saving) return
        if (session.hasInk) {
            showDiscardConfirm = true
        } else {
            onDismiss()
        }
    }

    fun saveDrawing() {
        if (saving) return
        val snapshot = session.strokes.toList()
        if (snapshot.isEmpty()) return

        val repository = application?.repository
        if (repository == null) {
            scope.launch {
                snackbarHostState.showSnackbar(
                    context.getString(R.string.ui_drawing_save_failed),
                )
            }
            return
        }

        saving = true
        scope.launch {
            var composite: Bitmap? = null
            try {
                val drawing = withContext(Dispatchers.Default) {
                    renderDrawing(
                        base = baseBitmap,
                        aspectRatio = aspectRatio.frameRatio,
                        strokes = snapshot,
                    )
                }
                composite = drawing
                val uri = imageStore.saveBitmap(drawing)
                    ?: error("ImageStore.saveBitmap returned null")
                repository.saveShot(shot.copy(imageUri = uri))
                saving = false
                // Hand the persisted URI back synchronously: the edit screen
                // must not race an async DB re-read before the next save, or a
                // quick 保存 would overwrite the drawing with the old image.
                onSaved(uri)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                Log.e(TAG, "Unable to save hand-drawn storyboard", error)
                saving = false
                snackbarHostState.showSnackbar(
                    context.getString(R.string.ui_drawing_save_failed),
                )
            } finally {
                composite?.recycle()
            }
        }
    }

    Dialog(
        onDismissRequest = { requestClose() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnClickOutside = false,
        ),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Scaffold(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding(),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    DrawingTopBar(
                        subtitle = stringResource(
                            R.string.ui_drawing_subtitle,
                            stringResource(aspectRatio.labelRes),
                        ),
                        canUndo = session.canUndo,
                        canRedo = session.canRedo,
                        canClear = session.strokes.isNotEmpty(),
                        canSave = session.strokes.isNotEmpty(),
                        saving = saving,
                        onClose = { requestClose() },
                        onUndo = { session.undo() },
                        onRedo = { session.redo() },
                        onClear = { showClearConfirm = true },
                        onSave = { saveDrawing() },
                    )
                },
                bottomBar = {
                    DrawingToolbar(
                        selectedColor = brushColor,
                        brushWidth = brushWidth,
                        eraser = eraser,
                        enabled = !saving,
                        onColor = { color ->
                            brushColor = color
                            eraser = false
                        },
                        onWidth = { width -> brushWidth = width },
                        onEraser = { eraser = !eraser },
                    )
                },
                snackbarHost = { ShotSnackbarHost(hostState = snackbarHostState) },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    DrawingStage(
                        image = baseImage,
                        aspectRatio = aspectRatio,
                        session = session,
                        brushColor = brushColor,
                        brushWidth = brushWidth,
                        eraser = eraser,
                        enabled = !saving && !baseLoading,
                        referenceLoading = baseLoading,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (saving) {
                        SavingOverlay(Modifier.fillMaxSize())
                    }
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text(stringResource(R.string.ui_drawing_clear_title)) },
            text = { Text(stringResource(R.string.ui_drawing_clear_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        session.clear()
                    },
                ) {
                    Text(
                        text = stringResource(R.string.ui_drawing_clear_confirm),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text(
                        text = stringResource(R.string.ui_drawing_cancel),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
        )
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text(stringResource(R.string.ui_drawing_discard_title)) },
            text = { Text(stringResource(R.string.ui_drawing_discard_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardConfirm = false
                        onDismiss()
                    },
                ) {
                    Text(
                        text = stringResource(R.string.ui_drawing_discard_confirm),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirm = false }) {
                    Text(
                        text = stringResource(R.string.ui_drawing_discard_cancel),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
        )
    }
}

@Composable
private fun DrawingTopBar(
    subtitle: String,
    canUndo: Boolean,
    canRedo: Boolean,
    canClear: Boolean,
    canSave: Boolean,
    saving: Boolean,
    onClose: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onClear: () -> Unit,
    onSave: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 12.dp, top = 6.dp)
                .height(56.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onClose,
                enabled = !saving,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.ui_drawing_close),
                    tint = if (saving) {
                        colors.onSurface.copy(alpha = 0.35f)
                    } else {
                        colors.onSurface
                    },
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp),
            ) {
                Text(
                    text = stringResource(R.string.ui_drawing_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    color = colors.onSurfaceVariant.copy(alpha = 0.85f),
                    fontSize = 9.sp,
                    letterSpacing = 1.2.sp,
                    maxLines = 1,
                )
            }
            Button(
                onClick = onSave,
                enabled = canSave && !saving,
                modifier = Modifier.height(44.dp),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                    disabledContainerColor = colors.primary.copy(alpha = 0.35f),
                    disabledContentColor = colors.onPrimary.copy(alpha = 0.55f),
                ),
            ) {
                if (saving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(15.dp),
                        color = colors.onPrimary,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    text = stringResource(
                        if (saving) R.string.ui_drawing_saving else R.string.ui_drawing_save,
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TopBarAction(
                icon = DrawingUndoIcon,
                contentDescription = stringResource(R.string.ui_drawing_undo),
                enabled = canUndo && !saving,
                onClick = onUndo,
            )
            TopBarAction(
                icon = DrawingRedoIcon,
                contentDescription = stringResource(R.string.ui_drawing_redo),
                enabled = canRedo && !saving,
                onClick = onRedo,
            )
            TopBarAction(
                icon = Icons.Filled.Delete,
                contentDescription = stringResource(R.string.ui_drawing_clear),
                enabled = canClear && !saving,
                onClick = onClear,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = stringResource(R.string.ui_drawing_hint),
                color = colors.onSurfaceVariant.copy(alpha = 0.7f),
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 4.dp),
            )
        }
    }
}

@Composable
private fun TopBarAction(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(48.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) {
                colors.onSurface
            } else {
                colors.onSurface.copy(alpha = 0.25f)
            },
            modifier = Modifier.size(21.dp),
        )
    }
}

@Composable
private fun DrawingToolbar(
    selectedColor: Color,
    brushWidth: Dp,
    eraser: Boolean,
    enabled: Boolean,
    onColor: (Color) -> Unit,
    onWidth: (Dp) -> Unit,
    onEraser: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.surface) {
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
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .height(48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.ui_drawing_color_label),
                    color = colors.onSurfaceVariant.copy(alpha = 0.75f),
                    fontSize = 10.sp,
                    modifier = Modifier.width(28.dp),
                )
                DrawingPalette.Colors.forEachIndexed { index, color ->
                    ColorSwatch(
                        color = color,
                        label = stringResource(colorLabelRes(index)),
                        selected = !eraser && selectedColor == color,
                        enabled = enabled,
                        onClick = { onColor(color) },
                    )
                }
                Spacer(Modifier.weight(1f))
                EraserToggle(
                    selected = eraser,
                    enabled = enabled,
                    onClick = onEraser,
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 6.dp)
                    .height(48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.ui_drawing_brush_label),
                    color = colors.onSurfaceVariant.copy(alpha = 0.75f),
                    fontSize = 10.sp,
                    modifier = Modifier.width(28.dp),
                )
                DrawingPalette.BrushSizes.forEachIndexed { index, sizeDp ->
                    BrushSizeOption(
                        sizeDp = sizeDp,
                        label = stringResource(brushLabelRes(index)),
                        selected = brushWidth.value == sizeDp,
                        enabled = enabled,
                        onClick = { onWidth(sizeDp.dp) },
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = stringResource(
                        if (eraser) R.string.ui_drawing_eraser else R.string.ui_drawing_pen_cd,
                    ),
                    color = colors.onSurfaceVariant.copy(alpha = 0.7f),
                    fontSize = 10.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ColorSwatch(
    color: Color,
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val ringColor = if (selected) colors.primary else Color.White.copy(alpha = 0.18f)
    val description = stringResource(R.string.ui_drawing_color_cd, label)
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .semantics {
                contentDescription = description
                this.selected = selected
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = ringColor,
                    shape = CircleShape,
                )
                .padding(3.dp)
                .clip(CircleShape)
                .background(color)
                .border(1.dp, Color.Black.copy(alpha = 0.25f), CircleShape),
        )
    }
}

@Composable
private fun EraserToggle(
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) DrawingPalette.AmberContainer else colors.surfaceVariant,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) {
                colors.primary.copy(alpha = 0.75f)
            } else {
                colors.outline
            },
        ),
        modifier = Modifier.height(40.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            EraserGlyph(
                tint = if (selected) DrawingPalette.AmberSoft else colors.onSurfaceVariant,
                modifier = Modifier.size(17.dp),
            )
            Text(
                text = stringResource(R.string.ui_drawing_eraser),
                color = if (selected) DrawingPalette.AmberSoft else colors.onSurface,
                fontSize = 12.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun BrushSizeOption(
    sizeDp: Float,
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val description = stringResource(R.string.ui_drawing_brush_cd, label)
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) DrawingPalette.AmberContainer else Color.Transparent,
        border = if (selected) {
            BorderStroke(1.dp, colors.primary.copy(alpha = 0.6f))
        } else {
            null
        },
        modifier = Modifier
            .width(58.dp)
            .height(44.dp)
            .semantics {
                contentDescription = description
                this.selected = selected
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size((sizeDp + 4f).dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) DrawingPalette.AmberSoft else colors.onSurfaceVariant,
                    ),
            )
            Text(
                text = label,
                color = if (selected) DrawingPalette.AmberSoft else colors.onSurfaceVariant,
                fontSize = 11.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun DrawingStage(
    image: ImageBitmap?,
    aspectRatio: AspectRatio,
    session: DrawingSessionState,
    brushColor: Color,
    brushWidth: Dp,
    eraser: Boolean,
    enabled: Boolean,
    referenceLoading: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val ratio = aspectRatio.frameRatio
    val canvasDescription = stringResource(R.string.ui_drawing_canvas_cd)
    BoxWithConstraints(
        modifier = modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        val maxCanvasHeight = (maxHeight - 32.dp).coerceAtLeast(96.dp)
        val availableWidth = maxWidth
        val contentWidth: Dp
        val contentHeight: Dp
        if (availableWidth / maxCanvasHeight >= ratio) {
            contentHeight = maxCanvasHeight
            contentWidth = maxCanvasHeight * ratio
        } else {
            contentWidth = availableWidth
            contentHeight = availableWidth / ratio
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(contentWidth, contentHeight)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black)
                    .border(1.dp, colors.outline, RoundedCornerShape(10.dp))
                    .semantics { contentDescription = canvasDescription },
            ) {
                DrawingCanvas(
                    base = image,
                    brushColor = brushColor,
                    brushWidth = brushWidth,
                    eraser = eraser,
                    enabled = enabled,
                    session = session,
                    modifier = Modifier.fillMaxSize(),
                )
                if (referenceLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.35f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            color = colors.primary,
                            strokeWidth = 2.dp,
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.ui_drawing_canvas_hint),
                color = colors.onSurfaceVariant.copy(alpha = 0.7f),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SavingOverlay(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier.background(Color.Black.copy(alpha = 0.5f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(
                modifier = Modifier.size(30.dp),
                color = colors.primary,
                strokeWidth = 2.dp,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.ui_drawing_saving),
                color = colors.onSurface,
                fontSize = 12.sp,
            )
        }
    }
}

private fun colorLabelRes(index: Int): Int = when (index) {
    0 -> R.string.ui_drawing_color_amber
    1 -> R.string.ui_drawing_color_white
    2 -> R.string.ui_drawing_color_red
    else -> R.string.ui_drawing_color_black
}

private fun brushLabelRes(index: Int): Int = when (index) {
    0 -> R.string.ui_drawing_brush_thin
    1 -> R.string.ui_drawing_brush_medium
    else -> R.string.ui_drawing_brush_thick
}

private suspend fun loadReferenceBitmap(context: Context, uri: String): Bitmap? {
    return try {
        val request = ImageRequest.Builder(context)
            .data(uri)
            .allowHardware(false)
            .memoryCachePolicy(CachePolicy.DISABLED)
            .size(1280, 1280)
            .build()
        val result = context.imageLoader.execute(request)
        withContext(Dispatchers.Default) { result.drawable?.toBitmap() }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Throwable) {
        Log.w(TAG, "Unable to decode reference image for hand drawing", error)
        null
    }
}
