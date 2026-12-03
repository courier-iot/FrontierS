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
    val affinity: Skill,
) {
    VANGUARD(
        "Vanguard", 0, 34f, 0.9f, 0f, 0xFFFF9A3D, "Blade",
        "Front-line brawler. Big HP and heavy blade swings that can cleave. Born miner.",
        Skill.MINING,
    ),
    GUNSLINGER(
        "Gunslinger", 1, 165f, 0.75f, 0f, 0xFF3DE0FF, "Blaster",
        "Long-range shooter. Fast shots, deadly crits and a knack for the Forge.",
        Skill.SMITHING,
    ),
    VOIDMAGE(
        "Void Mage", 2, 145f, 1.1f, 55f, 0xFFB57BFF, "Focus",
        "Bends the void. Blasts that hit every foe near the target. Alien flora answers to them.",
        Skill.HARVEST,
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
    SMITHING("Smithing", "Smithing"),
}

/** Bonus a class gets on its own side skill (Idleon-style class skill boosts). */
const val AFFINITY_XP = 1.5
const val AFFINITY_POWER = 1.25

enum class Activity(val label: String) { IDLE("Idle"), FIGHT("Fighting"), GATHER("Gathering") }

/** Each class level costs 14% more XP than the one before (Idleon-style). */
const val XP_GROWTH = 1.22
fun xpToLevel(lv: Int): Double = 150.0 * XP_GROWTH.pow(lv - 1)

/** Enemies give full XP until you're this many levels above them… */
const val OUTLEVEL_GRACE = 2
/** …then 9% less for every further level (multiplied, so it never reaches zero). Credits are not affected. */
const val OUTLEVEL_PER = 0.91
/** Global scale on enemy credit drops. */
const val CREDIT_SCALE = 0.5
/** Chance for any normal monster to drop a Star Fragment (about 1 in 50,000). */
const val STAR_CHANCE = 0.00002

fun outlevelMult(heroLvl: Int, monLvl: Int): Double {
    val d = heroLvl - monLvl - OUTLEVEL_GRACE
    return if (d <= 0) 1.0 else OUTLEVEL_PER.pow(d)
}
fun skillXpToLevel(lv: Int): Double = 12.0 * lv.toDouble().pow(1.7) + 8.0

// =====================================================================
//  Skills (passive). Active abilities are Talents, see Content.kt.
// =====================================================================

/**
 * A passive skill. Each level adds [per] to stat [eff]. [link] ties it to a family of active
 * talents (a "t#tag" key): every level also adds [linkPer] power to those talents.
 */
data class PassiveDef(
    val id: String,
    val name: String,
    val eff: String,
    val per: Double,
    val max: Int,
    val cls: Cls?,
    val desc: String,
    val pct: Boolean = true,
    val sub: Sub? = null,
    val link: String? = null,
    val linkPer: Double = 0.0,
)

val PASSIVES = listOf(
    // universal
    PassiveDef("u_afk", "AFK Engine", "afk", 0.01, 30, null, "AFK gain rate"),
    PassiveDef("u_hp", "Toughness", "hp", 0.03, 20, null, "Max HP"),
    PassiveDef("u_luck", "Lucky Star", "drop", 0.02, 20, null, "Drop rate"),
    PassiveDef("u_mine", "Prospector", "mine", 0.04, 25, null, "Mining power", link = "mining", linkPer = 0.03),
    PassiveDef("u_harv", "Green Thumb", "harv", 0.04, 25, null, "Harvesting power", link = "harvest", linkPer = 0.03),
    PassiveDef("u_xp", "Fast Learner", "xp", 0.02, 20, null, "Class XP"),
    // vanguard
    PassiveDef("v_dmg", "Power Strike", "dmg", 0.04, 30, Cls.VANGUARD, "Damage", link = "strike", linkPer = 0.02),
    PassiveDef("v_hp", "Iron Hull", "hp", 0.04, 25, Cls.VANGUARD, "Max HP"),
    PassiveDef("v_spd", "Battle Rhythm", "atkspd", 0.02, 25, Cls.VANGUARD, "Attack speed", link = "multi", linkPer = 0.02),
    PassiveDef("v_def", "Bulwark", "def", 1.5, 25, Cls.VANGUARD, "Defense", pct = false, link = "buff", linkPer = 0.02),
    PassiveDef("v_cleave", "Cleave", "cleave", 0.03, 25, Cls.VANGUARD, "Chance to hit every foe in reach", link = "area", linkPer = 0.02),
    PassiveDef("v_regen", "Second Wind", "regen", 0.0015, 20, Cls.VANGUARD, "HP regen per second"),
    PassiveDef("v_mine", "Rock Breaker", "mine", 0.06, 25, Cls.VANGUARD, "Mining power (class specialty)", link = "mining", linkPer = 0.04),
    // gunslinger
    PassiveDef("g_dmg", "Steady Aim", "dmg", 0.04, 30, Cls.GUNSLINGER, "Damage", link = "strike", linkPer = 0.02),
    PassiveDef("g_spd", "Quickdraw", "atkspd", 0.025, 25, Cls.GUNSLINGER, "Attack speed", link = "barrage", linkPer = 0.02),
    PassiveDef("g_crit", "Critical Eye", "crit", 0.01, 25, Cls.GUNSLINGER, "Crit chance", link = "multi", linkPer = 0.02),
    PassiveDef("g_critd", "Overcharge", "critd", 0.05, 25, Cls.GUNSLINGER, "Crit damage", link = "line", linkPer = 0.02),
    PassiveDef("g_move", "Fleet Foot", "move", 0.03, 15, Cls.GUNSLINGER, "Move speed"),
    PassiveDef("g_scav", "Scavenger", "drop", 0.025, 20, Cls.GUNSLINGER, "Drop rate"),
    PassiveDef("g_smith", "Tinkerer", "smith", 0.02, 25, Cls.GUNSLINGER, "Chance to forge a bonus copy (class specialty)", link = "smith", linkPer = 0.04),
    // void mage
    PassiveDef("m_dmg", "Void Bolt", "dmg", 0.05, 30, Cls.VOIDMAGE, "Damage", link = "strike", linkPer = 0.02),
    PassiveDef("m_aoe", "Rift Echo", "aoe", 0.04, 20, Cls.VOIDMAGE, "Blast radius", link = "area", linkPer = 0.03),
    PassiveDef("m_spd", "Mana Flow", "atkspd", 0.02, 25, Cls.VOIDMAGE, "Cast speed", link = "buff", linkPer = 0.02),
    PassiveDef("m_xp", "Xeno Lore", "xp", 0.03, 20, Cls.VOIDMAGE, "Class XP"),
    PassiveDef("m_afk", "Astral Drift", "afk", 0.015, 20, Cls.VOIDMAGE, "AFK gain rate", link = "gather", linkPer = 0.02),
    PassiveDef("m_ward", "Astral Ward", "hp", 0.04, 25, Cls.VOIDMAGE, "Max HP"),
    PassiveDef("m_harv", "Bloomcaller", "harv", 0.06, 25, Cls.VOIDMAGE, "Harvesting power (class specialty)", link = "harvest", linkPer = 0.04),
)
val ALL_PASSIVES: List<PassiveDef> by lazy { PASSIVES + SUB_PASSIVES }
val PASSIVE_BY_ID: Map<String, PassiveDef> by lazy { ALL_PASSIVES.associateBy { it.id } }

// =====================================================================
//  Items
// =====================================================================

enum class Slot(val label: String) {
    WEAPON("Weapon"), HELMET("Helmet"), ARMOR("Armor"), TRINKET("Trinket"), RELIC("Relic"), PICK("Pick"), SICKLE("Sickle")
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
    /** Timed effect when used: stat key → amount, lasting [dur] seconds. */
    val effect: Map<String, Double> = emptyMap(),
    val dur: Int = 0,
    /** Special use: "tome:VANGUARD|GUNSLINGER|VOIDMAGE|res|any", "respec", "beacon", "telepass", "lure", "horn". */
    val use: String? = null,
    /** Gear set this piece belongs to. */
    val set: String? = null,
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
    Tier("iron", "Iron", 9, 0xFFC0CCD8, 12, 6, 30, 9, 50, 5, 90),
    Tier("prism", "Prism", 15, 0xFF7DF9FF, 26, 13, 70, 18, 110, 10, 300),
    Tier("feral", "Feral", 21, 0xFF5AFF8A, 45, 22, 130, 32, 200, 17, 900),
    Tier("hive", "Hive", 28, 0xFFC6FF3D, 75, 36, 220, 52, 340, 27, 2500),
)

fun weaponId(tier: String, cls: Cls) = "${tier}_${cls.name.lowercase()}"

val BONUS_NAMES = mapOf(
    "dmg" to "Damage", "hp" to "Max HP", "atkspd" to "Attack speed", "crit" to "Crit chance",
    "critd" to "Crit damage", "drop" to "Drop rate", "xp" to "Class XP", "afk" to "AFK rate",
    "move" to "Move speed", "mine" to "Mining power", "harv" to "Harvesting power",
    "aoe" to "Blast radius", "smith" to "Bonus forge chance",
    "skill" to "Skill damage", "cdr" to "Skill cooldown reduction", "credits" to "Credits from monsters",
    "shard" to "Shard drop chance", "cleave" to "Cleave chance", "regen" to "HP regen/s", "def" to "Defense",
    "chain" to "Chain shot chance", "echo" to "Echo blast chance", "rank" to "All skill ranks",
    "t#all" to "All skill power", "t#strike" to "Strike skill power", "t#multi" to "Combo skill power",
    "t#area" to "Area skill power", "t#line" to "Line skill power", "t#barrage" to "Barrage skill power",
    "t#buff" to "Buff skill strength", "t#mining" to "Mining skill power", "t#harvest" to "Harvest skill power",
    "t#gather" to "Gathering buff strength", "t#smith" to "Forge skill strength",
)

/** Bonus keys shown as flat numbers instead of percentages. */
val FLAT_BONUS = setOf("def", "rank")

/** "Damage +12%", "Defense +6", "All skill ranks +1". */
fun bonusText(k: String, v: Double): String {
    val name = BONUS_NAMES[k] ?: k
    return when {
        k in FLAT_BONUS -> "$name +${if (v == v.toInt().toDouble()) v.toInt().toString() else String.format("%.1f", v)}"
        k == "regen" -> "$name +${String.format("%.2f", v * 100)}%"
        v * 100 >= 10 || v == 0.0 -> "$name +${(v * 100).toInt()}%"
        else -> "$name +${String.format("%.1f", v * 100)}%"
    }
}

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
    mat("dune_shell", "Dune Carapace", 5, 0xFFD8A060, "Sandy plating from Dune Skitters.")
    mat("sand_wing", "Sand Wing", 6, 0xFFE8C080, "Leathery wing of a Sand Bat.")
    mat("cap_goo", "Glowcap Goo", 14, 0xFF3AD8A0, "Softly glowing. From Glowcap Slugs.")
    mat("gem_scale", "Gem Scale", 18, 0xFF7DF9C0, "A crystal scale shed by Gem Lizards.")
    mat("thorn_wing", "Thorn Wing", 32, 0xFFFF7A5A, "Spiny wing of a Thorn Bat.")
    mat("vine_silk", "Vine Silk", 36, 0xFF8ACF4A, "Tough silk spun by Vine Crawlers.")
    mat("acid_gland", "Acid Gland", 65, 0xFFE0FF5A, "Sizzling. From Hive Spitters.")
    mat("royal_plate", "Royal Plate", 80, 0xFFFF9A3D, "Armour plate of a Royal Guard.")
    mat("copper_bar", "Copper Bar", 12, 0xFFE08A4A, "Smelted at the Refinery from Copper Ore.")
    mat("iron_bar", "Iron Bar", 35, 0xFFC0CCD8, "Smelted at the Refinery from Iron Ore.")
    mat("prism_bar", "Prism Bar", 80, 0xFF7DF9FF, "Smelted at the Refinery from Prism Shards.")
    mat("void_bar", "Void Bar", 180, 0xFFB57BFF, "Smelted at the Refinery from Void Ore.")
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
                slot = Slot.WEAPON, cls = c, lvl = 36, atk = 125, bonus = mapOf("dmg" to 0.10),
                desc = "Dropped by the Hive Queen.",
            ),
        )
    }
    // trinkets
    l.add(ItemDef("moss_charm", "Moss Charm", ItemType.GEAR, 60, 0xFF8DFF7A, slot = Slot.TRINKET, lvl = 1, bonus = mapOf("xp" to 0.08)))
    l.add(ItemDef("dune_compass", "Dune Compass", ItemType.GEAR, 120, 0xFFD8A060, slot = Slot.TRINKET, lvl = 6, bonus = mapOf("move" to 0.10, "afk" to 0.05)))
    l.add(ItemDef("glowcap_lantern", "Glowcap Lantern", ItemType.GEAR, 500, 0xFF3AD8A0, slot = Slot.TRINKET, lvl = 13, bonus = mapOf("xp" to 0.12, "drop" to 0.05)))
    l.add(ItemDef("thorn_charm", "Thorn Charm", ItemType.GEAR, 1600, 0xFFFF7A5A, slot = Slot.TRINKET, lvl = 21, bonus = mapOf("crit" to 0.06, "critd" to 0.20)))
    l.add(ItemDef("royal_seal", "Royal Seal", ItemType.GEAR, 5000, 0xFFFF9A3D, slot = Slot.TRINKET, lvl = 32, bonus = mapOf("dmg" to 0.25, "hp" to 0.15)))
    l.add(ItemDef("crystal_lens", "Crystal Lens", ItemType.GEAR, 250, 0xFF7DF9FF, slot = Slot.TRINKET, lvl = 10, bonus = mapOf("crit" to 0.05, "xp" to 0.05)))
    l.add(ItemDef("spore_talisman", "Spore Talisman", ItemType.GEAR, 700, 0xFFD0FF5A, slot = Slot.TRINKET, lvl = 15, bonus = mapOf("drop" to 0.20)))
    l.add(ItemDef("starbloom_pendant", "Starbloom Pendant", ItemType.GEAR, 1200, 0xFFFFE27A, slot = Slot.TRINKET, lvl = 18, bonus = mapOf("afk" to 0.15, "xp" to 0.05)))
    l.add(ItemDef("hive_heart", "Hive Heart", ItemType.GEAR, 3000, 0xFFC6FF3D, slot = Slot.TRINKET, lvl = 28, bonus = mapOf("dmg" to 0.20, "hp" to 0.10)))
    l.add(ItemDef("queen_crown", "Queen's Crown", ItemType.GEAR, 12000, 0xFFFF5BE1, slot = Slot.TRINKET, lvl = 36, bonus = mapOf("dmg" to 0.25, "afk" to 0.10, "drop" to 0.20), desc = "Dropped by the Hive Queen."))
    addExpansionItems(l)
    return LinkedHashMap<String, ItemDef>().also { m -> l.forEach { m[it.id] = it } }
}

