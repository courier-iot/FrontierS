package com.courieriot.frontier.game

/**
 * Game content as data. Everything a world is made of (items, monsters, nodes, maps, recipes,
 * shop, quests, shards, refinery, upgrades, mini-bosses) can be exported to JSON and loaded
 * back, so balance tweaks and new worlds don't need code changes.
 *
 * The app ships assets/content/world1.json; if it is missing or broken the built-in defaults are used.
 */
object ContentIO {
    const val FORMAT = 1

    private fun hex(c: Long): String = "#" + String.format("%08X", c and 0xFFFFFFFFL)
    private fun col(m: Map<String, Any?>, k: String, def: Long = 0xFFFFFFFF): Long {
        val s = m.strOrNull(k) ?: return def
        return s.removePrefix("#").toLongOrNull(16) ?: def
    }
    private fun pairs(l: List<Pair<String, Int>>): List<Any?> = l.map { listOf(it.first, it.second) }
    private fun readPairs(v: Any?): List<Pair<String, Int>> = v.list().mapNotNull { p ->
        val x = p.list()
        if (x.size < 2) null else (x[0] as? String ?: return@mapNotNull null) to ((x[1] as? Double)?.toInt() ?: 0)
    }

    // =================================================================
    //  export
    // =================================================================

    fun export(): Map<String, Any?> {
        val out = LinkedHashMap<String, Any?>()
        out["_note"] = "Frontier S game content. Edit values here; the game loads this file at startup."
        out["format"] = FORMAT
        out["items"] = ITEMS.values.map { d ->
            LinkedHashMap<String, Any?>().apply {
                put("id", d.id); put("name", d.name); put("type", d.type.name); put("value", d.value); put("color", hex(d.color))
                d.slot?.let { put("slot", it.name) }
                d.cls?.let { put("cls", it.name) }
                if (d.lvl != 1) put("lvl", d.lvl)
                if (d.atk != 0) put("atk", d.atk)
                if (d.def != 0) put("def", d.def)
                if (d.hp != 0) put("hp", d.hp)
                if (d.power != 0) put("power", d.power)
                if (d.bonus.isNotEmpty()) put("bonus", LinkedHashMap(d.bonus))
                if (d.heal != 0.0) put("heal", d.heal)
                if (d.desc.isNotEmpty()) put("desc", d.desc)
                if (d.effect.isNotEmpty()) { put("effect", LinkedHashMap(d.effect)); put("dur", d.dur) }
                d.use?.let { put("use", it) }
                d.set?.let { put("set", it) }
            }
        }
        out["monsters"] = MONSTERS.values.map { m ->
            LinkedHashMap<String, Any?>().apply {
                put("id", m.id); put("name", m.name); put("lvl", m.lvl); put("hp", m.hp); put("atk", m.atk)
                put("xp", m.xp); put("credits", m.credits); put("speed", m.speed); put("shape", m.shape.name); put("color", hex(m.color))
                if (m.flying) put("flying", true)
                if (m.size != 1f) put("size", m.size)
                if (m.boss) put("boss", true)
                if (m.ai != Ai.WALK) put("ai", m.ai.name)
                put("drops", m.drops.map { listOf(it.item, it.chance) })
            }
        }
        out["nodes"] = NODES.values.map { n ->
            linkedMapOf<String, Any?>(
                "id" to n.id, "name" to n.name, "skill" to n.skill.name, "lvl" to n.lvl, "hardness" to n.hardness,
                "item" to n.item, "xp" to n.xp, "color" to hex(n.color),
            )
        }
        out["maps"] = MAPS.map { m ->
            LinkedHashMap<String, Any?>().apply {
                put("name", m.name); put("width", m.width); put("blurb", m.blurb)
                put("mobs", m.mobs)
                put("nodes", m.nodes.map { listOf(it.node, it.x, it.plat) })
                put("colors", listOf(m.skyTop, m.skyBottom, m.hillFar, m.hillNear, m.ground, m.groundTop, m.planet).map { hex(it) })
                put("plats", m.plats.map { listOf(it.x1, it.x2, it.y) })
                put("ropes", m.ropes.map { listOf(it.x, it.bottom, it.top) })
                put("left", m.left); put("right", m.right)
                if (m.killsOn >= 0) { put("killsOn", m.killsOn); put("unlockKills", m.unlockKills) }
                m.reqSkill?.let { put("reqSkill", it.name); put("reqSkillLvl", m.reqSkillLvl) }
                put("maxMobs", m.maxMobs)
                if (m.town) put("town", true)
                if (m.boss) put("boss", true)
                if (m.cave) put("cave", true)
                if (m.stations.isNotEmpty()) put("stations", m.stations.map { listOf(it.kind.name, it.x) })
                put("mapX", m.mapX); put("mapY", m.mapY)
            }
        }
        out["recipes"] = RECIPES.map { r -> linkedMapOf<String, Any?>("out" to r.out, "qty" to r.qty, "cost" to pairs(r.cost), "credits" to r.credits) }
        out["shop"] = SHOP.map { e -> linkedMapOf<String, Any?>("item" to e.item, "price" to e.price, "needs" to e.needs) }
        out["quests"] = QUESTS.map { q ->
            linkedMapOf<String, Any?>(
                "title" to q.title, "text" to q.text, "type" to q.type.name, "key" to q.key, "n" to q.n,
                "credits" to q.credits, "items" to pairs(q.items), "teleports" to q.teleports, "talentPts" to q.talentPts,
            )
        }
        out["shards"] = SHARDS.values.map { linkedMapOf<String, Any?>("monster" to it.monster, "bonus" to it.bonus, "per" to it.per, "desc" to it.desc, "link" to it.link) }
        out["refines"] = REFINES.map {
            linkedMapOf<String, Any?>("bar" to it.bar, "ore" to it.ore, "oreQty" to it.oreQty, "secs" to it.secs, "smithXp" to it.smithXp, "lvl" to it.lvl)
        }
        out["upgrades"] = UPGRADES.map {
            linkedMapOf<String, Any?>("id" to it.id, "name" to it.name, "desc" to it.desc, "max" to it.max, "base" to it.base, "growth" to it.growth)
        }
        out["miniBosses"] = MINI_BOSSES.map { linkedMapOf<String, Any?>("map" to it.map, "name" to it.name, "monster" to it.monster) }
        return out
    }

