package com.courieriot.frontier.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.courieriot.frontier.GameVM
import com.courieriot.frontier.game.ACTIVE_BY_ID
import com.courieriot.frontier.game.ADVANCE_LVL
import com.courieriot.frontier.game.ActiveSkill
import com.courieriot.frontier.game.HOTBAR_SLOTS
import com.courieriot.frontier.game.MAX_RANK
import com.courieriot.frontier.game.PASSIVES
import com.courieriot.frontier.game.PASSIVE_BY_ID
import com.courieriot.frontier.game.PassiveDef
import com.courieriot.frontier.game.SUB_PASSIVES
import com.courieriot.frontier.game.Skill
import com.courieriot.frontier.game.SkillKind
import com.courieriot.frontier.game.TAG_NAMES
import com.courieriot.frontier.game.TALENT_EVERY
import com.courieriot.frontier.game.TOME_MAX
import com.courieriot.frontier.game.addPassive
import com.courieriot.frontier.game.canAdvance
import com.courieriot.frontier.game.clearBarSlot
import com.courieriot.frontier.game.copyLoadout
import com.courieriot.frontier.game.fmt
import com.courieriot.frontier.game.hasRespecToken
import com.courieriot.frontier.game.inTown
import com.courieriot.frontier.game.lockReason
import com.courieriot.frontier.game.rankUp
import com.courieriot.frontier.game.resetPassives
import com.courieriot.frontier.game.resetTalents
import com.courieriot.frontier.game.respecCost
import com.courieriot.frontier.game.switchLoadout
import com.courieriot.frontier.game.talentCd
import com.courieriot.frontier.game.talentPower
import com.courieriot.frontier.game.talentsFor
import com.courieriot.frontier.game.toggleBar
import com.courieriot.frontier.game.tomeFor
import com.courieriot.frontier.game.unlockLvl
import com.courieriot.frontier.game.useTome

// =====================================================================
//  ABILITIES: Talents (active) on the left, Skills (passive) on the right
// =====================================================================

private fun pctTxt(v: Double): String =
    if (v * 100 >= 10 || v == 0.0) "${(v * 100).toInt()}%" else String.format("%.1f%%", v * 100)

@Composable
fun AbilitiesPanel(vm: GameVM) {
    live(vm)
    val game = vm.game
    val h = game.hero ?: return
    Column(Modifier.fillMaxSize()) {
        // header: points, loadouts, advance
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            T("✦ SKILL PTS ${h.talentPts}", if (h.talentPts > 0) Pal.Gold else Pal.Dim, 12.sp, bold = true)
            T("◆ TALENT PTS ${h.skillPts}", if (h.skillPts > 0) Pal.Cyan else Pal.Dim, 12.sp, bold = true)
            Spacer(Modifier.width(8.dp))
            T("LOADOUT", Pal.Dim, 10.sp, bold = true)
            val town = game.inTown()
            for (i in h.loadouts.indices) {
                val on = i == h.lo
                PixelButton("${'A' + i}", if (on) Pal.Violet else Pal.Dim, enabled = on || town, small = true) { vm.act { switchLoadout(i) } }
            }
            val other = (h.lo + 1) % h.loadouts.size
            PixelButton("COPY → ${'A' + other}", Pal.Dim, enabled = town, small = true) { vm.act { copyLoadout(other) } }
            if (!town) T("swap in town", Pal.Dim, 9.sp)
            if (game.canAdvance()) PixelButton("ADVANCE (Lv $ADVANCE_LVL)", Pal.Gold, small = true) { vm.advancing = true }
        }
        Row(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 6.dp)) {
            Box(Modifier.weight(1f).fillMaxHeight()) { TalentColumn(vm) }
            Spacer(Modifier.width(6.dp))
            Box(Modifier.width(1.dp).fillMaxHeight().background(Pal.Line))
            Spacer(Modifier.width(6.dp))
            Box(Modifier.weight(1f).fillMaxHeight()) { SkillColumn(vm) }
        }
    }
}

// ---------------- talents (active) ----------------

