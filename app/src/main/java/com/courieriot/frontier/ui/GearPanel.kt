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
//  GEAR (inventory + storage chest)
// =====================================================================

private val GEAR_FILTERS = listOf("ALL", "GEAR", "MATERIALS", "SUPPLIES")

@Composable
fun GearPanel(vm: GameVM) {
    live(vm)
    val game = vm.game
    val h = game.hero ?: return
    val acc = game.acc
    // the storage chest is a building in the Landing Zone: only reachable while in town
    val town = game.world.map.town
    var chestPick by remember { mutableStateOf(vm.gearChest) }
    val chestTab = chestPick && town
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
            if (town) {
                SubTabs(listOf("INVENTORY ${h.inv.size}/${game.invCap()}", "STORAGE CHEST ${acc.cargo.size}"), if (chestTab) 1 else 0) {
                    chestPick = it == 1; sel = null
                }
            } else {
                T("INVENTORY ${h.inv.size}/${game.invCap()}  ·  storage chest is in the Landing Zone", Pal.Dim, 11.sp, bold = true, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { SubTabs(GEAR_FILTERS, filter) { filter = it } }
                if (!chestTab && town) {
                    PixelButton("STORE MATS", Pal.Violet, small = true, sub = "to chest") {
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
            else -> false
        }
        if (s != null && stillThere) {
            ItemPopup(vm, s, selWhere, { sel = null })
        }
    }
}
