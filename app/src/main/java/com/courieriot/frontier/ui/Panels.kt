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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.courieriot.frontier.GameVM
import com.courieriot.frontier.game.AFFINITY_POWER
import com.courieriot.frontier.game.AFFINITY_XP
import com.courieriot.frontier.game.Activity
import com.courieriot.frontier.game.BONUS_NAMES
import com.courieriot.frontier.game.ItemDef
import com.courieriot.frontier.game.ItemType
import com.courieriot.frontier.game.MAPS
import com.courieriot.frontier.game.MAX_HEROES
import com.courieriot.frontier.game.NODES
import com.courieriot.frontier.game.RECIPES
import com.courieriot.frontier.game.Recipe
import com.courieriot.frontier.game.SHOP
import com.courieriot.frontier.game.SLOT_UNLOCK
import com.courieriot.frontier.game.STAT_DESC
import com.courieriot.frontier.game.STAT_NAMES
import com.courieriot.frontier.game.Skill
import com.courieriot.frontier.game.Slot
import com.courieriot.frontier.game.TALENTS
import com.courieriot.frontier.game.SUB_TALENTS
import com.courieriot.frontier.game.ADVANCE_LVL
import com.courieriot.frontier.game.canAdvance
import com.courieriot.frontier.game.TalentDef
import com.courieriot.frontier.game.fmt
import com.courieriot.frontier.game.skillXpToLevel
import com.courieriot.frontier.game.xpToLevel
import com.courieriot.frontier.game.deposit
import com.courieriot.frontier.game.depositAll
import com.courieriot.frontier.game.have
import com.courieriot.frontier.game.inTown
import com.courieriot.frontier.game.invCap
import com.courieriot.frontier.game.toggleAutoSell
import com.courieriot.frontier.game.withdraw
import com.courieriot.frontier.game.crewBonuses
import com.courieriot.frontier.game.GearReg
import com.courieriot.frontier.game.gearName
import com.courieriot.frontier.game.gearPlus
import com.courieriot.frontier.game.gearValue
import com.courieriot.frontier.game.enhanceCost
import com.courieriot.frontier.game.enhance
import com.courieriot.frontier.game.PLUS_STEP
import com.courieriot.frontier.game.MAX_PLUS
import androidx.compose.foundation.lazy.grid.items as gridItems
import com.courieriot.frontier.game.item as itemDef

// =====================================================================
//  shared bits
// =====================================================================

/** Read inside any row so it redraws when game data changes (fixes stale rows). */
@Composable
fun live(vm: GameVM): Int = vm.ui

private fun pct(v: Double): String =
    if (v * 100 >= 10 || v == 0.0) "${(v * 100).toInt()}%" else String.format("%.1f%%", v * 100)

fun statLine(d: ItemDef): String {
    val parts = ArrayList<String>()
    if (d.atk > 0) parts.add("ATK ${d.atk}")
    if (d.def > 0) parts.add("DEF ${d.def}")
    if (d.hp > 0) parts.add("HP ${d.hp}")
    if (d.power > 0) parts.add("PWR ${d.power}")
    d.bonus.forEach { (k, v) -> parts.add("${BONUS_NAMES[k] ?: k} +${pct(v)}") }
    if (d.heal > 0) parts.add("Heals ${pct(d.heal)}")
    return parts.joinToString(" · ")
}

/** Pixel-art item icon. Unknown items show a grey "?". */
@Composable
fun ItemGlyph(
    d: ItemDef?,
    known: Boolean = true,
    size: Dp = 46.dp,
    count: Int? = null,
    selected: Boolean = false,
    dim: Boolean = false,
    plus: Int = 0,
    rolled: Int = 0,
    onClick: (() -> Unit)? = null,
) {
    val c = if (d != null && known) Color(d.color) else Pal.Dim
    val m = Modifier
        .size(size)
        .clip(RoundedCornerShape(6.dp))
        .background(if (selected) c.copy(alpha = 0.3f) else Pal.Panel2)
        .border(if (selected) 2.dp else 1.dp, if (selected) c else c.copy(alpha = if (dim) 0.25f else 0.55f), RoundedCornerShape(6.dp))
    Box(if (onClick != null) m.clickable(onClick = onClick) else m, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(size * 0.12f)) {
            val s = if (d == null || !known) Sprites.iUnknown else Sprites.iconFor(d)
            val p = minOf(this.size.width, this.size.height) / 14f
            val alpha = if (dim) 0.35f else 1f
            val custom = d?.let { com.courieriot.frontier.platform.SpriteSheets.get("item_${it.id}") }
            val img = if (custom != null && known) custom else SpriteCache.get("icon|${d?.id}|$known", s) { ch ->
                when (ch) {
                    'C' -> c
                    'c' -> c.shade(0.62f)
                    'w' -> c.lighten(0.55f)
                    'k' -> if (d == null || !known) Pal.Dim else Color(0xFF6A5A4A)
                    'O' -> Color(0xFF0C0A14)
                    else -> null
                }
            }
            val pp = minOf(this.size.width / img.width, this.size.height / img.height).coerceAtMost(p * 1.2f)
            drawPixels(img, this.size.width / 2f, this.size.height / 2f + img.height * pp / 2f, pp, false, 1f, alpha)
        }
        if (plus > 0) {
            T(
                "+$plus", Pal.Gold, 9.sp, bold = true,
                modifier = Modifier.align(Alignment.TopStart).padding(2.dp).clip(RoundedCornerShape(3.dp)).background(Color(0xCC070A18)).padding(horizontal = 2.dp),
            )
        }
        if (rolled > 0) {
            T(
                "★".repeat(rolled), Pal.Cyan, 7.sp, bold = true,
                modifier = Modifier.align(Alignment.BottomStart).padding(2.dp),
            )
        }
        if (count != null && count > 1) {
            T(
                if (count >= 1000) fmt(count.toDouble()) else "$count",
                Pal.Text, 9.sp, bold = true,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(2.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color(0xCC070A18))
                    .padding(horizontal = 3.dp),
            )
        }
    }
}

