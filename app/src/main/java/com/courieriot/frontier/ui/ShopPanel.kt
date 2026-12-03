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
                    val d = itemDef(e.item)
                    if (d != null) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Pal.Panel)
                                .border(1.dp, if (sel == e.item) Color(d.color) else Pal.Line, RoundedCornerShape(8.dp))
                                .clickable { sel = e.item }
                                .padding(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ItemGlyph(d, size = 34.dp)
                            Spacer(Modifier.width(8.dp))
                            T(d.name, Color(d.color), 13.sp, bold = true, maxLines = 1, modifier = Modifier.weight(1f))
                            T("⬡ ${e.price}", if (acc.credits >= e.price) Pal.Gold else Pal.Red, 12.sp, bold = true)
                        }
                    }
                }
                val locked = stock.size - visible.size
                if (locked > 0) item {
                    T("$locked more item${if (locked > 1) "s" else ""} will be stocked as you discover materials…", Pal.Dim, 11.sp, modifier = Modifier.padding(vertical = 8.dp))
                }
                item { T("Tap an item for details and buying.", Pal.Dim, 10.sp, modifier = Modifier.padding(vertical = 6.dp)) }
                item { Spacer(Modifier.height(12.dp)) }
            }
            val s = sel
            val entry = SHOP.firstOrNull { it.item == s }
            if (s != null && entry != null) ItemPopup(vm, s, Where.SHOP, { sel = null }, price = entry.price)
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
                    ItemPopup(vm, s, Where.INV, { sel = null })
                }
            }
        }
    }
}
