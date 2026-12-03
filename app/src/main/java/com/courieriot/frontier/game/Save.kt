package com.courieriot.frontier.game

import org.json.JSONArray
import org.json.JSONObject

object Save {
    /** Bump when the save layout changes, and add a step to [MIGRATIONS]. */
    const val VERSION = 3

    /**
     * Upgrades older saves one version at a time before they're read.
     * Each step receives the raw JSON of version N and must leave it valid for version N+1.
     */
    private val MIGRATIONS: Map<Int, (JSONObject) -> Unit> = mapOf(
        // v1 (≤ 1.3.x) → v2 (1.5.0): gear instances, Queen tiers and measured AFK rates were added.
        1 to { o ->
            if (!o.has("gear")) o.put("gear", JSONObject())
            if (!o.has("nextGear")) o.put("nextGear", 1)
            if (!o.has("queenTier")) o.put("queenTier", 0)
            if (!o.has("queenBest")) o.put("queenBest", if (o.optInt("queenKills", 0) > 0) 0 else -1)
        },
        // v2 (1.5.x) → v3 (1.6.0): passive talents became Skills, attacks became ranked Talents with
        // loadouts and a hotbar, and new quests were slotted into the chain.
        2 to { o ->
            val qi = o.optInt("questIdx", 0)
            o.put("questIdx", V2_QUEST_MAP.getOrElse(qi) { qi + (QUESTS.size - V2_QUEST_MAP.size + 1) })
            val hs = o.optJSONArray("heroes") ?: JSONArray()
            for (i in 0 until hs.length()) {
                val j = hs.optJSONObject(i) ?: continue
                val cls = runCatching { Cls.valueOf(j.optString("cls")) }.getOrDefault(Cls.VANGUARD)
                val lvl = j.optInt("lvl", 1)
                val sub = runCatching { Sub.valueOf(j.optString("sub")) }.getOrNull()
                val old = j.optJSONObject("talents") ?: JSONObject()
                var spent = 0
                old.keys().forEach { spent += old.optInt(it, 0) }
                // every attack the hero could already use starts at rank 1, for free
                val had = ACTIVE_SKILLS.filter { s ->
                    !s.resource && ((s.cls == cls && s.req == null && s.lvl <= lvl) || (s.sub != null && s.sub == sub))
                }
                val ranks = JSONObject().also { r -> had.forEach { r.put(it.id, 1) } }
                val bar = JSONArray().also { b -> for (k in 0 until HOTBAR_SLOTS) b.put(had.getOrNull(k)?.id ?: "") }
                val load = JSONObject().put("passives", old).put("ranks", ranks).put("bar", bar)
                j.put("loadouts", JSONArray().put(load).put(JSONObject(load.toString())))
                j.put("lo", 0)
                j.put("skillPtsE", j.optInt("talentPts", 0) + spent)
                j.put("talentPtsE", had.size + lvl / TALENT_EVERY)
                j.remove("talents"); j.remove("talentPts")
            }
        },
    )

    /** Where each v2 quest index sits in the v3 quest chain. */
    private val V2_QUEST_MAP = intArrayOf(0, 1, 2, 4, 5, 7, 9, 10, 11, 13, 14, 15, 17, 19, 21, 22, 23, 24)

    private fun migrate(o: JSONObject): JSONObject {
        var v = o.optInt("v", 1)
        while (v < VERSION) {
            MIGRATIONS[v]?.invoke(o)
            v++
            o.put("v", v)
        }
        return o
    }