@Composable
private fun TalentColumn(vm: GameVM) {
    live(vm)
    val game = vm.game
    val h = game.hero ?: return
    var tab by remember { mutableStateOf(0) }
    val all = talentsFor(h)
    val subTalents = all.filter { it.sub != null }
    val tabs = listOf("COMBAT", "RESOURCE") + if (subTalents.isNotEmpty()) listOf("SUBCLASS") else emptyList()
    val list = when (tab) {
        1 -> all.filter { it.resource }
        2 -> subTalents
        else -> all.filter { it.cls == h.cls && it.sub == null }
    }
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            T("SKILLS · active", Pal.Gold, 12.sp, bold = true, modifier = Modifier.padding(start = 4.dp))
            Spacer(Modifier.weight(1f))
            val token = game.hasRespecToken()
            PixelButton(
                "RESET", Pal.Red, enabled = h.load.ranks.isNotEmpty(), small = true,
                sub = if (token) "1 token" else "⬡ ${fmt(game.respecCost(h))}",
            ) { vm.act { resetTalents() } }
        }
        // hotbar strip
        Row(Modifier.padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            T("BAR", Pal.Dim, 9.sp, bold = true)
            for (i in 0 until HOTBAR_SLOTS) {
                val s = h.load.bar[i]?.let { ACTIVE_BY_ID[it] }
                val c = s?.let { Color(it.color) } ?: Pal.Line
                Box(
                    Modifier.size(30.dp).clip(CircleShape).background(Pal.Panel2).border(1.5.dp, c, CircleShape)
                        .clickable(enabled = s != null) { vm.act { clearBarSlot(i) } },
                    contentAlignment = Alignment.Center,
                ) { T(s?.glyph ?: "·", if (s != null) c else Pal.Dim, 10.sp, bold = true) }
            }
        }
        T("Tap a bar slot to clear it. Gathering skills swap in by themselves while you gather.", Pal.Dim, 9.sp)
        SubTabs(tabs, tab.coerceAtMost(tabs.size - 1)) { tab = it }
        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            if (tab == 1) item {
                T(
                    "Your class specialty (${h.cls.affinity.title}) unlocks its skills 4 levels sooner with +25% power.",
                    Pal.Green, 10.sp, modifier = Modifier.padding(bottom = 3.dp),
                )
            }
            items(list, key = { it.id }) { s -> TalentRow(vm, s) }
            item {
                T("A Skill Point every $TALENT_EVERY levels. Quests and tomes give more.", Pal.Dim, 9.sp, modifier = Modifier.padding(vertical = 8.dp))
            }
        }
    }
}

/** Compact active-ability row: tap it for the full details popup. */
@Composable
private fun TalentRow(vm: GameVM, s: ActiveSkill) {
    live(vm)
    val game = vm.game
    val h = game.hero ?: return
    val rank = h.rank(s.id)
    val pts = h.pointRank(s.id)
    val why = lockReason(h, s)
    val c = Color(s.color)
    val unlocked = rank > 0
    var open by remember { mutableStateOf(false) }
    if (open) TalentPopup(vm, s) { open = false }
    Card(border = if (unlocked) c.copy(alpha = 0.6f) else Pal.Line, modifier = Modifier.clickable { open = true }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(30.dp).clip(CircleShape)
                    .background(if (unlocked) c.copy(alpha = 0.25f) else Pal.Panel2)
                    .border(2.dp, if (unlocked) c else Pal.Line, CircleShape),
                contentAlignment = Alignment.Center,
            ) { T(s.glyph, if (unlocked) c else Pal.Dim, 10.sp, bold = true) }
            Spacer(Modifier.width(6.dp))
            Column(Modifier.weight(1f)) {
                T(s.name + if (s.id in h.load.bar) "  ●" else "", if (unlocked) Pal.Text else Pal.Dim, 12.sp, bold = true, maxLines = 1)
                T(
                    if (unlocked) "Rank $rank · ${TAG_NAMES[s.tag] ?: s.tag}" else (why ?: "Ready to unlock"),
                    if (why != null && !unlocked) Pal.Red else Pal.Dim, 9.sp, maxLines = 1,
                )
            }
            val canRank = why == null && pts < MAX_RANK && h.talentPts > 0
            PixelButton(if (rank == 0) "UNLOCK" else "+1", Pal.Gold, enabled = canRank, small = true) { vm.act { rankUp(s.id) } }
        }
    }
}

