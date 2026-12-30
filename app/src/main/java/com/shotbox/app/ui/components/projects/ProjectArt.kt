package com.shotbox.app.ui.components.projects

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.border
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.shotbox.app.R
import com.shotbox.app.ui.theme.ShotBoxBrushes
import com.shotbox.app.ui.theme.ShotBoxPrimary
import com.shotbox.app.ui.theme.ShotBoxSecondary
import com.shotbox.app.ui.theme.ShotBoxSurfaceVariant
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * The five cover swatches exposed by the "new project" sheet. Values come from
 * the frozen DESIGN.md cover palette; they are never used as UI accents.
 */
data class CoverSwatch(val color: Int, @StringRes val labelRes: Int)

val ProjectCoverPalette = listOf(
    CoverSwatch(0xFFE4A951.toInt(), R.string.ui_projects_color_amber),
    CoverSwatch(0xFFC9644B.toInt(), R.string.ui_projects_color_brick),
    CoverSwatch(0xFF4F7F6C.toInt(), R.string.ui_projects_color_pine),
    CoverSwatch(0xFF46648F.toInt(), R.string.ui_projects_color_night),
    CoverSwatch(0xFF7C6396.toInt(), R.string.ui_projects_color_dusk),
)

private val Ink = Color(0xFF090A0D)
private val InkDeep = Color(0xFF05060A)

/** Full-bleed cinematic cover art, deterministic per project id. */
@Composable
fun ProjectCoverArt(
    coverColor: Int,
    seed: Long,
    modifier: Modifier = Modifier,
) {
    val base = Color(coverColor)
    Canvas(modifier) {
        val variant = if (seed % 2L == 0L) 0 else 1
        drawCinematicFrame(base, seed, variant)
        drawRect(
            Brush.verticalGradient(
                0f to Color.Black.copy(alpha = 0.24f),
                0.42f to Color.Transparent,
                1f to Color.Black.copy(alpha = 0.72f),
            ),
        )
        // very faint rule-of-thirds guides for the "viewfinder" feel
        val guide = Color.White.copy(alpha = 0.035f)
        drawLine(guide, Offset(size.width / 3f, 0f), Offset(size.width / 3f, size.height), 1f)
        drawLine(guide, Offset(size.width * 2f / 3f, 0f), Offset(size.width * 2f / 3f, size.height), 1f)
    }
}

/**
 * Shared 16:9 cover renderer used by the project card, detail hero, cover
 * editor and the new-project preview.
 *
 * A custom [coverImageUri] always fills the frame with CenterCrop; otherwise the
 * deterministic [ProjectCoverArt] generated from [seed] is shown. The scrim and
 * the clapper stripe are part of the cover language, so every entry point looks
 * identical. Callers only add their own badges/labels on top.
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
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.22f),
                        0.42f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.72f),
                    ),
                ),
        )
        CoverClapperStrip(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 14.dp)
                .width(74.dp)
                .height(6.dp),
        )
    }
}

/** Programmatic stand-in for a missing reference frame. */
@Composable
fun ShotArtwork(
    coverColor: Int,
    seed: Long,
    modifier: Modifier = Modifier,
) {
    val base = Color(coverColor)
    Canvas(modifier) {
        val variant = ((seed % 3L) + 3L).toInt() % 3
        drawCinematicFrame(base, seed, variant)
        drawRect(
            Brush.verticalGradient(
                0f to Color.Black.copy(alpha = 0.18f),
                0.5f to Color.Transparent,
                1f to Color.Black.copy(alpha = 0.62f),
            ),
        )
    }
}