@Composable
fun SubTabs(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        options.forEachIndexed { i, o ->
            val sel = i == selected
            Box(
                Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (sel) Pal.Violet.copy(alpha = 0.22f) else Pal.Panel)
                    .border(1.dp, if (sel) Pal.Violet else Pal.Line, RoundedCornerShape(12.dp))
                    .clickable { onSelect(i) }
                    .padding(horizontal = 12.dp, vertical = 5.dp),
            ) { T(o, if (sel) Pal.Violet else Pal.Dim, 11.sp, bold = true) }
        }
    }
}

private fun LazyListScope.header(text: String, color: Color = Pal.Dim) {
    item { T(text, color, 11.sp, bold = true, modifier = Modifier.padding(top = 8.dp, bottom = 3.dp)) }
}

@Composable
private fun PanelList(content: LazyListScope.() -> Unit) {
    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp),
        content = content,
    )
}

@Composable
private fun Compare(label: String, now: Double, new: Double) {
    if (now == 0.0 && new == 0.0) return
    val diff = new - now
    val col = when {
        diff > 0 -> Pal.Green
        diff < 0 -> Pal.Red
        else -> Pal.Dim
    }
    val arrow = when {
        diff > 0 -> "▲ +${fmt(diff)}"
        diff < 0 -> "▼ ${fmt(diff)}"
        else -> "="
    }
    Row(Modifier.fillMaxWidth()) {
        T(label, Pal.Dim, 11.sp, modifier = Modifier.width(110.dp))
        T(fmt(new), Pal.Text, 11.sp, bold = true, modifier = Modifier.width(56.dp))
        T(arrow, col, 11.sp, bold = true)
    }
}

enum class Where { EQUIPPED, INV, CHEST }

/** One grid cell: an item id (may be a gear instance), its definition and how many. */
data class Stack(val id: String, val d: ItemDef, val n: Int)

