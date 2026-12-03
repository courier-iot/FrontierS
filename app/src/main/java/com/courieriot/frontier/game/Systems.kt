package com.courieriot.frontier.game

import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

// =====================================================================
//  Sounds / haptics the engine asks the platform layer to play
// =====================================================================

enum class Sfx { HIT, CRIT, SHOOT, CAST, SLASH, PICKUP, COIN, LEVEL, HURT, PORTAL, CRAFT, SKILL, BOOM, DEATH, UI, QUEST }

fun Game.sound(s: Sfx) {
    if (sfxQueue.size < 24) sfxQueue.addLast(s)
}

fun Game.buzz(ms: Int) {
    if (hapticQueue.size < 4) hapticQueue.addLast(ms)
}

// =====================================================================
//  Inventory & storage chest
// =====================================================================

/** Inventory slots for [h]: base + Cargo Bag upgrades (account) + bags that hero has used. */
fun Game.invCap(h: Hero? = hero): Int =
    BASE_INV_SLOTS + 4 * acc.up("bags") + (h?.bags?.sumOf { BAG_SLOTS[it] ?: 0 } ?: 0)

/** Puts items in [h]'s inventory. Returns how many didn't fit. */
fun Game.stash(h: Hero, id: String, n: Int): Int {
    if (n <= 0) return 0
    acc.seenItems.add(baseId(id))
    if (h.inv.containsKey(id) || h.inv.size < invCap(h)) {
        h.inv[id] = (h.inv[id] ?: 0) + n
        return 0
    }
    return n
}

/** Gives to the active hero; anything that doesn't fit goes to the chest. */
fun Game.give(id: String, n: Int) {
    val h = hero
    val left = if (h != null) stash(h, id, n) else n
    if (left > 0) acc.add(id, left)
}

fun Game.invCount(id: String): Int = hero?.inv?.get(id) ?: 0

/** Total owned: active hero's inventory plus the chest. */
fun Game.have(id: String): Int = invCount(id) + acc.count(id)

/** Spends from the inventory first, then the chest. */
fun Game.spend(id: String, n: Int): Boolean {
    if (have(id) < n) return false
    val h = hero
    var need = n
    if (h != null) {
        val inInv = h.inv[id] ?: 0
        val k = min(inInv, need)
        if (k > 0) {
            if (k == inInv) h.inv.remove(id) else h.inv[id] = inInv - k
            need -= k
        }
    }
    if (need > 0) acc.take(id, need)
    return true
}

fun Game.inTown(): Boolean = world.map.town

/** Spends only from what the active hero is carrying (gels, sigils: the chest stays in town). */
fun Game.spendCarried(id: String, n: Int): Boolean {
    val h = hero ?: return false
    val c = h.inv[id] ?: 0
    if (c < n) return false
    if (c == n) h.inv.remove(id) else h.inv[id] = c - n
    return true
}

fun Game.deposit(id: String, n: Int) {
    val h = hero ?: return
    val have = h.inv[id] ?: return
    val k = min(n, have)
    if (k <= 0) return
    if (k == have) h.inv.remove(id) else h.inv[id] = have - k
    acc.add(id, k)
    dirty = true
}

fun Game.depositAll(materialsOnly: Boolean) {
    val h = hero ?: return
    for ((id, n) in h.inv.entries.toList()) {
        val d = item(id) ?: continue
        if (materialsOnly && d.type != ItemType.MATERIAL) continue
        deposit(id, n)
    }
}

fun Game.withdraw(id: String, n: Int) {
    val h = hero ?: return
    val k = min(n, acc.count(id))
    if (k <= 0) return
    val left = stash(h, id, k)
    acc.take(id, k - left)
    if (left > 0) toast("Inventory full")
    dirty = true
}

// =====================================================================
//  Monster shards
// =====================================================================

