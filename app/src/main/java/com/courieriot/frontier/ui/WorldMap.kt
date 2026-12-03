package com.courieriot.frontier.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.courieriot.frontier.GameVM
import com.courieriot.frontier.game.BOSS_MAP
import com.courieriot.frontier.game.Game
import com.courieriot.frontier.game.MAPS
import com.courieriot.frontier.game.MONSTERS
import com.courieriot.frontier.game.NODES
import com.courieriot.frontier.game.TELEPORT_CAP
import com.courieriot.frontier.game.TELEPORTS_PER_DAY
import com.courieriot.frontier.game.TOWN
import com.courieriot.frontier.game.item
import com.courieriot.frontier.game.have
import com.courieriot.frontier.game.invCount
import com.courieriot.frontier.game.QUEEN_TIERS
import kotlin.random.Random

/** Maps you've been to, plus "???" silhouettes for maps one portal away. */
fun visibleOnMap(game: Game, i: Int): Boolean {
    val seen = game.acc.seenMaps
    if (i in seen) return true
    return seen.any { s -> MAPS[s].left == i || MAPS[s].right == i }
}

private class MapPens {
    val text = Paint().apply {
        isAntiAlias = true
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val stroke = Paint().apply {
        isAntiAlias = true
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
        style = Paint.Style.STROKE
        color = 0xDD000000.toInt()
    }
}

private class Crater(val x: Float, val y: Float, val r: Float)

@Composable
fun WorldMapScreen(vm: GameVM) {
    live(vm)
    @Suppress("UNUSED_VARIABLE") val pulse = vm.hud
    val game = vm.game
    val acc = game.acc
    var sel by remember { mutableIntStateOf(game.world.mapIdx) }
    val pens = remember { MapPens() }
    val craters = remember {
        val r = Random(9)
        List(26) { Crater(r.nextFloat(), r.nextFloat(), 0.02f + r.nextFloat() * 0.05f) }
    }
    Row(
        Modifier
            .fillMaxSize()
            .background(Color(0xF2070A18))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .displayCutoutPadding()
            .padding(10.dp),
    ) {
        Box(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, Pal.Line, RoundedCornerShape(10.dp)),
        ) {
            Canvas(
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures { o ->
                            val pad = 40f
                            var best = -1
                            var bestD = Float.MAX_VALUE
                            for (i in MAPS.indices) {
                                if (!visibleOnMap(game, i)) continue
                                val m = MAPS[i]
                                val x = pad + m.mapX * (size.width - pad * 2)
                                val y = pad + m.mapY * (size.height - pad * 2)
                                val d = (x - o.x) * (x - o.x) + (y - o.y) * (y - o.y)
                                if (d < bestD) { bestD = d; best = i }
                            }
                            if (best >= 0 && bestD < 90f * 90f) sel = best
                        }
                    },
            ) {
                val w = size.width
                val h = size.height
                val pad = 40f
                fun pos(i: Int) = Offset(pad + MAPS[i].mapX * (w - pad * 2), pad + MAPS[i].mapY * (h - pad * 2))
                // planet surface
                drawRect(Brush.radialGradient(listOf(Color(0xFF2A1F4A), Color(0xFF120E26), Color(0xFF070A18)), Offset(w * 0.55f, h * 0.5f), w * 0.75f))
                for (c in craters) {
                    val r = c.r * w
                    drawCircle(Color(0xFF1A1432), r, Offset(c.x * w, c.y * h))
                    drawCircle(Color(0xFF3A2E5E).copy(alpha = 0.5f), r, Offset(c.x * w, c.y * h), style = Stroke(width = 2f))
                }
                // routes
                for (i in MAPS.indices) {
                    if (!visibleOnMap(game, i)) continue
                    for (j in intArrayOf(MAPS[i].left, MAPS[i].right)) {
                        if (j < i || j < 0 || !visibleOnMap(game, j)) continue
                        val known = i in acc.seenMaps && j in acc.seenMaps
                        drawLine(
                            if (known) Color(0xFF6B6F95) else Color(0xFF3A3A5A),
                            pos(i), pos(j), 4f,
                            pathEffect = if (known) null else PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                        )
                    }
                }
                // dots
                val t = vm.frame / 60f
                for (i in MAPS.indices) {
                    if (!visibleOnMap(game, i)) continue
                    val m = MAPS[i]
                    val p = pos(i)
                    val known = i in acc.seenMaps
                    val c = if (known) Color(m.planet) else Color(0xFF4A4A66)
                    val r = if (m.town) 20f else if (m.boss) 18f else 15f
                    if (i == game.world.mapIdx) {
                        val k = (t % 1.2f) / 1.2f
                        drawCircle(Pal.Cyan.copy(alpha = 1f - k), r + 6f + k * 22f, p, style = Stroke(width = 3f))
                    }
                    if (i == sel) drawCircle(Color.White, r + 6f, p, style = Stroke(width = 3f))
                    drawCircle(Color(0xFF0C0A14), r + 3f, p)
                    drawCircle(c.shade(0.6f), r, p)
                    drawCircle(c, r * 0.75f, Offset(p.x - r * 0.12f, p.y - r * 0.12f))
                    if (m.cave) drawCircle(Color(0xFF0C0A14), r * 0.3f, p)
                    if (m.boss && known) drawCircle(Pal.Red, r * 0.3f, p)
                    val locked = !game.canTravel(i) && i != BOSS_MAP
                    val label = if (known) m.name else "???"
                    val nc = drawContext.canvas.nativeCanvas
                    val ts = 26f
                    pens.text.textSize = ts; pens.stroke.textSize = ts; pens.stroke.strokeWidth = 5f
                    pens.text.color = (if (known) Pal.Text else Pal.Dim).toArgb()
                    nc.drawText(label, p.x, p.y + r + 30f, pens.stroke)
                    nc.drawText(label, p.x, p.y + r + 30f, pens.text)
                    val rec = com.courieriot.frontier.game.stageLevel(i)
                    if (known && rec > 0) {
                        val lt = "Lv $rec"
                        pens.text.textSize = 21f; pens.stroke.textSize = 21f
                        pens.text.color = stageColor(game.hero?.lvl ?: 1, i).toArgb()
                        nc.drawText(lt, p.x, p.y + r + 54f, pens.stroke)
                        nc.drawText(lt, p.x, p.y + r + 54f, pens.text)
                    }
                    if (!known) {
                        pens.text.color = Pal.Text.toArgb()
                        nc.drawText("?", p.x, p.y + 9f, pens.text)
                    } else if (locked) {
                        pens.text.color = Pal.Red.toArgb()
                        pens.text.textSize = 20f
                        nc.drawText("LOCKED", p.x, p.y - r - 10f, pens.text)
                    }
                }
            }
            T(
                "KEPLER-9 · WORLD MAP",
                Pal.Cyan, 13.sp, bold = true,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color(0xB3070A18))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
            // other worlds: shown but locked until they're released
            Row(
                Modifier.align(Alignment.BottomStart).padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PixelButton("WORLD 1 · KEPLER-9", Pal.Cyan, small = true) {}
                for (wd in com.courieriot.frontier.game.WORLDS.drop(1)) {
                    PixelButton("🔒 WORLD ${wd.num} · ${wd.name}", Pal.Dim, small = true, sub = "coming soon") {
                        vm.game.toast("World ${wd.num} isn't open yet. It arrives in a future update!")
                    }
                }
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(
            Modifier
                .width(270.dp)
                .fillMaxHeight(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val now = System.currentTimeMillis()
                Column(Modifier.weight(1f)) {
                    T("◈ ${acc.teleports} / $TELEPORT_CAP teleports", Pal.Cyan, 13.sp, bold = true)
                    val ms = acc.nextTeleportIn(now)
                    T("+$TELEPORTS_PER_DAY in ${ms / 3_600_000}h ${(ms / 60_000) % 60}m · Landing Zone is free", Pal.Dim, 10.sp)
                }
                PixelButton("✕", Pal.Dim, small = true) { vm.worldMap = false }
            }
            Spacer(Modifier.height(8.dp))
            MapDetails(vm, sel)
        }
    }
}

@Composable
private fun MapDetails(vm: GameVM, i: Int) {
    live(vm)
    val game = vm.game
    val acc = game.acc
    val m = MAPS[i]
    val known = i in acc.seenMaps
    val here = game.world.mapIdx == i
    Column(
        Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .clip(RoundedCornerShape(10.dp))
            .background(Pal.Panel)
            .border(1.dp, if (known) Color(m.planet).copy(alpha = 0.6f) else Pal.Line, RoundedCornerShape(10.dp))
            .padding(10.dp),
    ) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            T(if (known) m.name else "??? · Unexplored", if (known) Color(m.planet) else Pal.Dim, 15.sp, bold = true)
            val rec = com.courieriot.frontier.game.stageLevel(i)
            val hl = game.hero?.lvl ?: 1
            if (known && rec > 0) {
                val mult = com.courieriot.frontier.game.stageXpMult(hl, i)
                T(
                    "Recommended Lv $rec · " + when {
                        hl < rec - 3 -> "dangerous for you (Lv $hl)"
                        mult >= 1.0 -> "full XP for you"
                        else -> "out-leveled: about ${(mult * 100).toInt()}% XP"
                    },
                    stageColor(hl, i), 11.sp, bold = true,
                )
            }
            Spacer(Modifier.height(3.dp))
            if (!known) {
                T("Walk through the portal leading here to put it on your map.", Pal.Text, 11.sp)
                Spacer(Modifier.height(6.dp))
                T("Requires: ${game.unlockText(i)}", if (game.mapUnlocked(i)) Pal.Green else Pal.Red, 11.sp, bold = true)
            } else {
                KnownMapInfo(vm, i)
            }
        }
        Spacer(Modifier.height(6.dp))
        if (here) {

            PixelButton("YOU ARE HERE", Pal.Dim, enabled = false, modifier = Modifier.fillMaxWidth()) {}
        } else if (known) {
            val cost = game.teleportCost(i)
            PixelButton(
                "TELEPORT",
                Pal.Cyan,
                enabled = game.canTeleport(i),
                modifier = Modifier.fillMaxWidth(),
                sub = when {
                    !game.canTravel(i) -> game.lockReason(i)
                    cost == 0 -> "free"
                    else -> "uses 1 · ${acc.teleports} left"
                },
            ) {
                var ok = false
                vm.act { ok = teleport(i) }
                if (ok) vm.worldMap = false
            }
            if (i == BOSS_MAP) {
                T("Entering uses a Hive Sigil from your inventory (${game.invCount("hive_sigil")} carried).", Pal.Pink, 10.sp)
                Spacer(Modifier.height(4.dp))
                T("DIFFICULTY", Pal.Dim, 9.sp, bold = true)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    QUEEN_TIERS.forEachIndexed { t, tier ->
                        val open = t <= acc.queenBest + 1
                        val sel = acc.queenTier == t
                        PixelButton(
                            if (open) tier.name.uppercase() else "🔒",
                            if (sel) Pal.Pink else Pal.Dim,
                            enabled = open,
                            small = true,
                            sub = "x${tier.loot.toInt()} loot",
                            modifier = Modifier.weight(1f),
                        ) { vm.act { acc.queenTier = t } }
                    }
                }
                T("Beat a difficulty to unlock the next.", Pal.Dim, 9.sp)
            }
            if (i == TOWN) T("Teleports to the Landing Zone are always free.", Pal.Dim, 10.sp)
        }
    }
}

