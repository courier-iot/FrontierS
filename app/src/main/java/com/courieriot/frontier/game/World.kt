package com.courieriot.frontier.game

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

enum class Mode { WALK, CLIMB, AIR }

sealed class Step {
    data class Walk(val x: Float) : Step()
    data class Climb(val rope: Int, val up: Boolean) : Step()
    data class Drop(val x: Float) : Step()
}

class Mob(val uid: Int, val def: MonsterDef, var x: Float, var plat: Int, var floor: Float) {
    var hp = def.hp
    var dir = if (Random.nextBoolean()) 1f else -1f
    var wander = Random.nextFloat() * 2f + 0.5f
    var resting = false
    var atkCd = 1.2f
    var flash = 0f
    var alive = true
    var respawn = 0f
    var aggro = false
    var anim = Random.nextFloat() * 10f
    /** Knockback timer: > 0 right after being hit. */
    var knock = 0f
    var spawnT = 0.4f

    val y: Float get() = floor + if (def.flying) 34f + sin(anim * 3f) * 6f else 0f
    val height: Float get() = 22f * def.size
}

class Proj(
    var x: Float,
    var y: Float,
    val target: Int,
    val dmg: Double,
    val crit: Boolean,
    val color: Long,
    val aoe: Float,
    val speed: Float,
)

class FText(var x: Float, var y: Float, val text: String, val color: Long, var life: Float = 1.1f, val big: Boolean = false, val dmg: Boolean = false)

/** A line in the loot log. */
class LootLine(val id: String, var qty: Int, val name: String, val color: Long, var age: Float = 0f)
class LootFx(var x: Float, var y: Float, val color: Long, var t: Float = 0f)
class Burst(val x: Float, val y: Float, val radius: Float, val color: Long, var life: Float, val max: Float = life)

/** Attack / ability animation drawn around the hero or a target. */
enum class FxKind { SLASH, CLEAVE, MUZZLE, CAST, RIFT, SPARK, POOF, SPAWN, LEVEL, DUST, SLAM, AURA, BEAM, METEOR, SHOCKWAVE }

class Fx(
    val kind: FxKind,
    var x: Float,
    var y: Float,
    val dir: Float,
    val color: Long,
    val size: Float,
    val max: Float,
) {
    var life = max
    /** 0 → 1 over the effect's lifetime. */
    val k: Float get() = 1f - (life / max).coerceIn(0f, 1f)
}

class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    val color: Long,
    val size: Float,
    val gravity: Float = 0f,
    val floor: Float = -9999f,
) {
    val max = life
}

/** Loot lying on a platform, Idleon style. */
class GroundItem(
    var x: Float,
    var y: Float,
    val floor: Float,
    val plat: Int,
    val id: String,
    val qty: Int,
    val color: Long,
    val src: String? = null,
) {
    var vx = Random.nextFloat() * 70f - 35f
    var vy = 110f + Random.nextFloat() * 50f
    var age = 0f
    var landed = false
}

const val CREDITS_ID = "_credits"
private const val ACCEL = 1100f
private const val DECEL = 950f
private const val CLIMB_SPEED = 95f
private const val GRAVITY = 900f
private const val AUTO_LOOT_AFTER = 5f

class World(private val game: Game) {
    var mapIdx = TOWN
        private set
    val map: MapDef get() = MAPS[mapIdx]

    val mobs = ArrayList<Mob>()
    val projs = ArrayList<Proj>()
    val texts = ArrayList<FText>()
    val loots = ArrayList<LootFx>()
    val bursts = ArrayList<Burst>()
    val items = ArrayList<GroundItem>()
    val fx = ArrayList<Fx>()
    val parts = ArrayList<Particle>()
    val lootLog = ArrayList<LootLine>()

    // ---- skills & buffs ----
    val skillCd = HashMap<String, Float>()
    val buffs = HashMap<String, Float>()
    private val buffAmt = HashMap<String, Double>()
    private var markedUid = -1
    private var fullToastCd = 0f

    /** Screen shake (seconds left, strength in world units). */
    var shake = 0f
    var shakePower = 0f

    fun buff(key: String): Double = if ((buffs[key] ?: 0f) > 0f) buffAmt[key] ?: 0.0 else 0.0
    fun cdLeft(s: ActiveSkill): Float = skillCd[s.id] ?: 0f

    // ---- hero body ----
    var px = 80f
    var py = 0f
    var vx = 0f
    private var vy = 0f
    var plat = 0
    var rope = -1
    var mode = Mode.WALK
    var facing = 1f
    private var dropFrom = 0f
    var landSquash = 0f
    var moving = false
    var walkAnim = 0f
    var climbAnim = 0f
    private var dustAcc = 0f

    // ---- navigation ----
    val path = ArrayDeque<Step>()
    private var pathPlat = -1
    private var pathX = 0f
    private var repathT = 0f

    // ---- goals ----
    var targetMob = -1
    var targetNode = -1
    var targetStation: StationKind? = null
    var targetPortal = 0
    var targetItem: GroundItem? = null
    private var movePlat = -1
    private var moveX = 0f
    var manualHold = 0f
    var tapMarkX = 0f
    var tapMarkY = 0f
    var tapMarkT = 0f

    // ---- combat ----
    var atkCd = 0f
    var swing = 0f
    var gatherCd = 0f
    var nodeProgress = DoubleArray(0)
    var hp = 1.0
    var dead = 0f
    var gelCd = 0f
    var time = 0f
    private var nextUid = 1
    private var autoT = 0f

    // ---- camera (world units), view size reported by the renderer ----
    var camX = 0f
    var camY = 0f
    var viewW = 500f
    var viewH = 240f
    private var camSnap = true

    // ---- boss ----
    var slamT = 0f
    var slamWarn = 0f
    var spawnT = 0f
    var bossDown = false
    val slamRange = 320f

    // ---- cached stats ----
    private var dCache: Derived? = null
    private var dT = 0f
    val derived: Derived?
        get() = dCache ?: game.hero?.derived()?.also { dCache = it }

    fun invalidateStats() { dCache = null }

    val queen: Mob? get() = mobs.firstOrNull { it.def.boss }

    fun platY(i: Int): Float = map.all.getOrNull(i)?.y ?: 0f

    fun portalX(dir: Int): Float = if (dir < 0) PORTAL_INSET else map.width - PORTAL_INSET
    fun portalDest(dir: Int): Int = if (dir < 0) map.left else map.right
    fun hasPortal(dir: Int): Boolean = portalDest(dir) >= 0
    fun portalOpen(i: Int): Boolean = game.canTravel(i)
    fun knowsMap(i: Int): Boolean = i in game.acc.seenMaps