fun Game.recomputeBoosts() {
    val m = HashMap<String, Double>()
    for ((id, n) in acc.shards) {
        val s = SHARDS[id] ?: continue
        val tier = shardTier(n)
        if (tier > 0) {
            m[s.bonus] = (m[s.bonus] ?: 0.0) + s.per * tier
            if (s.link.isNotEmpty()) m["t#${s.link}"] = (m["t#${s.link}"] ?: 0.0) + SHARD_LINK_PER * tier
        }
    }
    // crew synergy: your best specialist teaches everyone else
    fun best(sk: Skill) = acc.heroes.maxOfOrNull { it.skillLvl[sk] ?: 1 } ?: 1
    m["mine"] = (m["mine"] ?: 0.0) + 0.005 * best(Skill.MINING)
    m["harv"] = (m["harv"] ?: 0.0) + 0.005 * best(Skill.HARVEST)
    m["smith"] = (m["smith"] ?: 0.0) + 0.002 * best(Skill.SMITHING)
    m["xp"] = (m["xp"] ?: 0.0) + 0.02 * (acc.heroes.size - 1).coerceAtLeast(0) + 0.03 * acc.up("mess")
    m["afk"] = (m["afk"] ?: 0.0) + 0.02 * acc.up("bunks")
    m["dmg"] = (m["dmg"] ?: 0.0) + 0.02 * acc.up("dummy")
    if (m != Boosts.account) {
        Boosts.account = m
        world.invalidateStats()
    }
}

/** Human-readable crew synergy lines for the Crew menu. */
fun Game.crewBonuses(): List<String> {
    fun best(sk: Skill) = acc.heroes.maxOfOrNull { it.skillLvl[sk] ?: 1 } ?: 1
    return listOf(
        "Mining mentor: +${String.format("%.1f", 0.5 * best(Skill.MINING))}% mining power (best miner Lv ${best(Skill.MINING)})",
        "Harvest mentor: +${String.format("%.1f", 0.5 * best(Skill.HARVEST))}% harvesting power (best Lv ${best(Skill.HARVEST)})",
        "Smith mentor: +${String.format("%.1f", 0.2 * best(Skill.SMITHING))}% bonus forge chance (best Lv ${best(Skill.SMITHING)})",
        "Crew spirit: +${2 * (acc.heroes.size - 1).coerceAtLeast(0)}% XP (${acc.heroes.size} starfarers)",
        "Colony: +${3 * acc.up("mess")}% XP · +${2 * acc.up("bunks")}% AFK · +${2 * acc.up("dummy")}% damage",
    )
}

fun Game.addShards(monster: String, n: Int) {
    if (n <= 0 || SHARDS[monster] == null) return
    val before = shardTier(acc.shards[monster] ?: 0)
    acc.shards[monster] = (acc.shards[monster] ?: 0) + n
    val after = shardTier(acc.shards[monster] ?: 0)
    if (after != before) {
        recomputeBoosts()
        toast("${MONSTERS[monster]?.name} Shard reached tier ${roman(after)}!")
        sound(Sfx.QUEST)
    }
}

fun roman(n: Int): String = when (n) {
    1 -> "I"; 2 -> "II"; 3 -> "III"; 4 -> "IV"; else -> "-"
}

// =====================================================================
//  Subclass advancement
// =====================================================================

fun Game.canAdvance(): Boolean = (hero?.lvl ?: 0) >= ADVANCE_LVL && hero?.sub == null

fun Game.advance(s: Sub) {
    val h = hero ?: return
    if (!canAdvance() || s.cls != h.cls) return
    h.sub = s
    h.skillPtsEarned += 3
    h.talentPtsEarned += 1
    world.invalidateStats()
    toast("You are now a ${s.title}! +3 Talent Points, +1 Skill Point")
    sound(Sfx.LEVEL)
    dirty = true
}

// =====================================================================
//  Quests
// =====================================================================

fun Game.currentQuest(): Quest? = QUESTS.getOrNull(acc.questIdx)

private fun Game.counterFor(type: QType, key: String): Long = when (type) {
    QType.KILL -> acc.counter("kill:$key")
    QType.GATHER -> acc.counter("gather:$key")
    QType.SMELT -> acc.counter("smelt:$key")
    QType.FORGE -> acc.counters.filterKeys { it.startsWith("forge:$key") }.values.sum()
    QType.BOSS -> acc.counter("kill:$key")
    QType.CAST -> acc.counter("cast:$key")
    else -> 0L
}

/** Starts tracking counted objectives from now. */
fun Game.startQuest() {
    val q = currentQuest() ?: return
    acc.questBase = counterFor(q.type, q.key)
}

