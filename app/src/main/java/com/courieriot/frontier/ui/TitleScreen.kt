package com.courieriot.frontier.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.BackHandler
import androidx.compose.ui.unit.sp
import com.courieriot.frontier.GameVM
import com.courieriot.frontier.Screen
import com.courieriot.frontier.game.devCredits
import com.courieriot.frontier.game.devAbilityPts
import com.courieriot.frontier.game.devTomes
import com.courieriot.frontier.game.devFinishQuest
import com.courieriot.frontier.game.devGiveAll
import com.courieriot.frontier.game.devLevels
import com.courieriot.frontier.game.devShards
import com.courieriot.frontier.game.devSkills
import com.courieriot.frontier.game.devSkipHours
import com.courieriot.frontier.game.devSpawnMini
import com.courieriot.frontier.game.devTeleports
import com.courieriot.frontier.game.devUnlockAll
import com.courieriot.frontier.platform.Backups
import com.courieriot.frontier.platform.Transfer
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** File pickers and the QR scanner, shared by the title screen and the settings screen. */
class Launchers(
    val export: (Int) -> Unit,
    val import: () -> Unit,
    val folder: () -> Unit,
    val scan: () -> Unit,
)

@Composable
fun AppRoot(vm: GameVM) {
    var exportSlot by remember { mutableIntStateOf(vm.slot) }
    var scanned by remember { mutableStateOf<String?>(null) }
    val exportL = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.exportTo(uri, exportSlot)
    }
    val importL = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importFrom(uri)
    }
    val folderL = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) vm.setBackupFolder(uri)
    }
    val scanL = rememberLauncherForActivityResult(ScanContract()) { r ->
        val c = r.contents
        if (c != null) {
            scanned = c
            vm.receive(c)
        }
    }
    val launchers = remember {
        Launchers(
            export = { s ->
                exportSlot = s
                exportL.launch(Backups.exportName(s))
            },
            import = { importL.launch(arrayOf("application/json", "text/plain", "application/octet-stream", "*/*")) },
            folder = { folderL.launch(null) },
            scan = {
                scanL.launch(
                    ScanOptions()
                        .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                        .setPrompt("Scan the QR code on the other phone")
                        .setBeepEnabled(false)
                        .setOrientationLocked(false),
                )
            },
        )
    }
    var receiving by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }

    BackHandler(enabled = vm.showSettings || vm.worldMap || vm.panel != null) {
        when {
            vm.showSettings -> { vm.applySettings(); vm.showSettings = false }
            vm.worldMap -> vm.worldMap = false
            else -> vm.panel = null
        }
    }
    when (vm.screen) {
        Screen.TITLE -> TitleScreen(vm, launchers, onSend = { sending = true; vm.startSend(it) }, onReceive = { receiving = true })
        Screen.GAME -> GameScreen(vm)
    }
    if (vm.showSettings) {
        SettingsScreen(vm, launchers, onSend = { sending = true; vm.startSend(vm.slot) }, onReceive = { receiving = true })
    }
    if (sending) SendDialog(vm) { sending = false; vm.cancelSend(); vm.transferStatus = null }
    if (receiving) ReceiveDialog(vm, launchers, scanned) { receiving = false; vm.transferStatus = null; scanned = null }
    if (vm.pendingImport != null) ImportConfirm(vm)
    vm.notice?.let { msg ->
        AlertDialog(
            onDismissRequest = { vm.notice = null },
            containerColor = Pal.Panel,
            text = { T(msg, Pal.Text, 13.sp) },
            confirmButton = { TextButton(onClick = { vm.notice = null }) { T("OK", Pal.Cyan, 13.sp, bold = true) } },
        )
    }
}

// =====================================================================
//  Title screen with save slots
// =====================================================================

