package com.project.baljachwi.data

import kotlin.math.cos
import kotlin.math.hypot

/** 모양은 유지하면서 점을 줄임 (Douglas-Peucker). 구간(segment)마다 따로 처리 */
object Simplifier {

    fun simplify(points: List<TrackPoint>, toleranceM: Double, maxGapMs: Long = 60_000L): List<TrackPoint> {
        val out = ArrayList<TrackPoint>()
        points.groupBy { it.segment }.toSortedMap().values.forEach { seg ->
            out += simplifySegment(seg.sortedBy { it.recordedAt }, toleranceM, maxGapMs)
        }
        return out.sortedBy { it.recordedAt }
    }

    private fun simplifySegment(p: List<TrackPoint>, tol: Double, maxGapMs: Long): List<TrackPoint> {
        val n = p.size
        if (n <= 2) return p

        // 위도/경도를 미터 단위 평면 좌표로 바꿈
        val kx = cos(Math.toRadians(p[0].latitude)) * 111_320.0
        val ky = 110_540.0
        val xs = DoubleArray(n) { p[it].longitude * kx }
        val ys = DoubleArray(n) { p[it].latitude * ky }

        val keep = BooleanArray(n)
        keep[0] = true
        keep[n - 1] = true
        val stack = ArrayList<IntArray>()
        stack.add(intArrayOf(0, n - 1))
        while (stack.isNotEmpty()) {
            val range = stack.removeAt(stack.lastIndex)
            val a = range[0]
            val b = range[1]
            if (b <= a + 1) continue
            var maxD = -1.0
            var idx = -1
            for (i in a + 1 until b) {
                val d = distToSegment(xs[i], ys[i], xs[a], ys[a], xs[b], ys[b])
                if (d > maxD) {
                    maxD = d
                    idx = i
                }
            }
            if (maxD > tol) {
                keep[idx] = true
                stack.add(intArrayOf(a, idx))
                stack.add(intArrayOf(idx, b))
            }
        }

        // 시간 간격이 너무 벌어지면 점을 남겨서 이동 시간/평균 속도 계산이 어긋나지 않게 함
        var last = 0
        for (i in 1 until n) {
            if (keep[i]) {
                last = i
            } else if (p[i].recordedAt - p[last].recordedAt >= maxGapMs) {
                keep[i] = true
                last = i
            }
        }
        return p.filterIndexed { i, _ -> keep[i] }
    }

    private fun distToSegment(
        px: Double, py: Double, ax: Double, ay: Double, bx: Double, by: Double
    ): Double {
        val dx = bx - ax
        val dy = by - ay
        val len2 = dx * dx + dy * dy
        if (len2 == 0.0) return hypot(px - ax, py - ay)
        val t = (((px - ax) * dx + (py - ay) * dy) / len2).coerceIn(0.0, 1.0)
        return hypot(px - (ax + t * dx), py - (ay + t * dy))
    }
}