var ITEMS: Map<String, ItemDef> = buildItems()

/** Gear instances look like "iron_vanguard#12"; everything before '#' is the base item. */
fun baseId(id: String): String = id.substringBefore('#')
fun item(id: String): ItemDef? = ITEMS[baseId(id)]

// =====================================================================
//  Monsters, nodes, maps
// =====================================================================

enum class Shape { BUG, SLUG, BAT, LIZARD, QUEEN }

/** Monster behaviour: walkers bump into you, ranged ones spit, chargers dash, divers swoop. */
enum class Ai { WALK, RANGED, CHARGER, DIVER }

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
    val ai: Ai = Ai.WALK,
)

var MONSTERS: Map<String, MonsterDef> = listOf(
    // stage 1 · Crater Fields
    MonsterDef("rock_mite", "Rock Mite", 1, 12.0, 3.0, 6.0, 2, 28f, Shape.BUG, 0xFF9C8B7A,
        listOf(Drop("mite_shell", 0.35), Drop("copper_ore", 0.06), Drop("copper_helmet", 0.004))),
    MonsterDef("glow_slug", "Glow Slug", 3, 24.0, 5.0, 8.0, 4, 18f, Shape.SLUG, 0xFF7CFFB2,
        listOf(Drop("slug_gel", 0.35), Drop("moss_puff", 0.05), Drop("med_gel", 0.03))),
    // stage 2 · Rustwind Dunes
    MonsterDef("dune_skitter", "Dune Skitter", 5, 40.0, 8.0, 10.0, 6, 38f, Shape.BUG, 0xFFD8A060,
        listOf(Drop("dune_shell", 0.32), Drop("copper_ore", 0.08), Drop("copper_armor", 0.003)), ai = Ai.CHARGER),
    MonsterDef("sand_bat", "Sand Bat", 7, 60.0, 10.0, 12.0, 8, 40f, Shape.BAT, 0xFFE8C080,
        listOf(Drop("sand_wing", 0.30), Drop("med_gel", 0.03)), flying = true, ai = Ai.DIVER),
    // stage 3 · Crystal Caves
    MonsterDef("crystal_crawler", "Crystal Crawler", 9, 85.0, 13.0, 14.0, 10, 32f, Shape.BUG, 0xFF7DF9FF,
        listOf(Drop("crystal_leg", 0.30), Drop("iron_ore", 0.07), Drop("iron_helmet", 0.003))),
    MonsterDef("shard_bat", "Shard Bat", 11, 115.0, 16.0, 16.0, 12, 42f, Shape.BAT, 0xFFB0A0FF,
        listOf(Drop("bat_wing", 0.30), Drop("prism_shard", 0.04), Drop("med_gel", 0.03)), flying = true, ai = Ai.DIVER),
    // stage 4 · Glowcap Grotto
    MonsterDef("cap_slug", "Glowcap Slug", 13, 160.0, 20.0, 19.0, 15, 18f, Shape.SLUG, 0xFF3AD8A0,
        listOf(Drop("cap_goo", 0.30), Drop("moss_puff", 0.08), Drop("med_gel", 0.04)), size = 1.15f, ai = Ai.RANGED),
    MonsterDef("gem_lizard", "Gem Lizard", 15, 220.0, 24.0, 22.0, 18, 46f, Shape.LIZARD, 0xFF7DF9C0,
        listOf(Drop("gem_scale", 0.28), Drop("prism_shard", 0.06), Drop("iron_armor", 0.003)), ai = Ai.CHARGER),
    // stage 5 · Spore Jungle
    MonsterDef("spore_shambler", "Spore Shambler", 17, 300.0, 29.0, 26.0, 22, 16f, Shape.SLUG, 0xFFD0FF5A,
        listOf(Drop("spore_sack", 0.30), Drop("spore_stalk", 0.06), Drop("med_gel", 0.04)), size = 1.3f, ai = Ai.RANGED),
    MonsterDef("fang_lizard", "Fang Lizard", 19, 400.0, 35.0, 30.0, 26, 46f, Shape.LIZARD, 0xFF5AFF8A,
        listOf(Drop("lizard_fang", 0.28), Drop("starbloom", 0.03), Drop("prism_armor", 0.002)), ai = Ai.CHARGER),
    // stage 6 · Thorn Canopy
    MonsterDef("thorn_bat", "Thorn Bat", 21, 520.0, 42.0, 35.0, 30, 46f, Shape.BAT, 0xFFFF7A5A,
        listOf(Drop("thorn_wing", 0.28), Drop("starbloom", 0.03), Drop("nano_gel", 0.015)), flying = true, ai = Ai.DIVER),
    MonsterDef("vine_crawler", "Vine Crawler", 23, 680.0, 50.0, 40.0, 35, 30f, Shape.BUG, 0xFF8ACF4A,
        listOf(Drop("vine_silk", 0.28), Drop("spore_stalk", 0.05), Drop("prism_helmet", 0.002)), size = 1.2f),
    // stage 7 · Hive Outskirts
    MonsterDef("hive_drone", "Hive Drone", 25, 880.0, 60.0, 46.0, 42, 46f, Shape.BAT, 0xFFC6FF3D,
        listOf(Drop("hive_chitin", 0.30), Drop("void_ore", 0.04), Drop("nano_gel", 0.02)), flying = true, ai = Ai.DIVER),
    MonsterDef("hive_warrior", "Hive Warrior", 28, 1150.0, 72.0, 52.0, 50, 30f, Shape.BUG, 0xFFFFD23D,
        listOf(Drop("mandible", 0.25), Drop("hive_chitin", 0.15), Drop("feral_helmet", 0.002)), size = 1.35f),
    // stage 8 · Hive Tunnels
    MonsterDef("hive_spitter", "Hive Spitter", 31, 1500.0, 86.0, 60.0, 60, 20f, Shape.SLUG, 0xFFE0FF5A,
        listOf(Drop("acid_gland", 0.26), Drop("void_ore", 0.05), Drop("nano_gel", 0.025)), size = 1.3f, ai = Ai.RANGED),
    MonsterDef("royal_guard", "Royal Guard", 33, 1950.0, 100.0, 68.0, 72, 34f, Shape.BUG, 0xFFFF9A3D,
        listOf(Drop("royal_plate", 0.24), Drop("mandible", 0.10), Drop("feral_armor", 0.002)), size = 1.45f, ai = Ai.CHARGER),
    // boss
    MonsterDef("hive_queen", "Hive Queen", 36, 45000.0, 160.0, 4000.0, 3000, 22f, Shape.QUEEN, 0xFFFF5BE1,
        listOf(Drop("queen_jelly", 1.0)), size = 2.6f, boss = true),
).mapIndexed { i, m -> if (m.boss) m else withSetDrops(m, i / 2 + 1) }.associateBy { it.id }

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