/** Details card for one item, with stat comparison against what's equipped. */
@Composable
private fun ItemCard(vm: GameVM, id: String, where: Where, onClose: () -> Unit) {
    live(vm)
    val game = vm.game
    val h = game.hero ?: return
    val acc = game.acc
    val d = itemDef(id) ?: return
    val n = when (where) {
        Where.INV -> h.inv[id] ?: 0
        Where.CHEST -> acc.count(id)
        Where.EQUIPPED -> 0
    }
    val town = game.inTown()
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
            .background(Pal.Panel)
            .border(1.dp, Color(d.color), RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .padding(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ItemGlyph(d, size = 44.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                T(gearName(id), Color(d.color), 14.sp, bold = true)
                val kind = when {
                    d.slot != null -> d.slot.label + (d.cls?.let { " · ${it.title}" } ?: "") + " · Lv ${d.lvl}"
                    d.type == ItemType.CONSUMABLE -> "Supply"
                    d.type == ItemType.KEY -> "Key item"
                    else -> "Material"
                }
                val whereTxt = when (where) {
                    Where.EQUIPPED -> "equipped"
                    Where.INV -> "$n in inventory"
                    Where.CHEST -> "$n in chest"
                }
                T("$kind  ·  $whereTxt", Pal.Dim, 11.sp)
            }
            PixelButton("✕", Pal.Dim, small = true) { onClose() }
        }
        if (d.desc.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            T(d.desc, Pal.Text, 11.sp)
        }
        val slot = d.slot
        if (slot != null) {
            Spacer(Modifier.height(6.dp))
            val curId = if (where == Where.EQUIPPED) null else h.equip[slot]
            val cur = curId?.let { itemDef(it) }
            if (where != Where.EQUIPPED) T(if (cur != null) "vs equipped ${gearName(curId)}" else "nothing equipped in this slot", Pal.Dim, 10.sp)
            val mNew = 1.0 + PLUS_STEP * gearPlus(id)
            val mCur = 1.0 + PLUS_STEP * (curId?.let { gearPlus(it) } ?: 0)
            Compare("Attack", (cur?.atk ?: 0) * mCur, d.atk * mNew)
            Compare("Defense", (cur?.def ?: 0) * mCur, d.def * mNew)
            Compare("Max HP", (cur?.hp ?: 0) * mCur, d.hp * mNew)
            Compare("Tool power", (cur?.power ?: 0) * mCur, d.power * mNew)
            fun allBonus(gid: String?, def: ItemDef?): Map<String, Double> {
                val m = HashMap<String, Double>()
                def?.bonus?.forEach { (k, v) -> m[k] = (m[k] ?: 0.0) + v }
                gid?.let { GearReg.get(it) }?.bonus?.forEach { (k, v) -> m[k] = (m[k] ?: 0.0) + v }
                return m
            }
            val bNew = allBonus(id, d)
            val bCur = allBonus(curId, cur)
            for (k in (bNew.keys + bCur.keys)) {
                Compare("${BONUS_NAMES[k] ?: k} %", (bCur[k] ?: 0.0) * 100, (bNew[k] ?: 0.0) * 100)
            }
            GearReg.get(id)?.bonus?.takeIf { it.isNotEmpty() }?.let { rolls ->
                T("★ Rolled: " + rolls.entries.joinToString(", ") { (k, v) -> "${BONUS_NAMES[k] ?: k} +${pct(v)}" }, Pal.Cyan, 10.sp)
            }
        } else {
            val s = statLine(d)
            if (s.isNotEmpty()) T(s, Pal.Text, 11.sp)
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (where == Where.EQUIPPED && slot != null) {
                PixelButton("UNEQUIP", Pal.Cyan, small = true) { vm.act { unequip(slot) }; onClose() }
            } else if (slot != null) {
                val why = when {
                    d.cls != null && d.cls != h.cls -> "${d.cls.title} only"
                    h.lvl < d.lvl -> "Needs Lv ${d.lvl}"
                    else -> null
                }
                PixelButton(why ?: "EQUIP", Pal.Cyan, enabled = why == null && n > 0, small = true) { vm.act { equip(id) }; onClose() }
            }
            if (slot != null && where != Where.CHEST && gearPlus(id) < MAX_PLUS) {
                PixelButton("UPGRADE", Pal.Gold, small = true, sub = "+${gearPlus(id) + 1}") {
                    vm.forgeTab = 6
                    vm.upgradeSel = id
                    vm.panel = com.courieriot.frontier.Tab.FORGE
                }
            }
            if (where == Where.INV && n > 0) {
                PixelButton("DEPOSIT", Pal.Violet, enabled = town, small = true, sub = if (town) "all $n" else "in town") { vm.act { deposit(id, n) }; onClose() }
            }
            if (where == Where.CHEST && n > 0) {
                PixelButton("WITHDRAW", Pal.Violet, enabled = town, small = true, sub = if (town) "all $n" else "in town") { vm.act { withdraw(id, n) } }
            }
            if (where != Where.EQUIPPED && n > 0) {
                val chest = where == Where.CHEST
                PixelButton("SELL 1", Pal.Gold, small = true, sub = "⬡ ${fmt(gearValue(id))}") { vm.act { sell(id, 1, chest) } }
                if (n > 1) PixelButton("SELL ALL", Pal.Gold, small = true, sub = "⬡ ${fmt(gearValue(id) * n)}") { vm.act { sell(id, n, chest) }; onClose() }
            }
            if (where != Where.EQUIPPED && d.type != ItemType.KEY) {
                val on = id in acc.autoSell
                PixelButton(if (on) "AUTO-SELL ✓" else "AUTO-SELL", if (on) Pal.Gold else Pal.Dim, small = true, sub = "on pickup") { vm.act { toggleAutoSell(id) } }
            }
        }
    }
}

// =====================================================================
//  GEAR (inventory + storage chest)
// =====================================================================

private val GEAR_FILTERS = listOf("ALL", "GEAR", "MATERIALS", "SUPPLIES")

