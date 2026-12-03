package com.courieriot.frontier.game

import kotlin.math.min

// =====================================================================
//  Abilities: passive Skills + active Talents, hotbar and loadouts
// =====================================================================

fun Game.passiveAllowed(h: Hero, t: PassiveDef): Boolean =
    (t.cls == null || t.cls == h.cls) && (t.sub == null || t.sub == h.sub)

/** Trains a passive Skill with Skill Points. */
fun Game.addPassive(id: String, n: Int = 1) {
    val h = hero ?: return
    val t = PASSIVE_BY_ID[id] ?: return
    if (!passiveAllowed(h, t)) return
    val k = min(n, min(h.skillPts, t.max - h.passive(id)))
    if (k <= 0) return
    h.passives[id] = h.passive(id) + k
    world.invalidateStats()
    dirty = true
}

/** Unlocks a Talent or raises its rank by one, for one Talent Point. */
fun Game.rankUp(id: String) {
    val h = hero ?: return
    val s = ACTIVE_BY_ID[id] ?: return
    lockReason(h, s)?.let { toast(it); return }
    if (h.pointRank(id) >= MAX_RANK) { toast("${s.name} is at max rank"); return }
    if (h.talentPts <= 0) { toast("No Skill Points. You get one every $TALENT_EVERY levels."); return }
    val fresh = h.rank(id) == 0
    h.load.ranks[id] = h.pointRank(id) + 1
    if (fresh) {
        if (!s.resource) autoBar(h, id)
        toast("${s.name} unlocked!")
        sound(Sfx.LEVEL)
    } else sound(Sfx.UI)
    dirty = true
}

/** Puts a newly unlocked combat talent in the first empty hotbar slot. */
private fun autoBar(h: Hero, id: String) {
    val bar = h.load.bar
    if (id in bar) return
    val i = bar.indexOfFirst { it == null }
    if (i >= 0) bar[i] = id
}

/** Adds a combat talent to the hotbar, or takes it off. */
fun Game.toggleBar(id: String) {
    val h = hero ?: return
    val s = ACTIVE_BY_ID[id] ?: return
    if (s.res == Skill.MINING || s.res == Skill.HARVEST) { toast("Gathering skills swap onto the bar by themselves while you gather"); return }
    val bar = h.load.bar
    val at = bar.indexOf(id)
    if (at >= 0) {
        bar[at] = null
    } else {
        if (h.rank(id) <= 0) { toast("Unlock ${s.name} first"); return }
        val i = bar.indexOfFirst { it == null }
        if (i < 0) { toast("Hotbar full: remove a skill first"); return }
        bar[i] = id
    }
    sound(Sfx.UI)
    dirty = true
}

fun Game.clearBarSlot(i: Int) {
    val h = hero ?: return
    if (i !in 0 until HOTBAR_SLOTS) return
    h.load.bar[i] = null
    dirty = true
}

/** Loadouts can only be swapped in the Landing Zone (at the Crew Bunks, if you like). */
fun Game.switchLoadout(i: Int) {
    val h = hero ?: return
    if (i == h.lo || i !in h.loadouts.indices) return
    if (!inTown()) { toast("Swap loadouts in the Landing Zone"); return }
    h.lo = i
    world.skillCd.clear()
    world.invalidateStats()
    sound(Sfx.UI)
    toast("Loadout ${'A' + i} active")
    dirty = true
}

/** Copies the active loadout over the other one (handy before experimenting). */
fun Game.copyLoadout(to: Int) {
    val h = hero ?: return
    if (to == h.lo || to !in h.loadouts.indices) return
    if (!inTown()) { toast("Edit loadouts in the Landing Zone"); return }
    val src = h.load
    val dst = h.loadouts[to]
    dst.passives.clear(); dst.passives.putAll(src.passives)
    dst.ranks.clear(); dst.ranks.putAll(src.ranks)
    for (k in 0 until HOTBAR_SLOTS) dst.bar[k] = src.bar[k]
    toast("Copied to loadout ${'A' + to}")
    dirty = true
}

fun Game.respecCost(h: Hero): Double = 50.0 * h.lvl

fun Game.hasRespecToken(): Boolean = have("respec_token") > 0

/** Pays for a reset: a Respec Token if you have one, otherwise credits. */
private fun Game.payRespec(h: Hero): Boolean {
    if (hasRespecToken()) {
        spend("respec_token", 1)
        return true
    }
    val cost = respecCost(h)
    if (acc.credits < cost) { toast("Need ${fmt(cost)} credits or a Respec Token"); return false }
    acc.credits -= cost
    return true
}

/** Refunds every passive Skill point in the active loadout. */
fun Game.resetPassives() {
    val h = hero ?: return
    if (h.passives.isEmpty()) return
    if (!payRespec(h)) return
    h.passives.clear()
    world.invalidateStats()
    toast("Talents reset")
    dirty = true
}