fun Game.questProgress(q: Quest): Int = when (q.type) {
    QType.VISIT -> if ((q.key.toIntOrNull() ?: -1) in acc.seenMaps) 1 else 0
    QType.HAVE -> have(q.key)
    QType.LEVEL -> hero?.lvl ?: 0
    QType.SKILL_LVL -> runCatching { hero?.skillLvl?.get(Skill.valueOf(q.key)) }.getOrNull() ?: 0
    QType.ADVANCE -> if (acc.heroes.any { it.sub != null }) 1 else 0
    QType.RANK -> hero?.totalRanks() ?: 0
    QType.SET -> hero?.setCounts()?.values?.maxOrNull() ?: 0
    else -> (counterFor(q.type, q.key) - acc.questBase).toInt().coerceAtLeast(0)
}.coerceAtMost(q.n)

fun Game.questDone(): Boolean {
    val q = currentQuest() ?: return false
    return questProgress(q) >= q.n
}

fun Game.claimQuest() {
    val q = currentQuest() ?: return
    if (!questDone()) return
    if (q.type == QType.HAVE) spend(q.key, q.n)
    acc.credits += q.credits
    q.items.forEach { (id, n) -> give(id, n) }
    acc.teleports = min(TELEPORT_CAP, acc.teleports + q.teleports)
    if (q.talentPts > 0) hero?.let { it.talentPtsEarned += q.talentPts }
    acc.questIdx++
    startQuest()
    toast("Quest complete: ${q.title}! +${q.credits} credits" + if (q.talentPts > 0) ", +${q.talentPts} Skill Point" else "")
    sound(Sfx.QUEST)
    dirty = true
}

// =====================================================================
//  Daily tasks & login rewards
// =====================================================================

fun today(): Long = LocalDate.now().toEpochDay()

private fun Game.dailyCounter(t: DailyTask): Long = when (t.type) {
    QType.KILL -> acc.counter("kill:${t.key}")
    QType.GATHER -> acc.counter("gather:any")
    QType.SMELT -> acc.counter("smelt:any")
    QType.FORGE -> acc.counter("forge:any")
    QType.CAST -> acc.counter("cast:any")
    else -> 0L
}

fun Game.dailyProgress(t: DailyTask): Int = (dailyCounter(t) - t.base).toInt().coerceIn(0, t.n)

fun Game.refreshDailies() {
    val day = today()
    if (acc.dailyDay == day && acc.dailies.isNotEmpty()) return
    acc.dailyDay = day
    acc.dailyBonusClaimed = false
    acc.dailies.clear()
    val r = Random(day * 31 + acc.heroes.size)
    // pick monsters from the furthest two stages you've reached
    val stages = (1..8).filter { it in acc.seenMaps }.ifEmpty { listOf(1) }
    val top = stages.takeLast(2)
    val mob = MAPS[top[r.nextInt(top.size)]].mobs.let { it[r.nextInt(it.size)] }
    val reach = stages.last()
    acc.dailies.add(DailyTask(QType.KILL, mob, 40 + reach * 15, 150 * reach))
    acc.dailies.add(DailyTask(QType.GATHER, "any", 25 + reach * 5, 120 * reach))
    acc.dailies.add(
        when (r.nextInt(3)) {
            0 -> DailyTask(QType.FORGE, "any", 3, 100 * reach)
            1 -> DailyTask(QType.SMELT, "any", 10, 100 * reach)
            else -> DailyTask(QType.CAST, "any", 25 + reach * 5, 100 * reach)
        },
    )
    acc.dailies.forEach { it.base = dailyCounter(it) }
}

fun Game.claimDaily(i: Int) {
    val t = acc.dailies.getOrNull(i) ?: return
    if (t.claimed || dailyProgress(t) < t.n) return
    t.claimed = true
    acc.credits += t.credits
    acc.teleports = min(TELEPORT_CAP, acc.teleports + 1)
    toast("Daily task done! +${t.credits} credits, +1 teleport")
    sound(Sfx.QUEST)
    if (acc.dailies.all { it.claimed } && !acc.dailyBonusClaimed) {
        acc.dailyBonusClaimed = true
        acc.teleports = min(TELEPORT_CAP, acc.teleports + 3)
        give("nano_gel", 2)
        toast("All dailies done! +3 teleports, +2 Nano Gel")
    }
    dirty = true
}

