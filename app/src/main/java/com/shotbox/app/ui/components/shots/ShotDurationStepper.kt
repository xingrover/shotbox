package com.shotbox.app.ui.components.shots

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shotbox.app.R
import androidx.compose.ui.res.stringResource

/** − value + stepper, 1–60s, 48dp hit areas. */
@Composable
fun ShotDurationStepper(
    value: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    min: Int = 1,
    max: Int = 60,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .height(52.dp)
            .clip(shape)
            .background(colors.surfaceVariant)
            .border(1.dp, colors.outline, shape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StepperButton(
            enabled = value > min,
            contentDescription = stringResource(R.string.ui_shots_duration) + " −",
            onClick = { onValueChange((value - 1).coerceAtLeast(min)) },
        ) {
            Text(
                text = "−",
                color = if (value > min) colors.onSurface else colors.onSurfaceVariant.copy(alpha = 0.4f),
                fontSize = 22.sp,
                fontWeight = FontWeight.Light,
            )
        }
        Text(
            text = stringResource(R.string.ui_shots_duration_value, value),
            modifier = Modifier.weight(1f),
            color = colors.onSurface,
            fontFamily = ShotMono,
            fontSize = 17.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        StepperButton(
            enabled = value < max,
            contentDescription = stringResource(R.string.ui_shots_duration) + " +",
            onClick = { onValueChange((value + 1).coerceAtMost(max)) },
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = null,
                tint = if (value < max) colors.onSurface else colors.onSurfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun StepperButton(
    enabled: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(width = 48.dp, height = 52.dp)
            .semantics { this.contentDescription = contentDescription }
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
