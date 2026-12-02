package com.courieriot.frontier.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.courieriot.frontier.GameVM
import com.courieriot.frontier.Tab
import com.courieriot.frontier.game.Activity
import com.courieriot.frontier.game.Cls
import com.courieriot.frontier.game.MAPS
import com.courieriot.frontier.game.MAX_HEROES
import com.courieriot.frontier.game.Skill
import com.courieriot.frontier.game.fmt
import com.courieriot.frontier.game.item
import com.courieriot.frontier.game.xpToLevel
import kotlinx.coroutines.isActive

@Composable
fun GameScreen(vm: GameVM) {
    val game = vm.game
    if (vm.heroCount == 0 || game.acc.heroes.isEmpty() || vm.creating) {
        CreateHeroScreen(vm)
        return
    }
    LaunchedEffect(Unit) {
        var last = 0L
        while (isActive) {
            withFrameNanos { now ->
                if (last != 0L) vm.step(((now - last) / 1e9f).coerceAtMost(0.1f))
                last = now
            }
        }
    }
    Column(
        Modifier
            .fillMaxSize()
            .background(Pal.Bg)
            .systemBarsPadding(),
    ) {
        Hud(vm)
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            WorldCanvas(vm)
            WorldOverlay(vm)
        }
        TabBar(vm)
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(Pal.Bg),
        ) {
            when (vm.tab) {
                Tab.GEAR -> GearPanel(vm)
                Tab.STATS -> StatsPanel(vm)
                Tab.TALENTS -> TalentsPanel(vm)
                Tab.FORGE -> ForgePanel(vm)
                Tab.SHOP -> ShopPanel(vm)
                Tab.MAP -> MapPanel(vm)
                Tab.CREW -> CrewPanel(vm)
            }
            val msg = vm.toast
            if (msg != null) {
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Pal.Panel2)
                        .border(1.dp, Pal.Gold, RoundedCornerShape(6.dp))
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                ) { T(msg, Pal.Gold, 12.sp, bold = true, center = true) }
            }
        }
    }
    vm.report?.let { AfkDialog(vm) }
}

@Composable
private fun Hud(vm: GameVM) {
    @Suppress("UNUSED_VARIABLE") val u = vm.ui
    val h = vm.game.hero ?: return
    val d = h.derived()
    val w = vm.game.world
    Column(
        Modifier
            .fillMaxWidth()
            .background(Pal.Panel)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            T(h.name, Color(h.cls.color), 14.sp, bold = true)
            Spacer(Modifier.width(6.dp))
            T("${h.cls.title} · Lv ${h.lvl}", Pal.Dim, 12.sp)
            Spacer(Modifier.weight(1f))
            T("⬡ ${fmt(vm.game.acc.credits)}", Pal.Gold, 13.sp, bold = true)
        }
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            T("HP", Pal.Red, 10.sp, bold = true, modifier = Modifier.width(22.dp))
            Bar((w.hp / d.maxHp).toFloat(), Pal.Red, Modifier.weight(1f), 9.dp)
            T(" ${fmt(w.hp)}/${fmt(d.maxHp)}", Pal.Dim, 10.sp, modifier = Modifier.width(90.dp))
        }
        Spacer(Modifier.height(3.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            T("XP", Pal.Violet, 10.sp, bold = true, modifier = Modifier.width(22.dp))
            val need = xpToLevel(h.lvl)
            Bar((h.xp / need).toFloat(), Pal.Violet, Modifier.weight(1f), 6.dp)
            T(" ${(h.xp / need * 100).toInt()}%", Pal.Dim, 10.sp, modifier = Modifier.width(90.dp))
        }
    }
}