@Composable
fun GearPanel(vm: GameVM) {
    live(vm)
    val game = vm.game
    val h = game.hero ?: return
    val acc = game.acc
    var chestTab by remember { mutableStateOf(vm.gearChest) }
    var filter by remember { mutableStateOf(0) }
    var sel by remember { mutableStateOf<String?>(null) }
    var selWhere by remember { mutableStateOf(Where.INV) }
    val source = if (chestTab) acc.cargo else h.inv
    val items = source.entries.mapNotNull { (id, n) -> itemDef(id)?.let { Stack(id, it, n) } }
        .filter { (_, d, _) ->
            when (filter) {
                1 -> d.type == ItemType.GEAR
                2 -> d.type == ItemType.MATERIAL
                3 -> d.type == ItemType.CONSUMABLE || d.type == ItemType.KEY
                else -> true
            }
        }
        .sortedWith(compareBy<Stack>({ it.d.type.ordinal }, { it.d.slot?.ordinal ?: 0 }, { -it.d.lvl }, { it.d.name }, { -gearPlus(it.id) }))
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                for (s in Slot.values()) {
                    val id = h.equip[s]
                    val d = id?.let { itemDef(it) }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        ItemGlyph(d, known = d != null, size = 40.dp, selected = sel == id && selWhere == Where.EQUIPPED && id != null, dim = d == null) {
                            if (id != null) { sel = id; selWhere = Where.EQUIPPED }
                        }
                        T(s.label.uppercase(), Pal.Dim, 8.sp)
                    }
                }
            }
            SubTabs(listOf("INVENTORY ${h.inv.size}/${game.invCap()}", "STORAGE CHEST ${acc.cargo.size}"), if (chestTab) 1 else 0) {
                chestTab = it == 1; sel = null
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { SubTabs(GEAR_FILTERS, filter) { filter = it } }
                if (!chestTab) {
                    PixelButton("STORE MATS", Pal.Violet, enabled = game.inTown(), small = true, sub = if (game.inTown()) "to chest" else "in town") {
                        vm.act { depositAll(materialsOnly = true) }
                    }
                }
            }
            if (items.isEmpty()) {
                T(
                    if (chestTab) "Your storage chest is empty. Deposit items in the Landing Zone." else "Nothing here yet. Defeat monsters and gather to fill your inventory.",
                    Pal.Dim, 12.sp, modifier = Modifier.padding(12.dp),
                )
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(52.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                gridItems(items, key = { it.id }) { (id, d, n) ->
                    live(vm)
                    val canUse = d.type == ItemType.GEAR && h.canEquip(d)
                    val where = if (chestTab) Where.CHEST else Where.INV
                    Box {
                        ItemGlyph(d, size = 52.dp, count = n, selected = sel == id && selWhere == where, plus = gearPlus(id), rolled = (GearReg.get(id)?.bonus?.size ?: 0)) {
                            sel = id; selWhere = where
                        }
                        if (canUse) {
                            Box(
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(3.dp)
                                    .size(7.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Pal.Green),
                            )
                        }
                        if (id in acc.autoSell) {
                            T("$", Pal.Gold, 9.sp, bold = true, modifier = Modifier.align(Alignment.TopStart).padding(3.dp))
                        }
                    }
                }
            }
        }
        val s = sel
        val stillThere = s != null && when (selWhere) {
            Where.EQUIPPED -> h.equip.values.contains(s)
            Where.INV -> (h.inv[s] ?: 0) > 0
            Where.CHEST -> acc.count(s) > 0
        }
        if (s != null && stillThere) {
            Box(Modifier.align(Alignment.BottomCenter)) {
                ItemCard(vm, s, selWhere) { sel = null }
            }
        }
    }
}

// =====================================================================
//  STATS & SKILLS
// =====================================================================

@Composable
fun StatsPanel(vm: GameVM) {
    live(vm)
    var tab by remember { mutableStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        SubTabs(listOf("STATS", "COMBAT", "SKILLS"), tab) { tab = it }
        Box(Modifier.weight(1f)) {
            when (tab) {
                0 -> StatPoints(vm)
                1 -> CombatSheet(vm)
                else -> SkillsSheet(vm)
            }
        }
    }
}

