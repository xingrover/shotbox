package com.shotbox.app.ui.components.projects

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shotbox.app.R
import com.shotbox.app.data.local.relation.ProjectSummary
import com.shotbox.app.domain.model.AspectRatio
import com.shotbox.app.ui.theme.ShotBoxError
import com.shotbox.app.ui.theme.ShotBoxOutlineVariant
import com.shotbox.app.ui.theme.cardSurfaceBrush
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ProjectCard(
    summary: ProjectSummary,
    index: Int,
    coverTitle: String,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onChangeCover: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val project = summary.project
    var menuOpen by remember(project.id) { mutableStateOf(false) }
    val shape = RoundedCornerShape(20.dp)
    val percent = if (summary.shotCount == 0) {
        0
    } else {
        (summary.doneCount * 100) / summary.shotCount
    }
    val relative = relativeTimeLabel(project.updatedAt)
    val meta = stringResource(
        R.string.ui_projects_meta,
        summary.shotCount,
        formatDuration(summary.totalDuration),
        relative,
    )
    val ratioLabel = stringResource(AspectRatio.fromStorage(project.aspectRatio).labelRes)
    val indexLabel = String.format(Locale.US, "%02d", index + 1)
    val coverDescription = stringResource(R.string.ui_projects_cover_description, project.name)

    Box(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 8.dp,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = 0.10f),
                    spotColor = Color.Black.copy(alpha = 0.14f),
                )
                .clip(shape)
                .background(cardSurfaceBrush())
                .border(1.dp, ShotBoxOutlineVariant, shape)
                .combinedClickable(
                    onClick = onOpen,
                    onLongClick = { menuOpen = true },
                ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .semantics { contentDescription = coverDescription },
            ) {
                ProjectCoverLayer(
                    coverColor = project.coverColor,
                    coverImageUri = project.coverImageUri,
                    seed = project.id,
                    modifier = Modifier.fillMaxSize(),
                )
                CoverTitleChip(
                    text = stringResource(R.string.ui_projects_cover_no, indexLabel),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                )
                OverlayBadge(
                    text = ratioLabel,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp),
                )
                CoverTitleChip(
                    text = coverTitle,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 10.dp, end = 96.dp, bottom = 10.dp),
                )
                // Direct shortcut: every cover can be edited without opening the
                // project or hunting through the overflow menu.
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 10.dp, bottom = 10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.92f))
                        .clickable(onClick = onChangeCover)
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = stringResource(R.string.ui_projects_cover_edit_short),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                }
            }

            Column(modifier = Modifier.padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = project.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    ProgressPill(percent = percent)
                    Box {
                        IconButton(
                            onClick = { menuOpen = true },
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = stringResource(R.string.ui_projects_more_actions),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        DropdownMenu(
                            expanded = menuOpen,
                            onDismissRequest = { menuOpen = false },
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(stringResource(R.string.ui_projects_menu_change_cover))
                                },
                                onClick = {
                                    menuOpen = false
                                    onChangeCover()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.ui_projects_menu_rename)) },
                                onClick = {
                                    menuOpen = false
                                    onRename()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.ui_projects_menu_duplicate)) },
                                onClick = {
                                    menuOpen = false
                                    onDuplicate()
                                },
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(R.string.ui_projects_menu_delete),
                                        color = ShotBoxError,
                                    )
                                },
                                onClick = {
                                    menuOpen = false
                                    onDelete()
                                },
                            )
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(10.dp))
                ThinProgressBar(
                    fraction = if (summary.shotCount == 0) {
                        0f
                    } else {
                        summary.doneCount.toFloat() / summary.shotCount
                    },
                )
            }
        }
    }
}
