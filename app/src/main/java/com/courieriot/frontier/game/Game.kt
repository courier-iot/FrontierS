package com.courieriot.frontier.game

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

class AfkReport(
    val heroName: String,
    val seconds: Double,
    val where: String,
    val activity: Activity,
) {
    var xp = 0.0
    var levels = 0
    var credits = 0.0
    var kills = 0
    var skill: Skill? = null
    var skillXp = 0.0
    var skillLevels = 0
    val items = LinkedHashMap<String, Int>()
    var note: String? = null
    val empty: Boolean get() = xp < 1 && credits < 1 && items.isEmpty() && skillXp < 1
}

class Game {
    var acc = Account()
    val world = World(this)
    var dirty = false
    var toastMsg: String? = null
    var openStation: StationKind? = null
    var toastT = 0f
    val pendingReports = mutableListOf<AfkReport>()

    val hero: Hero? get() = acc.heroes.getOrNull(acc.active)

    fun toast(s: String) {
        toastMsg = s
        toastT = 2.6f
    }

    private var refillT = 0f

    fun step(dt: Float) {
        refillT -= dt
        if (refillT <= 0f) {
            refillT = 5f
            acc.refillTeleports(System.currentTimeMillis())
        }
        world.step(dt)
        if (toastT > 0f) {
            toastT -= dt
            if (toastT <= 0f) toastMsg = null
        }
    }

    // ---------------- heroes ----------------

    fun createHero(name: String, cls: Cls) {
        if (acc.heroes.isNotEmpty() && !canRecruit()) return
        parkActive()
        val h = Hero(name.ifBlank { cls.title }.take(14), cls)
        h.equip[Slot.WEAPON] = weaponId("copper", cls)
        if (acc.heroes.isEmpty()) {
            acc.add("med_gel", 5)
            acc.add("copper_pick", 1)
            acc.add("copper_sickle", 1)
        }
        acc.heroes.add(h)
        acc.seenItems.add(weaponId("copper", cls))
        acc.active = acc.heroes.size - 1
        h.map = TOWN
        world.enter(TOWN, 300f)
        world.invalidateStats()
        world.hp = h.derived().maxHp
        dirty = true
        toast("Welcome to Kepler-9, ${h.name}!")
    }

    /** Store where the active hero is and what it's doing, then start its AFK clock. */
    fun parkActive() {
        val h = hero ?: return
        val (a, n) = world.currentActivity()
        h.map = world.mapIdx
        h.activity = a
        h.nodeIdx = n
        h.afkSince = System.currentTimeMillis()
    }

    fun switchHero(i: Int) {
        if (i == acc.active || i !in acc.heroes.indices) return
        parkActive()
        acc.active = i
        val h = acc.heroes[i]
        world.invalidateStats()
        claimAfk(h)
        resumeHero(h)
        dirty = true
    }

    /** Put the active hero back into the live world where it was parked. */
    fun resumeHero(h: Hero) {
        val idx = if (h.map == BOSS_MAP) BOSS_MAP - 1 else h.map.coerceIn(0, MAPS.size - 1)
        h.map = idx
        val spot = MAPS[idx].nodes.getOrNull(h.nodeIdx)
        world.enter(idx, spot?.x?.minus(28f) ?: 120f, spot?.plat ?: 0)
        if (h.activity == Activity.GATHER && spot != null) world.targetNode = h.nodeIdx
        world.hp = h.derived().maxHp
        h.afkSince = System.currentTimeMillis()
    }

    // ---------------- travel ----------------

    fun mapUnlocked(i: Int): Boolean = acc.mapUnlocked(i, hero)

    fun unlockText(i: Int): String {
        val m = MAPS[i]
        val parts = ArrayList<String>()
        if (m.killsOn >= 0) parts.add("${minOf(acc.mapKills[m.killsOn], m.unlockKills)}/${m.unlockKills} kills in ${MAPS[m.killsOn].name}")
        if (m.reqSkill != null) parts.add("${m.reqSkill.title} Lv ${m.reqSkillLvl}")
        if (i == BOSS_MAP) parts.add("a Hive Sigil to enter")
        return if (parts.isEmpty()) "Open" else parts.joinToString(" · ")
    }

    fun lockReason(i: Int): String {
        val m = MAPS[i]
        return when {
            !mapUnlocked(i) -> "${m.name} locked: ${unlockText(i)}"
            i == BOSS_MAP && acc.count("hive_sigil") == 0 -> "Need a Hive Sigil (craft it at the Forge)"
            else -> ""
        }
    }

    fun canTravel(i: Int): Boolean = mapUnlocked(i) && (i != BOSS_MAP || acc.count("hive_sigil") > 0 || world.mapIdx == BOSS_MAP)

    /** Teleports are free to the Landing Zone; everywhere else costs one charge. */
    fun teleportCost(i: Int): Int = if (i == TOWN) 0 else 1