@Composable
private fun StatPoints(vm: GameVM) {
    PanelList {
        item {
            live(vm)
            val h = vm.game.hero ?: return@item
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
            live(vm)
            val h = vm.game.hero ?: return@item
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                T("POINTS TO SPEND: ${h.statPts}", if (h.statPts > 0) Pal.Gold else Pal.Dim, 12.sp, bold = true)
                Spacer(Modifier.weight(1f))
                PixelButton("AUTO", Pal.Gold, enabled = h.statPts > 0, small = true) { vm.act { autoStats() } }
            }
        }
        items(listOf(0, 1, 2, 3), key = { it }) { i ->
            live(vm)
            val h = vm.game.hero ?: return@items
            val main = i == h.cls.mainStat
            Card(border = if (main) Color(h.cls.color).copy(alpha = 0.6f) else Pal.Line) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    T(STAT_NAMES[i], if (main) Color(h.cls.color) else Pal.Text, 14.sp, bold = true, modifier = Modifier.width(44.dp))
                    T("${h.stats[i]}", Pal.Text, 16.sp, bold = true, modifier = Modifier.width(44.dp))
                    T(STAT_DESC[i], Pal.Dim, 10.sp, modifier = Modifier.weight(1f))
                    PixelButton("+1", Pal.Cyan, enabled = h.statPts > 0, small = true) { vm.act { addStat(i, 1) } }
                    Spacer(Modifier.width(4.dp))
                    PixelButton("+10", Pal.Cyan, enabled = h.statPts > 0, small = true) { vm.act { addStat(i, 10) } }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun CombatSheet(vm: GameVM) {
    PanelList {
        item {
            live(vm)
            val d = vm.game.world.derived ?: return@item
            val rows = buildList {
                add("Damage" to fmt(d.dmg))
                add("Attack time" to String.format("%.2fs", d.atkInterval))
                add("Max HP" to fmt(d.maxHp))
                add("Defense" to fmt(d.def))
                add("Crit chance" to pct(d.crit))
                add("Crit damage" to "x" + String.format("%.2f", d.critDmg))
                if (d.aoe > 0f) add("Blast radius" to d.aoe.toInt().toString())
                if (d.cleave > 0) add("Cleave" to pct(d.cleave))
                add("Move speed" to d.move.toInt().toString())
                add("Drop rate" to "x" + String.format("%.2f", d.drop))
                add("XP rate" to "x" + String.format("%.2f", d.xpMult))
                add("AFK gains" to pct(d.afk))
            }
            Column {
                for (pair in rows.chunked(2)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for ((k, v) in pair) {
                            Box(
                                Modifier
                                    .weight(1f)
                                    .padding(vertical = 3.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Pal.Panel)
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                            ) {
                                Column {
                                    T(k.uppercase(), Pal.Dim, 9.sp, bold = true)
                                    T(v, if (k == "AFK gains") Pal.Gold else Pal.Text, 15.sp, bold = true)
                                }
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun SkillsSheet(vm: GameVM) {
    PanelList {
        items(Skill.values().toList(), key = { it.name }) { s ->
            live(vm)
            val h = vm.game.hero ?: return@items
            val d = vm.game.world.derived ?: return@items
            val acc = vm.game.acc
            val lv = h.skillLvl[s] ?: 1
            val x = h.skillXp[s] ?: 0.0
            val col = when (s) {
                Skill.MINING -> Pal.Gold
                Skill.HARVEST -> Pal.Green
                Skill.SMITHING -> Pal.Cyan
            }
            val aff = h.affinity(s)
            Card(border = if (aff) col else Pal.Line) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        T("${s.title}  Lv $lv", col, 14.sp, bold = true)
                        if (aff) {
                            Spacer(Modifier.width(8.dp))
                            T("★ CLASS SKILL", col, 10.sp, bold = true)
                        }
                        Spacer(Modifier.weight(1f))
                        val power = h.power(s, d)
                        T(if (s == Skill.SMITHING) "Bonus ${pct(power)}" else "Power ${String.format("%.1f", power)}", Pal.Dim, 11.sp)
                    }
                    Spacer(Modifier.height(4.dp))
                    Bar((x / skillXpToLevel(lv)).toFloat(), col, Modifier.fillMaxWidth(), 6.dp)
                    Spacer(Modifier.height(4.dp))
                    if (aff) T("+${((AFFINITY_XP - 1) * 100).toInt()}% XP and +${((AFFINITY_POWER - 1) * 100).toInt()}% power from your class", col, 10.sp)
                    if (s == Skill.SMITHING) {
                        T("Earn XP by forging at the Forge. Each level adds 1% chance of a bonus copy.", Pal.Dim, 10.sp)
                    } else {
                        val nodes = NODES.values.filter { it.skill == s }.joinToString("  ") { n ->
                            val known = acc.seen(n.item)
                            (if (lv >= n.lvl) "✓ " else "Lv ${n.lvl} ") + if (known) n.name else "???"
                        }
                        T(nodes, Pal.Dim, 10.sp)
                    }
                }
            }
        }
        item {
            T("Class skills: Vanguard → Mining · Void Mage → Harvesting · Gunslinger → Smithing", Pal.Dim, 10.sp, modifier = Modifier.padding(vertical = 8.dp))
        }
    }
}

// =====================================================================
//  TALENTS
// =====================================================================

@Composable
fun TalentsPanel(vm: GameVM) {
    live(vm)
    val h = vm.game.hero ?: return
    var tab by remember { mutableStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            T("POINTS: ${h.talentPts}", if (h.talentPts > 0) Pal.Gold else Pal.Dim, 13.sp, bold = true)
            Spacer(Modifier.weight(1f))
            PixelButton("RESET", Pal.Red, enabled = h.talents.isNotEmpty(), small = true, sub = "⬡ ${fmt(vm.game.talentResetCost(h))}") {
                vm.act { resetTalents() }
            }
        }
        val sub = h.sub
        val tabs = listOf(h.cls.title.uppercase(), "UNIVERSAL") + (if (sub != null) listOf(sub.title.uppercase()) else emptyList())
        SubTabs(tabs, tab.coerceAtMost(tabs.size - 1)) { tab = it }
        if (vm.game.canAdvance()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 10.dp).clip(RoundedCornerShape(6.dp)).background(Pal.Gold.copy(alpha = 0.15f)).padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                T("Lv $ADVANCE_LVL reached: choose your subclass!", Pal.Gold, 12.sp, bold = true, modifier = Modifier.weight(1f))
                PixelButton("ADVANCE", Pal.Gold, small = true) { vm.advancing = true }
            }
        }
        val list = when {
            tab == 2 && sub != null -> SUB_TALENTS.filter { it.sub == sub }
            tab == 1 -> TALENTS.filter { it.cls == null }
            else -> TALENTS.filter { it.cls == h.cls }
        }
        PanelList {
            items(list, key = { it.id }) { t -> TalentRow(vm, t) }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun TalentRow(vm: GameVM, t: TalentDef) {
    live(vm)
    val h = vm.game.hero ?: return
    val lv = h.talent(t.id)
    val maxed = lv >= t.max
    val per = if (t.pct) pct(t.per) else String.format("%.1f", t.per)
    val now = if (t.pct) pct(t.per * lv) else String.format("%.1f", t.per * lv)
    val col = t.sub?.let { Color(it.color) } ?: if (t.cls != null) Color(h.cls.color) else Pal.Violet
    Card(border = if (lv > 0) col.copy(alpha = 0.55f) else Pal.Line) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    T(t.name, Pal.Text, 13.sp, bold = true)
                    T("${t.desc}: +$now  (+$per per level)", Pal.Dim, 10.sp)
                }
                val ok = h.talentPts > 0 && !maxed
                PixelButton("+1", col, enabled = ok, small = true) { vm.act { addTalent(t.id, 1) } }
                Spacer(Modifier.width(4.dp))
                PixelButton("+5", col, enabled = ok, small = true) { vm.act { addTalent(t.id, 5) } }
                Spacer(Modifier.width(4.dp))
                PixelButton("MAX", col, enabled = ok, small = true) { vm.act { addTalent(t.id, t.max) } }
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Bar(lv.toFloat() / t.max, if (maxed) Pal.Gold else col, Modifier.weight(1f), 5.dp)
                T("  $lv/${t.max}", if (maxed) Pal.Gold else Pal.Dim, 10.sp, bold = true)
            }
        }
    }
}

// =====================================================================
//  FORGE
// =====================================================================

private val FORGE_TABS = listOf("SUPPLIES", "WEAPONS", "ARMOR", "TOOLS", "TRINKETS", "REFINERY", "UPGRADE")

private fun forgeTab(r: Recipe): Int {
    val d = itemDef(r.out) ?: return 0
    return when (d.slot) {
        Slot.WEAPON -> 1
        Slot.HELMET, Slot.ARMOR -> 2
        Slot.PICK, Slot.SICKLE -> 3
        Slot.TRINKET -> 4
        null -> 0
    }
}

@Composable
fun ForgePanel(vm: GameVM) {
    live(vm)
    val h = vm.game.hero ?: return
    val tab = vm.forgeTab
    val mine = RECIPES.filter { r -> itemDef(r.out)?.cls.let { it == null || it == h.cls } && forgeTab(r) == tab }
    val known = mine.filter { vm.game.recipeKnown(it) }
    val hidden = mine.size - known.size
    Column(Modifier.fillMaxSize()) {
        SubTabs(FORGE_TABS, tab) { vm.forgeTab = it }
        if (tab == 6) UpgradeList(vm) else if (tab == 5) RefineryList(vm) else PanelList {
            item {
                val chance = h.power(Skill.SMITHING)
                T(
                    "Smithing Lv ${h.skillLvl[Skill.SMITHING]} · ${pct(chance)} bonus-copy chance" +
                        if (h.affinity(Skill.SMITHING)) " ★" else "",
                    Pal.Cyan, 11.sp, bold = true, modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            if (known.isEmpty()) item { T("No recipes discovered here yet. Collect materials to reveal them.", Pal.Dim, 12.sp) }
            items(known, key = { it.out }) { r -> RecipeCard(vm, r) }
            if (hidden > 0) item {
                T("$hidden more recipe${if (hidden > 1) "s" else ""} still undiscovered…", Pal.Dim, 11.sp, modifier = Modifier.padding(vertical = 8.dp))
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun RecipeCard(vm: GameVM, r: Recipe) {
    live(vm)
    val acc = vm.game.acc
    val d = itemDef(r.out) ?: return
    val can = vm.game.canCraft(r)
    Card(border = if (can) Color(d.color).copy(alpha = 0.7f) else Pal.Line) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ItemGlyph(d, size = 40.dp, count = r.qty)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    T(d.name, Color(d.color), 13.sp, bold = true)
                    val info = (if (d.slot != null) "Lv ${d.lvl} · " else "") + statLine(d)
                    if (info.isNotBlank()) T(info, Pal.Dim, 10.sp, maxLines = 2)
                }
                PixelButton("FORGE", Pal.Gold, enabled = can, small = true) { vm.act { craft(r) } }
                if (d.type != ItemType.GEAR) {
                    Spacer(Modifier.width(4.dp))
                    PixelButton("x5", Pal.Gold, enabled = can, small = true) { vm.act { craft(r, 5) } }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for ((id, n) in r.cost) {
                    val seen = acc.seen(id)
                    val have = vm.game.have(id)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ItemGlyph(itemDef(id), known = seen, size = 26.dp, dim = !seen)
                        Spacer(Modifier.width(3.dp))
                        Column {
                            T(if (seen) itemDef(id)?.name ?: id else "???", if (seen) Pal.Text else Pal.Dim, 9.sp)
                            T("$have/$n", if (have >= n) Pal.Green else if (seen) Pal.Red else Pal.Dim, 10.sp, bold = true)
                        }
                    }
                }
                T("⬡ ${r.credits}", if (acc.credits >= r.credits) Pal.Gold else Pal.Red, 11.sp, bold = true)
            }
        }
    }
}

// =====================================================================
//  TRADER
// =====================================================================

@Composable
fun ShopPanel(vm: GameVM) {
    live(vm)
    val h = vm.game.hero ?: return
    val acc = vm.game.acc
    var tab by remember { mutableStateOf(0) }
    var sel by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize()) {
        SubTabs(listOf("BUY", "SELL", "UPGRADES"), tab) { tab = it; sel = null }
        if (tab == 2) {
            UpgradesList(vm)
        } else if (tab == 0) {
            val stock = SHOP.filter { e -> itemDef(e.item)?.cls.let { it == null || it == h.cls } }
            val visible = stock.filter { vm.game.shopVisible(it) }
            PanelList {
                items(visible, key = { it.item }) { e ->
                    live(vm)
                    val d = itemDef(e.item) ?: return@items
                    Card {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ItemGlyph(d, size = 40.dp)
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                T(d.name, Color(d.color), 13.sp, bold = true)
                                val info = (if (d.slot != null) "Lv ${d.lvl} · " else "") + statLine(d)
                                T(info, Pal.Dim, 10.sp, maxLines = 2)
                            }
                            PixelButton("BUY", Pal.Gold, enabled = acc.credits >= e.price, small = true, sub = "⬡ ${e.price}") {
                                vm.act { buy(e.item, e.price) }
                            }
                            if (d.type == ItemType.CONSUMABLE) {
                                Spacer(Modifier.width(4.dp))
                                PixelButton("x10", Pal.Gold, enabled = acc.credits >= e.price * 10, small = true, sub = "⬡ ${e.price * 10}") {
                                    vm.act { buy(e.item, e.price, 10) }
                                }
                            }
                        }
                    }
                }
                val locked = stock.size - visible.size
                if (locked > 0) item {
                    T("$locked more item${if (locked > 1) "s" else ""} will be stocked as you discover materials…", Pal.Dim, 11.sp, modifier = Modifier.padding(vertical = 8.dp))
                }
                item { Spacer(Modifier.height(12.dp)) }
            }
        } else {
            val cargo = h.inv.entries.mapNotNull { (id, n) -> itemDef(id)?.let { Stack(id, it, n) } }
                .sortedWith(compareBy<Stack>({ it.d.type.ordinal }, { it.d.name }))
            Box(Modifier.fillMaxSize()) {
                if (cargo.isEmpty()) T("Nothing in your inventory to sell. Items in the storage chest can be sold from the Gear menu.", Pal.Dim, 12.sp, modifier = Modifier.padding(12.dp))
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(54.dp),
                    modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    gridItems(cargo, key = { it.id }) { (id, d, n) ->
                        live(vm)
                        ItemGlyph(d, size = 54.dp, count = n, selected = sel == id, plus = gearPlus(id), rolled = (GearReg.get(id)?.bonus?.size ?: 0)) { sel = id }
                    }
                }
                val s = sel
                if (s != null && (h.inv[s] ?: 0) > 0) {
                    Box(Modifier.align(Alignment.BottomCenter)) { ItemCard(vm, s, Where.INV) { sel = null } }
                }
            }
        }
    }
}

