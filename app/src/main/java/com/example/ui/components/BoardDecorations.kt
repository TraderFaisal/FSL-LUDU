package com.example.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal fun DrawScope.drawThemeYardPattern(
    theme: LudoBoardTheme,
    topLeft: Offset,
    yardSize: Float,
    accentColor: Color
) {
    val cx = topLeft.x + yardSize / 2f
    val cy = topLeft.y + yardSize / 2f
    when (theme.patternStyle) {
        BoardPatternStyle.CLASSIC_WOOD -> {
            for (i in 1..4) {
                val y = topLeft.y + yardSize * (i / 5f)
                drawLine(
                    color = accentColor.copy(alpha = 0.08f),
                    start = Offset(topLeft.x + 8f, y),
                    end = Offset(topLeft.x + yardSize - 8f, y),
                    strokeWidth = 1.5f
                )
            }
        }
        BoardPatternStyle.CYBER_CIRCUIT -> {
            val step = yardSize / 4f
            drawLine(
                color = theme.frameInnerBorder.copy(alpha = 0.2f),
                start = Offset(topLeft.x + step, topLeft.y),
                end = Offset(topLeft.x + step, topLeft.y + yardSize),
                strokeWidth = 1.5f
            )
            drawLine(
                color = theme.frameInnerBorder.copy(alpha = 0.2f),
                start = Offset(topLeft.x, topLeft.y + step * 3),
                end = Offset(topLeft.x + yardSize, topLeft.y + step * 3),
                strokeWidth = 1.5f
            )
            drawCircle(
                color = theme.frameInnerBorder.copy(alpha = 0.3f),
                radius = yardSize * 0.04f,
                center = Offset(topLeft.x + step, topLeft.y + step * 3)
            )
        }
        BoardPatternStyle.JAMDANI_HERITAGE -> {
            val r = yardSize * 0.36f
            val path = Path().apply {
                moveTo(cx, cy - r)
                lineTo(cx + r, cy)
                lineTo(cx, cy + r)
                lineTo(cx - r, cy)
                close()
            }
            drawPath(path, accentColor.copy(alpha = 0.14f), style = Stroke(width = 2.5f))
            drawCircle(accentColor.copy(alpha = 0.1f), radius = r * 0.65f, center = Offset(cx, cy), style = Stroke(2f))
        }
        BoardPatternStyle.GALAXY_COSMOS -> {
            val starOffsets = listOf(0.2f to 0.22f, 0.8f to 0.2f, 0.25f to 0.8f, 0.78f to 0.76f, 0.5f to 0.14f)
            starOffsets.forEach { (sx, sy) ->
                drawCircle(
                    color = Color.White.copy(alpha = 0.35f),
                    radius = yardSize * 0.015f,
                    center = Offset(topLeft.x + yardSize * sx, topLeft.y + yardSize * sy)
                )
            }
        }
        BoardPatternStyle.ROYAL_MARBLE, BoardPatternStyle.VELVET_MYSTIC -> {
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(accentColor.copy(alpha = 0.2f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = yardSize * 0.48f
                ),
                radius = yardSize * 0.48f,
                center = Offset(cx, cy)
            )
        }
        BoardPatternStyle.ICE_CRYSTAL -> {
            drawLine(
                color = theme.frameInnerBorder.copy(alpha = 0.25f),
                start = Offset(topLeft.x + yardSize * 0.12f, topLeft.y + yardSize * 0.12f),
                end = Offset(topLeft.x + yardSize * 0.88f, topLeft.y + yardSize * 0.88f),
                strokeWidth = 2f
            )
            drawLine(
                color = theme.frameInnerBorder.copy(alpha = 0.25f),
                start = Offset(topLeft.x + yardSize * 0.88f, topLeft.y + yardSize * 0.12f),
                end = Offset(topLeft.x + yardSize * 0.12f, topLeft.y + yardSize * 0.88f),
                strokeWidth = 2f
            )
        }
        BoardPatternStyle.VOLCANIC_LAVA -> {
            val path = Path().apply {
                moveTo(topLeft.x + yardSize * 0.1f, topLeft.y + yardSize * 0.2f)
                lineTo(cx - yardSize * 0.05f, cy)
                lineTo(topLeft.x + yardSize * 0.85f, topLeft.y + yardSize * 0.75f)
            }
            drawPath(path, Color(0xFFF97316).copy(alpha = 0.25f), style = Stroke(width = 2.5f))
        }
        BoardPatternStyle.JUNGLE_TEMPLE -> {
            drawRoundRect(
                color = accentColor.copy(alpha = 0.18f),
                topLeft = Offset(topLeft.x + yardSize * 0.08f, topLeft.y + yardSize * 0.08f),
                size = Size(yardSize * 0.84f, yardSize * 0.84f),
                cornerRadius = CornerRadius(6f, 6f),
                style = Stroke(width = 2f)
            )
        }
        BoardPatternStyle.SAKURA_ZEN -> {
            val petalCenters = listOf(0.18f to 0.2f, 0.82f to 0.22f, 0.22f to 0.82f, 0.8f to 0.8f)
            petalCenters.forEach { (px, py) ->
                drawCircle(
                    color = Color(0xFFF472B6).copy(alpha = 0.28f),
                    radius = yardSize * 0.03f,
                    center = Offset(topLeft.x + yardSize * px, topLeft.y + yardSize * py)
                )
            }
        }
    }
}