    /** Standard JSON (no comments), so any JSON tool or validator accepts it. */
    fun exportText(): String = Json.write(export()) + "\n"

    // =================================================================
    //  load
    // =================================================================

    /** Replaces all content tables from [text]. Returns null on success, or an error message (tables untouched). */
    fun load(text: String): String? {
        return try {
            val root = Json.parse(text).obj()
            val items = root["items"].list().map { it.obj() }.map { o ->
                ItemDef(
                    o.str("id"), o.str("name"), ItemType.valueOf(o.str("type", "MATERIAL")), o.int("value"), col(o, "color"),
                    slot = o.strOrNull("slot")?.let { Slot.valueOf(it) },
                    cls = o.strOrNull("cls")?.let { Cls.valueOf(it) },
                    lvl = o.int("lvl", 1), atk = o.int("atk"), def = o.int("def"), hp = o.int("hp"), power = o.int("power"),
                    bonus = o["bonus"].obj().mapValues { (it.value as? Double) ?: 0.0 },
                    heal = o.dbl("heal"), desc = o.str("desc"),
                    effect = o["effect"].obj().mapValues { (it.value as? Double) ?: 0.0 }, dur = o.int("dur"),
                    use = o.strOrNull("use"), set = o.strOrNull("set"),
                )
            }
            val monsters = root["monsters"].list().map { it.obj() }.map { o ->
                MonsterDef(
                    o.str("id"), o.str("name"), o.int("lvl", 1), o.dbl("hp", 10.0), o.dbl("atk", 1.0), o.dbl("xp", 1.0), o.int("credits"),
                    o.flt("speed", 30f), Shape.valueOf(o.str("shape", "BUG")), col(o, "color"),
                    o["drops"].list().map { d -> val x = d.list(); Drop(x[0] as String, (x[1] as Double)) },
                    flying = o.bool("flying"), size = o.flt("size", 1f), boss = o.bool("boss"),
                    ai = o.strOrNull("ai")?.let { Ai.valueOf(it) } ?: Ai.WALK,
                )
            }
            val nodes = root["nodes"].list().map { it.obj() }.map { o ->
                NodeDef(o.str("id"), o.str("name"), Skill.valueOf(o.str("skill", "MINING")), o.int("lvl", 1), o.dbl("hardness", 1.0), o.str("item"), o.dbl("xp"), col(o, "color"))
            }
            val maps = root["maps"].list().map { it.obj() }.map { o ->
                val c = o["colors"].list().map { (it as? String)?.removePrefix("#")?.toLongOrNull(16) ?: 0xFF000000 }
                fun cc(i: Int) = c.getOrElse(i) { 0xFF000000 }
                MapDef(
                    o.str("name"), o.flt("width", 1000f),
                    o["mobs"].list().map { it as String },
                    o["nodes"].list().map { n -> val x = n.list(); NodeSpot(x[0] as String, (x[1] as Double).toFloat(), (x.getOrNull(2) as? Double)?.toInt() ?: 0) },
                    cc(0), cc(1), cc(2), cc(3), cc(4), cc(5), cc(6),
                    plats = o["plats"].list().map { p -> val x = p.list(); Plat((x[0] as Double).toFloat(), (x[1] as Double).toFloat(), (x[2] as Double).toFloat()) },
                    ropes = o["ropes"].list().map { r -> val x = r.list(); Rope((x[0] as Double).toFloat(), (x[1] as Double).toInt(), (x[2] as Double).toInt()) },
                    left = o.int("left", -1), right = o.int("right", -1),
                    killsOn = o.int("killsOn", -1), unlockKills = o.int("unlockKills"),
                    reqSkill = o.strOrNull("reqSkill")?.let { Skill.valueOf(it) }, reqSkillLvl = o.int("reqSkillLvl"),
                    maxMobs = o.int("maxMobs", 7), town = o.bool("town"), boss = o.bool("boss"), cave = o.bool("cave"),
                    stations = o["stations"].list().map { st -> val x = st.list(); StationDef(StationKind.valueOf(x[0] as String), (x[1] as Double).toFloat()) },
                    blurb = o.str("blurb"), mapX = o.flt("mapX", 0.5f), mapY = o.flt("mapY", 0.5f),
                )
            }
            val recipes = root["recipes"].list().map { it.obj() }.map { o -> Recipe(o.str("out"), o.int("qty", 1), readPairs(o["cost"]), o.int("credits")) }
            val shop = root["shop"].list().map { it.obj() }.map { o -> ShopEntry(o.str("item"), o.int("price"), o.strOrNull("needs")) }
            val quests = root["quests"].list().map { it.obj() }.map { o ->
                Quest(o.str("title"), o.str("text"), QType.valueOf(o.str("type")), o.str("key"), o.int("n", 1), o.int("credits"), readPairs(o["items"]), o.int("teleports"), o.int("talentPts"))
            }
            val shards = root["shards"].list().map { it.obj() }.map { o -> ShardDef(o.str("monster"), o.str("bonus"), o.dbl("per"), o.str("desc"), o.str("link")) }
            val refines = root["refines"].list().map { it.obj() }.map { o ->
                RefineDef(o.str("bar"), o.str("ore"), o.int("oreQty", 3), o.int("secs", 30), o.dbl("smithXp"), o.int("lvl", 1))
            }
            val upgrades = root["upgrades"].list().map { it.obj() }.map { o ->
                UpgradeDef(o.str("id"), o.str("name"), o.str("desc"), o.int("max", 1), o.dbl("base", 100.0), o.dbl("growth", 2.0))
            }
            val minis = root["miniBosses"].list().map { it.obj() }.map { o -> MiniBossDef(o.int("map"), o.str("name"), o.str("monster")) }

            val itemMap = LinkedHashMap<String, ItemDef>().also { m -> items.forEach { m[it.id] = it } }
            val monsterMap = monsters.associateBy { it.id }
            val nodeMap = nodes.associateBy { it.id }
            validate(itemMap, monsterMap, nodeMap, maps, recipes)?.let { return it }

            ITEMS = itemMap
            MONSTERS = monsterMap
            NODES = nodeMap
            MAPS = maps
            RECIPES = recipes
            SHOP = shop
            QUESTS = quests
            SHARDS = shards.associateBy { it.monster }
            REFINES = refines
            UPGRADES = upgrades
            MINI_BOSSES = minis
            null
        } catch (e: Exception) {
            "Content file error: ${e.message}"
        }
    }

