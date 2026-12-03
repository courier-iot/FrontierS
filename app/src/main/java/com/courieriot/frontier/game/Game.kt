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
    var shards = 0
    var lost = 0
    /** Seconds of the time away spent with a full bag (loot lost). */
    var bagFullFor = 0.0
    val empty: Boolean get() = xp < 1 && credits < 1 && items.isEmpty() && skillXp < 1
}

const val SIM_STEP = 1f / 60f

/** "3h 20m", "12m", "40s". */
fun fmtDuration(secs: Double): String {
    val s = secs.toLong()
    return when {
        s >= 3600 -> "${s / 3600}h ${(s % 3600) / 60}m"
        s >= 60 -> "${s / 60}m"
        else -> "${s}s"
    }
}

/** Highest monster level on a map, used as its recommended level (0 for maps without monsters). */
fun stageLevel(map: Int): Int = MAPS.getOrNull(map)?.mobs?.maxOfOrNull { MONSTERS[it]?.lvl ?: 0 } ?: 0

/** XP multiplier the hero gets on [map] from being out-leveled (1.0 = full XP). */
fun stageXpMult(heroLvl: Int, map: Int): Double {
    val lv = stageLevel(map)
    return if (lv <= 0) 1.0 else outlevelMult(heroLvl, lv)
}

class Game {
    var acc = Account()
        set(v) {
            field = v
            GearReg.map = v.gear
        }

    init {
        GearReg.map = acc.gear
    }
    val world = World(this)
    var dirty = false
    var toastMsg: String? = null
    var openStation: StationKind? = null
    val sfxQueue = ArrayDeque<Sfx>()
    val hapticQueue = ArrayDeque<Int>()
    /** Gameplay toggles mirrored from the settings screen. */
    var autoDeposit = true
    var autoSkills = true
    /** Last item touched by the enhancer (its id can change when a plain item becomes an instance). */
    var lastEnhanced: String? = null
    private var tickT = 0f
    private var simAcc = 0f
    var toastT = 0f
    val pendingReports = mutableListOf<AfkReport>()

    val hero: Hero? get() = acc.heroes.getOrNull(acc.active)

    fun toast(s: String) {
        toastMsg = s
        toastT = 2.6f
    }

    private var refillT = 0f

    /** Live XP / credits / kills / drops per hour where the hero stands. */
    val rates = Rates()

