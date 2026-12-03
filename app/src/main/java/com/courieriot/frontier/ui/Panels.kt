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
//  shared bits
// =====================================================================

/** Read inside any row so it redraws when game data changes (fixes stale rows). */
@Composable
fun live(vm: GameVM): Int = vm.ui

internal fun pct(v: Double): String =
    if (v * 100 >= 10 || v == 0.0) "${(v * 100).toInt()}%" else String.format("%.1f%%", v * 100)

fun statLine(d: ItemDef): String {
    val parts = ArrayList<String>()
    if (d.atk > 0) parts.add("ATK ${d.atk}")
    if (d.def > 0) parts.add("DEF ${d.def}")
    if (d.hp > 0) parts.add("HP ${d.hp}")
    if (d.power > 0) parts.add("PWR ${d.power}")
    d.bonus.forEach { (k, v) -> parts.add(com.courieriot.frontier.game.bonusText(k, v)) }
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
    // border colour = rarity (common grey → legendary gold); rare and better get a thicker border
    val rar = if (d != null && known) com.courieriot.frontier.game.rarityOf(d.id) else com.courieriot.frontier.game.Rarity.COMMON
    val rc = Color(rar.color)
    val thick = rar.ordinal >= com.courieriot.frontier.game.Rarity.RARE.ordinal
    val m = Modifier
        .size(size)
        .clip(RoundedCornerShape(6.dp))
        .background(if (selected) c.copy(alpha = 0.3f) else Pal.Panel2)
        .border(
            if (selected || thick) 2.dp else 1.dp,
            if (selected) Color.White else rc.copy(alpha = if (dim) 0.25f else if (rar == com.courieriot.frontier.game.Rarity.COMMON) 0.5f else 0.9f),
            RoundedCornerShape(6.dp),
        )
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
                    'd' -> Color(0xFF3A3F5A)
                    's' -> Color(0xFFC0CCD8)
                    'y' -> Color(0xFFFFD25A)
                    'r' -> Color(0xFFFF4D6D)
                    'v' -> Color(0xFFB57BFF)
                    'b' -> Color(0xFF3DE0FF)
                    'g' -> Color(0xFF4DFFA6)
                    'W' -> Color(0xFFF0F6FF)
                    'o' -> Color(0xFFFF9A3D)
                    'p' -> Color(0xFFFF5BE1)
                    else -> null
                }
            }
            val pp = minOf(this.size.width / img.width, this.size.height / img.height).coerceAtMost(p * 1.2f)
            drawPixels(img, this.size.width / 2f, this.size.height / 2f + img.height * pp / 2f, pp, false, 1f, alpha)
        }
        if (d != null && known && !dim && d.id in RARE_SHIMMER) Shimmer()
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

internal fun LazyListScope.header(text: String, color: Color = Pal.Dim) {
    item { T(text, color, 11.sp, bold = true, modifier = Modifier.padding(top = 8.dp, bottom = 3.dp)) }
}

@Composable
internal fun PanelList(content: LazyListScope.() -> Unit) {
    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp),
        content = content,
    )
}

@Composable
internal fun Compare(label: String, now: Double, new: Double) {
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

/** Where a popup's item lives: decides which actions it offers. INFO is read-only; SHOP offers buying. */
/** Rare items get a slow light sweep across their icon. */
val RARE_SHIMMER = setOf(
    "star_fragment", "starlit_charm", "ancient_codex", "kepler_heart", "queen_jelly", "bag_queen", "tome_grand",
    "queen_vanguard", "queen_gunslinger", "queen_voidmage", "queen_helm", "queen_mantle", "queen_crown",
)

@Composable
private fun Shimmer() {
    val tr = androidx.compose.animation.core.rememberInfiniteTransition(label = "shimmer")
    val k by tr.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(2600, easing = androidx.compose.animation.core.LinearEasing),
        ),
        label = "k",
    )
    Canvas(Modifier.fillMaxSize()) {
        // the band crosses during the first ~40% of the loop, then the icon rests
        val w = size.width
        val x = -w + k * w * 4.5f
        drawRect(
            androidx.compose.ui.graphics.Brush.linearGradient(
                listOf(Color.Transparent, Color.White.copy(alpha = 0.38f), Color.Transparent),
                start = Offset(x, 0f),
                end = Offset(x + w * 0.55f, size.height),
            ),
        )
    }
}

enum class Where { EQUIPPED, INV, CHEST, SHOP, INFO }

/** One grid cell: an item id (may be a gear instance), its definition and how many. */
data class Stack(val id: String, val d: ItemDef, val n: Int)

/**
 * Item popup: description, stats and comparison against what's equipped, plus the actions that make
 * sense where the item is (equip, use, sell, deposit, buy…). Tap outside to close.
 */
