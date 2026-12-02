package com.courieriot.frontier.game

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin
import kotlin.random.Random

class Mob(val uid: Int, val def: MonsterDef, var x: Float) {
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

    val y: Float get() = if (def.flying) 42f + sin(anim * 3f) * 7f else 0f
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

class FText(var x: Float, var y: Float, val text: String, val color: Long, var life: Float = 1.1f, val big: Boolean = false)
class LootFx(var x: Float, var y: Float, val color: Long, var vx: Float, var vy: Float, var t: Float = 0f)
class Burst(val x: Float, val y: Float, val radius: Float, val color: Long, var life: Float, val max: Float = life)

class World(private val game: Game) {
    var mapIdx = TOWN
        private set
    val map: MapDef get() = MAPS[mapIdx]

    val mobs = mutableListOf<Mob>()
    val projs = mutableListOf<Proj>()
    val texts = mutableListOf<FText>()
    val loots = mutableListOf<LootFx>()
    val bursts = mutableListOf<Burst>()

    var px = 80f
    var facing = 1f
    var targetX: Float? = null
    var targetMob = -1
    var targetNode = -1
    var manualHold = 0f
    var atkCd = 0f
    var swing = 0f
    var gatherCd = 0f
    var nodeProgress = DoubleArray(0)
    var hp = 1.0
    var dead = 0f
    var moving = false
    var walkAnim = 0f
    var gelCd = 0f
    var time = 0f
    private var nextUid = 1
    private var lockedToastCd = 0f

    // boss state
    var slamT = 0f
    var slamWarn = 0f
    var spawnT = 0f
    var bossDown = false

    val queen: Mob? get() = mobs.firstOrNull { it.def.boss }

    fun enter(idx: Int, x: Float? = null) {
        mapIdx = idx
        mobs.clear(); projs.clear(); loots.clear(); bursts.clear(); texts.clear()
        px = (x ?: 80f).coerceIn(40f, map.width - 40f)
        targetX = null; targetMob = -1; targetNode = -1
        nodeProgress = DoubleArray(map.nodes.size)
        dead = 0f
        game.hero?.map = idx
        if (map.boss) {
            bossDown = false
            slamT = 6f; slamWarn = 0f; spawnT = 10f
            mobs.add(Mob(nextUid++, MONSTERS.getValue("hive_queen"), map.width * 0.72f).also { it.aggro = true })
        } else {
            repeat(map.maxMobs) { spawnMob(mobFor(it)) }
        }
    }

    private fun mobFor(i: Int): MonsterDef = MONSTERS.getValue(map.mobs[i % map.mobs.size])

    private fun freeX(): Float {
        var x = 0f
        repeat(12) {
            x = 140f + Random.nextFloat() * (map.width - 280f)
            if (abs(x - px) > 200f) return x
        }
        return x
    }

    private fun spawnMob(def: MonsterDef, x: Float = freeX()) {
        mobs.add(Mob(nextUid++, def, x))
    }

    fun portalOpen(i: Int): Boolean = game.canTravel(i)

    fun camX(viewW: Float): Float = (px - viewW / 2f).coerceIn(0f, max(0f, map.width - viewW))

    fun text(x: Float, y: Float, s: String, color: Long, big: Boolean = false) {
        if (texts.size > 40) texts.removeAt(0)
        texts.add(FText(x + Random.nextFloat() * 10f - 5f, y, s, color, if (big) 1.6f else 1.1f, big))
    }

    private fun lootFx(x: Float, y: Float, color: Long) {
        if (loots.size > 30) return
        loots.add(LootFx(x, y, color, Random.nextFloat() * 80f - 40f, 90f + Random.nextFloat() * 50f))
    }

    // ---------------- input ----------------

    fun tap(wx: Float, wy: Float): StationKind? {
        if (dead > 0f) return null
        // monsters
        val hit = mobs.filter { it.alive }.minByOrNull { abs(it.x - wx) }
        if (hit != null) {
            val half = 20f * hit.def.size + 10f
            if (abs(hit.x - wx) < half && wy > hit.y - 15f && wy < hit.y + 40f * hit.def.size + 10f) {
                targetMob = hit.uid; targetNode = -1; targetX = null
                return null
            }
        }
        // gathering nodes
        map.nodes.forEachIndexed { i, s ->
            if (abs(s.x - wx) < 34f && wy < 70f) {
                targetNode = i; targetMob = -1; targetX = null
                return null
            }
        }
        // stations
        for (st in map.stations) {
            if (abs(st.x - wx) < 55f && wy < 110f) {
                targetX = st.x; targetMob = -1; targetNode = -1; manualHold = 2f
                return st.kind
            }
        }
        targetX = wx.coerceIn(0f, map.width)
        targetMob = -1; targetNode = -1
        manualHold = 2.5f
        return null
    }

