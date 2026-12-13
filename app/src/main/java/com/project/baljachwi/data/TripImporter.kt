package com.project.baljachwi.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Xml
import androidx.room.withTransaction
import com.project.baljachwi.data.remote.SyncWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.time.Instant
import java.time.OffsetDateTime
import java.util.UUID

object TripImporter {

    class ImportException(message: String) : Exception(message)

    data class Result(val tripId: String, val points: Int, val markers: Int)

    private class Parsed {
        var name: String? = null
        var activity: String? = null
        var baseTimeMs: Long? = null
        val points = ArrayList<RawPoint>()
        val markers = ArrayList<RawMarker>()
    }

    private data class RawPoint(val segment: Int, val lat: Double, val lon: Double, val timeMs: Long?)
    private data class RawMarker(val lat: Double, val lon: Double, val title: String, val memo: String)

    suspend fun import(context: Context, uri: Uri): Result = withContext(Dispatchers.IO) {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw ImportException("파일을 열 수 없어요")
        if (bytes.isEmpty()) throw ImportException("빈 파일이에요")

        val parsed = try {
            parse(bytes)
        } catch (e: ImportException) {
            throw e
        } catch (e: Exception) {
            throw ImportException("파일을 읽지 못했어요. GPX, KML, CSV 형식이 맞는지 확인해 주세요.")
        }

        val raw = parsed.points.filter { it.lat in -90.0..90.0 && it.lon in -180.0..180.0 }
        if (raw.isEmpty() && parsed.markers.isEmpty()) throw ImportException("가져올 경로나 마커가 없어요")

        // 시간이 없는 점은 5초 간격으로 가정하고, 시간이 겹치지 않게 순서대로 증가시킴
        val tripId = UUID.randomUUID().toString()
        var prev = (parsed.baseTimeMs ?: System.currentTimeMillis()) - 5_000L
        val points = raw.map { r ->
            var t = r.timeMs ?: (prev + 5_000L)
            if (t <= prev) t = prev + 1
            prev = t
            TrackPoint(
                tripId = tripId, latitude = r.lat, longitude = r.lon,
                accuracy = 10f, recordedAt = t, segment = r.segment
            )
        }
        val start = points.firstOrNull()?.recordedAt ?: System.currentTimeMillis()
        val end = points.lastOrNull()?.recordedAt ?: start

        val fileName = displayName(context, uri)?.substringBeforeLast('.')
        val trip = Trip(
            id = tripId,
            name = (parsed.name?.takeIf { it.isNotBlank() } ?: fileName?.takeIf { it.isNotBlank() } ?: "가져온 기록").take(50),
            startedAt = start,
            endedAt = end,
            isSynced = false,
            activityType = mapActivity(parsed.activity)
        )
        val markers = parsed.markers
            .filter { it.lat in -90.0..90.0 && it.lon in -180.0..180.0 }
            .map {
                PlaceMarker(
                    tripId = tripId, latitude = it.lat, longitude = it.lon,
                    title = it.title.take(50), memo = it.memo, createdAt = start
                )
            }

        val db = BaljachwiDatabase.get(context)
        db.withTransaction {
            db.tripDao().insert(trip)
            points.chunked(2000).forEach { db.trackPointDao().insertAll(it) }
            markers.forEach { db.placeMarkerDao().insert(it) }
        }
        SyncWorker.enqueueNow(context)
        Result(tripId, points.size, markers.size)
    }

