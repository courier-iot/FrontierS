package com.courieriot.frontier

import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.courieriot.frontier.game.AfkReport
import com.courieriot.frontier.game.Game
import com.courieriot.frontier.game.LoginReward
import com.courieriot.frontier.game.Save
import com.courieriot.frontier.game.ContentIO
import com.courieriot.frontier.game.Sfx
import com.courieriot.frontier.game.StationKind
import com.courieriot.frontier.game.claimAllAfkSafe
import com.courieriot.frontier.game.claimLogin
import com.courieriot.frontier.game.ensureFurnaces
import com.courieriot.frontier.game.loginPending
import com.courieriot.frontier.game.recomputeBoosts
import com.courieriot.frontier.game.refreshDailies
import com.courieriot.frontier.game.startQuest
import com.courieriot.frontier.game.tickRefinery
import com.courieriot.frontier.platform.Audio
import com.courieriot.frontier.platform.Backups
import com.courieriot.frontier.platform.Crash
import com.courieriot.frontier.platform.Notify
import com.courieriot.frontier.platform.Updates
import com.courieriot.frontier.platform.Settings
import com.courieriot.frontier.platform.SpriteSheets
import com.courieriot.frontier.platform.Transfer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Tab(val label: String) {
    GEAR("GEAR"), STATS("STATS"), ABILITIES("ABILITIES"), FORGE("FORGE"), SHOP("TRADER"),
    QUESTS("QUESTS"), CODEX("SHARDS"), MAP("MAP"), CREW("CREW")
}

enum class Screen { TITLE, GAME }

/** Menus that only open by walking up to their building in the Landing Zone. */
val TOWN_ONLY = setOf(Tab.FORGE, Tab.SHOP)

const val CONTENT_FILE = "frontier-content.json"

class GameVM(app: Application) : AndroidViewModel(app) {
    private val ctx: Context get() = getApplication()
    val settings = Settings(app)
    private val audio = Audio()

    var game = Game()
        private set
    var slot = 1
        private set

    var screen by mutableStateOf(Screen.TITLE)
    var frame by mutableLongStateOf(0L)
    /** Bumped when menu data changes (user actions instantly, game events at most once a second). */
    var ui by mutableIntStateOf(0)
    /** Fast tick for the HP/XP bars, hotbar cooldowns and loot log. */
    var hud by mutableIntStateOf(0)
    var panel by mutableStateOf<Tab?>(null)
    var worldMap by mutableStateOf(false)
    var showSettings by mutableStateOf(false)
    /** Dimmed, low-power screen for leaving the game running (tap to wake). */
    var idleScreen by mutableStateOf(false)
    /** Newer release tag found on GitHub ("v1.9.0"), shown as a banner on the title screen. */
    var updateTag by mutableStateOf<String?>(null)
    /** A crash log from the last session exists and can be shared from Settings. */
    var hasCrashLog by mutableStateOf(false)
    var creating by mutableStateOf(false)
    var reports by mutableStateOf<List<AfkReport>>(emptyList())
    var toast by mutableStateOf<String?>(null)
    var heroCount by mutableIntStateOf(0)
    var loginReady by mutableStateOf(false)
    var loginGot by mutableStateOf<LoginReward?>(null)
    var slotsVersion by mutableIntStateOf(0)
    var notice by mutableStateOf<String?>(null)
    var gearChest by mutableStateOf(false)
    var advancing by mutableStateOf(false)
    var forgeTab by mutableIntStateOf(0)
    var upgradeSel by mutableStateOf<String?>(null)

    // transfer
    var sendCode by mutableStateOf<String?>(null)
    var transferStatus by mutableStateOf<String?>(null)
    var pendingImport by mutableStateOf<String?>(null)
    var importSlot by mutableIntStateOf(1)
    private var sender: Transfer.Sender? = null
    private var sendJob: Job? = null

