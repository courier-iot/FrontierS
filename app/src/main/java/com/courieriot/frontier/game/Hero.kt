package com.courieriot.frontier.game

/** Account-wide bonuses (monster shards) shared by every hero. */
object Boosts {
    var account: Map<String, Double> = emptyMap()
}

/** Gear instance rolls for the loaded account (points at Account.gear). */
object GearReg {
    var map: HashMap<String, GearRoll> = HashMap()
    fun get(id: String): GearRoll? = if ('#' in id) map[id] else null
    fun plus(id: String): Int = get(id)?.plus ?: 0
}

class Hero(var name: String, val cls: Cls) {
    var lvl = 1
    var sub: Sub? = null
    /** Personal inventory (distinct item kinds limited by slots). */
    val inv = LinkedHashMap<String, Int>()
    /** Measured real-play rates per hour, used for accurate AFK gains. */
    val measured = HashMap<String, Double>()
    var xp = 0.0
    val stats = intArrayOf(5, 5, 5, 5)
    var statPts = 0
    var talentPts = 0
    val talents = mutableMapOf<String, Int>()
    val equip = mutableMapOf<Slot, String>()
    val skillLvl = mutableMapOf(Skill.MINING to 1, Skill.HARVEST to 1, Skill.SMITHING to 1)
    val skillXp = mutableMapOf(Skill.MINING to 0.0, Skill.HARVEST to 0.0, Skill.SMITHING to 0.0)

    fun affinity(s: Skill): Boolean = cls.affinity == s
    fun skillXpMult(s: Skill): Double = if (affinity(s)) AFFINITY_XP else 1.0
    private fun skillPowMult(s: Skill): Double = if (affinity(s)) AFFINITY_POWER else 1.0

    // where this hero is parked while AFK
    var map = TOWN
    var activity = Activity.IDLE
    var nodeIdx = -1
    var afkSince = System.currentTimeMillis()

    fun talent(id: String): Int = talents[id] ?: 0

    fun gear(): List<ItemDef> = equip.values.mapNotNull { item(it) }

    fun bonus(key: String): Double {
        var b = 0.0
        for ((id, lv) in talents) {
            val t = TALENT_BY_ID[id] ?: continue
            if (t.eff == key) b += t.per * lv
        }
        for (id in equip.values) {
            val g = item(id) ?: continue
            b += g.bonus[key] ?: 0.0
            GearReg.get(id)?.bonus?.get(key)?.let { b += it }
        }
        sub?.passive?.get(key)?.let { b += it }
        Boosts.account[key]?.let { b += it }
        return b
    }

    fun derived(): Derived {
        var atk = 0.0
        var gDef = 0.0
        var gHp = 0.0
        for (id in equip.values) {
            val g = item(id) ?: continue
            val m = 1.0 + PLUS_STEP * GearReg.plus(id)
            atk += g.atk * m
            gDef += g.def * m
            gHp += g.hp * m
        }
        val main = stats[cls.mainStat]
        val pick = equip[Slot.PICK]?.let { id -> (item(id)?.power ?: 0) * (1.0 + PLUS_STEP * GearReg.plus(id)) } ?: 0.0
        val sickle = equip[Slot.SICKLE]?.let { id -> (item(id)?.power ?: 0) * (1.0 + PLUS_STEP * GearReg.plus(id)) } ?: 0.0
        return Derived(
            dmg = (2.0 + atk + main * 1.5 + lvl * 0.5) * (1.0 + bonus("dmg")),
            maxHp = (40.0 + lvl * 8 + stats[0] * 4 + gHp) * (1.0 + bonus("hp")),
            def = gDef + bonus("def"),
            crit = (0.05 + stats[1] * 0.002 + bonus("crit")).coerceAtMost(0.8),
            critDmg = 1.5 + bonus("critd"),
            atkInterval = (cls.atkTime / (1.0 + stats[1] * 0.002 + bonus("atkspd"))).toFloat(),
            move = (130.0 * (1.0 + bonus("move"))).toFloat(),
            drop = 1.0 + stats[3] * 0.01 + bonus("drop"),
            xpMult = 1.0 + stats[2] * 0.005 + bonus("xp"),
            afk = (0.20 + bonus("afk")).coerceAtMost(1.0),
            minePow = (1.0 + pick + (skillLvl[Skill.MINING] ?: 1) * 0.5) * (1.0 + bonus("mine")) * skillPowMult(Skill.MINING),
            harvPow = (1.0 + sickle + (skillLvl[Skill.HARVEST] ?: 1) * 0.5) * (1.0 + bonus("harv")) * skillPowMult(Skill.HARVEST),
            smithChance = (((skillLvl[Skill.SMITHING] ?: 1) - 1) * 0.01 + bonus("smith")) * skillPowMult(Skill.SMITHING),
            aoe = (cls.aoe * (1.0 + bonus("aoe"))).toFloat(),
            cleave = bonus("cleave").coerceAtMost(0.75),
            regen = 0.004 + bonus("regen"),
            skillMult = 1.0 + bonus("skill"),
            cdr = bonus("cdr").coerceAtMost(0.5),
            creditMult = 1.0 + bonus("credits"),
            shardMult = 1.0 + bonus("shard"),
        )
    }

    fun power(s: Skill, d: Derived = derived()): Double = when (s) {
        Skill.MINING -> d.minePow
        Skill.HARVEST -> d.harvPow
        Skill.SMITHING -> d.smithChance.coerceAtMost(0.75)
    }