/** Returns the reward index if a new day's login reward is waiting. */
fun Game.loginPending(): Boolean = acc.heroes.isNotEmpty() && acc.loginDay != today()

fun Game.claimLogin(): LoginReward? {
    if (!loginPending()) return null
    val day = today()
    acc.loginStreak = if (acc.loginDay == day - 1) acc.loginStreak + 1 else 1
    acc.loginDay = day
    val r = LOGIN_REWARDS[(acc.loginStreak - 1) % LOGIN_REWARDS.size]
    acc.credits += r.credits
    r.items.forEach { (id, n) -> give(id, n) }
    acc.teleports = min(TELEPORT_CAP, acc.teleports + r.teleports)
    sound(Sfx.QUEST)
    dirty = true
    return r
}

// =====================================================================
//  Solar Flare (bonus XP event)
// =====================================================================

fun flareActive(t: LocalTime = LocalTime.now()): Boolean = t.hour % FLARE_EVERY_H == 0 && t.minute < FLARE_MINUTES

/** Minutes until the flare ends (if active) or starts (if not). */
fun flareMinutes(t: LocalTime = LocalTime.now()): Int {
    val m = t.hour * 60 + t.minute
    val cycle = FLARE_EVERY_H * 60
    val into = m % cycle
    return if (into < FLARE_MINUTES) FLARE_MINUTES - into else cycle - into
}

// =====================================================================
//  Refinery
// =====================================================================

fun Game.furnaceCount(): Int = BASE_FURNACES + acc.up("furnace")

fun Game.ensureFurnaces() {
    while (acc.furnaces.size < furnaceCount()) acc.furnaces.add(Furnace())
}

fun Game.refineSecs(r: RefineDef): Double {
    val lv = hero?.skillLvl?.get(Skill.SMITHING) ?: 1
    return r.secs * max(0.4, 1.0 - (lv - 1) * 0.01)
}

fun Game.queueSmelt(slot: Int, r: RefineDef, n: Int) {
    ensureFurnaces()
    val f = acc.furnaces.getOrNull(slot) ?: return
    if ((hero?.skillLvl?.get(Skill.SMITHING) ?: 1) < r.lvl) { toast("Needs Smithing Lv ${r.lvl}"); return }
    if (f.bar != null && f.bar != r.bar && f.queued > 0) { toast("Furnace busy"); return }
    val k = min(n, have(r.ore) / r.oreQty)
    if (k <= 0) { toast("Need ${r.oreQty} ${item(r.ore)?.name}"); return }
    spend(r.ore, k * r.oreQty)
    if (f.queued == 0) f.started = System.currentTimeMillis()
    f.bar = r.bar
    f.queued += k
    sound(Sfx.CRAFT)
    dirty = true
}

fun Game.cancelSmelt(slot: Int) {
    val f = acc.furnaces.getOrNull(slot) ?: return
    val r = REFINES.firstOrNull { it.bar == f.bar } ?: return
    acc.add(r.ore, f.queued * r.oreQty)
    f.queued = 0; f.bar = null
    dirty = true
}

/** Advances every furnace to [now]; bars go to the chest. Works offline too. */
fun Game.tickRefinery(now: Long = System.currentTimeMillis()) {
    ensureFurnaces()
    for (f in acc.furnaces) {
        val r = REFINES.firstOrNull { it.bar == f.bar } ?: continue
        if (f.queued <= 0) continue
        val per = (refineSecs(r) * 1000).toLong()
        val done = ((now - f.started) / per).toInt().coerceAtMost(f.queued)
        if (done <= 0) continue
        f.queued -= done
        f.started += done * per
        acc.add(r.bar, done)
        acc.bump("smelt:${r.bar}", done.toLong())
        acc.bump("smelt:any", done.toLong())
        hero?.addSkillXp(Skill.SMITHING, r.smithXp * done)
        if (f.queued == 0) f.bar = null
        dirty = true
    }
}