internal fun DrawScope.drawSafeSpotEmblem(
    style: SafeSpotStyle,
    center: Offset,
    radius: Float,
    color: Color
) {
    when (style) {
        SafeSpotStyle.STAR -> drawFivePointStar(center, radius, color)
        SafeSpotStyle.DIAMOND -> {
            val p = Path().apply {
                moveTo(center.x, center.y - radius)
                lineTo(center.x + radius * 0.82f, center.y)
                lineTo(center.x, center.y + radius)
                lineTo(center.x - radius * 0.82f, center.y)
                close()
            }
            drawPath(p, color.copy(alpha = 0.85f))
            drawPath(p, Color.White.copy(alpha = 0.45f), style = Stroke(1.5f))
        }
        SafeSpotStyle.CROWN -> {
            val p = Path().apply {
                moveTo(center.x - radius * 0.85f, center.y + radius * 0.55f)
                lineTo(center.x - radius * 0.9f, center.y - radius * 0.35f)
                lineTo(center.x - radius * 0.35f, center.y + radius * 0.1f)
                lineTo(center.x, center.y - radius * 0.7f)
                lineTo(center.x + radius * 0.35f, center.y + radius * 0.1f)
                lineTo(center.x + radius * 0.9f, center.y - radius * 0.35f)
                lineTo(center.x + radius * 0.85f, center.y + radius * 0.55f)
                close()
            }
            drawPath(p, color.copy(alpha = 0.9f))
        }
        SafeSpotStyle.LOTUS -> {
            for (angle in listOf(-40.0, 0.0, 40.0)) {
                val rad = angle * PI / 180.0
                val tipX = center.x + (radius * 0.85f * sin(rad)).toFloat()
                val tipY = center.y - (radius * 0.85f * cos(rad)).toFloat()
                drawCircle(
                    color = color.copy(alpha = 0.8f),
                    radius = radius * 0.36f,
                    center = Offset((center.x + tipX) / 2f, (center.y + tipY) / 2f)
                )
            }
            drawCircle(color = Color.White.copy(alpha = 0.6f), radius = radius * 0.22f, center = center)
        }
        SafeSpotStyle.SNOWFLAKE -> {
            for (i in 0 until 3) {
                val angle = (i * 60.0) * PI / 180.0
                val dx = (radius * 0.9f * cos(angle)).toFloat()
                val dy = (radius * 0.9f * sin(angle)).toFloat()
                drawLine(color, Offset(center.x - dx, center.y - dy), Offset(center.x + dx, center.y + dy), strokeWidth = 2.5f)
            }
            drawCircle(color, radius = radius * 0.24f, center = center)
        }
        SafeSpotStyle.FLAME -> {
            val p = Path().apply {
                moveTo(center.x, center.y - radius * 0.95f)
                quadraticTo(center.x + radius * 0.95f, center.y + radius * 0.1f, center.x, center.y + radius * 0.85f)
                quadraticTo(center.x - radius * 0.95f, center.y + radius * 0.1f, center.x, center.y - radius * 0.95f)
                close()
            }
            drawPath(p, color.copy(alpha = 0.9f))
        }
        SafeSpotStyle.LEAF -> {
            val p = Path().apply {
                moveTo(center.x + radius * 0.7f, center.y - radius * 0.7f)
                quadraticTo(center.x + radius * 0.8f, center.y + radius * 0.7f, center.x - radius * 0.7f, center.y + radius * 0.7f)
                quadraticTo(center.x - radius * 0.8f, center.y - radius * 0.7f, center.x + radius * 0.7f, center.y - radius * 0.7f)
                close()
            }
            drawPath(p, color.copy(alpha = 0.85f))
        }
        SafeSpotStyle.PETAL -> {
            for (i in 0 until 5) {
                val angle = (i * 72.0) * PI / 180.0
                val px = center.x + (radius * 0.45f * cos(angle)).toFloat()
                val py = center.y + (radius * 0.45f * sin(angle)).toFloat()
                drawCircle(color.copy(alpha = 0.82f), radius = radius * 0.34f, center = Offset(px, py))
            }
            drawCircle(Color(0xFFFBBF24), radius = radius * 0.2f, center = center)
        }
    }
}