    /** Returns number of level-ups. */
    fun addXp(amount: Double): Int {
        xp += amount
        var ups = 0
        while (xp >= xpToLevel(lvl)) {
            xp -= xpToLevel(lvl)
            lvl++
            statPts += 3
            talentPts += 1
            ups++
        }
        return ups
    }

    /** Adds skill XP (class affinity multiplier applied here). Returns level-ups. */
    fun addSkillXp(s: Skill, amount: Double): Int {
        var x = (skillXp[s] ?: 0.0) + amount * skillXpMult(s)
        var lv = skillLvl[s] ?: 1
        var ups = 0
        while (x >= skillXpToLevel(lv)) {
            x -= skillXpToLevel(lv)
            lv++
            ups++
        }
        skillXp[s] = x
        skillLvl[s] = lv
        return ups
    }

    fun canEquip(d: ItemDef): Boolean =
        d.slot != null && lvl >= d.lvl && (d.cls == null || d.cls == cls)
}

data class Derived(
    val dmg: Double,
    val maxHp: Double,
    val def: Double,
    val crit: Double,
    val critDmg: Double,
    val atkInterval: Float,
    val move: Float,
    val drop: Double,
    val xpMult: Double,
    val afk: Double,
    val minePow: Double,
    val harvPow: Double,
    val smithChance: Double,
    val aoe: Float,
    val cleave: Double,
    val regen: Double,
    val skillMult: Double,
    val cdr: Double,
    val creditMult: Double,
    val shardMult: Double,
) {
    val avgHit: Double get() = dmg * (1.0 + crit * (critDmg - 1.0))
    val dps: Double get() = avgHit / atkInterval
}

/** Damage a monster attack deals after defense. */
fun mitigate(atk: Double, def: Double): Double = atk * (50.0 / (50.0 + def))

class Account {
    var credits = 50.0
    val cargo = LinkedHashMap<String, Int>()
    val mapKills = IntArray(MAPS.size)
    val heroes = mutableListOf<Hero>()
    var active = 0
    var autoFight = true
    var autoGel = true
    var queenKills = 0
    var lastSeen = System.currentTimeMillis()

    // discovery
    val seenItems = HashSet<String>()
    val seenMaps = HashSet<Int>()
    val seenDrops = HashMap<String, HashSet<String>>()
    val monsterKills = HashMap<String, Int>()

    // teleports
    /** Rolled gear instances by instance id ("base#n"). */
    val gear = HashMap<String, GearRoll>()
    var nextGear = 1
    var queenTier = 0
    var queenBest = -1

    var teleports = TELEPORTS_PER_DAY
    var teleAnchor = System.currentTimeMillis()

    // progression systems
    val upgrades = HashMap<String, Int>()
    val autoSell = HashSet<String>()
    /** Lifetime counters: "kill:<id>", "gather:<item>", "smelt:<bar>", "forge:<item>". */
    val counters = HashMap<String, Long>()
    val shards = HashMap<String, Int>()
    var questIdx = 0
    var questBase = 0L
    val dailies = ArrayList<DailyTask>()
    var dailyDay = -1L
    var dailyBonusClaimed = false
    var loginDay = -1L
    var loginStreak = 0
    val furnaces = ArrayList<Furnace>()

    fun up(id: String): Int = upgrades[id] ?: 0
    fun counter(key: String): Long = counters[key] ?: 0L
    fun bump(key: String, n: Long = 1) {
        if (n > 0) counters[key] = counter(key) + n
    }

    val accountLevel: Int get() = heroes.sumOf { it.lvl }
    val slotsUnlocked: Int get() = SLOT_UNLOCK.count { accountLevel >= it }.coerceAtMost(MAX_HEROES)

    fun seen(id: String): Boolean = id in seenItems

    fun count(id: String): Int = cargo[id] ?: 0
    fun add(id: String, n: Int) {
        if (n <= 0) return
        cargo[id] = count(id) + n
        seenItems.add(baseId(id))
    }

    /** Adds daily teleports for every full day passed, up to the cap. */
    fun refillTeleports(now: Long) {
        val days = (now - teleAnchor) / DAY_MS
        if (days <= 0) return
        teleports = (teleports + (days * TELEPORTS_PER_DAY).toInt().coerceAtMost(TELEPORT_CAP)).coerceAtMost(TELEPORT_CAP)
        teleAnchor += days * DAY_MS
    }

    fun nextTeleportIn(now: Long): Long = (teleAnchor + DAY_MS - now).coerceAtLeast(0L)
    fun take(id: String, n: Int): Boolean {
        val c = count(id)
        if (c < n) return false
        if (c == n) cargo.remove(id) else cargo[id] = c - n
        return true
    }

    fun mapUnlocked(i: Int, hero: Hero?): Boolean {
        val m = MAPS[i]
        if (m.killsOn >= 0 && mapKills[m.killsOn] < m.unlockKills) return false
        if (m.reqSkill != null && (hero?.skillLvl?.get(m.reqSkill) ?: 1) < m.reqSkillLvl) return false
        return true
    }
}

/** One refinery furnace: smelts [queued] bars of [bar], one every [RefineDef.secs]. */
class Furnace(var bar: String? = null, var queued: Int = 0, var started: Long = 0L)