    // =================================================================
    //  map setup
    // =================================================================

    fun enter(idx: Int, x: Float? = null, onPlat: Int = 0) {
        // anything still lying around gets scooped up so nothing is lost
        items.toList().forEach { collect(it, fx = false, force = true) }
        mapIdx = idx
        mobs.clear(); projs.clear(); loots.clear(); bursts.clear(); texts.clear(); items.clear(); fx.clear(); parts.clear()
        game.acc.seenMaps.add(idx)
        plat = onPlat.coerceIn(0, map.all.size - 1)
        val p = map.all[plat]
        px = (x ?: 90f).coerceIn(p.x1 + 6f, p.x2 - 6f)
        py = p.y
        vx = 0f; vy = 0f; mode = Mode.WALK; rope = -1
        clearGoals()
        nodeProgress = DoubleArray(map.nodes.size)
        dead = 0f
        camSnap = true
        game.hero?.map = idx
        if (map.boss) {
            bossDown = false
            slamT = 6f; slamWarn = 0f; spawnT = 10f
            mobs.add(Mob(nextUid++, MONSTERS.getValue("hive_queen"), map.width * 0.5f, 0, 0f).also { it.aggro = true })
        } else {
            val count = if (map.mobs.isEmpty()) 0 else map.maxMobs + game.acc.up("spawn")
            repeat(count) { spawnMob(mobFor(it)) }
        }
    }

    private fun mobFor(i: Int): MonsterDef = MONSTERS.getValue(map.mobs[i % map.mobs.size])

    private fun spawnMob(def: MonsterDef, at: Float? = null, onPlat: Int? = null) {
        val all = map.all
        val pi = onPlat ?: run {
            val total = all.sumOf { (it.x2 - it.x1 - 80f).coerceAtLeast(0f).toDouble() }
            var r = Random.nextDouble() * total
            var chosen = 0
            for (i in all.indices) {
                r -= (all[i].x2 - all[i].x1 - 80f).coerceAtLeast(0f)
                if (r <= 0) { chosen = i; break }
            }
            chosen
        }
        val p = all[pi]
        var x = at ?: (p.x1 + 40f + Random.nextFloat() * (p.x2 - p.x1 - 80f))
        if (at == null && pi == plat) {
            repeat(6) {
                if (abs(x - px) > 160f) return@repeat
                x = p.x1 + 40f + Random.nextFloat() * (p.x2 - p.x1 - 80f)
            }
        }
        mobs.add(Mob(nextUid++, def, x.coerceIn(p.x1 + 14f, p.x2 - 14f), pi, p.y))
    }

    // =================================================================
    //  geometry & pathfinding
    // =================================================================

    /** Highest platform strictly below height [y] that covers [x]. Ground if none. */
    fun highestBelow(x: Float, y: Float): Int {
        var best = 0
        var bestY = -1f
        map.all.forEachIndexed { i, p ->
            if (p.y < y - 1f && x >= p.x1 && x <= p.x2 && p.y > bestY) { best = i; bestY = p.y }
        }
        return best
    }

    /** Platform a tap at (x, y) most likely means: the highest one at or just under the finger. */
    fun platformAt(x: Float, y: Float): Int {
        var best = 0
        var bestY = -1f
        map.all.forEachIndexed { i, p ->
            if (x >= p.x1 - 10f && x <= p.x2 + 10f && p.y <= y + 14f && p.y > bestY) { best = i; bestY = p.y }
        }
        return best
    }

    private class Edge(val from: Int, val to: Int, val x: Float, val rope: Int, val up: Boolean)

    fun findPath(fromPlat: Int, toPlat: Int, toX: Float): List<Step> {
        val all = map.all
        val tx = toX.coerceIn(all[toPlat].x1 + 4f, all[toPlat].x2 - 4f)
        if (fromPlat == toPlat) return listOf(Step.Walk(tx))
        val prev = arrayOfNulls<Edge>(all.size)
        val seen = BooleanArray(all.size)
        seen[fromPlat] = true
        val queue = ArrayDeque<Int>()
        queue.add(fromPlat)
        while (queue.isNotEmpty()) {
            val p = queue.removeFirst()
            if (p == toPlat) break
            val edges = ArrayList<Edge>()
            map.ropes.forEachIndexed { ri, r ->
                if (r.bottom == p) edges.add(Edge(p, r.top, r.x, ri, true))
                if (r.top == p) edges.add(Edge(p, r.bottom, r.x, ri, false))
            }
            if (p != 0) {
                val pp = all[p]
                for (qi in all.indices) {
                    val o = all[qi]
                    if (qi == p || o.y >= pp.y) continue
                    val lo = max(pp.x1, o.x1) + 10f
                    val hi = min(pp.x2, o.x2) - 10f
                    if (lo > hi) continue
                    val dx = tx.coerceIn(lo, hi)
                    edges.add(Edge(p, highestBelow(dx, pp.y), dx, -1, false))
                }
            }
            for (e in edges) {
                if (!seen[e.to]) {
                    seen[e.to] = true
                    prev[e.to] = e
                    queue.add(e.to)
                }
            }
        }
        if (!seen[toPlat]) return emptyList()
        val chain = ArrayList<Edge>()
        var c = toPlat
        while (c != fromPlat) {
            val e = prev[c] ?: return emptyList()
            chain.add(0, e)
            c = e.from
        }
        val steps = ArrayList<Step>()
        for (e in chain) {
            steps.add(Step.Walk(e.x))
            steps.add(if (e.rope >= 0) Step.Climb(e.rope, e.up) else Step.Drop(e.x))
        }
        steps.add(Step.Walk(tx))
        return steps
    }

    // =================================================================
    //  input
    // =================================================================

    /** Hold-to-walk: called every frame while a finger is held down. */
    fun hold(wx: Float, wy: Float) {
        if (dead > 0f) return
        targetMob = -1; targetNode = -1; targetStation = null; targetPortal = 0; targetItem = null
        val p = platformAt(wx, wy)
        movePlat = p
        moveX = wx.coerceIn(map.all[p].x1 + 4f, map.all[p].x2 - 4f)
        manualHold = 2.5f
    }

    fun clearGoals() {
        targetMob = -1; targetNode = -1; targetStation = null; targetPortal = 0; targetItem = null
        movePlat = -1
        path.clear(); pathPlat = -1
    }