var NODES: Map<String, NodeDef> = listOf(
    NodeDef("copper_vein", "Copper Vein", Skill.MINING, 1, 6.0, "copper_ore", 5.0, 0xFFE08A4A),
    NodeDef("iron_vein", "Iron Vein", Skill.MINING, 5, 20.0, "iron_ore", 14.0, 0xFFC0CCD8),
    NodeDef("prism_node", "Prism Cluster", Skill.MINING, 12, 55.0, "prism_shard", 32.0, 0xFF7DF9FF),
    NodeDef("void_vein", "Void Vein", Skill.MINING, 20, 120.0, "void_ore", 70.0, 0xFFB57BFF),
    NodeDef("moss_patch", "Moss Patch", Skill.HARVEST, 1, 6.0, "moss_puff", 5.0, 0xFF8DFF7A),
    NodeDef("spore_node", "Spore Stalk", Skill.HARVEST, 5, 20.0, "spore_stalk", 14.0, 0xFFFFB35A),
    NodeDef("starbloom_node", "Starbloom", Skill.HARVEST, 14, 70.0, "starbloom", 40.0, 0xFFFFE27A),
).associateBy { it.id }

enum class StationKind(val label: String) {
    TRADER("TRADER"), FORGE("FORGE"), STARMAP("STAR MAP"), BUNKS("CREW BUNKS"), QUESTS("QUARTERMASTER"), CHEST("STORAGE")
}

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
    /** Map index reached through the left / right portal, or -1. */
    val left: Int = -1,
    val right: Int = -1,
    /** Unlock rule: kills on [killsOn], or a skill level. */
    val killsOn: Int = -1,
    val unlockKills: Int = 0,
    val reqSkill: Skill? = null,
    val reqSkillLvl: Int = 0,
    val maxMobs: Int = 7,
    val town: Boolean = false,
    val boss: Boolean = false,
    val cave: Boolean = false,
    val stations: List<StationDef> = emptyList(),
    val blurb: String = "",
    /** Position on the world map, 0..1. */
    val mapX: Float = 0.5f,
    val mapY: Float = 0.5f,
) {
    val all: List<Plat> = listOf(Plat(0f, width, 0f)) + plats
    val topY: Float = all.maxOf { it.y }
}