    fun encode(a: Account): String {
        val o = JSONObject()
        o.put("v", VERSION)
        o.put("credits", a.credits)
        o.put("active", a.active)
        o.put("autoFight", a.autoFight)
        o.put("autoGel", a.autoGel)
        o.put("queenKills", a.queenKills)
        o.put("lastSeen", a.lastSeen)
        o.put("cargo", JSONObject().also { c -> a.cargo.forEach { (k, v) -> c.put(k, v) } })
        o.put("mapKills", JSONArray().also { arr -> a.mapKills.forEach { arr.put(it) } })
        o.put("seenItems", JSONArray().also { arr -> a.seenItems.forEach { arr.put(it) } })
        o.put("seenMaps", JSONArray().also { arr -> a.seenMaps.forEach { arr.put(it) } })
        o.put("seenDrops", JSONObject().also { j -> a.seenDrops.forEach { (k, v) -> j.put(k, JSONArray().also { arr -> v.forEach { arr.put(it) } }) } })
        o.put("monsterKills", JSONObject().also { j -> a.monsterKills.forEach { (k, v) -> j.put(k, v) } })
        o.put("teleports", a.teleports)
        o.put("teleAnchor", a.teleAnchor)
        o.put("upgrades", JSONObject().also { j -> a.upgrades.forEach { (k, v) -> j.put(k, v) } })
        o.put("autoSell", JSONArray().also { arr -> a.autoSell.forEach { arr.put(it) } })
        o.put("counters", JSONObject().also { j -> a.counters.forEach { (k, v) -> j.put(k, v) } })
        o.put("shards", JSONObject().also { j -> a.shards.forEach { (k, v) -> j.put(k, v) } })
        o.put("questIdx", a.questIdx)
        o.put("questBase", a.questBase)
        o.put("dailyDay", a.dailyDay)
        o.put("dailyBonus", a.dailyBonusClaimed)
        o.put("dailies", JSONArray().also { arr ->
            a.dailies.forEach { t ->
                arr.put(JSONObject().put("type", t.type.name).put("key", t.key).put("n", t.n).put("cr", t.credits).put("base", t.base).put("claimed", t.claimed))
            }
        })
        o.put("gear", JSONObject().also { j ->
            a.gear.forEach { (id, r) ->
                j.put(id, JSONObject().put("plus", r.plus).put("bonus", JSONObject().also { b -> r.bonus.forEach { (k, v) -> b.put(k, v) } }))
            }
        })
        o.put("nextGear", a.nextGear)
        o.put("queenTier", a.queenTier)
        o.put("queenBest", a.queenBest)
        o.put("loginDay", a.loginDay)
        o.put("loginStreak", a.loginStreak)
        o.put("furnaces", JSONArray().also { arr ->
            a.furnaces.forEach { f -> arr.put(JSONObject().put("bar", f.bar ?: "").put("q", f.queued).put("t", f.started)) }
        })
        val hs = JSONArray()
        for (h in a.heroes) {
            val j = JSONObject()
            j.put("name", h.name)
            j.put("cls", h.cls.name)
            j.put("lvl", h.lvl)
            j.put("xp", h.xp)
            j.put("stats", JSONArray().also { arr -> h.stats.forEach { arr.put(it) } })
            j.put("statPts", h.statPts)
            j.put("skillPtsE", h.skillPtsEarned)
            j.put("talentPtsE", h.talentPtsEarned)
            j.put("lo", h.lo)
            j.put("loadouts", JSONArray().also { arr ->
                h.loadouts.forEach { l ->
                    arr.put(
                        JSONObject()
                            .put("passives", JSONObject().also { t -> l.passives.forEach { (k, v) -> t.put(k, v) } })
                            .put("ranks", JSONObject().also { t -> l.ranks.forEach { (k, v) -> t.put(k, v) } })
                            .put("bar", JSONArray().also { b -> l.bar.forEach { b.put(it ?: "") } }),
                    )
                }
            })
            j.put("bags", JSONArray().also { b -> h.bags.forEach { b.put(it) } })
            j.put("tomes", JSONObject().also { t -> h.tomeRanks.forEach { (k, v) -> t.put(k, v) } })
            j.put("effects", JSONObject().also { t -> h.effects.forEach { (k, e) -> t.put(k, JSONArray().put(e.amt).put(e.until)) } })
            j.put("equip", JSONObject().also { e -> h.equip.forEach { (k, v) -> e.put(k.name, v) } })
            j.put("skills", JSONObject().also { s ->
                Skill.values().forEach { sk ->
                    s.put(sk.name, JSONArray().put(h.skillLvl[sk] ?: 1).put(h.skillXp[sk] ?: 0.0))
                }
            })
            j.put("map", h.map)
            j.put("activity", h.activity.name)
            j.put("nodeIdx", h.nodeIdx)
            j.put("afkSince", h.afkSince)
            j.put("sub", h.sub?.name ?: "")
            j.put("measured", JSONObject().also { m -> h.measured.forEach { (k, v) -> m.put(k, v) } })
            j.put("inv", JSONObject().also { inv -> h.inv.forEach { (k, v) -> inv.put(k, v) } })
            hs.put(j)
        }
        o.put("heroes", hs)
        return o.toString()
    }

    /** Quick sanity check used by the save health check and imports. */
    fun isValid(s: String): Boolean = decode(s)?.let { it.heroes.isNotEmpty() } ?: false

