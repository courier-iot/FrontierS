package com.courieriot.frontier.game

import kotlin.math.pow

// =====================================================================
//  Classes & stats
// =====================================================================

enum class Cls(
    val title: String,
    val mainStat: Int,
    val range: Float,
    val atkTime: Float,
    val aoe: Float,
    val color: Long,
    val weaponName: String,
    val blurb: String,
) {
    VANGUARD(
        "Vanguard", 0, 34f, 0.9f, 0f, 0xFFFF9A3D, "Blade",
        "Front-line brawler. Big HP and heavy blade swings that can cleave.",
    ),
    GUNSLINGER(
        "Gunslinger", 1, 165f, 0.75f, 0f, 0xFF3DE0FF, "Blaster",
        "Long-range shooter. Fast shots, deadly crits and a nose for loot.",
    ),
    VOIDMAGE(
        "Void Mage", 2, 145f, 1.1f, 55f, 0xFFB57BFF, "Focus",
        "Bends the void. Slow blasts that hit every foe near the target.",
    ),
}

val STAT_NAMES = listOf("STR", "AGI", "WIS", "LUK")
val STAT_DESC = listOf(
    "Max HP. Main damage stat for Vanguards.",
    "Crit chance and attack speed. Main stat for Gunslingers.",
    "Bonus XP. Main damage stat for Void Mages.",
    "Drop rate for every class.",
)

enum class Skill(val title: String, val verb: String) {
    MINING("Mining", "Mining"),
    HARVEST("Harvesting", "Harvesting"),
}

enum class Activity(val label: String) { IDLE("Idle"), FIGHT("Fighting"), GATHER("Gathering") }

/** Each class level costs 14% more XP than the one before (Idleon-style). */
const val XP_GROWTH = 1.14
fun xpToLevel(lv: Int): Double = 50.0 * XP_GROWTH.pow(lv - 1)
fun skillXpToLevel(lv: Int): Double = 12.0 * lv.toDouble().pow(1.7) + 8.0

// =====================================================================
//  Talents
// =====================================================================

data class TalentDef(
    val id: String,
    val name: String,
    val eff: String,
    val per: Double,
    val max: Int,
    val cls: Cls?,
    val desc: String,
    val pct: Boolean = true,
)

val TALENTS = listOf(
    // universal
    TalentDef("u_afk", "AFK Engine", "afk", 0.01, 30, null, "AFK gain rate"),
    TalentDef("u_hp", "Toughness", "hp", 0.03, 20, null, "Max HP"),
    TalentDef("u_luck", "Lucky Star", "drop", 0.02, 20, null, "Drop rate"),
    TalentDef("u_mine", "Prospector", "mine", 0.04, 25, null, "Mining power"),
    TalentDef("u_harv", "Green Thumb", "harv", 0.04, 25, null, "Harvesting power"),
    TalentDef("u_xp", "Fast Learner", "xp", 0.02, 20, null, "Class XP"),
    // vanguard
    TalentDef("v_dmg", "Power Strike", "dmg", 0.04, 30, Cls.VANGUARD, "Damage"),
    TalentDef("v_hp", "Iron Hull", "hp", 0.04, 25, Cls.VANGUARD, "Max HP"),
    TalentDef("v_spd", "Battle Rhythm", "atkspd", 0.02, 25, Cls.VANGUARD, "Attack speed"),
    TalentDef("v_def", "Bulwark", "def", 1.5, 25, Cls.VANGUARD, "Defense", pct = false),
    TalentDef("v_cleave", "Cleave", "cleave", 0.03, 25, Cls.VANGUARD, "Chance to hit every foe in reach"),
    TalentDef("v_regen", "Second Wind", "regen", 0.0015, 20, Cls.VANGUARD, "HP regen per second"),
    // gunslinger
    TalentDef("g_dmg", "Steady Aim", "dmg", 0.04, 30, Cls.GUNSLINGER, "Damage"),
    TalentDef("g_spd", "Quickdraw", "atkspd", 0.025, 25, Cls.GUNSLINGER, "Attack speed"),
    TalentDef("g_crit", "Critical Eye", "crit", 0.01, 25, Cls.GUNSLINGER, "Crit chance"),
    TalentDef("g_critd", "Overcharge", "critd", 0.05, 25, Cls.GUNSLINGER, "Crit damage"),
    TalentDef("g_move", "Fleet Foot", "move", 0.03, 15, Cls.GUNSLINGER, "Move speed"),
    TalentDef("g_scav", "Scavenger", "drop", 0.025, 20, Cls.GUNSLINGER, "Drop rate"),
    // void mage
    TalentDef("m_dmg", "Void Bolt", "dmg", 0.05, 30, Cls.VOIDMAGE, "Damage"),
    TalentDef("m_aoe", "Rift Echo", "aoe", 0.04, 20, Cls.VOIDMAGE, "Blast radius"),
    TalentDef("m_spd", "Mana Flow", "atkspd", 0.02, 25, Cls.VOIDMAGE, "Cast speed"),
    TalentDef("m_xp", "Xeno Lore", "xp", 0.03, 20, Cls.VOIDMAGE, "Class XP"),
    TalentDef("m_afk", "Astral Drift", "afk", 0.015, 20, Cls.VOIDMAGE, "AFK gain rate"),
    TalentDef("m_ward", "Astral Ward", "hp", 0.04, 25, Cls.VOIDMAGE, "Max HP"),
)
val TALENT_BY_ID: Map<String, TalentDef> = TALENTS.associateBy { it.id }

