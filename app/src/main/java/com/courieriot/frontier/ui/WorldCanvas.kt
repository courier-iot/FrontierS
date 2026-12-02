package com.courieriot.frontier.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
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
import com.courieriot.frontier.game.Mob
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
                detectTapGestures { o ->
                    val w = vm.game.world
                    val scale = size.height / VIEW_H
                    val base = size.height * BASE
                    vm.tapWorld(w.camX + o.x / scale, (base - o.y) / scale + w.camY)
                }
            },
    ) {
        @Suppress("UNUSED_VARIABLE")
        val tick = vm.frame
        val world = vm.game.world
        val hero = vm.game.hero ?: return@Canvas
        drawWorld(world, hero, stars, pens)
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
    for (s in stars) {
        val x = ((s.x * w * 1.6f - cam * scale * 0.05f) % (w * 1.6f) + w * 1.6f) % (w * 1.6f)
        if (x > w) continue
        val a = 0.45f + 0.45f * sin(t * 1.5f + s.tw)
        drawCircle(Color.White.copy(alpha = a), s.r * scale * 0.5f, Offset(x, s.y * h * 0.75f))
    }
    // planet
    val pc = Color(map.planet)
    val pcx = w * 0.78f - cam * scale * 0.03f
    val pcy = h * 0.22f + camY * scale * 0.08f
    drawCircle(pc.copy(alpha = 0.15f), 34f * scale, Offset(pcx, pcy))
    drawCircle(pc.shade(0.75f), 22f * scale, Offset(pcx, pcy))
    drawCircle(pc, 18f * scale, Offset(pcx - 3f * scale, pcy - 3f * scale))
    drawLine(pc.copy(alpha = 0.6f), Offset(pcx - 36f * scale, pcy + 6f * scale), Offset(pcx + 36f * scale, pcy - 6f * scale), 2.2f * scale, StrokeCap.Round)

    // ---- hills ----
    hills(cam, scale, groundY, w, 0.2f, 70f, Color(map.hillFar), 0.011f)
    hills(cam, scale, groundY, w, 0.5f, 38f, Color(map.hillNear), 0.019f)

    // ---- ground ----
    drawRect(Color(map.ground), Offset(0f, groundY), Size(w, h - groundY))
    drawRect(Color(map.groundTop), Offset(0f, groundY), Size(w, 3f * scale))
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
    if (world.hasPortal(-1)) portal(pens, sx(world.portalX(-1)), groundY, scale, t, 0xFF4DFFA6, MAPS[idx - 1].name)
    if (world.hasPortal(1)) {
        val ok = world.portalOpen(idx + 1)
        portal(pens, sx(world.portalX(1)), groundY, scale, t, if (ok) 0xFF4DFFA6 else 0xFFFF4D6D, MAPS[idx + 1].name)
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
        drawRect(Color(map.ground), Offset(x1, top), Size(x2 - x1, 8f * scale))
        drawRect(Color(map.groundTop), Offset(x1, top), Size(x2 - x1, 2.5f * scale))
        drawRect(Color.Black.copy(alpha = 0.25f), Offset(x1, top + 6f * scale), Size(x2 - x1, 2f * scale))
        var bx = x1 + 6f * scale
        while (bx < x2 - 6f * scale) {
            drawRect(Color(map.ground).shade(0.7f), Offset(bx, top + 8f * scale), Size(3f * scale, 5f * scale))
            bx += 42f * scale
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
        val p = 2.6f * scale
        val wob = if (world.targetNode == i && world.swing > 0f) sin(world.swing * 40f) * 1.5f * scale else 0f
        if (n.skill == Skill.MINING) {
            drawSprite(Sprites.rock, x + wob, ny, p, false) { ch ->
                when (ch) {
                    'G' -> c
                    'R' -> Color(0xFF5A5470)
                    'r' -> Color(0xFF3A3650)
                    else -> null
                }
            }
        } else {
            drawSprite(Sprites.plant, x + wob, ny, p, false) { ch ->
                when (ch) {
                    'P' -> c
                    'W' -> Color.White
                    'g' -> Color(0xFF3F8F4A)
                    'l' -> Color(0xFF5FCF5A)
                    else -> null
                }
            }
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
        if (!m.alive) continue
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
        if (m.hp < m.def.hp && !m.def.boss) {
            val top = sy(m.y) - mobHeight(m) * scale - 4f * scale
            val bw = 26f * scale * m.def.size
            drawRect(Color.Black.copy(alpha = 0.6f), Offset(x - bw / 2, top), Size(bw, 2.5f * scale))
            drawRect(Color(0xFFFF4D6D), Offset(x - bw / 2, top), Size(bw * (m.hp / m.def.hp).toFloat().coerceIn(0f, 1f), 2.5f * scale))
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

    // ---- loot ----
    for (l in world.loots) {
        val c = Color(l.color)
        drawRect(c, Offset(sx(l.x) - 2f * scale, sy(l.y) - 2f * scale), Size(4f * scale, 4f * scale))
        drawRect(Color.White.copy(alpha = 0.7f), Offset(sx(l.x) - 2f * scale, sy(l.y) - 2f * scale), Size(1.5f * scale, 1.5f * scale))
    }

    // ---- floating text ----
    for (ft in world.texts) {
        val a = (ft.life / 0.4f).coerceIn(0f, 1f)
        val col = (ft.color and 0x00FFFFFFL) or ((a * 255).toLong() shl 24)
        label(pens, ft.text, sx(ft.x), sy(ft.y), (if (ft.big) 10f else 7.5f) * scale, col)
    }

    // ---- boss bar ----
    if (q != null && q.alive) {
        val bw = w * 0.7f
        val bx = (w - bw) / 2f
        val by = 14f * scale
        label(pens, "HIVE QUEEN  ${fmt(q.hp)} / ${fmt(q.def.hp)}", w / 2f, by - 3f * scale, 7f * scale, 0xFFFF5BE1)
        drawRect(Color.Black.copy(alpha = 0.6f), Offset(bx, by), Size(bw, 5f * scale))
        drawRect(Color(0xFFFF5BE1), Offset(bx, by), Size(bw * (q.hp / q.def.hp).toFloat().coerceIn(0f, 1f), 5f * scale))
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
    }
    label(pens, kind.label, x, top - 12f * scale, 7.5f * scale, accent.toArgb().toLong())
}

private fun mobHeight(m: Mob): Float {
    val s = when (m.def.shape) {
        Shape.BUG -> Sprites.bug
        Shape.SLUG -> Sprites.slug
        Shape.BAT -> Sprites.batUp
        Shape.LIZARD -> Sprites.lizard
        Shape.QUEEN -> Sprites.queen
    }
    return s.h * 2.4f * m.def.size
}

private fun DrawScope.drawMob(m: Mob, x: Float, bottom: Float, scale: Float) {
    val frame = ((m.anim * 4f).toInt() % 2) == 0
    val s = when (m.def.shape) {
        Shape.BUG -> if (frame) Sprites.bug else Sprites.bug2
        Shape.SLUG -> if (frame) Sprites.slug else Sprites.slug2
        Shape.BAT -> if (((m.anim * 7f).toInt() % 2) == 0) Sprites.batUp else Sprites.batDown
        Shape.LIZARD -> if (frame) Sprites.lizard else Sprites.lizard2
        Shape.QUEEN -> Sprites.queen
    }
    val main = if (m.flash > 0f) Color.White else Color(m.def.color)
    val dark = main.shade(0.55f)
    val accent = if (m.def.boss) Color(0xFFFFD25A) else main.shade(0.8f)
    // shadow
    if (m.def.flying) {
        drawOval(Color.Black.copy(alpha = 0.25f), Offset(x - 10f * scale, bottom + (m.y - m.floor) * scale - 2f * scale), Size(20f * scale, 4f * scale))
    }
    drawSprite(s, x, bottom, 2.4f * scale * m.def.size, m.dir < 0) { ch ->
        when (ch) {
            'M' -> main
            'd' -> dark
            'a' -> accent
            'E' -> if (m.aggro) Color(0xFFFF4D6D) else Color.White
            else -> null
        }
    }
}

private fun DrawScope.drawHero(world: World, hero: Hero, x: Float, groundY: Float, scale: Float) {
    val p = 2.5f * scale
    val helmet = hero.equip[Slot.HELMET]?.let { item(it) }
    val armor = hero.equip[Slot.ARMOR]?.let { item(it) }
    val clsC = Color(hero.cls.color)
    val hair = helmet?.let { Color(it.color) } ?: Color(0xFF6A3A2A)
    val body = armor?.let { Color(it.color).shade(0.85f) } ?: clsC.shade(0.8f)
    val alpha = if (world.dead > 0f) 0.35f else 1f
    val climbing = world.mode == Mode.CLIMB
    val frameB = if (climbing) ((world.climbAnim * 6f).toInt() % 2 == 1)
    else world.moving && ((world.walkAnim / 11f).toInt() % 2 == 1)
    val bob = when {
        world.landSquash > 0f -> world.landSquash * 10f * scale
        world.moving && !climbing -> -kotlin.math.abs(sin(world.walkAnim * 0.29f)) * 1.4f * scale
        else -> 0f
    }
    val flip = if (climbing) ((world.climbAnim * 3f).toInt() % 2 == 1) else world.facing < 0
    if (world.mode == Mode.WALK) {
        drawOval(Color.Black.copy(alpha = 0.3f), Offset(x - 12f * scale, groundY - 2f * scale), Size(24f * scale, 4f * scale))
    }
    drawSprite(if (frameB) Sprites.heroB else Sprites.heroA, x, groundY + bob, p, flip) { ch ->
        val c = when (ch) {
            'H' -> hair
            'S' -> Color(0xFFFFD0A8)
            'E' -> Color(0xFF14142A)
            'B' -> body
            'b' -> body.shade(0.7f)
            'W' -> clsC
            'L' -> Color(0xFF2A2C44)
            'K' -> Color(0xFF14141E)
            else -> null
        }
        c?.copy(alpha = alpha)
    }
    if (world.mode != Mode.WALK) return
    // weapon / tool
    val f = world.facing
    val handX = x + f * 3.5f * p
    val handY = groundY - 6f * p
    val gathering = world.targetNode >= 0
    if (gathering) {
        val node = world.map.nodes.getOrNull(world.targetNode)?.let { NODES[it.node] }
        val slot = if (node?.skill == Skill.MINING) Slot.PICK else Slot.SICKLE
        val tc = hero.equip[slot]?.let { item(it) }?.let { Color(it.color) } ?: Color(0xFF9A9AB0)
        val k = (world.swing / 0.3f).coerceIn(0f, 1f)
        val ang = (-100f + 140f * (1f - k)) * PI.toFloat() / 180f
        val ex = handX + f * cos(ang) * 14f * scale
        val ey = handY + sin(ang) * 14f * scale
        drawLine(Color(0xFF8A6A4A), Offset(handX, handY), Offset(ex, ey), 1.6f * scale, StrokeCap.Round)
        drawLine(tc, Offset(ex - f * 4f * scale, ey - 3f * scale), Offset(ex + f * 4f * scale, ey + 3f * scale), 2.4f * scale, StrokeCap.Round)
        return
    }
    val wc = hero.equip[Slot.WEAPON]?.let { item(it) }?.let { Color(it.color) } ?: Color(0xFFB0B0C0)
    when (hero.cls) {
        Cls.VANGUARD -> {
            val k = (world.swing / 0.25f).coerceIn(0f, 1f)
            val ang = (-70f + 120f * (1f - k)) * PI.toFloat() / 180f
            val len = 20f * scale
            val ex = handX + f * cos(ang) * len
            val ey = handY + sin(ang) * len
            drawLine(wc, Offset(handX, handY), Offset(ex, ey), 3f * scale, StrokeCap.Round)
            drawLine(Color.White.copy(alpha = 0.7f), Offset(handX, handY), Offset(ex, ey), 1f * scale, StrokeCap.Round)
            drawLine(Color(0xFF3A2A1A), Offset(handX - f * 2f * scale, handY + 1f * scale), Offset(handX + f * 2f * scale, handY - 1f * scale), 2.5f * scale)
        }
        Cls.GUNSLINGER -> {
            drawRect(wc, Offset(if (f > 0) handX else handX - 12f * scale, handY - 2f * scale), Size(12f * scale, 3.5f * scale))
            drawRect(Color(0xFF2A2C44), Offset(handX - f * 1f * scale - 1.5f * scale, handY), Size(3f * scale, 5f * scale))
            if (world.swing > 0.12f) {
                drawCircle(Color(0xFFFFF0A0), 4f * scale, Offset(handX + f * 14f * scale, handY - 0.5f * scale))
            }
        }
        Cls.VOIDMAGE -> {
            val top = Offset(handX + f * 2f * scale, handY - 16f * scale)
            drawLine(Color(0xFF6A4A8A), Offset(handX, handY + 8f * scale), top, 2f * scale, StrokeCap.Round)
            val glow = if (world.swing > 0f) 1.6f else 1f
            drawCircle(wc.copy(alpha = 0.3f), 6f * scale * glow, top)
            drawCircle(wc, 3f * scale, top)
        }
    }
}