    fun canTeleport(i: Int): Boolean =
        i != world.mapIdx && i in acc.seenMaps && canTravel(i) && acc.teleports >= teleportCost(i)

    fun teleport(i: Int): Boolean {
        if (!canTeleport(i)) {
            when {
                i !in acc.seenMaps -> toast("Travel there on foot first")
                !canTravel(i) -> toast(lockReason(i))
                acc.teleports < teleportCost(i) -> toast("No teleports left. +$TELEPORTS_PER_DAY every 24h")
            }
            return false
        }
        val cost = teleportCost(i)
        if (!travel(i)) return false
        acc.teleports -= cost
        return true
    }

    fun recipeKnown(r: Recipe): Boolean = acc.seen(r.out) || r.cost.any { acc.seen(it.first) }
    fun shopVisible(e: ShopEntry): Boolean = e.needs == null || acc.seen(e.needs)
    fun canRecruit(): Boolean = acc.heroes.size < acc.slotsUnlocked

    fun travel(i: Int, x: Float? = null): Boolean {
        if (i == world.mapIdx) return true
        if (!canTravel(i)) return false
        if (i == BOSS_MAP) {
            acc.take("hive_sigil", 1)
            toast("The Hive Sigil dissolves... the Queen awakens!")
        }
        world.enter(i, x)
        dirty = true
        return true
    }

    // ---------------- stats & talents ----------------

    fun addStat(s: Int, n: Int = 1) {
        val h = hero ?: return
        val k = min(n, h.statPts)
        if (k <= 0) return
        h.stats[s] += k
        h.statPts -= k
        dirty = true
    }

    fun autoStats() {
        val h = hero ?: return
        if (h.statPts <= 0) return
        // 2 parts main stat, 1 part split STR / LUK
        val pts = h.statPts
        val main = (pts * 2) / 3
        h.stats[h.cls.mainStat] += main
        val rest = pts - main
        val side = if (h.cls.mainStat == 0) 3 else 0
        h.stats[side] += (rest + 1) / 2
        h.stats[3] += rest / 2
        h.statPts = 0
        dirty = true
    }

    fun addTalent(id: String, n: Int = 1) {
        val h = hero ?: return
        val t = TALENT_BY_ID[id] ?: return
        if (t.cls != null && t.cls != h.cls) return
        val k = min(n, min(h.talentPts, t.max - h.talent(id)))
        if (k <= 0) return
        h.talents[id] = h.talent(id) + k
        h.talentPts -= k
        dirty = true
    }

    fun resetTalents() {
        val h = hero ?: return
        val cost = talentResetCost(h)
        if (acc.credits < cost) { toast("Need ${fmt(cost)} credits"); return }
        acc.credits -= cost
        h.talentPts += h.talents.values.sum()
        h.talents.clear()
        dirty = true
    }

    fun talentResetCost(h: Hero): Double = 50.0 * h.lvl

    // ---------------- items ----------------

    fun equip(id: String) {
        val h = hero ?: return
        val d = item(id) ?: return
        val slot = d.slot ?: return
        if (!h.canEquip(d)) {
            toast(if (d.cls != null && d.cls != h.cls) "${d.cls.title} only" else "Needs Lv ${d.lvl}")
            return
        }
        if (!acc.take(id, 1)) return
        h.equip[slot]?.let { acc.add(it, 1) }
        h.equip[slot] = id
        clampHp()
        dirty = true
    }

    fun unequip(slot: Slot) {
        val h = hero ?: return
        val id = h.equip.remove(slot) ?: return
        acc.add(id, 1)
        clampHp()
        dirty = true
    }

    private fun clampHp() {
        val h = hero ?: return
        world.hp = min(world.hp, h.derived().maxHp)
    }

    fun buy(id: String, price: Int, n: Int = 1) {
        val total = price.toDouble() * n
        if (acc.credits < total) { toast("Not enough credits"); return }
        acc.credits -= total
        acc.add(id, n)
        dirty = true
    }

    fun sell(id: String, n: Int) {
        val d = item(id) ?: return
        val k = min(n, acc.count(id))
        if (k <= 0) return
        acc.take(id, k)
        acc.credits += d.value.toDouble() * k
        dirty = true
    }

    fun canCraft(r: Recipe): Boolean =
        acc.credits >= r.credits && r.cost.all { (id, n) -> acc.count(id) >= n }

    fun craft(r: Recipe, times: Int = 1) {
        val h = hero ?: return
        var made = 0
        var bonus = 0
        var ups = 0
        val chance = h.power(Skill.SMITHING)
        repeat(times) {
            if (!canCraft(r)) return@repeat
            r.cost.forEach { (id, n) -> acc.take(id, n) }
            acc.credits -= r.credits
            var q = r.qty
            if (Random.nextDouble() < chance) { q += r.qty; bonus += r.qty }
            acc.add(r.out, q)
            made += q
            val value = r.cost.sumOf { (id, n) -> (item(id)?.value ?: 1) * n } + r.credits / 10
            ups += h.addSkillXp(Skill.SMITHING, 4.0 + value * 0.4)
        }
        if (made > 0) {
            toast("Forged ${made}x ${item(r.out)?.name}" + (if (bonus > 0) " (+$bonus bonus!)" else "") + (if (ups > 0) " · Smithing Lv ${h.skillLvl[Skill.SMITHING]}" else ""))
            world.invalidateStats()
            dirty = true
        }
    }