private fun DrawScope.drawCinematicFrame(base: Color, seed: Long, variant: Int) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return
    val random = Random((seed xor (seed ushr 32)).toInt())

    val skyTop = lerp(base, InkDeep, 0.22f)
    val skyMid = lerp(base, Ink, 0.58f)
    drawRect(
        Brush.verticalGradient(listOf(skyTop, skyMid, InkDeep), startY = 0f, endY = h),
    )

    if (variant != 2) {
        val sunCenter = Offset(
            w * (0.56f + random.nextFloat() * 0.3f),
            h * (0.16f + random.nextFloat() * 0.16f),
        )
        val sunRadius = min(w, h) * (0.05f + random.nextFloat() * 0.035f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(ShotBoxPrimary.copy(alpha = 0.32f), Color.Transparent),
                center = sunCenter,
                radius = sunRadius * 5f,
            ),
            radius = sunRadius * 5f,
            center = sunCenter,
        )
        drawCircle(
            color = Color(0xFFF7E4BB).copy(alpha = 0.86f),
            radius = sunRadius,
            center = sunCenter,
        )
    }

    when (variant) {
        0 -> drawSkyline(base, random)
        1 -> drawRidge(base, random)
        else -> drawInterior(base, random)
    }

    // Film grain: sparse horizontal specks, static and cheap.
    val grain = Color.White.copy(alpha = 0.02f)
    var i = 0
    while (i < 16) {
        val y = (i + 0.5f) / 16f * h
        drawRect(grain, Offset(0f, y), Size(w, max(1f, h * 0.0035f)))
        i++
    }

    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.5f)),
            center = Offset(w / 2f, h / 2f),
            radius = max(w, h) * 0.72f,
        ),
    )
}

private fun DrawScope.drawSkyline(base: Color, random: Random) {
    val w = size.width
    val h = size.height
    val horizon = h * 0.74f
    drawRect(InkDeep.copy(alpha = 0.6f), Offset(0f, horizon), Size(w, h - horizon))

    var x = -w * 0.03f
    while (x < w) {
        val buildingWidth = w * (0.055f + random.nextFloat() * 0.1f)
        val buildingHeight = h * (0.12f + random.nextFloat() * 0.36f)
        val top = horizon - buildingHeight
        val buildingColor = lerp(base, Color.Black, 0.82f).copy(alpha = 0.96f)
        drawRect(buildingColor, Offset(x, top), Size(buildingWidth, buildingHeight + 2f))

        if (random.nextFloat() > 0.82f) {
            drawLine(
                color = buildingColor,
                start = Offset(x + buildingWidth * 0.5f, top),
                end = Offset(x + buildingWidth * 0.5f, top - h * (0.03f + random.nextFloat() * 0.04f)),
                strokeWidth = max(1f, w * 0.0018f),
            )
        }

        val cols = max(1, (buildingWidth / (w * 0.016f)).toInt())
        val rows = max(1, (buildingHeight / (h * 0.055f)).toInt())
        for (c in 0 until cols) {
            for (r in 0 until rows) {
                if (random.nextFloat() > 0.6f) continue
                val windowX = x + buildingWidth * (0.14f + c * (0.72f / cols))
                val windowY = top + buildingHeight * (0.12f + r * (0.7f / rows))
                val warm = random.nextFloat()
                val windowColor = when {
                    warm > 0.74f -> ShotBoxPrimary.copy(alpha = 0.72f)
                    warm > 0.46f -> ShotBoxSecondary.copy(alpha = 0.4f)
                    else -> Color(0xFFDDE3EA).copy(alpha = 0.2f)
                }
                drawRect(
                    windowColor,
                    Offset(windowX, windowY),
                    Size(
                        max(1f, buildingWidth * 0.045f),
                        max(1f, buildingHeight * 0.022f),
                    ),
                )
            }
        }
        x += buildingWidth + w * (0.008f + random.nextFloat() * 0.018f)
    }

    // Foreground railing and a lonely silhouette.
    val railY = h * 0.88f
    drawLine(
        color = InkDeep.copy(alpha = 0.92f),
        start = Offset(0f, railY),
        end = Offset(w, railY),
        strokeWidth = max(1.5f, h * 0.011f),
    )
    val figureX = w * (0.3f + random.nextFloat() * 0.24f)
    drawCircle(InkDeep, radius = h * 0.028f, center = Offset(figureX, railY - h * 0.062f))
    drawRoundRect(
        color = InkDeep,
        topLeft = Offset(figureX - h * 0.027f, railY - h * 0.052f),
        size = Size(h * 0.054f, h * 0.095f),
        cornerRadius = CornerRadius(h * 0.018f),
    )
}