// =====================================================================
//  Items
// =====================================================================

enum class Slot(val label: String) {
    WEAPON("Weapon"), HELMET("Helmet"), ARMOR("Armor"), TRINKET("Trinket"), PICK("Pick"), SICKLE("Sickle")
}

enum class ItemType { MATERIAL, CONSUMABLE, GEAR, KEY }

data class ItemDef(
    val id: String,
    val name: String,
    val type: ItemType,
    val value: Int,
    val color: Long,
    val slot: Slot? = null,
    val cls: Cls? = null,
    val lvl: Int = 1,
    val atk: Int = 0,
    val def: Int = 0,
    val hp: Int = 0,
    val power: Int = 0,
    val bonus: Map<String, Double> = emptyMap(),
    val heal: Double = 0.0,
    val desc: String = "",
)

data class Tier(
    val key: String,
    val name: String,
    val lvl: Int,
    val color: Long,
    val atk: Int,
    val hDef: Int,
    val hHp: Int,
    val aDef: Int,
    val aHp: Int,
    val tool: Int,
    val value: Int,
)

val TIERS = listOf(
    Tier("copper", "Copper", 1, 0xFFE08A4A, 4, 2, 10, 3, 20, 2, 20),
    Tier("iron", "Iron", 8, 0xFFC0CCD8, 12, 6, 30, 9, 50, 5, 90),
    Tier("prism", "Prism", 15, 0xFF7DF9FF, 26, 13, 70, 18, 110, 10, 300),
    Tier("feral", "Feral", 22, 0xFF5AFF8A, 45, 22, 130, 32, 200, 17, 900),
    Tier("hive", "Hive", 30, 0xFFC6FF3D, 75, 36, 220, 52, 340, 27, 2500),
)

fun weaponId(tier: String, cls: Cls) = "${tier}_${cls.name.lowercase()}"

val BONUS_NAMES = mapOf(
    "dmg" to "Damage", "hp" to "Max HP", "atkspd" to "Attack speed", "crit" to "Crit chance",
    "critd" to "Crit damage", "drop" to "Drop rate", "xp" to "Class XP", "afk" to "AFK rate",
    "move" to "Move speed", "mine" to "Mining power", "harv" to "Harvesting power",
    "aoe" to "Blast radius", "cleave" to "Cleave chance", "regen" to "HP regen/s", "def" to "Defense",
)

