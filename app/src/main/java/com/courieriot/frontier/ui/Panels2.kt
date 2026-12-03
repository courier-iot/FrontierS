package com.courieriot.frontier.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.sp
import com.courieriot.frontier.GameVM
import com.courieriot.frontier.game.ACTIVE_SKILLS
import com.courieriot.frontier.game.ActiveSkill
import com.courieriot.frontier.game.DailyTask
import com.courieriot.frontier.game.LOGIN_REWARDS
import com.courieriot.frontier.game.LoginReward
import com.courieriot.frontier.game.MAPS
import com.courieriot.frontier.game.MONSTERS
import com.courieriot.frontier.game.QType
import com.courieriot.frontier.game.QUESTS
import com.courieriot.frontier.game.REFINES
import com.courieriot.frontier.game.SHARDS
import com.courieriot.frontier.game.SHARD_TIERS
import com.courieriot.frontier.game.Skill
import com.courieriot.frontier.game.Sub
import com.courieriot.frontier.game.UPGRADES
import com.courieriot.frontier.game.advance
import com.courieriot.frontier.game.buyUpgrade
import com.courieriot.frontier.game.cancelSmelt
import com.courieriot.frontier.game.claimDaily
import com.courieriot.frontier.game.claimQuest
import com.courieriot.frontier.game.currentQuest
import com.courieriot.frontier.game.dailyProgress
import com.courieriot.frontier.game.ensureFurnaces
import com.courieriot.frontier.game.fmt
import com.courieriot.frontier.game.furnaceProgress
import com.courieriot.frontier.game.have
import com.courieriot.frontier.game.questDone
import com.courieriot.frontier.game.questProgress
import com.courieriot.frontier.game.queueSmelt
import com.courieriot.frontier.game.refineSecs
import com.courieriot.frontier.game.roman
import com.courieriot.frontier.game.shardTier
import com.courieriot.frontier.game.skillsFor
import com.courieriot.frontier.game.today
import com.courieriot.frontier.game.item as itemDef

// =====================================================================
//  QUESTS · Quartermaster Vex, daily tasks, login streak
// =====================================================================

