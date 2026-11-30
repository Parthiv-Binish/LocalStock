package com.localstock.app.backup

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import com.localstock.app.data.LocalStockDatabase
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object DatabaseBackup {
    private const val DATABASE_NAME = "localstock.db"
    private const val MAX_DATABASE_BYTES = 128L * 1024L * 1024L

    fun export(context: Context, destination: Uri) {
        val database = context.getDatabasePath(DATABASE_NAME)
        require(database.isFile && database.length() > 0) { "There is no database to back up yet." }
        val checkpointDb = SQLiteDatabase.openDatabase(database.absolutePath, null, SQLiteDatabase.OPEN_READWRITE)
        val databaseVersion = try {
            checkpointDb.rawQuery("PRAGMA wal_checkpoint(FULL)", null).use {
                require(it.moveToFirst() && it.getInt(0) == 0) { "Database is busy. Try the backup again." }
            }
            checkpointDb.version
        } finally { checkpointDb.close() }
        val digest = sha256(database)
        context.contentResolver.openOutputStream(destination)?.use { raw ->
            ZipOutputStream(raw).use { zip ->
                zip.putNextEntry(ZipEntry(DATABASE_NAME))
                FileInputStream(database).use { it.copyTo(zip) }
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("manifest.txt"))
                zip.write(("format=LocalStockBackup\nversion=1\ndatabaseVersion=$databaseVersion\nsha256=$digest\n").toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        } ?: error("Could not open the backup destination.")
    }

    /** Restores only after validating the archive, digest and SQLite integrity. */
    fun restore(context: Context, source: Uri, db: LocalStockDatabase) {
        val staging = File(context.cacheDir, "localstock-restore-${System.currentTimeMillis()}")
        check(staging.mkdirs()) { "Could not create a temporary restore folder." }
        val incoming = File(staging, DATABASE_NAME)
        try {
            var manifest = ""
            var databaseSeen = false
            context.contentResolver.openInputStream(source)?.use { input ->
                ZipInputStream(input).use { zip ->
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        require(!entry.isDirectory && entry.name in setOf(DATABASE_NAME, "manifest.txt")) {
                            "Backup contains an unexpected file."
                        }
                        val output = if (entry.name == DATABASE_NAME) incoming else File(staging, "manifest.txt")
                        FileOutputStream(output).use { out ->
                            val buffer = ByteArray(8192)
                            var total = 0L
                            while (true) {
                                val count = zip.read(buffer)
                                if (count <= 0) break
                                total += count
                                require(total <= MAX_DATABASE_BYTES) { "Backup file is too large." }
                                out.write(buffer, 0, count)
                            }
                        }
                        if (entry.name == DATABASE_NAME) databaseSeen = true
                        zip.closeEntry()
                    }
                }
            } ?: error("Could not read the selected backup.")
            require(databaseSeen && incoming.isFile) { "This is not a LocalStock backup." }
            manifest = File(staging, "manifest.txt").takeIf { it.exists() }?.readText() ?: ""
            require("format=LocalStockBackup" in manifest && "version=1" in manifest) { "Unsupported backup format." }
            val databaseVersion = manifest.lineSequence().firstOrNull { it.startsWith("databaseVersion=") }?.substringAfter("=")?.toIntOrNull()
                ?: error("Database version is missing from this backup.")
            require(databaseVersion in 1..3) { "This backup was created by an unsupported database version." }
            val expected = manifest.lineSequence().firstOrNull { it.startsWith("sha256=") }?.substringAfter("=")
                ?: error("Backup checksum is missing.")
            require(expected.equals(sha256(incoming), ignoreCase = true)) { "Backup checksum does not match." }
            val checkDb = SQLiteDatabase.openDatabase(incoming.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
            try {
                val cursor = checkDb.rawQuery("PRAGMA integrity_check", null)
                cursor.use {
                    require(it.moveToFirst() && it.getString(0) == "ok") { "Backup database failed integrity validation." }
                }
            } finally { checkDb.close() }

            db.close()
            val live = context.getDatabasePath(DATABASE_NAME)
            val backupFolder = File(context.filesDir, "backups")
            check(backupFolder.exists() || backupFolder.mkdirs()) { "Could not create restore safety folder." }
            val previous = File(backupFolder, "pre-restore-${System.currentTimeMillis()}.db")
            if (live.exists()) live.copyTo(previous, overwrite = true)
            try {
                incoming.copyTo(live, overwrite = true)
                File(live.parentFile, "$DATABASE_NAME-wal").delete()
                File(live.parentFile, "$DATABASE_NAME-shm").delete()
            } catch (failure: Exception) {
                if (previous.exists()) previous.copyTo(live, overwrite = true)
                throw failure
            }
        } finally {
            staging.deleteRecursively()
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(8192)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
