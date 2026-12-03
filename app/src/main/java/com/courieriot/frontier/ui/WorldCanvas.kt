package com.courieriot.frontier.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.courieriot.frontier.platform.SpriteSheets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import com.courieriot.frontier.GameVM
import com.courieriot.frontier.game.Cls
import com.courieriot.frontier.game.Hero
import com.courieriot.frontier.game.MAPS
import com.courieriot.frontier.game.Mode
import com.courieriot.frontier.game.Fx
import com.courieriot.frontier.game.FxKind
import com.courieriot.frontier.game.Mob
import com.courieriot.frontier.game.DEATH_T
import com.courieriot.frontier.game.NODES
import com.courieriot.frontier.game.Shape
import com.courieriot.frontier.game.Skill
import com.courieriot.frontier.game.Slot
import com.courieriot.frontier.game.StationKind
import com.courieriot.frontier.game.World
import com.courieriot.frontier.game.fmt
import com.courieriot.frontier.game.item
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

const val VIEW_H = 240f
const val BASE = 0.9f

private class Star(val x: Float, val y: Float, val r: Float, val tw: Float)

private class Pens {
    val fill = Paint().apply {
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

@Composable
fun WorldCanvas(vm: GameVM, modifier: Modifier = Modifier) {
    val pens = remember { Pens() }
    val stars = remember {
        val r = Random(42)
        List(70) { Star(r.nextFloat(), r.nextFloat() * 0.62f, 0.6f + r.nextFloat() * 1.4f, r.nextFloat() * 6f) }
    }
    Canvas(
        modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                // tap = go/interact; press and hold = walk toward your finger
                awaitEachGesture {
                    val down = awaitFirstDown()
                    fun wx(o: Offset): Float = vm.game.world.camX + o.x / (size.height / VIEW_H)
                    fun wy(o: Offset): Float = (size.height * BASE - o.y) / (size.height / VIEW_H) + vm.game.world.camY
                    val up = withTimeoutOrNull(260L) { waitForUpOrCancellation() }
                    if (up != null) {
                        vm.tapWorld(wx(up.position), wy(up.position))
                    } else {
                        var pos = down.position
                        while (true) {
                            vm.holdWorld(wx(pos), wy(pos))
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                            if (!ch.pressed) break
                            pos = ch.position
                        }
                    }
                }
            },
    ) {
        @Suppress("UNUSED_VARIABLE")
        val tick = vm.frame
        val world = vm.game.world
        val hero = vm.game.hero ?: return@Canvas
        val sh = if (vm.settings.shake && world.shake > 0f) world.shakePower * (size.height / VIEW_H) else 0f
        val ox = if (sh > 0f) (kotlin.random.Random.nextFloat() * 2f - 1f) * sh else 0f
        val oy = if (sh > 0f) (kotlin.random.Random.nextFloat() * 2f - 1f) * sh else 0f
        translate(ox, oy) {
            drawWorld(world, hero, stars, pens)
            drawWorldRest(world, hero, pens, vm.settings.dmgNumbers)
        }
    }
}

private fun DrawScope.label(pens: Pens, s: String, x: Float, y: Float, sizePx: Float, color: Long) {
    pens.fill.textSize = sizePx
    pens.fill.color = color.toInt()
    pens.stroke.textSize = sizePx
    pens.stroke.strokeWidth = sizePx / 5f
    val c = drawContext.canvas.nativeCanvas
    c.drawText(s, x, y, pens.stroke)
    c.drawText(s, x, y, pens.fill)
}

private fun DrawScope.drawWorld(world: World, hero: Hero, stars: List<Star>, pens: Pens) {
    val w = size.width
    val h = size.height
    val scale = h / VIEW_H
    val base = h * BASE
    world.viewW = w / scale
    world.viewH = VIEW_H
    val viewW = world.viewW
    val cam = world.camX
    val camY = world.camY
    val map = world.map
    val t = world.time
    fun sx(x: Float) = (x - cam) * scale
    fun sy(y: Float) = base - (y - camY) * scale
    val groundY = sy(0f)

    // ---- sky ----
    drawRect(Brush.verticalGradient(listOf(Color(map.skyTop), Color(map.skyBottom)), 0f, h), Offset.Zero, Size(w, h))
    if (map.cave) {
        caveCeiling(cam, camY, scale, w, h, Color(map.hillNear), Color(map.planet), t)
    } else for (s in stars) {
        val x = ((s.x * w * 1.6f - cam * scale * 0.05f) % (w * 1.6f) + w * 1.6f) % (w * 1.6f)
        if (x > w) continue
        val a = 0.45f + 0.45f * sin(t * 1.5f + s.tw)
        drawCircle(Color.White.copy(alpha = a), s.r * scale * 0.5f, Offset(x, s.y * h * 0.75f))
    }
    // planet
    if (!map.cave) drawPlanet(map.planet, w, h, cam, camY, scale)
}

private fun DrawScope.drawPlanet(color: Long, w: Float, h: Float, cam: Float, camY: Float, scale: Float) {
    val pc = Color(color)
    val pcx = w * 0.78f - cam * scale * 0.03f
    val pcy = h * 0.22f + camY * scale * 0.08f
    drawCircle(pc.copy(alpha = 0.15f), 34f * scale, Offset(pcx, pcy))
    drawCircle(pc.shade(0.75f), 22f * scale, Offset(pcx, pcy))
    drawCircle(pc, 18f * scale, Offset(pcx - 3f * scale, pcy - 3f * scale))
    drawLine(pc.copy(alpha = 0.6f), Offset(pcx - 36f * scale, pcy + 6f * scale), Offset(pcx + 36f * scale, pcy - 6f * scale), 2.2f * scale, StrokeCap.Round)
}

private fun DrawScope.drawWorldRest(world: World, hero: Hero, pens: Pens, showDmg: Boolean) {
    val w = size.width
    val h = size.height
    val scale = h / VIEW_H
    val base = h * BASE
    val viewW = world.viewW
    val cam = world.camX
    val camY = world.camY
    val map = world.map
    val t = world.time
    fun sx(x: Float) = (x - cam) * scale
    fun sy(y: Float) = base - (y - camY) * scale
    val groundY = sy(0f)

    // ---- hills ----
    hills(cam, scale, groundY, w, 0.2f, 70f, Color(map.hillFar), 0.011f)
    hills(cam, scale, groundY, w, 0.5f, 38f, Color(map.hillNear), 0.019f)

    // ---- ground ----
    drawRect(Color(map.ground), Offset(0f, groundY), Size(w, h - groundY))
    drawRect(Color(map.groundTop), Offset(0f, groundY), Size(w, 3f * scale))
    drawRect(Color(map.groundTop).lighten(0.3f), Offset(0f, groundY), Size(w, 1f * scale))
    drawRect(Color(map.ground).shade(0.7f), Offset(0f, groundY + 3f * scale), Size(w, 1.5f * scale))
    val tile = 26f
    var gx = (kotlin.math.floor(cam / tile) * tile)
    while (gx < cam + viewW + tile) {
        val x = sx(gx)
        drawRect(Color(map.groundTop).copy(alpha = 0.35f), Offset(x, groundY + 8f * scale), Size(4f * scale, 2f * scale))
        drawRect(Color(map.groundTop).copy(alpha = 0.2f), Offset(x + 13f * scale, groundY + 18f * scale), Size(3f * scale, 2f * scale))
        gx += tile
    }

    // ---- portals ----
    val idx = world.mapIdx
    for (dir in intArrayOf(-1, 1)) {
        if (!world.hasPortal(dir)) continue
        val dest = world.portalDest(dir)
        val known = world.knowsMap(dest)
        val ok = world.portalOpen(dest)
        portal(pens, sx(world.portalX(dir)), groundY, scale, t, if (ok) 0xFF4DFFA6 else 0xFFFF4D6D, if (known) MAPS[dest].name else "???")
    }

    // ---- platforms & ropes ----
    for (r in map.ropes) {
        val x = sx(r.x)
        if (x < -20f || x > w + 20f) continue
        val y1 = sy(world.platY(r.top)) - 2f * scale
        val y0 = sy(world.platY(r.bottom))
        drawLine(Color(0xFF8A6A4A), Offset(x, y1), Offset(x, y0), 2.4f * scale)
        var ky = y1 + 4f * scale
        while (ky < y0) {
            drawRect(Color(0xFFB08A5A), Offset(x - 1.8f * scale, ky), Size(3.6f * scale, 1.4f * scale))
            ky += 7f * scale
        }
        drawRect(Color(0xFF5A4A3A), Offset(x - 3f * scale, y1 - 1.5f * scale), Size(6f * scale, 3f * scale))
    }
    for (i in 1 until map.all.size) {
        val p = map.all[i]
        val x1 = sx(p.x1)
        val x2 = sx(p.x2)
        if (x2 < 0f || x1 > w) continue
        val top = sy(p.y)
        val g = Color(map.ground)
        val gt = Color(map.groundTop)
        drawRect(Color(0xFF0C0A14), Offset(x1 - 1.2f * scale, top - 1.2f * scale), Size(x2 - x1 + 2.4f * scale, 10.4f * scale))
        drawRect(g, Offset(x1, top), Size(x2 - x1, 8f * scale))
        drawRect(gt, Offset(x1, top), Size(x2 - x1, 2.5f * scale))
        drawRect(gt.lighten(0.3f), Offset(x1, top), Size(x2 - x1, 0.9f * scale))
        drawRect(g.shade(0.6f), Offset(x1, top + 6f * scale), Size(x2 - x1, 2f * scale))
        // tile seams + rivets
        var tx = p.x1 + 16f
        while (tx < p.x2 - 4f) {
            val px = sx(tx)
            drawRect(g.shade(0.7f), Offset(px, top + 2.5f * scale), Size(1f * scale, 3.5f * scale))
            drawRect(gt.shade(0.85f), Offset(px - 5f * scale, top + 4f * scale), Size(1.2f * scale, 1.2f * scale))
            tx += 16f
        }
        // tufts on top
        var fx = p.x1 + 9f
        while (fx < p.x2 - 4f) {
            val px = sx(fx)
            drawRect(gt.lighten(0.15f), Offset(px, top - 1.6f * scale), Size(1.2f * scale, 1.6f * scale))
            drawRect(gt.lighten(0.15f), Offset(px + 2f * scale, top - 2.4f * scale), Size(1.2f * scale, 2.4f * scale))
            fx += 37f
        }
        // support struts
        var bx = p.x1 + 20f
        while (bx < p.x2 - 10f) {
            drawRect(g.shade(0.55f), Offset(sx(bx), top + 8f * scale), Size(3f * scale, 6f * scale))
            drawRect(Color(0xFF0C0A14), Offset(sx(bx) + 3f * scale, top + 8f * scale), Size(1f * scale, 6f * scale))
            bx += 64f
        }
    }

    // ---- stations ----
    for (st in map.stations) station(pens, st.kind, sx(st.x), groundY, scale, t)

    // ---- nodes ----
    map.nodes.forEachIndexed { i, spot ->
        val n = NODES.getValue(spot.node)
        val x = sx(spot.x)
        val ny = sy(world.platY(spot.plat))
        if (x < -80f || x > w + 80f) return@forEachIndexed
        val c = Color(n.color)
        val p = 1.45f * scale
        val wob = if (world.targetNode == i && world.swing > 0f) sin(world.swing * 40f) * 1.5f * scale else 0f
        val nodeSheet = SpriteSheets.get(n.id)
        if (nodeSheet != null) {
            drawSheet(nodeSheet, 1, 0, x + wob, ny, p, false, 1f)
        } else if (n.skill == Skill.MINING) {
            drawPixels(SpriteCache.get("rock|${n.id}", Sprites.rock) { ch ->
                when (ch) {
                    'G' -> c
                    'g' -> c.lighten(0.6f)
                    'R' -> Color(0xFF5A5470)
                    'r' -> Color(0xFF3A3650)
                    'l' -> Color(0xFF7A7494)
                    'O' -> Color(0xFF14121E)
                    else -> null
                }
            }, x + wob, ny, p, false)
        } else {
            val sway = sin(t * 2f + spot.x) * 0.6f * scale
            drawPixels(SpriteCache.get("plant|${n.id}", Sprites.plant) { ch ->
                when (ch) {
                    'P' -> c
                    'p' -> c.shade(0.7f)
                    'W' -> Color.White
                    'g' -> Color(0xFF3F8F4A)
                    'l' -> Color(0xFF4FAF4A)
                    'L' -> Color(0xFF8FEF7A)
                    'O' -> Color(0xFF0E1A10)
                    else -> null
                }
            }, x + wob + sway, ny, p, false)
        }
        label(pens, n.name, x, ny - 34f * scale, 6.5f * scale, n.color)
        if (world.targetNode == i) {
            val frac = (world.nodeProgress.getOrElse(i) { 0.0 } / n.hardness).toFloat().coerceIn(0f, 1f)
            drawRect(Color.Black.copy(alpha = 0.6f), Offset(x - 16f * scale, ny - 40f * scale), Size(32f * scale, 3f * scale))
            drawRect(c, Offset(x - 16f * scale, ny - 40f * scale), Size(32f * scale * frac, 3f * scale))
        }
    }

    // ---- boss slam warning ----
    val q = world.queen
    if (q != null && q.alive && world.slamWarn > 0f) {
        val a = 0.18f + 0.14f * sin(t * 18f)
        drawRect(Color(0xFFFF4D6D).copy(alpha = a), Offset(sx(q.x - world.slamRange), groundY - 60f * scale), Size(world.slamRange * 2f * scale, 60f * scale + 4f))
    }

    // ---- mobs ----
    for (m in world.mobs) {
        if (!m.alive) {
            // death: a white flash and a last recoil, then the body squashes flat and fades
            if (m.deathT > 0f && !m.def.boss) {
                val dx = sx(m.x)
                if (dx > -120f && dx < w + 120f) drawMob(m, dx, sy(m.y), scale)
            }
            continue
        }
        val x = sx(m.x)
        if (x < -120f || x > w + 120f) continue
        drawMob(m, x, sy(m.y), scale)
        if (m.uid == world.targetMob) {
            val top = sy(m.y) - mobHeight(m) * scale - 6f * scale
            val bob = sin(t * 6f) * 2f * scale
            val path = Path().apply {
                moveTo(x - 4f * scale, top - 6f * scale + bob)
                lineTo(x + 4f * scale, top - 6f * scale + bob)
                lineTo(x, top + bob)
                close()
            }
            drawPath(path, Color(0xFFFFD25A))
        }
        if (m.windup > 0f) {
            val top = sy(m.y) - mobHeight(m) * scale - 12f * scale
            label(pens, "!", x, top, 12f * scale, 0xFFFF4D6D)
        }
        m.title?.let { tl ->
            if (!m.def.boss) label(pens, tl, x, sy(m.y) - mobHeight(m) * scale - 22f * scale, 6.5f * scale, if (m.rank == 2) 0xFFFFD25A else 0xFFFFE27A)
        }
        if (m.hp < m.maxHp && !m.def.boss) {
            val top = sy(m.y) - mobHeight(m) * scale - 4f * scale
            val bw = 26f * scale * m.size
            drawRect(Color.Black.copy(alpha = 0.6f), Offset(x - bw / 2, top), Size(bw, 2.5f * scale))
            drawRect(Color(0xFFFF4D6D), Offset(x - bw / 2, top), Size(bw * (m.hp / m.maxHp).toFloat().coerceIn(0f, 1f), 2.5f * scale))
        }
    }

    // ---- hero ----
    // ---- ground loot ----
    for (g in world.items) {
        val x = sx(g.x)
        if (x < -20f || x > w + 20f) continue
        val bob = if (g.landed) sin(t * 4f + g.x) * 1.2f * scale else 0f
        val y = sy(g.y) - 3f * scale + bob
        if (g.age > 4f && ((t * 10f).toInt() % 2 == 0)) continue
        val c = Color(g.color)
        if (g.id == com.courieriot.frontier.game.CREDITS_ID) {
            drawCircle(c.shade(0.7f), 3.4f * scale, Offset(x, y))
            drawCircle(c, 2.6f * scale, Offset(x, y - 0.4f * scale))
        } else {
            drawRect(c.copy(alpha = 0.3f), Offset(x - 5f * scale, y - 5f * scale), Size(10f * scale, 10f * scale))
            drawRect(c, Offset(x - 3.5f * scale, y - 3.5f * scale), Size(7f * scale, 7f * scale))
            drawRect(Color.White.copy(alpha = 0.7f), Offset(x - 3.5f * scale, y - 3.5f * scale), Size(2f * scale, 2f * scale))
        }
    }

    // ---- tap marker ----
    if (world.tapMarkT > 0f) {
        val k = world.tapMarkT / 0.6f
        drawOval(
            Color(0xFF3DE0FF).copy(alpha = k),
            Offset(sx(world.tapMarkX) - (6f + 8f * (1f - k)) * scale, sy(world.tapMarkY) - 2f * scale),
            Size((12f + 16f * (1f - k)) * scale, 4f * scale),
            style = Stroke(width = 1.5f * scale),
        )
    }

    drawHero(world, hero, sx(world.px), sy(world.py), scale)

    // ---- projectiles ----
    for (p in world.projs) {
        val c = Color(p.color)
        val r = if (p.aoe > 0f) 4.5f else 2.5f
        drawCircle(c.copy(alpha = 0.3f), r * 2.2f * scale, Offset(sx(p.x), sy(p.y)))
        drawCircle(c, r * scale, Offset(sx(p.x), sy(p.y)))
        drawCircle(Color.White, r * 0.45f * scale, Offset(sx(p.x), sy(p.y)))
    }

    // ---- enemy shots ----
    for (e in world.shots) {
        val c = Color(e.color)
        val ex = sx(e.x)
        val ey = sy(e.y)
        drawCircle(c.copy(alpha = 0.3f), 6f * scale, Offset(ex, ey))
        drawCircle(Color(0xFF0C0A14), 3.6f * scale, Offset(ex, ey))
        drawCircle(c, 2.8f * scale, Offset(ex, ey))
        drawRect(c.copy(alpha = 0.4f), Offset(ex - e.dir * 10f * scale, ey - 1f * scale), Size(e.dir * 8f * scale, 2f * scale))
    }

    // ---- bursts ----
    for (b in world.bursts) {
        val k = 1f - b.life / b.max
        drawCircle(
            Color(b.color).copy(alpha = (b.life / b.max).coerceIn(0f, 1f) * 0.8f),
            (b.radius * (0.35f + 0.65f * k)) * scale,
            Offset(sx(b.x), sy(b.y)),
            style = Stroke(width = 2.5f * scale),
        )
    }

    // ---- attack effects & particles ----
    for (f in world.fx) drawFx(f, sx(f.x), sy(f.y), scale)
    for (q in world.parts) {
        val a = (q.life / q.max).coerceIn(0f, 1f)
        drawRect(Color(q.color).copy(alpha = a), Offset(sx(q.x) - q.size * scale / 2f, sy(q.y) - q.size * scale / 2f), Size(q.size * scale, q.size * scale))
    }

    // ---- loot ----
    for (l in world.loots) {
        val c = Color(l.color)
        drawRect(c, Offset(sx(l.x) - 2f * scale, sy(l.y) - 2f * scale), Size(4f * scale, 4f * scale))
        drawRect(Color.White.copy(alpha = 0.7f), Offset(sx(l.x) - 2f * scale, sy(l.y) - 2f * scale), Size(1.5f * scale, 1.5f * scale))
    }

    // ---- floating text ----
    for (ft in world.texts) {
        if (ft.dmg && !showDmg) continue
        val a = (ft.life / 0.4f).coerceIn(0f, 1f)
        val col = (ft.color and 0x00FFFFFFL) or ((a * 255).toLong() shl 24)
        label(pens, ft.text, sx(ft.x), sy(ft.y), (if (ft.big) 10f else 7.5f) * scale, col)
    }

    // ---- boss bar ----
    if (q != null && q.alive) {
        val bw = w * 0.7f
        val bx = (w - bw) / 2f
        val by = 14f * scale
        label(pens, "${(q.title ?: "Hive Queen").uppercase()}  ${fmt(q.hp)} / ${fmt(q.maxHp)}", w / 2f, by - 3f * scale, 7f * scale, 0xFFFF5BE1)
        drawRect(Color.Black.copy(alpha = 0.6f), Offset(bx, by), Size(bw, 5f * scale))
        drawRect(Color(0xFFFF5BE1), Offset(bx, by), Size(bw * (q.hp / q.maxHp).toFloat().coerceIn(0f, 1f), 5f * scale))
    }

    // ---- mini-boss bar ----
    val mini = world.mobs.firstOrNull { it.alive && it.rank == 2 }
    if (mini != null) {
        val bw = w * 0.5f
        val bx = (w - bw) / 2f
        val by = (if (q != null && q.alive) 30f else 14f) * scale
        label(pens, "${mini.title}  ${fmt(mini.hp)} / ${fmt(mini.maxHp)}", w / 2f, by - 3f * scale, 6.5f * scale, 0xFFFFD25A)
        drawRect(Color.Black.copy(alpha = 0.6f), Offset(bx, by), Size(bw, 4f * scale))
        drawRect(Color(0xFFFFD25A), Offset(bx, by), Size(bw * (mini.hp / mini.maxHp).toFloat().coerceIn(0f, 1f), 4f * scale))
    }

    // ---- knocked out ----
    if (world.dead > 0f) {
        drawRect(Color.Black.copy(alpha = 0.45f), Offset.Zero, size)
        label(pens, "KNOCKED OUT", w / 2f, h * 0.42f, 14f * scale, 0xFFFF4D6D)
        label(pens, "Back in ${kotlin.math.ceil(world.dead).toInt()}s", w / 2f, h * 0.42f + 14f * scale, 8f * scale, 0xFFE6ECFF)
    }
}


private fun DrawScope.hills(cam: Float, scale: Float, groundY: Float, w: Float, par: Float, base: Float, c: Color, freq: Float) {
    val path = Path()
    path.moveTo(0f, groundY)
    val steps = 48
    for (i in 0..steps) {
        val x = w * i / steps
        val wx = x / scale + cam * par
        val hh = base + 16f * sin(wx * freq) + 9f * sin(wx * freq * 2.7f + 1.3f)
        path.lineTo(x, groundY - hh * scale)
    }
    path.lineTo(w, groundY)
    path.close()
    drawPath(path, c)
}

private fun DrawScope.portal(pens: Pens, x: Float, groundY: Float, scale: Float, t: Float, color: Long, name: String) {
    val c = Color(color)
    val pulse = 1f + 0.08f * sin(t * 4f)
    for (k in 3 downTo 1) {
        drawOval(
            c.copy(alpha = 0.12f * k),
            Offset(x - 9f * scale * pulse * k / 2f, groundY - 52f * scale * pulse),
            Size(9f * scale * pulse * k, 52f * scale * pulse),
        )
    }
    drawOval(Color.White.copy(alpha = 0.5f), Offset(x - 2.5f * scale, groundY - 46f * scale), Size(5f * scale, 44f * scale))
    label(pens, name, x, groundY - 58f * scale, 6.5f * scale, color)
}

private fun DrawScope.station(pens: Pens, kind: StationKind, x: Float, groundY: Float, scale: Float, t: Float) {
    if (x < -150f || x > size.width + 150f) return
    val (body, accent) = when (kind) {
        StationKind.TRADER -> Color(0xFF4A3A20) to Color(0xFFFFD25A)
        StationKind.FORGE -> Color(0xFF4A2A1A) to Color(0xFFFF8A3D)
        StationKind.STARMAP -> Color(0xFF1A3A4A) to Color(0xFF3DE0FF)
        StationKind.BUNKS -> Color(0xFF2E2050) to Color(0xFFB57BFF)
        StationKind.QUESTS -> Color(0xFF3A3010) to Color(0xFFFFE27A)
        StationKind.CHEST -> Color(0xFF2A1E14) to Color(0xFFC0CCD8)
    }
    val bw = 64f * scale
    val bh = 54f * scale
    val left = x - bw / 2f
    val top = groundY - bh
    drawRect(body, Offset(left, top), Size(bw, bh))
    drawRect(body.shade(1.4f), Offset(left - 4f * scale, top - 6f * scale), Size(bw + 8f * scale, 7f * scale))
    drawRect(accent, Offset(left - 4f * scale, top - 6f * scale), Size(bw + 8f * scale, 1.5f * scale))
    // door
    drawRect(Color(0xFF0A0A14), Offset(x - 8f * scale, groundY - 24f * scale), Size(16f * scale, 24f * scale))
    drawRect(accent.copy(alpha = 0.5f + 0.3f * sin(t * 2f)), Offset(x - 8f * scale, groundY - 24f * scale), Size(16f * scale, 2f * scale))
    // windows
    drawRect(accent.copy(alpha = 0.7f), Offset(left + 6f * scale, top + 10f * scale), Size(10f * scale, 8f * scale))
    drawRect(accent.copy(alpha = 0.7f), Offset(left + bw - 16f * scale, top + 10f * scale), Size(10f * scale, 8f * scale))
    when (kind) {
        StationKind.FORGE -> {
            drawRect(body.shade(0.8f), Offset(left + bw - 18f * scale, top - 26f * scale), Size(10f * scale, 20f * scale))
            for (k in 0..2) {
                val ph = (t * 0.8f + k / 3f) % 1f
                drawCircle(Color(0xFFFF8A3D).copy(alpha = 0.5f * (1f - ph)), (3f + 5f * ph) * scale, Offset(left + bw - 13f * scale + ph * 6f * scale, top - 28f * scale - ph * 30f * scale))
            }
        }
        StationKind.STARMAP -> {
            val a = t * 0.8f
            drawLine(accent, Offset(x, top - 6f * scale), Offset(x + cos(a) * 16f * scale, top - 22f * scale + sin(a) * 4f * scale), 2f * scale)
            drawCircle(accent, 4f * scale, Offset(x + cos(a) * 16f * scale, top - 22f * scale + sin(a) * 4f * scale))
        }
        StationKind.TRADER -> drawCircle(accent, 5f * scale, Offset(x, top + 14f * scale))
        StationKind.BUNKS -> drawRect(accent.copy(alpha = 0.5f), Offset(x - 14f * scale, top + 28f * scale), Size(28f * scale, 2f * scale))
        StationKind.QUESTS -> {
            // quest board with a bobbing "!" marker
            drawRect(Color(0xFF6A4A2A), Offset(x - 18f * scale, top + 26f * scale), Size(36f * scale, 2f * scale))
            val bob = sin(t * 4f) * 2f * scale
            drawRect(accent, Offset(x - 2f * scale, top - 34f * scale + bob), Size(4f * scale, 10f * scale))
            drawRect(accent, Offset(x - 2f * scale, top - 21f * scale + bob), Size(4f * scale, 4f * scale))
        }
        StationKind.CHEST -> {
            // big storage crate in front of the door
            drawRect(Color(0xFF0C0A14), Offset(x + 12f * scale, groundY - 15f * scale), Size(24f * scale, 15f * scale))
            drawRect(Color(0xFF8A6A4A), Offset(x + 13f * scale, groundY - 14f * scale), Size(22f * scale, 13f * scale))
            drawRect(accent, Offset(x + 13f * scale, groundY - 9f * scale), Size(22f * scale, 2f * scale))
            drawRect(Color(0xFFFFD25A), Offset(x + 22f * scale, groundY - 10f * scale), Size(4f * scale, 4f * scale))
        }
    }
    label(pens, kind.label, x, top - 12f * scale, 7.5f * scale, accent.toArgb().toLong())
}

private const val MOB_P = 1.35f
private const val HERO_P = 1.3f

private fun mobSprite(m: Mob): Sprite {
    val f30 = (m.anim * 30f).toInt()
    val step = (f30 / 6) % 2 == 0
    MonsterArt.get(m.def.id, if (m.def.boss) 0 else m.rank, m.def.flying)?.let { f ->
        // 4-frame cycles: fliers flap at 12 fps, walkers step at 10, slugs crawl at 8; idle monsters hold still and breathe.
        // Frame 4 is the attack lunge, shown during the wind-up and on death (a last recoil).
        if (m.windup > 0f || !m.alive) return f[4]
        val fps = if (m.def.flying) 12f else if (m.def.shape == Shape.SLUG) 8f else 10f
        val idx = if (mobMoving(m)) (m.anim * fps).toInt() % 4 else 0
        return f[idx]
    }
    return when (m.def.shape) {
        Shape.BUG -> if (step) Sprites.bug else Sprites.bug2
        Shape.SLUG -> if ((f30 / 9) % 2 == 0) Sprites.slug else Sprites.slug2
        Shape.BAT -> if ((f30 / 4) % 2 == 0) Sprites.batUp else Sprites.batDown
        Shape.LIZARD -> if (step) Sprites.lizard else Sprites.lizard2
        Shape.QUEEN -> Sprites.queen
    }
}

private fun mobMoving(m: Mob): Boolean = m.def.flying || !m.resting || m.aggro || m.dash > 0f

private fun mobHeight(m: Mob): Float = mobSprite(m).h * MOB_P * m.size

private fun DrawScope.drawMob(m: Mob, x0: Float, bottom: Float, scale: Float) {
    val s = mobSprite(m)
    val main = Color(m.def.color)
    val flash = m.flash > 0f || (!m.alive && m.deathT > DEATH_T * 0.7f)
    val light = if (flash) Color.White else main.lighten(0.35f)
    val body = if (flash) Color.White else main
    val dark = if (flash) Color(0xFFE0E0E0) else main.shade(0.6f)
    // elites and mini-bosses get a gold outline
    val outline = if (m.rank >= 1 && !m.def.boss) Color(0xFFFFD25A) else main.shade(0.18f)
    val accent = if (m.def.boss) Color(0xFFFFD25A) else main.shade(0.8f).lighten(0.15f)
    // wind-up: monster flashes red just before it attacks
    val warn = m.windup > 0f && ((m.anim * 16f).toInt() % 2 == 0)
    // knockback: pushed away from the hero, squashed
    val kb = (m.knock / 0.18f).coerceIn(0f, 1f)
    val x = x0 - m.dir * kb * 4f * scale
    val spawnK = 1f - (m.spawnT / 0.4f).coerceIn(0f, 1f)
    val breathe = when {
        m.def.shape == Shape.QUEEN -> 1f + 0.03f * kotlin.math.sin(m.anim * 2f)
        !mobMoving(m) -> 1f + 0.03f * kotlin.math.sin(m.anim * 3f)
        else -> 1f
    }
    val dying = !m.alive
    val dk = if (dying) 1f - (m.deathT / DEATH_T).coerceIn(0f, 1f) else 0f
    val sy = (1f - kb * 0.12f) * spawnK.coerceAtLeast(0.05f) * breathe * (1f - dk * 0.75f)
    val alpha = if (dying) (1f - dk).coerceIn(0f, 1f) else spawnK.coerceAtLeast(0.2f)
    if (m.def.flying) {
        drawOval(Color.Black.copy(alpha = 0.25f), Offset(x - 10f * scale, bottom + (m.y - m.floor) * scale - 2f * scale), Size(20f * scale, 4f * scale))
    } else {
        drawOval(Color.Black.copy(alpha = 0.22f), Offset(x - 12f * scale * m.size, bottom - 2f * scale), Size(24f * scale * m.size, 4f * scale))
    }
    val sheet = SpriteSheets.get(m.def.id)
    if (sheet != null) {
        val f30 = (m.anim * 30f).toInt()
        drawSheet(sheet, 2, (f30 / 6) % 2, x, bottom, MOB_P * scale * m.size, m.dir < 0, alpha)
        return
    }
    val key = "${m.def.id}|${System.identityHashCode(s)}|$flash|${m.aggro}|${m.rank}|$warn"
    val img = SpriteCache.get(key, s) { ch ->
        when (ch) {
            'M' -> if (warn) Color(0xFFFF6A6A) else body
            'm' -> light
            'd' -> dark
            'a' -> accent
            'O' -> outline
            'e' -> if (m.aggro) Color(0xFFFF4D6D) else Color(0xFFF0F6FF)
            'E' -> Color(0xFF101018)
            'W' -> if (flash) Color.White else Color(0xFFF0F6FF)
            'y' -> if (flash) Color.White else Color(0xFFFFD25A)
            'r' -> if (flash) Color.White else Color(0xFFFF4D6D)
            'k' -> if (flash) Color(0xFFE0E0E0) else Color(0xFF1A1420)
            'b' -> if (flash) Color.White else Color(0xFF3DE0FF)
            'g' -> if (flash) Color.White else Color(0xFF4DFFA6)
            else -> null
        }
    }
    drawPixels(img, x, bottom, MOB_P * scale * m.size, m.dir < 0, sy, alpha)
}

private fun DrawScope.drawHero(world: World, hero: Hero, x: Float, groundY: Float, scale: Float) {
    val p = HERO_P * scale
    val helmet = hero.equip[Slot.HELMET]?.let { item(it) }
    val armor = hero.equip[Slot.ARMOR]?.let { item(it) }
    val clsC = Color(hero.cls.color)
    val hair = helmet?.let { Color(it.color) } ?: Color(0xFF6A3A2A)
    val body = armor?.let { Color(it.color).shade(0.85f) } ?: clsC.shade(0.8f)
    val pants = armor?.let { Color(it.color).shade(0.45f) } ?: Color(0xFF2A2C44)
    val alpha = if (world.dead > 0f) 0.35f else 1f
    val climbing = world.mode == Mode.CLIMB
    val t = world.time
    // 4-step walk cycle driven by distance travelled, so feet never slide
    val sprite = when {
        climbing -> Sprites.heroClimb
        world.moving && world.mode == Mode.WALK -> when ((world.walkAnim / 7f).toInt() % 4) {
            0 -> Sprites.heroWalk1
            2 -> Sprites.heroWalk2
            else -> Sprites.heroPass
        }
        else -> Sprites.heroIdle
    }
    // idle breathing at 30fps steps, landing squash, attack lean
    val f30 = (t * 30f).toInt()
    val breathe = if (!world.moving && !climbing) (if ((f30 / 15) % 2 == 0) 1f else 0.985f) else 1f
    val squash = 1f - world.landSquash * 0.9f
    val bob = if (world.moving && !climbing) -kotlin.math.abs(kotlin.math.sin(world.walkAnim * 0.45f)) * 1.2f * scale else 0f
    val lean = if (world.swing > 0f && world.mode == Mode.WALK) world.facing * (world.swing / 0.25f) * 1.5f * scale else 0f
    val flip = if (climbing) ((world.climbAnim * 6f).toInt() % 2 == 1) else world.facing < 0
    if (world.mode == Mode.WALK) {
        drawOval(Color.Black.copy(alpha = 0.3f), Offset(x - 12f * scale, groundY - 2f * scale), Size(24f * scale, 4f * scale))
    }
    val sheet = SpriteSheets.get("hero_${hero.cls.name.lowercase()}") ?: SpriteSheets.get("hero")
    if (sheet != null) {
        val idx = when (sprite) {
            Sprites.heroWalk1 -> 1
            Sprites.heroWalk2 -> 2
            Sprites.heroClimb -> 3
            else -> 0
        }
        drawSheet(sheet, 4, idx, x + lean, groundY + bob, p, flip, alpha)
    } else drawPixels(
        SpriteCache.get("hero|${hero.cls}|${System.identityHashCode(sprite)}|${hair.value}|${body.value}|${pants.value}", sprite) { ch ->
        when (ch) {
            'H' -> hair
            'h' -> hair.lighten(0.35f)
            'G' -> hair.shade(0.6f)
            'S' -> Color(0xFFFFD0A8)
            's' -> Color(0xFFD9A07A)
            'e' -> Color.White
            'E' -> Color(0xFF14142A)
            'B' -> body
            'L' -> body.lighten(0.3f)
            'b' -> body.shade(0.65f)
            'W' -> clsC
            'T' -> Color(0xFF3A2A1A)
            'P' -> pants
            'p' -> pants.shade(0.7f)
            'K' -> Color(0xFF1A1622)
            'k' -> Color(0xFF4A4458)
            'O' -> Color(0xFF0C0A14)
            else -> null
        }
    },
        x + lean, groundY + bob, p, flip, breathe * squash, alpha,
    )
    if (world.mode != Mode.WALK) return
    // weapon / tool
    val f = world.facing
    val handX = x + lean + f * 7f * p
    val handY = groundY + bob - 13f * p
    val gathering = world.targetNode >= 0
    if (gathering) {
        val node = world.map.nodes.getOrNull(world.targetNode)?.let { NODES[it.node] }
        val slot = if (node?.skill == Skill.MINING) Slot.PICK else Slot.SICKLE
        val tc = hero.equip[slot]?.let { item(it) }?.let { Color(it.color) } ?: Color(0xFF9A9AB0)
        val k = (world.swing / 0.3f).coerceIn(0f, 1f)
        val ang = (-100f + 140f * (1f - k)) * PI.toFloat() / 180f
        val ex = handX + f * cos(ang) * 15f * scale
        val ey = handY + sin(ang) * 15f * scale
        drawLine(Color(0xFF8A6A4A), Offset(handX, handY), Offset(ex, ey), 1.8f * scale, StrokeCap.Round)
        drawLine(tc.shade(0.4f), Offset(ex - f * 5f * scale, ey - 3.5f * scale), Offset(ex + f * 5f * scale, ey + 3.5f * scale), 3.4f * scale, StrokeCap.Round)
        drawLine(tc, Offset(ex - f * 4.5f * scale, ey - 3f * scale), Offset(ex + f * 4.5f * scale, ey + 3f * scale), 2.2f * scale, StrokeCap.Round)
        return
    }
    val wc = hero.equip[Slot.WEAPON]?.let { item(it) }?.let { Color(it.color) } ?: Color(0xFFB0B0C0)
    when (hero.cls) {
        Cls.VANGUARD -> {
            val k = (world.swing / 0.25f).coerceIn(0f, 1f)
            val ang = (-75f + 130f * (1f - k)) * PI.toFloat() / 180f
            val len = 22f * scale
            val ex = handX + f * cos(ang) * len
            val ey = handY + sin(ang) * len
            drawLine(Color(0xFF0C0A14), Offset(handX, handY), Offset(ex, ey), 4.6f * scale, StrokeCap.Round)
            drawLine(wc, Offset(handX, handY), Offset(ex, ey), 3f * scale, StrokeCap.Round)
            drawLine(Color.White.copy(alpha = 0.7f), Offset(handX, handY), Offset(ex, ey), 1f * scale, StrokeCap.Round)
            drawLine(Color(0xFF3A2A1A), Offset(handX - f * 2.5f * scale, handY + 1.5f * scale), Offset(handX + f * 2.5f * scale, handY - 1.5f * scale), 2.8f * scale)
        }
        Cls.GUNSLINGER -> {
            val recoil = if (world.swing > 0.15f) -f * 2f * scale else 0f
            val gx = if (f > 0) handX + recoil else handX - 14f * scale + recoil
            drawRect(Color(0xFF0C0A14), Offset(gx - 1f * scale, handY - 3f * scale), Size(16f * scale, 5.5f * scale))
            drawRect(wc, Offset(gx, handY - 2f * scale), Size(14f * scale, 3.5f * scale))
            drawRect(wc.lighten(0.4f), Offset(gx, handY - 2f * scale), Size(14f * scale, 1f * scale))
            drawRect(Color(0xFF2A2C44), Offset(handX + recoil - f * 1f * scale - 1.5f * scale, handY), Size(3.5f * scale, 6f * scale))
        }
        Cls.VOIDMAGE -> {
            val top = Offset(handX + f * 2f * scale, handY - 18f * scale)
            drawLine(Color(0xFF0C0A14), Offset(handX, handY + 9f * scale), top, 3.4f * scale, StrokeCap.Round)
            drawLine(Color(0xFF6A4A8A), Offset(handX, handY + 9f * scale), top, 2f * scale, StrokeCap.Round)
            val glow = if (world.swing > 0f) 1.7f else 1f + 0.12f * sin(t * 4f)
            drawCircle(wc.copy(alpha = 0.25f), 7f * scale * glow, top)
            drawCircle(wc, 3.4f * scale, top)
            drawCircle(Color.White, 1.3f * scale, Offset(top.x - 0.8f * scale, top.y - 0.8f * scale))
        }
    }
}

/** Attack / ability effects, stepped at 30 fps for a crisp pixel-anim look. */
private fun DrawScope.drawFx(f: Fx, sx: Float, sy: Float, scale: Float) {
    val c = Color(f.color)
    val k = ((f.k * f.max * 30f).toInt() / (f.max * 30f)).coerceIn(0f, 1f)
    val fade = (1f - k).coerceIn(0f, 1f)
    when (f.kind) {
        FxKind.SLASH -> {
            // crescent arc sweeping in front of the hero
            val r = f.size * scale
            val start = if (f.dir > 0) -80f else 100f
            val sweep = 140f * (0.35f + 0.65f * k) * (if (f.dir > 0) 1f else -1f)
            drawArc(c.copy(alpha = 0.85f * fade), start, sweep, false, Offset(sx - r, sy - r), Size(r * 2, r * 2), style = Stroke(width = 4f * scale * fade + 1f, cap = StrokeCap.Round))
            drawArc(Color.White.copy(alpha = 0.7f * fade), start, sweep, false, Offset(sx - r * 0.86f, sy - r * 0.86f), Size(r * 1.72f, r * 1.72f), style = Stroke(width = 1.4f * scale))
        }
        FxKind.CLEAVE -> {
            val r = f.size * scale * (0.6f + 0.4f * k)
            drawArc(c.copy(alpha = 0.8f * fade), k * 360f * f.dir, 300f * f.dir, false, Offset(sx - r, sy - r * 0.55f), Size(r * 2, r * 1.1f), style = Stroke(width = 5f * scale * fade + 1f, cap = StrokeCap.Round))
            drawArc(Color.White.copy(alpha = 0.6f * fade), k * 360f * f.dir, 220f * f.dir, false, Offset(sx - r * 0.8f, sy - r * 0.44f), Size(r * 1.6f, r * 0.88f), style = Stroke(width = 1.5f * scale))
        }
        FxKind.MUZZLE -> {
            val r = f.size * scale * (1f - k * 0.5f)
            drawCircle(c.copy(alpha = fade), r * 0.6f, Offset(sx, sy))
            for (a in 0 until 4) {
                val ang = (a * 90f + 45f) * PI.toFloat() / 180f
                drawLine(c.copy(alpha = fade), Offset(sx, sy), Offset(sx + cos(ang) * r, sy + sin(ang) * r), 1.6f * scale)
            }
            drawLine(Color.White.copy(alpha = fade), Offset(sx, sy), Offset(sx + f.dir * r * 1.6f, sy), 2.2f * scale)
        }
        FxKind.CAST -> {
            // rune circle under the mage's feet
            val r = f.size * scale * (0.5f + 0.5f * k)
            drawOval(c.copy(alpha = 0.8f * fade), Offset(sx - r, sy - r * 0.25f), Size(r * 2, r * 0.5f), style = Stroke(width = 1.8f * scale))
            drawOval(c.copy(alpha = 0.5f * fade), Offset(sx - r * 0.6f, sy - r * 0.15f), Size(r * 1.2f, r * 0.3f), style = Stroke(width = 1.2f * scale))
            for (a in 0 until 6) {
                val ang = (a * 60f + k * 120f) * PI.toFloat() / 180f
                drawRect(c.copy(alpha = fade), Offset(sx + cos(ang) * r - 1.2f * scale, sy + sin(ang) * r * 0.25f - 4f * scale * k), Size(2.4f * scale, 2.4f * scale))
            }
        }
        FxKind.RIFT -> {
            val r = f.size * scale * (0.3f + 0.7f * k)
            drawCircle(Color(0xFF14081E).copy(alpha = 0.6f * fade), r * 0.55f, Offset(sx, sy))
            drawCircle(c.copy(alpha = 0.9f * fade), r, Offset(sx, sy), style = Stroke(width = 3f * scale * fade + 1f))
            for (a in 0 until 8) {
                val ang = (a * 45f + k * 90f) * PI.toFloat() / 180f
                drawLine(c.copy(alpha = fade), Offset(sx + cos(ang) * r * 0.5f, sy + sin(ang) * r * 0.5f), Offset(sx + cos(ang) * r * 1.15f, sy + sin(ang) * r * 1.15f), 1.8f * scale)
            }
        }
        FxKind.SPARK -> {
            val r = f.size * scale * (0.4f + k)
            for (a in 0 until 6) {
                val ang = (a * 60f + 15f) * PI.toFloat() / 180f
                drawLine(c.copy(alpha = fade), Offset(sx + cos(ang) * r * 0.3f, sy + sin(ang) * r * 0.3f), Offset(sx + cos(ang) * r, sy + sin(ang) * r), 1.6f * scale)
            }
        }
        FxKind.POOF -> {
            val r = f.size * scale * (0.5f + k)
            for (a in 0 until 5) {
                val ang = (a * 72f) * PI.toFloat() / 180f
                drawCircle(c.lighten(0.5f).copy(alpha = 0.6f * fade), r * 0.45f * (1f - k * 0.5f), Offset(sx + cos(ang) * r * 0.6f, sy + sin(ang) * r * 0.4f - k * 8f * scale))
            }
        }
        FxKind.SPAWN -> {
            val h = 40f * scale * (1f - k)
            drawRect(c.copy(alpha = 0.35f * fade), Offset(sx - f.size * scale * 0.5f, sy - h), Size(f.size * scale, h))
            drawOval(c.copy(alpha = 0.8f * fade), Offset(sx - f.size * scale, sy - 3f * scale), Size(f.size * scale * 2, 6f * scale), style = Stroke(width = 1.5f * scale))
        }
        FxKind.LEVEL -> {
            for (ring in 0 until 3) {
                val kk = ((k * 1.4f) - ring * 0.2f).coerceIn(0f, 1f)
                val r = f.size * scale * kk
                drawOval(c.copy(alpha = (1f - kk) * 0.9f), Offset(sx - r, sy - r * 0.25f - kk * 30f * scale), Size(r * 2, r * 0.5f), style = Stroke(width = 2f * scale))
            }
            for (a in 0 until 8) {
                val ang = (a * 45f) * PI.toFloat() / 180f
                drawRect(c.copy(alpha = fade), Offset(sx + cos(ang) * 14f * scale, sy - k * 50f * scale - sin(ang) * 6f * scale), Size(2.5f * scale, 2.5f * scale))
            }
        }
        FxKind.DUST -> {
            for (side in intArrayOf(-1, 1)) {
                drawCircle(c.copy(alpha = 0.5f * fade), (2f + 3f * k) * scale, Offset(sx + side * (4f + 12f * k) * scale, sy - 2f * scale))
            }
        }
        FxKind.SLAM -> {
            val r = f.size * scale * k
            drawOval(c.copy(alpha = 0.7f * fade), Offset(sx - r, sy - r * 0.12f), Size(r * 2, r * 0.24f), style = Stroke(width = 4f * scale))
        }
        FxKind.AURA -> {
            val pulse = ((f.max - f.life) * 3f) % 1f
            val r = f.size * scale * (0.8f + 0.2f * pulse)
            val a = if (f.life < 1f) f.life else 1f
            drawOval(c.copy(alpha = 0.55f * a), Offset(sx - r, sy - r * 0.22f), Size(r * 2, r * 0.44f), style = Stroke(width = 2f * scale))
            for (i in 0 until 4) {
                val ph = ((f.max - f.life) * 0.9f + i / 4f) % 1f
                drawRect(c.copy(alpha = (1f - ph) * a), Offset(sx + (i - 1.5f) * 8f * scale, sy - ph * 46f * scale), Size(2f * scale, 2f * scale))
            }
        }
        FxKind.BEAM -> {
            val len = f.size * scale
            drawLine(c.copy(alpha = fade), Offset(sx, sy), Offset(sx + f.dir * len, sy), (5f * fade + 1f) * scale, StrokeCap.Round)
            drawLine(Color.White.copy(alpha = fade), Offset(sx, sy), Offset(sx + f.dir * len, sy), 1.4f * scale, StrokeCap.Round)
        }
        FxKind.METEOR -> {
            if (k < 0.45f) {
                val kk = k / 0.45f
                val mx = sx - f.dir * 60f * scale * (1f - kk)
                val my = sy - 160f * scale * (1f - kk)
                drawLine(c.copy(alpha = 0.5f), Offset(mx + f.dir * -30f * scale, my - 40f * scale), Offset(mx, my), 6f * scale, StrokeCap.Round)
                drawCircle(Color(0xFF0C0A14), 9f * scale, Offset(mx, my))
                drawCircle(c, 7.5f * scale, Offset(mx, my))
                drawCircle(Color(0xFFFFF0A0), 3.5f * scale, Offset(mx, my))
            } else {
                val kk = (k - 0.45f) / 0.55f
                val r = f.size * scale * kk
                drawCircle(c.copy(alpha = 0.35f * (1f - kk)), r, Offset(sx, sy - 10f * scale))
                drawOval(c.copy(alpha = 1f - kk), Offset(sx - r, sy - r * 0.18f), Size(r * 2, r * 0.36f), style = Stroke(width = 4f * scale))
            }
        }
        FxKind.SHOCKWAVE -> {
            val reach = f.size * k
            var d = 10f
            while (d < reach) {
                val h = (14f + 6f * kotlin.math.sin(d * 0.2f)) * scale * (1f - k * 0.6f)
                val px = sx + f.dir * d * scale
                drawRect(c.copy(alpha = fade), Offset(px - 2.5f * scale, sy - h), Size(5f * scale, h))
                drawRect(Color.White.copy(alpha = 0.6f * fade), Offset(px - 1f * scale, sy - h), Size(1.5f * scale, h))
                d += 22f
            }
        }
    }
}

private fun DrawScope.caveCeiling(cam: Float, camY: Float, scale: Float, w: Float, h: Float, rock: Color, glow: Color, t: Float) {
    // dark rock ceiling with hanging stalactites (parallax), plus glowing crystals
    val top = -camY * scale * 0.3f
    drawRect(rock.shade(0.6f), Offset(0f, 0f), Size(w, (26f * scale + top).coerceAtLeast(0f)))
    val spacing = 46f
    var wx = kotlin.math.floor(cam * 0.6f / spacing) * spacing
    while ((wx - cam * 0.6f) * scale < w + spacing * scale) {
        val x = (wx - cam * 0.6f) * scale
        val seed = ((wx / spacing).toInt() * 7919) and 0xFFFF
        val len = (14f + (seed % 30)) * scale
        val wd = (8f + (seed % 9)) * scale
        val path = Path().apply {
            moveTo(x - wd / 2f, top + 24f * scale)
            lineTo(x + wd / 2f, top + 24f * scale)
            lineTo(x, top + 24f * scale + len)
            close()
        }
        drawPath(path, rock.shade(0.6f))
        if (seed % 5 == 0) {
            val a = 0.5f + 0.3f * sin(t * 2f + seed)
            drawCircle(glow.copy(alpha = 0.25f * a), 7f * scale, Offset(x, top + 24f * scale + len * 0.7f))
            drawRect(glow.copy(alpha = a), Offset(x - 1.5f * scale, top + 24f * scale + len * 0.55f), Size(3f * scale, 4f * scale))
        }
        wx += spacing
    }
}

/** Draws frame [index] of a horizontal sprite sheet with crisp scaling, bottom-centred at (cx, bottom). */
private fun DrawScope.drawSheet(img: ImageBitmap, frames: Int, index: Int, cx: Float, bottom: Float, p: Float, flip: Boolean, alpha: Float) {
    val fw = img.width / frames
    val fh = img.height
    val dw = (fw * p).toInt()
    val dh = (fh * p).toInt()
    val left = (cx - dw / 2f).toInt()
    val top = (bottom - dh).toInt()
    val draw: DrawScope.() -> Unit = {
        drawImage(
            img,
            srcOffset = IntOffset(fw * index.coerceIn(0, frames - 1), 0),
            srcSize = IntSize(fw, fh),
            dstOffset = IntOffset(left, top),
            dstSize = IntSize(dw, dh),
            alpha = alpha,
            filterQuality = FilterQuality.None,
        )
    }
    if (flip) scale(-1f, 1f, Offset(cx, bottom)) { draw() } else draw()
}
