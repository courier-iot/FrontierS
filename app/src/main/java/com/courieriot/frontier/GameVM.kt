package com.courieriot.frontier

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.courieriot.frontier.game.AfkReport
import com.courieriot.frontier.game.Game
import com.courieriot.frontier.game.Save
import com.courieriot.frontier.game.StationKind
import java.io.File

enum class Tab(val label: String) {
    GEAR("GEAR"), STATS("STATS"), TALENTS("TALENTS"), FORGE("FORGE"), SHOP("TRADER"), MAP("MAP"), CREW("CREW")
}

class GameVM(app: Application) : AndroidViewModel(app) {
    val game = Game()

    var frame by mutableLongStateOf(0L)
    /** Bumped when menu data changes (user actions instantly, game events at most once a second). */
    var ui by mutableIntStateOf(0)
    /** Fast tick for the HP/XP bars only. */
    var hud by mutableIntStateOf(0)
    var panel by mutableStateOf<Tab?>(null)
    var worldMap by mutableStateOf(false)
    var creating by mutableStateOf(false)
    var report by mutableStateOf<AfkReport?>(null)
    var toast by mutableStateOf<String?>(null)
    var heroCount by mutableIntStateOf(0)

    private val file = File(app.filesDir, "frontier_save.json")
    private val backup = File(app.filesDir, "frontier_save.bak")
    private var uiAcc = 0f
    private var hudAcc = 0f
    private var dataPending = false
    private var saveAcc = 0f
    private var paused = false

    init {
        load()
        val h = game.hero
        if (h != null) {
            game.claimAfk(h)
            game.resumeHero(h)
        }
        heroCount = game.acc.heroes.size
        popReport()
    }

    private fun load() {
        val text = runCatching { file.readText() }.getOrNull()
            ?: runCatching { backup.readText() }.getOrNull()
            ?: return
        Save.decode(text)?.let { game.acc = it }
    }

    fun save() {
        if (game.acc.heroes.isEmpty()) return
        game.acc.lastSeen = System.currentTimeMillis()
        val text = Save.encode(game.acc)
        runCatching {
            if (file.exists()) file.copyTo(backup, overwrite = true)
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(text)
            if (!tmp.renameTo(file)) {
                file.writeText(text)
                tmp.delete()
            }
        }
    }

    fun step(dt: Float) {
        if (paused) return
        game.step(dt)
        frame++
        uiAcc += dt
        hudAcc += dt
        saveAcc += dt
        if (game.dirty) {
            game.dirty = false
            dataPending = true
        }
        if (hudAcc >= 0.12f) {
            hudAcc = 0f
            hud++
        }
        if (dataPending && uiAcc >= 1f) {
            uiAcc = 0f
            dataPending = false
            ui++
            popReport()
        }
        if (toast != game.toastMsg) toast = game.toastMsg
        game.openStation?.let {
            game.openStation = null
            panel = when (it) {
                StationKind.TRADER -> Tab.SHOP
                StationKind.FORGE -> Tab.FORGE
                StationKind.STARMAP -> { worldMap = true; null }
                StationKind.BUNKS -> Tab.CREW
            }
        }
        if (saveAcc >= 20f) {
            saveAcc = 0f
            save()
        }
    }

    fun refresh() {
        ui++
        heroCount = game.acc.heroes.size
        toast = game.toastMsg
        popReport()
    }

    private fun popReport() {
        if (report == null && game.pendingReports.isNotEmpty()) {
            report = game.pendingReports.removeAt(0)
        }
    }

    fun dismissReport() {
        report = null
        popReport()
    }

    fun tapWorld(wx: Float, wy: Float) {
        game.world.tap(wx, wy)
    }

    fun togglePanel(t: Tab) {
        if (t == Tab.MAP) {
            worldMap = true
            return
        }
        panel = if (panel == t) null else t
    }

    fun act(block: Game.() -> Unit) {
        game.block()
        game.dirty = true
        uiAcc = 0f
        refresh()
    }

    fun onPause() {
        if (paused) return
        paused = true
        game.parkActive()
        save()
    }

    fun onResume() {
        if (!paused) return
        paused = false
        val h = game.hero ?: return
        game.claimAfk(h)
        // keep the live world as it was; just restart its AFK clock
        refresh()
    }

    override fun onCleared() {
        save()
        super.onCleared()
    }
}
