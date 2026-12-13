package com.project.baljachwi.data

object TrackCleaner {
    private const val MAX_SPEED_MPS = 70.0   // 이보다 빠르게 움직인 점은 튄 점으로 봄
    private const val SPIKE_MIN_METERS = 80.0

    /** 튄 것으로 보이는 점의 인덱스. points는 시간순이어야 함 */
    fun findOutliers(points: List<TrackPoint>): Set<Int> {
        val bad = HashSet<Int>()

        // 1) 직전의 정상 점보다 너무 빠르게 움직인 점
        var last = -1
        val run = ArrayList<Int>()
        for (i in points.indices) {
            if (last < 0 || points[i].segment != points[last].segment) {
                last = i
                run.clear()
                continue
            }
            val dt = (points[i].recordedAt - points[last].recordedAt) / 1000.0
            val d = Geo.distance(points[last], points[i])
            if (dt <= 0 || d / dt > MAX_SPEED_MPS) {
                bad.add(i)
                run.add(i)
                // 연달아 3개 넘게 "빠른" 점이면 튄 게 아니라 실제 이동이므로 되돌리고 기준점을 옮김
                if (run.size >= 3) {
                    bad.removeAll(run.toSet())
                    run.clear()
                    last = i
                }
            } else {
                last = i
                run.clear()
            }
        }

        // 2) 멀리 튀었다가 제자리로 돌아오는 점 (앞뒤 점끼리는 가까운데 이 점만 멀리 떨어짐)
        val keep = points.indices.filter { it !in bad }
        for (k in 1 until keep.size - 1) {
            val p = points[keep[k - 1]]
            val c = points[keep[k]]
            val n = points[keep[k + 1]]
            if (p.segment != c.segment || c.segment != n.segment) continue
            val d1 = Geo.distance(p, c)
            val d2 = Geo.distance(c, n)
            val d3 = Geo.distance(p, n)
            if (d1 > SPIKE_MIN_METERS && d2 > SPIKE_MIN_METERS && d3 < 0.5 * minOf(d1, d2)) {
                bad.add(keep[k])
            }
        }
        return bad
    }
}