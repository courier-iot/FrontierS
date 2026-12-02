package com.courieriot.frontier.ui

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
import androidx.compose.foundation.horizontalScroll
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
import com.courieriot.frontier.game.Cls
import com.courieriot.frontier.game.MAPS
import com.courieriot.frontier.game.MAX_HEROES
import com.courieriot.frontier.game.fmt
import com.courieriot.frontier.game.item
import com.courieriot.frontier.game.xpToLevel
import kotlinx.coroutines.isActive

private val Glass = Color(0xB3070A18)

@Composable
fun GameScreen(vm: GameVM) {
    if (vm.heroCount == 0 || vm.game.acc.heroes.isEmpty() || vm.creating) {
        CreateHeroScreen(vm)
        return
    }
    LaunchedEffect(Unit) {
        var last = 0L
        while (isActive) {
            withFrameNanos { now ->
                if (last != 0L) vm.step(((now - last) / 1e9f).coerceIn(0f, 0.05f))
                last = now
            }
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Pal.Bg),
    ) {
        WorldCanvas(vm)
        Box(
            Modifier
                .fillMaxSize()
                .displayCutoutPadding()
                .padding(8.dp),
        ) {
            Hud(vm, Modifier.align(Alignment.TopStart))
            TopRight(vm, Modifier.align(Alignment.TopEnd))
            MapBadge(vm, Modifier.align(Alignment.BottomStart))
            MenuBar(vm, Modifier.align(Alignment.BottomEnd))
            val open = vm.panel
            if (open != null) {
                PanelSheet(vm, open, Modifier.align(Alignment.CenterEnd))
            }
            val msg = vm.toast
            if (msg != null) {
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 2.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Pal.Panel2)
                        .border(1.dp, Pal.Gold, RoundedCornerShape(6.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) { T(msg, Pal.Gold, 12.sp, bold = true, center = true) }
            }
        }
    }
    if (vm.worldMap) WorldMapScreen(vm)
    if (vm.report != null) AfkDialog(vm)
}

@Composable
private fun Hud(vm: GameVM, modifier: Modifier) {
    @Suppress("UNUSED_VARIABLE") val tick = vm.hud
    val h = vm.game.hero ?: return
    val w = vm.game.world
    val d = w.derived ?: return
    Column(
        modifier
            .width(230.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Glass)
            .padding(horizontal = 8.dp, vertical = 5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            T(h.name, Color(h.cls.color), 13.sp, bold = true, maxLines = 1)
            Spacer(Modifier.width(6.dp))
            T("Lv ${h.lvl}", Pal.Text, 12.sp, bold = true)
            Spacer(Modifier.width(4.dp))
            T(h.cls.title, Pal.Dim, 11.sp, maxLines = 1)
        }
        Spacer(Modifier.height(3.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            T("HP", Pal.Red, 9.sp, bold = true, modifier = Modifier.width(18.dp))
            Bar((w.hp / d.maxHp).toFloat(), Pal.Red, Modifier.weight(1f), 8.dp)
            T(" ${fmt(w.hp)}", Pal.Dim, 9.sp, modifier = Modifier.width(44.dp))
        }
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            val need = xpToLevel(h.lvl)
            T("XP", Pal.Violet, 9.sp, bold = true, modifier = Modifier.width(18.dp))
            Bar((h.xp / need).toFloat(), Pal.Violet, Modifier.weight(1f), 5.dp)
            T(" ${(h.xp / need * 100).toInt()}%", Pal.Dim, 9.sp, modifier = Modifier.width(44.dp))
        }
    }
}

@Composable
private fun TopRight(vm: GameVM, modifier: Modifier) {
    @Suppress("UNUSED_VARIABLE") val tick = vm.ui
    val acc = vm.game.acc
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(Glass)
                .padding(horizontal = 10.dp, vertical = 7.dp),
        ) { T("⬡ ${fmt(acc.credits)}", Pal.Gold, 13.sp, bold = true) }
        PixelButton(
            if (acc.autoFight) "AUTO ON" else "AUTO OFF",
            if (acc.autoFight) Pal.Green else Pal.Dim,
            small = true,
        ) { vm.act { acc.autoFight = !acc.autoFight } }
        val gels = acc.count("med_gel") + acc.count("nano_gel")
        PixelButton(
            "GEL $gels",
            Pal.Pink,
            small = true,
        ) { vm.act { world.manualGel() } }
        PixelButton(
            if (acc.autoGel) "AUTO-GEL ✓" else "AUTO-GEL ✗",
            if (acc.autoGel) Pal.Pink else Pal.Dim,
            small = true,
        ) { vm.act { acc.autoGel = !acc.autoGel } }
    }
}

@Composable
private fun MapBadge(vm: GameVM, modifier: Modifier) {
    @Suppress("UNUSED_VARIABLE") val tick = vm.ui
    val acc = vm.game.acc
    val w = vm.game.world
    Column(
        modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Glass)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        T(w.map.name.uppercase(), Pal.Text, 11.sp, bold = true)
        if (!w.map.town && !w.map.boss) {
            val next = w.mapIdx + 1
            val need = MAPS.getOrNull(next)?.unlockKills ?: 0
            val k = acc.mapKills[w.mapIdx]
            T(if (next < MAPS.size && k < need) "Portal: $k/$need kills" else "Kills: $k", Pal.Dim, 10.sp)
        }
        if (w.targetNode >= 0) T("Gathering · tap elsewhere to stop", Pal.Green, 10.sp)
    }
}

