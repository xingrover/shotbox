package com.shotbox.app.ui.components.projects

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.shotbox.app.R
import com.shotbox.app.ui.theme.ShotBoxBrushes
import com.shotbox.app.ui.theme.ShotBoxOnSurfaceVariant
import com.shotbox.app.ui.theme.ShotBoxPrimary
import com.shotbox.app.ui.theme.ShotBoxPrimaryContainer
import com.shotbox.app.ui.theme.ShotBoxSecondary
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * The five cover swatches exposed by the "new project" sheet. Values come from
 * the cover palette; they are never used as UI accents.
 */
data class CoverSwatch(val color: Int, @StringRes val labelRes: Int)

val ProjectCoverPalette = listOf(
    CoverSwatch(0xFFE8A33A.toInt(), R.string.ui_projects_color_amber),
    CoverSwatch(0xFFD95F45.toInt(), R.string.ui_projects_color_brick),
    CoverSwatch(0xFF3F8C76.toInt(), R.string.ui_projects_color_pine),
    CoverSwatch(0xFF3F66C9.toInt(), R.string.ui_projects_color_night),
    CoverSwatch(0xFF7A64C4.toInt(), R.string.ui_projects_color_dusk),
)

private val Ink = Color(0xFF161513)
private val Paper = Color(0xFFFFFBF5)

/**
 * Full-bleed daylight poster cover, deterministic per project id.
 *
 * v1.6 replaces the dark "night room" art with a soft pastel poster: a wash of
 * the project colour, a paper-white sun and three hand-drawn compositions
 * (hills, skyline, studio arch). Title chips are ink-on-glass, so covers stay
 * readable in the light theme and when a custom photo is used.
 */
@Composable
fun ProjectCoverArt(
    coverColor: Int,
    seed: Long,
    modifier: Modifier = Modifier,
) {
    val base = Color(coverColor)
    Canvas(modifier) {
        val variant = (((seed % 3L) + 3L) % 3L).toInt()
        drawDaylightPoster(base, seed, variant)
    }
}

/**
 * Shared 16:9 cover renderer used by the project card, detail hero, cover
 * editor and the new-project preview.
 *
 * A custom [coverImageUri] fills the frame with CenterCrop; otherwise the
 * deterministic [ProjectCoverArt] generated from [seed] is shown. Callers add
 * their own glass chips and badges on top.
 */