    fun step(dt: Float) {
        rates.tick(this, dt)
        refillT -= dt
        if (refillT <= 0f) {
            refillT = 5f
            acc.refillTeleports(System.currentTimeMillis())
        }
        tickT -= dt
        if (tickT <= 0f) {
            tickT = 1f
            tickRefinery()
            recomputeBoosts()
            tickEffects()
        }
        // fixed 60 Hz simulation: identical behaviour on every phone and frame rate
        simAcc += dt
        var n = 0
        while (simAcc >= SIM_STEP && n < 6) {
            world.step(SIM_STEP)
            simAcc -= SIM_STEP
            n++
        }
        if (n == 6) simAcc = 0f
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
        // every starfarer starts with rank 1 of their first attack, already on the hotbar
        talentsFor(h).firstOrNull { it.cls == cls && it.lvl <= 1 }?.let { s ->
            for (l in h.loadouts) { l.ranks[s.id] = 1; l.bar[0] = s.id }
            h.talentPtsEarned = 1
        }
        val first = acc.heroes.isEmpty()
        acc.heroes.add(h)
        if (first) {
            stash(h, "med_gel", 5)
            stash(h, "copper_pick", 1)
            stash(h, "copper_sickle", 1)
            startQuest()
        }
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
        sound(Sfx.PORTAL)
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
            i == BOSS_MAP && invCount("hive_sigil") == 0 -> "Carry a Hive Sigil to enter (craft it at the Forge)"
            else -> ""
        }
    }

    fun canTravel(i: Int): Boolean = mapUnlocked(i) && (i != BOSS_MAP || invCount("hive_sigil") > 0 || world.mapIdx == BOSS_MAP)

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
            spendCarried("hive_sigil", 1)
            toast("The Hive Sigil dissolves... the Queen awakens!")
        }
        world.enter(i, x)
        if (MAPS[i].town && autoDeposit) depositAll(materialsOnly = true)
        sound(Sfx.PORTAL)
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

    // ---------------- items ----------------

    fun equip(id: String) {
        val h = hero ?: return
        val d = item(id) ?: return
        val slot = d.slot ?: return
        if (!h.canEquip(d)) {
            toast(if (d.cls != null && d.cls != h.cls) "${d.cls.title} only" else "Needs Lv ${d.lvl}")
            return
        }
        if (!spend(id, 1)) return
        h.equip[slot]?.let { give(it, 1) }
        h.equip[slot] = id
        world.invalidateStats()
        sound(Sfx.UI)
        clampHp()
        dirty = true
    }

    fun unequip(slot: Slot) {
        val h = hero ?: return
        val id = h.equip.remove(slot) ?: return
        give(id, 1)
        world.invalidateStats()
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
        give(id, n)
        sound(Sfx.COIN)
        dirty = true
    }

    /** Sells from the active hero's inventory, or from the chest when [fromChest]. */
    fun sell(id: String, n: Int, fromChest: Boolean = false) {
        val d = item(id) ?: return
        val h = hero ?: return
        val owned = if (fromChest) acc.count(id) else (h.inv[id] ?: 0)
        val k = min(n, owned)
        if (k <= 0) return
        if (fromChest) acc.take(id, k) else if (k == owned) h.inv.remove(id) else h.inv[id] = owned - k
        acc.credits += gearValue(id) * k
        cleanupGear(id)
        sound(Sfx.COIN)
        dirty = true
    }

    fun canCraft(r: Recipe): Boolean =
        acc.credits >= r.credits && r.cost.all { (id, n) -> have(id) >= n }

    fun craft(r: Recipe, times: Int = 1) {
        val h = hero ?: return
        var made = 0
        var bonus = 0
        var ups = 0
        val chance = (h.power(Skill.SMITHING) + world.buff("forge")).coerceAtMost(0.9)
        repeat(times) {
            if (!canCraft(r)) return@repeat
            r.cost.forEach { (id, n) -> spend(id, n) }
            acc.credits -= r.credits
            var q = r.qty
            if (Random.nextDouble() < chance) { q += r.qty; bonus += r.qty }
            giveGear(r.out, q, roll = true)
            acc.bump("forge:${r.out}", q.toLong())
            acc.bump("forge:any", q.toLong())
            made += q
            val value = r.cost.sumOf { (id, n) -> (item(id)?.value ?: 1) * n } + r.credits / 10
            ups += h.addSkillXp(Skill.SMITHING, 4.0 + value * 0.4)
        }
        if (made > 0) {
            sound(Sfx.CRAFT)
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
            // skills on auto add roughly 20% more damage
            val aoeBonus = (if (h.cls == Cls.VOIDMAGE) 1.6 else 1.0 + d.cleave) * 1.2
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
            Activity.FIGHT -> {
                val m = h.measured["fight:${h.map}"]
                "${fmt((m ?: fightRate(h, h.map, d)) * d.afk)} kills/hr" + if (m != null) " (measured)" else " (est.)"
            }
            Activity.GATHER -> {
                val spot = MAPS[h.map].nodes.getOrNull(h.nodeIdx) ?: return "-"
                val node = NODES.getValue(spot.node)
                val m = h.measured["gather:${h.map}:${h.nodeIdx}"]
                val perHr = (m ?: (3600.0 / 1.1 * h.power(node.skill, d) / node.hardness)) * d.afk
                "${fmt(perHr)} ${item(node.item)?.name}/hr" + if (m != null) " (measured)" else " (est.)"
            }
            Activity.IDLE -> "resting"
        }
    }

    /** Collects AFK gains for every hero at once (offline summary). */
    fun claimAllAfk(now: Long = System.currentTimeMillis()) {
        for (h in acc.heroes) claimAfk(h, now)
    }

    fun claimAfk(h: Hero, now: Long = System.currentTimeMillis()) {
        val secs = min(AFK_CAP_SECONDS, max(0.0, (now - h.afkSince) / 1000.0))
        h.afkSince = now
        if (secs < 30) return
        val r = simulateAfk(h, secs)
        if (r != null && !r.empty) pendingReports.add(r)
        dirty = true
    }

    /**
     * Roughly how long the active hero can idle before their bag overflows, or null if it won't within
     * the 24h idle cap. Runs the normal idle simulation on a throwaway copy of the save.
     */
    fun predictBagFullSecs(): Double? {
        val h0 = hero ?: return null
        val idx = acc.heroes.indexOf(h0)
        val text = Save.encode(acc)
        val realGear = GearReg.map
        try {
            for (hours in doubleArrayOf(0.5, 1.0, 2.0, 3.0, 4.0, 6.0, 8.0, 12.0, 16.0, 24.0)) {
                val copy = Save.decode(text) ?: return null
                val g = Game()
                g.acc = copy
                val h = copy.heroes.getOrNull(idx) ?: return null
                val r = g.simulateAfk(h, hours * 3600.0) ?: return null
                if (r.lost > 0) return (hours * 3600.0 - r.bagFullFor).coerceAtLeast(60.0)
            }
            return null
        } finally {
            GearReg.map = realGear
        }
    }

    /** Milliseconds from [now] until every furnace has finished its queue (0 if idle). */
    fun furnacesDoneInMs(now: Long = System.currentTimeMillis()): Long {
        var latest = 0L
        for (f in acc.furnaces) {
            val r = REFINES.firstOrNull { it.bar == f.bar } ?: continue
            if (f.queued <= 0) continue
            val per = (refineSecs(r) * 1000).toLong()
            latest = max(latest, f.started + per * f.queued - now)
        }
        return latest
    }

    private fun simulateAfk(h: Hero, secs: Double): AfkReport? {
        val d = h.derived()
        val m = MAPS[h.map.coerceIn(0, MAPS.size - 1)]
        val r = AfkReport(h.name, secs, m.name, h.activity)
        when (h.activity) {
            Activity.IDLE -> return r
            Activity.FIGHT -> {
                if (m.mobs.isEmpty()) return r
                val perHour = h.measured["fight:${h.map}"] ?: fightRate(h, h.map, d)
                val totalKills = perHour * secs / 3600.0 * d.afk
                if (totalKills < 0.5) {
                    r.note = "Too weak to farm here. Gear up or pick an easier map."
                    return r
                }
                val per = totalKills / m.mobs.size
                val xpPool = ArrayList<Pair<Int, Double>>()
                for (id in m.mobs) {
                    val md = MONSTERS.getValue(id)
                    val k = roundRand(per)
                    r.kills += k
                    acc.monsterKills[id] = (acc.monsterKills[id] ?: 0) + k
                    xpPool.add(md.lvl to k * md.xp * d.xpMult)
                    r.credits += k * md.credits.toDouble() * CREDIT_SCALE * d.creditMult
                    acc.bump("kill:$id", k.toLong())
                    val sh = roundRand(k * SHARD_CHANCE * d.shardMult * d.drop)
                    if (sh > 0) {
                        addShards(id, sh)
                        r.shards += sh
                    }
                    val stars = roundRand(k * STAR_CHANCE * d.drop)
                    if (stars > 0) r.items["star_fragment"] = (r.items["star_fragment"] ?: 0) + stars
                    for (dr in md.drops) {
                        val n = roundRand(k * dr.chance * d.drop)
                        if (n > 0) {
                            r.items[dr.item] = (r.items[dr.item] ?: 0) + n
                            acc.seenDrops.getOrPut(id) { HashSet() }.add(dr.item)
                        }
                    }
                }
                acc.mapKills[h.map] += r.kills
                // award XP in slices so the out-level penalty follows the hero's level as they climb
                val slices = 40
                var lv = h.lvl
                var xpSim = h.xp
                for (sl in 0 until slices) {
                    for ((mlv, base) in xpPool) {
                        val add = base / slices * outlevelMult(lv, mlv)
                        r.xp += add
                        xpSim += add
                        while (xpSim >= xpToLevel(lv)) { xpSim -= xpToLevel(lv); lv++ }
                    }
                }
            }
            Activity.GATHER -> {
                val spot = m.nodes.getOrNull(h.nodeIdx) ?: return r
                val node = NODES.getValue(spot.node)
                if ((h.skillLvl[node.skill] ?: 1) < node.lvl) return r
                val measured = h.measured["gather:${h.map}:${h.nodeIdx}"]
                val n = if (measured != null) {
                    roundRand(measured * secs / 3600.0 * d.afk)
                } else {
                    roundRand(secs / 1.1 * d.afk * h.power(node.skill, d) / node.hardness)
                }
                if (n > 0) r.items[node.item] = n
                acc.bump("gather:${node.item}", n.toLong())
                acc.bump("gather:any", n.toLong())
                r.skill = node.skill
                r.skillXp = n * node.xp * h.skillXpMult(node.skill)
                r.skillLevels = h.addSkillXp(node.skill, n * node.xp)
            }
        }
        r.levels = h.addXp(r.xp)
        acc.credits += r.credits
        var lost = 0
        r.items.forEach { (id, n) ->
            if (item(id)?.slot != null) {
                repeat(n) { lost += stash(h, mintGear(id), 1) }
            } else lost += stash(h, id, n)
        }
        if (lost > 0) {
            r.lost = lost
            // items arrive evenly over the time away, so the share that fit says roughly when the bag filled
            val total = r.items.values.sum().coerceAtLeast(1)
            val fullAfter = r.seconds * (total - lost).toDouble() / total
            r.bagFullFor = (r.seconds - fullAfter).coerceAtLeast(0.0)
            r.note = (r.note?.let { "$it " } ?: "") +
                "Your bag filled up about ${fmtDuration(fullAfter)} in, so the last ${fmtDuration(r.bagFullFor)} of loot " +
                "($lost items) was lost. Deposit in town, turn on auto-sell, or get a bigger bag."
        }
        return r
    }

    /** Called when the app returns after being closed/backgrounded. */
    fun returnFromAway(now: Long) {
        val h = hero ?: return
        claimAfk(h, now)
    }
}