private fun buildItems(): Map<String, ItemDef> {
    val l = mutableListOf<ItemDef>()
    fun mat(id: String, name: String, value: Int, color: Long, desc: String) =
        l.add(ItemDef(id, name, ItemType.MATERIAL, value, color, desc = desc))

    // monster parts
    mat("mite_shell", "Mite Shell", 2, 0xFF9C8B7A, "Dropped by Rock Mites.")
    mat("slug_gel", "Slug Gel", 3, 0xFF7CFFB2, "Glowing goo from Glow Slugs.")
    mat("crystal_leg", "Crystal Leg", 8, 0xFF7DF9FF, "Snapped off a Crystal Crawler.")
    mat("bat_wing", "Shard Wing", 11, 0xFFB0A0FF, "A Shard Bat's glassy wing.")
    mat("spore_sack", "Spore Sack", 20, 0xFFD0FF5A, "Handle gently. Dropped by Spore Shamblers.")
    mat("lizard_fang", "Lizard Fang", 28, 0xFF5AFF8A, "Still sharp. Dropped by Fang Lizards.")
    mat("hive_chitin", "Hive Chitin", 40, 0xFFC6FF3D, "Hard plating from the Hive swarm.")
    mat("mandible", "Warrior Mandible", 55, 0xFFFFD23D, "Torn from a Hive Warrior.")
    mat("queen_jelly", "Royal Jelly", 600, 0xFFFF5BE1, "Pulsing jelly from the Hive Queen. Save it.")
    // ores
    mat("copper_ore", "Copper Ore", 3, 0xFFE08A4A, "Mined from Copper Veins.")
    mat("iron_ore", "Iron Ore", 9, 0xFFC0CCD8, "Mined from Iron Veins.")
    mat("prism_shard", "Prism Shard", 22, 0xFF7DF9FF, "Mined from Prism Clusters.")
    mat("void_ore", "Void Ore", 50, 0xFFB57BFF, "Mined from Void Veins. Cold to the touch.")
    // flora
    mat("moss_puff", "Moss Puff", 3, 0xFF8DFF7A, "Harvested from Moss Patches.")
    mat("spore_stalk", "Spore Stalk", 12, 0xFFFFB35A, "Harvested from Spore Stalks.")
    mat("starbloom", "Starbloom", 35, 0xFFFFE27A, "A flower that glows like a star.")

    // consumables & keys
    l.add(ItemDef("med_gel", "Med Gel", ItemType.CONSUMABLE, 8, 0xFFFF6B8A, heal = 0.4, desc = "Heals 40% HP. Used automatically when HP is low."))
    l.add(ItemDef("nano_gel", "Nano Gel", ItemType.CONSUMABLE, 30, 0xFFFF3DB0, heal = 0.75, desc = "Heals 75% HP. Used before Med Gels."))
    l.add(ItemDef("hive_sigil", "Hive Sigil", ItemType.KEY, 500, 0xFFFF5BE1, desc = "Opens the Queen's Chamber. Used up on entry."))

    // tiered gear
    for (t in TIERS) {
        for (c in Cls.values()) {
            l.add(
                ItemDef(
                    weaponId(t.key, c), "${t.name} ${c.weaponName}", ItemType.GEAR, t.value, t.color,
                    slot = Slot.WEAPON, cls = c, lvl = t.lvl, atk = t.atk,
                    desc = "${c.title} weapon.",
                ),
            )
        }
        l.add(ItemDef("${t.key}_helmet", "${t.name} Helmet", ItemType.GEAR, t.value, t.color, slot = Slot.HELMET, lvl = t.lvl, def = t.hDef, hp = t.hHp))
        l.add(ItemDef("${t.key}_armor", "${t.name} Suit", ItemType.GEAR, (t.value * 1.4).toInt(), t.color, slot = Slot.ARMOR, lvl = t.lvl, def = t.aDef, hp = t.aHp))
        l.add(ItemDef("${t.key}_pick", "${t.name} Pick", ItemType.GEAR, t.value, t.color, slot = Slot.PICK, lvl = t.lvl, power = t.tool, desc = "Mining tool."))
        l.add(ItemDef("${t.key}_sickle", "${t.name} Sickle", ItemType.GEAR, t.value, t.color, slot = Slot.SICKLE, lvl = t.lvl, power = t.tool, desc = "Harvesting tool."))
    }
    // boss weapons
    for (c in Cls.values()) {
        l.add(
            ItemDef(
                weaponId("queen", c), "Queen's ${c.weaponName}", ItemType.GEAR, 8000, 0xFFFF5BE1,
                slot = Slot.WEAPON, cls = c, lvl = 35, atk = 120, bonus = mapOf("dmg" to 0.10),
                desc = "Dropped by the Hive Queen.",
            ),
        )
    }
    // trinkets
    l.add(ItemDef("moss_charm", "Moss Charm", ItemType.GEAR, 60, 0xFF8DFF7A, slot = Slot.TRINKET, lvl = 1, bonus = mapOf("xp" to 0.08)))
    l.add(ItemDef("crystal_lens", "Crystal Lens", ItemType.GEAR, 250, 0xFF7DF9FF, slot = Slot.TRINKET, lvl = 10, bonus = mapOf("crit" to 0.05, "xp" to 0.05)))
    l.add(ItemDef("spore_talisman", "Spore Talisman", ItemType.GEAR, 700, 0xFFD0FF5A, slot = Slot.TRINKET, lvl = 15, bonus = mapOf("drop" to 0.20)))
    l.add(ItemDef("starbloom_pendant", "Starbloom Pendant", ItemType.GEAR, 1200, 0xFFFFE27A, slot = Slot.TRINKET, lvl = 18, bonus = mapOf("afk" to 0.15, "xp" to 0.05)))
    l.add(ItemDef("hive_heart", "Hive Heart", ItemType.GEAR, 3000, 0xFFC6FF3D, slot = Slot.TRINKET, lvl = 28, bonus = mapOf("dmg" to 0.20, "hp" to 0.10)))
    l.add(ItemDef("queen_crown", "Queen's Crown", ItemType.GEAR, 12000, 0xFFFF5BE1, slot = Slot.TRINKET, lvl = 35, bonus = mapOf("dmg" to 0.25, "afk" to 0.10, "drop" to 0.20), desc = "Dropped by the Hive Queen."))
    return LinkedHashMap<String, ItemDef>().also { m -> l.forEach { m[it.id] = it } }
}