@Composable
private fun WorldOverlay(vm: GameVM) {
    @Suppress("UNUSED_VARIABLE") val u = vm.ui
    val game = vm.game
    val acc = game.acc
    val w = game.world
    Box(Modifier.fillMaxSize().padding(6.dp)) {
        Column(
            Modifier
                .align(Alignment.TopStart)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0x99070A18))
                .padding(horizontal = 6.dp, vertical = 3.dp),
        ) {
            T(w.map.name.uppercase(), Pal.Text, 11.sp, bold = true)
            val next = w.mapIdx + 1
            if (!w.map.town && !w.map.boss) {
                val need = MAPS.getOrNull(next)?.unlockKills ?: 0
                val k = acc.mapKills[w.mapIdx]
                if (next < MAPS.size && k < need) T("Kills $k/$need", Pal.Dim, 10.sp)
                else T("Kills $k", Pal.Dim, 10.sp)
            }
        }
        Row(
            Modifier.align(Alignment.TopEnd),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            PixelButton(
                if (acc.autoFight) "AUTO ON" else "AUTO OFF",
                if (acc.autoFight) Pal.Green else Pal.Dim,
                small = true,
            ) { vm.act { acc.autoFight = !acc.autoFight } }
            val gels = acc.count("med_gel") + acc.count("nano_gel")
            PixelButton(
                "GEL $gels",
                if (acc.autoGel) Pal.Pink else Pal.Dim,
                small = true,
                sub = if (acc.autoGel) "auto" else "manual",
            ) { vm.act { world.manualGel() } }
        }
        Row(
            Modifier.align(Alignment.BottomEnd),
        ) {
            T(
                if (acc.autoGel) "auto-gel ✓" else "auto-gel ✗",
                if (acc.autoGel) Pal.Pink else Pal.Dim,
                10.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0x99070A18))
                    .clickable { vm.act { acc.autoGel = !acc.autoGel } }
                    .padding(horizontal = 6.dp, vertical = 3.dp),
            )
        }
        if (w.targetNode >= 0) {
            T(
                "Gathering · tap the ground to stop",
                Pal.Green,
                10.sp,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0x99070A18))
                    .padding(horizontal = 6.dp, vertical = 3.dp),
            )
        }
    }
}

@Composable
private fun TabBar(vm: GameVM) {
    @Suppress("UNUSED_VARIABLE") val u = vm.ui
    val h = vm.game.hero
    Row(
        Modifier
            .fillMaxWidth()
            .background(Pal.Panel)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 6.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        for (t in Tab.values()) {
            val sel = vm.tab == t
            val badge = when (t) {
                Tab.STATS -> (h?.statPts ?: 0) > 0
                Tab.TALENTS -> (h?.talentPts ?: 0) > 0
                else -> false
            }
            val c = if (sel) Pal.Cyan else Pal.Dim
            Box(
                Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (sel) Pal.Cyan.copy(alpha = 0.15f) else Color.Transparent)
                    .border(1.dp, if (sel) Pal.Cyan else Pal.Line, RoundedCornerShape(4.dp))
                    .clickable { vm.tab = t }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                T(if (badge) "${t.label} •" else t.label, if (badge && !sel) Pal.Gold else c, 11.sp, bold = true)
            }
        }
    }
}

@Composable
private fun AfkDialog(vm: GameVM) {
    val r = vm.report ?: return
    AlertDialog(
        onDismissRequest = { vm.dismissReport() },
        containerColor = Pal.Panel,
        title = { T("WHILE YOU WERE AWAY", Pal.Gold, 15.sp, bold = true) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                T("${r.heroName} · ${r.activity.label} in ${r.where}", Pal.Text, 12.sp)
                T("Away for ${duration(r.seconds)}", Pal.Dim, 11.sp)
                Spacer(Modifier.height(8.dp))
                r.note?.let { T(it, Pal.Red, 12.sp) }
                if (r.kills > 0) T("☠ ${r.kills} kills", Pal.Text, 12.sp)
                if (r.xp >= 1) T("+${fmt(r.xp)} XP" + if (r.levels > 0) "  (+${r.levels} levels!)" else "", Pal.Violet, 12.sp)
                if (r.credits >= 1) T("+${fmt(r.credits)} credits", Pal.Gold, 12.sp)
                r.skill?.let { s ->
                    T("+${fmt(r.skillXp)} ${s.title} XP" + if (r.skillLevels > 0) "  (+${r.skillLevels} levels!)" else "", Pal.Green, 12.sp)
                }
                r.items.forEach { (id, n) ->
                    val d = item(id) ?: return@forEach
                    T("+$n ${d.name}", Color(d.color), 12.sp)
                }
                if (r.empty && r.note == null) T("Nothing gathered. Park your hero on a hunting map or at a node.", Pal.Dim, 12.sp)
            }
        },
        confirmButton = { TextButton(onClick = { vm.dismissReport() }) { T("CLAIM", Pal.Cyan, 13.sp, bold = true) } },
    )
}

