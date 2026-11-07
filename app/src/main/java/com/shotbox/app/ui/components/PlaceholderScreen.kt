package com.shotbox.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.shotbox.app.R
import com.shotbox.app.ui.theme.ShotBoxDimens

/**
 * Shared placeholder shell. Real pages replace the body but keep the same
 * top-level route and ViewModel contract.
 */
@Composable
fun PlaceholderScreen(
    title: String,
    message: String,
    onBack: (() -> Unit)?,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    Scaffold(
        topBar = { ShotBoxTopBar(title = title, onBack = onBack) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(
                    horizontal = ShotBoxDimens.ScreenHorizontal,
                    vertical = ShotBoxDimens.Space32,
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                shape = ShotBoxDimens.Radius24,
            ) {
                Text(
                    text = stringResource(R.string.scaffold_badge),
                    modifier = Modifier.padding(
                        horizontal = ShotBoxDimens.Space12,
                        vertical = ShotBoxDimens.Space4,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                text = message,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = ShotBoxDimens.Space16),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            content()
        }
    }
}