    fun tap(wx: Float, wy: Float) {
        if (dead > 0f) return
        // portals win over anything standing in front of them
        for (dir in intArrayOf(-1, 1)) {
            if (hasPortal(dir) && abs(portalX(dir) - wx) < 26f && wy < 70f) {
                clearGoals(); targetPortal = dir; return
            }
        }
        // monsters
        var hitMob: Mob? = null
        var bestD = Float.MAX_VALUE
        for (m in mobs) {
            if (!m.alive) continue
            val half = 14f * m.def.size + 12f
            if (abs(m.x - wx) < half && wy > m.y - 12f && wy < m.y + m.height + 16f) {
                val d = abs(m.x - wx) + abs(m.y + m.height / 2f - wy)
                if (d < bestD) { bestD = d; hitMob = m }
            }
        }
        if (hitMob != null) {
            clearGoals(); targetMob = hitMob.uid; return
        }
        // loot on the ground
        items.firstOrNull { it.landed && abs(it.x - wx) < 16f && abs(it.y - wy) < 18f }?.let {
            clearGoals(); targetItem = it; return
        }
        // gathering nodes
        map.nodes.forEachIndexed { i, s ->
            val y0 = platY(s.plat)
            if (abs(s.x - wx) < 30f && wy > y0 - 8f && wy < y0 + 56f) {
                clearGoals(); targetNode = i; return
            }
        }
        // stations
        for (st in map.stations) {
            if (abs(st.x - wx) < 50f && wy < 100f) {
                clearGoals(); targetStation = st.kind; return
            }
        }
        // plain move
        clearGoals()
        movePlat = platformAt(wx, wy)
        val p = map.all[movePlat]
        moveX = wx.coerceIn(p.x1 + 4f, p.x2 - 4f)
        manualHold = 2.5f
        tapMarkX = moveX; tapMarkY = p.y; tapMarkT = 0.6f
    }

    // =================================================================
    //  simulation
    // =================================================================

    fun step(dt: Float) {
        val h = game.hero ?: return
        dT -= dt
        if (dCache == null || game.dirty || dT <= 0f) {
            dCache = h.derived(); dT = 1f
        }
        val d = dCache!!
        time += dt
        tapMarkT = max(0f, tapMarkT - dt)
        landSquash = max(0f, landSquash - dt)
        if (hp > d.maxHp) hp = d.maxHp

        updateFx(dt)
        updateItems(dt)

        if (dead > 0f) {
            dead -= dt
            moving = false
            if (dead <= 0f) {
                hp = d.maxHp
                px = 80f; py = 0f; plat = 0; mode = Mode.WALK; vx = 0f; rope = -1
                text(px, 60f, "BACK ON YOUR FEET", 0xFF4DFFA6)
            }
            updateMobs(dt, d)
            updateCamera(dt)
            return
        }

        hp = min(d.maxHp, hp + d.maxHp * d.regen * dt)
        gelCd -= dt
        manualHold -= dt
        if (game.acc.autoGel && hp < d.maxHp * 0.35 && gelCd <= 0f) useGel(d)

        if (targetMob >= 0 && mobs.none { it.uid == targetMob && it.alive }) targetMob = -1
        targetItem?.let { if (!items.contains(it)) targetItem = null }

        val idle = targetMob < 0 && targetNode < 0 && targetStation == null && targetPortal == 0 &&
            targetItem == null && movePlat < 0
        autoT -= dt
        if (idle && game.acc.autoFight && manualHold <= 0f && autoT <= 0f) {
            autoT = 0.25f
            pickAutoTarget()
        }

        atkCd -= dt
        swing = max(0f, swing - dt)
        moving = false
        repathT -= dt

        // --- figure out where we want to be ---
        var destPlat = -1
        var destX = 0f
        var arrived = false
        val m = if (targetMob >= 0) mobs.firstOrNull { it.uid == targetMob } else null
        when {
            m != null -> {
                val reach = h.cls.range + 10f * m.def.size
                val ranged = h.cls != Cls.VANGUARD
                val sameLevel = m.plat == plat || (ranged && mode == Mode.WALK && abs(m.floor - py) < 60f)
                val dx = m.x - px
                if (mode == Mode.WALK && sameLevel && abs(dx) <= reach) {
                    arrived = true
                    path.clear(); pathPlat = -1
                    facing = if (dx >= 0) 1f else -1f
                    if (game.acc.autoFight && game.autoSkills) autoCast(h, d)
                    if (atkCd <= 0f) attack(h, d, m)
                } else {
                    destPlat = m.plat
                    val side = if (m.plat == plat) sign(px - m.x).let { if (it == 0f) -1f else it } else -1f
                    destX = m.x + side * (reach - 10f)
                }
            }
            targetNode >= 0 && targetNode < map.nodes.size -> {
                val spot = map.nodes[targetNode]
                destPlat = spot.plat; destX = spot.x - 28f
                if (mode == Mode.WALK && plat == spot.plat && abs(px - destX) < 3f) {
                    arrived = true
                    facing = 1f
                    path.clear(); pathPlat = -1
                    gather(h, d, dt)
                }
            }
            targetStation != null -> {
                val st = map.stations.first { it.kind == targetStation }
                destPlat = 0; destX = st.x
                if (mode == Mode.WALK && plat == 0 && abs(px - st.x) < 6f) {
                    game.openStation = targetStation
                    targetStation = null
                }
            }
            targetPortal != 0 -> {
                destPlat = 0; destX = portalX(targetPortal)
                if (mode == Mode.WALK && plat == 0 && abs(px - destX) < 6f) {
                    val dir = targetPortal
                    targetPortal = 0
                    usePortal(dir)
                    updateCamera(dt)
                    return
                }
            }
            targetItem != null -> {
                val g = targetItem!!
                destPlat = g.plat; destX = g.x
            }
            movePlat >= 0 -> {
                destPlat = movePlat; destX = moveX
                if (mode == Mode.WALK && plat == movePlat && abs(px - moveX) < 2f && abs(vx) < 25f) movePlat = -1
            }
        }

        // --- never get stranded on a rope: finish the climb to the nearest end first ---
        if (mode == Mode.CLIMB && path.firstOrNull() !is Step.Climb && rope >= 0) {
            val r = map.ropes[rope]
            val up = (platY(r.top) - py) < (py - platY(r.bottom))
            path.addFirst(Step.Climb(rope, up))
        }

        // --- plan a route when needed ---
        if (!arrived && destPlat >= 0 && mode == Mode.WALK) {
            val changed = destPlat != pathPlat || abs(destX - pathX) > 6f
            if (path.isEmpty() || (changed && (repathT <= 0f || destPlat != pathPlat))) {
                path.clear()
                path.addAll(findPath(plat, destPlat, destX))
                pathPlat = destPlat; pathX = destX
                repathT = 0.3f
                if (path.isEmpty()) {
                    // unreachable: give up on this goal
                    clearGoals()
                }
            }
        }

        // --- move ---
        if (!arrived) followPath(d, dt) else brake(dt)
        if (mode == Mode.AIR) airPhysics(dt)

        updateMobs(dt, d)
        updateProjs(h, d, dt)
        updateCamera(dt)
    }