@Composable
fun ProjectCoverLayer(
    coverColor: Int,
    coverImageUri: String?,
    seed: Long,
    modifier: Modifier = Modifier,
    imageContentDescription: String? = null,
) {
    Box(modifier) {
        ProjectCoverArt(
            coverColor = coverColor,
            seed = seed,
            modifier = Modifier.fillMaxSize(),
        )
        if (!coverImageUri.isNullOrBlank()) {
            AsyncImage(
                model = coverImageUri,
                contentDescription = imageContentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** Glass title chip laid over a cover: readable on pastel art and photos alike. */
@Composable
fun CoverTitleChip(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White.copy(alpha = 0.9f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        style = MaterialTheme.typography.labelMedium.copy(
            letterSpacing = 0.3.sp,
            fontWeight = FontWeight.SemiBold,
        ),
        color = Ink,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Programmatic paper stand-in for a missing reference frame. */
@Composable
fun ShotArtwork(
    coverColor: Int,
    seed: Long,
    modifier: Modifier = Modifier,
) {
    val base = Color(coverColor)
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas
        val random = Random((seed xor (seed ushr 32)).toInt())
        drawRect(
            Brush.verticalGradient(
                listOf(Color(0xFFF2F0EB), Color(0xFFE8E4DC)),
                startY = 0f,
                endY = h,
            ),
        )
        // A quiet tint of the project colour so empty frames still belong to it.
        val cx = w * (0.72f + random.nextFloat() * 0.12f)
        val cy = h * (0.24f + random.nextFloat() * 0.12f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(base.copy(alpha = 0.26f), Color.Transparent),
                center = Offset(cx, cy),
                radius = max(w, h) * 0.72f,
            ),
            radius = max(w, h) * 0.72f,
            center = Offset(cx, cy),
        )
        // Faint registration frame: reads as a placeholder slate, not an image.
        val inset = min(w, h) * 0.09f
        drawRoundRect(
            color = Ink.copy(alpha = 0.08f),
            topLeft = Offset(inset, inset),
            size = Size(w - inset * 2f, h - inset * 2f),
            cornerRadius = CornerRadius(10f),
            style = Stroke(width = max(1f, w * 0.002f)),
        )
        // Small warm marker dot.
        drawCircle(
            color = base.copy(alpha = 0.55f),
            radius = max(2f, min(w, h) * 0.018f),
            center = Offset(w - inset * 1.6f, h - inset * 1.6f),
        )
    }
}

private fun DrawScope.drawDaylightPoster(base: Color, seed: Long, variant: Int) {
    val w = size.width
    val h = size.height
    if (w <= 1f || h <= 1f) return
    val random = Random((seed xor (seed ushr 32)).toInt())

    // 1. Pastel wash of the project colour, light at the top.
    drawRect(
        Brush.linearGradient(
            colors = listOf(
                lerp(base, Paper, 0.66f),
                lerp(base, Paper, 0.44f),
                lerp(base, Paper, 0.2f),
            ),
            start = Offset(0f, 0f),
            end = Offset(w, h),
        ),
    )
    // 2. Soft glow.
    drawRect(
        Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.42f), Color.Transparent),
            center = Offset(w * 0.78f, h * 0.12f),
            radius = max(w, h) * 0.7f,
        ),
    )
    // 3. Paper-white sun.
    val sunCenter = Offset(
        w * (0.66f + random.nextFloat() * 0.18f),
        h * (0.2f + random.nextFloat() * 0.12f),
    )
    val sunRadius = min(w, h) * (0.13f + random.nextFloat() * 0.045f)
    drawCircle(color = Paper.copy(alpha = 0.82f), radius = sunRadius, center = sunCenter)

    when (variant) {
        0 -> drawHills(base, random)
        1 -> drawCity(base, random)
        else -> drawStudioArch(base, random)
    }

    // Subtle paper grain.
    if (w > 120f) {
        repeat(48) {
            drawCircle(
                color = Color.White.copy(alpha = 0.22f),
                radius = max(0.8f, w * 0.002f),
                center = Offset(random.nextFloat() * w, random.nextFloat() * h),
            )
        }
    }
}

private fun DrawScope.drawHills(base: Color, random: Random) {
    val w = size.width
    val h = size.height
    val horizon = h * 0.68f

    // Far ridge: slightly deeper pastel.
    val far = Path().apply {
        moveTo(0f, h)
        lineTo(0f, horizon)
        var x = 0f
        while (x < w) {
            val nextX = x + w * (0.22f + random.nextFloat() * 0.18f)
            quadraticBezierTo(
                (x + nextX) / 2f,
                horizon - h * (0.08f + random.nextFloat() * 0.12f),
                min(nextX, w),
                horizon + h * (random.nextFloat() * 0.06f),
            )
            x = nextX
        }
        lineTo(w, h)
        close()
    }
    drawPath(far, lerp(base, Paper, 0.12f).copy(alpha = 0.94f))

    // Near hill: the richest tone in the frame.
    val near = Path().apply {
        moveTo(0f, h)
        lineTo(0f, h * 0.82f)
        var x = 0f
        while (x < w) {
            val nextX = x + w * (0.26f + random.nextFloat() * 0.2f)
            quadraticBezierTo(
                (x + nextX) / 2f,
                h * (0.72f + random.nextFloat() * 0.1f),
                min(nextX, w),
                h * (0.82f + random.nextFloat() * 0.04f),
            )
            x = nextX
        }
        lineTo(w, h)
        close()
    }
    drawPath(near, lerp(base, Ink, 0.26f).copy(alpha = 0.94f))

    // Lonely figure on the crest.
    val figureX = w * (0.3f + random.nextFloat() * 0.22f)
    val feetY = h * 0.82f
    val figH = h * 0.16f
    drawCircle(Ink.copy(alpha = 0.86f), radius = figH * 0.16f, center = Offset(figureX, feetY - figH * 0.78f))
    drawRoundRect(
        color = Ink.copy(alpha = 0.86f),
        topLeft = Offset(figureX - figH * 0.17f, feetY - figH * 0.68f),
        size = Size(figH * 0.34f, figH * 0.68f),
        cornerRadius = CornerRadius(figH * 0.14f),
    )
    // Two birds.
    repeat(2) { index ->
        val bx = w * (0.22f + index * 0.1f + random.nextFloat() * 0.05f)
        val by = h * (0.26f + index * 0.07f)
        val wing = w * 0.028f
        drawArc(
            color = Ink.copy(alpha = 0.42f),
            startAngle = 200f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(bx - wing, by - wing * 0.5f),
            size = Size(wing * 2f, wing),
            style = Stroke(width = max(1.2f, w * 0.004f)),
        )
    }
}

private fun DrawScope.drawCity(base: Color, random: Random) {
    val w = size.width
    val h = size.height
    val ground = h * 0.86f

    // Back row.
    var x = -w * 0.02f
    while (x < w) {
        val bw = w * (0.09f + random.nextFloat() * 0.09f)
        val bh = h * (0.2f + random.nextFloat() * 0.28f)
        val top = h * 0.78f - bh
        drawRoundRect(
            color = lerp(base, Paper, 0.3f).copy(alpha = 0.9f),
            topLeft = Offset(x, top),
            size = Size(bw, h - top),
            cornerRadius = CornerRadius(bw * 0.16f),
        )
        x += bw + w * 0.02f
    }

    // Front row with paper windows.
    x = -w * 0.04f
    while (x < w) {
        val bw = w * (0.1f + random.nextFloat() * 0.12f)
        val bh = h * (0.16f + random.nextFloat() * 0.3f)
        val top = ground - bh
        val tone = lerp(base, Ink, 0.14f + random.nextFloat() * 0.14f)
        drawRoundRect(
            color = tone.copy(alpha = 0.94f),
            topLeft = Offset(x, top),
            size = Size(bw, bh + 2f),
            cornerRadius = CornerRadius(bw * 0.12f),
        )
        val cols = max(1, (bw / (w * 0.035f)).toInt())
        val rows = max(1, (bh / (h * 0.085f)).toInt())
        for (c in 0 until cols) {
            for (r in 0 until rows) {
                if (random.nextFloat() > 0.55f) continue
                drawRoundRect(
                    color = Paper.copy(alpha = 0.55f),
                    topLeft = Offset(
                        x + bw * (0.18f + c * (0.64f / cols)),
                        top + bh * (0.16f + r * (0.62f / rows)),
                    ),
                    size = Size(max(2f, bw * 0.09f), max(2f, bh * 0.05f)),
                    cornerRadius = CornerRadius(2f),
                )
            }
        }
        x += bw + w * 0.012f
    }

    // Ground line + reflection strokes.
    drawRect(Ink.copy(alpha = 0.78f), Offset(0f, ground), Size(w, max(2f, h * 0.012f)))
    repeat(5) { index ->
        val y = ground + h * (0.03f + index * 0.026f)
        val startX = w * (0.1f + random.nextFloat() * 0.3f)
        drawLine(
            color = Paper.copy(alpha = 0.36f),
            start = Offset(startX, y),
            end = Offset(startX + w * (0.18f + random.nextFloat() * 0.26f), y),
            strokeWidth = max(1.2f, h * 0.008f),
        )
    }
}

private fun DrawScope.drawStudioArch(base: Color, random: Random) {
    val w = size.width
    val h = size.height

    // Big arch window on the left.
    val archLeft = w * 0.12f
    val archTop = h * 0.14f
    val archWidth = w * 0.38f
    val archBottom = h * 0.86f
    val archPath = Path().apply {
        addRoundRect(
            androidx.compose.ui.geometry.RoundRect(
                Rect(archLeft, archTop, archLeft + archWidth, archBottom),
                topLeft = CornerRadius(archWidth / 2f),
                topRight = CornerRadius(archWidth / 2f),
                bottomLeft = CornerRadius(8f),
                bottomRight = CornerRadius(8f),
            ),
        )
    }
    drawPath(
        path = archPath,
        brush = Brush.verticalGradient(
            colors = listOf(Paper.copy(alpha = 0.85f), lerp(base, Ink, 0.18f).copy(alpha = 0.82f)),
            startY = archTop,
            endY = archBottom,
        ),
    )
    drawPath(path = archPath, color = Ink.copy(alpha = 0.1f), style = Stroke(width = max(1.5f, w * 0.004f)))

    // Floor line.
    val floorY = h * 0.86f
    drawLine(
        color = Ink.copy(alpha = 0.55f),
        start = Offset(w * 0.06f, floorY),
        end = Offset(w * 0.94f, floorY),
        strokeWidth = max(2f, h * 0.012f),
    )

    // Side table and a vase with two leaves.
    val tableX = w * 0.58f
    val tableTop = h * 0.62f
    drawRoundRect(
        color = Ink.copy(alpha = 0.82f),
        topLeft = Offset(tableX, tableTop),
        size = Size(w * 0.3f, h * 0.026f),
        cornerRadius = CornerRadius(h * 0.012f),
    )
    drawRect(
        color = Ink.copy(alpha = 0.82f),
        topLeft = Offset(tableX + w * 0.035f, tableTop + h * 0.02f),
        size = Size(w * 0.02f, h * 0.24f),
    )
    drawRect(
        color = Ink.copy(alpha = 0.82f),
        topLeft = Offset(tableX + w * 0.24f, tableTop + h * 0.02f),
        size = Size(w * 0.02f, h * 0.24f),
    )
    val vaseX = tableX + w * (0.12f + random.nextFloat() * 0.05f)
    val vaseW = w * 0.06f
    drawRoundRect(
        color = lerp(base, Ink, 0.3f),
        topLeft = Offset(vaseX, tableTop - h * 0.1f),
        size = Size(vaseW, h * 0.1f),
        cornerRadius = CornerRadius(vaseW * 0.4f),
    )
    val stemTop = tableTop - h * 0.22f
    drawLine(
        color = Ink.copy(alpha = 0.7f),
        start = Offset(vaseX + vaseW / 2f, tableTop - h * 0.1f),
        end = Offset(vaseX + vaseW / 2f, stemTop),
        strokeWidth = max(1.5f, w * 0.0045f),
    )
    drawOval(
        color = lerp(base, Ink, 0.16f),
        topLeft = Offset(vaseX + vaseW * 0.55f, stemTop - h * 0.01f),
        size = Size(w * 0.075f, h * 0.05f),
    )
    drawOval(
        color = lerp(base, Ink, 0.1f),
        topLeft = Offset(vaseX - w * 0.035f, stemTop + h * 0.035f),
        size = Size(w * 0.07f, h * 0.045f),
    )
}

/** Brand mark: vermilion gradient tile with a white clapperboard glyph. */
@Composable
fun BrandClapperLogo(modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .size(46.dp)
            .shadow(8.dp, shape, ambientColor = Color.Black.copy(alpha = 0.18f), spotColor = Color.Black.copy(alpha = 0.22f))
            .clip(shape)
            .background(ShotBoxBrushes.Amber)
            .border(1.dp, Color.White.copy(alpha = 0.3f), shape),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(25.dp)) {
            val glyph = Color.White
            val cut = Color(0xFFF05523)
            val w = size.width
            val h = size.height
            rotate(-14f, pivot = Offset(w * 0.14f, h * 0.36f)) {
                drawRoundRect(
                    color = glyph,
                    topLeft = Offset(w * 0.12f, h * 0.19f),
                    size = Size(w * 0.76f, h * 0.16f),
                    cornerRadius = CornerRadius(h * 0.03f),
                )
                for (index in 0..2) {
                    drawRect(
                        color = cut,
                        topLeft = Offset(w * (0.2f + index * 0.21f), h * 0.2f),
                        size = Size(w * 0.055f, h * 0.13f),
                    )
                }
            }
            drawRoundRect(
                color = glyph,
                topLeft = Offset(w * 0.12f, h * 0.42f),
                size = Size(w * 0.76f, h * 0.4f),
                cornerRadius = CornerRadius(h * 0.04f),
            )
            for (index in 0..2) {
                drawRect(
                    color = cut,
                    topLeft = Offset(w * (0.2f + index * 0.21f), h * 0.42f),
                    size = Size(w * 0.055f, h * 0.09f),
                )
            }
        }
    }
}

