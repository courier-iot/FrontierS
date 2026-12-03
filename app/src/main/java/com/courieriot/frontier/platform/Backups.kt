package com.courieriot.frontier.platform

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.courieriot.frontier.game.Save
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Save slots on the device, plus backups to a folder the player picks (Downloads, SD card, a synced folder...).
 * Saves in the app's own storage are removed on uninstall, so the backup folder is what survives.
 */
object Backups {
    const val SLOTS = 3
    const val KEEP = 5

    fun slotFile(ctx: Context, slot: Int) = File(ctx.filesDir, "slot$slot.json")
    private fun bakFile(ctx: Context, slot: Int) = File(ctx.filesDir, "slot$slot.bak")

    /** Moves the single pre-1.3 save into slot 1. */
    fun migrate(ctx: Context) {
        val old = File(ctx.filesDir, "frontier_save.json")
        val s1 = slotFile(ctx, 1)
        if (old.exists() && !s1.exists()) old.renameTo(s1)
    }

    fun readSlot(ctx: Context, slot: Int): String? = runCatching { slotFile(ctx, slot).readText() }.getOrNull()

    fun writeSlot(ctx: Context, slot: Int, text: String) {
        runCatching {
            val f = slotFile(ctx, slot)
            if (f.exists()) f.copyTo(bakFile(ctx, slot), overwrite = true)
            val tmp = File(ctx.filesDir, "slot$slot.tmp")
            tmp.writeText(text)
            if (!tmp.renameTo(f)) {
                f.writeText(text)
                tmp.delete()
            }
        }
    }

    fun deleteSlot(ctx: Context, slot: Int) {
        slotFile(ctx, slot).delete()
        bakFile(ctx, slot).delete()
    }

    /**
     * Save health check: returns the best readable save for a slot and where it came from.
     * Order: main file → previous save (.bak) → newest copy in the backup folder.
     */
    fun loadHealthy(ctx: Context, slot: Int): Pair<String, String>? {
        readSlot(ctx, slot)?.let { if (Save.isValid(it)) return it to "save" }
        runCatching { bakFile(ctx, slot).readText() }.getOrNull()?.let { if (Save.isValid(it)) return it to "previous save" }
        newestInFolder(ctx, slot)?.let { if (Save.isValid(it)) return it to "backup folder" }
        return null
    }

    /**
     * If [text] is from an older save format, keeps an untouched copy (in the app, and in the backup
     * folder if set) before the game upgrades it, so a bad migration can never cost progress.
     */
    fun keepPreMigration(ctx: Context, slot: Int, text: String) {
        val v = runCatching { org.json.JSONObject(text).optInt("v", Save.VERSION) }.getOrDefault(Save.VERSION)
        if (v >= Save.VERSION) return
        val name = "slot$slot-before-v${Save.VERSION}.json"
        val f = File(ctx.filesDir, name)
        if (f.exists()) return
        runCatching { f.writeText(text) }
        runCatching { writeFolderFile(ctx, "frontier-$name", text) }
    }

    fun slotExists(ctx: Context, slot: Int): Boolean = slotFile(ctx, slot).exists() || bakFile(ctx, slot).exists()

    // ---------------- export / import (single files via the system file picker) ----------------

    fun writeUri(ctx: Context, uri: Uri, text: String): Boolean = runCatching {
        ctx.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray()) } != null
    }.getOrDefault(false)

    fun readUri(ctx: Context, uri: Uri): String? = runCatching {
        ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
    }.getOrNull()

    fun exportName(slot: Int): String =
        "FrontierS-slot$slot-" + SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date()) + ".json"

    // ---------------- rolling backups to a folder ----------------

    fun keepFolder(ctx: Context, uri: Uri) {
        runCatching {
            ctx.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }
    }

    private fun folder(ctx: Context): DocumentFile? {
        val u = Settings.backupFolder(ctx) ?: return null
        return runCatching { DocumentFile.fromTreeUri(ctx, Uri.parse(u)) }.getOrNull()?.takeIf { it.canWrite() }
    }

    /** Writes a backup of every slot to the folder and keeps the newest [KEEP] per slot. */
    fun backupAll(ctx: Context): Int {
        val dir = folder(ctx) ?: return 0
        var n = 0
        for (slot in 1..SLOTS) {
            val text = readSlot(ctx, slot) ?: continue
            if (!Save.isValid(text)) continue
            val f = dir.createFile("application/json", exportName(slot).removeSuffix(".json")) ?: continue
            if (writeUri(ctx, f.uri, text)) n++
            val old = dir.listFiles()
                .filter { (it.name ?: "").startsWith("FrontierS-slot$slot-") }
                .sortedByDescending { it.name }
            old.drop(KEEP).forEach { it.delete() }
        }
        if (n > 0) Settings.markBackup(ctx, System.currentTimeMillis())
        return n
    }

    /** Reads a named file from the backup folder (used for content overrides). */
    fun readFolderFile(ctx: Context, name: String): String? {
        val dir = folder(ctx) ?: return null
        val f = dir.findFile(name) ?: return null
        return readUri(ctx, f.uri)
    }

    fun writeFolderFile(ctx: Context, name: String, text: String): Boolean {
        val dir = folder(ctx) ?: return false
        dir.findFile(name)?.delete()
        val f = dir.createFile("application/json", name.removeSuffix(".json")) ?: return false
        return writeUri(ctx, f.uri, text)
    }

    fun newestInFolder(ctx: Context, slot: Int): String? {
        val dir = folder(ctx) ?: return null
        val f = dir.listFiles()
            .filter { (it.name ?: "").startsWith("FrontierS-slot$slot-") }
            .maxByOrNull { it.name ?: "" } ?: return null
        return readUri(ctx, f.uri)
    }

    /** Nightly backup job (~3 AM), runs even when the game is closed. */
    fun schedule(ctx: Context, on: Boolean) {
        val wm = WorkManager.getInstance(ctx)
        if (!on) {
            wm.cancelUniqueWork("nightly-backup")
            return
        }
        val now = Calendar.getInstance()
        val next = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 3)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            if (before(now)) add(Calendar.DAY_OF_YEAR, 1)
        }
        val req = PeriodicWorkRequestBuilder<BackupWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(next.timeInMillis - now.timeInMillis, TimeUnit.MILLISECONDS)
            .build()
        wm.enqueueUniquePeriodicWork("nightly-backup", ExistingPeriodicWorkPolicy.UPDATE, req)
    }
}

class BackupWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        if (Settings.nightlyOn(applicationContext)) Backups.backupAll(applicationContext)
        return Result.success()
    }
}