val ITEMS: Map<String, ItemDef> = buildItems()
fun item(id: String): ItemDef? = ITEMS[id]

// =====================================================================
//  Monsters, nodes, maps
// =====================================================================

enum class Shape { BUG, SLUG, BAT, LIZARD, QUEEN }

data class Drop(val item: String, val chance: Double)

data class MonsterDef(
    val id: String,
    val name: String,
    val lvl: Int,
    val hp: Double,
    val atk: Double,
    val xp: Double,
    val credits: Int,
    val speed: Float,
    val shape: Shape,
    val color: Long,
    val drops: List<Drop>,
    val flying: Boolean = false,
    val size: Float = 1f,
    val boss: Boolean = false,
)

val MONSTERS: Map<String, MonsterDef> = listOf(
    MonsterDef("rock_mite", "Rock Mite", 1, 12.0, 3.0, 6.0, 2, 28f, Shape.BUG, 0xFF9C8B7A,
        listOf(Drop("mite_shell", 0.35), Drop("copper_ore", 0.08), Drop("copper_helmet", 0.004))),
    MonsterDef("glow_slug", "Glow Slug", 3, 24.0, 5.0, 8.0, 4, 18f, Shape.SLUG, 0xFF7CFFB2,
        listOf(Drop("slug_gel", 0.35), Drop("moss_puff", 0.05), Drop("med_gel", 0.03))),
    MonsterDef("crystal_crawler", "Crystal Crawler", 7, 70.0, 11.0, 11.0, 9, 32f, Shape.BUG, 0xFF7DF9FF,
        listOf(Drop("crystal_leg", 0.30), Drop("iron_ore", 0.08), Drop("iron_helmet", 0.003))),
    MonsterDef("shard_bat", "Shard Bat", 10, 95.0, 15.0, 14.0, 12, 40f, Shape.BAT, 0xFFB0A0FF,
        listOf(Drop("bat_wing", 0.30), Drop("prism_shard", 0.05), Drop("med_gel", 0.03)), flying = true),
    MonsterDef("spore_shambler", "Spore Shambler", 15, 230.0, 26.0, 18.0, 22, 16f, Shape.SLUG, 0xFFD0FF5A,
        listOf(Drop("spore_sack", 0.30), Drop("spore_stalk", 0.06), Drop("med_gel", 0.04)), size = 1.3f),
    MonsterDef("fang_lizard", "Fang Lizard", 19, 330.0, 34.0, 22.0, 30, 44f, Shape.LIZARD, 0xFF5AFF8A,
        listOf(Drop("lizard_fang", 0.28), Drop("starbloom", 0.03), Drop("prism_armor", 0.002))),
    MonsterDef("hive_drone", "Hive Drone", 24, 520.0, 48.0, 28.0, 45, 46f, Shape.BAT, 0xFFC6FF3D,
        listOf(Drop("hive_chitin", 0.30), Drop("void_ore", 0.05), Drop("nano_gel", 0.02)), flying = true),
    MonsterDef("hive_warrior", "Hive Warrior", 28, 800.0, 65.0, 34.0, 60, 30f, Shape.BUG, 0xFFFFD23D,
        listOf(Drop("mandible", 0.25), Drop("hive_chitin", 0.15), Drop("feral_helmet", 0.002)), size = 1.35f),
    MonsterDef("hive_queen", "Hive Queen", 35, 30000.0, 120.0, 3000.0, 2500, 22f, Shape.QUEEN, 0xFFFF5BE1,
        listOf(Drop("queen_jelly", 1.0)), size = 2.6f, boss = true),
).associateBy { it.id }

