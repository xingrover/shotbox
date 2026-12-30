package com.shotbox.app.ui.screens.settings

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shotbox.app.BuildConfig
import com.shotbox.app.R
import com.shotbox.app.data.backup.BackupException
import com.shotbox.app.data.backup.BackupManager
import com.shotbox.app.data.backup.BackupSummary
import com.shotbox.app.data.backup.RestoreResult
import com.shotbox.app.data.backup.userMessageRes
import com.shotbox.app.data.local.ShotBoxDatabase
import com.shotbox.app.domain.model.AspectRatio
import com.shotbox.app.ui.common.rememberShotBoxViewModelFactory
import com.shotbox.app.ui.components.shots.FilmStripIllustration
import com.shotbox.app.ui.components.shots.SettingsCard
import com.shotbox.app.ui.components.shots.SettingsRow
import com.shotbox.app.ui.components.shots.SettingsRowDivider
import com.shotbox.app.ui.components.shots.SettingsSectionTitle
import com.shotbox.app.ui.components.shots.SettingsValueText
import com.shotbox.app.ui.components.shots.ShotEyebrow
import com.shotbox.app.ui.components.shots.ShotSnackbarHost
import com.shotbox.app.ui.theme.ShotBoxDimens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val PREFS_NAME = "shotbox.ui"
private const val KEY_DEFAULT_RATIO = "default_aspect_ratio"
private const val KEY_LAST_BACKUP_AT = "last_backup_at"

private fun readDefaultRatio(context: Context): AspectRatio {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val raw = prefs.getString(KEY_DEFAULT_RATIO, null) ?: return AspectRatio.R16_9
    return runCatching { AspectRatio.valueOf(raw) }.getOrDefault(AspectRatio.R16_9)
}

private fun readLastBackupAt(context: Context): Long =
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .getLong(KEY_LAST_BACKUP_AT, 0L)

private fun writeLastBackupAt(context: Context, timestamp: Long) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putLong(KEY_LAST_BACKUP_AT, timestamp)
        .apply()
}

private fun formatBackupTime(timestamp: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(timestamp))

private data class RestoreCandidate(
    val uri: Uri,
    val summary: BackupSummary,
)

