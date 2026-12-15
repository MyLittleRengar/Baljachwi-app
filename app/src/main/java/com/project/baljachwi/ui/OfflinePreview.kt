package com.project.baljachwi.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kakao.vectormap.LatLng
import com.project.baljachwi.data.PlaceMarker
import com.project.baljachwi.data.TrackPoint
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min

/** 인터넷이 없을 때 지도 대신 보여주는 경로 미리보기 */
@Composable
fun OfflinePreview(
    points: List<TrackPoint>,
    markers: List<PlaceMarker>,
    myLocation: LatLng?,
    modifier: Modifier = Modifier
) {
    val bg = MaterialTheme.colorScheme.surfaceVariant
    val routeColor = MaterialTheme.colorScheme.primary
    val pinColor = MaterialTheme.colorScheme.tertiary
    val textColor = MaterialTheme.colorScheme.onSurfaceVariant
    val surface = MaterialTheme.colorScheme.surface

    Box(modifier.background(bg)) {
        Canvas(Modifier.fillMaxSize()) {
            val lats = ArrayList<Double>()
            val lons = ArrayList<Double>()
            points.forEach { lats.add(it.latitude); lons.add(it.longitude) }
            markers.forEach { lats.add(it.latitude); lons.add(it.longitude) }
            myLocation?.let { lats.add(it.latitude); lons.add(it.longitude) }
            if (lats.isEmpty()) return@Canvas

            val minLat = lats.min()
            val maxLat = lats.max()
            val minLon = lons.min()
            val maxLon = lons.max()
            val k = cos(Math.toRadians((minLat + maxLat) / 2))
            val w = max((maxLon - minLon) * k, 1e-6)
            val h = max(maxLat - minLat, 1e-6)
            val pad = 44.dp.toPx()
            val scale = min((size.width - 2 * pad) / w, (size.height - 2 * pad) / h)
            val ox = (size.width - w * scale) / 2
            val oy = (size.height - h * scale) / 2

            fun pt(lat: Double, lon: Double) = Offset(
                (ox + (lon - minLon) * k * scale).toFloat(),
                (oy + (maxLat - lat) * scale).toFloat()
            )

            // 경로: 일시정지/재시작으로 끊긴 구간은 따로 그림
            val step = max(1, points.size / 4000)
            points.groupBy { it.segment }.values.forEach { seg ->
                if (seg.size < 2) return@forEach
                val path = Path()
                var first = true
                seg.forEachIndexed { i, p ->
                    if (i % step == 0 || i == seg.lastIndex) {
                        val o = pt(p.latitude, p.longitude)
                        if (first) { path.moveTo(o.x, o.y); first = false } else path.lineTo(o.x, o.y)
                    }
                }
                drawPath(
                    path, routeColor,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            // 시작점(채운 원)과 끝점(고리)
            points.firstOrNull()?.let {
                drawCircle(routeColor, 5.dp.toPx(), pt(it.latitude, it.longitude))
            }
            if (points.size > 1) {
                points.last().let {
                    val c = pt(it.latitude, it.longitude)
                    drawCircle(surface, 8.dp.toPx(), c)
                    drawCircle(routeColor, 5.dp.toPx(), c, style = Stroke(width = 2.5.dp.toPx()))
                }
            }

            markers.forEach {
                val c = pt(it.latitude, it.longitude)
                drawCircle(surface, 8.dp.toPx(), c)
                drawCircle(pinColor, 6.dp.toPx(), c)
            }

            myLocation?.let {
                val c = pt(it.latitude, it.longitude)
                drawCircle(Color(0x331E88E5), 14.dp.toPx(), c)
                drawCircle(Color.White, 7.dp.toPx(), c)
                drawCircle(Color(0xFF1E88E5), 5.dp.toPx(), c)
            }

            // 거리 눈금 (점이 하나뿐이면 생략)
            if (lats.size > 1) {
                val pxPerMeter = scale / 110_540.0
                val candidates = listOf(20, 50, 100, 200, 500, 1000, 2000, 5000, 10000, 20000, 50000, 100000)
                val maxPx = 110.dp.toPx()
                val meters = candidates.lastOrNull { it * pxPerMeter <= maxPx } ?: candidates.first()
                val lenPx = (meters * pxPerMeter).toFloat()
                val x0 = 16.dp.toPx()
                val y0 = size.height - 20.dp.toPx()
                drawLine(textColor, Offset(x0, y0), Offset(x0 + lenPx, y0), strokeWidth = 2.dp.toPx())
                drawLine(textColor, Offset(x0, y0 - 5.dp.toPx()), Offset(x0, y0), strokeWidth = 2.dp.toPx())
                drawLine(textColor, Offset(x0 + lenPx, y0 - 5.dp.toPx()), Offset(x0 + lenPx, y0), strokeWidth = 2.dp.toPx())
                val label = if (meters >= 1000) "${meters / 1000} km" else "$meters m"
                val paint = android.graphics.Paint().apply {
                    color = textColor.toArgb()
                    textSize = 12.sp.toPx()
                    isAntiAlias = true
                }
                drawContext.canvas.nativeCanvas.drawText(label, x0, y0 - 9.dp.toPx(), paint)
            }
        }

        Text(
            "오프라인이라 지도를 불러올 수 없어요. 경로만 보여드려요.",
            style = MaterialTheme.typography.bodySmall,
            color = textColor,
            modifier = Modifier.align(Alignment.TopStart).padding(12.dp)
        )
    }
}