@Composable
fun TitleScreen(vm: GameVM, l: Launchers, onSend: (Int) -> Unit, onReceive: () -> Unit) {
    @Suppress("UNUSED_VARIABLE") val v = vm.slotsVersion
    var confirmDelete by remember { mutableStateOf<Int?>(null) }
    Row(
        Modifier
            .fillMaxSize()
            .background(Pal.Bg)
            .displayCutoutPadding()
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Column(
            Modifier.weight(0.9f).fillMaxHeight(),
            verticalArrangement = Arrangement.Center,
        ) {
            T("STARFARERS", Pal.Dim, 14.sp, bold = true)
            T("FRONTIER S", Pal.Cyan, 36.sp, bold = true)
            T("An idle adventure on Kepler-9", Pal.Text, 13.sp)
            val upd = vm.updateTag
            if (upd != null) {
                val ctx = LocalContext.current
                Spacer(Modifier.height(10.dp))
                PixelButton("★ $upd AVAILABLE · GET UPDATE", Pal.Green, modifier = Modifier.fillMaxWidth(), sub = "you have v${vm.appVersion()}") {
                    com.courieriot.frontier.platform.Updates.openStore(ctx)
                }
            }
            Spacer(Modifier.height(18.dp))
            PixelButton("⚙ SETTINGS & BACKUPS", Pal.Text, modifier = Modifier.fillMaxWidth()) { vm.showSettings = true }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PixelButton("IMPORT FILE", Pal.Violet, modifier = Modifier.weight(1f), sub = "from a .json backup") { l.import() }
                PixelButton("RECEIVE", Pal.Violet, modifier = Modifier.weight(1f), sub = "from another phone") { onReceive() }
            }
            Spacer(Modifier.height(10.dp))
            val last = vm.settings.lastBackup
            T(
                if (vm.settings.backupUri == null) "⚠ No backup folder set. Uninstalling the game deletes your saves. Pick a folder in Settings."
                else "Last backup: " + if (last == 0L) "never" else SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(last)),
                if (vm.settings.backupUri == null) Pal.Gold else Pal.Dim, 11.sp,
            )
        }
        Column(
            Modifier.weight(1.2f).fillMaxHeight().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center,
        ) {
            T("SAVE SLOTS", Pal.Dim, 12.sp, bold = true)
            for (s in 1..Backups.SLOTS) {
                val info = vm.slotSummary(s)
                val col = if (info != null) Pal.Cyan else Pal.Line
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Pal.Panel)
                        .border(if (s == vm.settings.lastSlot && info != null) 2.dp else 1.dp, col, RoundedCornerShape(8.dp))
                        .padding(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            T("SLOT $s" + if (s == vm.settings.lastSlot && info != null) "  ·  last played" else "", Pal.Dim, 10.sp, bold = true)
                            T(info ?: "Empty", if (info != null) Pal.Text else Pal.Dim, 13.sp, bold = info != null, maxLines = 2)
                        }
                        PixelButton(if (info != null) "PLAY" else "NEW GAME", if (info != null) Pal.Green else Pal.Cyan, small = true) {
                            vm.openSlot(s)
                        }
                    }
                    if (info != null) {
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PixelButton("EXPORT", Pal.Violet, small = true) { l.export(s) }
                            PixelButton("SEND", Pal.Violet, small = true) { onSend(s) }
                            PixelButton("DELETE", Pal.Red, small = true) { confirmDelete = s }
                        }
                    }
                }
            }
        }
    }
    confirmDelete?.let { s ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            containerColor = Pal.Panel,
            title = { T("DELETE SLOT $s?", Pal.Red, 15.sp, bold = true) },
            text = { T("This removes the save from this phone. Copies in your backup folder are kept.", Pal.Text, 12.sp) },
            confirmButton = { TextButton(onClick = { vm.deleteSlot(s); confirmDelete = null }) { T("DELETE", Pal.Red, 13.sp, bold = true) } },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { T("CANCEL", Pal.Dim, 13.sp, bold = true) } },
        )
    }
}

// =====================================================================
//  Settings & backups
// =====================================================================