    private var uiAcc = 0f
    private var hudAcc = 0f
    private var saveAcc = 0f
    private var frameAcc = 0f
    private var dataPending = false
    private var paused = false
    private val vibrator: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= 31) {
            (app.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            app.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
    }.getOrNull()

    init {
        Crash.install(app)
        Backups.migrate(app)
        loadContent()
        slot = settings.lastSlot.coerceIn(1, Backups.SLOTS)
        importSlot = slot
        SpriteSheets.load(app)
        applySettings()
        audio.start()
        catchUpBackup()
        Notify.cancelAll(app)
        if (Crash.last(app) != null) {
            hasCrashLog = true
            runCatching { Crash.copyToFolder(app) }
            notice = "Frontier S closed unexpectedly last time. You can share the crash log from Settings › Help."
        }
        checkForUpdate()
    }

    fun appVersion(): String =
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "0"

    private fun checkForUpdate() {
        if (!settings.checkUpdates) return
        viewModelScope.launch(Dispatchers.IO) {
            val tag = Updates.latestTag() ?: return@launch
            if (Updates.isNewer(tag, appVersion())) withContext(Dispatchers.Main) { updateTag = tag }
        }
    }

    fun shareCrashLog() = Crash.share(ctx)

    fun clearCrashLog() {
        Crash.clear(ctx)
        hasCrashLog = false
    }

    // =================================================================
    //  game content (data files)
    // =================================================================

    /**
     * Loads game content: a "frontier-content.json" in the backup folder overrides the built-in
     * assets/content/world1.json, so balance can be tweaked without rebuilding the app.
     */
    private fun loadContent() {
        val builtin = runCatching { ctx.assets.open("content/world1.json").bufferedReader().use { it.readText() } }.getOrNull()
        val override = runCatching { Backups.readFolderFile(ctx, CONTENT_FILE) }.getOrNull()
        if (override != null) {
            val err = ContentIO.load(override)
            if (err == null) {
                notice = "Loaded custom game content from your backup folder ($CONTENT_FILE)."
                return
            }
            notice = "Your $CONTENT_FILE couldn't be used, so the built-in content was loaded.\n$err"
        }
        if (builtin != null) ContentIO.load(builtin)?.let { notice = "Built-in content problem: $it (using defaults)" }
    }

    fun exportContent() {
        val ok = runCatching { Backups.writeFolderFile(ctx, CONTENT_FILE, ContentIO.exportText()) }.getOrDefault(false)
        notice = if (ok) "Wrote $CONTENT_FILE to your backup folder. Edit it and restart the game to use your changes. Delete it to go back to normal."
        else "Pick a backup folder first (Settings → Backups)."
    }

    // =================================================================
    //  slots
    // =================================================================

    fun slotSummary(s: Int): String? {
        val text = Backups.readSlot(ctx, s) ?: return null
        return Save.decode(text)?.let { Save.summary(it) } ?: "Damaged save (will try to recover)"
    }

    fun openSlot(s: Int) {
        if (screen == Screen.GAME) saveNow()
        slot = s
        settings.lastSlot = s
        settings.save()
        val g = Game()
        val healthy = Backups.loadHealthy(ctx, s)
        // before an older save gets upgraded to a new format, keep an untouched copy of it
        if (healthy != null) Backups.keepPreMigration(ctx, s, healthy.first)
        if (healthy != null) {
            Save.decode(healthy.first)?.let { g.acc = it }
            if (healthy.second != "save") notice = "Your save in slot $s was damaged, so it was recovered from your ${healthy.second}."
        }
        game = g
        applySettings()
        g.recomputeBoosts()
        g.ensureFurnaces()
        g.tickRefinery()
        g.hero?.let {
            g.claimAllAfkSafe()
            g.resumeHero(it)
        }
        g.refreshDailies()
        loginReady = g.loginPending()
        heroCount = g.acc.heroes.size
        creating = heroCount == 0
        panel = null
        worldMap = false
        screen = Screen.GAME
        refresh()
        popReports()
    }

    fun deleteSlot(s: Int) {
        Backups.deleteSlot(ctx, s)
        slotsVersion++
    }

    fun toTitle() {
        saveNow()
        screen = Screen.TITLE
        slotsVersion++
    }

    fun saveNow() {
        if (game.acc.heroes.isEmpty()) return
        game.acc.lastSeen = System.currentTimeMillis()
        Backups.writeSlot(ctx, slot, Save.encode(game.acc))
    }

    // =================================================================
    //  export / import / transfer
    // =================================================================

    fun exportName(): String = Backups.exportName(slot)
    fun exportTo(uri: Uri, fromSlot: Int = slot) {
        if (screen == Screen.GAME) saveNow()
        val text = Backups.readSlot(ctx, fromSlot)
        notice = if (text != null && Backups.writeUri(ctx, uri, text)) "Save exported." else "Export failed."
    }

    fun importFrom(uri: Uri) {
        val text = Backups.readUri(ctx, uri)
        if (text == null || !Save.isValid(text)) {
            notice = "That file isn't a Frontier S save."
            return
        }
        pendingImport = text
    }

    /** Writes the pending imported/received save into [importSlot] (backing up what was there). */
    fun confirmImport() {
        val text = pendingImport ?: return
        pendingImport = null
        val target = importSlot
        Backups.readSlot(ctx, target)?.let { old ->
            java.io.File(ctx.filesDir, "slot$target.before-import.json").writeText(old)
        }
        Backups.writeSlot(ctx, target, text)
        slotsVersion++
        notice = "Save loaded into slot $target."
        if (screen == Screen.GAME && target == slot) {
            screen = Screen.TITLE
            openSlot(target)
        }
    }

    fun startSend(fromSlot: Int = slot) {
        if (screen == Screen.GAME) saveNow()
        val text = Backups.readSlot(ctx, fromSlot) ?: run { transferStatus = "Nothing saved in slot $fromSlot yet."; return }
        cancelSend()
        sendJob = viewModelScope.launch {
            val s = withContext(Dispatchers.IO) { runCatching { Transfer.Sender(text) }.getOrNull() }
            if (s?.code == null) {
                transferStatus = "Couldn't start sharing. Connect to Wi-Fi first."
                return@launch
            }
            sender = s
            sendCode = s.code
            transferStatus = "Waiting for the other phone…"
            val ok = s.serve()
            transferStatus = if (ok) "Save sent!" else "No phone connected (timed out)."
            sendCode = null
        }
    }

    fun cancelSend() {
        sender?.close()
        sender = null
        sendJob?.cancel()
        sendCode = null
    }

    fun receive(code: String) {
        transferStatus = "Connecting…"
        viewModelScope.launch {
            val r = Transfer.receive(code)
            if (r.startsWith("!")) {
                transferStatus = r.removePrefix("!")
            } else if (!Save.isValid(r)) {
                transferStatus = "Received data wasn't a valid save."
            } else {
                transferStatus = "Save received!"
                pendingImport = r
            }
        }
    }

    fun setBackupFolder(uri: Uri) {
        Backups.keepFolder(ctx, uri)
        settings.backupUri = uri.toString()
        settings.save()
        backupNow()
    }

    fun backupNow() {
        if (screen == Screen.GAME) saveNow()
        viewModelScope.launch {
            val n = withContext(Dispatchers.IO) { Backups.backupAll(ctx) }
            settings.lastBackup = System.currentTimeMillis()
            notice = if (n > 0) "Backed up $n save slot${if (n > 1) "s" else ""}." else "Pick a backup folder first."
        }
    }

    private fun catchUpBackup() {
        if (!settings.nightly || settings.backupUri == null) return
        if (System.currentTimeMillis() - settings.lastBackup < 24L * 3600 * 1000) return
        viewModelScope.launch(Dispatchers.IO) { Backups.backupAll(ctx) }
    }

    // =================================================================
    //  settings
    // =================================================================

    fun applySettings() {
        audio.sfxVol = settings.sfx
        audio.musicVol = settings.music
        game.autoDeposit = settings.autoDeposit
        game.autoSkills = settings.autoSkills
        settings.save()
        runCatching { Backups.schedule(ctx, settings.nightly && settings.backupUri != null) }
    }

    // =================================================================
    //  frame loop
    // =================================================================

    fun step(dt: Float) {
        if (paused || screen != Screen.GAME || game.acc.heroes.isEmpty()) return
        game.step(dt)
        // frame cap (battery saver) and the dimmed idle screen, which only redraws once a second
        frameAcc += dt
        val cap = if (idleScreen) 1f else settings.fps.toFloat().coerceIn(15f, 60f)
        if (cap >= 59f || frameAcc >= 1f / (cap + 1f)) {
            frameAcc = 0f
            frame++
        }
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
            heroCount = game.acc.heroes.size
            popReports()
        }
        if (toast != game.toastMsg) toast = game.toastMsg
        while (game.sfxQueue.isNotEmpty()) audio.play(game.sfxQueue.removeFirst())
        while (game.hapticQueue.isNotEmpty()) vibrate(game.hapticQueue.removeFirst())
        val m = game.world.map
        audio.theme = when {
            m.town -> 0
            m.boss -> 3
            m.cave -> 2
            else -> 1
        }
        // the Forge and Trader are buildings: their menus close once you leave town
        if (panel in TOWN_ONLY && !game.world.map.town) panel = null
        game.openStation?.let {
            game.openStation = null
            when (it) {
                StationKind.TRADER -> panel = Tab.SHOP
                StationKind.FORGE -> panel = Tab.FORGE
                StationKind.STARMAP -> worldMap = true
                StationKind.BUNKS -> panel = Tab.CREW
                StationKind.QUESTS -> panel = Tab.QUESTS
                StationKind.CHEST -> { gearChest = true; panel = Tab.GEAR }
            }
            audio.play(Sfx.UI)
        }
        if (saveAcc >= 20f) {
            saveAcc = 0f
            saveNow()
        }
    }

    private fun vibrate(ms: Int) {
        if (!settings.haptics) return
        runCatching { vibrator?.vibrate(VibrationEffect.createOneShot(ms.toLong(), VibrationEffect.DEFAULT_AMPLITUDE)) }
    }

    fun refresh() {
        ui++
        heroCount = game.acc.heroes.size
        toast = game.toastMsg
        popReports()
    }

    private fun popReports() {
        if (reports.isEmpty() && game.pendingReports.isNotEmpty()) {
            reports = game.pendingReports.toList()
            game.pendingReports.clear()
        }
    }

    fun dismissReports() {
        reports = emptyList()
        popReports()
    }

    fun claimLoginNow() {
        loginGot = game.claimLogin()
        loginReady = false
        refresh()
    }

    fun tapWorld(wx: Float, wy: Float) {
        game.world.tap(wx, wy)
    }

    fun holdWorld(wx: Float, wy: Float) {
        game.world.hold(wx, wy)
    }

    fun closePanel() {
        if (panel != null) audio.play(Sfx.UI)
        panel = null
    }

    fun togglePanel(t: Tab) {
        audio.play(Sfx.UI)
        if (t == Tab.MAP) {
            worldMap = true
            return
        }
        if (t in TOWN_ONLY && !game.world.map.town) {
            game.toast("Visit the ${if (t == Tab.FORGE) "Forge" else "Trader"} in the Landing Zone")
            return
        }
        if (t == Tab.GEAR) gearChest = false
        panel = if (panel == t) null else t
    }

    fun act(block: Game.() -> Unit) {
        game.block()
        game.dirty = true
        uiAcc = 0f
        refresh()
    }

    fun firstHeroCreated() {
        saveNow()
        slotsVersion++
        game.startQuest()
        game.refreshDailies()
        loginReady = game.loginPending()
    }

    fun onPause() {
        if (paused) return
        paused = true
        audio.stop()
        if (screen == Screen.GAME) {
            game.parkActive()
            saveNow()
            if (settings.notify && Notify.canPost(ctx)) scheduleReminders()
        }
    }

    /** Opt-in reminders while the app is closed: bag full, idle gains capped, furnaces finished. */
    private fun scheduleReminders() {
        val list = ArrayList<Notify.Reminder>()
        val h = game.hero
        runCatching { game.predictBagFullSecs() }.getOrNull()?.let { secs ->
            list.add(Notify.Reminder("bag", (secs * 1000).toLong(), "Bag full", "${h?.name ?: "Your starfarer"}'s bag is full, so new loot is being lost. Deposit it at the Landing Zone."))
        }
        list.add(Notify.Reminder("cap", (com.courieriot.frontier.game.AFK_CAP_SECONDS * 1000).toLong(), "Idle gains capped", "Your crew has been idle for 24 hours and stopped earning. Hop in to claim it."))
        val furnace = game.furnacesDoneInMs()
        if (furnace > 60_000) list.add(Notify.Reminder("furnace", furnace, "Furnaces finished", "Every bar in your Refinery queue is done."))
        Notify.schedule(ctx, list)
    }

    fun onResume() {
        if (!paused) return
        paused = false
        Notify.cancelAll(ctx)
        audio.start()
        catchUpBackup()
        if (screen != Screen.GAME) return
        game.claimAllAfkSafe()
        game.tickRefinery()
        game.refreshDailies()
        loginReady = game.loginPending()
        refresh()
    }

    override fun onCleared() {
        saveNow()
        audio.stop()
        cancelSend()
        super.onCleared()
    }
}