    private fun pickAutoTarget() {
        var best: Mob? = null
        var bestCost = Float.MAX_VALUE
        for (m in mobs) {
            if (!m.alive) continue
            val cost = abs(m.x - px) + if (m.plat == plat) 0f else 260f + abs(m.floor - py) * 2f
            if (cost < bestCost) { bestCost = cost; best = m }
        }
        if (best != null) targetMob = best.uid
    }

    private fun followPath(d: Derived, dt: Float) {
        val s = path.firstOrNull()
        if (s == null) {
            brake(dt); return
        }
        when (s) {
            is Step.Walk -> {
                if (mode != Mode.WALK) return
                val p = map.all[plat]
                val tx = s.x.coerceIn(p.x1 + 2f, p.x2 - 2f)
                if (approach(tx, d, dt)) path.removeFirst()
            }
            is Step.Climb -> {
                val r = map.ropes[s.rope]
                if (mode == Mode.WALK) {
                    if (abs(px - r.x) > 3f) {
                        if (approach(r.x, d, dt)) px = r.x
                        return
                    }
                    mode = Mode.CLIMB; rope = s.rope; px = r.x; vx = 0f
                }
                val ty = platY(if (s.up) r.top else r.bottom)
                val dy = ty - py
                val st = CLIMB_SPEED * (0.6f + 0.4f * d.move / 130f) * dt
                climbAnim += dt
                moving = true
                if (abs(dy) <= st) {
                    py = ty
                    plat = if (s.up) r.top else r.bottom
                    mode = Mode.WALK; rope = -1
                    path.removeFirst()
                } else {
                    py += sign(dy) * st
                }
            }
            is Step.Drop -> {
                if (mode == Mode.WALK) {
                    if (abs(px - s.x) > 3f) {
                        approach(s.x, d, dt); return
                    }
                    mode = Mode.AIR
                    vy = 150f
                    dropFrom = py
                    vx = 0f
                }
            }
        }
    }

    private fun airPhysics(dt: Float) {
        vy -= GRAVITY * dt
        val ny = py + vy * dt
        if (vy < 0f) {
            var land = -1
            var landY = -1f
            map.all.forEachIndexed { i, p ->
                if (p.y < dropFrom - 1f && p.y <= py && p.y >= ny && px >= p.x1 && px <= p.x2 && p.y > landY) {
                    land = i; landY = p.y
                }
            }
            if (land >= 0) {
                py = landY; plat = land; mode = Mode.WALK; vy = 0f
                landSquash = 0.14f
                fx.add(Fx(FxKind.DUST, px, py, 1f, 0xFFB0A090, 14f, 0.35f))
                if (path.firstOrNull() is Step.Drop) path.removeFirst()
                return
            }
        }
        py = max(0f, ny)
        moving = true
    }

    /** Smoothly accelerates toward [tx] and eases to a stop. True when parked there. */
    private fun approach(tx: Float, d: Derived, dt: Float): Boolean {
        val dx = tx - px
        val desired = if (abs(dx) < 1f) 0f else sign(dx) * min(d.move, sqrt(2f * DECEL * abs(dx)))
        vx = moveToward(vx, desired, ACCEL * dt)
        val nx = px + vx * dt
        if (dx != 0f && sign(tx - nx) != sign(dx)) {
            px = tx; vx = 0f
        } else {
            px = nx
        }
        val p = map.all[plat]
        px = px.coerceIn(p.x1, p.x2)
        if (abs(vx) > 4f) {
            facing = sign(vx)
            moving = true
            walkAnim += abs(vx) * dt
            dustAcc += abs(vx) * dt
            if (dustAcc > 34f) {
                dustAcc = 0f
                parts.add(Particle(px - facing * 6f, py + 1f, -facing * 20f, 18f, 0.35f, 0xFF9A8A7A, 1.6f, 60f, py))
            }
        }
        return abs(tx - px) < 1.5f && abs(vx) < 30f
    }

    private fun brake(dt: Float) {
        if (mode != Mode.WALK) return
        vx = moveToward(vx, 0f, DECEL * dt)
        if (vx != 0f) {
            px += vx * dt
            val p = map.all[plat]
            px = px.coerceIn(p.x1, p.x2)
            walkAnim += abs(vx) * dt
            moving = abs(vx) > 4f
        }
    }

    private fun moveToward(v: Float, target: Float, maxDelta: Float): Float =
        if (abs(target - v) <= maxDelta) target else v + sign(target - v) * maxDelta

    private fun updateCamera(dt: Float) {
        val maxX = max(0f, map.width - viewW)
        val tx = (px - viewW * 0.5f + facing * viewW * 0.06f).coerceIn(0f, maxX)
        val maxY = max(0f, map.topY + 70f - viewH * 0.85f)
        val ty = (py - viewH * 0.22f).coerceIn(0f, maxY)
        if (camSnap) {
            camX = tx; camY = ty; camSnap = false
        } else {
            val k = 1f - exp(-dt * 6f)
            camX += (tx - camX) * k
            camY += (ty - camY) * (1f - exp(-dt * 4f))
        }
    }

    private fun usePortal(dir: Int) {
        val next = portalDest(dir)
        if (next < 0) return
        val dest = MAPS[next]
        val x = if (dest.right == mapIdx) dest.width - PORTAL_INSET - 50f else PORTAL_INSET + 50f
        if (!game.travel(next, x)) game.toast(game.lockReason(next))
    }

    // =================================================================
    //  combat
    // =================================================================

    fun text(x: Float, y: Float, s: String, color: Long, big: Boolean = false, dmg: Boolean = false) {
        if (texts.size > 40) texts.removeAt(0)
        texts.add(FText(x + Random.nextFloat() * 10f - 5f, y, s, color, if (big) 1.6f else 1.1f, big, dmg))
    }

    private fun logLoot(id: String, qty: Int) {
        val name = if (id == CREDITS_ID) "Credits" else item(id)?.name ?: id
        val color = if (id == CREDITS_ID) 0xFFFFD25A else item(id)?.color ?: 0xFFFFFFFF
        val last = lootLog.lastOrNull()
        if (last != null && last.id == id && last.age < 2.5f) {
            last.qty += qty; last.age = 0f
        } else {
            lootLog.add(LootLine(id, qty, name, color))
            if (lootLog.size > 6) lootLog.removeAt(0)
        }
    }

