package com.courieriot.frontier.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.courieriot.frontier.GameVM
import com.courieriot.frontier.game.Activity
import com.courieriot.frontier.game.BONUS_NAMES
import com.courieriot.frontier.game.BOSS_MAP
import com.courieriot.frontier.game.ItemDef
import com.courieriot.frontier.game.ItemType
import com.courieriot.frontier.game.MAPS
import com.courieriot.frontier.game.MAX_HEROES
import com.courieriot.frontier.game.MONSTERS
import com.courieriot.frontier.game.NODES
import com.courieriot.frontier.game.RECIPES
import com.courieriot.frontier.game.SHOP
import com.courieriot.frontier.game.STAT_DESC
import com.courieriot.frontier.game.STAT_NAMES
import com.courieriot.frontier.game.Skill
import com.courieriot.frontier.game.Slot
import com.courieriot.frontier.game.TALENTS
import com.courieriot.frontier.game.TalentDef
import com.courieriot.frontier.game.fmt
import com.courieriot.frontier.game.item as itemDef
import com.courieriot.frontier.game.skillXpToLevel
import com.courieriot.frontier.game.xpToLevel

// ---------------------------------------------------------------------
//  helpers
// ---------------------------------------------------------------------

private fun pct(v: Double): String = if (v * 100 >= 10 || v == 0.0) "${(v * 100).toInt()}%" else String.format("%.1f%%", v * 100)

fun itemInfo(d: ItemDef): String {
    val parts = mutableListOf<String>()
    if (d.type == ItemType.GEAR) {
        parts.add("Lv ${d.lvl}")
        d.cls?.let { parts.add(it.title) }
        if (d.atk > 0) parts.add("ATK +${d.atk}")
        if (d.def > 0) parts.add("DEF +${d.def}")
        if (d.hp > 0) parts.add("HP +${d.hp}")
        if (d.power > 0) parts.add("Power +${d.power}")
        d.bonus.forEach { (k, v) -> parts.add("${BONUS_NAMES[k] ?: k} +${pct(v)}") }
    }
    if (d.desc.isNotEmpty()) parts.add(d.desc)
    return parts.joinToString(" · ")
}

private fun letter(d: ItemDef): String = when (d.slot) {
    Slot.WEAPON -> "W"
    Slot.HELMET -> "H"
    Slot.ARMOR -> "A"
    Slot.TRINKET -> "T"
    Slot.PICK -> "P"
    Slot.SICKLE -> "S"
    null -> when (d.type) {
        ItemType.CONSUMABLE -> "+"
        ItemType.KEY -> "K"
        else -> d.name.take(1)
    }
}

private fun LazyListScope.header(text: String, color: Color = Pal.Dim) {
    item { T(text, color, 11.sp, bold = true, modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)) }
}

@Composable
private fun PanelList(content: LazyListScope.() -> Unit) {
    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp),
        content = content,
    )
}

// ---------------------------------------------------------------------
//  GEAR
// ---------------------------------------------------------------------

