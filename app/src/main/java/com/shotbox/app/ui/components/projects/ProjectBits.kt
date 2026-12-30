package com.shotbox.app.ui.components.projects

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shotbox.app.R
import com.shotbox.app.domain.model.AspectRatio
import com.shotbox.app.domain.model.ShotStatus
import com.shotbox.app.ui.theme.ShotBoxBrushes
import com.shotbox.app.ui.theme.ShotBoxDimens
import com.shotbox.app.ui.theme.ShotBoxError
import com.shotbox.app.ui.theme.ShotBoxOnSurfaceVariant
import com.shotbox.app.ui.theme.ShotBoxOutline
import com.shotbox.app.ui.theme.ShotBoxOutlineVariant
import com.shotbox.app.ui.theme.ShotBoxPrimary
import com.shotbox.app.ui.theme.ShotBoxPrimaryContainer
import com.shotbox.app.ui.theme.ShotBoxPrimarySoft
import com.shotbox.app.ui.theme.ShotBoxSecondary

/** Monospace, tabular figures for numbers and metadata. */
val MonoTextStyle: TextStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontFeatureSettings = "tnum",
)

@Composable
fun ProjectsBrandHeader(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BrandClapperLogo()
        Spacer(Modifier.width(ShotBoxDimens.Space12))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.ui_projects_brand_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Spacer(Modifier.width(ShotBoxDimens.Space8))
                Text(
                    text = stringResource(R.string.ui_projects_brand_english),
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 2.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.ui_projects_brand_slogan),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(ShotBoxDimens.Space12))
        val avatarDescription = stringResource(R.string.ui_projects_avatar_description)
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(1.dp, ShotBoxOutline, CircleShape)
                .semantics {
                    contentDescription = avatarDescription
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.ui_projects_avatar_initial),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(ShotBoxSecondary)
                    .border(1.5.dp, MaterialTheme.colorScheme.background, CircleShape),
            )
        }
    }
}

@Composable
fun ProjectSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium.copy(
            color = MaterialTheme.colorScheme.onSurface,
        ),
        cursorBrush = SolidColor(ShotBoxPrimary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(1.dp, ShotBoxOutlineVariant, RoundedCornerShape(16.dp))
                    .padding(start = ShotBoxDimens.Space16, end = ShotBoxDimens.Space4),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(ShotBoxDimens.Space8))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(R.string.ui_projects_search_placeholder),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                            maxLines = 1,
                        )
                    }
                    innerTextField()
                }
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.ui_projects_search_clear),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        },
    )
}

@Composable
fun SectionHeading(
    title: String,
    trailing: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = trailing,
            style = MaterialTheme.typography.labelSmall.merge(MonoTextStyle),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun TagChip(
    text: String,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
) {
    val background = if (accent) ShotBoxPrimary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant
    val content = if (accent) ShotBoxPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    Text(
        text = text,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(background)
            .padding(horizontal = 7.dp, vertical = 3.dp),
        style = MaterialTheme.typography.labelSmall,
        color = content,
        maxLines = 1,
    )
}

@Composable
fun StatusPill(
    status: ShotStatus,
    modifier: Modifier = Modifier,
) {
    val dotColor = when (status) {
        ShotStatus.DONE -> ShotBoxSecondary
        ShotStatus.RESHOOT -> ShotBoxError
        ShotStatus.TODO -> ShotBoxOnSurfaceVariant
    }
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(Color(0xFF05070A).copy(alpha = 0.55f))
            .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Text(
            text = stringResource(status.labelRes),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.92f),
            maxLines = 1,
        )
    }
}

@Composable
fun OverlayBadge(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(Color(0xFF05070A).copy(alpha = 0.55f))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(5.dp))
            .padding(horizontal = 6.dp, vertical = 3.dp),
        style = MaterialTheme.typography.labelSmall.merge(MonoTextStyle),
        color = Color.White.copy(alpha = 0.9f),
        maxLines = 1,
    )
}