private fun DrawScope.drawRidge(base: Color, random: Random) {
    val w = size.width
    val h = size.height
    val horizon = h * 0.7f

    val farPath = Path().apply {
        moveTo(0f, horizon)
        lineTo(0f, horizon - h * 0.02f)
        var x = 0f
        while (x < w) {
            val nextX = x + w * (0.1f + random.nextFloat() * 0.16f)
            val peakY = h * (horizon / h - 0.07f - random.nextFloat() * 0.16f)
            quadraticBezierTo(
                (x + nextX) / 2f,
                peakY,
                min(nextX, w),
                h * (horizon / h - 0.02f - random.nextFloat() * 0.05f),
            )
            x = nextX
        }
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    drawPath(farPath, lerp(base, InkDeep, 0.66f).copy(alpha = 0.88f))

    val nearPath = Path().apply {
        moveTo(0f, h * 0.86f)
        var x = 0f
        while (x < w) {
            val nextX = x + w * (0.16f + random.nextFloat() * 0.18f)
            quadraticBezierTo(
                (x + nextX) / 2f,
                h * (0.78f + random.nextFloat() * 0.1f),
                min(nextX, w),
                h * (0.86f + random.nextFloat() * 0.03f),
            )
            x = nextX
        }
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    drawPath(nearPath, InkDeep.copy(alpha = 0.94f))

    val figureX = w * (0.5f + random.nextFloat() * 0.16f)
    drawCircle(InkDeep, radius = h * 0.03f, center = Offset(figureX, h * 0.78f))
    drawRoundRect(
        color = InkDeep,
        topLeft = Offset(figureX - h * 0.028f, h * 0.805f),
        size = Size(h * 0.056f, h * 0.105f),
        cornerRadius = CornerRadius(h * 0.02f),
    )
}

private fun DrawScope.drawInterior(base: Color, random: Random) {
    val w = size.width
    val h = size.height
    drawRect(
        Brush.verticalGradient(
            listOf(lerp(base, InkDeep, 0.52f), InkDeep),
            startY = 0f,
            endY = h,
        ),
    )

    val windowLeft = w * 0.12f
    val windowTop = h * 0.16f
    val windowWidth = w * 0.34f
    val windowHeight = h * 0.44f
    drawRect(
        color = Color(0xFF10131A),
        topLeft = Offset(windowLeft - 2f, windowTop - 2f),
        size = Size(windowWidth + 4f, windowHeight + 4f),
    )
    drawRect(
        brush = Brush.verticalGradient(
            listOf(
                ShotBoxPrimary.copy(alpha = 0.55f),
                Color(0xFF8AA6C8).copy(alpha = 0.22f),
            ),
            startY = windowTop,
            endY = windowTop + windowHeight,
        ),
        topLeft = Offset(windowLeft, windowTop),
        size = Size(windowWidth, windowHeight),
    )
    val frameColor = InkDeep
    drawRect(
        frameColor,
        Offset(windowLeft + windowWidth / 2f - 1.5f, windowTop),
        Size(3f, windowHeight),
    )
    drawRect(
        frameColor,
        Offset(windowLeft, windowTop + windowHeight / 2f - 1.5f),
        Size(windowWidth, 3f),
    )

    val shaft = Path().apply {
        moveTo(windowLeft + windowWidth * 0.12f, windowTop + windowHeight)
        lineTo(windowLeft + windowWidth * 0.98f, windowTop + windowHeight)
        lineTo(w * 0.94f, h)
        lineTo(w * 0.4f, h)
        close()
    }
    drawPath(
        path = shaft,
        brush = Brush.linearGradient(
            colors = listOf(ShotBoxPrimary.copy(alpha = 0.14f), Color.Transparent),
            start = Offset(windowLeft, windowTop),
            end = Offset(w * 0.8f, h),
        ),
    )

    // A low table and a seated silhouette.
    val tableY = h * 0.84f
    drawRoundRect(
        color = InkDeep.copy(alpha = 0.9f),
        topLeft = Offset(w * 0.46f, tableY),
        size = Size(w * 0.4f, h * 0.05f),
        cornerRadius = CornerRadius(h * 0.012f),
    )
    val figureX = w * (0.6f + random.nextFloat() * 0.05f)
    drawCircle(InkDeep, radius = h * 0.052f, center = Offset(figureX, tableY - h * 0.24f))
    drawRoundRect(
        color = InkDeep,
        topLeft = Offset(figureX - w * 0.06f, tableY - h * 0.19f),
        size = Size(w * 0.12f, h * 0.19f),
        cornerRadius = CornerRadius(w * 0.03f),
    )
}

/** Brand mark: amber gradient tile with a clapperboard glyph drawn on Canvas. */
@Composable
fun BrandClapperLogo(modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .size(46.dp)
            .shadow(8.dp, shape, ambientColor = Color.Black.copy(alpha = 0.5f))
            .clip(shape)
            .background(ShotBoxBrushes.Amber)
            .border(1.dp, Color.White.copy(alpha = 0.18f), shape),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(25.dp)) {
            val glyph = Color(0xFF1A1200)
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
                        color = ShotBoxPrimary,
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
                    color = ShotBoxPrimary,
                    topLeft = Offset(w * (0.2f + index * 0.21f), h * 0.42f),
                    size = Size(w * 0.055f, h * 0.09f),
                )
            }
        }
    }
}

