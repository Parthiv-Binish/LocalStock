package com.localstock.app.backup

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AutoBackupWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val database = applicationContext.getDatabasePath("localstock.db")
        if (!database.exists() || database.length() == 0L) return Result.success()
        val folder = File(applicationContext.filesDir, "auto-backups")
        if (!folder.exists() && !folder.mkdirs()) return Result.retry()
        val timestamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(Date())
        val destination = File(folder, "localstock-$timestamp.db")
        val temporary = File(folder, "localstock-$timestamp.tmp")
        return try {
            val sqlite = SQLiteDatabase.openDatabase(database.absolutePath, null, SQLiteDatabase.OPEN_READWRITE)
            try {
                val cursor = sqlite.rawQuery("PRAGMA wal_checkpoint(FULL)", null)
                cursor.use {
                    if (!it.moveToFirst() || it.getInt(0) != 0) return Result.retry()
                }
            } finally { sqlite.close() }
            FileOutputStream(temporary).use { output ->
                database.inputStream().use { it.copyTo(output) }
                output.fd.sync()
            }
            check(temporary.renameTo(destination)) { "Could not finalize automatic backup." }
            folder.listFiles()
                ?.filter { it.isFile && it.name.endsWith(".db") }
                ?.sortedByDescending { it.lastModified() }
                ?.drop(7)
                ?.forEach { it.delete() }
            Result.success()
        } catch (_: Exception) {
            temporary.delete()
            Result.retry()
        }
    }
}
