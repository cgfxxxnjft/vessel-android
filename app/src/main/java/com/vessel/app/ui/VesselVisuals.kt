package com.vessel.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max

enum class VesselGlyph {
    TODAY, CHECK, SPARKLE, SYNC, MIC, BOLT, SHIELD, CLOCK, DOWNLOAD, ARCHIVE, RESET
}

/**
 * Minimal hairline vector icons — zero emojis anywhere in the app.
 */
@Composable
fun VesselIcon(
    glyph: VesselGlyph,
    color: Color,
    size: Dp = 18.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = w * 0.095f, cap = StrokeCap.Round, join = StrokeJoin.Round)

        when (glyph) {
            VesselGlyph.TODAY -> {
                drawCircle(color = color, radius = w * 0.36f, style = stroke)
                drawCircle(color = color, radius = w * 0.11f)
            }

            VesselGlyph.CHECK -> {
                val p = Path().apply {
                    moveTo(w * 0.18f, h * 0.54f)
                    lineTo(w * 0.42f, h * 0.76f)
                    lineTo(w * 0.84f, h * 0.26f)
                }
                drawPath(p, color = color, style = stroke)
            }

            VesselGlyph.SPARKLE -> {
                val p = Path().apply {
                    moveTo(w * 0.50f, h * 0.10f)
                    quadraticTo(w * 0.53f, h * 0.47f, w * 0.90f, h * 0.50f)
                    quadraticTo(w * 0.53f, h * 0.53f, w * 0.50f, h * 0.90f)
                    quadraticTo(w * 0.47f, h * 0.53f, w * 0.10f, h * 0.50f)
                    quadraticTo(w * 0.47f, h * 0.47f, w * 0.50f, h * 0.10f)
                    close()
                }
                drawPath(p, color = color, style = stroke)
            }

            VesselGlyph.SYNC -> {
                drawArc(
                    color = color,
                    startAngle = -55f,
                    sweepAngle = 200f,
                    useCenter = false,
                    topLeft = Offset(w * 0.15f, h * 0.15f),
                    size = Size(w * 0.70f, h * 0.70f),
                    style = stroke
                )
                val arrow = Path().apply {
                    moveTo(w * 0.66f, h * 0.14f)
                    lineTo(w * 0.82f, h * 0.24f)
                    lineTo(w * 0.68f, h * 0.36f)
                }
                drawPath(arrow, color = color, style = stroke)
            }

            VesselGlyph.MIC -> {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(w * 0.35f, h * 0.12f),
                    size = Size(w * 0.30f, h * 0.46f),
                    cornerRadius = CornerRadius(w * 0.15f, w * 0.15f),
                    style = stroke
                )
                drawArc(
                    color = color,
                    startAngle = 15f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(w * 0.20f, h * 0.28f),
                    size = Size(w * 0.60f, h * 0.44f),
                    style = stroke
                )
                drawLine(color, Offset(w * 0.50f, h * 0.72f), Offset(w * 0.50f, h * 0.88f), strokeWidth = w * 0.095f, cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.35f, h * 0.88f), Offset(w * 0.65f, h * 0.88f), strokeWidth = w * 0.095f, cap = StrokeCap.Round)
            }

            VesselGlyph.BOLT -> {
                val p = Path().apply {
                    moveTo(w * 0.56f, h * 0.10f)
                    lineTo(w * 0.22f, h * 0.54f)
                    lineTo(w * 0.48f, h * 0.54f)
                    lineTo(w * 0.42f, h * 0.90f)
                    lineTo(w * 0.78f, h * 0.44f)
                    lineTo(w * 0.52f, h * 0.44f)
                    close()
                }
                drawPath(p, color = color, style = stroke)
            }

            VesselGlyph.SHIELD -> {
                val p = Path().apply {
                    moveTo(w * 0.50f, h * 0.12f)
                    lineTo(w * 0.82f, h * 0.26f)
                    lineTo(w * 0.78f, h * 0.60f)
                    quadraticTo(w * 0.66f, h * 0.82f, w * 0.50f, h * 0.90f)
                    quadraticTo(w * 0.34f, h * 0.82f, w * 0.22f, h * 0.60f)
                    lineTo(w * 0.18f, h * 0.26f)
                    close()
                }
                drawPath(p, color = color, style = stroke)
            }

            VesselGlyph.CLOCK -> {
                drawCircle(color = color, radius = w * 0.38f, style = stroke)
                drawLine(color, Offset(w * 0.50f, h * 0.50f), Offset(w * 0.50f, h * 0.26f), strokeWidth = w * 0.095f, cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.50f, h * 0.50f), Offset(w * 0.68f, h * 0.58f), strokeWidth = w * 0.095f, cap = StrokeCap.Round)
            }

            VesselGlyph.DOWNLOAD -> {
                drawLine(color, Offset(w * 0.50f, h * 0.16f), Offset(w * 0.50f, h * 0.68f), strokeWidth = w * 0.095f, cap = StrokeCap.Round)
                val p = Path().apply {
                    moveTo(w * 0.30f, h * 0.50f)
                    lineTo(w * 0.50f, h * 0.70f)
                    lineTo(w * 0.70f, h * 0.50f)
                }
                drawPath(p, color = color, style = stroke)
                drawLine(color, Offset(w * 0.22f, h * 0.86f), Offset(w * 0.78f, h * 0.86f), strokeWidth = w * 0.095f, cap = StrokeCap.Round)
            }

            VesselGlyph.ARCHIVE -> {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(w * 0.14f, h * 0.18f),
                    size = Size(w * 0.72f, h * 0.22f),
                    cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
                    style = stroke
                )
                drawRoundRect(
                    color = color,
                    topLeft = Offset(w * 0.20f, h * 0.40f),
                    size = Size(w * 0.60f, h * 0.44f),
                    cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
                    style = stroke
                )
                drawLine(color, Offset(w * 0.40f, h * 0.58f), Offset(w * 0.60f, h * 0.58f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
            }

            VesselGlyph.RESET -> {
                drawCircle(color = color, radius = w * 0.36f, style = stroke)
                drawCircle(color = color, radius = w * 0.16f, style = stroke)
            }
        }
    }
}

