package com.shotbox.app.ui.components.shots

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImagePainter
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import coil.request.ImageRequest
import com.shotbox.app.ui.theme.ShotBoxPrimary
import com.shotbox.app.ui.theme.ShotBoxSecondary
import kotlin.math.max
import kotlin.random.Random

/**
 * Shot reference artwork: the real image when available, otherwise a
 * deterministic, filmic procedural frame so every shot still reads as a frame.
 */
@Composable
fun ShotArtwork(
    imageUri: String?,
    seed: Int,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    label: String? = null,
    labelSize: TextUnit = 28.sp,
) {
    if (imageUri.isNullOrBlank()) {
        CinematicArtwork(seed = seed, modifier = modifier, label = label, labelSize = labelSize)
        return
    }
    val context = LocalContext.current
    SubcomposeAsyncImage(
        model = ImageRequest.Builder(context)
            .data(imageUri)
            .allowHardware(false)
            .crossfade(180)
            .build(),
        contentDescription = null,
        contentScale = contentScale,
        modifier = modifier,
    ) {
        if (painter.state is AsyncImagePainter.State.Success) {
            SubcomposeAsyncImageContent()
        } else {
            CinematicArtwork(
                seed = seed,
                modifier = Modifier.fillMaxSize(),
                label = label,
                labelSize = labelSize,
            )
        }
    }
}

/** Procedural "dark room + amber practical + blue window" frame. */
@Composable
fun CinematicArtwork(
    seed: Int,
    modifier: Modifier = Modifier,
    label: String? = null,
    labelSize: TextUnit = 28.sp,
) {
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) { drawCinematicFrame(seed) }
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                modifier = Modifier.align(Alignment.Center),
                color = Color.White.copy(alpha = 0.13f),
                fontFamily = ShotMono,
                fontWeight = FontWeight.SemiBold,
                fontSize = labelSize,
                letterSpacing = 2.sp,
            )
        }
    }
}

private fun DrawScope.drawCinematicFrame(seed: Int) {
    val w = size.width
    val h = size.height
    if (w <= 1f || h <= 1f) return

    val rnd = Random(seed)
    val horizon = h * (0.56f + rnd.nextFloat() * 0.05f)
    val amber = ShotBoxPrimary
    val teal = ShotBoxSecondary
    val ink = Color(0xFF06070A)

    // Base: warm charcoal, never pure black.
    drawRect(
        Brush.verticalGradient(
            colors = listOf(Color(0xFF0E1219), Color(0xFF0A0C11), Color(0xFF07080B)),
            startY = 0f,
            endY = h,
        ),
    )
    // Practical light haze.
    drawRect(
        Brush.radialGradient(
            colors = listOf(amber.copy(alpha = 0.20f), Color.Transparent),
            center = Offset(w * 0.5f, horizon - h * 0.08f),
            radius = w * 0.66f,
        ),
    )
    drawRect(
        Brush.radialGradient(
            colors = listOf(teal.copy(alpha = 0.10f), Color.Transparent),
            center = Offset(w * 0.86f, h * 0.42f),
            radius = w * 0.46f,
        ),
    )

    // Ceiling beams crossing toward the vanishing point.
    drawLine(
        color = amber.copy(alpha = 0.16f),
        start = Offset(-w * 0.05f, h * 0.10f),
        end = Offset(w * 1.05f, h * 0.46f),
        strokeWidth = max(2f, w * 0.012f),
    )
    drawLine(
        color = amber.copy(alpha = 0.09f),
        start = Offset(w * 1.02f, h * 0.06f),
        end = Offset(-w * 0.02f, h * 0.44f),
        strokeWidth = max(1.5f, w * 0.006f),
    )

    // Left wall ribs.
    val rib = Color.White.copy(alpha = 0.05f)
    for (i in 0..4) {
        val x = w * (0.05f + i * 0.07f)
        drawLine(
            color = rib,
            start = Offset(x, horizon),
            end = Offset(x - w * 0.035f, h),
            strokeWidth = 1f,
        )
    }

    // Right-side window block.
    val winLeft = w * 0.68f
    val winTop = h * 0.29f
    val winW = w * 0.26f
    val winH = h * 0.30f
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                teal.copy(alpha = 0.30f),
                teal.copy(alpha = 0.07f),
                Color.Transparent,
            ),
            startY = winTop,
            endY = winTop + winH,
        ),
        topLeft = Offset(winLeft, winTop),
        size = Size(winW, winH),
    )
    for (i in 0..3) {
        val x = winLeft + winW * i / 3f
        drawLine(
            color = Color(0xFF090F15),
            start = Offset(x, winTop),
            end = Offset(x, winTop + winH),
            strokeWidth = max(1.5f, w * 0.005f),
        )
    }
    drawRect(
        color = teal.copy(alpha = 0.16f),
        topLeft = Offset(winLeft, winTop),
        size = Size(winW, winH),
        style = Stroke(width = 1f),
    )

    // Horizon + light pool on the floor.
    drawLine(
        color = amber.copy(alpha = 0.12f),
        start = Offset(0f, horizon),
        end = Offset(w, horizon),
        strokeWidth = 1f,
    )
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(amber.copy(alpha = 0.13f), Color.Transparent),
            center = Offset(w * 0.48f, horizon + h * 0.18f),
            radius = w * 0.42f,
        ),
        topLeft = Offset(w * 0.16f, horizon - h * 0.02f),
        size = Size(w * 0.64f, h * 0.42f),
    )

    // Standing silhouette with a rim light.
    val cx = w * (0.40f + rnd.nextFloat() * 0.16f)
    val feet = horizon + h * 0.20f
    val figureH = h * 0.34f
    val shoulder = feet - figureH * 0.78f
    val headR = figureH * 0.10f
    val headY = shoulder - headR * 1.15f
    drawCircle(ink, radius = headR * 1.02f, center = Offset(cx, headY))
    drawCircle(
        color = amber.copy(alpha = 0.22f),
        radius = headR * 1.08f,
        center = Offset(cx, headY),
        style = Stroke(width = max(1f, headR * 0.12f)),
    )
    val body = Path().apply {
        moveTo(cx - figureH * 0.15f, shoulder)
        lineTo(cx + figureH * 0.15f, shoulder)
        lineTo(cx + figureH * 0.19f, feet)
        lineTo(cx + figureH * 0.04f, feet)
        lineTo(cx, feet - figureH * 0.30f)
        lineTo(cx - figureH * 0.04f, feet)
        lineTo(cx - figureH * 0.19f, feet)
        close()
    }
    drawPath(body, ink)

    // Vignette.
    drawRect(
        Brush.radialGradient(
            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)),
            center = Offset(w * 0.5f, h * 0.5f),
            radius = max(w, h) * 0.78f,
        ),
    )

    // Static grain, only meaningful at larger sizes.
    if (w > 120f) {
        repeat(90) {
            drawCircle(
                color = Color.White.copy(alpha = 0.02f),
                radius = max(0.6f, w * 0.0016f),
                center = Offset(rnd.nextFloat() * w, rnd.nextFloat() * h),
            )
        }
    }
}