const val TOWN = 0
const val BOSS_MAP = 9
const val SHALLOW_MINES = 10
const val DEEP_MINES = 11

/** Kepler-9: town, 8 combat stages, the boss, and the mining off-shoot. */
var MAPS: List<MapDef> = listOf(
    // 0
    MapDef(
        "Landing Zone", 1450f, emptyList(), emptyList(),
        0xFF0B1030, 0xFF2A1F55, 0xFF1C1940, 0xFF262150, 0xFF2B2A44, 0xFF6B6F95, 0xFFFFB35A,
        left = SHALLOW_MINES, right = 1,
        town = true, maxMobs = 0,
        stations = listOf(
            StationDef(StationKind.BUNKS, 200f),
            StationDef(StationKind.QUESTS, 410f),
            StationDef(StationKind.TRADER, 620f),
            StationDef(StationKind.FORGE, 830f),
            StationDef(StationKind.CHEST, 1030f),
            StationDef(StationKind.STARMAP, 1240f),
        ),
        blurb = "Your colony's landing pad on Kepler-9. Trade, forge and plan.",
        mapX = 0.34f, mapY = 0.52f,
    ),
    // 1
    MapDef(
        "Crater Fields", 1700f, listOf("rock_mite", "glow_slug"),
        listOf(NodeSpot("moss_patch", 1520f, 0), NodeSpot("moss_patch", 780f, 3)),
        0xFF120A26, 0xFF5A2A4A, 0xFF3A2238, 0xFF4E2C40, 0xFF5A3A36, 0xFFB08060, 0xFF7DF9FF,
        plats = listOf(Plat(260f, 640f, 72f), Plat(900f, 1360f, 72f), Plat(520f, 1020f, 144f)),
        ropes = listOf(Rope(320f, 0, 1), Rope(1300f, 0, 2), Rope(600f, 1, 3), Rope(960f, 2, 3)),
        left = TOWN, right = 2,
        blurb = "Stage 1 · Dusty craters full of Rock Mites and Glow Slugs.",
        mapX = 0.45f, mapY = 0.40f,
    ),
    // 2
    MapDef(
        "Rustwind Dunes", 1900f, listOf("dune_skitter", "sand_bat"),
        emptyList(),
        0xFF1A0E08, 0xFF6A3A1A, 0xFF4A2A14, 0xFF5E3618, 0xFF6A4424, 0xFFD8A060, 0xFFFFB35A,
        plats = listOf(Plat(200f, 600f, 70f), Plat(800f, 1300f, 110f), Plat(1450f, 1800f, 70f), Plat(450f, 950f, 175f)),
        ropes = listOf(Rope(260f, 0, 1), Rope(860f, 0, 2), Rope(1750f, 0, 3), Rope(500f, 1, 4), Rope(900f, 2, 4)),
        left = 1, right = 3, killsOn = 1, unlockKills = 60,
        blurb = "Stage 2 · Rust-red dunes swept by howling wind.",
        mapX = 0.52f, mapY = 0.22f,
    ),
    // 3
    MapDef(
        "Crystal Caves", 1800f, listOf("crystal_crawler", "shard_bat"),
        emptyList(),
        0xFF040A1A, 0xFF10304A, 0xFF0E2238, 0xFF143048, 0xFF1C2A40, 0xFF4AB8D8, 0xFFB57BFF,
        plats = listOf(
            Plat(150f, 560f, 75f), Plat(700f, 1100f, 75f), Plat(1250f, 1650f, 75f),
            Plat(380f, 880f, 150f), Plat(1000f, 1450f, 150f),
        ),
        ropes = listOf(
            Rope(210f, 0, 1), Rope(760f, 0, 2), Rope(1590f, 0, 3),
            Rope(500f, 1, 4), Rope(820f, 2, 4), Rope(1050f, 2, 5), Rope(1300f, 3, 5),
        ),
        left = 2, right = 4, killsOn = 2, unlockKills = 100, cave = true,
        blurb = "Stage 3 · Glittering tunnels. Bats swoop from the ceiling.",
        mapX = 0.61f, mapY = 0.40f,
    ),
    // 4
    MapDef(
        "Glowcap Grotto", 1800f, listOf("cap_slug", "gem_lizard"),
        listOf(NodeSpot("moss_patch", 1300f, 2)),
        0xFF02100E, 0xFF0A3A34, 0xFF08281F, 0xFF0C3A2C, 0xFF16302A, 0xFF3AD8A0, 0xFF7DF9FF,
        plats = listOf(Plat(150f, 700f, 80f), Plat(900f, 1500f, 80f), Plat(400f, 1100f, 160f), Plat(1200f, 1700f, 160f)),
        ropes = listOf(Rope(220f, 0, 1), Rope(1440f, 0, 2), Rope(660f, 1, 3), Rope(1260f, 2, 4)),
        left = 3, right = 5, killsOn = 3, unlockKills = 140, cave = true,
        blurb = "Stage 4 · A damp grotto lit by giant glowing mushrooms.",
        mapX = 0.58f, mapY = 0.66f,
    ),
    // 5
    MapDef(
        "Spore Jungle", 1800f, listOf("spore_shambler", "fang_lizard"),
        listOf(NodeSpot("spore_node", 850f, 0), NodeSpot("starbloom_node", 900f, 3)),
        0xFF06140C, 0xFF1E4A22, 0xFF123018, 0xFF1A4020, 0xFF22381E, 0xFF6FBF4A, 0xFFFFE27A,
        plats = listOf(Plat(200f, 700f, 78f), Plat(1000f, 1600f, 78f), Plat(450f, 1250f, 156f)),
        ropes = listOf(Rope(260f, 0, 1), Rope(1540f, 0, 2), Rope(640f, 1, 3), Rope(1060f, 2, 3)),
        left = 4, right = 6, killsOn = 4, unlockKills = 180,
        blurb = "Stage 5 · Humid alien jungle. Mind the fangs.",
        mapX = 0.68f, mapY = 0.84f,
    ),
    // 6
    MapDef(
        "Thorn Canopy", 1700f, listOf("thorn_bat", "vine_crawler"),
        listOf(NodeSpot("starbloom_node", 700f, 4)),
        0xFF051208, 0xFF1A3A12, 0xFF0E2A10, 0xFF163A14, 0xFF2A3A14, 0xFF8ACF4A, 0xFFFF7A5A,
        plats = listOf(Plat(100f, 500f, 70f), Plat(650f, 1050f, 140f), Plat(1200f, 1600f, 70f), Plat(350f, 900f, 210f)),
        ropes = listOf(Rope(160f, 0, 1), Rope(700f, 0, 2), Rope(1540f, 0, 3), Rope(450f, 1, 4), Rope(850f, 2, 4)),
        left = 5, right = 7, killsOn = 5, unlockKills = 220,
        blurb = "Stage 6 · High in the jungle canopy, among the thorns.",
        mapX = 0.78f, mapY = 0.64f,
    ),
    // 7
    MapDef(
        "Hive Outskirts", 1800f, listOf("hive_drone", "hive_warrior"),
        emptyList(),
        0xFF140A04, 0xFF5A3A0A, 0xFF3A2408, 0xFF4E3010, 0xFF3A2A12, 0xFFC6A23D, 0xFFFF5BE1,
        plats = listOf(Plat(150f, 600f, 75f), Plat(500f, 1300f, 150f), Plat(1200f, 1650f, 75f)),
        ropes = listOf(Rope(210f, 0, 1), Rope(1590f, 0, 3), Rope(560f, 1, 2), Rope(1250f, 3, 2)),
        left = 6, right = 8, killsOn = 6, unlockKills = 260,
        blurb = "Stage 7 · The edge of the Hive. The buzzing never stops.",
        mapX = 0.83f, mapY = 0.42f,
    ),
    // 8
    MapDef(
        "Hive Tunnels", 1950f, listOf("hive_spitter", "royal_guard"),
        emptyList(),
        0xFF0E0804, 0xFF3A2208, 0xFF2A1806, 0xFF3A220A, 0xFF3A2410, 0xFFC6A23D, 0xFFFF5BE1,
        plats = listOf(
            Plat(150f, 650f, 75f), Plat(800f, 1300f, 75f), Plat(1450f, 1850f, 75f),
            Plat(400f, 1000f, 150f), Plat(1100f, 1600f, 150f),
        ),
        ropes = listOf(
            Rope(210f, 0, 1), Rope(860f, 0, 2), Rope(1790f, 0, 3),
            Rope(600f, 1, 4), Rope(950f, 2, 4), Rope(1250f, 2, 5), Rope(1500f, 3, 5),
        ),
        left = 7, right = BOSS_MAP, killsOn = 7, unlockKills = 300, cave = true,
        blurb = "Stage 8 · Waxy tunnels guarded by the Queen's elite.",
        mapX = 0.90f, mapY = 0.22f,
    ),
    // 9
    MapDef(
        "Queen's Chamber", 1200f, emptyList(), emptyList(),
        0xFF1A0414, 0xFF4A0A3A, 0xFF300828, 0xFF420C36, 0xFF2E0E26, 0xFFFF5BE1, 0xFFFF5BE1,
        plats = listOf(Plat(70f, 320f, 85f), Plat(880f, 1130f, 85f)),
        ropes = listOf(Rope(130f, 0, 1), Rope(1070f, 0, 2)),
        left = 8, killsOn = 8, unlockKills = 300, maxMobs = 0, boss = true, cave = true,
        blurb = "Boss · Costs a Hive Sigil to enter. Climb the ledges to dodge her slam.",
        mapX = 0.95f, mapY = 0.46f,
    ),
    // 10
    MapDef(
        "Shallow Mines", 1500f, emptyList(),
        listOf(
            NodeSpot("copper_vein", 330f, 0), NodeSpot("copper_vein", 760f, 2),
            NodeSpot("iron_vein", 1150f, 1), NodeSpot("iron_vein", 560f, 3),
        ),
        0xFF0A0806, 0xFF2A1E14, 0xFF1E160E, 0xFF2A1E12, 0xFF3A2A1E, 0xFF8A6A4A, 0xFFE08A4A,
        plats = listOf(Plat(950f, 1380f, 72f), Plat(450f, 900f, 72f), Plat(380f, 760f, 144f)),
        ropes = listOf(Rope(1010f, 0, 1), Rope(500f, 0, 2), Rope(700f, 2, 3)),
        left = DEEP_MINES, right = TOWN, maxMobs = 0, cave = true,
        blurb = "Mining off-shoot under the Landing Zone. Copper and iron veins.",
        mapX = 0.22f, mapY = 0.70f,
    ),
    // 11
    MapDef(
        "Deep Mines", 1600f, emptyList(),
        listOf(
            NodeSpot("prism_node", 420f, 1), NodeSpot("prism_node", 1200f, 0),
            NodeSpot("void_vein", 820f, 3), NodeSpot("void_vein", 1380f, 2),
        ),
        0xFF06040A, 0xFF1A1030, 0xFF120C22, 0xFF1C1430, 0xFF2A2036, 0xFF6A5A8A, 0xFFB57BFF,
        plats = listOf(Plat(250f, 650f, 75f), Plat(1150f, 1500f, 75f), Plat(600f, 1220f, 150f)),
        ropes = listOf(Rope(320f, 0, 1), Rope(1440f, 0, 2), Rope(620f, 1, 3), Rope(1180f, 2, 3)),
        right = SHALLOW_MINES, reqSkill = Skill.MINING, reqSkillLvl = 10, maxMobs = 0, cave = true,
        blurb = "Cold, glittering depths. Prism and Void veins. Needs Mining Lv 10.",
        mapX = 0.10f, mapY = 0.84f,
    ),
)