/**
 * Lumen Halo — Sculptural glowing segmented progress ring (Molten Gold -> Vivid Emerald).
 */
@Composable
fun LumenHeroRing(
    done: Int,
    total: Int,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    val safeTotal = total.coerceAtLeast(1)
    val segCount = safeTotal.coerceIn(3, 12)
    val litTarget = if (safeTotal <= 12) done.coerceIn(0, segCount)
    else ((done.toFloat() / safeTotal.toFloat()) * segCount).toInt().coerceIn(0, segCount)
    val pct = ((done.toFloat() / safeTotal.toFloat()) * 100f).toInt().coerceIn(0, 100)

    val animatedProgress by animateFloatAsState(
        targetValue = litTarget.toFloat(),
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "lumen_ring"
    )

    Box(
        modifier = modifier.size(216.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(216.dp)) {
            val diameter = size.minDimension
            val center = Offset(diameter / 2f, diameter / 2f)

            // Volumetric subtle golden-emerald ambient aura behind ring
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0x28EAB84E),
                        Color(0x161EE091),
                        Color.Transparent
                    ),
                    center = center,
                    radius = diameter * 0.52f
                ),
                radius = diameter * 0.52f,
                center = center
            )

            val strokeW = 15.dp.toPx()
            val inset = 22.dp.toPx()
            val arcSize = Size(diameter - inset * 2f, diameter - inset * 2f)
            val topLeft = Offset(inset, inset)
            val gapDeg = if (segCount > 8) 7f else 10f
            val sweepPerSeg = (360f / segCount) - gapDeg

            val ringGradient = Brush.sweepGradient(
                0.0f to VesselColors.Gold,
                0.35f to Color(0xFFB3D966),
                0.68f to VesselColors.Emerald,
                1.0f to VesselColors.Gold
            )

            for (i in 0 until segCount) {
                val startDeg = -90f + i * (360f / segCount) + gapDeg / 2f
                val fillFraction = (animatedProgress - i).coerceIn(0f, 1f)

                // Dark smoked-glass track arc
                drawArc(
                    color = Color(0x19FFFFFF),
                    startAngle = startDeg,
                    sweepAngle = sweepPerSeg,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )

                if (fillFraction > 0.02f) {
                    // Outer soft glow bloom pass
                    drawArc(
                        brush = ringGradient,
                        startAngle = startDeg,
                        sweepAngle = sweepPerSeg * fillFraction,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        alpha = 0.28f,
                        style = Stroke(width = strokeW * 1.85f, cap = StrokeCap.Round)
                    )
                    // Sharp luminous core arc
                    drawArc(
                        brush = ringGradient,
                        startAngle = startDeg,
                        sweepAngle = sweepPerSeg * fillFraction,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                }
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "$done",
                    color = VesselColors.TextPrimary,
                    fontSize = 44.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-1.5).sp
                )
                Text(
                    text = " / $safeTotal",
                    color = VesselColors.TextSecondary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
            }
            Text(
                text = "$pct% $subtitle",
                color = VesselColors.TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.4.sp
            )
        }
    }
}

/**
 * Horizon Energy Capsules — 7 glowing vertical pills (Mon..Sun) with Today highlighted.
 */
