package com.courieriot.frontier.game

import org.json.JSONArray
import org.json.JSONObject

object Save {
    const val VERSION = 1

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
        val hs = JSONArray()
        for (h in a.heroes) {
            val j = JSONObject()
            j.put("name", h.name)
            j.put("cls", h.cls.name)
            j.put("lvl", h.lvl)
            j.put("xp", h.xp)
            j.put("stats", JSONArray().also { arr -> h.stats.forEach { arr.put(it) } })
            j.put("statPts", h.statPts)
            j.put("talentPts", h.talentPts)
            j.put("talents", JSONObject().also { t -> h.talents.forEach { (k, v) -> t.put(k, v) } })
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
            hs.put(j)
        }
        o.put("heroes", hs)
        return o.toString()
    }

    fun decode(s: String): Account? = try {
        val o = JSONObject(s)
        val a = Account()
        a.credits = o.optDouble("credits", 50.0)
        a.autoFight = o.optBoolean("autoFight", true)
        a.autoGel = o.optBoolean("autoGel", true)
        a.queenKills = o.optInt("queenKills", 0)
        a.lastSeen = o.optLong("lastSeen", System.currentTimeMillis())
        o.optJSONObject("cargo")?.let { c ->
            c.keys().forEach { k -> if (ITEMS.containsKey(k)) a.cargo[k] = c.optInt(k, 0) }
        }
        o.optJSONArray("mapKills")?.let { arr ->
            for (i in 0 until minOf(arr.length(), a.mapKills.size)) a.mapKills[i] = arr.optInt(i, 0)
        }
        val hs = o.optJSONArray("heroes") ?: JSONArray()
        for (i in 0 until hs.length()) {
            val j = hs.getJSONObject(i)
            val cls = runCatching { Cls.valueOf(j.getString("cls")) }.getOrDefault(Cls.VANGUARD)
            val h = Hero(j.optString("name", cls.title), cls)
            h.lvl = j.optInt("lvl", 1)
            h.xp = j.optDouble("xp", 0.0)
            j.optJSONArray("stats")?.let { arr -> for (k in 0 until minOf(4, arr.length())) h.stats[k] = arr.optInt(k, 5) }
            h.statPts = j.optInt("statPts", 0)
            h.talentPts = j.optInt("talentPts", 0)
            j.optJSONObject("talents")?.let { t ->
                t.keys().forEach { k -> if (TALENT_BY_ID.containsKey(k)) h.talents[k] = t.optInt(k, 0) }
            }
            j.optJSONObject("equip")?.let { e ->
                e.keys().forEach { k ->
                    val slot = runCatching { Slot.valueOf(k) }.getOrNull()
                    val id = e.optString(k)
                    if (slot != null && ITEMS.containsKey(id)) h.equip[slot] = id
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
            a.heroes.add(h)
        }
        a.active = o.optInt("active", 0).coerceIn(0, maxOf(0, a.heroes.size - 1))
        a
    } catch (e: Exception) {
        null
    }
}