@Composable
private fun MenuBar(vm: GameVM, modifier: Modifier) {
    @Suppress("UNUSED_VARIABLE") val tick = vm.ui
    val h = vm.game.hero
    Row(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Glass)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (t in Tab.values()) {
            val sel = vm.panel == t
            val badge = when (t) {
                Tab.STATS -> (h?.statPts ?: 0) > 0
                Tab.TALENTS -> (h?.talentPts ?: 0) > 0
                else -> false
            }
            val c = when {
                sel -> Pal.Cyan
                badge -> Pal.Gold
                else -> Pal.Text
            }
            Box(
                Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(if (sel) Pal.Cyan.copy(alpha = 0.18f) else Pal.Panel)
                    .border(1.dp, if (sel) Pal.Cyan else if (badge) Pal.Gold else Pal.Line, RoundedCornerShape(5.dp))
                    .clickable { vm.togglePanel(t) }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                T(if (badge) "${t.label}•" else t.label, c, 11.sp, bold = true)
            }
        }
    }
}

@Composable
private fun PanelSheet(vm: GameVM, tab: Tab, modifier: Modifier) {
    Column(
        modifier
            .fillMaxHeight()
            .fillMaxWidth(0.54f)
            .clip(RoundedCornerShape(10.dp))
            .background(Pal.Bg.copy(alpha = 0.96f))
            .border(1.dp, Pal.Line, RoundedCornerShape(10.dp))
            // swallow taps so they don't fall through to the world
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
    ) {
        SheetHeader(vm, tab)
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            when (tab) {
                Tab.GEAR -> GearPanel(vm)
                Tab.STATS -> StatsPanel(vm)
                Tab.TALENTS -> TalentsPanel(vm)
                Tab.FORGE -> ForgePanel(vm)
                Tab.SHOP -> ShopPanel(vm)
                Tab.MAP -> {}
                Tab.CREW -> CrewPanel(vm)
            }
        }
    }
}

@Composable
private fun SheetHeader(vm: GameVM, tab: Tab) {
    live(vm)
    val h = vm.game.hero
    Row(
        Modifier
            .fillMaxWidth()
            .background(Pal.Panel)
            .padding(horizontal = 6.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            for (t in Tab.values()) {
                val sel = t == tab
                val badge = when (t) {
                    Tab.STATS -> (h?.statPts ?: 0) > 0
                    Tab.TALENTS -> (h?.talentPts ?: 0) > 0
                    else -> false
                }
                Box(
                    Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(if (sel) Pal.Cyan.copy(alpha = 0.18f) else Color.Transparent)
                        .border(1.dp, if (sel) Pal.Cyan else if (badge) Pal.Gold else Pal.Line, RoundedCornerShape(5.dp))
                        .clickable { if (t == Tab.MAP) vm.worldMap = true else vm.panel = t }
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                ) { T(if (badge) "${t.label}•" else t.label, if (sel) Pal.Cyan else if (badge) Pal.Gold else Pal.Text, 11.sp, bold = true) }
            }
        }
        Spacer(Modifier.width(6.dp))
        T("⬡ ${fmt(vm.game.acc.credits)}", Pal.Gold, 12.sp, bold = true)
        Spacer(Modifier.width(6.dp))
        PixelButton("✕", Pal.Dim, small = true) { vm.panel = null }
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
    Row(
        Modifier
            .fillMaxSize()
            .background(Pal.Bg)
            .displayCutoutPadding()
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center,
        ) {
            T("STARFARERS", Pal.Dim, 13.sp, bold = true)
            T("FRONTIER S", Pal.Cyan, 30.sp, bold = true)
            Spacer(Modifier.height(6.dp))
            T(
                if (first) "Your colony ship has landed on Kepler-9. Recruit your first starfarer." else "Recruit a new starfarer (${vm.game.acc.heroes.size}/$MAX_HEROES)",
                Pal.Text, 13.sp,
            )
            Spacer(Modifier.height(14.dp))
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
            Spacer(Modifier.height(12.dp))
            PixelButton("RECRUIT ${cls.title.uppercase()}", Color(cls.color), modifier = Modifier.fillMaxWidth()) {
                vm.creating = false
                vm.act { createHero(name.trim(), cls) }
                vm.panel = null
            }
            if (!first) {
                Spacer(Modifier.height(8.dp))
                PixelButton("CANCEL", Pal.Dim, modifier = Modifier.fillMaxWidth()) { vm.creating = false }
            }
            Spacer(Modifier.height(10.dp))
            T("Tap to move, tap monsters to fight, tap nodes to gather, tap portals to travel. Starfarers you aren't playing keep working AFK.", Pal.Dim, 11.sp)
        }
        Column(
            Modifier
                .weight(1.2f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center,
        ) {
            T("CHOOSE A CLASS", Pal.Dim, 12.sp, bold = true)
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
                        .padding(10.dp),
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(12.dp).clip(RoundedCornerShape(2.dp)).background(col))
                            Spacer(Modifier.width(8.dp))
                            T(c.title.uppercase(), col, 14.sp, bold = true)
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
                        Spacer(Modifier.height(3.dp))
                        T(c.blurb, Pal.Text, 12.sp)
                    }
                }
            }
        }
    }
}