@Composable
fun HorizonCapsulesChart(
    series: List<Triple<String, Int, Boolean>>,
    modifier: Modifier = Modifier
) {
    val peak = max(4, series.maxOfOrNull { it.second } ?: 4)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(106.dp)
        ) {
            val count = series.size.coerceAtLeast(1)
            val slotW = size.width / count
            val pillW = (slotW * 0.44f).coerceIn(14.dp.toPx(), 26.dp.toPx())
            val trackTop = 6.dp.toPx()
            val trackBottom = size.height - 4.dp.toPx()
            val trackH = trackBottom - trackTop
            val corner = CornerRadius(pillW / 2f, pillW / 2f)

            series.forEachIndexed { idx, (_, value, isToday) ->
                val cx = slotW * idx + slotW / 2f
                val left = cx - pillW / 2f
                val ratio = (value.toFloat() / peak.toFloat()).coerceIn(0f, 1f)
                val fillH = if (value > 0) (trackH * (0.20f + 0.80f * ratio)) else (trackH * 0.12f)
                val fillTop = trackBottom - fillH

                // Outer frosted glass capsule track
                drawRoundRect(
                    color = Color(0x0EFFFFFF),
                    topLeft = Offset(left, trackTop),
                    size = Size(pillW, trackH),
                    cornerRadius = corner
                )
                drawRoundRect(
                    color = if (isToday) Color(0x551EE091) else Color(0x1AFFFFFF),
                    topLeft = Offset(left, trackTop),
                    size = Size(pillW, trackH),
                    cornerRadius = corner,
                    style = Stroke(width = if (isToday) 1.5.dp.toPx() else 1.dp.toPx())
                )

                if (value > 0 || isToday) {
                    val capsuleBrush = Brush.verticalGradient(
                        colors = if (isToday) {
                            listOf(VesselColors.Emerald, Color(0xFF84E37E), VesselColors.Gold)
                        } else {
                            listOf(Color(0xCC1EE091), Color(0xCCEAB84E))
                        },
                        startY = fillTop,
                        endY = trackBottom
                    )
                    // Ambient glow for Today
                    if (isToday) {
                        drawRoundRect(
                            color = Color(0x281EE091),
                            topLeft = Offset(left - 4.dp.toPx(), fillTop - 4.dp.toPx()),
                            size = Size(pillW + 8.dp.toPx(), fillH + 8.dp.toPx()),
                            cornerRadius = CornerRadius(pillW, pillW)
                        )
                    }
                    val pad = 3.dp.toPx()
                    val innerW = (pillW - pad * 2f).coerceAtLeast(6.dp.toPx())
                    val innerH = (fillH - pad * 2f).coerceAtLeast(8.dp.toPx())
                    drawRoundRect(
                        brush = capsuleBrush,
                        topLeft = Offset(left + pad, fillTop + pad),
                        size = Size(innerW, innerH),
                        cornerRadius = CornerRadius(innerW / 2f, innerW / 2f),
                        alpha = if (value == 0) 0.35f else 1f
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            series.forEach { (label, _, isToday) ->
                Text(
                    text = label,
                    color = if (isToday) VesselColors.TextPrimary else VesselColors.TextMuted,
                    fontSize = 11.sp,
                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}

/**
 * Lumen Smooth Cubic Bezier Wave — Silky rising cumulative momentum spline with beacon peak.
 */
@Composable
fun LumenWaveChart(
    series: List<Triple<String, Int, Boolean>>,
    modifier: Modifier = Modifier
) {
    // Build cumulative rising curve (Ratchet psychology: never crashes to zero!)
    var running = 0
    val cumulative = series.map { (lbl, c, today) ->
        running += c
        Triple(lbl, running, today)
    }
    val maxVal = max(6, cumulative.maxOfOrNull { it.second } ?: 6)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(106.dp)
        ) {
            if (cumulative.size < 2) return@Canvas
            val padX = 14.dp.toPx()
            val topY = 14.dp.toPx()
            val botY = size.height - 8.dp.toPx()
            val usableW = size.width - padX * 2f
            val usableH = botY - topY
            val stepX = usableW / (cumulative.size - 1)

            val points = cumulative.mapIndexed { idx, (_, v, _) ->
                val x = padX + idx * stepX
                val y = botY - (v.toFloat() / maxVal.toFloat()) * usableH
                Offset(x, y)
            }

            val linePath = Path().apply {
                moveTo(points.first().x, points.first().y)
                for (i in 0 until points.lastIndex) {
                    val p0 = points[i]
                    val p1 = points[i + 1]
                    val ctrlX = (p0.x + p1.x) / 2f
                    cubicTo(ctrlX, p0.y, ctrlX, p1.y, p1.x, p1.y)
                }
            }

            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(points.last().x, botY)
                lineTo(points.first().x, botY)
                close()
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0x36EAB84E), Color(0x161EE091), Color.Transparent),
                    startY = topY,
                    endY = botY
                )
            )

            // Soft glow stroke
            drawPath(
                path = linePath,
                brush = Brush.horizontalGradient(listOf(VesselColors.Emerald, VesselColors.Gold)),
                alpha = 0.30f,
                style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
            )
            // Crisp wave line
            drawPath(
                path = linePath,
                brush = Brush.horizontalGradient(listOf(VesselColors.Emerald, VesselColors.Gold)),
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
            )

            val todayIdx = cumulative.indexOfFirst { it.third }.takeIf { it >= 0 } ?: points.lastIndex
            val beacon = points[todayIdx]
            drawCircle(color = Color(0x45EAB84E), radius = 11.dp.toPx(), center = beacon)
            drawCircle(color = VesselColors.GoldText, radius = 4.5.dp.toPx(), center = beacon)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            series.forEach { (label, _, isToday) ->
                Text(
                    text = label,
                    color = if (isToday) VesselColors.TextPrimary else VesselColors.TextMuted,
                    fontSize = 11.sp,
                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}
