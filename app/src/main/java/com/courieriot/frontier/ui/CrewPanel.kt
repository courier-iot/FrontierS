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
                                (if (h.skillPts > 0) " · ${h.skillPts} talent pts" else "") +
                                (if (h.talentPts > 0) " · ${h.talentPts} skill pts" else ""),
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