@Composable
fun SettingsScreen(vm: GameVM, l: Launchers, onSend: () -> Unit, onReceive: () -> Unit) {
    val st = vm.settings
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xF2070A18))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .displayCutoutPadding()
            .padding(12.dp),
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                T("SETTINGS", Pal.Cyan, 18.sp, bold = true)
                Spacer(Modifier.weight(1f))
                if (vm.screen == Screen.GAME) {
                    PixelButton("SAVE & QUIT TO TITLE", Pal.Gold, small = true) { vm.showSettings = false; vm.toTitle() }
                    Spacer(Modifier.width(8.dp))
                }
                PixelButton("✕ CLOSE", Pal.Dim, small = true) { vm.applySettings(); vm.showSettings = false }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState())) {
                    Section("SOUND")
                    SliderRow("Sound effects", st.sfx) { st.sfx = it; vm.applySettings() }
                    SliderRow("Music", st.music) { st.music = it; vm.applySettings() }
                    Section("GAMEPLAY")
                    ToggleRow("Vibration", st.haptics) { st.haptics = it; vm.applySettings() }
                    ToggleRow("Damage numbers", st.dmgNumbers) { st.dmgNumbers = it; vm.applySettings() }
                    ToggleRow("Screen shake", st.shake) { st.shake = it; vm.applySettings() }
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        T("Frame rate (lower saves battery)", Pal.Text, 12.sp, modifier = Modifier.weight(1f))
                        for (f in listOf(60, 30, 20)) {
                            PixelButton("$f", if (st.fps == f) Pal.Cyan else Pal.Dim, small = true) { st.fps = f; vm.applySettings() }
                            Spacer(Modifier.width(4.dp))
                        }
                    }
                    ToggleRow("Menus on the left (left-handed)", st.menuLeft) { st.menuLeft = it; vm.applySettings() }
                    ToggleRow("Use skills during AUTO", st.autoSkills) { st.autoSkills = it; vm.applySettings() }
                    ToggleRow("Auto-store materials in town", st.autoDeposit) { st.autoDeposit = it; vm.applySettings() }
                    Spacer(Modifier.height(10.dp))
                    val ctx = LocalContext.current
                    val ver = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "" }
                    var taps by remember { mutableIntStateOf(0) }
                    T(
                        "Frontier S v$ver" + if (st.devMode) "  · developer mode" else "",
                        if (st.devMode) Pal.Gold else Pal.Dim, 10.sp,
                        modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            taps++
                            if (taps >= 7) {
                                taps = 0
                                st.devMode = !st.devMode
                                vm.applySettings()
                                vm.notice = if (st.devMode) "Developer mode on." else "Developer mode off."
                            }
                        },
                    )
                    if (st.devMode && vm.screen == Screen.GAME) DevTools(vm)
                    Section("NOTIFICATIONS & UPDATES")
                    val notifL = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
                        st.notify = ok
                        vm.applySettings()
                        if (!ok) vm.notice = "Notifications are blocked for Frontier S. You can allow them in Android settings."
                    }
                    ToggleRow("Reminders: bag full, idle capped, furnaces done", st.notify) { on ->
                        if (on && android.os.Build.VERSION.SDK_INT >= 33 &&
                            !com.courieriot.frontier.platform.Notify.canPost(ctx)
                        ) {
                            notifL.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            st.notify = on
                            vm.applySettings()
                        }
                    }
                    T("Off by default. Uses Android's own notifications; nothing goes online.", Pal.Dim, 10.sp)
                    ToggleRow("Check for updates on launch", st.checkUpdates) { st.checkUpdates = it; vm.applySettings() }
                    Section("HELP")
                    if (vm.hasCrashLog) {
                        T("A crash log from your last session is saved (also copied to your backup folder, if set).", Pal.Gold, 11.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                            PixelButton("SHARE CRASH LOG", Pal.Gold, small = true) { vm.shareCrashLog() }
                            PixelButton("CLEAR", Pal.Dim, small = true) { vm.clearCrashLog() }
                        }
                    } else {
                        T("No crashes recorded. If the game ever crashes, a log appears here to share.", Pal.Dim, 11.sp)
                    }
                }
                Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState())) {
                    Section("BACKUPS")
                    T(
                        "Saves live inside the app and are deleted if you uninstall. Pick a backup folder (Downloads, an SD card, or a folder your own sync app watches) so copies survive.",
                        Pal.Dim, 11.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    T(
                        "Folder: " + (st.backupUri?.let { android.net.Uri.parse(it).lastPathSegment?.substringAfter(':') ?: it } ?: "not set"),
                        if (st.backupUri == null) Pal.Gold else Pal.Text, 11.sp, bold = true,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PixelButton(if (st.backupUri == null) "PICK FOLDER" else "CHANGE FOLDER", Pal.Cyan, small = true) { l.folder() }
                        PixelButton("BACK UP NOW", Pal.Cyan, enabled = st.backupUri != null, small = true) { vm.backupNow() }
                    }
                    ToggleRow("Nightly backup (keeps the last ${Backups.KEEP})", st.nightly) { st.nightly = it; vm.applySettings() }
                    Section("MOVE YOUR SAVE")
                    T("Plain .json files you can keep anywhere, or send straight to another phone on the same Wi-Fi.", Pal.Dim, 11.sp)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (vm.screen == Screen.GAME) PixelButton("EXPORT FILE", Pal.Violet, small = true) { l.export(vm.slot) }
                        PixelButton("IMPORT FILE", Pal.Violet, small = true) { l.import() }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (vm.screen == Screen.GAME) PixelButton("SEND TO PHONE", Pal.Violet, small = true) { onSend() }
                        PixelButton("RECEIVE FROM PHONE", Pal.Violet, small = true) { onReceive() }
                    }
                }
            }
        }
    }
}