const val TELEPORTS_PER_DAY = 10
const val TELEPORT_CAP = 200
const val DAY_MS = 24L * 3600L * 1000L

/** Account level (total of all character levels) needed for each character slot. */
val SLOT_UNLOCK = listOf(0, 15, 40, 80, 130)

// =====================================================================
//  Forge recipes & shop
// =====================================================================

data class Recipe(val out: String, val qty: Int, val cost: List<Pair<String, Int>>, val credits: Int)

private fun buildRecipes(): List<Recipe> {
    val r = mutableListOf<Recipe>()
    val mats = mapOf(
        "iron" to Triple("iron_bar", "crystal_leg", "dune_shell"),
        "prism" to Triple("prism_bar", "gem_scale", "bat_wing"),
        "feral" to Triple("lizard_fang", "vine_silk", "spore_sack"),
        "hive" to Triple("hive_chitin", "mandible", "void_bar"),
    )
    // consumables & trinkets first (most useful early)
    r.add(Recipe("med_gel", 3, listOf("slug_gel" to 4, "moss_puff" to 2), 10))
    r.add(Recipe("moss_charm", 1, listOf("moss_puff" to 15, "slug_gel" to 10), 40))
    r.add(Recipe("dune_compass", 1, listOf("dune_shell" to 15, "sand_wing" to 10, "copper_bar" to 3), 120))
    r.add(Recipe("glowcap_lantern", 1, listOf("cap_goo" to 15, "gem_scale" to 8, "moss_puff" to 10), 500))
    r.add(Recipe("thorn_charm", 1, listOf("thorn_wing" to 18, "vine_silk" to 10), 1600))
    r.add(Recipe("royal_seal", 1, listOf("royal_plate" to 20, "acid_gland" to 12, "starbloom" to 10), 5000))
    r.add(Recipe("crystal_lens", 1, listOf("crystal_leg" to 15, "prism_shard" to 5), 300))
    r.add(Recipe("spore_talisman", 1, listOf("spore_sack" to 20, "spore_stalk" to 10), 800))
    r.add(Recipe("starbloom_pendant", 1, listOf("starbloom" to 12, "slug_gel" to 30), 1200))
    r.add(Recipe("nano_gel", 3, listOf("spore_sack" to 3, "starbloom" to 1), 60))
    r.add(Recipe("hive_heart", 1, listOf("hive_chitin" to 30, "mandible" to 15, "thorn_wing" to 10), 3000))
    r.add(Recipe("hive_sigil", 1, listOf("royal_plate" to 12, "acid_gland" to 10, "hive_chitin" to 20), 2500))
    for (t in TIERS.drop(1)) {
        val (p, s, x) = mats.getValue(t.key)
        val c = t.value * 2
        // bars are worth 3 ore, so recipes need a third as many
        fun q(id: String, n: Int) = id to if (id.endsWith("_bar")) maxOf(1, n / 3) else n
        for (cls in Cls.values()) r.add(Recipe(weaponId(t.key, cls), 1, listOf(q(p, 12), q(s, 8), q(x, 6)), c))
        r.add(Recipe("${t.key}_helmet", 1, listOf(q(p, 8), q(s, 6), q(x, 4)), c))
        r.add(Recipe("${t.key}_armor", 1, listOf(q(p, 14), q(s, 10), q(x, 6)), c))
        val toolBar = if (t.key == "iron" || t.key == "prism") "copper_bar" to 4 else "iron_bar" to 4
        r.add(Recipe("${t.key}_pick", 1, listOf(q(p, 10), q(x, 8), toolBar), c / 2))
        r.add(Recipe("${t.key}_sickle", 1, listOf(q(p, 10), q(s, 5), toolBar), c / 2))
    }
    r.addAll(expansionRecipes())
    return r
}