    // =================================================================
    //  attack skills
    // =================================================================

    private fun nearestTarget(range: Float): Mob? {
        var best: Mob? = null
        var bd = Float.MAX_VALUE
        for (m in mobs) {
            if (!m.alive) continue
            if (abs(m.floor - py) > 60f) continue
            val d = abs(m.x - px)
            if (d < range && d < bd) { bd = d; best = m }
        }
        return best
    }

    /** Casts a hotbar skill. Returns false if it can't be used right now. */
    fun castSkill(s: ActiveSkill): Boolean {
        val h = game.hero ?: return false
        val d = derived ?: return false
        if (dead > 0f || mode != Mode.WALK || h.lvl < s.lvl || cdLeft(s) > 0f) return false
        if (s.sub != null && h.sub != s.sub) return false
        val base = d.dmg * (1.0 + buff("dmg")) * s.mult * d.skillMult
        fun hit(m: Mob, forceCrit: Boolean = false) {
            val c = forceCrit || Random.nextDouble() < d.crit
            damageMob(h, d, m, base * (if (c) d.critDmg else 1.0) * (0.9 + Random.nextDouble() * 0.2), c)
        }
        val reach = max(h.cls.range, 150f) + 20f
        val locked = if (targetMob >= 0) mobs.firstOrNull { it.uid == targetMob && it.alive } else null
        val target = locked?.takeIf { abs(it.x - px) <= reach && abs(it.floor - py) < 60f } ?: nearestTarget(reach)
        when (s.kind) {
            SkillKind.BUFF -> {
                val key = s.buff ?: return false
                buffs[key] = s.buffDur
                buffAmt[key] = s.buffAmt
                fx.add(Fx(FxKind.AURA, px, py, 1f, s.color, 26f, s.buffDur))
            }
            SkillKind.STRIKE -> {
                val t = target ?: return false
                facing = if (t.x >= px) 1f else -1f
                if (s.id == "bounty_shot") markedUid = t.uid
                hit(t, forceCrit = s.id == "headshot")
                fx.add(Fx(FxKind.BEAM, px + facing * 10f, py + 22f, facing, s.color, abs(t.x - px), 0.3f))
                fx.add(Fx(FxKind.RIFT, t.x, t.y + t.height / 2f, 1f, s.color, 22f, 0.35f))
            }
            SkillKind.MULTI -> {
                val t = target ?: return false
                facing = if (t.x >= px) 1f else -1f
                repeat(s.hits) { i ->
                    if (t.alive) hit(t)
                    fx.add(Fx(FxKind.SLASH, px + facing * 8f, py + 14f + i * 4f, facing, s.color, 26f + i * 3f, 0.2f + i * 0.05f))
                }
            }
            SkillKind.AREA_SELF -> {
                var any = false
                for (m in mobs) if (m.alive && m.plat == plat && abs(m.x - px) <= s.radius + 10f * m.def.size) { hit(m); any = true }
                if (!any && target == null) return false
                fx.add(Fx(FxKind.CLEAVE, px, py + 18f, facing, s.color, s.radius, 0.45f))
            }
            SkillKind.AREA_TARGET, SkillKind.METEOR -> {
                val t = target ?: return false
                val cx = t.x
                val cy = t.floor
                for (m in mobs) if (m.alive && abs(m.x - cx) <= s.radius * (1f + 0f) && abs(m.floor - cy) < 60f) hit(m)
                if (s.kind == SkillKind.METEOR) {
                    fx.add(Fx(FxKind.METEOR, cx, cy, facing, s.color, s.radius, 0.5f))
                    shake = 0.35f; shakePower = 4f
                    game.sound(Sfx.BOOM)
                } else {
                    fx.add(Fx(FxKind.RIFT, cx, t.y + t.height / 2f, 1f, s.color, s.radius, 0.6f))
                }
            }
            SkillKind.LINE -> {
                var any = false
                for (m in mobs) {
                    if (!m.alive || abs(m.floor - py) > 40f) continue
                    val dx = (m.x - px) * facing
                    if (dx in -10f..s.radius) { hit(m); any = true }
                }
                if (!any) return false
                fx.add(Fx(FxKind.SHOCKWAVE, px, py, facing, s.color, s.radius, 0.45f))
                if (h.cls == Cls.VANGUARD) { shake = 0.25f; shakePower = 3f }
            }
            SkillKind.BARRAGE -> {
                val pool = mobs.filter { it.alive && abs(it.x - px) <= s.radius && abs(it.floor - py) < 90f }
                if (pool.isEmpty()) return false
                repeat(s.hits) {
                    val m = pool[Random.nextInt(pool.size)]
                    if (m.alive) hit(m)
                    fx.add(Fx(FxKind.SPARK, m.x, m.y + m.height / 2f, 1f, s.color, 14f, 0.3f))
                }
                fx.add(Fx(FxKind.MUZZLE, px + facing * 19f, py + 21f, facing, 0xFFFFF0A0, 12f, 0.2f))
            }
        }
        skillCd[s.id] = s.cd * (1f - d.cdr.toFloat())
        swing = 0.3f
        game.sound(Sfx.SKILL)
        return true
    }

    private fun autoCast(h: Hero, d: Derived) {
        for (s in skillsFor(h)) {
            if (h.lvl < s.lvl || cdLeft(s) > 0f) continue
            if (s.kind == SkillKind.BUFF && (buffs[s.buff] ?: 0f) > 0f) continue
            if (castSkill(s)) return
        }
    }

    private fun useGel(d: Derived) {
        val id = when {
            game.have("nano_gel") > 0 -> "nano_gel"
            game.have("med_gel") > 0 -> "med_gel"
            else -> return
        }
        game.spend(id, 1)
        val heal = d.maxHp * (item(id)?.heal ?: 0.4)
        hp = min(d.maxHp, hp + heal)
        gelCd = 4f
        text(px, py + 50f, "+${heal.toInt()}", 0xFF4DFFA6)
        bursts.add(Burst(px, py + 20f, 26f, 0xFF4DFFA6, 0.4f))
    }

    fun manualGel() {
        val d = derived ?: return
        if (dead > 0f) return
        val before = hp
        gelCd = 0f
        useGel(d)
        if (hp == before) game.toast("No gels in cargo")
    }

