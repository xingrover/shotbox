package com.shotbox.app.ui.components.projects

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.shotbox.app.R
import com.shotbox.app.domain.model.ShotOrder
import com.shotbox.app.ui.theme.ShotBoxDimens
import com.shotbox.app.ui.theme.ShotBoxOutline
import com.shotbox.app.ui.theme.ShotBoxPrimary

/**
 * Two-way switch between the shooting view ("按场次") and the final-cut view
 * ("剪辑顺序"). The selected pill cross-fades its tint, and the hint line
 * slides in with [AnimatedContent] so switching feels like flipping a timeline
 * mode rather than redrawing the screen.
 */
@Composable
fun ShotOrderSwitch(
    selected: ShotOrder,
    onSelect: (ShotOrder) -> Unit,
    sceneCount: Int,
    shotCount: Int,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        val shape = RoundedCornerShape(14.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                .border(1.dp, ShotBoxOutline, shape)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ShotOrder.entries.forEach { option ->
                val isSelected = option == selected
                val label = stringResource(
                    when (option) {
                        ShotOrder.SCENE -> R.string.ui_projects_order_scene
                        ShotOrder.TIMELINE -> R.string.ui_projects_order_timeline
                    },
                )
                val meta = when (option) {
                    ShotOrder.SCENE -> stringResource(
                        R.string.ui_projects_order_scene_meta,
                        sceneCount,
                        shotCount,
                    )

                    ShotOrder.TIMELINE -> stringResource(
                        R.string.ui_projects_order_timeline_meta,
                        shotCount,
                    )
                }
                val background by animateColorAsState(
                    targetValue = if (isSelected) {
                        ShotBoxPrimary.copy(alpha = 0.16f)
                    } else {
                        Color.Transparent
                    },
                    animationSpec = tween(durationMillis = 220),
                    label = "orderSegmentBackground",
                )
                val borderColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        ShotBoxPrimary.copy(alpha = 0.48f)
                    } else {
                        Color.Transparent
                    },
                    animationSpec = tween(durationMillis = 220),
                    label = "orderSegmentBorder",
                )
                val contentColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        ShotBoxPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = tween(durationMillis = 220),
                    label = "orderSegmentContent",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(10.dp))
                        .background(background)
                        .border(1.dp, borderColor, RoundedCornerShape(10.dp))
                        .semantics {
                            this.selected = isSelected
                            role = Role.Tab
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { if (!isSelected) onSelect(option) },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = contentColor,
                            maxLines = 1,
                        )
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.labelSmall.merge(MonoTextStyle),
                            color = contentColor.copy(alpha = 0.72f),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(ShotBoxDimens.Space8))
        AnimatedContent(
            targetState = selected,
            transitionSpec = {
                (fadeIn(tween(200)) + slideInVertically(tween(200)) { it / 3 }) togetherWith
                    (fadeOut(tween(120)) + slideOutVertically(tween(120)) { -it / 3 })
            },
            label = "orderHint",
        ) { mode ->
            Text(
                text = stringResource(
                    when (mode) {
                        ShotOrder.SCENE -> R.string.ui_projects_order_scene_hint
                        ShotOrder.TIMELINE -> R.string.ui_projects_order_timeline_hint
                    },
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Small horizontal marker used above the timeline list. */
@Composable
fun TimelineSectionHint(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(18.dp)
                .height(2.dp)
                .background(ShotBoxPrimary.copy(alpha = 0.7f), RoundedCornerShape(1.dp)),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = stringResource(R.string.ui_projects_timeline_flow_label),
            style = MaterialTheme.typography.labelSmall.merge(MonoTextStyle),
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
        )
    }
}