@Composable
fun QuestsPanel(vm: GameVM) {
    live(vm)
    val game = vm.game
    val acc = game.acc
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 10.dp)) {
        item {
            live(vm)
            val q = game.currentQuest()
            Card(border = Pal.Gold.copy(alpha = 0.6f)) {
                Column {
                    T("QUARTERMASTER VEX", Pal.Gold, 11.sp, bold = true)
                    if (q == null) {
                        T("You've done everything I had for you on Kepler-9. For now…", Pal.Text, 12.sp)
                    } else {
                        T("${acc.questIdx + 1}/${QUESTS.size} · ${q.title}", Pal.Text, 14.sp, bold = true)
                        T(q.text, Pal.Dim, 11.sp)
                        Spacer(Modifier.height(6.dp))
                        val p = game.questProgress(q)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Bar(p.toFloat() / q.n, Pal.Gold, Modifier.weight(1f), 7.dp)
                            T("  $p/${q.n}", Pal.Text, 11.sp, bold = true)
                        }
                        Spacer(Modifier.height(4.dp))
                        val rewards = buildList {
                            add("⬡ ${q.credits}")
                            if (q.teleports > 0) add("◈ ${q.teleports} teleports")
                            if (q.talentPts > 0) add("✦ ${q.talentPts} Skill Point")
                        }.joinToString(" · ")
                        var info by remember { mutableStateOf<String?>(null) }
                        info?.let { ItemPopup(vm, it, Where.INFO, { info = null }) }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            T("Reward: $rewards", Pal.Dim, 10.sp)
                            for ((id, n) in q.items) {
                                ItemGlyph(itemDef(id), size = 28.dp, count = n) { info = id }
                            }
                        }
                        if (q.type == QType.HAVE) T("Items are handed over when you claim.", Pal.Dim, 10.sp)
                        Spacer(Modifier.height(6.dp))
                        PixelButton("CLAIM REWARD", Pal.Gold, enabled = game.questDone(), modifier = Modifier.fillMaxWidth()) { vm.act { claimQuest() } }
                    }
                }
            }
        }
        item {
            T("DAILY TASKS · reset at midnight", Pal.Dim, 11.sp, bold = true, modifier = Modifier.padding(top = 8.dp, bottom = 3.dp))
        }
        items(acc.dailies.indices.toList(), key = { "d$it" }) { i ->
            live(vm)
            val t = acc.dailies.getOrNull(i) ?: return@items
            DailyRow(vm, i, t)
        }
        item {
            live(vm)
            val allDone = acc.dailies.isNotEmpty() && acc.dailies.all { it.claimed }
            T(
                if (acc.dailyBonusClaimed) "All dailies done today ✓ (bonus claimed)" else if (allDone) "" else "Finish all three for +3 teleports and 2 Nano Gels.",
                if (acc.dailyBonusClaimed) Pal.Green else Pal.Dim, 10.sp, modifier = Modifier.padding(vertical = 4.dp),
            )
        }
        item {
            live(vm)
            T("LOGIN STREAK · day ${acc.loginStreak}", Pal.Dim, 11.sp, bold = true, modifier = Modifier.padding(top = 8.dp, bottom = 3.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                LOGIN_REWARDS.forEachIndexed { i, r ->
                    val claimedToday = acc.loginDay == today()
                    val dayInCycle = if (acc.loginStreak == 0) -1 else (acc.loginStreak - 1) % LOGIN_REWARDS.size
                    val done = i <= dayInCycle
                    Box(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (done) Pal.Green.copy(alpha = 0.15f) else Pal.Panel)
                            .border(1.dp, if (i == dayInCycle && claimedToday) Pal.Green else Pal.Line, RoundedCornerShape(6.dp))
                            .padding(4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            T("DAY ${i + 1}", Pal.Dim, 8.sp, bold = true)
                            T(rewardShort(r), if (done) Pal.Green else Pal.Text, 9.sp, center = true)
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

fun rewardShort(r: LoginReward): String = buildList {
    if (r.credits > 0) add("⬡${r.credits}")
    r.items.forEach { (id, n) -> add("${n} ${itemDef(id)?.name?.substringBefore(' ')}") }
    if (r.teleports > 0) add("◈${r.teleports}")
}.joinToString("\n")

@Composable
private fun DailyRow(vm: GameVM, i: Int, t: DailyTask) {
    val game = vm.game
    val p = game.dailyProgress(t)
    val label = when (t.type) {
        QType.KILL -> "Defeat ${t.n} ${MONSTERS[t.key]?.name ?: t.key}s"
        QType.GATHER -> "Gather ${t.n} resources"
        QType.FORGE -> "Forge ${t.n} items"
        QType.SMELT -> "Smelt ${t.n} bars"
        QType.CAST -> "Use skills ${t.n} times"
        else -> "Task"
    }
    Card(border = if (t.claimed) Pal.Green.copy(alpha = 0.5f) else Pal.Line) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                T(label, if (t.claimed) Pal.Green else Pal.Text, 12.sp, bold = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Bar(p.toFloat() / t.n, if (t.claimed) Pal.Green else Pal.Cyan, Modifier.weight(1f), 5.dp)
                    T("  $p/${t.n}", Pal.Dim, 10.sp)
                }
                T("⬡ ${t.credits} · ◈ 1", Pal.Dim, 10.sp)
            }
            Spacer(Modifier.width(8.dp))
            PixelButton(if (t.claimed) "DONE" else "CLAIM", Pal.Cyan, enabled = !t.claimed && p >= t.n, small = true) { vm.act { claimDaily(i) } }
        }
    }
}

// =====================================================================
//  SHARDS · monster codex
// =====================================================================

@Composable
fun CodexPanel(vm: GameVM) {
    live(vm)
    val acc = vm.game.acc
    val mobs = MONSTERS.values.sortedBy { it.lvl }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 10.dp)) {
        item {
            T(
                "Monsters sometimes drop a Shard. Shards stack into tiers (${SHARD_TIERS.joinToString(" / ")}) that boost your whole account.",
                Pal.Dim, 11.sp, modifier = Modifier.padding(vertical = 6.dp),
            )
        }
        items(mobs, key = { it.id }) { m ->
            live(vm)
            val kills = acc.monsterKills[m.id] ?: 0
            val n = acc.shards[m.id] ?: 0
            val tier = shardTier(n)
            val def = SHARDS[m.id]
            val known = kills > 0
            val col = if (known) Color(m.color) else Pal.Dim
            var open by remember { mutableStateOf(false) }
            if (open && known) ShardPopup(vm, m.id) { open = false }
            Card(border = if (tier > 0) col.copy(alpha = 0.7f) else Pal.Line, modifier = Modifier.clickable { open = true }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ShardGem(col, tier)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            T(if (known) m.name else "???", col, 13.sp, bold = true)
                            Spacer(Modifier.width(6.dp))
                            T(if (tier > 0) "TIER ${roman(tier)}" else "", Pal.Gold, 10.sp, bold = true)
                        }
                        T(
                            if (known) "Lv ${m.lvl} · $kills defeated · $n shard${if (n == 1) "" else "s"}" else "Lv ${m.lvl} · not yet defeated",
                            Pal.Dim, 10.sp,
                        )
                        val next = SHARD_TIERS.firstOrNull { it > n }
                        if (known && next != null) Bar(n.toFloat() / next, col, Modifier.fillMaxWidth().padding(top = 3.dp), 4.dp)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

/** Shard details: the account bonus, its skill link and the monster's drops (tap a drop for its info). */
@Composable
private fun ShardPopup(vm: GameVM, monster: String, onClose: () -> Unit) {
    live(vm)
    val acc = vm.game.acc
    val m = MONSTERS[monster] ?: return
    val kills = acc.monsterKills[m.id] ?: 0
    val n = acc.shards[m.id] ?: 0
    val tier = shardTier(n)
    val def = SHARDS[m.id]
    val col = Color(m.color)
    var info by remember { mutableStateOf<String?>(null) }
    info?.let { ItemPopup(vm, it, Where.INFO, { info = null }) }
    Popup(onClose, col) {
        PopupTitle(m.name, "Lv ${m.lvl} · $kills defeated · $n shards" + if (tier > 0) " · TIER ${roman(tier)}" else "", col, onClose) {
            ShardGem(col, tier)
        }
        if (def != null) {
            val per = if (def.bonus == "def") "+${fmt(def.per)}" else "+" + String.format("%.1f%%", def.per * 100)
            T("${def.desc} $per per tier · now ${if (tier == 0) "inactive" else "x$tier"}", if (tier > 0) Pal.Text else Pal.Dim, 11.sp, modifier = Modifier.padding(top = 4.dp))
            if (def.link.isNotEmpty()) {
                T(
                    "Link: +${(com.courieriot.frontier.game.SHARD_LINK_PER * 100).toInt()}% ${com.courieriot.frontier.game.TAG_NAMES[def.link] ?: def.link} skill power per tier",
                    if (tier > 0) Pal.Violet else Pal.Dim, 10.sp,
                )
            }
            val next = SHARD_TIERS.firstOrNull { it > n }
            T(if (next != null) "Next tier at $next shards" else "Max tier", Pal.Dim, 10.sp)
        }
        Spacer(Modifier.height(6.dp))
        T("DROPS", Pal.Dim, 10.sp, bold = true)
        val seen = acc.seenDrops[m.id] ?: emptySet()
        Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (dr in m.drops) {
                val k = dr.item in seen
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ItemGlyph(itemDef(dr.item), known = k, size = 34.dp, dim = !k) { if (k) info = dr.item }
                    T(if (k && tier >= 1) String.format("%.1f%%", dr.chance * 100) else if (k) "" else "???", Pal.Dim, 8.sp)
                }
            }
        }
        T("Drop rates show from Tier I.", Pal.Dim, 9.sp)
    }
}

@Composable
private fun ShardGem(c: Color, tier: Int) {
    Canvas(Modifier.size(34.dp)) {
        val w = size.width
        val h = size.height
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.5f, h * 0.05f)
            lineTo(w * 0.85f, h * 0.4f)
            lineTo(w * 0.5f, h * 0.95f)
            lineTo(w * 0.15f, h * 0.4f)
            close()
        }
        drawPath(path, if (tier > 0) c else c.copy(alpha = 0.25f))
        drawPath(path, Color(0xFF0C0A14), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f))
        drawLine(Color.White.copy(alpha = 0.6f), Offset(w * 0.5f, h * 0.1f), Offset(w * 0.3f, h * 0.4f), 2f)
        for (i in 0 until tier) {
            drawCircle(Color(0xFFFFD25A), 2.5f, Offset(w * (0.2f + i * 0.2f), h * 0.98f))
        }
    }
}

