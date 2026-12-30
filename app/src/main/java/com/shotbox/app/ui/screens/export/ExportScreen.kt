package com.shotbox.app.ui.screens.export

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shotbox.app.R
import com.shotbox.app.data.local.entity.Shot
import com.shotbox.app.data.local.relation.ProjectDetail
import com.shotbox.app.data.local.relation.shotCount
import com.shotbox.app.export.ExportFormats
import com.shotbox.app.export.ExportManager
import com.shotbox.app.export.ExportOptions
import com.shotbox.app.export.PdfStoryboardRenderer
import com.shotbox.app.domain.model.ShotOrder
import com.shotbox.app.ui.common.rememberShotBoxViewModelFactory
import com.shotbox.app.ui.components.EmptyState
import com.shotbox.app.ui.components.LoadingScreen
import com.shotbox.app.ui.components.projects.CoverTitleChip
import com.shotbox.app.ui.components.projects.OverlayBadge
import com.shotbox.app.ui.components.projects.ProjectCoverLayer
import com.shotbox.app.ui.components.projects.SelectableChip
import com.shotbox.app.ui.screens.projectdetail.ProjectDetailUiState
import com.shotbox.app.ui.screens.projectdetail.ProjectDetailViewModel
import com.shotbox.app.ui.theme.ShotBoxDimens
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Export sheet page: preview, content switches, format picker, generate & share.
 *
 * The route is wired by the app shell as `export/{projectId}`; the screen only
 * needs the id and a back callback.
 */