/** 4dp amber clapper stripe used at the left of a scene header. */
@Composable
fun ClapperStripe(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        drawRoundRect(
            color = ShotBoxSurfaceVariant,
            cornerRadius = CornerRadius(2.dp.toPx()),
        )
        clipRect {
            rotate(45f) {
                var x = -size.height
                val stripeWidth = 2.5.dp.toPx()
                while (x < size.width + size.height) {
                    drawRect(
                        color = ShotBoxPrimary.copy(alpha = 0.72f),
                        topLeft = Offset(x, -size.height),
                        size = Size(stripeWidth, size.height * 3f),
                    )
                    x += 6.dp.toPx()
                }
            }
        }
    }
}

/** Small diagonal-striped tag overlaid on the top-left of a cover. */
@Composable
fun CoverClapperStrip(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        clipRect {
            drawRect(Color(0xFF111318).copy(alpha = 0.9f))
            rotate(-18f, pivot = Offset(0f, 0f)) {
                var x = -size.height
                val stripeWidth = 5.dp.toPx()
                while (x < size.width + size.height) {
                    drawRect(
                        color = ShotBoxPrimary,
                        topLeft = Offset(x, 0f),
                        size = Size(stripeWidth, size.height * 2f),
                    )
                    x += stripeWidth * 2f
                }
            }
        }
    }
}

/** Viewfinder corner brackets for the detail hero preview. */
@Composable
fun ViewfinderCorners(
    modifier: Modifier = Modifier,
    color: Color = Color.White.copy(alpha = 0.5f),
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
    color: Color = Color.White.copy(alpha = 0.55f),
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
        val line = ShotBoxPrimary.copy(alpha = 0.55f)
        val fill = ShotBoxPrimary.copy(alpha = 0.07f)
        val secondaryLine = Color.White.copy(alpha = 0.12f)

        drawCircle(fill, radius = min(w, h) * 0.44f, center = Offset(w / 2f, h / 2f))

        // top flap
        rotate(-12f, pivot = Offset(w * 0.18f, h * 0.44f)) {
            val flap = androidx.compose.ui.geometry.Rect(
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
        drawCircle(ShotBoxSecondary.copy(alpha = 0.5f), radius = h * 0.018f, center = Offset(w * 0.72f, h * 0.66f))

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