@Composable
fun ProgressPill(
    percent: Int,
    modifier: Modifier = Modifier,
) {
    val complete = percent >= 100
    val container = if (complete) MaterialTheme.colorScheme.secondaryContainer else ShotBoxPrimaryContainer
    val content = if (complete) MaterialTheme.colorScheme.onSecondaryContainer else ShotBoxPrimarySoft
    Text(
        text = stringResource(R.string.ui_projects_percent, percent),
        modifier = modifier
            .clip(CircleShape)
            .background(container)
            .border(1.dp, content.copy(alpha = 0.22f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        style = MaterialTheme.typography.labelSmall.merge(MonoTextStyle),
        color = content,
        maxLines = 1,
    )
}

@Composable
fun SceneDonePill(
    done: Int,
    total: Int,
    modifier: Modifier = Modifier,
) {
    Text(
        text = stringResource(R.string.ui_projects_scene_done, done, total),
        modifier = modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
            .border(1.dp, ShotBoxOutline, CircleShape)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        style = MaterialTheme.typography.labelSmall.merge(MonoTextStyle),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
    )
}

@Composable
fun SceneTimeChip(
    label: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = label,
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(ShotBoxPrimary.copy(alpha = 0.1f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        style = MaterialTheme.typography.labelSmall,
        color = ShotBoxPrimary,
        maxLines = 1,
    )
}

@Composable
fun SceneNumberBadge(
    number: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(28.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(ShotBoxPrimary.copy(alpha = 0.12f))
            .border(1.dp, ShotBoxPrimary.copy(alpha = 0.28f), RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = formatSceneNumber(number),
            style = MaterialTheme.typography.labelSmall.merge(MonoTextStyle),
            color = ShotBoxPrimary,
            maxLines = 1,
        )
    }
}

@Composable
fun ThinProgressBar(
    fraction: Float,
    modifier: Modifier = Modifier,
    color: Color = ShotBoxPrimary,
    brush: Brush? = ShotBoxBrushes.Progress,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    height: androidx.compose.ui.unit.Dp = 3.dp,
) {
    val target = fraction.coerceIn(0f, 1f)
    val animated by animateFloatAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = 480),
        label = "progress",
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(trackColor),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(animated)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(brush ?: SolidColor(color)),
        )
    }
}

@Composable
fun RatioSegmentedControl(
    selected: AspectRatio,
    onSelect: (AspectRatio) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .height(56.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .border(1.dp, ShotBoxOutline, shape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        AspectRatio.entries.forEach { ratio ->
            val isSelected = ratio == selected
            val label = stringResource(ratio.labelRes)
            val ratioDescription = stringResource(
                R.string.ui_projects_detail_ratio_description,
                label,
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (isSelected) ShotBoxPrimary.copy(alpha = 0.14f) else Color.Transparent)
                    .then(
                        if (isSelected) {
                            Modifier.border(
                                1.dp,
                                ShotBoxPrimary.copy(alpha = 0.38f),
                                RoundedCornerShape(9.dp),
                            )
                        } else {
                            Modifier
                        },
                    )
                    .semantics {
                        this.selected = isSelected
                        role = Role.Tab
                        contentDescription = ratioDescription
                    }
                    .clickable { onSelect(ratio) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.merge(MonoTextStyle),
                    color = if (isSelected) ShotBoxPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

/** 48dp touch target with a compact chip visual. */
@Composable
fun SelectableChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(shape)
            .background(
                if (selected) ShotBoxPrimary.copy(alpha = 0.13f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            )
            .border(
                1.dp,
                if (selected) ShotBoxPrimary.copy(alpha = 0.55f) else ShotBoxOutline,
                shape,
            )
            .semantics {
                this.selected = selected
                role = Role.RadioButton
            }
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) ShotBoxPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
fun EmptyArtState(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = ShotBoxDimens.Space24, vertical = ShotBoxDimens.Space32),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ClapperIllustration(Modifier.size(120.dp))
        Spacer(Modifier.height(ShotBoxDimens.Space24))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(ShotBoxDimens.Space8))
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 3,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(ShotBoxDimens.Space24))
            Button(
                onClick = onAction,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ShotBoxPrimary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Text(text = actionLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun SearchEmptyState(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .border(1.dp, ShotBoxOutline, RoundedCornerShape(16.dp))
            .padding(horizontal = ShotBoxDimens.Space24, vertical = ShotBoxDimens.Space32),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = Icons.Default.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(28.dp),
        )
        Spacer(Modifier.height(ShotBoxDimens.Space12))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(ShotBoxDimens.Space4))
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun ProjectsLoadingSkeleton(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "projectsSkeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.3f,
        targetValue = 0.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "skeletonAlpha",
    )
    val block = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha)

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = ShotBoxDimens.Space24, vertical = ShotBoxDimens.Space16),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(13.dp)).background(block))
            Spacer(Modifier.width(ShotBoxDimens.Space12))
            Column {
                Box(Modifier.width(120.dp).height(20.dp).clip(RoundedCornerShape(6.dp)).background(block))
                Spacer(Modifier.height(6.dp))
                Box(Modifier.width(180.dp).height(12.dp).clip(RoundedCornerShape(6.dp)).background(block))
            }
        }
        Spacer(Modifier.height(ShotBoxDimens.Space24))
        Box(Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(14.dp)).background(block))
        Spacer(Modifier.height(ShotBoxDimens.Space24))
        repeat(2) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surface),
            ) {
                Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(block))
                Column(Modifier.padding(ShotBoxDimens.Space16)) {
                    Box(Modifier.fillMaxWidth(0.4f).height(20.dp).clip(RoundedCornerShape(6.dp)).background(block))
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.fillMaxWidth(0.7f).height(12.dp).clip(RoundedCornerShape(6.dp)).background(block))
                    Spacer(Modifier.height(12.dp))
                    Box(Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(block))
                }
            }
            Spacer(Modifier.height(ShotBoxDimens.Space16))
        }
    }
}
