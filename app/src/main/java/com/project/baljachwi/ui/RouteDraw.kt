package com.project.baljachwi.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.project.baljachwi.data.TrackPoint
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min

/** 경로를 영역 안에 비율을 맞춰 그림. 시작점은 채운 점, 끝점은 고리 */
fun DrawScope.drawRouteFit(points: List<TrackPoint>, color: Color, strokePx: Float, padPx: Float) {
    if (points.size < 2) return
    val minLat = points.minOf { it.latitude }
    val maxLat = points.maxOf { it.latitude }
    val minLon = points.minOf { it.longitude }
    val maxLon = points.maxOf { it.longitude }
    val k = cos(Math.toRadians((minLat + maxLat) / 2))
    val w = max((maxLon - minLon) * k, 1e-6)
    val h = max(maxLat - minLat, 1e-6)
    val scale = min((size.width - 2 * padPx) / w, (size.height - 2 * padPx) / h)
    val ox = (size.width - w * scale) / 2
    val oy = (size.height - h * scale) / 2
    fun pt(p: TrackPoint) = Offset(
        (ox + (p.longitude - minLon) * k * scale).toFloat(),
        (oy + (maxLat - p.latitude) * scale).toFloat()
    )

    points.groupBy { it.segment }.values.forEach { seg ->
        if (seg.size < 2) return@forEach
        val path = Path()
        seg.forEachIndexed { i, p ->
            val o = pt(p)
            if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
        }
        drawPath(path, color, style = Stroke(strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
    drawCircle(color, strokePx * 1.3f, pt(points.first()))
    val end = pt(points.last())
    drawCircle(Color.White, strokePx * 2.2f, end)
    drawCircle(color, strokePx * 1.3f, end)
}