/** Full details for an active ability: what it does, its numbers, what boosts it, and actions. */
@Composable
private fun TalentPopup(vm: GameVM, s: ActiveSkill, onClose: () -> Unit) {
    live(vm)
    val game = vm.game
    val h = game.hero ?: return
    val d = game.world.derived
    val rank = h.rank(s.id)
    val pts = h.pointRank(s.id)
    val tomes = h.tomeRanks[s.id] ?: 0
    val why = lockReason(h, s)
    val c = Color(s.color)
    val unlocked = rank > 0
    Popup(onClose, c) {
        PopupTitle(
            s.name,
            (if (unlocked) "Rank $rank" + (if (tomes > 0) " ($tomes from tomes)" else "") else (why ?: "Ready to unlock")) +
                " · ${TAG_NAMES[s.tag] ?: s.tag} skill · $pts/$MAX_RANK points",
            c, onClose,
        ) {
            Box(
                Modifier.size(38.dp).clip(CircleShape).background(c.copy(alpha = 0.25f)).border(2.dp, c, CircleShape),
                contentAlignment = Alignment.Center,
            ) { T(s.glyph, c, 12.sp, bold = true) }
        }
        T(s.desc, Pal.Text, 11.sp, modifier = Modifier.padding(top = 4.dp))
        if (unlocked) {
            val power = talentPower(h, s)
            val cd = talentCd(h, s, d?.cdr ?: 0.0)
            val powTxt = when (s.kind) {
                SkillKind.BUFF -> "Strength x${String.format("%.2f", 1.0 + (power - 1.0) * 0.5)}"
                else -> "Power x${String.format("%.2f", power)}"
            }
            T("$powTxt · cooldown ${String.format("%.1f", cd)}s", Pal.Cyan, 11.sp)
        }
        T("Each rank: +12% power, −3% cooldown.", Pal.Dim, 10.sp)
        val lv = unlockLvl(h, s)
        if (s.res != null && lv < s.lvl) T("Class specialty bonus: unlocks at Lv $lv instead of ${s.lvl}, +25% power.", Pal.Green, 10.sp)
        if (s.req != null) {
            val ok = h.passive(s.req) >= s.reqLv
            T("Needs ${PASSIVE_BY_ID[s.req]?.name ?: s.req} Lv ${s.reqLv}", if (ok) Pal.Green else Pal.Red, 10.sp)
        }
        val linked = (PASSIVES + SUB_PASSIVES).filter { (it.link == s.tag) && (it.cls == null || it.cls == h.cls) && (it.sub == null || it.sub.cls == h.cls) }
        if (linked.isNotEmpty()) T("Boosted by talents: " + linked.joinToString { it.name }, Pal.Violet, 10.sp)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
            val canRank = why == null && pts < MAX_RANK && h.talentPts > 0
            PixelButton(if (rank == 0) "UNLOCK" else "+1 RANK", Pal.Gold, enabled = canRank, small = true, sub = "1 skill pt") { vm.act { rankUp(s.id) } }
            val tome = game.tomeFor(s)
            if (tome != null && why == null && tomes < TOME_MAX) {
                PixelButton("TOME", Pal.Pink, small = true, sub = "+1 free") { vm.act { useTome(s.id) } }
            }
            val barable = !(s.res == Skill.MINING || s.res == Skill.HARVEST)
            if (unlocked && barable) {
                val on = s.id in h.load.bar
                PixelButton(if (on) "ON BAR ✓" else "TO BAR", if (on) Pal.Green else Pal.Cyan, small = true) { vm.act { toggleBar(s.id) } }
            }
        }
    }
}

// ---------------- skills (passive) ----------------

@Composable
private fun SkillColumn(vm: GameVM) {
    live(vm)
    val game = vm.game
    val h = game.hero ?: return
    var tab by remember { mutableStateOf(0) }
    val sub = h.sub
    val tabs = listOf(h.cls.title.uppercase(), "UNIVERSAL") + (if (sub != null) listOf(sub.title.uppercase()) else emptyList())
    val list = when {
        tab == 2 && sub != null -> SUB_PASSIVES.filter { it.sub == sub }
        tab == 1 -> PASSIVES.filter { it.cls == null }
        else -> PASSIVES.filter { it.cls == h.cls }
    }
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            T("TALENTS · passive", Pal.Cyan, 12.sp, bold = true, modifier = Modifier.padding(start = 4.dp))
            Spacer(Modifier.weight(1f))
            val token = game.hasRespecToken()
            PixelButton(
                "RESET", Pal.Red, enabled = h.passives.isNotEmpty(), small = true,
                sub = if (token) "1 token" else "⬡ ${fmt(game.respecCost(h))}",
            ) { vm.act { resetPassives() } }
        }
        T("A Talent Point every level. Some talents unlock skills or power them up.", Pal.Dim, 9.sp, modifier = Modifier.padding(vertical = 4.dp))
        SubTabs(tabs, tab.coerceAtMost(tabs.size - 1)) { tab = it }
        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            items(list, key = { it.id }) { t -> PassiveRow(vm, t) }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