/** Refunds every Talent Point in the active loadout (tome ranks stay). */
fun Game.resetTalents() {
    val h = hero ?: return
    if (h.load.ranks.isEmpty()) return
    if (!payRespec(h)) return
    h.load.ranks.clear()
    for (i in 0 until HOTBAR_SLOTS) {
        val id = h.load.bar[i] ?: continue
        if (h.rank(id) <= 0) h.load.bar[i] = null
    }
    world.skillCd.clear()
    toast("Skills reset")
    dirty = true
}

// ---------------- tomes ----------------

/** Which tome item can rank up [s] (class tome, trades tome, or a Grand Tome as fallback). */
fun Game.tomeFor(s: ActiveSkill): String? {
    val h = hero ?: return null
    val own = when {
        s.resource -> "tome_trades"
        else -> TOME_FOR_CLASS[s.cls ?: s.sub?.cls ?: h.cls]
    }
    return listOfNotNull(own, "tome_grand").firstOrNull { invCount(it) > 0 }
}

fun Game.useTome(id: String) {
    val h = hero ?: return
    val s = ACTIVE_BY_ID[id] ?: return
    lockReason(h, s)?.let { toast(it); return }
    if ((h.tomeRanks[id] ?: 0) >= TOME_MAX) { toast("Tomes can add at most +$TOME_MAX to ${s.name}"); return }
    val tome = tomeFor(s) ?: run { toast("Carry a matching tome to use it here"); return }
    spendCarried(tome, 1)
    val fresh = h.rank(id) == 0
    h.tomeRanks[id] = (h.tomeRanks[id] ?: 0) + 1
    if (fresh && !s.resource) autoBar(h, id)
    toast("${item(tome)?.name}: ${s.name} +1 rank")
    sound(Sfx.LEVEL)
    dirty = true
}

// ---------------- consumables ----------------

/** Uses a supply from the active hero's inventory (food, tonics, beacons…). */
fun Game.useItem(id: String) {
    val h = hero ?: return
    val d = item(id) ?: return
    if (d.type != ItemType.CONSUMABLE) return
    if (invCount(id) <= 0) { toast("Carry it in your inventory to use it"); return }
    when (d.use) {
        null -> {
            if (d.effect.isEmpty() && d.heal <= 0.0) return
            if (world.dead > 0f) { toast("You're knocked out"); return }
        }
        "beacon" -> if (inTown()) { toast("You're already in the Landing Zone"); return }
        "telepass" -> if (acc.teleports >= TELEPORT_CAP) { toast("Teleports are full"); return }
        "lure", "horn" -> if (world.map.mobs.isEmpty() || world.map.boss) { toast("Use it on a combat stage"); return }
        "respec" -> { toast("Use it with RESET on the Abilities page"); return }
        "bag" -> if (id in h.bags) { toast("${h.name} already uses a ${d.name}"); return }
        else -> if (d.use.startsWith("tome:")) { toast("Open Abilities and tap TOME on a skill"); return }
    }
    if (d.use == "horn" && !world.canSummonMini()) { toast("This stage's mini-boss is already here"); return }
    spendCarried(id, 1)
    when (d.use) {
        "beacon" -> { travel(TOWN, 300f); toast("Beacon activated: welcome home") }
        "telepass" -> { acc.teleports = min(TELEPORT_CAP, acc.teleports + 5); toast("+5 teleports") }
        "lure" -> { world.lureT = 120f; toast("Elites are drawn in for 2 minutes!") }
        "horn" -> world.spawnMini()
        "bag" -> { h.bags.add(id); toast("${d.name}: +${BAG_SLOTS[id] ?: 0} inventory slots for ${h.name}") }
        else -> {
            val now = System.currentTimeMillis()
            for ((k, v) in d.effect) h.effects[k] = Effect(v, now + d.dur * 1000L)
            if (d.heal > 0) world.heal(d.heal)
            world.invalidateStats()
            toast("${d.name}: " + (d.effect.entries.joinToString { bonusText(it.key, it.value) }.ifEmpty { "healed" }))
        }
    }
    sound(Sfx.PICKUP)
    acc.bump("use:$id")
    dirty = true
}

/** Drops finished food/tonic effects (checked once a second). */
fun Game.tickEffects(now: Long = System.currentTimeMillis()) {
    for (h in acc.heroes) {
        if (h.effects.isEmpty()) continue
        val gone = h.effects.filterValues { it.until <= now }.keys
        if (gone.isNotEmpty()) {
            gone.forEach { h.effects.remove(it) }
            if (h === hero) world.invalidateStats()
        }
    }
}

/** Seconds left on the hero's longest-running effect for [key], or 0. */
fun Hero.effectLeft(key: String, now: Long = System.currentTimeMillis()): Long =
    ((effects[key]?.until ?: 0L) - now).coerceAtLeast(0L) / 1000L