@Composable
fun ItemPopup(vm: GameVM, id: String, where: Where, onClose: () -> Unit, price: Int = 0) {
    live(vm)
    val game = vm.game
    val h = game.hero ?: return
    val acc = game.acc
    val d = itemDef(id) ?: return
    val n = when (where) {
        Where.INV -> h.inv[id] ?: 0
        Where.CHEST -> acc.count(id)
        Where.EQUIPPED -> 0
        Where.SHOP, Where.INFO -> 0
    }
    val town = game.inTown()
    var qty by remember(id, where) { mutableStateOf(1) }
    val known = acc.seen(baseId(id)) || where != Where.INFO
    Popup(onClose, Color(d.color)) {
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
            Where.SHOP -> "⬡ $price each · you have ${game.have(id)}"
            Where.INFO -> if (known) "you have ${game.have(id)}" else "not discovered yet"
        }
        val rarity = com.courieriot.frontier.game.rarityOf(id)
        PopupTitle(if (known) gearName(id) else "???", (if (known) "${rarity.title} · " else "") + "$kind  ·  $whereTxt", Color(d.color), onClose) {
            ItemGlyph(d, known = known, size = 44.dp, dim = !known)
        }
        if (!known) {
            T("Find this item to learn more about it.", Pal.Dim, 11.sp, modifier = Modifier.padding(top = 6.dp))
            return@Popup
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
                val flat = k in com.courieriot.frontier.game.FLAT_BONUS
                Compare(if (flat) (BONUS_NAMES[k] ?: k) else "${BONUS_NAMES[k] ?: k} %", (bCur[k] ?: 0.0) * (if (flat) 1 else 100), (bNew[k] ?: 0.0) * (if (flat) 1 else 100))
            }
            GearReg.get(id)?.bonus?.takeIf { it.isNotEmpty() }?.let { rolls ->
                T("★ Rolled: " + rolls.entries.joinToString(", ") { (k, v) -> com.courieriot.frontier.game.bonusText(k, v) }, Pal.Cyan, 10.sp)
            }
            d.set?.let { key -> com.courieriot.frontier.game.SET_BY_KEY[key] }?.let { st ->
                val worn = h.setCounts()[st.key] ?: 0
                T("SET · ${st.name} ($worn/3 worn)", Color(st.color), 11.sp, bold = true, modifier = Modifier.padding(top = 4.dp))
                T(
                    "2 pieces: " + st.two.entries.joinToString { com.courieriot.frontier.game.bonusText(it.key, it.value) },
                    if (worn >= 2) Pal.Green else Pal.Dim, 10.sp,
                )
                T(
                    "3 pieces: " + st.three.entries.joinToString { com.courieriot.frontier.game.bonusText(it.key, it.value) },
                    if (worn >= 3) Pal.Green else Pal.Dim, 10.sp,
                )
            }
        } else {
            val s = statLine(d)
            if (s.isNotEmpty()) T(s, Pal.Text, 11.sp)
        }
        T("Sells for ⬡ ${fmt(gearValue(id))}", Pal.Dim, 10.sp, modifier = Modifier.padding(top = 4.dp))
        if (where == Where.INFO) return@Popup

        // quantity (stackable items only)
        val maxQty = when (where) {
            Where.SHOP -> if (price > 0) (acc.credits / price).toInt().coerceIn(1, 9999) else 1
            Where.INV, Where.CHEST -> n
            else -> 1
        }
        val stack = slot == null && maxQty > 1 && where != Where.EQUIPPED
        if (stack) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                T("AMOUNT", Pal.Dim, 10.sp, bold = true, modifier = Modifier.padding(end = 6.dp))
                QtyStepper(qty, maxQty, { qty = it })
            }
        }
        val q = if (stack) qty.coerceIn(1, maxQty) else 1
        Spacer(Modifier.height(8.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (where == Where.SHOP) {
                PixelButton("BUY ×$q", Pal.Gold, enabled = acc.credits >= price.toDouble() * q, small = true, sub = "⬡ ${fmt(price.toDouble() * q)}") {
                    vm.act { buy(id, price, q) }
                }
            } else {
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
                PixelButton("UPGRADE", Pal.Gold, small = true, sub = if (town) "+${gearPlus(id) + 1}" else "at Forge") {
                    vm.forgeTab = 6
                    vm.upgradeSel = id
                    onClose()
                    vm.togglePanel(com.courieriot.frontier.Tab.FORGE)
                }
            }
            val usable = d.type == ItemType.CONSUMABLE && (d.effect.isNotEmpty() || (d.use != null && d.use != "respec" && !d.use.startsWith("tome:")))
            if (usable && where == Where.INV && n > 0) {
                PixelButton("USE", Pal.Green, small = true) { vm.act { useItem(id) } }
            }
            if (d.use?.startsWith("tome:") == true || d.use == "respec") {
                PixelButton("ABILITIES", Pal.Violet, small = true, sub = "use there") { onClose(); vm.togglePanel(com.courieriot.frontier.Tab.ABILITIES) }
            }
            if (where == Where.INV && n > 0) {
                PixelButton("DEPOSIT ×$q", Pal.Violet, enabled = town, small = true, sub = if (town) "to chest" else "in town") { vm.act { deposit(id, q) } }
            }
            if (where == Where.CHEST && n > 0) {
                PixelButton("WITHDRAW ×$q", Pal.Violet, enabled = town, small = true, sub = if (town) "to bag" else "in town") { vm.act { withdraw(id, q) } }
            }
            if ((where == Where.INV || where == Where.CHEST) && n > 0) {
                val chest = where == Where.CHEST
                PixelButton("SELL ×$q", Pal.Gold, small = true, sub = "⬡ ${fmt(gearValue(id) * q)}") { vm.act { sell(id, q, chest) } }
            }
            if ((where == Where.INV || where == Where.CHEST) && d.type != ItemType.KEY) {
                val on = id in acc.autoSell
                PixelButton(if (on) "AUTO-SELL ✓" else "AUTO-SELL", if (on) Pal.Gold else Pal.Dim, small = true, sub = "on pickup") { vm.act { toggleAutoSell(id) } }
            }
            }
        }
    }
}