// =====================================================================
//  CREW
// =====================================================================

@Composable
fun CrewPanel(vm: GameVM) {
    live(vm)
    val game = vm.game
    val acc = game.acc
    val now = System.currentTimeMillis()
    PanelList {
        item {
            live(vm)
            val next = SLOT_UNLOCK.firstOrNull { it > acc.accountLevel }
            Card(border = Pal.Gold.copy(alpha = 0.5f)) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        T("ACCOUNT LEVEL ${acc.accountLevel}", Pal.Gold, 14.sp, bold = true)
                        Spacer(Modifier.weight(1f))
                        T("${acc.heroes.size}/${acc.slotsUnlocked} slots", Pal.Dim, 11.sp)
                    }
                    T("The total of all your starfarers' levels. Higher account levels unlock more crew slots.", Pal.Dim, 10.sp)
                    if (next != null) {
                        Spacer(Modifier.height(4.dp))
                        Bar(acc.accountLevel.toFloat() / next, Pal.Gold, Modifier.fillMaxWidth(), 5.dp)
                        T("Next slot at account Lv $next", Pal.Dim, 10.sp)
                    }
                }
            }
        }
        items(acc.heroes.indices.toList(), key = { it }) { i ->
            live(vm)
            val h = acc.heroes.getOrNull(i) ?: return@items
            val active = i == acc.active
            val col = Color(h.cls.color)
            Card(border = if (active) col else Pal.Line) {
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
                        T(
                            "Mining ${h.skillLvl[Skill.MINING]} · Harvest ${h.skillLvl[Skill.HARVEST]} · Smith ${h.skillLvl[Skill.SMITHING]}" +
                                (if (h.statPts > 0) " · ${h.statPts} stat pts" else "") +
                                (if (h.talentPts > 0) " · ${h.talentPts} talent pts" else ""),
                            Pal.Dim, 10.sp,
                        )
                    }
                    if (!active) PixelButton("PLAY", col, small = true) { vm.act { switchHero(i) } }
                }
            }
        }
        items((acc.heroes.size until MAX_HEROES).toList(), key = { "slot$it" }) { i ->
            live(vm)
            val need = SLOT_UNLOCK.getOrElse(i) { 999 }
            val open = acc.accountLevel >= need
            Card(border = if (open) Pal.Green.copy(alpha = 0.6f) else Pal.Line) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    T(
                        if (open) "Slot ${i + 1} · open" else "🔒 Slot ${i + 1} · unlocks at account Lv $need",
                        if (open) Pal.Green else Pal.Dim, 12.sp, bold = true,
                        modifier = Modifier.weight(1f),
                    )
                    if (open && i == acc.heroes.size) PixelButton("+ RECRUIT", Pal.Green, small = true) { vm.creating = true }
                }
            }
        }
        item {
            live(vm)
            Card(border = Pal.Violet.copy(alpha = 0.5f)) {
                Column {
                    T("CREW SYNERGY", Pal.Violet, 12.sp, bold = true)
                    for (line in game.crewBonuses()) T("• $line", Pal.Text, 10.sp)
                    T("Your best specialist in each skill boosts everyone. Upgrade the colony at the Trader.", Pal.Dim, 10.sp)
                }
            }
        }
        item {
            T(
                "AFK: when you switch away, a starfarer keeps doing what they were doing (fighting on their map, or gathering at a node) at their AFK gain rate, for up to 24h.",
                Pal.Dim, 10.sp, modifier = Modifier.padding(vertical = 8.dp),
            )
        }
    }
}

