package com.courieriot.frontier.game

class Hero(var name: String, val cls: Cls) {
    var lvl = 1
    var xp = 0.0
    val stats = intArrayOf(5, 5, 5, 5)
    var statPts = 0
    var talentPts = 0
    val talents = mutableMapOf<String, Int>()
    val equip = mutableMapOf<Slot, String>()
    val skillLvl = mutableMapOf(Skill.MINING to 1, Skill.HARVEST to 1)
    val skillXp = mutableMapOf(Skill.MINING to 0.0, Skill.HARVEST to 0.0)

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
        for (g in gear()) b += g.bonus[key] ?: 0.0
        return b
    }

    fun derived(): Derived {
        val g = gear()
        val atk = g.sumOf { it.atk }
        val gDef = g.sumOf { it.def }
        val gHp = g.sumOf { it.hp }
        val main = stats[cls.mainStat]
        val pick = item(equip[Slot.PICK] ?: "")?.power ?: 0
        val sickle = item(equip[Slot.SICKLE] ?: "")?.power ?: 0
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
            minePow = (1.0 + pick + (skillLvl[Skill.MINING] ?: 1) * 0.5) * (1.0 + bonus("mine")),
            harvPow = (1.0 + sickle + (skillLvl[Skill.HARVEST] ?: 1) * 0.5) * (1.0 + bonus("harv")),
            aoe = (cls.aoe * (1.0 + bonus("aoe"))).toFloat(),
            cleave = bonus("cleave").coerceAtMost(0.75),
            regen = 0.004 + bonus("regen"),
        )
    }

    fun power(s: Skill, d: Derived = derived()): Double = if (s == Skill.MINING) d.minePow else d.harvPow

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

    fun addSkillXp(s: Skill, amount: Double): Int {
        var x = (skillXp[s] ?: 0.0) + amount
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
    val aoe: Float,
    val cleave: Double,
    val regen: Double,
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

    fun count(id: String): Int = cargo[id] ?: 0
    fun add(id: String, n: Int) {
        if (n <= 0) return
        cargo[id] = count(id) + n
    }
    fun take(id: String, n: Int): Boolean {
        val c = count(id)
        if (c < n) return false
        if (c == n) cargo.remove(id) else cargo[id] = c - n
        return true
    }

    fun mapUnlocked(i: Int): Boolean = when {
        i <= 1 -> true
        else -> mapKills[i - 1] >= MAPS[i].unlockKills
    }
}