    // ---------------- simulation ----------------

    fun step(dt: Float) {
        val h = game.hero ?: return
        val d = h.derived()
        time += dt
        lockedToastCd -= dt
        if (hp > d.maxHp) hp = d.maxHp

        updateFx(dt)

        if (dead > 0f) {
            dead -= dt
            moving = false
            if (dead <= 0f) {
                hp = d.maxHp
                px = 80f
                text(px, 70f, "BACK ON YOUR FEET", 0xFF4DFFA6)
            }
            updateMobs(dt, d)
            return
        }

        hp = min(d.maxHp, hp + d.maxHp * d.regen * dt)
        gelCd -= dt
        manualHold -= dt
        if (game.acc.autoGel && hp < d.maxHp * 0.35 && gelCd <= 0f) useGel(d)

        if (targetMob >= 0 && mobs.none { it.uid == targetMob && it.alive }) targetMob = -1
        if (targetNode < 0 && targetMob < 0 && targetX == null && game.acc.autoFight && manualHold <= 0f) {
            targetMob = mobs.filter { it.alive }.minByOrNull { abs(it.x - px) }?.uid ?: -1
        }

        moving = false
        atkCd -= dt
        swing = max(0f, swing - dt)
        val tx = targetX
        if (tx != null) {
            if (!walkTo(tx, d, dt)) targetX = null
        } else if (targetMob >= 0) {
            val m = mobs.first { it.uid == targetMob }
            val dx = m.x - px
            val reach = h.cls.range + 14f * m.def.size
            if (abs(dx) > reach) {
                walkTo(m.x - sign(dx) * (reach - 6f), d, dt)
            } else {
                facing = if (dx >= 0) 1f else -1f
                if (atkCd <= 0f) attack(h, d, m)
            }
        } else if (targetNode >= 0 && targetNode < map.nodes.size) {
            val spot = map.nodes[targetNode]
            val stand = spot.x - 30f
            if (abs(px - stand) > 3f) walkTo(stand, d, dt) else {
                facing = 1f
                gather(h, d, dt)
            }
        }
        if (moving) walkAnim += dt
        checkPortals()
        updateMobs(dt, d)
        updateProjs(h, d, dt)
    }

    /** Moves toward x. Returns true while still walking. */
    private fun walkTo(x: Float, d: Derived, dt: Float): Boolean {
        val dx = x - px
        if (abs(dx) < 2f) return false
        facing = if (dx > 0) 1f else -1f
        val stepX = min(abs(dx), d.move * dt)
        px = (px + facing * stepX).coerceIn(0f, map.width)
        moving = true
        return abs(x - px) >= 2f
    }

    private fun checkPortals() {
        if (!moving) return
        if (px <= 12f && facing < 0 && mapIdx > TOWN) {
            val prev = mapIdx - 1
            game.travel(prev, MAPS[prev].width - 70f)
        } else if (px >= map.width - 12f && facing > 0 && mapIdx < MAPS.size - 1) {
            val next = mapIdx + 1
            if (!game.travel(next, 70f)) {
                px = map.width - 40f
                targetX = null
                if (lockedToastCd <= 0f) {
                    lockedToastCd = 3f
                    game.toast(game.lockReason(next))
                }
            }
        }
    }

    private fun useGel(d: Derived) {
        val id = when {
            game.acc.count("nano_gel") > 0 -> "nano_gel"
            game.acc.count("med_gel") > 0 -> "med_gel"
            else -> return
        }
        game.acc.take(id, 1)
        val heal = d.maxHp * (item(id)?.heal ?: 0.4)
        hp = min(d.maxHp, hp + heal)
        gelCd = 4f
        text(px, 60f, "+${heal.toInt()}", 0xFF4DFFA6)
        bursts.add(Burst(px, 25f, 30f, 0xFF4DFFA6, 0.4f))
    }

    fun manualGel() {
        val h = game.hero ?: return
        if (dead > 0f) return
        val before = hp
        gelCd = 0f
        useGel(h.derived())
        if (hp == before) game.toast("No gels in cargo")
    }

    private fun attack(h: Hero, d: Derived, m: Mob) {
        atkCd = d.atkInterval
        swing = 0.25f
        val crit = Random.nextDouble() < d.crit
        val dmg = d.dmg * (if (crit) d.critDmg else 1.0) * (0.9 + Random.nextDouble() * 0.2)
        when (h.cls) {
            Cls.VANGUARD -> {
                if (Random.nextDouble() < d.cleave) {
                    val hits = mobs.filter { it.alive && abs(it.x - px) < h.cls.range + 30f * it.def.size }
                    hits.forEach { damageMob(h, d, it, dmg, crit) }
                    bursts.add(Burst(px + facing * 20f, 20f, 60f, h.cls.color, 0.3f))
                } else {
                    damageMob(h, d, m, dmg, crit)
                    bursts.add(Burst(m.x, m.y + 14f, 16f, h.cls.color, 0.2f))
                }
            }
            Cls.GUNSLINGER -> projs.add(Proj(px + facing * 16f, 24f, m.uid, dmg, crit, h.cls.color, 0f, 620f))
            Cls.VOIDMAGE -> projs.add(Proj(px + facing * 14f, 34f, m.uid, dmg, crit, h.cls.color, d.aoe, 360f))
        }
    }