@Composable
fun GearPanel(vm: GameVM) {
    @Suppress("UNUSED_VARIABLE") val u = vm.ui
    val h = vm.game.hero ?: return
    val acc = vm.game.acc
    val cargo = acc.cargo.entries.mapNotNull { (id, n) -> itemDef(id)?.let { it to n } }
        .sortedWith(compareBy<Pair<ItemDef, Int>>({ it.first.type.ordinal }, { it.first.slot?.ordinal ?: 0 }, { -it.first.lvl }))
    PanelList {
        header("EQUIPPED · tap to unequip")
        val slots = Slot.values().toList().chunked(3)
        for (row in slots) {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (s in row) {
                        val d = h.equip[s]?.let { itemDef(it) }
                        Box(
                            Modifier
                                .weight(1f)
                                .padding(vertical = 3.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Pal.Panel)
                                .border(1.dp, d?.let { Color(it.color) } ?: Pal.Line, RoundedCornerShape(6.dp))
                                .clickable(enabled = d != null) { vm.act { unequip(s) } }
                                .padding(6.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (d != null) ItemIcon(d.color, letter(d), 26.dp)
                                Spacer(Modifier.width(5.dp))
                                Column {
                                    T(s.label.uppercase(), Pal.Dim, 9.sp)
                                    T(d?.name ?: "empty", if (d != null) Pal.Text else Pal.Dim, 10.sp, maxLines = 2)
                                }
                            }
                        }
                    }
                }
            }
        }
        header("CARGO · ${cargo.size} kinds (shared by all starfarers)")
        if (cargo.isEmpty()) item { T("Empty. Defeat monsters and gather to fill it.", Pal.Dim, 12.sp) }
        items(cargo, key = { it.first.id }) { (d, n) ->
            Card(border = if (d.type == ItemType.GEAR && h.canEquip(d)) Color(d.color).copy(alpha = 0.6f) else Pal.Line) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ItemIcon(d.color, letter(d))
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        T("${d.name}  x$n", Color(d.color), 12.sp, bold = true)
                        val info = itemInfo(d)
                        if (info.isNotEmpty()) T(info, Pal.Dim, 10.sp)
                    }
                    if (d.type == ItemType.GEAR) {
                        Spacer(Modifier.width(6.dp))
                        PixelButton("EQUIP", Pal.Cyan, enabled = h.canEquip(d), small = true) { vm.act { equip(d.id) } }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

// ---------------------------------------------------------------------
//  STATS & SKILLS
// ---------------------------------------------------------------------

@Composable
fun StatsPanel(vm: GameVM) {
    @Suppress("UNUSED_VARIABLE") val u = vm.ui
    val h = vm.game.hero ?: return
    val d = h.derived()
    PanelList {
        item {
            Card {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        T("Lv ${h.lvl} ${h.cls.title}", Color(h.cls.color), 14.sp, bold = true)
                        Spacer(Modifier.weight(1f))
                        T("${fmt(h.xp)} / ${fmt(xpToLevel(h.lvl))} XP", Pal.Dim, 11.sp)
                    }
                    Spacer(Modifier.height(4.dp))
                    Bar((h.xp / xpToLevel(h.lvl)).toFloat(), Pal.Violet, Modifier.fillMaxWidth())
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                T("STAT POINTS: ${h.statPts}", if (h.statPts > 0) Pal.Gold else Pal.Dim, 12.sp, bold = true)
                Spacer(Modifier.weight(1f))
                PixelButton("AUTO", Pal.Gold, enabled = h.statPts > 0, small = true) { vm.act { autoStats() } }
            }
        }
        for (i in 0..3) {
            item {
                Card(border = if (i == h.cls.mainStat) Color(h.cls.color).copy(alpha = 0.6f) else Pal.Line) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            T("${STAT_NAMES[i]}  ${h.stats[i]}" + if (i == h.cls.mainStat) "  ★" else "", Pal.Text, 13.sp, bold = true)
                            T(STAT_DESC[i], Pal.Dim, 10.sp)
                        }
                        PixelButton("+1", Pal.Cyan, enabled = h.statPts > 0, small = true) { vm.act { addStat(i, 1) } }
                        Spacer(Modifier.width(5.dp))
                        PixelButton("+10", Pal.Cyan, enabled = h.statPts > 0, small = true) { vm.act { addStat(i, 10) } }
                    }
                }
            }
        }
        header("COMBAT")
        item {
            Card {
                Column {
                    StatLine("Damage", fmt(d.dmg))
                    StatLine("Attack time", String.format("%.2fs", d.atkInterval))
                    StatLine("Max HP", fmt(d.maxHp))
                    StatLine("Defense", fmt(d.def))
                    StatLine("Crit chance", pct(d.crit))
                    StatLine("Crit damage", "x" + String.format("%.2f", d.critDmg))
                    if (d.aoe > 0f) StatLine("Blast radius", d.aoe.toInt().toString())
                    if (d.cleave > 0) StatLine("Cleave chance", pct(d.cleave))
                    StatLine("Drop rate", "x" + String.format("%.2f", d.drop))
                    StatLine("XP rate", "x" + String.format("%.2f", d.xpMult))
                    StatLine("AFK gain rate", pct(d.afk), Pal.Gold)
                }
            }
        }
        header("SKILLS")
        for (s in Skill.values()) {
            item {
                val lv = h.skillLvl[s] ?: 1
                val x = h.skillXp[s] ?: 0.0
                Card {
                    Column {
                        Row {
                            T("${s.title} Lv $lv", if (s == Skill.MINING) Pal.Gold else Pal.Green, 13.sp, bold = true)
                            Spacer(Modifier.weight(1f))
                            T("Power ${String.format("%.1f", h.power(s, d))}", Pal.Dim, 11.sp)
                        }
                        Spacer(Modifier.height(3.dp))
                        Bar((x / skillXpToLevel(lv)).toFloat(), if (s == Skill.MINING) Pal.Gold else Pal.Green, Modifier.fillMaxWidth(), 6.dp)
                        Spacer(Modifier.height(3.dp))
                        val nodes = NODES.values.filter { it.skill == s }.joinToString("  ") { (if (lv >= it.lvl) "✓ " else "Lv ${it.lvl} ") + it.name }
                        T(nodes, Pal.Dim, 10.sp)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun StatLine(k: String, v: String, color: Color = Pal.Text) {
    Row(Modifier.fillMaxWidth().padding(vertical = 1.dp)) {
        T(k, Pal.Dim, 12.sp)
        Spacer(Modifier.weight(1f))
        T(v, color, 12.sp, bold = true)
    }
}

// ---------------------------------------------------------------------
//  TALENTS
// ---------------------------------------------------------------------

@Composable
fun TalentsPanel(vm: GameVM) {
    @Suppress("UNUSED_VARIABLE") val u = vm.ui
    val h = vm.game.hero ?: return
    PanelList {
        item {
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                T("TALENT POINTS: ${h.talentPts}", if (h.talentPts > 0) Pal.Gold else Pal.Dim, 12.sp, bold = true)
                Spacer(Modifier.weight(1f))
                val cost = vm.game.talentResetCost(h)
                PixelButton("RESET", Pal.Red, enabled = h.talents.isNotEmpty(), small = true, sub = "⬡ ${fmt(cost)}") {
                    vm.act { resetTalents() }
                }
            }
        }
        header("${h.cls.title.uppercase()} TALENTS", Color(h.cls.color))
        items(TALENTS.filter { it.cls == h.cls }, key = { it.id }) { t -> TalentRow(vm, t) }
        header("UNIVERSAL TALENTS")
        items(TALENTS.filter { it.cls == null }, key = { it.id }) { t -> TalentRow(vm, t) }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun TalentRow(vm: GameVM, t: TalentDef) {
    val h = vm.game.hero ?: return
    val lv = h.talent(t.id)
    val maxed = lv >= t.max
    val per = if (t.pct) pct(t.per) else fmt(t.per).let { if (t.per % 1.0 != 0.0) String.format("%.1f", t.per) else it }
    val now = if (t.pct) pct(t.per * lv) else String.format("%.1f", t.per * lv)
    Card(border = if (lv > 0) Color(h.cls.color).copy(alpha = 0.5f) else Pal.Line) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row {
                    T(t.name, Pal.Text, 13.sp, bold = true)
                    Spacer(Modifier.width(6.dp))
                    T("$lv/${t.max}", if (maxed) Pal.Gold else Pal.Dim, 12.sp)
                }
                T("+$per ${t.desc} per level (now +$now)", Pal.Dim, 10.sp)
            }
            val ok = h.talentPts > 0 && !maxed
            PixelButton("+1", Pal.Violet, enabled = ok, small = true) { vm.act { addTalent(t.id, 1) } }
            Spacer(Modifier.width(5.dp))
            PixelButton("+5", Pal.Violet, enabled = ok, small = true) { vm.act { addTalent(t.id, 5) } }
        }
    }
}

// ---------------------------------------------------------------------
//  FORGE
// ---------------------------------------------------------------------

@Composable
fun ForgePanel(vm: GameVM) {
    @Suppress("UNUSED_VARIABLE") val u = vm.ui
    val h = vm.game.hero ?: return
    val acc = vm.game.acc
    val list = RECIPES.filter { r -> itemDef(r.out)?.cls.let { it == null || it == h.cls } }
    PanelList {
        header("FORGE · turn ore and monster parts into gear")
        items(list, key = { it.out }) { r ->
            val d = itemDef(r.out) ?: return@items
            val can = vm.game.canCraft(r)
            Card(border = if (can) Color(d.color).copy(alpha = 0.6f) else Pal.Line) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ItemIcon(d.color, letter(d))
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            T((if (r.qty > 1) "${r.qty}x " else "") + d.name, Color(d.color), 12.sp, bold = true)
                            val info = itemInfo(d)
                            if (info.isNotEmpty()) T(info, Pal.Dim, 10.sp)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            PixelButton("FORGE", Pal.Gold, enabled = can, small = true) { vm.act { craft(r) } }
                            if (d.type != ItemType.GEAR) {
                                Spacer(Modifier.height(3.dp))
                                PixelButton("x5", Pal.Gold, enabled = can, small = true) { vm.act { craft(r, 5) } }
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for ((id, n) in r.cost) {
                            val have = acc.count(id)
                            T("${itemDef(id)?.name ?: id} $have/$n", if (have >= n) Pal.Green else Pal.Red, 10.sp)
                        }
                    }
                    T("⬡ ${r.credits}", if (acc.credits >= r.credits) Pal.Gold else Pal.Red, 10.sp)
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

// ---------------------------------------------------------------------
//  TRADER
// ---------------------------------------------------------------------

@Composable
fun ShopPanel(vm: GameVM) {
    @Suppress("UNUSED_VARIABLE") val u = vm.ui
    val h = vm.game.hero ?: return
    val acc = vm.game.acc
    val buyList = SHOP.filter { (id, _) -> itemDef(id)?.cls.let { it == null || it == h.cls } }
    val sellList = acc.cargo.entries.mapNotNull { (id, n) -> itemDef(id)?.let { it to n } }
    PanelList {
        header("BUY", Pal.Gold)
        items(buyList, key = { "b_" + it.first }) { (id, price) ->
            val d = itemDef(id) ?: return@items
            Card {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ItemIcon(d.color, letter(d))
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        T(d.name, Color(d.color), 12.sp, bold = true)
                        T(itemInfo(d), Pal.Dim, 10.sp)
                    }
                    PixelButton("BUY", Pal.Gold, enabled = acc.credits >= price, small = true, sub = "⬡ $price") {
                        vm.act { buy(id, price) }
                    }
                    if (d.type == ItemType.CONSUMABLE) {
                        Spacer(Modifier.width(4.dp))
                        PixelButton("x10", Pal.Gold, enabled = acc.credits >= price * 10, small = true, sub = "⬡ ${price * 10}") {
                            vm.act { buy(id, price, 10) }
                        }
                    }
                }
            }
        }
        header("SELL · cargo", Pal.Cyan)
        if (sellList.isEmpty()) item { T("Nothing to sell.", Pal.Dim, 12.sp) }
        items(sellList, key = { "s_" + it.first.id }) { (d, n) ->
            Card {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ItemIcon(d.color, letter(d))
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        T("${d.name}  x$n", Color(d.color), 12.sp, bold = true)
                        T("⬡ ${d.value} each", Pal.Dim, 10.sp)
                    }
                    PixelButton("SELL 1", Pal.Cyan, small = true) { vm.act { sell(d.id, 1) } }
                    Spacer(Modifier.width(4.dp))
                    PixelButton("ALL", Pal.Cyan, small = true, sub = "⬡ ${fmt(d.value.toDouble() * n)}") { vm.act { sell(d.id, n) } }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

// ---------------------------------------------------------------------
//  STAR MAP
// ---------------------------------------------------------------------

@Composable
fun MapPanel(vm: GameVM) {
    @Suppress("UNUSED_VARIABLE") val u = vm.ui
    val game = vm.game
    val acc = game.acc
    PanelList {
        header("KEPLER-9 · tap a portal at a map's edge or travel from here")
        items(MAPS.indices.toList(), key = { it }) { i ->
            val m = MAPS[i]
            val here = game.world.mapIdx == i
            val unlocked = acc.mapUnlocked(i)
            Card(border = if (here) Pal.Cyan else if (unlocked) Pal.Line else Pal.Red.copy(alpha = 0.4f)) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            T(m.name + if (here) "  (here)" else "", if (unlocked) Color(m.planet) else Pal.Dim, 13.sp, bold = true)
                            T(m.blurb, Pal.Dim, 10.sp)
                        }
                        if (i == BOSS_MAP) {
                            val sigils = acc.count("hive_sigil")
                            PixelButton(
                                "ENTER", Pal.Pink, enabled = !here && game.canTravel(i), small = true,
                                sub = "sigils: $sigils",
                            ) { vm.act { travel(i) } }
                        } else {
                            PixelButton("TRAVEL", Pal.Cyan, enabled = !here && unlocked, small = true) { vm.act { travel(i) } }
                        }
                    }
                    if (!unlocked) {
                        T("Unlock: ${acc.mapKills[i - 1]}/${m.unlockKills} kills in ${MAPS[i - 1].name}", Pal.Red, 10.sp)
                    }
                    val mobs = (m.mobs + if (m.boss) listOf("hive_queen") else emptyList())
                        .mapNotNull { MONSTERS[it] }.joinToString(", ") { "${it.name} (Lv ${it.lvl})" }
                    if (mobs.isNotEmpty()) T("Foes: $mobs", Pal.Text, 10.sp)
                    val nodes = m.nodes.mapNotNull { NODES[it.node] }.joinToString(", ") { "${it.name} (${it.skill.title} ${it.lvl})" }
                    if (nodes.isNotEmpty()) T("Nodes: $nodes", Pal.Green, 10.sp)
                    if (!m.town && !m.boss) T("Kills here: ${acc.mapKills[i]}", Pal.Dim, 10.sp)
                    if (m.boss && acc.queenKills > 0) T("Queen defeated ${acc.queenKills}x", Pal.Gold, 10.sp)
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

// ---------------------------------------------------------------------
//  CREW
// ---------------------------------------------------------------------

@Composable
fun CrewPanel(vm: GameVM) {
    @Suppress("UNUSED_VARIABLE") val u = vm.ui
    val game = vm.game
    val acc = game.acc
    val now = System.currentTimeMillis()
    PanelList {
        header("CREW · ${acc.heroes.size}/$MAX_HEROES starfarers. Others keep working while you play.")
        items(acc.heroes.indices.toList(), key = { it }) { i ->
            val h = acc.heroes[i]
            val active = i == acc.active
            val col = Color(h.cls.color)
            Card(border = if (active) col else Pal.Line) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            T("${h.name}  ·  Lv ${h.lvl} ${h.cls.title}", col, 13.sp, bold = true)
                            if (active) {
                                val (a, n) = game.world.currentActivity()
                                val what = if (a == Activity.GATHER) {
                                    game.world.map.nodes.getOrNull(n)?.let { NODES[it.node]?.name } ?: "Gathering"
                                } else a.label
                                T("Playing now · $what in ${game.world.map.name}", Pal.Green, 10.sp)
                            } else {
                                val what = if (h.activity == Activity.GATHER) {
                                    MAPS[h.map].nodes.getOrNull(h.nodeIdx)?.let { NODES[it.node]?.name } ?: "Gathering"
                                } else h.activity.label
                                T("AFK · $what in ${MAPS[h.map].name}", Pal.Text, 10.sp)
                                T("${game.afkRatePerHour(h)} · away ${duration((now - h.afkSince) / 1000.0)}", Pal.Dim, 10.sp)
                            }
                        }
                        if (!active) {
                            PixelButton("PLAY", col, small = true) { vm.act { switchHero(i) } }
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    T(
                        "Mining ${h.skillLvl[Skill.MINING]} · Harvesting ${h.skillLvl[Skill.HARVEST]}" +
                            (if (h.statPts > 0) " · ${h.statPts} stat pts" else "") +
                            (if (h.talentPts > 0) " · ${h.talentPts} talent pts" else ""),
                        Pal.Dim, 10.sp,
                    )
                }
            }
        }
        if (acc.heroes.size < MAX_HEROES) {
            item {
                Spacer(Modifier.height(6.dp))
                PixelButton("+ RECRUIT A STARFARER", Pal.Green, modifier = Modifier.fillMaxWidth()) { vm.creating = true }
            }
        }
        item {
            Spacer(Modifier.height(8.dp))
            T(
                "How AFK works: when you switch away, a starfarer keeps doing what they were doing (fighting on their map, or gathering at a node) at their AFK gain rate, for up to 24h. Raise the rate with AFK talents and trinkets.",
                Pal.Dim, 10.sp,
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}