/** 4dp clapper stripe used at the left of a scene header. */
@Composable
fun ClapperStripe(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        drawRoundRect(
            color = ShotBoxPrimaryContainer,
            cornerRadius = CornerRadius(2.dp.toPx()),
        )
        clipRect {
            rotate(45f) {
                var x = -size.height
                val stripeWidth = 2.5.dp.toPx()
                while (x < size.width + size.height) {
                    drawRect(
                        color = ShotBoxPrimary,
                        topLeft = Offset(x, -size.height),
                        size = Size(stripeWidth, size.height * 3f),
                    )
                    x += 6.dp.toPx()
                }
            }
        }
    }
}

/** Small diagonal-striped tag overlaid on a cover (ink slate + orange stripes). */
@Composable
fun CoverClapperStrip(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        clipRect {
            drawRoundRect(Color(0xFF161513), cornerRadius = CornerRadius(size.height / 2f))
            rotate(-18f, pivot = Offset(0f, 0f)) {
                var x = -size.height
                val stripeWidth = 4.dp.toPx()
                while (x < size.width + size.height) {
                    drawRect(
                        color = ShotBoxPrimary,
                        topLeft = Offset(x, 0f),
                        size = Size(stripeWidth, size.height * 2f),
                    )
                    x += stripeWidth * 2.4f
                }
            }
        }
    }
}

