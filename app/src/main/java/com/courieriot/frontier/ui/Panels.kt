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

private fun pct(v: Double): String =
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
        PopupTitle(if (known) gearName(id) else "???", "$kind  ·  $whereTxt", Color(d.color), onClose) {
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