@Composable
private fun KnownMapInfo(vm: GameVM, i: Int) {
    val game = vm.game
    val acc = game.acc
    val m = MAPS[i]
    Column {
        T(m.blurb, Pal.Text, 11.sp)
            Spacer(Modifier.height(6.dp))
        if (m.killsOn >= 0 || m.reqSkill != null) {
            T("Unlock: ${game.unlockText(i)}", if (game.mapUnlocked(i)) Pal.Green else Pal.Red, 10.sp)
        }
        val mobs = m.mobs + if (m.boss) listOf("hive_queen") else emptyList()
        if (mobs.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            T("FOES", Pal.Dim, 10.sp, bold = true)
            for (id in mobs) {
                val md = MONSTERS[id] ?: continue
                val kills = acc.monsterKills[id] ?: 0
                val seenDrops = acc.seenDrops[id] ?: emptySet<String>()
                Column(Modifier.padding(vertical = 3.dp)) {
                    T(
                        if (kills > 0) "${md.name} · Lv ${md.lvl} · $kills defeated" else "??? · Lv ${md.lvl}",
                        if (kills > 0) Color(md.color) else Pal.Dim, 11.sp, bold = true,
                    )
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        for (dr in md.drops) {
                            val ok = dr.item in seenDrops
                            ItemGlyph(item(dr.item), known = ok, size = 26.dp, dim = !ok)
                        }
                    }
                }
            }
        }
        if (m.nodes.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            T("GATHERING", Pal.Dim, 10.sp, bold = true)
            val nodes = m.nodes.mapNotNull { NODES[it.node] }.distinctBy { it.id }
            for (n in nodes) {
                val seen = acc.seen(n.item)
                T("${if (seen) n.name else "???"} · ${n.skill.title} Lv ${n.lvl}", if (seen) Color(n.color) else Pal.Dim, 11.sp)
            }
        }
        if (!m.town && !m.boss && m.mobs.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            T("Kills here: ${acc.mapKills[i]}", Pal.Dim, 10.sp)
        }
    }
}


/** Red: foes well above you. Green: full XP. Gold: you've out-leveled it (reduced XP). */
fun stageColor(heroLvl: Int, map: Int): Color {
    val rec = com.courieriot.frontier.game.stageLevel(map)
    return when {
        rec <= 0 -> Pal.Dim
        heroLvl < rec - 3 -> Pal.Red
        com.courieriot.frontier.game.stageXpMult(heroLvl, map) >= 1.0 -> Pal.Green
        else -> Pal.Gold
    }
}