/** Viewfinder corner brackets for cover previews. */
@Composable
fun ViewfinderCorners(
    modifier: Modifier = Modifier,
    color: Color = Color.White.copy(alpha = 0.6f),
    length: Dp = 12.dp,
    strokeWidth: Dp = 1.dp,
) {
    Canvas(modifier) {
        val inset = 7.dp.toPx()
        val len = length.toPx()
        val stroke = strokeWidth.toPx()
        val left = inset
        val top = inset
        val right = size.width - inset
        val bottom = size.height - inset
        drawLine(color, Offset(left, top), Offset(left + len, top), stroke)
        drawLine(color, Offset(left, top), Offset(left, top + len), stroke)
        drawLine(color, Offset(right, top), Offset(right - len, top), stroke)
        drawLine(color, Offset(right, top), Offset(right, top + len), stroke)
        drawLine(color, Offset(left, bottom), Offset(left + len, bottom), stroke)
        drawLine(color, Offset(left, bottom), Offset(left, bottom - len), stroke)
        drawLine(color, Offset(right, bottom), Offset(right - len, bottom), stroke)
        drawLine(color, Offset(right, bottom), Offset(right, bottom - len), stroke)
    }
}

/** Tiny clock glyph used in the scene metadata row. */
@Composable
fun ClockGlyph(
    modifier: Modifier = Modifier,
    color: Color = ShotBoxOnSurfaceVariant,
) {
    Canvas(modifier) {
        val stroke = 1.2.dp.toPx()
        val radius = size.minDimension / 2f - stroke
        drawCircle(
            color = color,
            radius = radius,
            center = center,
            style = Stroke(width = stroke),
        )
        drawLine(
            color = color,
            start = center,
            end = Offset(center.x, center.y - radius * 0.55f),
            strokeWidth = stroke,
        )
        drawLine(
            color = color,
            start = center,
            end = Offset(center.x + radius * 0.45f, center.y),
            strokeWidth = stroke,
        )
    }
}