@Suppress("UNUSED_PARAMETER")
@Composable
fun SettingsScreen(onBack: (() -> Unit)?) {
    val viewModel: SettingsViewModel = viewModel(
        factory = rememberShotBoxViewModelFactory(),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var defaultRatio by remember { mutableStateOf(readDefaultRatio(context)) }
    var pendingRatio by remember { mutableStateOf(defaultRatio) }
    var showRatioDialog by remember { mutableStateOf(false) }
    var licensesExpanded by rememberSaveable { mutableStateOf(false) }

    val appVersion = (state as? SettingsUiState.Success)?.appVersion ?: BuildConfig.VERSION_NAME
    val projectCount = (state as? SettingsUiState.Success)?.projectCount

    val backupManager = remember(context.applicationContext) {
        BackupManager(
            context = context.applicationContext,
            database = ShotBoxDatabase.getInstance(context.applicationContext),
        )
    }
    var exporting by remember { mutableStateOf(false) }
    var restoring by remember { mutableStateOf(false) }
    var inspecting by remember { mutableStateOf(false) }
    var restoreCandidate by remember { mutableStateOf<RestoreCandidate?>(null) }
    var lastBackupAt by remember { mutableStateOf(readLastBackupAt(context)) }

    val canExport = projectCount != null && projectCount > 0

    val notify: (String) -> Unit = { message ->
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                inspecting = true
                try {
                    val summary = backupManager.inspect(uri)
                    restoreCandidate = RestoreCandidate(uri, summary)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: BackupException) {
                    notify(context.getString(error.reason.userMessageRes()))
                } catch (_: Exception) {
                    notify(context.getString(R.string.backup_error_unreadable))
                } finally {
                    inspecting = false
                }
            }
        }
    }

    val exportAll: () -> Unit = {
        if (!exporting && !restoring && canExport) {
            scope.launch {
                exporting = true
                try {
                    val file = backupManager.exportAll()
                    val timestamp = System.currentTimeMillis()
                    writeLastBackupAt(context, timestamp)
                    lastBackupAt = timestamp
                    notify(context.getString(R.string.backup_export_success, file.name))
                    try {
                        backupManager.shareBackup(file)
                    } catch (_: Exception) {
                        notify(context.getString(R.string.backup_export_share_failed))
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: BackupException) {
                    notify(context.getString(error.reason.userMessageRes()))
                } catch (_: Exception) {
                    notify(context.getString(R.string.backup_error_storage))
                } finally {
                    exporting = false
                }
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { ShotSnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = ShotBoxDimens.Space24,
                        end = ShotBoxDimens.Space24,
                        top = ShotBoxDimens.Space16,
                        bottom = ShotBoxDimens.Space8,
                    ),
            ) {
                Text(
                    text = stringResource(R.string.ui_shots_settings_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(2.dp))
                ShotEyebrow(text = stringResource(R.string.ui_shots_settings_eyebrow))
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = ShotBoxDimens.Space16,
                    end = ShotBoxDimens.Space16,
                    top = ShotBoxDimens.Space8,
                    bottom = ShotBoxDimens.Space32,
                ),
                verticalArrangement = Arrangement.spacedBy(ShotBoxDimens.Space24),
            ) {
                item(key = "app") {
                    Column {
                        SettingsSectionTitle(
                            text = stringResource(R.string.ui_shots_settings_group_app),
                        )
                        SettingsCard {
                            SettingsRow(
                                title = stringResource(R.string.ui_shots_settings_version),
                                icon = Icons.Filled.Info,
                                trailing = { SettingsValueText(appVersion) },
                            )
                            SettingsRowDivider()
                            SettingsRow(
                                title = stringResource(R.string.ui_shots_settings_projects),
                                icon = Icons.AutoMirrored.Filled.List,
                                trailing = {
                                    SettingsValueText(
                                        projectCount?.let {
                                            stringResource(
                                                R.string.ui_shots_settings_projects_value,
                                                it,
                                            )
                                        } ?: "—",
                                    )
                                },
                            )
                        }
                    }
                }

                item(key = "data") {
                    Column {
                        SettingsSectionTitle(
                            text = stringResource(R.string.ui_shots_settings_group_data),
                        )
                        SettingsCard {
                            SettingsRow(
                                title = stringResource(R.string.ui_shots_settings_local_title),
                                subtitle = stringResource(R.string.ui_shots_settings_local_body),
                                icon = Icons.Filled.Lock,
                            )
                            SettingsRowDivider()
                            SettingsRow(
                                title = stringResource(R.string.ui_shots_settings_no_account_title),
                                subtitle = stringResource(R.string.ui_shots_settings_no_account_body),
                                icon = Icons.Filled.Info,
                            )
                        }
                    }
                }

                item(key = "backup") {
                    Column {
                        SettingsSectionTitle(
                            text = stringResource(R.string.backup_group_title),
                        )
                        SettingsCard {
                            SettingsRow(
                                title = stringResource(R.string.backup_export_title),
                                subtitle = stringResource(
                                    if (canExport) {
                                        R.string.backup_export_subtitle
                                    } else {
                                        R.string.backup_export_subtitle_empty
                                    },
                                ),
                                icon = Icons.Filled.Share,
                                onClick = if (canExport && !exporting && !restoring) {
                                    exportAll
                                } else {
                                    null
                                },
                                trailing = {
                                    if (exporting) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                },
                            )
                            SettingsRowDivider()
                            SettingsRow(
                                title = stringResource(R.string.backup_last_title),
                                icon = Icons.Filled.Info,
                                trailing = {
                                    SettingsValueText(
                                        if (lastBackupAt > 0L) {
                                            formatBackupTime(lastBackupAt)
                                        } else {
                                            stringResource(R.string.backup_last_none)
                                        },
                                    )
                                },
                            )
                            SettingsRowDivider()
                            SettingsRow(
                                title = stringResource(R.string.backup_restore_title),
                                subtitle = stringResource(
                                    if (inspecting) {
                                        R.string.backup_restore_inspecting
                                    } else {
                                        R.string.backup_restore_subtitle
                                    },
                                ),
                                icon = Icons.Filled.Refresh,
                                onClick = if (!inspecting && !restoring && !exporting) {
                                    { openBackupLauncher.launch(arrayOf("application/zip")) }
                                } else {
                                    null
                                },
                                trailing = {
                                    if (inspecting || restoring) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                },
                            )
                        }
                    }
                }

                item(key = "appearance") {
                    Column {
                        SettingsSectionTitle(
                            text = stringResource(R.string.ui_shots_settings_group_appearance),
                        )
                        SettingsCard {
                            SettingsRow(
                                title = stringResource(R.string.ui_shots_settings_dark_title),
                                subtitle = stringResource(R.string.ui_shots_settings_dark_body),
                                icon = Icons.Filled.Settings,
                                trailing = {
                                    SettingsValueText(
                                        stringResource(R.string.ui_shots_settings_theme_value),
                                    )
                                },
                            )
                            SettingsRowDivider()
                            SettingsRow(
                                title = stringResource(R.string.ui_shots_settings_ratio_title),
                                subtitle = stringResource(R.string.ui_shots_settings_ratio_body),
                                icon = Icons.Filled.Edit,
                                chevron = true,
                                onClick = {
                                    pendingRatio = defaultRatio
                                    showRatioDialog = true
                                },
                                trailing = {
                                    Text(
                                        text = stringResource(defaultRatio.labelRes),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                    )
                                },
                            )
                        }
                    }
                }

                item(key = "about") {
                    Column {
                        SettingsSectionTitle(
                            text = stringResource(R.string.ui_shots_settings_group_about),
                        )
                        SettingsCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(ShotBoxDimens.Space16),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    FilmStripIllustration(height = 44)
                                    Spacer(Modifier.width(ShotBoxDimens.Space12))
                                    Column {
                                        Text(
                                            text = stringResource(R.string.app_name) + " ShotBox",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = stringResource(R.string.ui_shots_settings_slogan),
                                            color = MaterialTheme.colorScheme.primary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                        )
                                    }
                                }
                                Spacer(Modifier.height(ShotBoxDimens.Space12))
                                Text(
                                    text = stringResource(R.string.ui_shots_settings_about_body),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    lineHeight = 19.sp,
                                )
                                Spacer(Modifier.height(ShotBoxDimens.Space8))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = stringResource(
                                            R.string.settings_version,
                                            appVersion,
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 11.sp,
                                    )
                                    Text(
                                        text = stringResource(R.string.ui_shots_settings_footer),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 11.sp,
                                    )
                                }
                            }
                            SettingsRowDivider(insetStart = ShotBoxDimens.Space16)
                            SettingsRow(
                                title = stringResource(R.string.ui_shots_settings_licenses_title),
                                subtitle = stringResource(R.string.ui_shots_settings_licenses_subtitle),
                                icon = Icons.Filled.Star,
                                onClick = { licensesExpanded = !licensesExpanded },
                                trailing = {
                                    Icon(
                                        imageVector = if (licensesExpanded) {
                                            Icons.Filled.KeyboardArrowUp
                                        } else {
                                            Icons.Filled.KeyboardArrowDown
                                        },
                                        contentDescription = stringResource(
                                            if (licensesExpanded) {
                                                R.string.ui_shots_settings_cd_collapse
                                            } else {
                                                R.string.ui_shots_settings_cd_expand
                                            },
                                        ),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                },
                            )
                            AnimatedVisibility(
                                visible = licensesExpanded,
                                enter = fadeIn(tween(200)),
                                exit = fadeOut(tween(180)),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            start = ShotBoxDimens.Space16,
                                            end = ShotBoxDimens.Space16,
                                            bottom = ShotBoxDimens.Space16,
                                        ),
                                ) {
                                    Text(
                                        text = stringResource(R.string.ui_shots_settings_licenses_body),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        lineHeight = 19.sp,
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "bottom-note") {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = stringResource(R.string.ui_shots_settings_footer),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            fontSize = 10.sp,
                            letterSpacing = 0.6.sp,
                        )
                    }
                }
            }
        }
    }

    restoreCandidate?.let { candidate ->
        AlertDialog(
            onDismissRequest = { if (!restoring) restoreCandidate = null },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(20.dp),
            title = { Text(stringResource(R.string.backup_restore_dialog_title)) },
            text = {
                Column {
                    Text(
                        text = stringResource(R.string.backup_restore_dialog_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(ShotBoxDimens.Space12))
                    Text(
                        text = stringResource(
                            R.string.backup_restore_dialog_counts,
                            candidate.summary.projectCount,
                            candidate.summary.shotCount,
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(
                            R.string.backup_restore_dialog_exported,
                            if (candidate.summary.exportedAt > 0L) {
                                formatBackupTime(candidate.summary.exportedAt)
                            } else {
                                stringResource(R.string.backup_restore_time_unknown)
                            },
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (restoring) {
                        Spacer(Modifier.height(ShotBoxDimens.Space12))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(ShotBoxDimens.Space8))
                            Text(
                                text = stringResource(R.string.backup_restore_running),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !restoring,
                    onClick = {
                        val source = candidate.uri
                        restoreCandidate = null
                        scope.launch {
                            restoring = true
                            try {
                                when (val result = backupManager.restore(source)) {
                                    is RestoreResult.Success -> notify(
                                        context.getString(
                                            R.string.backup_restore_success,
                                            result.projectCount,
                                        ),
                                    )

                                    is RestoreResult.Failure -> notify(
                                        context.getString(result.reason.userMessageRes()),
                                    )
                                }
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                notify(context.getString(R.string.backup_error_restore_failed))
                            } finally {
                                restoring = false
                            }
                        }
                    },
                ) {
                    Text(
                        text = stringResource(R.string.backup_restore_confirm),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !restoring,
                    onClick = { restoreCandidate = null },
                ) {
                    Text(
                        text = stringResource(R.string.ui_shots_action_cancel),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
        )
    }

    if (showRatioDialog) {
        AlertDialog(
            onDismissRequest = { showRatioDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(20.dp),
            title = { Text(stringResource(R.string.ui_shots_settings_ratio_title)) },
            text = {
                Column {
                    AspectRatio.entries.forEach { ratio ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .selectable(
                                    selected = pendingRatio == ratio,
                                    role = Role.RadioButton,
                                    onClick = { pendingRatio = ratio },
                                )
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = pendingRatio == ratio,
                                onClick = null,
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = MaterialTheme.colorScheme.primary,
                                    unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                            )
                            Spacer(Modifier.width(ShotBoxDimens.Space8))
                            Text(
                                text = stringResource(ratio.labelRes),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    Spacer(Modifier.height(ShotBoxDimens.Space8))
                    Text(
                        text = stringResource(R.string.ui_shots_settings_ratio_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val chosen = pendingRatio
                        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                            .edit()
                            .putString(KEY_DEFAULT_RATIO, chosen.name)
                            .apply()
                        defaultRatio = chosen
                        showRatioDialog = false
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                message = context.getString(
                                    R.string.ui_shots_settings_ratio_saved,
                                    context.getString(chosen.labelRes),
                                ),
                            )
                        }
                    },
                ) {
                    Text(
                        text = stringResource(R.string.ui_shots_action_save),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showRatioDialog = false }) {
                    Text(
                        text = stringResource(R.string.ui_shots_action_cancel),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
        )
    }
}
