package com.shotbox.app.ui.components.shots

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shotbox.app.R
import com.shotbox.app.ui.theme.ShotBoxDimens
import com.shotbox.app.ui.theme.ShotBoxDimens.Space12
import com.shotbox.app.ui.theme.ShotBoxDimens.Space16
import com.shotbox.app.ui.theme.ShotBoxDimens.Space8

/** Film-strip illustration from `ui_shots_film_strip`; decorative only. */
@Composable
fun FilmStripIllustration(
    modifier: Modifier = Modifier,
    height: Int = 64,
) {
    Image(
        painter = painterResource(R.drawable.ui_shots_film_strip),
        contentDescription = null,
        modifier = modifier
            .height(height.dp)
            .alpha(0.9f),
    )
}

/** Celebration card shown once every shot in the project is done. */
@Composable
fun ShootAllDoneCard(
    total: Int,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(
                        colors.secondary.copy(alpha = 0.14f),
                        colors.surface,
                    ),
                ),
            )
            .border(1.dp, colors.secondary.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .padding(horizontal = Space16, vertical = Space12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilmStripIllustration(height = 40)
        Spacer(Modifier.width(Space12))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = colors.secondary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.ui_shots_all_done_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.ui_shots_all_done_body, total),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

/** Inline empty state: filter produced no rows, or the project has no shots. */
@Composable
fun ShootEmptyState(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = ShotBoxDimens.Space24, vertical = ShotBoxDimens.Space32),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Box(
                modifier = Modifier.padding(horizontal = Space16, vertical = Space12),
                contentAlignment = Alignment.Center,
            ) {
                FilmStripIllustration(height = 48)
            }
        }
        Spacer(Modifier.height(Space16))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(Space8))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(Space8))
    }
}