    /** Checks cross-references so a typo in the content file can't crash the game later. */
    private fun validate(
        items: Map<String, ItemDef>,
        monsters: Map<String, MonsterDef>,
        nodes: Map<String, NodeDef>,
        maps: List<MapDef>,
        recipes: List<Recipe>,
    ): String? {
        for (m in monsters.values) for (d in m.drops) if (d.item !in items) return "Monster ${m.id} drops unknown item ${d.item}"
        for (n in nodes.values) if (n.item !in items) return "Node ${n.id} gives unknown item ${n.item}"
        maps.forEachIndexed { i, m ->
            for (id in m.mobs) if (id !in monsters) return "Map ${m.name} has unknown monster $id"
            for (s in m.nodes) {
                if (s.node !in nodes) return "Map ${m.name} has unknown node ${s.node}"
                if (s.plat !in m.all.indices) return "Map ${m.name} node on missing platform ${s.plat}"
            }
            for (r in m.ropes) if (r.bottom !in m.all.indices || r.top !in m.all.indices) return "Map ${m.name} rope links a missing platform"
            for (l in intArrayOf(m.left, m.right)) if (l >= maps.size) return "Map ${m.name} portal leads to missing map $l"
            if (m.killsOn >= maps.size) return "Map ${m.name} unlock refers to missing map ${m.killsOn}"
            if (i == TOWN && !m.town) return "Map 0 must be the town"
        }
        for (r in recipes) {
            if (r.out !in items) return "Recipe makes unknown item ${r.out}"
            for ((id, _) in r.cost) if (id !in items) return "Recipe for ${r.out} needs unknown item $id"
        }
        if ("hive_queen" !in monsters) return "The Hive Queen is missing"
        for (s in SETS) for (p in s.pieces) if (p !in items) return "Gear set ${s.name} is missing piece $p"
        return null
    }
}