    private fun attack(h: Hero, d: Derived, m: Mob) {
        atkCd = (d.atkInterval / (1.0 + buff("atkspd"))).toFloat()
        swing = 0.25f
        val crit = Random.nextDouble() < d.crit
        val dmg = d.dmg * (1.0 + buff("dmg")) * (if (crit) d.critDmg else 1.0) * (0.9 + Random.nextDouble() * 0.2)
        when (h.cls) {
            Cls.VANGUARD -> {
                game.sound(Sfx.SLASH)
                if (Random.nextDouble() < d.cleave) {
                    for (o in mobs) {
                        if (o.alive && o.plat == plat && abs(o.x - px) < h.cls.range + 26f * o.def.size) damageMob(h, d, o, dmg, crit)
                    }
                    fx.add(Fx(FxKind.CLEAVE, px, py + 18f, facing, h.cls.color, 44f, 0.35f))
                } else {
                    damageMob(h, d, m, dmg, crit)
                    fx.add(Fx(FxKind.SLASH, px + facing * 8f, py + 20f, facing, if (crit) 0xFFFFD25A else h.cls.color, 30f, 0.25f))
                    fx.add(Fx(FxKind.SPARK, m.x - facing * 6f, m.y + m.height / 2f, facing, 0xFFFFFFFF, 10f, 0.2f))
                }
            }
            Cls.GUNSLINGER -> {
                game.sound(Sfx.SHOOT)
                projs.add(Proj(px + facing * 18f, py + 21f, m.uid, dmg, crit, h.cls.color, 0f, 640f))
                fx.add(Fx(FxKind.MUZZLE, px + facing * 19f, py + 21f, facing, 0xFFFFF0A0, 9f, 0.12f))
                // ejected shell casing
                parts.add(Particle(px + facing * 6f, py + 22f, -facing * (40f + Random.nextFloat() * 30f), 90f, 0.6f, 0xFFFFD25A, 1.4f, 500f, py))
            }
            Cls.VOIDMAGE -> {
                game.sound(Sfx.CAST)
                projs.add(Proj(px + facing * 8f, py + 36f, m.uid, dmg, crit, h.cls.color, d.aoe, 380f))
                fx.add(Fx(FxKind.CAST, px, py + 2f, facing, h.cls.color, 22f, 0.4f))
            }
        }
    }

    private fun updateProjs(h: Hero, d: Derived, dt: Float) {
        val it = projs.iterator()
        while (it.hasNext()) {
            val p = it.next()
            val m = mobs.firstOrNull { o -> o.uid == p.target && o.alive }
            if (m == null) { it.remove(); continue }
            val ty = m.y + m.height / 2f
            val dx = m.x - p.x
            val dy = ty - p.y
            val dist = sqrt(dx * dx + dy * dy)
            val stepLen = p.speed * dt
            if (dist <= stepLen + 4f) {
                it.remove()
                if (p.aoe > 0f) {
                    for (o in mobs) {
                        if (o.alive && abs(o.x - m.x) <= p.aoe + 8f * o.def.size && abs(o.y - m.y) < 50f) damageMob(h, d, o, p.dmg, p.crit)
                    }
                    fx.add(Fx(FxKind.RIFT, m.x, ty, 1f, p.color, p.aoe, 0.5f))
                } else {
                    damageMob(h, d, m, p.dmg, p.crit)
                    fx.add(Fx(FxKind.SPARK, m.x, ty, sign(dx), if (p.crit) 0xFFFFD25A else p.color, 11f, 0.2f))
                }
            } else {
                p.x += dx / dist * stepLen
                p.y += dy / dist * stepLen
            }
        }
    }

    private fun damageMob(h: Hero, d: Derived, m: Mob, dmg: Double, crit: Boolean) {
        if (!m.alive) return
        m.hp -= dmg
        m.flash = 0.12f
        m.knock = 0.18f
        m.aggro = true
        text(m.x, m.y + m.height + 6f, fmt(dmg) + if (crit) "!" else "", if (crit) 0xFFFFD25A else 0xFFFFFFFF, crit, dmg = true)
        game.sound(if (crit) Sfx.CRIT else Sfx.HIT)
        if (m.hp <= 0) kill(h, d, m)
    }

    private fun dropItem(m: Mob, id: String, qty: Int, color: Long) {
        items.add(GroundItem(m.x, m.y + 8f, m.floor, m.plat, id, qty, color, if (id == CREDITS_ID) null else m.def.id))
        if (items.size > 60) collect(items.first(), fx = false, force = true)
    }

    private fun kill(h: Hero, d: Derived, m: Mob) {
        m.alive = false
        m.respawn = 3.5f * (1f - 0.12f * game.acc.up("respawn"))
        if (targetMob == m.uid) targetMob = -1
        val acc = game.acc
        val xp = m.def.xp * d.xpMult * (if (flareActive()) 2.0 else 1.0)
        val ups = h.addXp(xp)
        game.sound(Sfx.DEATH)
        text(m.x, m.y + m.height + 18f, "+${fmt(xp)} XP", 0xFFB57BFF)
        if (ups > 0) levelUp(h)
        val bounty = if (m.uid == markedUid) 3.0 else 1.0
        val cr = (m.def.credits * d.creditMult * bounty * (0.8 + Random.nextDouble() * 0.4)).toInt().coerceAtLeast(1)
        if (Random.nextDouble() < SHARD_CHANCE * d.shardMult * d.drop * (if (m.def.boss) 40.0 else 1.0)) {
            game.addShards(m.def.id, 1)
            text(m.x, m.y + m.height + 30f, "+1 ${m.def.name} Shard", 0xFF7DF9FF, true)
            logLoot("shard:${m.def.id}", 1)
        }
        dropItem(m, CREDITS_ID, cr, 0xFFFFD25A)
        for (dr in m.def.drops) {
            if (Random.nextDouble() < dr.chance * d.drop) {
                val idef = item(dr.item) ?: continue
                dropItem(m, dr.item, 1, idef.color)
            }
        }
        acc.mapKills[mapIdx] = acc.mapKills[mapIdx] + 1
        acc.monsterKills[m.def.id] = (acc.monsterKills[m.def.id] ?: 0) + 1
        acc.bump("kill:${m.def.id}")
        acc.bump("kill:any")
        // death animation
        fx.add(Fx(FxKind.POOF, m.x, m.y + m.height / 2f, m.dir, m.def.color, 16f * m.def.size, 0.45f))
        repeat(10) {
            parts.add(
                Particle(
                    m.x, m.y + m.height / 2f, Random.nextFloat() * 160f - 80f, Random.nextFloat() * 140f + 30f,
                    0.5f + Random.nextFloat() * 0.3f, m.def.color, 2.2f, 420f, m.floor,
                ),
            )
        }
        if (m.def.boss) {
            bossDown = true
            acc.queenKills++
            dropItem(m, "queen_jelly", 2, 0xFFFF5BE1)
            if (Random.nextDouble() < 0.25 * d.drop) {
                val w = weaponId("queen", h.cls)
                dropItem(m, w, 1, 0xFFFF5BE1)
            }
            if (Random.nextDouble() < 0.15 * d.drop) dropItem(m, "queen_crown", 1, 0xFFFF5BE1)
            for (o in mobs) if (o.alive) { o.alive = false; o.respawn = 9999f }
            text(m.x, 150f, "HIVE QUEEN DEFEATED", 0xFFFF5BE1, true)
            bursts.add(Burst(m.x, 40f, 200f, 0xFFFF5BE1, 1.2f))
            game.toast("Hive Queen defeated! Grab the loot, then take the left portal.")
        }
        game.dirty = true
    }