    private fun displayName(context: Context, uri: Uri): String? =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }

    private fun mapActivity(raw: String?): String {
        val s = raw?.lowercase() ?: return ActivityType.OTHER.key
        return when {
            "run" in s || "달리" in s -> ActivityType.RUN.key
            "bik" in s || "cycl" in s || "자전거" in s -> ActivityType.BIKE.key
            "walk" in s || "hik" in s || "걷" in s -> ActivityType.WALK.key
            "car" in s || "driv" in s || "자동차" in s -> ActivityType.CAR.key
            else -> ActivityType.OTHER.key
        }
    }

    // ---- 형식 판별 ----

    private fun parse(bytes: ByteArray): Parsed {
        val head = String(bytes, 0, minOf(bytes.size, 1024), Charsets.UTF_8)
            .trimStart('\uFEFF', ' ', '\n', '\r', '\t')
        return if (head.startsWith("<")) parseXml(bytes) else parseCsv(String(bytes, Charsets.UTF_8))
    }

    private fun parseXml(bytes: ByteArray): Parsed {
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), null)
        var event = parser.eventType
        while (event != XmlPullParser.START_TAG && event != XmlPullParser.END_DOCUMENT) event = parser.next()
        return when (local(parser.name).lowercase()) {
            "gpx" -> parseGpx(parser)
            "kml" -> parseKml(parser)
            else -> throw ImportException("GPX, KML, CSV 파일만 가져올 수 있어요")
        }
    }

    private fun local(name: String) = name.substringAfter(':')

    private fun parseTime(text: String): Long? = try {
        OffsetDateTime.parse(text).toInstant().toEpochMilli()
    } catch (_: Exception) {
        try {
            Instant.parse(text).toEpochMilli()
        } catch (_: Exception) {
            text.toLongOrNull()
        }
    }

    // ---- GPX ----

    private fun parseGpx(p: XmlPullParser): Parsed {
        val out = Parsed()
        val path = ArrayList<String>()
        var seg = -1
        var lat = Double.NaN
        var lon = Double.NaN
        var time: Long? = null
        var name = ""
        var desc = ""

        var event = p.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val n = local(p.name)
                    val parent = path.lastOrNull()
                    when (n) {
                        "name", "desc", "time", "type" -> {
                            val text = p.nextText().trim() // 끝 태그까지 읽어서 path에는 넣지 않음
                            when (parent) {
                                "trkpt", "rtept" -> if (n == "time") time = parseTime(text)
                                "wpt" -> when (n) {
                                    "name" -> name = text
                                    "desc" -> desc = text
                                    "time" -> time = parseTime(text)
                                }
                                "trk", "rte" -> when (n) {
                                    "name" -> if (out.name == null) out.name = text
                                    "type" -> out.activity = text
                                }
                                "metadata" -> when (n) {
                                    "name" -> if (out.name == null) out.name = text
                                    "time" -> out.baseTimeMs = parseTime(text)
                                }
                            }
                        }
                        else -> {
                            path.add(n)
                            when (n) {
                                "trkseg", "rte" -> seg++
                                "trkpt", "rtept", "wpt" -> {
                                    lat = p.getAttributeValue(null, "lat")?.toDoubleOrNull() ?: Double.NaN
                                    lon = p.getAttributeValue(null, "lon")?.toDoubleOrNull() ?: Double.NaN
                                    time = null
                                    name = ""
                                    desc = ""
                                }
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val n = local(p.name)
                    if (path.isNotEmpty() && path.last() == n) path.removeAt(path.lastIndex)
                    when (n) {
                        "trkpt", "rtept" ->
                            if (lat.isFinite() && lon.isFinite()) out.points.add(RawPoint(seg.coerceAtLeast(0), lat, lon, time))
                        "wpt" ->
                            if (lat.isFinite() && lon.isFinite()) out.markers.add(RawMarker(lat, lon, name.ifBlank { "마커" }, desc))
                    }
                }
            }
            event = p.next()
        }
        return out
    }

    // ---- KML (구글 어스의 gx:Track 포함) ----

    private fun parseKml(p: XmlPullParser): Parsed {
        val out = Parsed()
        var inPlacemark = false
        var pmName = ""
        var pmDesc = ""
        var geom = ""
        var pointLat = Double.NaN
        var pointLon = Double.NaN
        var seg = -1
        val whens = ArrayList<Long?>()
        var coordIndex = 0

        var event = p.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (val n = local(p.name)) {
                    "Placemark" -> {
                        inPlacemark = true
                        pmName = ""
                        pmDesc = ""
                        pointLat = Double.NaN
                        pointLon = Double.NaN
                        geom = ""
                    }
                    "Point", "LineString" -> geom = n
                    "Track" -> {
                        geom = "Track"
                        seg++
                        whens.clear()
                        coordIndex = 0
                        if (out.name == null && pmName.isNotBlank()) out.name = pmName
                    }
                    "name" -> {
                        val t = p.nextText().trim()
                        if (inPlacemark) pmName = t else if (out.name == null) out.name = t
                    }
                    "description" -> {
                        val t = p.nextText().trim()
                        if (inPlacemark) pmDesc = t
                    }
                    "when" -> whens.add(parseTime(p.nextText().trim()))
                    "coord" -> { // "경도 위도 고도"
                        val parts = p.nextText().trim().split(Regex("\\s+"))
                        val lon = parts.getOrNull(0)?.toDoubleOrNull()
                        val lat = parts.getOrNull(1)?.toDoubleOrNull()
                        if (lat != null && lon != null) {
                            out.points.add(RawPoint(seg.coerceAtLeast(0), lat, lon, whens.getOrNull(coordIndex)))
                        }
                        coordIndex++
                    }
                    "coordinates" -> {
                        val coords = p.nextText().trim().split(Regex("\\s+")).mapNotNull { tok ->
                            val a = tok.split(',')
                            val lon = a.getOrNull(0)?.toDoubleOrNull()
                            val lat = a.getOrNull(1)?.toDoubleOrNull()
                            if (lat != null && lon != null) lat to lon else null
                        }
                        if (geom == "Point") {
                            coords.firstOrNull()?.let { (la, lo) ->
                                pointLat = la
                                pointLon = lo
                            }
                        } else if (coords.isNotEmpty()) {
                            seg++
                            coords.forEach { (la, lo) -> out.points.add(RawPoint(seg, la, lo, null)) }
                            if (out.name == null && pmName.isNotBlank()) out.name = pmName
                        }
                    }
                }
                XmlPullParser.END_TAG -> if (local(p.name) == "Placemark") {
                    if (pointLat.isFinite() && pointLon.isFinite()) {
                        out.markers.add(RawMarker(pointLat, pointLon, pmName.ifBlank { "마커" }, pmDesc))
                    }
                    inPlacemark = false
                    geom = ""
                }
            }
            event = p.next()
        }
        return out
    }

    // ---- CSV ----

    private fun parseCsv(text: String): Parsed {
        val rows = readCsv(text.removePrefix("\uFEFF"))
        if (rows.size < 2) throw ImportException("CSV에 데이터가 없어요")
        val header = rows[0].map { it.trim().lowercase() }
        fun idx(vararg names: String): Int? =
            names.firstNotNullOfOrNull { n -> header.indexOf(n).takeIf { it >= 0 } }

        val iLat = idx("latitude", "lat") ?: throw ImportException("CSV에 latitude(lat) 열이 없어요")
        val iLon = idx("longitude", "lon", "lng") ?: throw ImportException("CSV에 longitude(lon) 열이 없어요")
        val iType = idx("type")
        val iSeg = idx("segment")
        val iMs = idx("time_ms")
        val iTime = idx("time")
        val iTitle = idx("title", "name")
        val iMemo = idx("memo", "desc")

        val out = Parsed()
        for (row in rows.drop(1)) {
            fun f(i: Int?): String = if (i == null) "" else row.getOrNull(i)?.trim() ?: ""
            val lat = f(iLat).toDoubleOrNull() ?: continue
            val lon = f(iLon).toDoubleOrNull() ?: continue
            val time = f(iMs).toLongOrNull() ?: f(iTime).takeIf { it.isNotEmpty() }?.let { parseTime(it) }
            if (f(iType).lowercase() == "marker") {
                out.markers.add(RawMarker(lat, lon, f(iTitle).ifBlank { "마커" }, f(iMemo)))
            } else {
                out.points.add(RawPoint(f(iSeg).toIntOrNull() ?: 0, lat, lon, time))
            }
        }
        return out
    }

    private fun readCsv(text: String): List<List<String>> {
        val rows = ArrayList<List<String>>()
        var row = ArrayList<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') {
                        field.append('"')
                        i++
                    } else inQuotes = false
                } else field.append(c)
            } else when (c) {
                '"' -> inQuotes = true
                ',' -> {
                    row.add(field.toString())
                    field.clear()
                }
                '\n' -> {
                    row.add(field.toString())
                    field.clear()
                    rows.add(row)
                    row = ArrayList()
                }
                '\r' -> {}
                else -> field.append(c)
            }
            i++
        }
        if (field.isNotEmpty() || row.isNotEmpty()) {
            row.add(field.toString())
            rows.add(row)
        }
        return rows
    }
}