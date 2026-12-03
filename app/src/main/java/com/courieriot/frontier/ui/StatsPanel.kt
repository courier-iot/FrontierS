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

/** Live per-hour readouts for where the hero is standing (like Idleon's rates). */
@Composable
private fun RatesCard(vm: GameVM) {
    @Suppress("UNUSED_VARIABLE") val tick = vm.hud
    val r = vm.game.rates
    Card(border = Pal.Cyan.copy(alpha = 0.4f), modifier = Modifier.padding(top = 4.dp)) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                T("HERE, PER HOUR", Pal.Cyan, 11.sp, bold = true)
                Spacer(Modifier.weight(1f))
                T(
                    if (r.span < 20.0) "measuring…" else "last ${(r.span / 60).toInt().coerceAtLeast(1)} min",
                    Pal.Dim, 10.sp,
                )
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                for ((label, v, c) in listOf(
                    Triple("XP", r.xpH, Pal.Violet),
                    Triple("Credits", r.creditsH, Pal.Gold),
                    Triple("Kills", r.killsH, Pal.Red),
                    Triple("Drops", r.dropsH, Pal.Green),
                )) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        T(if (r.span < 20.0) "–" else fmt(v), c, 14.sp, bold = true)
                        T(label, Pal.Dim, 9.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatPoints(vm: GameVM) {
    var per by remember { mutableStateOf(1) }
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
        item { RatesCard(vm) }
        item {
            live(vm)
            val h = vm.game.hero ?: return@item
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                T("POINTS TO SPEND: ${h.statPts}", if (h.statPts > 0) Pal.Gold else Pal.Dim, 12.sp, bold = true)
                Spacer(Modifier.weight(1f))
                QtyStepper(per, h.statPts.coerceAtLeast(1), { per = it })
                Spacer(Modifier.width(6.dp))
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
                    val q = per.coerceIn(1, h.statPts.coerceAtLeast(1))
                    PixelButton("+$q", Pal.Cyan, enabled = h.statPts > 0, small = true) { vm.act { addStat(i, q) } }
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
            T("Class specialties: Vanguard → Mining · Void Mage → Harvesting · Gunslinger → Smithing", Pal.Dim, 10.sp, modifier = Modifier.padding(vertical = 8.dp))
        }
    }
}