    // ---------------- AFK ----------------

    private fun roundRand(x: Double): Int {
        val f = floor(x)
        return f.toInt() + if (Random.nextDouble() < x - f) 1 else 0
    }

    /** Estimated kills per hour for a hero fighting on a map (before AFK rate). */
    fun fightRate(h: Hero, mapIdx: Int, d: Derived = h.derived()): Double {
        val m = MAPS[mapIdx]
        if (m.mobs.isEmpty()) return 0.0
        var perHour = 0.0
        for (id in m.mobs) {
            val md = MONSTERS.getValue(id)
            val aoeBonus = if (h.cls == Cls.VOIDMAGE) 1.6 else 1.0 + d.cleave
            val tKill = md.hp / (d.dps * aoeBonus) + 1.2
            if (tKill > 45.0) continue
            val incoming = mitigate(md.atk, d.def) / 1.6 - d.maxHp * d.regen
            val survive = if (incoming <= 0) 1.0 else min(1.0, (d.maxHp / incoming) / (tKill * 3.0))
            perHour += 3600.0 / tKill * survive
        }
        return perHour / m.mobs.size
    }

    fun afkRatePerHour(h: Hero): String {
        val d = h.derived()
        return when (h.activity) {
            Activity.FIGHT -> "${fmt(fightRate(h, h.map, d) * d.afk)} kills/hr"
            Activity.GATHER -> {
                val spot = MAPS[h.map].nodes.getOrNull(h.nodeIdx) ?: return "-"
                val node = NODES.getValue(spot.node)
                val perHr = 3600.0 / 1.1 * h.power(node.skill, d) / node.hardness * d.afk
                "${fmt(perHr)} ${item(node.item)?.name}/hr"
            }
            Activity.IDLE -> "resting"
        }
    }

    fun claimAfk(h: Hero, now: Long = System.currentTimeMillis()) {
        val secs = min(AFK_CAP_SECONDS, max(0.0, (now - h.afkSince) / 1000.0))
        h.afkSince = now
        if (secs < 30) return
        val r = simulateAfk(h, secs)
        if (r != null && !r.empty) pendingReports.add(r)
        dirty = true
    }

    private fun simulateAfk(h: Hero, secs: Double): AfkReport? {
        val d = h.derived()
        val m = MAPS[h.map.coerceIn(0, MAPS.size - 1)]
        val r = AfkReport(h.name, secs, m.name, h.activity)
        when (h.activity) {
            Activity.IDLE -> return r
            Activity.FIGHT -> {
                if (m.mobs.isEmpty()) return r
                val totalKills = fightRate(h, h.map, d) * secs / 3600.0 * d.afk
                if (totalKills < 0.5) {
                    r.note = "Too weak to farm here. Gear up or pick an easier map."
                    return r
                }
                val per = totalKills / m.mobs.size
                for (id in m.mobs) {
                    val md = MONSTERS.getValue(id)
                    val k = roundRand(per)
                    r.kills += k
                    acc.monsterKills[id] = (acc.monsterKills[id] ?: 0) + k
                    r.xp += k * md.xp * d.xpMult
                    r.credits += k * md.credits.toDouble()
                    for (dr in md.drops) {
                        val n = roundRand(k * dr.chance * d.drop)
                        if (n > 0) {
                            r.items[dr.item] = (r.items[dr.item] ?: 0) + n
                            acc.seenDrops.getOrPut(id) { HashSet() }.add(dr.item)
                        }
                    }
                }
                acc.mapKills[h.map] += r.kills
            }
            Activity.GATHER -> {
                val spot = m.nodes.getOrNull(h.nodeIdx) ?: return r
                val node = NODES.getValue(spot.node)
                if ((h.skillLvl[node.skill] ?: 1) < node.lvl) return r
                val swings = secs / 1.1 * d.afk
                val n = roundRand(swings * h.power(node.skill, d) / node.hardness)
                if (n > 0) r.items[node.item] = n
                r.skill = node.skill
                r.skillXp = n * node.xp * h.skillXpMult(node.skill)
                r.skillLevels = h.addSkillXp(node.skill, n * node.xp)
            }
        }
        r.levels = h.addXp(r.xp)
        acc.credits += r.credits
        r.items.forEach { (id, n) -> acc.add(id, n) }
        return r
    }

    /** Called when the app returns after being closed/backgrounded. */
    fun returnFromAway(now: Long) {
        val h = hero ?: return
        claimAfk(h, now)
    }
}