fun duration(secs: Double): String {
    val s = secs.toLong()
    val h = s / 3600
    val m = (s % 3600) / 60
    return when {
        h > 0 -> "${h}h ${m}m"
        m > 0 -> "${m}m ${s % 60}s"
        else -> "${s}s"
    }
}

@Composable
fun CreateHeroScreen(vm: GameVM) {
    var name by remember { mutableStateOf("") }
    var cls by remember { mutableStateOf(Cls.VANGUARD) }
    val first = vm.game.acc.heroes.isEmpty()
    Column(
        Modifier
            .fillMaxSize()
            .background(Pal.Bg)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(18.dp))
        T("STARFARERS", Pal.Dim, 13.sp, bold = true)
        T("FRONTIER S", Pal.Cyan, 30.sp, bold = true)
        Spacer(Modifier.height(4.dp))
        T(
            if (first) "Your colony ship has landed on Kepler-9.\nRecruit your first starfarer." else "Recruit a new starfarer (${vm.game.acc.heroes.size}/$MAX_HEROES)",
            Pal.Text, 13.sp, center = true,
        )
        Spacer(Modifier.height(18.dp))
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(14) },
            label = { T("Name", Pal.Dim, 12.sp) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Pal.Text,
                unfocusedTextColor = Pal.Text,
                focusedBorderColor = Pal.Cyan,
                unfocusedBorderColor = Pal.Line,
                cursorColor = Pal.Cyan,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(14.dp))
        T("CHOOSE A CLASS", Pal.Dim, 12.sp, bold = true)
        Spacer(Modifier.height(6.dp))
        for (c in Cls.values()) {
            val sel = c == cls
            val col = Color(c.color)
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (sel) col.copy(alpha = 0.14f) else Pal.Panel)
                    .border(if (sel) 2.dp else 1.dp, if (sel) col else Pal.Line, RoundedCornerShape(8.dp))
                    .clickable { cls = c }
                    .padding(12.dp),
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(12.dp).clip(RoundedCornerShape(2.dp)).background(col))
                        Spacer(Modifier.width(8.dp))
                        T(c.title.uppercase(), col, 15.sp, bold = true)
                        Spacer(Modifier.weight(1f))
                        T(
                            when (c) {
                                Cls.VANGUARD -> "melee · STR"
                                Cls.GUNSLINGER -> "ranged · AGI"
                                Cls.VOIDMAGE -> "area · WIS"
                            },
                            Pal.Dim, 11.sp,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    T(c.blurb, Pal.Text, 12.sp)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        PixelButton("RECRUIT ${cls.title.uppercase()}", Color(cls.color), modifier = Modifier.fillMaxWidth()) {
            vm.creating = false
            vm.act { createHero(name.trim(), cls) }
            vm.tab = Tab.GEAR
        }
        if (!first) {
            Spacer(Modifier.height(8.dp))
            PixelButton("CANCEL", Pal.Dim, modifier = Modifier.fillMaxWidth()) { vm.creating = false }
        }
        Spacer(Modifier.height(20.dp))
        T("Tip: every starfarer keeps hunting or gathering on their own while you play someone else, or while the app is closed.", Pal.Dim, 11.sp, center = true)
    }
}

@Suppress("unused")
private fun activityColor(a: Activity): Color = when (a) {
    Activity.FIGHT -> Pal.Red
    Activity.GATHER -> Pal.Green
    Activity.IDLE -> Pal.Dim
}

@Suppress("unused")
private fun skillColor(s: Skill): Color = if (s == Skill.MINING) Pal.Gold else Pal.Green