// =====================================================================
//  REFINERY (inside the Forge)
// =====================================================================

@Composable
fun RefineryList(vm: GameVM) {
    live(vm)
    val game = vm.game
    game.ensureFurnaces()
    val h = game.hero ?: return
    @Suppress("UNUSED_VARIABLE") val tick = vm.hud
    val now = System.currentTimeMillis()
    var qty by remember { mutableStateOf(10) }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 10.dp)) {
        item {
            T("Smelt 3 ore into 1 bar. Furnaces keep working while you're away. Bars go to your storage chest.", Pal.Dim, 11.sp, modifier = Modifier.padding(vertical = 6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 4.dp)) {
                T("BARS PER TAP", Pal.Dim, 10.sp, bold = true, modifier = Modifier.padding(end = 6.dp))
                QtyStepper(qty, 999, { qty = it })
            }
        }
        items(game.acc.furnaces.indices.toList(), key = { "f$it" }) { i ->
            live(vm)
            val f = game.acc.furnaces[i]
            val r = REFINES.firstOrNull { it.bar == f.bar }
            Card(border = if (r != null) Color(itemDef(r.bar)?.color ?: 0xFFFFFFFF).copy(alpha = 0.6f) else Pal.Line) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        T("FURNACE ${i + 1}", Pal.Dim, 11.sp, bold = true)
                        Spacer(Modifier.weight(1f))
                        if (r != null) {
                            T("${itemDef(r.bar)?.name} · ${f.queued} queued", Pal.Text, 11.sp)
                            Spacer(Modifier.width(6.dp))
                            PixelButton("STOP", Pal.Red, small = true) { vm.act { cancelSmelt(i) } }
                        } else T("idle", Pal.Dim, 11.sp)
                    }
                    if (r != null) {
                        Spacer(Modifier.height(4.dp))
                        Bar(game.furnaceProgress(f, now), Color(itemDef(r.bar)?.color ?: 0xFFFFFFFF), Modifier.fillMaxWidth(), 6.dp)
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        for (rd in REFINES) {
                            val ok = (h.skillLvl[Skill.SMITHING] ?: 1) >= rd.lvl
                            val ore = game.have(rd.ore)
                            val known = game.acc.seen(rd.ore)
                            PixelButton(
                                if (known) itemDef(rd.bar)?.name?.substringBefore(' ') ?: "" else "???",
                                Color(itemDef(rd.bar)?.color ?: 0xFFFFFFFF),
                                enabled = ok && known && ore >= rd.oreQty && (f.bar == null || f.bar == rd.bar),
                                small = true,
                                sub = if (!ok) "Smith ${rd.lvl}" else "${ore / rd.oreQty} · ${game.refineSecs(rd).toInt()}s",
                                modifier = Modifier.weight(1f),
                            ) { vm.act { queueSmelt(i, rd, qty) } }
                        }
                    }
                }
            }
        }
        item { T("Each tap queues up to $qty bars (as much ore as you have). Higher Smithing makes smelting faster.", Pal.Dim, 10.sp, modifier = Modifier.padding(vertical = 8.dp)) }
    }
}

