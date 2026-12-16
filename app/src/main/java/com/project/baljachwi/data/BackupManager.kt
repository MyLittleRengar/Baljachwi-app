package com.project.baljachwi.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import androidx.core.content.edit
import androidx.core.net.toUri

object BackupManager {
    private const val PREFS = "backup"
    private const val KEY_FOLDER = "folder_uri"
    private const val KEY_LAST = "last_at"
    private const val KEEP = 4 // 최근 백업 4개만 남김

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun folderUri(c: Context): Uri? = prefs(c).getString(KEY_FOLDER, null)?.toUri()

    fun folderName(c: Context): String? =
        folderUri(c)?.let { DocumentFile.fromTreeUri(c, it)?.name }

    fun setFolder(c: Context, uri: Uri) {
        prefs(c).edit { putString(KEY_FOLDER, uri.toString()) }
    }

    fun clearFolder(c: Context) {
        folderUri(c)?.let {
            try {
                c.contentResolver.releasePersistableUriPermission(
                    it, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
        }
        prefs(c).edit { remove(KEY_FOLDER) }
    }

    fun lastBackupAt(c: Context): Long = prefs(c).getLong(KEY_LAST, 0L)

    /** 모든 기록을 GPX 파일로 ZIP에 담아 out에 씀. 담은 기록 수를 돌려줌 */
    suspend fun writeZip(context: Context, out: OutputStream): Int = withContext(Dispatchers.IO) {
        val db = BaljachwiDatabase.get(context)
        val trips = db.tripDao().getAll()
            .filter { it.deletedAt == null && it.endedAt != null }
            .sortedBy { it.startedAt }
        val dateFmt = SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.KOREA)
        val used = HashSet<String>()
        var count = 0
        ZipOutputStream(BufferedOutputStream(out)).use { zip ->
            for (t in trips) {
                val points = db.trackPointDao().getByTrip(t.id)
                val markers = db.placeMarkerDao().getByTripOnce(t.id)
                val gpx = TripExporter.build(ExportFormat.GPX, t, points, markers)
                val base = "${dateFmt.format(Date(t.startedAt))}_${TripExporter.fileName(t, ExportFormat.GPX)}"
                var name = base
                var n = 2
                while (!used.add(name)) name = "(${n++})_$base"
                zip.putNextEntry(ZipEntry(name))
                zip.write(gpx.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                count++
            }
        }
        count
    }

    /** 고른 폴더에 백업 ZIP을 만들고 오래된 백업을 정리함 */
    suspend fun runToFolder(context: Context): Int = withContext(Dispatchers.IO) {
        val uri = folderUri(context) ?: throw IllegalStateException("백업 폴더를 먼저 골라 주세요")
        val dir = DocumentFile.fromTreeUri(context, uri)
            ?: throw IllegalStateException("백업 폴더를 열 수 없어요. 폴더를 다시 골라 주세요")
        if (!dir.canWrite()) throw IllegalStateException("백업 폴더에 쓸 수 없어요. 폴더를 다시 골라 주세요")

        val name = "baljachwi-backup-${SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())}.zip"
        val file = dir.createFile("application/zip", name)
            ?: throw IllegalStateException("백업 파일을 만들 수 없어요")
        val out = context.contentResolver.openOutputStream(file.uri)
            ?: throw IllegalStateException("백업 파일을 열 수 없어요")
        val count = writeZip(context, out)

        dir.listFiles()
            .filter { it.name?.startsWith("baljachwi-backup-") == true && it.name?.endsWith(".zip") == true }
            .sortedByDescending { it.name }
            .drop(KEEP)
            .forEach { it.delete() }

        prefs(context).edit { putLong(KEY_LAST, System.currentTimeMillis()) }
        count
    }
}