    private fun updateProjs(h: Hero, d: Derived, dt: Float) {
        val it = projs.iterator()
        while (it.hasNext()) {
            val p = it.next()
            val m = mobs.firstOrNull { m -> m.uid == p.target && m.alive }
            if (m == null) { it.remove(); continue }
            val ty = m.y + 14f * m.def.size
            val dx = m.x - p.x
            val dy = ty - p.y
            val dist = kotlin.math.sqrt(dx * dx + dy * dy)
            val stepLen = p.speed * dt
            if (dist <= stepLen + 4f) {
                it.remove()
                if (p.aoe > 0f) {
                    val hits = mobs.filter { o -> o.alive && abs(o.x - m.x) <= p.aoe + 10f * o.def.size }
                    hits.forEach { o -> damageMob(h, d, o, p.dmg, p.crit) }
                    bursts.add(Burst(m.x, ty, p.aoe, p.color, 0.45f))
                } else {
                    damageMob(h, d, m, p.dmg, p.crit)
                    bursts.add(Burst(m.x, ty, 10f, p.color, 0.15f))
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
        m.aggro = true
        text(m.x, m.y + 40f * m.def.size, fmt(dmg) + if (crit) "!" else "", if (crit) 0xFFFFD25A else 0xFFFFFFFF, crit)
        if (m.hp <= 0) kill(h, d, m)
    }

    private fun kill(h: Hero, d: Derived, m: Mob) {
        m.alive = false
        m.respawn = 3.5f
        if (targetMob == m.uid) targetMob = -1
        val acc = game.acc
        val xp = m.def.xp * d.xpMult
        val ups = h.addXp(xp)
        text(m.x, m.y + 55f * m.def.size, "+${fmt(xp)} XP", 0xFFB57BFF)
        if (ups > 0) levelUp(h)
        val cr = m.def.credits * (0.8 + Random.nextDouble() * 0.4)
        acc.credits += cr
        lootFx(m.x, m.y + 10f, 0xFFFFD25A)
        for (dr in m.def.drops) {
            if (Random.nextDouble() < dr.chance * d.drop) {
                acc.add(dr.item, 1)
                val idef = item(dr.item) ?: continue
                lootFx(m.x, m.y + 10f, idef.color)
                if (idef.type == ItemType.GEAR) game.toast("Rare drop: ${idef.name}!")
            }
        }
        acc.mapKills[mapIdx] = acc.mapKills[mapIdx] + 1
        if (m.def.boss) {
            bossDown = true
            acc.queenKills++
            acc.add("queen_jelly", 2)
            if (Random.nextDouble() < 0.25 * d.drop) {
                val w = weaponId("queen", h.cls)
                acc.add(w, 1); game.toast("LEGENDARY: ${item(w)?.name}!")
            }
            if (Random.nextDouble() < 0.15 * d.drop) {
                acc.add("queen_crown", 1); game.toast("LEGENDARY: Queen's Crown!")
            }
            mobs.filter { it.alive }.forEach { it.alive = false; it.respawn = 9999f }
            text(m.x, 140f, "HIVE QUEEN DEFEATED", 0xFFFF5BE1, true)
            bursts.add(Burst(m.x, 40f, 200f, 0xFFFF5BE1, 1.2f))
            game.toast("Hive Queen defeated! Walk left to leave.")
        }
        game.dirty = true
    }

    private fun levelUp(h: Hero) {
        text(px, 90f, "LEVEL UP! Lv ${h.lvl}", 0xFFFFD25A, true)
        bursts.add(Burst(px, 30f, 70f, 0xFFFFD25A, 0.8f))
        hp = h.derived().maxHp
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
        nodeProgress[targetNode] += h.power(node.skill, d)
        bursts.add(Burst(spot.x, 14f, 12f, node.color, 0.2f))
        var n = 0
        while (nodeProgress[targetNode] >= node.hardness && n < 5) {
            nodeProgress[targetNode] -= node.hardness
            n++
        }
        if (n > 0) {
            game.acc.add(node.item, n)
            val ups = h.addSkillXp(node.skill, node.xp * n)
            text(spot.x, 60f, "+$n ${item(node.item)?.name ?: ""}", node.color)
            repeat(n) { lootFx(spot.x, 20f, node.color) }
            if (ups > 0) {
                text(px, 90f, "${node.skill.title.uppercase()} Lv ${h.skillLvl[node.skill]}", 0xFF4DFFA6, true)
                game.dirty = true
            }
        }
    }

    private fun updateMobs(dt: Float, d: Derived) {
        val queen = queen
        for (m in mobs) {
            if (!m.alive) {
                if (m.def.boss) continue
                m.respawn -= dt
                if (m.respawn <= 0f) {
                    m.alive = true
                    m.hp = m.def.hp
                    m.aggro = false
                    m.x = freeX()
                    m.atkCd = 1.5f
                }
                continue
            }
            m.anim += dt
            m.flash = max(0f, m.flash - dt)
            m.atkCd -= dt
            val dx = px - m.x
            val contact = 18f + 14f * m.def.size
            if (m.aggro && dead <= 0f) {
                if (abs(dx) > contact - 4f) m.x += sign(dx) * m.def.speed * 1.2f * dt
                m.dir = sign(dx)
            } else {
                m.wander -= dt
                if (m.wander <= 0f) {
                    m.resting = Random.nextFloat() < 0.35f
                    m.dir = if (Random.nextBoolean()) 1f else -1f
                    m.wander = 1f + Random.nextFloat() * 2.5f
                }
                if (!m.resting) m.x += m.dir * m.def.speed * 0.5f * dt
                if (m.x < 60f) { m.x = 60f; m.dir = 1f }
                if (m.x > map.width - 60f) { m.x = map.width - 60f; m.dir = -1f }
            }
            if (m.aggro && dead <= 0f && abs(dx) < contact && m.atkCd <= 0f && !m.def.boss) {
                m.atkCd = 1.6f
                hurtPlayer(mitigate(m.def.atk, d.def) * (0.85 + Random.nextDouble() * 0.3))
            }
        }
        if (queen != null && queen.alive && dead <= 0f) bossLogic(queen, d, dt)
        else slamWarn = 0f
    }

    private fun bossLogic(q: Mob, d: Derived, dt: Float) {
        if (abs(px - q.x) < 60f && q.atkCd <= 0f) {
            q.atkCd = 1.8f
            hurtPlayer(mitigate(q.def.atk, d.def))
        }
        if (slamWarn > 0f) {
            slamWarn -= dt
            if (slamWarn <= 0f) {
                bursts.add(Burst(q.x, 0f, 230f, 0xFFFF4D6D, 0.6f))
                if (abs(px - q.x) < 230f) hurtPlayer(mitigate(q.def.atk * 3.5, d.def))
                slamT = 7f
            }
        } else {
            slamT -= dt
            if (slamT <= 0f) {
                slamWarn = 1.7f
                text(q.x, 160f, "ROYAL SLAM!", 0xFFFF4D6D, true)
            }
        }
        spawnT -= dt
        if (spawnT <= 0f) {
            spawnT = 12f
            val drones = mobs.count { it.alive && !it.def.boss }
            if (drones < 4) {
                mobs.removeAll { !it.alive && !it.def.boss }
                repeat(2) { spawnMob(MONSTERS.getValue("hive_drone"), q.x - 40f + Random.nextFloat() * 80f) }
                mobs.forEach { if (it.alive) it.aggro = true }
            }
        }
        // drones in the chamber don't respawn on their own
        mobs.filter { !it.alive && !it.def.boss }.forEach { it.respawn = 9999f }
    }

    private fun hurtPlayer(dmg: Double) {
        hp -= dmg
        text(px, 70f, "-${fmt(dmg)}", 0xFFFF4D6D)
        if (hp <= 0) {
            hp = 0.0
            dead = 3f
            targetMob = -1; targetNode = -1; targetX = null
            projs.clear()
            text(px, 100f, "KNOCKED OUT", 0xFFFF4D6D, true)
            mobs.forEach { it.aggro = false }
        }
    }

    private fun updateFx(dt: Float) {
        texts.removeAll { it.life -= dt; it.y += 32f * dt; it.life <= 0f }
        bursts.removeAll { it.life -= dt; it.life <= 0f }
        val li = loots.iterator()
        while (li.hasNext()) {
            val l = li.next()
            l.t += dt
            if (l.t < 0.35f) {
                l.x += l.vx * dt
                l.y += l.vy * dt
                l.vy -= 400f * dt
                if (l.y < 4f) { l.y = 4f; l.vy = 0f }
            } else {
                val k = min(1f, dt * 10f)
                l.x += (px - l.x) * k
                l.y += (24f - l.y) * k
            }
            if (l.t > 0.8f) li.remove()
        }
    }

    /** What the hero is doing right now, for AFK parking. */
    fun currentActivity(): Pair<Activity, Int> = when {
        targetNode >= 0 -> Activity.GATHER to targetNode
        map.town || map.boss -> Activity.IDLE to -1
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
