package com.courieriot.frontier.ui

import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.animation.core.animateFloat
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
import com.courieriot.frontier.game.PASSIVES
import com.courieriot.frontier.game.SUB_PASSIVES
import com.courieriot.frontier.game.ADVANCE_LVL
import com.courieriot.frontier.game.canAdvance
import com.courieriot.frontier.game.PassiveDef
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
import com.courieriot.frontier.game.useItem
import com.courieriot.frontier.game.baseId
import androidx.compose.foundation.lazy.grid.items as gridItems
import com.courieriot.frontier.game.item as itemDef

// =====================================================================
//  FORGE
// =====================================================================

private val FORGE_TABS = listOf("SUPPLIES", "WEAPONS", "ARMOR", "TOOLS", "ACCESSORIES", "REFINERY", "UPGRADE")

private fun forgeTab(r: Recipe): Int {
    val d = itemDef(r.out) ?: return 0
    return when (d.slot) {
        Slot.WEAPON -> 1
        Slot.HELMET, Slot.ARMOR -> 2
        Slot.PICK, Slot.SICKLE -> 3
        Slot.TRINKET, Slot.RELIC -> 4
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
                QuenchRow(vm)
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
    var open by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf<String?>(null) }
    if (open) RecipePopup(vm, r) { open = false }
    info?.let { ItemPopup(vm, it, Where.INFO, { info = null }) }
    Card(border = if (can) Color(d.color).copy(alpha = 0.7f) else Pal.Line, modifier = Modifier.clickable { open = true }) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ItemGlyph(d, size = 40.dp, count = r.qty) { open = true }
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    T(d.name, Color(d.color), 13.sp, bold = true)
                    val info = (if (d.slot != null) "Lv ${d.lvl} · " else "") + statLine(d)
                    if (info.isNotBlank()) T(info, Pal.Dim, 10.sp, maxLines = 2)
                }
                PixelButton("FORGE", Pal.Gold, enabled = can, small = true) { vm.act { craft(r) } }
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
                        ItemGlyph(itemDef(id), known = seen, size = 26.dp, dim = !seen) { info = id }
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

/** Recipe popup: what the item does, what it costs, and forging several at once. */
@Composable
private fun RecipePopup(vm: GameVM, r: Recipe, onClose: () -> Unit) {
    live(vm)
    val game = vm.game
    val acc = game.acc
    val d = itemDef(r.out) ?: return
    var qty by remember(r.out) { mutableStateOf(1) }
    // how many times this recipe can be paid for right now
    val most = buildList {
        for ((id, n) in r.cost) add(game.have(id) / n)
        if (r.credits > 0) add((acc.credits / r.credits).toInt())
    }.minOrNull()?.coerceAtLeast(0) ?: 0
    Popup(onClose, Color(d.color)) {
        PopupTitle(d.name, (if (d.slot != null) "${d.slot.label} · Lv ${d.lvl}" else "Makes ${r.qty}") + " · you have ${game.have(r.out)}", Color(d.color), onClose) {
            ItemGlyph(d, size = 44.dp, count = r.qty)
        }
        if (d.desc.isNotEmpty()) T(d.desc, Pal.Text, 11.sp, modifier = Modifier.padding(top = 4.dp))
        val st = (if (d.slot != null) "Lv ${d.lvl} · " else "") + statLine(d)
        if (st.isNotBlank()) T(st, Pal.Cyan, 11.sp)
        Spacer(Modifier.height(6.dp))
        T("COSTS (each)", Pal.Dim, 10.sp, bold = true)
        for ((id, n) in r.cost) {
            val seen = acc.seen(id)
            val have = game.have(id)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 1.dp)) {
                ItemGlyph(itemDef(id), known = seen, size = 24.dp, dim = !seen)
                T("  ${if (seen) itemDef(id)?.name ?: id else "???"}", if (seen) Pal.Text else Pal.Dim, 11.sp, modifier = Modifier.weight(1f))
                T("$have / ${n * qty}", if (have >= n * qty) Pal.Green else Pal.Red, 11.sp, bold = true)
            }
        }
        T("⬡ ${fmt(r.credits.toDouble() * qty)}", if (acc.credits >= r.credits.toDouble() * qty) Pal.Gold else Pal.Red, 12.sp, bold = true)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (d.type != ItemType.GEAR) {
                QtyStepper(qty, most.coerceAtLeast(1), { qty = it })
                Spacer(Modifier.width(8.dp))
            }
            val q = if (d.type == ItemType.GEAR) 1 else qty
            PixelButton("FORGE ×$q", Pal.Gold, enabled = most >= q && game.canCraft(r), small = true) { vm.act { craft(r, q) } }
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
