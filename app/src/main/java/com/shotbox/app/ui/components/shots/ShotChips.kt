package com.shotbox.app.ui.components.shots

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shotbox.app.R
import com.shotbox.app.domain.model.ShotStatus

@Composable
fun shotStatusColor(status: ShotStatus): Color = when (status) {
    ShotStatus.TODO -> MaterialTheme.colorScheme.onSurfaceVariant
    ShotStatus.DONE -> MaterialTheme.colorScheme.secondary
    ShotStatus.RESHOOT -> MaterialTheme.colorScheme.error
}

@Composable
fun shotStatusContainer(status: ShotStatus): Color = shotStatusColor(status).copy(alpha = 0.14f)

/** Status dot: colour is never the only cue, always paired with a label or glyph. */
@Composable
fun ShotStatusDot(status: ShotStatus, size: Dp = 7.dp) {
    Box(
        Modifier
            .size(size)
            .background(shotStatusColor(status), CircleShape),
    )
}

/** Selectable form chip: 48dp touch target around a 34dp visual pill. */
@Composable
fun ShotChoiceChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = shape,
            color = if (selected) colors.primary.copy(alpha = 0.16f) else colors.surfaceVariant,
            border = BorderStroke(
                width = 1.dp,
                color = if (selected) colors.primary.copy(alpha = 0.85f) else colors.outline,
            ),
            modifier = Modifier.height(34.dp),
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) colors.primary else colors.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Filter chip with a count: "未拍 4". */
@Composable
fun ShotFilterChip(
    label: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(if (selected) colors.primary.copy(alpha = 0.14f) else colors.surface)
            .border(
                width = 1.dp,
                color = if (selected) colors.primary.copy(alpha = 0.8f) else colors.outline,
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) colors.primary else colors.onSurfaceVariant,
            maxLines = 1,
        )
        Text(
            text = count.toString(),
            fontFamily = ShotMono,
            fontSize = 12.sp,
            color = if (selected) colors.primary.copy(alpha = 0.85f) else colors.onSurfaceVariant.copy(alpha = 0.75f),
        )
    }
}

/** Compact status pill used in the preview HUD and the reference viewer. */
@Composable
fun ShotStatusPill(
    status: ShotStatus,
    modifier: Modifier = Modifier,
) {
    val tint = shotStatusColor(status)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(tint.copy(alpha = 0.16f))
            .border(1.dp, tint.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        ShotStatusDot(status = status, size = 6.dp)
        Text(
            text = stringResource(status.labelRes),
            style = MaterialTheme.typography.labelMedium,
            color = tint,
            maxLines = 1,
        )
    }
}

/** Three-way status segmented control (未拍 / 已拍 / 需重拍). */
@Composable
fun ShotStatusSegmented(
    selected: ShotStatus,
    onSelect: (ShotStatus) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surfaceVariant)
            .border(1.dp, colors.outline, RoundedCornerShape(12.dp))
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ShotStatus.entries.forEach { status ->
            val active = status == selected
            val tint = shotStatusColor(status)
            val shape = RoundedCornerShape(8.dp)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(shape)
                    .background(if (active) tint.copy(alpha = 0.16f) else Color.Transparent)
                    .border(1.dp, if (active) tint.copy(alpha = 0.7f) else Color.Transparent, shape)
                    .clickable { onSelect(status) },
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ShotStatusDot(status = status, size = 6.dp)
                    Text(
                        text = stringResource(status.labelRes),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                        color = if (active) tint else colors.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** Small square scene badge: "场 02". */
@Composable
fun ShotSceneBadge(
    text: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontFamily = ShotMono,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
        )
    }
}

/** Tiny eyebrow label used by the HUD and section headers. */
@Composable
fun ShotEyebrow(text: String, modifier: Modifier = Modifier, color: Color? = null) {
    Text(
        text = text,
        modifier = modifier,
        color = color ?: MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
        fontSize = 10.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 1.2.sp,
        maxLines = 1,
    )
}