fun Game.furnaceProgress(f: Furnace, now: Long = System.currentTimeMillis()): Float {
    val r = REFINES.firstOrNull { it.bar == f.bar } ?: return 0f
    if (f.queued <= 0) return 0f
    return ((now - f.started) / (refineSecs(r) * 1000)).toFloat().coerceIn(0f, 1f)
}

// =====================================================================
//  Colony upgrades & auto-sell
// =====================================================================

fun Game.buyUpgrade(u: UpgradeDef) {
    val lv = acc.up(u.id)
    if (lv >= u.max) return
    val c = u.cost(lv)
    if (acc.credits < c) { toast("Need ${fmt(c)} credits"); return }
    acc.credits -= c
    acc.upgrades[u.id] = lv + 1
    ensureFurnaces()
    toast("${u.name} upgraded to Lv ${lv + 1}")
    sound(Sfx.CRAFT)
    dirty = true
}

fun Game.toggleAutoSell(id: String) {
    if (!acc.autoSell.add(id)) acc.autoSell.remove(id)
    dirty = true
}

/** Claims offline gains for every hero (used on app start and resume). */
fun Game.claimAllAfkSafe() = claimAllAfk()

// =====================================================================
//  Gear instances: rolled bonus stats + enhancement (+1..+10)
// =====================================================================

/** Creates a gear instance of [base]. Rolls 0-3 bonus lines when [roll] is set. */
fun Game.mintGear(base: String, roll: Boolean = true, luck: Double = 1.0): String {
    val d = item(base) ?: return base
    val slot = d.slot ?: return base
    val lines = HashMap<String, Double>()
    if (roll) {
        val r = Random.nextDouble() / luck
        val count = when {
            r < 0.04 -> 3
            r < 0.22 -> 2
            r < 0.60 -> 1
            else -> 0
        }
        val pool = (ROLL_POOLS[slot] ?: emptyMap()).entries.shuffled()
        val scale = 1.0 + d.lvl / 20.0
        for (e in pool.take(count)) {
            lines[e.key] = e.value * scale * (0.5 + Random.nextDouble() * 0.5)
        }
        // rare: +1 rank to every unlocked talent
        if (slot in RANK_ROLL_SLOTS && Random.nextDouble() < RANK_ROLL_CHANCE * luck) lines["rank"] = 1.0
    }
    val id = "$base#${acc.nextGear++}"
    acc.gear[id] = GearRoll(lines, 0)
    return id
}

/** Gives one rolled instance of gear [base] (or plain stacks for non-gear). */
fun Game.giveGear(base: String, n: Int, roll: Boolean = true) {
    val d = item(base)
    if (d?.slot == null) { give(base, n); return }
    repeat(n) { give(mintGear(base, roll), 1) }
}

fun gearPlus(id: String): Int = GearReg.plus(id)

fun gearName(id: String): String {
    val d = item(id) ?: return id
    val p = gearPlus(id)
    return if (p > 0) "${d.name} +$p" else d.name
}

fun gearValue(id: String): Double {
    val d = item(id) ?: return 0.0
    val r = GearReg.get(id)
    return d.value * (1.0 + 0.25 * (r?.plus ?: 0) + 0.2 * (r?.bonus?.size ?: 0))
}

/** Drops a gear instance's roll once it's gone from every inventory, chest and equip slot. */
fun Game.cleanupGear(id: String) {
    if ('#' !in id) return
    if (acc.count(id) > 0) return
    if (acc.heroes.any { it.inv.containsKey(id) || it.equip.containsValue(id) }) return
    acc.gear.remove(id)
}

data class EnhanceCost(val mat: String, val matQty: Int, val credits: Double, val chance: Double)

fun enhanceCost(id: String): EnhanceCost? {
    val d = item(id) ?: return null
    if (d.slot == null) return null
    val p = gearPlus(id)
    if (p >= MAX_PLUS) return null
    val mat = enhanceMat(d.lvl)
    val qty = if (mat == "queen_jelly") 1 + p / 3 else 2 + p * 2
    return EnhanceCost(mat, qty, d.value * (p + 1) * 1.5, maxOf(0.35, 1.0 - p * 0.07))
}

/**
 * Tries to enhance a gear item that is equipped (in [slot]) or in the active hero's inventory.
 * Plain (un-rolled) items become instances first. Failure costs materials but never breaks the item.
 */