    private fun levelUp(h: Hero) {
        text(px, py + 80f, "LEVEL UP! Lv ${h.lvl}", 0xFFFFD25A, true)
        game.sound(Sfx.LEVEL)
        game.buzz(60)
        fx.add(Fx(FxKind.LEVEL, px, py, 1f, 0xFFFFD25A, 40f, 1.0f))
        dCache = h.derived()
        hp = dCache!!.maxHp
        game.dirty = true
    }

    private fun gather(h: Hero, d: Derived, dt: Float) {
        gatherCd -= dt
        if (gatherCd > 0f) return
        gatherCd = 1.1f
        swing = 0.3f
        val spot = map.nodes[targetNode]
        val node = NODES.getValue(spot.node)
        val sl = h.skillLvl[node.skill] ?: 1
        if (sl < node.lvl) {
            game.toast("Needs ${node.skill.title} Lv ${node.lvl}")
            targetNode = -1
            return
        }
        val y0 = platY(spot.plat)
        nodeProgress[targetNode] += h.power(node.skill, d)
        fx.add(Fx(FxKind.SPARK, spot.x - 8f, y0 + 14f, 1f, node.color, 9f, 0.2f))
        repeat(3) {
            parts.add(Particle(spot.x - 6f, y0 + 14f, Random.nextFloat() * 90f - 60f, 60f + Random.nextFloat() * 70f, 0.45f, node.color, 1.6f, 500f, y0))
        }
        var n = 0
        while (nodeProgress[targetNode] >= node.hardness && n < 5) {
            nodeProgress[targetNode] -= node.hardness
            n++
        }
        if (n > 0) {
            val left = game.stash(h, node.item, n)
            if (left > 0) {
                game.toast("Inventory full! Deposit at the Landing Zone storage.")
                targetNode = -1
                return
            }
            game.acc.bump("gather:${node.item}", n.toLong())
            game.acc.bump("gather:any", n.toLong())
            logLoot(node.item, n)
            game.sound(Sfx.PICKUP)
            val ups = h.addSkillXp(node.skill, node.xp * n)
            text(spot.x, y0 + 52f, "+$n ${item(node.item)?.name ?: ""}", node.color)
            repeat(n) { loots.add(LootFx(spot.x, y0 + 18f, node.color)) }
            if (ups > 0) {
                text(px, py + 80f, "${node.skill.title.uppercase()} Lv ${h.skillLvl[node.skill]}", 0xFF4DFFA6, true)
                dCache = null
            }
            game.dirty = true
        }
    }

    // =================================================================
    //  loot
    // =================================================================

    /** Picks up ground loot. [force] sends anything that doesn't fit to the chest (used when leaving a map). */
    private fun collect(g: GroundItem, fx: Boolean = true, force: Boolean = false): Boolean {
        val acc = game.acc
        val h = game.hero
        if (g.id == CREDITS_ID) {
            acc.credits += g.qty.toDouble()
            if (fx) game.sound(Sfx.COIN)
        } else if (g.id in acc.autoSell) {
            acc.credits += (item(g.id)?.value ?: 0).toDouble() * g.qty
            acc.seenItems.add(g.id)
            if (fx) game.sound(Sfx.COIN)
        } else {
            val left = if (h != null) game.stash(h, g.id, g.qty) else g.qty
            if (left > 0) {
                if (!force) {
                    if (fullToastCd <= 0f) {
                        fullToastCd = 4f
                        game.toast("Inventory full! Deposit at the Landing Zone storage.")
                    }
                    return false
                }
                acc.add(g.id, left)
            }
            g.src?.let { acc.seenDrops.getOrPut(it) { HashSet() }.add(g.id) }
            val d = item(g.id)
            if (d != null && d.type == ItemType.GEAR) game.toast("Looted ${d.name}!")
            if (fx) game.sound(Sfx.PICKUP)
        }
        items.remove(g)
        if (targetItem === g) targetItem = null
        if (fx) {
            loots.add(LootFx(g.x, g.y, g.color))
            logLoot(g.id, g.qty)
        }
        game.dirty = true
        return true
    }

    private fun updateItems(dt: Float) {
        var i = items.size - 1
        while (i >= 0) {
            val g = items[i]
            g.age += dt
            if (!g.landed) {
                g.vy -= GRAVITY * 0.8f * dt
                g.x += g.vx * dt
                g.y += g.vy * dt
                val p = map.all[g.plat]
                g.x = g.x.coerceIn(p.x1 + 4f, p.x2 - 4f)
                if (g.y <= g.floor) { g.y = g.floor; g.landed = true }
            }
            val near = dead <= 0f && mode == Mode.WALK && g.plat == plat && abs(g.x - px) < 18f
            val auto = AUTO_LOOT_AFTER - game.acc.up("magnet")
            if (g.landed && (near || g.age > auto)) collect(g)
            i--
        }
    }

    // =================================================================
    //  monsters
    // =================================================================

