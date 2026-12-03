package com.courieriot.frontier.platform

import android.content.Context
import android.content.Intent
import android.net.Uri
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Update check against this app's GitHub releases (no Google services). If a newer "vX.Y.Z" release
 * exists, the title screen shows a banner that opens the app store.
 */
object Updates {
    private const val API = "https://api.github.com/repos/courier-iot/FrontierS/releases/latest"

    /** Where "GET UPDATE" goes. Set this to your app store's link; it falls back to the GitHub release page. */
    const val STORE_URL = "https://github.com/courier-iot/FrontierS/releases/latest"

    /** Latest release tag (e.g. "v1.9.0"), or null if offline / not reachable. Call off the main thread. */
    fun latestTag(): String? = runCatching {
        val c = URL(API).openConnection() as HttpURLConnection
        c.connectTimeout = 6000
        c.readTimeout = 6000
        c.setRequestProperty("Accept", "application/vnd.github+json")
        c.setRequestProperty("User-Agent", "FrontierS")
        try {
            if (c.responseCode != 200) return null
            val body = c.inputStream.bufferedReader().use { it.readText() }
            JSONObject(body).optString("tag_name").takeIf { it.isNotBlank() }
        } finally {
            c.disconnect()
        }
    }.getOrNull()

    /** True if [tag] ("v1.9.0") is newer than [current] ("1.8.1"). */
    fun isNewer(tag: String, current: String): Boolean {
        fun parts(s: String) = s.trim().removePrefix("v").split('.').map { it.takeWhile { c -> c.isDigit() }.toIntOrNull() ?: 0 }
        val a = parts(tag)
        val b = parts(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    fun openStore(ctx: Context) {
        runCatching {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(STORE_URL)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