@Composable
private fun Section(t: String) {
    T(t, Pal.Dim, 11.sp, bold = true, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
}

@Composable
private fun SliderRow(label: String, value: Float, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        T(label, Pal.Text, 12.sp, modifier = Modifier.width(120.dp))
        Slider(
            value = value,
            onValueChange = onChange,
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(thumbColor = Pal.Cyan, activeTrackColor = Pal.Cyan, inactiveTrackColor = Pal.Panel2),
        )
        T("${(value * 100).toInt()}%", Pal.Dim, 11.sp, modifier = Modifier.width(40.dp))
    }
}

@Composable
private fun ToggleRow(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 1.dp), verticalAlignment = Alignment.CenterVertically) {
        T(label, Pal.Text, 12.sp, modifier = Modifier.weight(1f))
        Switch(
            checked = value,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Pal.Bg,
                checkedTrackColor = Pal.Cyan,
                uncheckedThumbColor = Pal.Dim,
                uncheckedTrackColor = Pal.Panel2,
            ),
        )
    }
}

// =====================================================================
//  Phone-to-phone transfer
// =====================================================================

@Composable
private fun SendDialog(vm: GameVM, onClose: () -> Unit) {
    val code = vm.sendCode
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = Pal.Panel,
        title = { T("SEND SAVE", Pal.Cyan, 15.sp, bold = true) },
        text = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (code != null) {
                    val m = remember(code) { Transfer.qr(Transfer.PREFIX + code) }
                    if (m != null) {
                        Canvas(Modifier.size(150.dp).background(Color.White).padding(6.dp)) {
                            val cell = size.width / m.width
                            for (y in 0 until m.height) for (x in 0 until m.width) {
                                if (m.get(x, y)) drawRect(Color.Black, Offset(x * cell, y * cell), Size(cell + 0.5f, cell + 0.5f))
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                    }
                }
                Column {
                    T("On the other phone: Title screen → RECEIVE, then scan this QR code or type the code.", Pal.Text, 12.sp)
                    Spacer(Modifier.height(8.dp))
                    if (code != null) T(code, Pal.Gold, 16.sp, bold = true)
                    Spacer(Modifier.height(6.dp))
                    T(vm.transferStatus ?: "", Pal.Dim, 11.sp)
                    T("Both phones must be on the same Wi-Fi network.", Pal.Dim, 10.sp)
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { T("CLOSE", Pal.Dim, 13.sp, bold = true) } },
    )
}

@Composable
private fun ReceiveDialog(vm: GameVM, l: Launchers, scanned: String?, onClose: () -> Unit) {
    var code by remember(scanned) { mutableStateOf(scanned?.removePrefix(Transfer.PREFIX) ?: "") }
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = Pal.Panel,
        title = { T("RECEIVE SAVE", Pal.Cyan, 15.sp, bold = true) },
        text = {
            Column {
                T("On the other phone choose SEND, then scan its QR code or type the code shown (like 192.168.1.20:40123:4821).", Pal.Text, 12.sp)
                Spacer(Modifier.height(8.dp))
                PixelButton("SCAN QR CODE", Pal.Violet, modifier = Modifier.fillMaxWidth()) { l.scan() }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.trim() },
                    label = { T("Code", Pal.Dim, 11.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Pal.Text,
                        unfocusedTextColor = Pal.Text,
                        focusedBorderColor = Pal.Cyan,
                        unfocusedBorderColor = Pal.Line,
                        cursorColor = Pal.Cyan,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                T(vm.transferStatus ?: "", Pal.Gold, 11.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = { vm.receive(code) }, enabled = code.isNotBlank()) { T("RECEIVE", Pal.Cyan, 13.sp, bold = true) }
        },
        dismissButton = { TextButton(onClick = onClose) { T("CLOSE", Pal.Dim, 13.sp, bold = true) } },
    )
}

@Composable
private fun ImportConfirm(vm: GameVM) {
    val summary = vm.pendingImport?.let { com.courieriot.frontier.game.Save.decode(it) }?.let { com.courieriot.frontier.game.Save.summary(it) } ?: ""
    AlertDialog(
        onDismissRequest = { vm.pendingImport = null },
        containerColor = Pal.Panel,
        title = { T("LOAD THIS SAVE?", Pal.Gold, 15.sp, bold = true) },
        text = {
            Column {
                T(summary, Pal.Text, 12.sp, bold = true)
                Spacer(Modifier.height(8.dp))
                T("Put it in which slot? Anything already there is kept as a .before-import copy.", Pal.Dim, 11.sp)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (s in 1..Backups.SLOTS) {
                        val sel = vm.importSlot == s
                        Box(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (sel) Pal.Cyan.copy(alpha = 0.2f) else Pal.Panel2)
                                .border(1.dp, if (sel) Pal.Cyan else Pal.Line, RoundedCornerShape(6.dp))
                                .clickable { vm.importSlot = s }
                                .padding(8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                T("SLOT $s", if (sel) Pal.Cyan else Pal.Text, 12.sp, bold = true)
                                T(if (vm.slotSummary(s) != null) "replace" else "empty", Pal.Dim, 9.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { vm.confirmImport() }) { T("LOAD", Pal.Gold, 13.sp, bold = true) } },
        dismissButton = { TextButton(onClick = { vm.pendingImport = null }) { T("CANCEL", Pal.Dim, 13.sp, bold = true) } },
    )
}

@Composable
private fun DevTools(vm: GameVM) {
    Section("DEVELOPER TOOLS")
    T("For testing only: affects the save in this slot.", Pal.Gold, 10.sp)
    fun dev(label: String, a: com.courieriot.frontier.game.Game.() -> Unit): Pair<String, com.courieriot.frontier.game.Game.() -> Unit> = label to a
    val rows = listOf(
        listOf(dev("+5 LEVELS") { devLevels(5) }, dev("+5 SKILL LV") { devSkills(5) }, dev("+1M CREDITS") { devCredits(1_000_000.0) }),
        listOf(dev("ALL ITEMS") { devGiveAll(50) }, dev("UNLOCK MAPS") { devUnlockAll() }, dev("+50 SHARDS") { devShards() }),
        listOf(dev("SKIP 1 HOUR") { devSkipHours(1.0) }, dev("SKIP 8 HOURS") { devSkipHours(8.0) }, dev("MAX TELEPORTS") { devTeleports() }),
        listOf(dev("FINISH QUEST") { devFinishQuest() }, dev("SPAWN MINI-BOSS") { devSpawnMini() }, dev("EXPORT CONTENT") { }),
        listOf(dev("+5 SKILL PTS") { devAbilityPts(5, 0) }, dev("+20 TALENT PTS") { devAbilityPts(0, 20) }, dev("TOMES & TOKENS") { devTomes() }),
    )
    for (r in rows) {
        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for ((label, action) in r) {
                PixelButton(label, Pal.Gold, small = true, modifier = Modifier.weight(1f)) {
                    if (label == "EXPORT CONTENT") vm.exportContent() else vm.act(action)
                }
            }
        }
    }
}