    private fun updateMobs(dt: Float, d: Derived) {
        for (m in mobs) {
            if (!m.alive) {
                if (m.def.boss) continue
                m.respawn -= dt
                if (m.respawn <= 0f) {
                    m.alive = true
                    m.hp = m.def.hp
                    m.aggro = false
                    val p = map.all[m.plat]
                    m.x = p.x1 + 30f + Random.nextFloat() * (p.x2 - p.x1 - 60f)
                    if (m.plat == plat && abs(m.x - px) < 120f) m.x = if (px < (p.x1 + p.x2) / 2f) p.x2 - 30f else p.x1 + 30f
                    m.atkCd = 1.5f
                    m.spawnT = 0.4f
                    fx.add(Fx(FxKind.SPAWN, m.x, m.floor, 1f, m.def.color, 18f * m.def.size, 0.4f))
                }
                continue
            }
            m.anim += dt
            m.flash = max(0f, m.flash - dt)
            m.knock = max(0f, m.knock - dt)
            m.spawnT = max(0f, m.spawnT - dt)
            m.atkCd -= dt
            val p = map.all[m.plat]
            val samePlat = m.plat == plat && mode == Mode.WALK && dead <= 0f
            val dx = px - m.x
            val contact = 14f + 12f * m.def.size
            if (m.aggro && samePlat) {
                if (abs(dx) > contact - 4f) m.x += sign(dx) * m.def.speed * 1.2f * dt
                m.dir = if (dx >= 0) 1f else -1f
            } else {
                m.wander -= dt
                if (m.wander <= 0f) {
                    m.resting = Random.nextFloat() < 0.35f
                    m.dir = if (Random.nextBoolean()) 1f else -1f
                    m.wander = 1f + Random.nextFloat() * 2.5f
                }
                if (!m.resting) m.x += m.dir * m.def.speed * 0.5f * dt
            }
            if (m.x < p.x1 + 14f) { m.x = p.x1 + 14f; m.dir = 1f }
            if (m.x > p.x2 - 14f) { m.x = p.x2 - 14f; m.dir = -1f }
            if (m.aggro && samePlat && abs(dx) < contact && m.atkCd <= 0f && !m.def.boss) {
                m.atkCd = 1.6f
                hurtPlayer(mitigate(m.def.atk, d.def) * (0.85 + Random.nextDouble() * 0.3))
            }
        }
        val q = queen
        if (q != null && q.alive && dead <= 0f) bossLogic(q, d, dt) else slamWarn = 0f
    }

    private fun bossLogic(q: Mob, d: Derived, dt: Float) {
        if (plat == 0 && mode == Mode.WALK && abs(px - q.x) < 50f && q.atkCd <= 0f) {
            q.atkCd = 1.8f
            hurtPlayer(mitigate(q.def.atk, d.def))
        }
        if (slamWarn > 0f) {
            slamWarn -= dt
            if (slamWarn <= 0f) {
                fx.add(Fx(FxKind.SLAM, q.x, 0f, 1f, 0xFFFF4D6D, slamRange, 0.6f))
                shake = 0.5f; shakePower = 6f
                game.sound(Sfx.BOOM)
                game.buzz(80)
                if (plat == 0 && mode != Mode.CLIMB && py < 20f && abs(px - q.x) < slamRange) {
                    hurtPlayer(mitigate(q.def.atk * 3.5, d.def))
                }
                slamT = 7f
            }
        } else {
            slamT -= dt
            if (slamT <= 0f) {
                slamWarn = 1.8f
                text(q.x, 150f, "ROYAL SLAM! GET OFF THE FLOOR!", 0xFFFF4D6D, true)
            }
        }
        spawnT -= dt
        if (spawnT <= 0f) {
            spawnT = 12f
            val drones = mobs.count { it.alive && !it.def.boss }
            if (drones < 4) {
                mobs.removeAll { !it.alive && !it.def.boss }
                repeat(2) { spawnMob(MONSTERS.getValue("hive_drone"), q.x - 60f + Random.nextFloat() * 120f, 0) }
                for (o in mobs) if (o.alive) o.aggro = true
            }
        }
        for (o in mobs) if (!o.alive && !o.def.boss) o.respawn = 9999f
    }

    private fun hurtPlayer(raw: Double) {
        val dmg = raw * (1.0 - buff("guard"))
        hp -= dmg
        game.sound(Sfx.HURT)
        val big = derived?.let { dmg > it.maxHp * 0.15 } ?: false
        if (big) { shake = 0.25f; shakePower = 3f; game.buzz(40) }
        text(px, py + 58f, "-${fmt(dmg)}", 0xFFFF4D6D)
        if (hp <= 0) {
            hp = 0.0
            dead = 3f
            clearGoals()
            mode = Mode.WALK; vx = 0f
            projs.clear()
            text(px, py + 90f, "KNOCKED OUT", 0xFFFF4D6D, true)
            for (m in mobs) m.aggro = m.def.boss
        }
    }

    private fun updateFx(dt: Float) {
        fullToastCd -= dt
        shake = max(0f, shake - dt)
        var li0 = lootLog.size - 1
        while (li0 >= 0) {
            val l = lootLog[li0]; l.age += dt
            if (l.age > 5f) lootLog.removeAt(li0)
            li0--
        }
        for (k in skillCd.keys.toList()) skillCd[k] = max(0f, (skillCd[k] ?: 0f) - dt)
        for (k in buffs.keys.toList()) buffs[k] = max(0f, (buffs[k] ?: 0f) - dt)
        var i = texts.size - 1
        while (i >= 0) {
            val t = texts[i]; t.life -= dt; t.y += 30f * dt
            if (t.life <= 0f) texts.removeAt(i)
            i--
        }
        i = bursts.size - 1
        while (i >= 0) {
            val b = bursts[i]; b.life -= dt
            if (b.life <= 0f) bursts.removeAt(i)
            i--
        }
        i = fx.size - 1
        while (i >= 0) {
            val f = fx[i]; f.life -= dt
            if (f.kind == FxKind.LEVEL || f.kind == FxKind.AURA) { f.x = px; f.y = py }
            if (f.life <= 0f) fx.removeAt(i)
            i--
        }
        i = parts.size - 1
        while (i >= 0) {
            val q = parts[i]
            q.life -= dt
            q.vy -= q.gravity * dt
            q.x += q.vx * dt
            q.y += q.vy * dt
            if (q.y < q.floor) { q.y = q.floor; q.vy = -q.vy * 0.35f; q.vx *= 0.6f }
            if (q.life <= 0f) parts.removeAt(i)
            i--
        }
        if (parts.size > 160) parts.subList(0, parts.size - 160).clear()
        i = loots.size - 1
        while (i >= 0) {
            val l = loots[i]
            l.t += dt
            val k = min(1f, dt * 12f)
            l.x += (px - l.x) * k
            l.y += (py + 22f - l.y) * k
            if (l.t > 0.45f) loots.removeAt(i)
            i--
        }
    }

    /** What the hero is doing right now, for AFK parking. */
    fun currentActivity(): Pair<Activity, Int> = when {
        targetNode >= 0 -> Activity.GATHER to targetNode
        map.town || map.boss || map.mobs.isEmpty() -> Activity.IDLE to -1
        else -> Activity.FIGHT to -1
    }
}

fun fmt(v: Double): String {
    val a = abs(v)
    return when {
        a < 1000 -> v.toLong().toString()
        a < 1e6 -> String.format("%.1fK", v / 1e3)
        a < 1e9 -> String.format("%.2fM", v / 1e6)
        a < 1e12 -> String.format("%.2fB", v / 1e9)
        else -> String.format("%.2fT", v / 1e12)
    }
}