internal fun DrawScope.drawFivePointStar(center: Offset, radius: Float, color: Color) {
    val path = Path()
    val outerRadius = radius
    val innerRadius = radius * 0.45f
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) outerRadius else innerRadius
        val angle = (i * 36.0 - 90.0) * PI / 180.0
        val x = center.x + (r * cos(angle)).toFloat()
        val y = center.y + (r * sin(angle)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path = path, color = color.copy(alpha = 0.92f))
}

internal fun DrawScope.drawOutlinedFivePointStar(
    center: Offset,
    radius: Float,
    strokeColor: Color,
    strokeWidth: Float = 2.2f
) {
    val path = Path()
    val outerRadius = radius
    val innerRadius = radius * 0.43f
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) outerRadius else innerRadius
        val angle = (i * 36.0 - 90.0) * PI / 180.0
        val x = center.x + (r * cos(angle)).toFloat()
        val y = center.y + (r * sin(angle)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path = path, color = strokeColor, style = Stroke(width = strokeWidth))
}

internal fun DrawScope.drawTrackEntryArrow(
    center: Offset,
    radius: Float,
    directionDegrees: Float,
    color: Color
) {
    val rad = directionDegrees * PI / 180.0
    val cosA = cos(rad).toFloat()
    val sinA = sin(rad).toFloat()
    fun rot(dx: Float, dy: Float): Offset = Offset(
        center.x + dx * cosA - dy * sinA,
        center.y + dx * sinA + dy * cosA
    )

    val strokeW = (radius * 0.24f).coerceAtLeast(1.8f)
    // Shaft pointing +X before rotation
    drawLine(
        color = color,
        start = rot(-radius * 0.72f, 0f),
        end = rot(radius * 0.62f, 0f),
        strokeWidth = strokeW
    )
    // Arrowhead
    val head = Path().apply {
        moveTo(rot(radius * 0.22f, -radius * 0.45f).x, rot(radius * 0.22f, -radius * 0.45f).y)
        lineTo(rot(radius * 0.72f, 0f).x, rot(radius * 0.72f, 0f).y)
        lineTo(rot(radius * 0.22f, radius * 0.45f).x, rot(radius * 0.22f, radius * 0.45f).y)
    }
    drawPath(head, color = color, style = Stroke(width = strokeW))
}