var RECIPES: List<Recipe> = buildRecipes()

/** Trader stock: item, price, and the item that must be discovered first (null = always). */
data class ShopEntry(val item: String, val price: Int, val needs: String? = null)

var SHOP: List<ShopEntry> = buildList {
    add(ShopEntry("med_gel", 25))
    for (c in Cls.values()) add(ShopEntry(weaponId("copper", c), 60))
    add(ShopEntry("copper_pick", 50))
    add(ShopEntry("copper_sickle", 50))
    add(ShopEntry("copper_helmet", 80, "copper_ore"))
    add(ShopEntry("copper_armor", 120, "copper_ore"))
    add(ShopEntry("nano_gel", 90, "nano_gel"))
    add(ShopEntry("copper_bar", 40, "copper_bar"))
    add(ShopEntry("return_beacon", 120))
    add(ShopEntry("study_lens", 400))
    add(ShopEntry("moss_stew", 60, "moss_stew"))
    add(ShopEntry("xp_tonic", 450, "xp_tonic"))
    add(ShopEntry("might_tonic", 450, "might_tonic"))
    add(ShopEntry("gather_tonic", 450, "gather_tonic"))
    add(ShopEntry("tele_pass", 2000))
    add(ShopEntry("respec_token", 3000, "respec_token"))
}

const val MAX_HEROES = 5
const val AFK_CAP_SECONDS = 24 * 3600.0

// =====================================================================
//  Worlds
// =====================================================================

/**
 * Worlds of the game. Only released ones can be visited; the rest show on the world map as locked
 * "coming soon" entries. Each world's content will live in its own assets/content/worldN.json.
 */
data class WorldDef(val num: Int, val name: String, val released: Boolean, val contentFile: String)

val WORLDS = listOf(
    WorldDef(1, "Kepler-9", true, "content/world1.json"),
    WorldDef(2, "???", false, "content/world2.json"),
)