fun Game.enhance(id: String, slot: Slot?): Boolean {
    val h = hero ?: return false
    val c = enhanceCost(id) ?: return false
    if (have(c.mat) < c.matQty) { toast("Need ${c.matQty} ${item(c.mat)?.name}"); return false }
    if (acc.credits < c.credits) { toast("Need ${fmt(c.credits)} credits"); return false }
    var target = id
    if ('#' !in id) {
        // convert a plain stack item into its own instance
        val inst = mintGear(id, roll = false)
        if (slot != null && h.equip[slot] == id) {
            h.equip[slot] = inst
        } else {
            if (!spend(id, 1)) return false
            give(inst, 1)
        }
        target = inst
    }
    spend(c.mat, c.matQty)
    acc.credits -= c.credits
    val r = acc.gear[target] ?: return false
    val ok = Random.nextDouble() < c.chance
    if (ok) {
        r.plus++
        toast("Success! ${gearName(target)}")
        sound(Sfx.LEVEL)
    } else {
        toast("The enhancement fizzled… materials lost, item safe.")
        sound(Sfx.HURT)
    }
    hero?.addSkillXp(Skill.SMITHING, 10.0 * (r.plus + 1))
    world.invalidateStats()
    dirty = true
    lastEnhanced = target
    return ok
}

// =====================================================================
//  Developer tools (hidden menu in Settings)
// =====================================================================

fun Game.devLevels(n: Int) {
    val h = hero ?: return
    repeat(n) { h.addXp(xpToLevel(h.lvl) - h.xp + 0.01) }
    world.invalidateStats()
    dirty = true
}

fun Game.devSkills(n: Int) {
    val h = hero ?: return
    for (s in Skill.values()) repeat(n) { h.addSkillXp(s, skillXpToLevel(h.skillLvl[s] ?: 1) * 2) }
    recomputeBoosts()
    dirty = true
}

fun Game.devCredits(n: Double) {
    acc.credits += n
    dirty = true
}

/** Puts [n] of every material/supply in the chest, plus one rolled piece of every gear item. */
fun Game.devGiveAll(n: Int) {
    for (d in ITEMS.values) {
        if (d.slot != null) acc.add(mintGear(d.id), 1) else acc.add(d.id, n)
        acc.seenItems.add(d.id)
    }
    toast("Added ${ITEMS.size} items (x$n) to the storage chest in the Landing Zone")
    dirty = true
}

fun Game.devUnlockAll() {
    for (i in MAPS.indices) {
        acc.seenMaps.add(i)
        acc.mapKills[i] = maxOf(acc.mapKills[i], 999)
    }
    give("hive_sigil", 3)
    dirty = true
}

fun Game.devShards() {
    for (id in SHARDS.keys) acc.shards[id] = (acc.shards[id] ?: 0) + 50
    recomputeBoosts()
    dirty = true
}

/** Fast-forwards AFK time for every hero (and the refinery) by [hours]. */
fun Game.devSkipHours(hours: Double) {
    val ms = (hours * 3600_000).toLong()
    parkActive()
    for (h in acc.heroes) h.afkSince -= ms
    for (f in acc.furnaces) f.started -= ms
    claimAllAfk()
    tickRefinery()
    hero?.let { resumeHero(it) }
    dirty = true
}

fun Game.devFinishQuest() {
    val q = currentQuest() ?: return
    acc.questBase -= q.n
    if (q.type == QType.HAVE) acc.add(q.key, q.n)
    if (q.type == QType.VISIT) q.key.toIntOrNull()?.let { acc.seenMaps.add(it) }
    claimQuest()
}

fun Game.devTeleports() {
    acc.teleports = TELEPORT_CAP
    dirty = true
}

fun Game.devAbilityPts(talent: Int, skill: Int) {
    val h = hero ?: return
    h.talentPtsEarned += talent
    h.skillPtsEarned += skill
    dirty = true
}

/** Puts every tome, respec tokens and a few of each supply in the active hero's inventory. */
fun Game.devTomes() {
    for (d in ITEMS.values) if (d.type == ItemType.CONSUMABLE && d.id != "med_gel") give(d.id, 3)
    dirty = true
}

fun Game.devSpawnMini() {
    world.spawnMini()
}
