package com.courieriot.frontier.platform

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Player settings, stored in SharedPreferences (outside the save slots). */
class Settings(context: Context) {
    private val p = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var sfx by mutableFloatStateOf(p.getFloat("sfx", 0.7f))
    var music by mutableFloatStateOf(p.getFloat("music", 0.45f))
    var haptics by mutableStateOf(p.getBoolean("haptics", true))
    var dmgNumbers by mutableStateOf(p.getBoolean("dmgNumbers", true))
    var shake by mutableStateOf(p.getBoolean("shake", true))
    var saver30 by mutableStateOf(p.getBoolean("saver30", false))
    var menuLeft by mutableStateOf(p.getBoolean("menuLeft", false))
    var autoSkills by mutableStateOf(p.getBoolean("autoSkills", true))
    var autoDeposit by mutableStateOf(p.getBoolean("autoDeposit", true))
    var nightly by mutableStateOf(p.getBoolean("nightly", true))
    var backupUri by mutableStateOf(p.getString("backupUri", null))
    var lastBackup by mutableLongStateOf(p.getLong("lastBackup", 0L))
    var lastSlot by mutableStateOf(p.getInt("lastSlot", 1))
    var devMode by mutableStateOf(p.getBoolean("devMode", false))

    fun save() {
        p.edit()
            .putFloat("sfx", sfx)
            .putFloat("music", music)
            .putBoolean("haptics", haptics)
            .putBoolean("dmgNumbers", dmgNumbers)
            .putBoolean("shake", shake)
            .putBoolean("saver30", saver30)
            .putBoolean("menuLeft", menuLeft)
            .putBoolean("autoSkills", autoSkills)
            .putBoolean("autoDeposit", autoDeposit)
            .putBoolean("nightly", nightly)
            .putString("backupUri", backupUri)
            .putLong("lastBackup", lastBackup)
            .putInt("lastSlot", lastSlot)
            .putBoolean("devMode", devMode)
            .apply()
    }

    companion object {
        /** Read-only access for the background backup worker. */
        fun backupFolder(context: Context): String? =
            context.getSharedPreferences("settings", Context.MODE_PRIVATE).getString("backupUri", null)

        fun nightlyOn(context: Context): Boolean =
            context.getSharedPreferences("settings", Context.MODE_PRIVATE).getBoolean("nightly", true)

        fun markBackup(context: Context, time: Long) {
            context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putLong("lastBackup", time).apply()
        }
    }
}