// =====================================================================
//  FORGE · UPGRADE (enhance gear +1..+10)
// =====================================================================

@Composable
fun UpgradeList(vm: GameVM) {
    live(vm)
    val game = vm.game
    val h = game.hero ?: return
    val equipped = h.equip.entries.map { (slot, id) -> Triple(id, slot as Slot?, true) }
    val bag = h.inv.keys.filter { itemDef(it)?.slot != null }.map { Triple(it, null as Slot?, false) }
    val all = equipped + bag
    PanelList {
        item {
            T(
                "Each + adds ${(PLUS_STEP * 100).toInt()}% to the item's base stats (max +$MAX_PLUS). Higher levels can fizzle: you lose the materials, never the item.",
                Pal.Dim, 11.sp, modifier = Modifier.padding(vertical = 6.dp),
            )
        }
        if (all.isEmpty()) item { T("No gear equipped or in your inventory.", Pal.Dim, 12.sp) }
        items(all, key = { it.first + it.third }) { (id0, slot, isEq) ->
            live(vm)
            // a plain item becomes an instance (new id) on its first upgrade
            val id = id0
            val d = itemDef(id) ?: return@items
            val c = enhanceCost(id)
            val sel = vm.upgradeSel == id
            Card(border = if (sel) Pal.Gold else Color(d.color).copy(alpha = 0.4f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ItemGlyph(d, size = 40.dp, plus = gearPlus(id), rolled = GearReg.get(id)?.bonus?.size ?: 0)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        T(gearName(id) + if (isEq) "  · equipped" else "", Color(d.color), 12.sp, bold = true)
                        if (c == null) {
                            T("Fully upgraded!", Pal.Gold, 10.sp)
                        } else {
                            val haveMat = game.have(c.mat)
                            T(
                                "${itemDef(c.mat)?.name} $haveMat/${c.matQty} · ⬡ ${fmt(c.credits)} · ${(c.chance * 100).toInt()}% success",
                                if (haveMat >= c.matQty && game.acc.credits >= c.credits) Pal.Green else Pal.Dim, 10.sp,
                            )
                        }
                    }
                    if (c != null) {
                        PixelButton("UPGRADE", Pal.Gold, enabled = game.have(c.mat) >= c.matQty && game.acc.credits >= c.credits, small = true, sub = "+${gearPlus(id) + 1}") {
                            vm.act { enhance(id, slot) }
                            vm.upgradeSel = vm.game.lastEnhanced
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}