data class NodeDef(
    val id: String,
    val name: String,
    val skill: Skill,
    val lvl: Int,
    val hardness: Double,
    val item: String,
    val xp: Double,
    val color: Long,
)

val NODES: Map<String, NodeDef> = listOf(
    NodeDef("copper_vein", "Copper Vein", Skill.MINING, 1, 6.0, "copper_ore", 5.0, 0xFFE08A4A),
    NodeDef("iron_vein", "Iron Vein", Skill.MINING, 5, 20.0, "iron_ore", 14.0, 0xFFC0CCD8),
    NodeDef("prism_node", "Prism Cluster", Skill.MINING, 12, 55.0, "prism_shard", 32.0, 0xFF7DF9FF),
    NodeDef("void_vein", "Void Vein", Skill.MINING, 20, 120.0, "void_ore", 70.0, 0xFFB57BFF),
    NodeDef("moss_patch", "Moss Patch", Skill.HARVEST, 1, 6.0, "moss_puff", 5.0, 0xFF8DFF7A),
    NodeDef("spore_node", "Spore Stalk", Skill.HARVEST, 5, 20.0, "spore_stalk", 14.0, 0xFFFFB35A),
    NodeDef("starbloom_node", "Starbloom", Skill.HARVEST, 14, 70.0, "starbloom", 40.0, 0xFFFFE27A),
).associateBy { it.id }

enum class StationKind(val label: String) { TRADER("TRADER"), FORGE("FORGE"), STARMAP("STAR MAP"), BUNKS("CREW BUNKS") }

data class StationDef(val kind: StationKind, val x: Float)
data class NodeSpot(val node: String, val x: Float, val plat: Int = 0)

/** A one-way platform. Index 0 of [MapDef.all] is always the ground. */
data class Plat(val x1: Float, val x2: Float, val y: Float)

/** A rope linking platform [bottom] to platform [top] at [x]. */
data class Rope(val x: Float, val bottom: Int, val top: Int)

const val PORTAL_INSET = 42f

data class MapDef(
    val name: String,
    val width: Float,
    val mobs: List<String>,
    val nodes: List<NodeSpot>,
    val skyTop: Long,
    val skyBottom: Long,
    val hillFar: Long,
    val hillNear: Long,
    val ground: Long,
    val groundTop: Long,
    val planet: Long,
    val plats: List<Plat> = emptyList(),
    val ropes: List<Rope> = emptyList(),
    val unlockKills: Int = 0,
    val maxMobs: Int = 7,
    val town: Boolean = false,
    val boss: Boolean = false,
    val stations: List<StationDef> = emptyList(),
    val blurb: String = "",
) {
    val all: List<Plat> = listOf(Plat(0f, width, 0f)) + plats
    val topY: Float = all.maxOf { it.y }
}

