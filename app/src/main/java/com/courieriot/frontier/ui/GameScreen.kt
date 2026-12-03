package com.courieriot.frontier.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.courieriot.frontier.GameVM
import com.courieriot.frontier.Tab
import com.courieriot.frontier.TOWN_ONLY
import com.courieriot.frontier.game.Cls
import com.courieriot.frontier.game.MAPS
import com.courieriot.frontier.game.MAX_HEROES
import com.courieriot.frontier.game.flareActive
import com.courieriot.frontier.game.canAdvance
import com.courieriot.frontier.game.questDone
import com.courieriot.frontier.game.dailyProgress
import com.courieriot.frontier.game.flareMinutes
import com.courieriot.frontier.game.fmt
import com.courieriot.frontier.game.invCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.DisposableEffect
import com.courieriot.frontier.game.item
import com.courieriot.frontier.game.roman
import com.courieriot.frontier.game.skillsFor
import com.courieriot.frontier.game.HOTBAR_SLOTS
import com.courieriot.frontier.game.Skill
import com.courieriot.frontier.game.talentCd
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
    val left = vm.settings.menuLeft
    Box(
        Modifier
            .fillMaxSize()
            .background(Pal.Bg),
    ) {
        WorldCanvas(vm)
        // with a menu open, a tap on the world only closes the menu (tap again to move)
        if (vm.panel != null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { vm.closePanel() },
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .displayCutoutPadding()
                .padding(8.dp),
        ) {
            Hud(vm, Modifier.align(if (left) Alignment.TopEnd else Alignment.TopStart))
            TopButtons(vm, Modifier.align(if (left) Alignment.TopStart else Alignment.TopEnd))
            Column(Modifier.align(if (left) Alignment.BottomEnd else Alignment.BottomStart), horizontalAlignment = if (left) Alignment.End else Alignment.Start) {
                LootLog(vm)
                MapBadge(vm)
            }
            // skills sit on the floor strip under the hero's feet so they never cover the character
            Hotbar(vm, Modifier.align(Alignment.BottomCenter).offset(y = 6.dp))
            MenuBar(vm, Modifier.align(if (left) Alignment.BottomStart else Alignment.BottomEnd))
            val open = vm.panel
            if (open != null) {
                PanelSheet(vm, open, Modifier.align(if (left) Alignment.CenterStart else Alignment.CenterEnd))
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
    if (vm.idleScreen) IdleScreen(vm)
    if (vm.worldMap) WorldMapScreen(vm)
    if (vm.reports.isNotEmpty()) AfkDialog(vm)
    if (vm.advancing) AdvanceDialog(vm)
    if ((vm.loginReady || vm.loginGot != null) && vm.reports.isEmpty()) LoginDialog(vm)
}

@Composable
private fun Hud(vm: GameVM, modifier: Modifier) {
    @Suppress("UNUSED_VARIABLE") val tick = vm.hud
    val h = vm.game.hero ?: return
    val w = vm.game.world
    val d = w.derived ?: return
    Column(modifier) {
        Column(
            Modifier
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
                T(h.sub?.title ?: h.cls.title, h.sub?.let { Color(it.color) } ?: Pal.Dim, 11.sp, maxLines = 1)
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
        Spacer(Modifier.height(4.dp))
        // Solar Flare event + active buffs
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            val flare = flareActive()
            val mins = flareMinutes()
            T(
                if (flare) "☀ SOLAR FLARE x2 XP · ${mins}m" else "☀ flare in ${mins / 60}h ${mins % 60}m",
                if (flare) Pal.Gold else Pal.Dim, 9.sp, bold = flare,
                modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(if (flare) Pal.Gold.copy(alpha = 0.2f) else Glass).padding(horizontal = 6.dp, vertical = 2.dp),
            )
            for ((k, t) in w.buffs) {
                if (t <= 0f) continue
                val label = when (k) {
                    "dmg" -> "DMG+"
                    "atkspd" -> "SPD+"
                    "guard" -> "GUARD"
                    "forge" -> "QUENCH"
                    "yield:MINING", "yield:HARVEST" -> "x2 YIELD"
                    else -> k
                }
                T("$label ${t.toInt() + 1}s", Pal.Green, 9.sp, bold = true, modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(Glass).padding(horizontal = 6.dp, vertical = 2.dp))
            }
            val xpMult = com.courieriot.frontier.game.stageXpMult(h.lvl, w.mapIdx)
            if (xpMult < 1.0) {
                T(
                    "OUT-LEVELED · ${(xpMult * 100).toInt()}% XP", Pal.Gold, 9.sp, bold = true,
                    modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(Glass).padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            if (w.lureT > 0f) {
                T("LURE ${w.lureT.toInt() + 1}s", Pal.Gold, 9.sp, bold = true, modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(Glass).padding(horizontal = 6.dp, vertical = 2.dp))
            }
            vm.game.hero?.let { hh ->
                val now = System.currentTimeMillis()
                for ((k, e) in hh.effects) {
                    if (e.until <= now) continue
                    val m = ((e.until - now) / 60000L) + 1
                    T(
                        "${com.courieriot.frontier.game.BONUS_NAMES[k] ?: k} ${m}m", Pal.Cyan, 9.sp, bold = true,
                        modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(Glass).padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TopButtons(vm: GameVM, modifier: Modifier) {
    live(vm)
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
        val gels = vm.game.hero?.let { (it.inv["med_gel"] ?: 0) + (it.inv["nano_gel"] ?: 0) } ?: 0
        PixelButton("GEL $gels", Pal.Pink, small = true, sub = if (acc.autoGel) "auto" else "manual") { vm.act { world.manualGel() } }
        PixelButton(if (acc.autoGel) "A-GEL ✓" else "A-GEL ✗", if (acc.autoGel) Pal.Pink else Pal.Dim, small = true) { vm.act { acc.autoGel = !acc.autoGel } }
        PixelButton("☾", Pal.Violet, small = true) { vm.closePanel(); vm.idleScreen = true }
        PixelButton("⚙", Pal.Text, small = true) { vm.showSettings = true }
    }
}

/**
 * Dimmed idle screen for leaving the game running: near-black (cheap on OLED), the screen brightness is
 * turned right down and the world only redraws once a second. The game keeps playing underneath.
 */
@Composable
private fun IdleScreen(vm: GameVM) {
    @Suppress("UNUSED_VARIABLE") val tick = vm.frame
    val ctx = LocalContext.current
    DisposableEffect(Unit) {
        val win = (ctx as? android.app.Activity)?.window
        val before = win?.attributes?.screenBrightness ?: -1f
        win?.let { w -> w.attributes = w.attributes.also { it.screenBrightness = 0.02f } }
        onDispose { win?.let { w -> w.attributes = w.attributes.also { it.screenBrightness = before } } }
    }
    val g = vm.game
    val h = g.hero
    val r = g.rates
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF000000))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { vm.idleScreen = false },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            T("IDLE MODE", Color(0xFF3A3F5A), 12.sp, bold = true)
            if (h != null) {
                T("${h.name} · Lv ${h.lvl} · ${g.world.map.name}", Color(0xFF6A7090), 14.sp, bold = true)
                T("XP ${(h.xp / xpToLevel(h.lvl) * 100).toInt()}%", Color(0xFF5A4A8A), 12.sp)
                if (r.span >= 20.0) {
                    T(
                        "${fmt(r.xpH)} XP/h · ⬡${fmt(r.creditsH)}/h · ${fmt(r.killsH)} kills/h",
                        Color(0xFF4A5070), 11.sp,
                    )
                }
                T("Bag ${h.inv.size}/${g.invCap(h)}", if (h.inv.size >= g.invCap(h)) Color(0xFF8A3A4A) else Color(0xFF4A5070), 11.sp)
            }
            Spacer(Modifier.height(10.dp))
            T("Tap anywhere to wake", Color(0xFF2C3150), 10.sp)
        }
    }
}

@Composable
private fun Hotbar(vm: GameVM, modifier: Modifier) {
    @Suppress("UNUSED_VARIABLE") val tick = vm.hud
    val h = vm.game.hero ?: return
    val w = vm.game.world
    val d = w.derived
    val bar = w.hotbar()
    val gathering = w.gatherSkill() != null
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        if (gathering) T("${w.gatherSkill()?.title?.uppercase()} SKILLS", Pal.Green, 8.sp, bold = true)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (i in 0 until HOTBAR_SLOTS) {
                val s = bar.getOrNull(i)
                if (s == null) {
                    if (gathering) continue
                    Box(
                        Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(0x66070A18))
                            .border(1.dp, Pal.Line, CircleShape)
                            .clickable { vm.togglePanel(Tab.ABILITIES) },
                        contentAlignment = Alignment.Center,
                    ) { T("+", Pal.Dim, 16.sp, bold = true) }
                    continue
                }
                val c = Color(s.color)
                val left = w.cdLeft(s)
                val total = talentCd(h, s, d?.cdr ?: 0.0)
                val frac = if (total > 0f) (left / total).coerceIn(0f, 1f) else 0f
                Box(
                    Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color(0xCC070A18))
                        .border(2.dp, if (frac > 0f) c.copy(alpha = 0.4f) else c, CircleShape)
                        .clickable {
                            if (!w.castSkill(s)) vm.game.toast(
                                when {
                                    frac > 0f -> "${s.name} is recharging"
                                    s.res != null && s.res != Skill.SMITHING -> "Gather a ${s.res.title.lowercase()} node first"
                                    else -> "No target in range"
                                },
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (frac > 0f) {
                        Canvas(Modifier.fillMaxSize()) {
                            drawArc(Color(0xAA000000), -90f, 360f * frac, true, Offset.Zero, Size(size.width, size.height))
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        T(s.glyph, c, 11.sp, bold = true)
                        T(if (frac > 0f) "${left.toInt() + 1}s" else "R${h.rank(s.id)}", Pal.Text, 7.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun LootLog(vm: GameVM) {
    @Suppress("UNUSED_VARIABLE") val tick = vm.hud
    val log = vm.game.world.lootLog
    if (log.isEmpty()) return
    Column(Modifier.padding(bottom = 4.dp)) {
        for (l in log.toList()) {
            val a = (1f - (l.age - 3.5f).coerceAtLeast(0f) / 1.5f).coerceIn(0f, 1f)
            val shard = l.id.startsWith("shard:")
            T(
                if (shard) "◆ ${com.courieriot.frontier.game.MONSTERS[l.id.removePrefix("shard:")]?.name} Shard" else "+${l.qty} ${l.name}",
                Color(if (shard) 0xFF7DF9FF else l.color).copy(alpha = a), 11.sp, bold = true,
                modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(Glass.copy(alpha = 0.5f * a)).padding(horizontal = 6.dp, vertical = 1.dp),
            )
        }
    }
}

@Composable
private fun MapBadge(vm: GameVM) {
    live(vm)
    val acc = vm.game.acc
    val w = vm.game.world
    Column(
        Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Glass)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        T(w.map.name.uppercase(), Pal.Text, 11.sp, bold = true)
        val next = w.map.right
        if (!w.map.town && !w.map.boss && w.map.mobs.isNotEmpty()) {
            val need = MAPS.getOrNull(next)?.unlockKills ?: 0
            val k = acc.mapKills[w.mapIdx]
            T(if (next >= 0 && k < need) "Portal: $k/$need kills" else "Kills: $k", Pal.Dim, 10.sp)
        }
        if (w.targetNode >= 0) T("Gathering · tap elsewhere to stop", Pal.Green, 10.sp)
    }
}

@Composable
private fun MenuBar(vm: GameVM, modifier: Modifier) {
    live(vm)
    val h = vm.game.hero
    Row(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Glass)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        for (t in Tab.values().filter { it !in TOWN_ONLY }) {
            val sel = vm.panel == t
            val badge = badgeFor(vm, t)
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
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                T(if (badge) "${t.label}•" else t.label, c, 9.sp, bold = true)
            }
        }
        @Suppress("UNUSED_VARIABLE") val unused = h
    }
}

private fun badgeFor(vm: GameVM, t: Tab): Boolean {
    val g = vm.game
    val h = g.hero
    return when (t) {
        Tab.STATS -> (h?.statPts ?: 0) > 0
        Tab.ABILITIES -> (h?.talentPts ?: 0) > 0 || (h?.skillPts ?: 0) > 0 || g.canAdvance()
        Tab.QUESTS -> g.questDone() || g.acc.dailies.any { !it.claimed && g.dailyProgress(it) >= it.n }
        else -> false
    }
}

@Composable
private fun PanelSheet(vm: GameVM, tab: Tab, modifier: Modifier) {
    Column(
        modifier
            .fillMaxHeight()
            .fillMaxWidth(if (tab == Tab.ABILITIES) 0.86f else 0.56f)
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
                Tab.ABILITIES -> AbilitiesPanel(vm)
                Tab.FORGE -> ForgePanel(vm)
                Tab.SHOP -> ShopPanel(vm)
                Tab.QUESTS -> QuestsPanel(vm)
                Tab.CODEX -> CodexPanel(vm)
                Tab.CREW -> CrewPanel(vm)
                Tab.MAP -> {}
            }
        }
    }
}

@Composable
private fun SheetHeader(vm: GameVM, tab: Tab) {
    live(vm)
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
            // Forge/Trader only show up while you're standing in town
            for (t in Tab.values().filter { it !in TOWN_ONLY || vm.game.world.map.town }) {
                val sel = t == tab
                val badge = badgeFor(vm, t)
                Box(
                    Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(if (sel) Pal.Cyan.copy(alpha = 0.18f) else Color.Transparent)
                        .border(1.dp, if (sel) Pal.Cyan else if (badge) Pal.Gold else Pal.Line, RoundedCornerShape(5.dp))
                        .clickable { if (t == Tab.MAP) vm.worldMap = true else { if (t == Tab.GEAR) vm.gearChest = false; vm.panel = t } }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                ) { T(if (badge) "${t.label}•" else t.label, if (sel) Pal.Cyan else if (badge) Pal.Gold else Pal.Text, 10.sp, bold = true) }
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
    val list = vm.reports
    AlertDialog(
        onDismissRequest = { vm.dismissReports() },
        containerColor = Pal.Panel,
        title = { T("WHILE YOU WERE AWAY", Pal.Gold, 15.sp, bold = true) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                for (r in list) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Pal.Panel2)
                            .padding(8.dp),
                    ) {
                        T("${r.heroName} · ${r.activity.label} in ${r.where} · ${duration(r.seconds)}", Pal.Text, 12.sp, bold = true)
                        r.note?.let { T(it, Pal.Red, 11.sp) }
                        val parts = buildList {
                            if (r.kills > 0) add("☠ ${r.kills} kills")
                            if (r.xp >= 1) add("+${fmt(r.xp)} XP" + if (r.levels > 0) " (+${r.levels} Lv!)" else "")
                            if (r.credits >= 1) add("+${fmt(r.credits)} credits")
                            r.skill?.let { s -> add("+${fmt(r.skillXp)} ${s.title} XP" + if (r.skillLevels > 0) " (+${r.skillLevels} Lv!)" else "") }
                            if (r.shards > 0) add("◆ ${r.shards} shard${if (r.shards > 1) "s" else ""}")
                        }
                        if (parts.isNotEmpty()) T(parts.joinToString(" · "), Pal.Violet, 11.sp)
                        if (r.items.isNotEmpty()) {
                            T(r.items.entries.joinToString(", ") { (id, n) -> "+$n ${item(id)?.name ?: id}" }, Pal.Dim, 10.sp)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { vm.dismissReports() }) { T("CLAIM ALL", Pal.Cyan, 13.sp, bold = true) } },
    )
}

@Composable
private fun LoginDialog(vm: GameVM) {
    val acc = vm.game.acc
    val got = vm.loginGot
    AlertDialog(
        onDismissRequest = { if (got != null) { vm.loginGot = null; vm.loginReady = false } },
        containerColor = Pal.Panel,
        title = { T("DAILY SUPPLY DROP", Pal.Gold, 15.sp, bold = true) },
        text = {
            Column {
                val nextDay = if (acc.loginDay == com.courieriot.frontier.game.today() - 1) acc.loginStreak + 1 else 1
                T(if (got == null) "Day $nextDay of your login streak. Come back every day for better rewards." else "Claimed! See you tomorrow.", Pal.Text, 12.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    com.courieriot.frontier.game.LOGIN_REWARDS.forEachIndexed { i, r ->
                        val today = (nextDay - 1) % 7 == i
                        Box(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (today) Pal.Gold.copy(alpha = 0.2f) else Pal.Panel2)
                                .border(1.dp, if (today) Pal.Gold else Pal.Line, RoundedCornerShape(6.dp))
                                .padding(3.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                T("D${i + 1}", Pal.Dim, 8.sp, bold = true)
                                T(rewardShort(r), if (today) Pal.Gold else Pal.Text, 8.sp, center = true)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (got == null) {
                TextButton(onClick = { vm.claimLoginNow() }) { T("CLAIM", Pal.Gold, 13.sp, bold = true) }
            } else {
                TextButton(onClick = { vm.loginGot = null; vm.loginReady = false }) { T("NICE", Pal.Cyan, 13.sp, bold = true) }
            }
        },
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
                val firstHero = vm.game.acc.heroes.isEmpty()
                vm.creating = false
                vm.act { createHero(name.trim(), cls) }
                if (firstHero) vm.firstHeroCreated()
                vm.panel = null
            }
            Spacer(Modifier.height(8.dp))
            if (!first) {
                PixelButton("CANCEL", Pal.Dim, modifier = Modifier.fillMaxWidth()) { vm.creating = false }
            } else {
                PixelButton("BACK TO TITLE", Pal.Dim, modifier = Modifier.fillMaxWidth()) { vm.creating = false; vm.toTitle() }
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