// =====================================================================
//  COLONY UPGRADES (inside the Trader)
// =====================================================================

@Composable
fun UpgradesList(vm: GameVM) {
    live(vm)
    val acc = vm.game.acc
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 10.dp)) {
        item { T("Permanent upgrades for your whole colony.", Pal.Dim, 11.sp, modifier = Modifier.padding(vertical = 6.dp)) }
        items(UPGRADES, key = { it.id }) { u ->
            live(vm)
            val lv = acc.up(u.id)
            val maxed = lv >= u.max
            val cost = u.cost(lv)
            Card(border = if (lv > 0) Pal.Cyan.copy(alpha = 0.5f) else Pal.Line) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        T("${u.name}  Lv $lv/${u.max}", Pal.Text, 13.sp, bold = true)
                        T(u.desc, Pal.Dim, 10.sp)
                        Bar(lv.toFloat() / u.max, if (maxed) Pal.Gold else Pal.Cyan, Modifier.fillMaxWidth().padding(top = 3.dp), 4.dp)
                    }
                    Spacer(Modifier.width(8.dp))
                    PixelButton(if (maxed) "MAX" else "BUY", Pal.Gold, enabled = !maxed && acc.credits >= cost, small = true, sub = if (maxed) null else "⬡ ${fmt(cost)}") {
                        vm.act { buyUpgrade(u) }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

// =====================================================================
//  CLASS ADVANCEMENT dialog
// =====================================================================

@Composable
fun AdvanceDialog(vm: GameVM) {
    val h = vm.game.hero ?: return
    val subs = Sub.values().filter { it.cls == h.cls }
    AlertDialog(
        onDismissRequest = { vm.advancing = false },
        containerColor = Pal.Panel,
        title = { T("CHOOSE YOUR PATH", Pal.Gold, 15.sp, bold = true) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                T("This choice is permanent for ${h.name}. You get 3 Talent Points, 1 Skill Point, a new passive Talent tab and a new subclass Skill.", Pal.Dim, 11.sp)
                Spacer(Modifier.height(8.dp))
                for (s in subs) {
                    val c = Color(s.color)
                    val skill = ACTIVE_SKILLS.firstOrNull { it.sub == s }
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(c.copy(alpha = 0.12f))
                            .border(1.dp, c, RoundedCornerShape(8.dp))
                            .clickable {
                                vm.act { advance(s) }
                                vm.advancing = false
                            }
                            .padding(10.dp),
                    ) {
                        T(s.title.uppercase(), c, 14.sp, bold = true)
                        T(s.blurb, Pal.Text, 11.sp)
                        T("Passive: " + s.passive.entries.joinToString(", ") { (k, v) -> "${com.courieriot.frontier.game.BONUS_NAMES[k] ?: k} +" + if (k == "def") fmt(v) else "${(v * 100).toInt()}%" }, Pal.Dim, 10.sp)
                        if (skill != null) T("Skill: ${skill.name} · ${skill.desc}", Pal.Dim, 10.sp)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { vm.advancing = false }) { T("LATER", Pal.Dim, 12.sp, bold = true) } },
    )
}

@Suppress("unused")
private fun mapName(i: Int) = MAPS.getOrNull(i)?.name ?: "?"

@Suppress("unused")
private fun boxSize() = Size(1f, 1f)