const val TOWN = 0
const val BOSS_MAP = 5

val MAPS = listOf(
    MapDef(
        "Landing Zone", 1100f, emptyList(), emptyList(),
        0xFF0B1030, 0xFF2A1F55, 0xFF1C1940, 0xFF262150, 0xFF2B2A44, 0xFF6B6F95, 0xFFFFB35A,
        town = true, maxMobs = 0,
        stations = listOf(
            StationDef(StationKind.BUNKS, 200f),
            StationDef(StationKind.TRADER, 420f),
            StationDef(StationKind.FORGE, 650f),
            StationDef(StationKind.STARMAP, 870f),
        ),
        blurb = "Your colony's landing pad on Kepler-9. Trade, forge and plan.",
    ),
    MapDef(
        "Crater Fields", 1700f, listOf("rock_mite", "glow_slug"),
        listOf(NodeSpot("copper_vein", 780f, 3), NodeSpot("moss_patch", 1520f, 0)),
        0xFF120A26, 0xFF5A2A4A, 0xFF3A2238, 0xFF4E2C40, 0xFF5A3A36, 0xFFB08060, 0xFF7DF9FF,
        plats = listOf(Plat(260f, 640f, 72f), Plat(900f, 1360f, 72f), Plat(520f, 1020f, 144f)),
        ropes = listOf(Rope(320f, 0, 1), Rope(1300f, 0, 2), Rope(600f, 1, 3), Rope(960f, 2, 3)),
        blurb = "Dusty craters full of Rock Mites and Glow Slugs.",
    ),
    MapDef(
        "Crystal Caves", 1800f, listOf("crystal_crawler", "shard_bat"),
        listOf(NodeSpot("iron_vein", 640f, 4), NodeSpot("prism_node", 1350f, 5)),
        0xFF040A1A, 0xFF10304A, 0xFF0E2238, 0xFF143048, 0xFF1C2A40, 0xFF4AB8D8, 0xFFB57BFF,
        plats = listOf(
            Plat(150f, 560f, 75f), Plat(700f, 1100f, 75f), Plat(1250f, 1650f, 75f),
            Plat(380f, 880f, 150f), Plat(1000f, 1450f, 150f),
        ),
        ropes = listOf(
            Rope(210f, 0, 1), Rope(760f, 0, 2), Rope(1590f, 0, 3),
            Rope(500f, 1, 4), Rope(820f, 2, 4), Rope(1050f, 2, 5), Rope(1300f, 3, 5),
        ),
        unlockKills = 80,
        blurb = "Glittering tunnels. Bats swoop from the ceiling.",
    ),
    MapDef(
        "Spore Jungle", 1800f, listOf("spore_shambler", "fang_lizard"),
        listOf(NodeSpot("spore_node", 850f, 0), NodeSpot("starbloom_node", 900f, 3)),
        0xFF06140C, 0xFF1E4A22, 0xFF123018, 0xFF1A4020, 0xFF22381E, 0xFF6FBF4A, 0xFFFFE27A,
        plats = listOf(Plat(200f, 700f, 78f), Plat(1000f, 1600f, 78f), Plat(450f, 1250f, 156f)),
        ropes = listOf(Rope(260f, 0, 1), Rope(1540f, 0, 2), Rope(640f, 1, 3), Rope(1060f, 2, 3)),
        unlockKills = 150,
        blurb = "Humid alien jungle. Mind the fangs.",
    ),
    MapDef(
        "Hive Outskirts", 1800f, listOf("hive_drone", "hive_warrior"),
        listOf(NodeSpot("void_vein", 900f, 2)),
        0xFF140A04, 0xFF5A3A0A, 0xFF3A2408, 0xFF4E3010, 0xFF3A2A12, 0xFFC6A23D, 0xFFFF5BE1,
        plats = listOf(Plat(150f, 600f, 75f), Plat(500f, 1300f, 150f), Plat(1200f, 1650f, 75f)),
        ropes = listOf(Rope(210f, 0, 1), Rope(1590f, 0, 3), Rope(560f, 1, 2), Rope(1250f, 3, 2)),
        unlockKills = 250,
        blurb = "The edge of the Hive. Something huge waits deeper in.",
    ),
    MapDef(
        "Queen's Chamber", 1200f, emptyList(), emptyList(),
        0xFF1A0414, 0xFF4A0A3A, 0xFF300828, 0xFF420C36, 0xFF2E0E26, 0xFFFF5BE1, 0xFFFF5BE1,
        plats = listOf(Plat(70f, 320f, 85f), Plat(880f, 1130f, 85f)),
        ropes = listOf(Rope(130f, 0, 1), Rope(1070f, 0, 2)),
        unlockKills = 300, maxMobs = 0, boss = true,
        blurb = "Boss arena. Costs a Hive Sigil to enter. Climb the ledges to dodge her slam.",
    ),
)