@Composable
fun ExportScreen(projectId: Long, onBack: () -> Unit) {
    val context = LocalContext.current
    val viewModel: ProjectDetailViewModel = viewModel(
        factory = rememberShotBoxViewModelFactory(projectId = projectId),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val manager = remember(context) { ExportManager(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var format by remember { mutableStateOf(ExportFormat.PDF) }
    var options by remember { mutableStateOf(ExportOptions()) }
    var pageIndex by remember { mutableIntStateOf(0) }
    var preview by remember { mutableStateOf<ImageBitmap?>(null) }
    var previewLoading by remember { mutableStateOf(false) }
    var isGenerating by remember { mutableStateOf(false) }
    var resultName by remember { mutableStateOf<String?>(null) }
    var resultMeta by remember { mutableStateOf<String?>(null) }

    val detail = (state as? ProjectDetailUiState.Success)?.detail
    val shotCount = detail?.shotCount ?: 0
    val pages = remember(detail, options.order) { detail?.let { manager.pageCount(it, options.order) } ?: 0 }
    val textPreview = remember(detail, options) {
        detail?.let { manager.exportPlainText(it, options) }.orEmpty()
    }

    val notify: (String) -> Unit = { message ->
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    LaunchedEffect(pages) {
        if (pageIndex > (pages - 1).coerceAtLeast(0)) pageIndex = 0
    }

    LaunchedEffect(format) {
        resultName = null
        resultMeta = null
    }

    LaunchedEffect(detail, options, format, pageIndex) {
        if (detail == null || format != ExportFormat.PDF) {
            previewLoading = false
            return@LaunchedEffect
        }
        previewLoading = true
        val bitmap = manager.renderPagePreview(detail, options, pageIndex)
        if (bitmap != null) {
            preview = bitmap.asImageBitmap()
        }
        previewLoading = false
    }

    val generate: () -> Unit = {
        val currentDetail = detail
        if (!isGenerating && currentDetail != null && shotCount > 0) {
            scope.launch {
                isGenerating = true
                resultName = null
                resultMeta = null
                val startedAt = System.nanoTime()
                try {
                    when (format) {
                        ExportFormat.PDF -> {
                            val file = manager.exportPdf(currentDetail, options)
                            val elapsed = (System.nanoTime() - startedAt) / 1_000_000
                            val pageTotal = manager.pageCount(currentDetail, options.order)
                            resultName = file.name
                            resultMeta = context.getString(
                                R.string.export_meta_pdf,
                                pageTotal,
                                ExportFormats.fileSize(file.length()),
                                ExportFormats.elapsedLabel(elapsed),
                            )
                            notify(context.getString(R.string.export_success_pdf, pageTotal))
                            shareOrNotify(
                                notify = notify,
                                errorMessage = context.getString(R.string.export_share_failed),
                            ) {
                                manager.shareFile(file, "application/pdf")
                            }
                        }

                        ExportFormat.IMAGE -> {
                            val file = manager.exportLongImage(currentDetail, options)
                            val elapsed = (System.nanoTime() - startedAt) / 1_000_000
                            resultName = file.name
                            resultMeta = context.getString(
                                R.string.export_meta_image,
                                ExportFormats.fileSize(file.length()),
                                ExportFormats.elapsedLabel(elapsed),
                            )
                            notify(context.getString(R.string.export_success_image))
                            shareOrNotify(
                                notify = notify,
                                errorMessage = context.getString(R.string.export_share_failed),
                            ) {
                                manager.shareFile(file, "image/png")
                            }
                        }

                        ExportFormat.TEXT -> {
                            val text = manager.exportPlainText(currentDetail, options)
                            val elapsed = (System.nanoTime() - startedAt) / 1_000_000
                            resultName = context.getString(R.string.export_format_text_title)
                            resultMeta = context.getString(
                                R.string.export_meta_text,
                                text.length,
                                ExportFormats.elapsedLabel(elapsed),
                            )
                            notify(context.getString(R.string.export_success_text))
                            shareOrNotify(
                                notify = notify,
                                errorMessage = context.getString(R.string.export_share_failed),
                            ) {
                                manager.shareText(text)
                            }
                        }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Throwable) {
                    notify(context.getString(R.string.export_generate_failed))
                } finally {
                    isGenerating = false
                }
            }
        }
    }

    Scaffold(
        topBar = { ExportTopBar(onBack = onBack) },
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    actionColor = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (state is ProjectDetailUiState.Success) {
                ExportBottomBar(
                    format = format,
                    pageCount = pages,
                    shotCount = shotCount,
                    generating = isGenerating,
                    resultName = resultName,
                    resultMeta = resultMeta,
                    onGenerate = generate,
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
                ProjectDetailUiState.Loading -> LoadingScreen(
                    modifier = Modifier.align(Alignment.Center),
                )

                is ProjectDetailUiState.Error -> EmptyState(
                    title = stringResource(current.messageRes),
                    description = stringResource(R.string.export_load_failed_desc),
                    modifier = Modifier.align(Alignment.Center),
                )

                is ProjectDetailUiState.Success -> {
                    val projectDetail = current.detail
                    ExportContent(
                        detail = projectDetail,
                        manager = manager,
                        format = format,
                        options = options,
                        pageIndex = pageIndex,
                        pages = pages,
                        preview = preview,
                        previewLoading = previewLoading,
                        textPreview = textPreview,
                        onFormatChange = { format = it },
                        onOptionsChange = { options = it },
                        onPreviousPage = { if (pageIndex > 0) pageIndex-- },
                        onNextPage = { if (pageIndex < pages - 1) pageIndex++ },
                    )
                }
            }
        }
    }
}

@Composable
private fun ExportTopBar(onBack: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(72.dp),
        ) {
            Surface(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 12.dp),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.export_screen_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = stringResource(R.string.export_eyebrow),
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    letterSpacing = 1.4.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ExportContent(
    detail: ProjectDetail,
    manager: ExportManager,
    format: ExportFormat,
    options: ExportOptions,
    pageIndex: Int,
    pages: Int,
    preview: ImageBitmap?,
    previewLoading: Boolean,
    textPreview: String,
    onFormatChange: (ExportFormat) -> Unit,
    onOptionsChange: (ExportOptions) -> Unit,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit,
) {
    val shotCount = detail.shotCount
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ShotBoxDimens.Space16, vertical = ShotBoxDimens.Space8),
    ) {
        Text(
            text = detail.project.name,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = manager.summary(detail),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.export_preview_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = previewSubtitle(format, shotCount, pageIndex, pages),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FormatBadge(text = stringResource(format.badgeRes))
        }
        Spacer(Modifier.height(10.dp))

        if (shotCount == 0) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shape = ShotBoxDimens.Radius16,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                EmptyState(
                    title = stringResource(R.string.export_no_shots),
                    description = stringResource(R.string.export_no_shots_desc),
                    modifier = Modifier.padding(vertical = ShotBoxDimens.Space8),
                )
            }
        } else {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shape = ShotBoxDimens.Radius16,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(modifier = Modifier.padding(ShotBoxDimens.Space12)) {
                    when (format) {
                        ExportFormat.PDF -> PdfPreviewSection(
                            preview = preview,
                            loading = previewLoading,
                            pageIndex = pageIndex,
                            pageCount = pages,
                            onPrevious = onPreviousPage,
                            onNext = onNextPage,
                        )

                        ExportFormat.IMAGE -> LongImagePreview(
                            detail = detail,
                            options = options,
                            summary = manager.summary(detail),
                        )

                        ExportFormat.TEXT -> TextPreview(text = textPreview)
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            Text(
                text = stringResource(R.string.export_options_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(8.dp))
            OptionsCard(options = options, onOptionsChange = onOptionsChange)

            Spacer(Modifier.height(24.dp))
            Text(
                text = stringResource(R.string.export_format_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ExportFormat.entries.forEach { entry ->
                    FormatCard(
                        entry = entry,
                        selected = entry == format,
                        modifier = Modifier.weight(1f),
                        onClick = { onFormatChange(entry) },
                    )
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun previewSubtitle(
    format: ExportFormat,
    shotCount: Int,
    pageIndex: Int,
    pages: Int,
): String {
    val allShots = stringResource(R.string.export_preview_all_shots, shotCount)
    return if (format == ExportFormat.PDF && pages > 0) {
        "$allShots · ${stringResource(R.string.export_page_indicator, pageIndex + 1, pages)}"
    } else {
        allShots
    }
}

// --------------------------------------------------------------- Preview UI

@Composable
private fun PdfPreviewSection(
    preview: ImageBitmap?,
    loading: Boolean,
    pageIndex: Int,
    pageCount: Int,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    val pageAspect = PdfStoryboardRenderer.PAGE_WIDTH.toFloat() /
        PdfStoryboardRenderer.PAGE_HEIGHT.toFloat()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(pageAspect)
            .clip(RoundedCornerShape(10.dp))
            .background(PreviewColors.Paper)
            .border(1.dp, Color.Black.copy(alpha = 0.08f), RoundedCornerShape(10.dp)),
    ) {
        if (preview != null) {
            Image(
                bitmap = preview,
                contentDescription = stringResource(
                    R.string.export_preview_description,
                    pageIndex + 1,
                ),
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
            )
        }
        when {
            preview == null && loading -> CircularProgressIndicator(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(22.dp),
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 2.dp,
            )

            preview == null && !loading -> Text(
                text = stringResource(R.string.export_preview_failed),
                modifier = Modifier.align(Alignment.Center),
                style = MaterialTheme.typography.labelSmall,
                color = PreviewColors.PaperInkMuted,
            )

            loading -> LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .align(Alignment.TopCenter),
                color = MaterialTheme.colorScheme.primary,
                trackColor = Color.Transparent,
            )
        }
    }

    Spacer(Modifier.height(6.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val canGoBack = pageIndex > 0
        IconButton(onClick = onPrevious, enabled = canGoBack) {
            Icon(
                imageVector = Icons.Filled.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.export_page_previous),
                tint = if (canGoBack) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.outline
                },
            )
        }
        Text(
            text = stringResource(R.string.export_page_indicator, pageIndex + 1, pageCount),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val canGoForward = pageIndex < pageCount - 1
        IconButton(onClick = onNext, enabled = canGoForward) {
            Icon(
                imageVector = Icons.Filled.KeyboardArrowRight,
                contentDescription = stringResource(R.string.export_page_next),
                tint = if (canGoForward) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.outline
                },
            )
        }
    }
}

@Composable
private fun LongImagePreview(
    detail: ProjectDetail,
    options: ExportOptions,
    summary: String,
) {
    val firstScene = remember(detail) { detail.scenes.firstOrNull { it.shots.isNotEmpty() } }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(320.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(PreviewColors.Sheet)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            // Mirror of the exported cover: real project cover (photo or
            // generated poster) with the project name on a glass chip.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(74.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(PreviewColors.Frame),
            ) {
                ProjectCoverLayer(
                    coverColor = detail.project.coverColor,
                    coverImageUri = detail.project.coverImageUri,
                    seed = detail.project.id,
                    modifier = Modifier.fillMaxSize(),
                )
                OverlayBadge(
                    text = "SHOTBOX",
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp),
                )
                CoverTitleChip(
                    text = detail.project.name,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp),
                )
                Text(
                    text = summary,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color.White.copy(alpha = 0.9f))
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        firstScene?.let { sceneWithShots ->
            val scene = sceneWithShots.scene
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(PreviewColors.AmberContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = scene.number,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                        color = PreviewColors.AmberSoft,
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = scene.title.ifBlank { stringResource(R.string.export_scene_untitled) },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(R.string.export_preview_all_shots, sceneWithShots.shots.size),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                sceneWithShots.shots.take(2).forEach { shot ->
                    LongImagePreviewCard(
                        shot = shot,
                        options = options,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.export_long_preview_hint),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LongImagePreviewCard(
    shot: Shot,
    options: ExportOptions,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp)),
    ) {
        if (options.includeImages) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(PreviewColors.Frame),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = shot.shotNumber,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Column(modifier = Modifier.padding(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = shot.shotNumber,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = ExportFormats.shotSeconds(shot.durationSec),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = shot.description,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.sp, lineHeight = 10.sp),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (options.includeDialogue && shot.dialogue.isNotBlank()) {
                Text(
                    text = stringResource(R.string.export_shot_dialogue, shot.dialogue),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.sp, lineHeight = 10.sp),
                    color = PreviewColors.AmberSoft,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (options.includeNotes && shot.notes.isNotBlank()) {
                Text(
                    text = stringResource(R.string.export_shot_note, shot.notes),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.sp, lineHeight = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun TextPreview(text: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(300.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(PreviewColors.Sheet)
            .padding(12.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                lineHeight = 16.sp,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 16,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// ------------------------------------------------------------------- Options

@Composable
private fun OptionsCard(
    options: ExportOptions,
    onOptionsChange: (ExportOptions) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = ShotBoxDimens.Radius16,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column {
            OrderOptionRow(
                order = options.order,
                onOrderChange = { onOrderChange -> onOptionsChange(options.copy(order = onOrderChange)) },
            )
            OptionDivider()
            OptionRow(
                iconRes = R.drawable.ui_export_image,
                title = stringResource(R.string.export_option_images),
                description = stringResource(R.string.export_option_images_desc),
                checked = options.includeImages,
                onCheckedChange = { onOptionsChange(options.copy(includeImages = it)) },
            )
            OptionDivider()
            OptionRow(
                iconRes = R.drawable.ui_export_dialogue,
                title = stringResource(R.string.export_option_dialogue),
                description = stringResource(R.string.export_option_dialogue_desc),
                checked = options.includeDialogue,
                onCheckedChange = { onOptionsChange(options.copy(includeDialogue = it)) },
            )
            OptionDivider()
            OptionRow(
                iconRes = R.drawable.ui_export_note,
                title = stringResource(R.string.export_option_notes),
                description = stringResource(R.string.export_option_notes_desc),
                checked = options.includeNotes,
                onCheckedChange = { onOptionsChange(options.copy(includeNotes = it)) },
            )
        }
    }
}

/** Scene-grouped (shooting) vs final-cut order picker shown at the top of the options card. */
@Composable
private fun OrderOptionRow(
    order: ShotOrder,
    onOrderChange: (ShotOrder) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(
            text = stringResource(R.string.export_option_order),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.export_option_order_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SelectableChip(
                text = stringResource(R.string.export_option_order_scene),
                selected = order == ShotOrder.SCENE,
                onClick = { onOrderChange(ShotOrder.SCENE) },
                modifier = Modifier.weight(1f),
            )
            SelectableChip(
                text = stringResource(R.string.export_option_order_timeline),
                selected = order == ShotOrder.TIMELINE,
                onClick = { onOrderChange(ShotOrder.TIMELINE) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun OptionRow(
    @DrawableRes iconRes: Int,
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = if (checked) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                checkedBorderColor = MaterialTheme.colorScheme.primary,
                uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                uncheckedBorderColor = MaterialTheme.colorScheme.outline,
            ),
        )
    }
}

@Composable
private fun OptionDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
    )
}

// ------------------------------------------------------------------- Formats

@Composable
private fun FormatCard(
    entry: ExportFormat,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .height(98.dp)
            .clip(shape)
            .background(
                if (selected) accent.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface,
            )
            .border(
                width = 1.dp,
                color = if (selected) accent else MaterialTheme.colorScheme.outline,
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painter = painterResource(entry.iconRes),
            contentDescription = null,
            modifier = Modifier.size(22.dp),
            tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(entry.labelRes),
            style = MaterialTheme.typography.titleSmall,
            color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = stringResource(entry.descRes),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, lineHeight = 12.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

@Composable
private fun FormatBadge(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(8.dp),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// ---------------------------------------------------------------- Bottom bar

@Composable
private fun ExportBottomBar(
    format: ExportFormat,
    pageCount: Int,
    shotCount: Int,
    generating: Boolean,
    resultName: String?,
    resultMeta: String?,
    onGenerate: () -> Unit,
) {
    val defaultTitle = stringResource(format.titleRes)
    val defaultMeta = when (format) {
        ExportFormat.PDF -> stringResource(R.string.export_bottom_pdf_meta, pageCount)
        ExportFormat.IMAGE -> stringResource(R.string.export_bottom_image_meta)
        ExportFormat.TEXT -> stringResource(R.string.export_bottom_text_meta)
    }
    val hasShots = shotCount > 0

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 12.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text(
                text = if (hasShots) resultName ?: defaultTitle else stringResource(R.string.export_no_shots),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = when {
                    !hasShots -> stringResource(R.string.export_no_shots_hint)
                    resultMeta != null -> resultMeta
                    else -> defaultMeta
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (resultMeta != null && hasShots) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onGenerate,
                enabled = hasShots && !generating,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            ) {
                if (generating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.export_generating),
                        style = MaterialTheme.typography.titleSmall,
                    )
                } else {
                    Icon(
                        painter = painterResource(R.drawable.ui_export_share),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            if (hasShots) {
                                R.string.export_generate_and_share
                            } else {
                                R.string.export_no_shots_hint
                            },
                        ),
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Internals

private fun shareOrNotify(
    notify: (String) -> Unit,
    errorMessage: String,
    share: () -> Unit,
) {
    try {
        share()
    } catch (_: Throwable) {
        notify(errorMessage)
    }
}

private enum class ExportFormat(
    @StringRes val labelRes: Int,
    @StringRes val titleRes: Int,
    @StringRes val descRes: Int,
    @DrawableRes val iconRes: Int,
    @StringRes val badgeRes: Int,
) {
    PDF(
        labelRes = R.string.export_format_pdf,
        titleRes = R.string.export_format_pdf_title,
        descRes = R.string.export_format_pdf_desc,
        iconRes = R.drawable.ui_export_pdf,
        badgeRes = R.string.export_preview_badge_pdf,
    ),
    IMAGE(
        labelRes = R.string.export_format_image,
        titleRes = R.string.export_format_image_title,
        descRes = R.string.export_format_image_desc,
        iconRes = R.drawable.ui_export_long_image,
        badgeRes = R.string.export_preview_badge_image,
    ),
    TEXT(
        labelRes = R.string.export_format_text,
        titleRes = R.string.export_format_text_title,
        descRes = R.string.export_format_text_desc,
        iconRes = R.drawable.ui_export_text,
        badgeRes = R.string.export_preview_badge_text,
    ),
}

private object PreviewColors {
    val Paper = Color(0xFFF6F5F2)
    val PaperInkMuted = Color(0xFF76736D)
    val Sheet = Color(0xFFF4F3F0)
    val Frame = Color(0xFFF1EFEA)
    val AmberContainer = Color(0xFFFCE6DE)
    val AmberSoft = Color(0xFFC43B12)
}