    /** Short description of a save for slot lists: names, account level. */
    fun summary(a: Account): String =
        a.heroes.joinToString(", ") { "${it.name} Lv ${it.lvl}" } + " · Account Lv ${a.accountLevel}"

    fun decode(s: String): Account? = try {
        val o = migrate(JSONObject(s))
        val a = Account()
        a.credits = o.optDouble("credits", 50.0)
        a.autoFight = o.optBoolean("autoFight", true)
        a.autoGel = o.optBoolean("autoGel", true)
        a.queenKills = o.optInt("queenKills", 0)
        a.lastSeen = o.optLong("lastSeen", System.currentTimeMillis())
        o.optJSONObject("cargo")?.let { c ->
            c.keys().forEach { k -> if (ITEMS.containsKey(baseId(k))) a.cargo[k] = c.optInt(k, 0) }
        }
        o.optJSONArray("mapKills")?.let { arr ->
            for (i in 0 until minOf(arr.length(), a.mapKills.size)) a.mapKills[i] = arr.optInt(i, 0)
        }
        o.optJSONArray("seenItems")?.let { arr -> for (i in 0 until arr.length()) a.seenItems.add(arr.optString(i)) }
        o.optJSONArray("seenMaps")?.let { arr -> for (i in 0 until arr.length()) a.seenMaps.add(arr.optInt(i)) }
        o.optJSONObject("seenDrops")?.let { j ->
            j.keys().forEach { k ->
                val arr = j.optJSONArray(k) ?: return@forEach
                val set = HashSet<String>()
                for (i in 0 until arr.length()) set.add(arr.optString(i))
                a.seenDrops[k] = set
            }
        }
        o.optJSONObject("monsterKills")?.let { j -> j.keys().forEach { k -> a.monsterKills[k] = j.optInt(k, 0) } }
        a.teleports = o.optInt("teleports", TELEPORTS_PER_DAY)
        a.teleAnchor = o.optLong("teleAnchor", System.currentTimeMillis())
        o.optJSONObject("upgrades")?.let { j -> j.keys().forEach { k -> a.upgrades[k] = j.optInt(k, 0) } }
        o.optJSONArray("autoSell")?.let { arr -> for (i in 0 until arr.length()) a.autoSell.add(arr.optString(i)) }
        o.optJSONObject("counters")?.let { j -> j.keys().forEach { k -> a.counters[k] = j.optLong(k, 0L) } }
        o.optJSONObject("shards")?.let { j -> j.keys().forEach { k -> a.shards[k] = j.optInt(k, 0) } }
        a.questIdx = o.optInt("questIdx", 0)
        a.questBase = o.optLong("questBase", 0L)
        a.dailyDay = o.optLong("dailyDay", -1L)
        a.dailyBonusClaimed = o.optBoolean("dailyBonus", false)
        o.optJSONArray("dailies")?.let { arr ->
            for (i in 0 until arr.length()) {
                val t = arr.optJSONObject(i) ?: continue
                val type = runCatching { QType.valueOf(t.optString("type")) }.getOrNull() ?: continue
                a.dailies.add(DailyTask(type, t.optString("key"), t.optInt("n", 1), t.optInt("cr", 0), t.optLong("base", 0L), t.optBoolean("claimed", false)))
            }
        }
        o.optJSONObject("gear")?.let { j ->
            j.keys().forEach { id ->
                val g = j.optJSONObject(id) ?: return@forEach
                val bonus = HashMap<String, Double>()
                g.optJSONObject("bonus")?.let { b -> b.keys().forEach { k -> bonus[k] = b.optDouble(k, 0.0) } }
                a.gear[id] = GearRoll(bonus, g.optInt("plus", 0))
            }
        }
        a.nextGear = o.optInt("nextGear", 1)
        a.queenTier = o.optInt("queenTier", 0)
        a.queenBest = o.optInt("queenBest", -1)
        a.loginDay = o.optLong("loginDay", -1L)
        a.loginStreak = o.optInt("loginStreak", 0)
        o.optJSONArray("furnaces")?.let { arr ->
            for (i in 0 until arr.length()) {
                val f = arr.optJSONObject(i) ?: continue
                a.furnaces.add(Furnace(f.optString("bar").ifEmpty { null }, f.optInt("q", 0), f.optLong("t", 0L)))
            }
        }
        // older saves: everything already in cargo counts as discovered
        a.seenItems.addAll(a.cargo.keys.map { baseId(it) })
        val hs = o.optJSONArray("heroes") ?: JSONArray()
        for (i in 0 until hs.length()) {
            val j = hs.getJSONObject(i)
            val cls = runCatching { Cls.valueOf(j.getString("cls")) }.getOrDefault(Cls.VANGUARD)
            val h = Hero(j.optString("name", cls.title), cls)
            h.lvl = j.optInt("lvl", 1)
            h.xp = j.optDouble("xp", 0.0)
            j.optJSONArray("stats")?.let { arr -> for (k in 0 until minOf(4, arr.length())) h.stats[k] = arr.optInt(k, 5) }
            h.statPts = j.optInt("statPts", 0)
            h.skillPtsEarned = j.optInt("skillPtsE", 0)
            h.talentPtsEarned = j.optInt("talentPtsE", 1)
            j.optJSONArray("loadouts")?.let { arr ->
                for (li in 0 until minOf(arr.length(), h.loadouts.size)) {
                    val lj = arr.optJSONObject(li) ?: continue
                    val l = h.loadouts[li]
                    lj.optJSONObject("passives")?.let { t -> t.keys().forEach { k -> if (PASSIVE_BY_ID.containsKey(k)) l.passives[k] = t.optInt(k, 0) } }
                    lj.optJSONObject("ranks")?.let { t -> t.keys().forEach { k -> if (ACTIVE_BY_ID.containsKey(k)) l.ranks[k] = t.optInt(k, 0) } }
                    lj.optJSONArray("bar")?.let { b ->
                        for (k in 0 until minOf(b.length(), HOTBAR_SLOTS)) l.bar[k] = b.optString(k).takeIf { ACTIVE_BY_ID.containsKey(it) }
                    }
                }
            }
            h.lo = j.optInt("lo", 0).coerceIn(0, h.loadouts.size - 1)
            j.optJSONArray("bags")?.let { b -> for (k in 0 until b.length()) b.optString(k).takeIf { it in BAG_SLOTS }?.let { h.bags.add(it) } }
            j.optJSONObject("tomes")?.let { t -> t.keys().forEach { k -> if (ACTIVE_BY_ID.containsKey(k)) h.tomeRanks[k] = t.optInt(k, 0) } }
            j.optJSONObject("effects")?.let { t ->
                t.keys().forEach { k -> t.optJSONArray(k)?.let { a -> h.effects[k] = Effect(a.optDouble(0, 0.0), a.optLong(1, 0L)) } }
            }
            j.optJSONObject("equip")?.let { e ->
                e.keys().forEach { k ->
                    val slot = runCatching { Slot.valueOf(k) }.getOrNull()
                    val id = e.optString(k)
                    if (slot != null && ITEMS.containsKey(baseId(id))) h.equip[slot] = id
                }
            }
            j.optJSONObject("skills")?.let { s ->
                Skill.values().forEach { sk ->
                    s.optJSONArray(sk.name)?.let { arr ->
                        h.skillLvl[sk] = arr.optInt(0, 1)
                        h.skillXp[sk] = arr.optDouble(1, 0.0)
                    }
                }
            }
            h.map = j.optInt("map", TOWN).coerceIn(0, MAPS.size - 1)
            h.activity = runCatching { Activity.valueOf(j.getString("activity")) }.getOrDefault(Activity.IDLE)
            h.nodeIdx = j.optInt("nodeIdx", -1)
            h.afkSince = j.optLong("afkSince", System.currentTimeMillis())
            h.sub = runCatching { Sub.valueOf(j.optString("sub")) }.getOrNull()
            j.optJSONObject("measured")?.let { m -> m.keys().forEach { k -> h.measured[k] = m.optDouble(k, 0.0) } }
            j.optJSONObject("inv")?.let { inv -> inv.keys().forEach { k -> if (ITEMS.containsKey(baseId(k))) h.inv[k] = inv.optInt(k, 0) } }
            a.seenItems.addAll(h.equip.values.map { baseId(it) })
            a.seenItems.addAll(h.inv.keys.map { baseId(it) })
            a.seenMaps.add(h.map)
            a.heroes.add(h)
        }
        a.seenMaps.add(TOWN)
        a.active = o.optInt("active", 0).coerceIn(0, maxOf(0, a.heroes.size - 1))
        a
    } catch (e: Exception) {
        null
    }
}