// =====================================================================
//  Forge recipes & shop
// =====================================================================

data class Recipe(val out: String, val qty: Int, val cost: List<Pair<String, Int>>, val credits: Int)

private fun buildRecipes(): List<Recipe> {
    val r = mutableListOf<Recipe>()
    val mats = mapOf(
        "iron" to Triple("iron_ore", "crystal_leg", "mite_shell"),
        "prism" to Triple("prism_shard", "bat_wing", "iron_ore"),
        "feral" to Triple("lizard_fang", "spore_sack", "prism_shard"),
        "hive" to Triple("hive_chitin", "mandible", "void_ore"),
    )
    // consumables & trinkets first (most useful early)
    r.add(Recipe("med_gel", 3, listOf("slug_gel" to 4, "moss_puff" to 2), 10))
    r.add(Recipe("moss_charm", 1, listOf("moss_puff" to 15, "slug_gel" to 10), 40))
    r.add(Recipe("crystal_lens", 1, listOf("crystal_leg" to 15, "prism_shard" to 5), 300))
    r.add(Recipe("spore_talisman", 1, listOf("spore_sack" to 20, "spore_stalk" to 10), 800))
    r.add(Recipe("starbloom_pendant", 1, listOf("starbloom" to 12, "slug_gel" to 30), 1200))
    r.add(Recipe("nano_gel", 3, listOf("spore_sack" to 3, "starbloom" to 1), 60))
    r.add(Recipe("hive_heart", 1, listOf("hive_chitin" to 30, "mandible" to 15, "starbloom" to 10), 3000))
    r.add(Recipe("hive_sigil", 1, listOf("hive_chitin" to 20, "mandible" to 10, "starbloom" to 5), 2000))
    for (t in TIERS.drop(1)) {
        val (p, s, x) = mats.getValue(t.key)
        val c = t.value * 2
        for (cls in Cls.values()) r.add(Recipe(weaponId(t.key, cls), 1, listOf(p to 12, s to 8, x to 6), c))
        r.add(Recipe("${t.key}_helmet", 1, listOf(p to 8, s to 6, x to 4), c))
        r.add(Recipe("${t.key}_armor", 1, listOf(p to 14, s to 10, x to 6), c))
        r.add(Recipe("${t.key}_pick", 1, listOf(p to 10, x to 8), c / 2))
        r.add(Recipe("${t.key}_sickle", 1, listOf(p to 10, s to 5), c / 2))
    }
    return r
}

val RECIPES: List<Recipe> = buildRecipes()

val SHOP: List<Pair<String, Int>> = buildList {
    add("med_gel" to 25)
    for (c in Cls.values()) add(weaponId("copper", c) to 60)
    add("copper_helmet" to 80)
    add("copper_armor" to 120)
    add("copper_pick" to 50)
    add("copper_sickle" to 50)
}

const val MAX_HEROES = 3
const val AFK_CAP_SECONDS = 24 * 3600.0
