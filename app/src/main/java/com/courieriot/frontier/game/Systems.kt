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

fun Game.invCap(): Int = BASE_INV_SLOTS + 4 * acc.up("bags")

/** Puts items in [h]'s inventory. Returns how many didn't fit. */
fun Game.stash(h: Hero, id: String, n: Int): Int {
    if (n <= 0) return 0
    acc.seenItems.add(id)
    if (h.inv.containsKey(id) || h.inv.size < invCap()) {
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
        if (tier > 0) m[s.bonus] = (m[s.bonus] ?: 0.0) + s.per * tier
    }
    Boosts.account = m
    world.invalidateStats()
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
    h.talentPts += 3
    world.invalidateStats()
    toast("You are now a ${s.title}! +3 talent points")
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
    acc.questIdx++
    startQuest()
    toast("Quest complete: ${q.title}! +${q.credits} credits")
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
        if (r.nextBoolean()) DailyTask(QType.FORGE, "any", 3, 100 * reach)
        else DailyTask(QType.SMELT, "any", 10, 100 * reach),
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
