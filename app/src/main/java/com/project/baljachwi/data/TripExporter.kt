package com.project.baljachwi.data

import java.time.Instant
import java.util.Locale

enum class ExportFormat(val ext: String, val mime: String, val label: String, val hint: String) {
    GPX("gpx", "application/gpx+xml", "GPX", "대부분의 운동·지도 앱"),
    KML("kml", "application/vnd.google-earth.kml+xml", "KML", "구글 어스"),
    CSV("csv", "text/csv", "CSV", "엑셀·구글 시트")
}

object TripExporter {

    fun fileName(trip: Trip, format: ExportFormat): String {
        val safe = trip.name.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().ifEmpty { "발자취" }
        return "$safe.${format.ext}"
    }

    fun build(format: ExportFormat, trip: Trip, points: List<TrackPoint>, markers: List<PlaceMarker>): String =
        when (format) {
            ExportFormat.GPX -> gpx(trip, points, markers)
            ExportFormat.KML -> kml(trip, points, markers)
            ExportFormat.CSV -> csv(trip, points, markers)
        }

    private fun segments(points: List<TrackPoint>): List<List<TrackPoint>> =
        points.groupBy { it.segment }.toSortedMap().values.toList()

    private fun gpx(trip: Trip, points: List<TrackPoint>, markers: List<PlaceMarker>): String {
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        sb.append("<gpx version=\"1.1\" creator=\"발자취\" xmlns=\"http://www.topografix.com/GPX/1/1\">\n")
        sb.append("  <metadata><name>").append(esc(trip.name)).append("</name><time>")
            .append(iso(trip.startedAt)).append("</time></metadata>\n")
        markers.forEach { m ->
            sb.append("  <wpt lat=\"").append(coord(m.latitude)).append("\" lon=\"").append(coord(m.longitude))
                .append("\"><time>").append(iso(m.createdAt)).append("</time><name>")
                .append(esc(m.title)).append("</name>")
            if (m.memo.isNotBlank()) sb.append("<desc>").append(esc(m.memo)).append("</desc>")
            sb.append("</wpt>\n")
        }
        sb.append("  <trk><name>").append(esc(trip.name)).append("</name><type>")
            .append(esc(trip.activityType)).append("</type>\n")
        segments(points).forEach { seg ->
            sb.append("    <trkseg>\n")
            seg.forEach { p ->
                sb.append("      <trkpt lat=\"").append(coord(p.latitude)).append("\" lon=\"")
                    .append(coord(p.longitude)).append("\"><time>").append(iso(p.recordedAt))
                    .append("</time></trkpt>\n")
            }
            sb.append("    </trkseg>\n")
        }
        sb.append("  </trk>\n</gpx>\n")
        return sb.toString()
    }

    private fun kml(trip: Trip, points: List<TrackPoint>, markers: List<PlaceMarker>): String {
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        sb.append("<kml xmlns=\"http://www.opengis.net/kml/2.2\">\n<Document>\n")
        sb.append("  <name>").append(esc(trip.name)).append("</name>\n")
        // 색상은 aabbggrr 순서 (#1E88E5)
        sb.append("  <Style id=\"route\"><LineStyle><color>ffe5881e</color><width>4</width></LineStyle></Style>\n")
        markers.forEach { m ->
            sb.append("  <Placemark><name>").append(esc(m.title)).append("</name>")
            if (m.memo.isNotBlank()) sb.append("<description>").append(esc(m.memo)).append("</description>")
            sb.append("<Point><coordinates>").append(coord(m.longitude)).append(',')
                .append(coord(m.latitude)).append(",0</coordinates></Point></Placemark>\n")
        }
        segments(points).filter { it.size >= 2 }.forEachIndexed { i, seg ->
            sb.append("  <Placemark><name>").append(esc(trip.name)).append(" 구간 ").append(i + 1)
                .append("</name><styleUrl>#route</styleUrl><LineString><tessellate>1</tessellate><coordinates>")
            seg.forEach { p ->
                sb.append(coord(p.longitude)).append(',').append(coord(p.latitude)).append(",0 ")
            }
            sb.append("</coordinates></LineString></Placemark>\n")
        }
        sb.append("</Document>\n</kml>\n")
        return sb.toString()
    }

    private fun csv(trip: Trip, points: List<TrackPoint>, markers: List<PlaceMarker>): String {
        val sb = StringBuilder("\uFEFF") // 엑셀에서 한글이 깨지지 않게 BOM을 붙임
        sb.append("type,segment,time,time_ms,latitude,longitude,accuracy,title,memo\n")
        points.sortedBy { it.recordedAt }.forEach { p ->
            sb.append("point,").append(p.segment).append(',').append(iso(p.recordedAt)).append(',')
                .append(p.recordedAt).append(',').append(coord(p.latitude)).append(',')
                .append(coord(p.longitude)).append(',').append(String.format(Locale.US, "%.1f", p.accuracy))
                .append(",,\n")
        }
        markers.forEach { m ->
            sb.append("marker,,").append(iso(m.createdAt)).append(',').append(m.createdAt).append(',')
                .append(coord(m.latitude)).append(',').append(coord(m.longitude)).append(",,")
                .append(csvField(m.title)).append(',').append(csvField(m.memo)).append('\n')
        }
        return sb.toString()
    }

    private fun coord(v: Double) = String.format(Locale.US, "%.7f", v)
    private fun iso(ms: Long) = Instant.ofEpochMilli(ms).toString()

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        .replace("\"", "&quot;").replace("'", "&apos;")

    private fun csvField(s: String): String =
        if (s.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + s.replace("\"", "\"\"") + "\"" else s
}