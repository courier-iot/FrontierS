package com.courieriot.frontier.platform

import android.content.Context
import android.content.Intent
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Local crash log, no online services: if the game crashes, the error is written to a file inside the
 * app. Next launch it's copied to the backup folder (if one is set) and can be shared from Settings.
 */
object Crash {
    private const val FILE = "crash_last.txt"

    fun install(ctx: Context) {
        val app = ctx.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            runCatching { File(app.filesDir, FILE).writeText(report(app, thread, e)) }
            previous?.uncaughtException(thread, e)
        }
    }

    private fun report(ctx: Context, thread: Thread, e: Throwable): String {
        val sw = StringWriter()
        e.printStackTrace(PrintWriter(sw))
        val ver = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "?"
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        return buildString {
            appendLine("Frontier S crash log")
            appendLine("Version: v$ver")
            appendLine("Time: $time")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("Thread: ${thread.name}")
            appendLine()
            append(sw.toString())
        }
    }

    /** The last crash report, if any. */
    fun last(ctx: Context): String? = runCatching { File(ctx.filesDir, FILE).takeIf { it.exists() }?.readText() }.getOrNull()

    fun clear(ctx: Context) {
        runCatching { File(ctx.filesDir, FILE).delete() }
    }

    /** Copies the crash log to the backup folder once (called on launch). */
    fun copyToFolder(ctx: Context) {
        val text = last(ctx) ?: return
        val marker = File(ctx.filesDir, "crash_copied")
        if (marker.exists() && marker.readText() == text.hashCode().toString()) return
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        if (Backups.writeFolderFile(ctx, "frontier-crash-$stamp.txt", text)) marker.writeText(text.hashCode().toString())
    }

    /** Opens the Android share sheet with the crash log as text (email, chat, notes…). */
    fun share(ctx: Context) {
        val text = last(ctx) ?: return
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Frontier S crash log")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        ctx.startActivity(Intent.createChooser(send, "Share crash log").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