/** Line-art clapper illustration for empty states. */
@Composable
fun ClapperIllustration(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.5.dp.toPx())
        val line = ShotBoxPrimary.copy(alpha = 0.8f)
        val fill = ShotBoxPrimary.copy(alpha = 0.1f)
        val secondaryLine = Ink.copy(alpha = 0.16f)

        drawCircle(fill, radius = min(w, h) * 0.44f, center = Offset(w / 2f, h / 2f))

        // top flap
        rotate(-12f, pivot = Offset(w * 0.18f, h * 0.44f)) {
            val flap = Rect(
                offset = Offset(w * 0.16f, h * 0.24f),
                size = Size(w * 0.68f, h * 0.12f),
            )
            drawRoundRect(
                color = fill,
                topLeft = flap.topLeft,
                size = flap.size,
                cornerRadius = CornerRadius(h * 0.03f),
            )
            drawRoundRect(
                color = line,
                topLeft = flap.topLeft,
                size = flap.size,
                cornerRadius = CornerRadius(h * 0.03f),
                style = stroke,
            )
            for (index in 0..3) {
                val x = flap.left + flap.width * (0.12f + index * 0.2f)
                drawLine(
                    color = line,
                    start = Offset(x, flap.top),
                    end = Offset(x + flap.width * 0.07f, flap.bottom),
                    strokeWidth = 1.dp.toPx(),
                )
            }
        }

        // board
        drawRoundRect(
            color = fill,
            topLeft = Offset(w * 0.16f, h * 0.47f),
            size = Size(w * 0.68f, h * 0.29f),
            cornerRadius = CornerRadius(h * 0.04f),
        )
        drawRoundRect(
            color = line,
            topLeft = Offset(w * 0.16f, h * 0.47f),
            size = Size(w * 0.68f, h * 0.29f),
            cornerRadius = CornerRadius(h * 0.04f),
            style = stroke,
        )
        drawLine(
            color = secondaryLine,
            start = Offset(w * 0.22f, h * 0.59f),
            end = Offset(w * 0.48f, h * 0.59f),
            strokeWidth = 1.dp.toPx(),
        )
        drawLine(
            color = secondaryLine,
            start = Offset(w * 0.22f, h * 0.64f),
            end = Offset(w * 0.42f, h * 0.64f),
            strokeWidth = 1.dp.toPx(),
        )
        drawCircle(ShotBoxSecondary.copy(alpha = 0.65f), radius = h * 0.018f, center = Offset(w * 0.72f, h * 0.66f))

        // sprocket holes
        val holes = 8
        val holeWidth = w * 0.045f
        val holeHeight = h * 0.038f
        val startX = (w - (holeWidth * holes + w * 0.018f * (holes - 1))) / 2f
        for (index in 0 until holes) {
            drawRoundRect(
                color = secondaryLine,
                topLeft = Offset(startX + index * (holeWidth + w * 0.018f), h * 0.84f),
                size = Size(holeWidth, holeHeight),
                cornerRadius = CornerRadius(holeHeight / 2f),
            )
        }
    }
}