/** Compact passive row: tap it for details and spending several points at once. */
@Composable
private fun PassiveRow(vm: GameVM, t: PassiveDef) {
    live(vm)
    val h = vm.game.hero ?: return
    val lv = h.passive(t.id)
    val maxed = lv >= t.max
    val now = if (t.pct) pctTxt(t.per * lv) else String.format("%.1f", t.per * lv)
    val col = t.sub?.let { Color(it.color) } ?: if (t.cls != null) Color(h.cls.color) else Pal.Violet
    val unlocks = talentsFor(h).filter { it.req == t.id }
    var open by remember { mutableStateOf(false) }
    if (open) PassivePopup(vm, t) { open = false }
    Card(border = if (lv > 0) col.copy(alpha = 0.55f) else Pal.Line, modifier = Modifier.clickable { open = true }) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    T(t.name + if (t.link != null || unlocks.isNotEmpty()) "  ⟡" else "", Pal.Text, 12.sp, bold = true, maxLines = 1)
                    T("${t.desc} +$now", Pal.Dim, 9.sp, maxLines = 1)
                }
                PixelButton("+1", col, enabled = h.skillPts > 0 && !maxed, small = true) { vm.act { addPassive(t.id, 1) } }
            }
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Bar(lv.toFloat() / t.max, if (maxed) Pal.Gold else col, Modifier.weight(1f), 4.dp)
                T("  $lv/${t.max}", if (maxed) Pal.Gold else Pal.Dim, 10.sp, bold = true)
            }
        }
    }
}

@Composable
private fun PassivePopup(vm: GameVM, t: PassiveDef, onClose: () -> Unit) {
    live(vm)
    val h = vm.game.hero ?: return
    val lv = h.passive(t.id)
    val maxed = lv >= t.max
    val per = if (t.pct) pctTxt(t.per) else String.format("%.1f", t.per)
    val now = if (t.pct) pctTxt(t.per * lv) else String.format("%.1f", t.per * lv)
    val col = t.sub?.let { Color(it.color) } ?: if (t.cls != null) Color(h.cls.color) else Pal.Violet
    val room = (t.max - lv).coerceAtMost(h.skillPts)
    var qty by remember(t.id) { mutableStateOf(1) }
    Popup(onClose, col) {
        PopupTitle(t.name, "Talent · Lv $lv/${t.max} · ${h.skillPts} talent pts left", col, onClose)
        T("${t.desc}: +$now now (+$per per level)", Pal.Text, 11.sp, modifier = Modifier.padding(top = 4.dp))
        if (t.link != null) {
            T(
                "Link: +${pctTxt(t.linkPer)} per level to ${TAG_NAMES[t.link] ?: t.link} skills (now +${pctTxt(t.linkPer * lv)})",
                Pal.Violet, 10.sp,
            )
            val fed = talentsFor(h).filter { it.tag == t.link }
            if (fed.isNotEmpty()) T("Powers up: " + fed.joinToString { it.name }, Pal.Dim, 10.sp)
        }
        for (u in talentsFor(h).filter { it.req == t.id }) {
            val done = lv >= u.reqLv
            T((if (done) "✓ Unlocked " else "At Lv ${u.reqLv}: unlocks ") + u.name, if (done) Pal.Green else Pal.Gold, 10.sp, bold = !done)
        }
        Spacer(Modifier.height(4.dp))
        Bar(lv.toFloat() / t.max, if (maxed) Pal.Gold else col, Modifier.fillMaxWidth(), 5.dp)
        Spacer(Modifier.height(8.dp))
        if (!maxed) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                QtyStepper(qty, room.coerceAtLeast(1), { qty = it })
                Spacer(Modifier.width(8.dp))
                val q = qty.coerceIn(1, room.coerceAtLeast(1))
                PixelButton("TRAIN +$q", col, enabled = room > 0, small = true) { vm.act { addPassive(t.id, q) } }
            }
        } else T("Maxed", Pal.Gold, 12.sp, bold = true)
    }
}

// ---------------- Forge helper ----------------

/** Shows the Quench talent inside the Forge, where it matters. */
@Composable
fun QuenchRow(vm: GameVM) {
    live(vm)
    val game = vm.game
    val h = game.hero ?: return
    val s = ACTIVE_BY_ID["quench"] ?: return
    val w = game.world
    val active = w.buff("forge")
    if (h.rank(s.id) <= 0) {
        T("Unlock the Quench skill (Abilities › Resource) for bonus forge copies.", Pal.Dim, 10.sp, modifier = Modifier.padding(bottom = 4.dp))
        return
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 4.dp)) {
        T(
            if (active > 0) "QUENCH active: +${pctTxt(active)} bonus-copy chance" else "Quench ready to use",
            if (active > 0) Pal.Green else Pal.Text, 11.sp, bold = true, modifier = Modifier.weight(1f),
        )
        val left = w.cdLeft(s)
        PixelButton(if (left > 0f) "${left.toInt() + 1}s" else "QUENCH", Pal.Cyan, enabled = left <= 0f, small = true) {
            vm.act { if (!world.castSkill(s)) toast("Can't quench right now") }
        }
    }
}

@Suppress("unused")
private val keepImports = listOf(PASSIVE_BY_ID)
