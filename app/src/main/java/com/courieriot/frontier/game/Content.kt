package com.courieriot.frontier.game

import kotlin.math.pow

// =====================================================================
//  Subclasses (class advancement at Lv 30)
// =====================================================================

const val ADVANCE_LVL = 30

enum class Sub(val title: String, val cls: Cls, val color: Long, val blurb: String, val passive: Map<String, Double>) {
    JUGGERNAUT("Juggernaut", Cls.VANGUARD, 0xFFFF7A3D, "An unbreakable wall. Huge HP and defense.", mapOf("hp" to 0.20, "def" to 10.0)),
    DUELIST("Duelist", Cls.VANGUARD, 0xFFFFC23D, "Lightning-fast blade work and deadly crits.", mapOf("atkspd" to 0.10, "crit" to 0.05)),
    SHARPSHOOTER("Sharpshooter", Cls.GUNSLINGER, 0xFF3DA0FF, "One shot, one kill. Massive crit damage.", mapOf("critd" to 0.30, "crit" to 0.05)),
    BOUNTY_HUNTER("Bounty Hunter", Cls.GUNSLINGER, 0xFF3DFFD0, "Hunts for profit. More drops and credits.", mapOf("drop" to 0.20, "credits" to 0.25)),
    RIFTWEAVER("Riftweaver", Cls.VOIDMAGE, 0xFF8A5BFF, "Tears space apart. Bigger, stronger blasts.", mapOf("aoe" to 0.25, "dmg" to 0.10)),
    STARCALLER("Starcaller", Cls.VOIDMAGE, 0xFFFF8AE6, "Calls the stars for wisdom. More XP and AFK gains.", mapOf("xp" to 0.15, "afk" to 0.10)),
}

val SUB_TALENTS = listOf(
    TalentDef("j_hp", "Titan Frame", "hp", 0.05, 30, null, "Max HP", sub = Sub.JUGGERNAUT),
    TalentDef("j_def", "Iron Skin", "def", 2.0, 30, null, "Defense", pct = false, sub = Sub.JUGGERNAUT),
    TalentDef("j_regen", "Undying", "regen", 0.002, 20, null, "HP regen per second", sub = Sub.JUGGERNAUT),
    TalentDef("j_dmg", "Crushing Blows", "dmg", 0.04, 30, null, "Damage", sub = Sub.JUGGERNAUT),
    TalentDef("j_skill", "Earthshaker", "skill", 0.05, 20, null, "Skill damage", sub = Sub.JUGGERNAUT),
    TalentDef("j_mine", "Deep Delver", "mine", 0.05, 20, null, "Mining power", sub = Sub.JUGGERNAUT),

    TalentDef("d_dmg", "Precision", "dmg", 0.05, 30, null, "Damage", sub = Sub.DUELIST),
    TalentDef("d_spd", "Flurry", "atkspd", 0.03, 25, null, "Attack speed", sub = Sub.DUELIST),
    TalentDef("d_crit", "Vital Points", "crit", 0.01, 20, null, "Crit chance", sub = Sub.DUELIST),
    TalentDef("d_critd", "Executioner", "critd", 0.06, 25, null, "Crit damage", sub = Sub.DUELIST),
    TalentDef("d_skill", "Blade Dancer", "skill", 0.06, 20, null, "Skill damage", sub = Sub.DUELIST),
    TalentDef("d_cdr", "Tempo", "cdr", 0.015, 20, null, "Skill cooldown reduction", sub = Sub.DUELIST),

    TalentDef("s_dmg", "Deadeye", "dmg", 0.05, 30, null, "Damage", sub = Sub.SHARPSHOOTER),
    TalentDef("s_crit", "Hawk Eye", "crit", 0.012, 25, null, "Crit chance", sub = Sub.SHARPSHOOTER),
    TalentDef("s_critd", "Hollow Points", "critd", 0.08, 25, null, "Crit damage", sub = Sub.SHARPSHOOTER),
    TalentDef("s_skill", "Trick Shots", "skill", 0.06, 20, null, "Skill damage", sub = Sub.SHARPSHOOTER),
    TalentDef("s_cdr", "Fast Reload", "cdr", 0.015, 20, null, "Skill cooldown reduction", sub = Sub.SHARPSHOOTER),
    TalentDef("s_smith", "Gunsmith", "smith", 0.02, 20, null, "Bonus forge chance", sub = Sub.SHARPSHOOTER),

    TalentDef("b_drop", "Treasure Sense", "drop", 0.03, 30, null, "Drop rate", sub = Sub.BOUNTY_HUNTER),
    TalentDef("b_cred", "Payday", "credits", 0.04, 30, null, "Credits from monsters", sub = Sub.BOUNTY_HUNTER),
    TalentDef("b_dmg", "Big Game", "dmg", 0.04, 30, null, "Damage", sub = Sub.BOUNTY_HUNTER),
    TalentDef("b_shard", "Shard Seeker", "shard", 0.04, 25, null, "Shard drop chance", sub = Sub.BOUNTY_HUNTER),
    TalentDef("b_afk", "Contracts", "afk", 0.012, 20, null, "AFK gain rate", sub = Sub.BOUNTY_HUNTER),
    TalentDef("b_spd", "Quick Hands", "atkspd", 0.02, 20, null, "Attack speed", sub = Sub.BOUNTY_HUNTER),

    TalentDef("r_dmg", "Rend", "dmg", 0.05, 30, null, "Damage", sub = Sub.RIFTWEAVER),
    TalentDef("r_aoe", "Widen Rift", "aoe", 0.04, 25, null, "Blast radius", sub = Sub.RIFTWEAVER),
    TalentDef("r_skill", "Singularity", "skill", 0.07, 20, null, "Skill damage", sub = Sub.RIFTWEAVER),
    TalentDef("r_cdr", "Phase Step", "cdr", 0.015, 20, null, "Skill cooldown reduction", sub = Sub.RIFTWEAVER),
    TalentDef("r_spd", "Quick Casting", "atkspd", 0.025, 20, null, "Cast speed", sub = Sub.RIFTWEAVER),
    TalentDef("r_hp", "Void Shell", "hp", 0.04, 20, null, "Max HP", sub = Sub.RIFTWEAVER),

    TalentDef("c_xp", "Star Lore", "xp", 0.04, 25, null, "Class XP", sub = Sub.STARCALLER),
    TalentDef("c_afk", "Night Watch", "afk", 0.015, 25, null, "AFK gain rate", sub = Sub.STARCALLER),
    TalentDef("c_harv", "Moonbloom", "harv", 0.06, 20, null, "Harvesting power", sub = Sub.STARCALLER),
    TalentDef("c_dmg", "Starfire", "dmg", 0.04, 30, null, "Damage", sub = Sub.STARCALLER),
    TalentDef("c_skill", "Constellation", "skill", 0.06, 20, null, "Skill damage", sub = Sub.STARCALLER),
    TalentDef("c_shard", "Stardust", "shard", 0.04, 20, null, "Shard drop chance", sub = Sub.STARCALLER),
)

// =====================================================================
//  Attack skills (hotbar)
// =====================================================================

enum class SkillKind { STRIKE, MULTI, BUFF, AREA_SELF, AREA_TARGET, LINE, BARRAGE, METEOR }

data class ActiveSkill(
    val id: String,
    val name: String,
    val cls: Cls?,
    val sub: Sub?,
    val lvl: Int,
    val cd: Float,
    val kind: SkillKind,
    val mult: Double,
    val hits: Int = 1,
    val radius: Float = 0f,
    val buff: String? = null,
    val buffAmt: Double = 0.0,
    val buffDur: Float = 0f,
    val color: Long,
    val desc: String,
    val glyph: String,
)

val ACTIVE_SKILLS = listOf(
    // Vanguard
    ActiveSkill("power_slam", "Power Slam", Cls.VANGUARD, null, 1, 6f, SkillKind.STRIKE, 3.0, color = 0xFFFF9A3D, desc = "A heavy overhead blow: 300% damage.", glyph = "SL"),
    ActiveSkill("whirlwind", "Whirlwind", Cls.VANGUARD, null, 5, 9f, SkillKind.AREA_SELF, 1.8, radius = 70f, color = 0xFFFFC23D, desc = "Spin and hit every foe around you: 180%.", glyph = "WH"),
    ActiveSkill("war_cry", "War Cry", Cls.VANGUARD, null, 12, 20f, SkillKind.BUFF, 0.0, buff = "dmg", buffAmt = 0.30, buffDur = 8f, color = 0xFFFF5A3D, desc = "+30% damage for 8s.", glyph = "WC"),
    ActiveSkill("ground_breaker", "Ground Breaker", Cls.VANGUARD, null, 20, 14f, SkillKind.LINE, 2.5, radius = 200f, color = 0xFFD8A060, desc = "A shockwave along the ground: 250% to all in front.", glyph = "GB"),
    // Gunslinger
    ActiveSkill("double_tap", "Double Tap", Cls.GUNSLINGER, null, 1, 4f, SkillKind.MULTI, 1.4, hits = 2, color = 0xFF3DE0FF, desc = "Two quick shots: 140% each.", glyph = "DT"),
    ActiveSkill("piercing_round", "Piercing Round", Cls.GUNSLINGER, null, 5, 8f, SkillKind.LINE, 2.0, radius = 260f, color = 0xFF7DF9FF, desc = "A round that pierces every foe in a line: 200%.", glyph = "PR"),
    ActiveSkill("frenzy", "Quickdraw Frenzy", Cls.GUNSLINGER, null, 12, 18f, SkillKind.BUFF, 0.0, buff = "atkspd", buffAmt = 0.50, buffDur = 6f, color = 0xFFFFF0A0, desc = "+50% attack speed for 6s.", glyph = "QF"),
    ActiveSkill("barrage", "Barrage", Cls.GUNSLINGER, null, 20, 14f, SkillKind.BARRAGE, 1.2, hits = 6, radius = 260f, color = 0xFF3DA0FF, desc = "Six shots at random nearby foes: 120% each.", glyph = "BR"),
    // Void Mage
    ActiveSkill("void_lance", "Void Lance", Cls.VOIDMAGE, null, 1, 6f, SkillKind.STRIKE, 3.2, color = 0xFFB57BFF, desc = "A spear of void energy: 320% damage.", glyph = "VL"),
    ActiveSkill("gravity_well", "Gravity Well", Cls.VOIDMAGE, null, 5, 9f, SkillKind.AREA_TARGET, 1.6, radius = 90f, color = 0xFF8A5BFF, desc = "Crushes everything near the target: 160%.", glyph = "GW"),
    ActiveSkill("arcane_surge", "Arcane Surge", Cls.VOIDMAGE, null, 12, 20f, SkillKind.BUFF, 0.0, buff = "dmg", buffAmt = 0.40, buffDur = 8f, color = 0xFFFF8AE6, desc = "+40% damage for 8s.", glyph = "AS"),
    ActiveSkill("meteor", "Meteor", Cls.VOIDMAGE, null, 20, 16f, SkillKind.METEOR, 4.0, radius = 120f, color = 0xFFFF7A5A, desc = "Calls down a meteor: 400% in a huge area.", glyph = "ME"),
    // Subclasses
    ActiveSkill("fortress", "Fortress", null, Sub.JUGGERNAUT, ADVANCE_LVL, 22f, SkillKind.BUFF, 0.0, buff = "guard", buffAmt = 0.5, buffDur = 8f, color = 0xFFFF7A3D, desc = "Take 50% less damage for 8s.", glyph = "FO"),
    ActiveSkill("blade_storm", "Blade Storm", null, Sub.DUELIST, ADVANCE_LVL, 10f, SkillKind.MULTI, 1.3, hits = 5, color = 0xFFFFC23D, desc = "Five lightning slashes: 130% each.", glyph = "BS"),
    ActiveSkill("headshot", "Headshot", null, Sub.SHARPSHOOTER, ADVANCE_LVL, 12f, SkillKind.STRIKE, 6.0, color = 0xFF3DA0FF, desc = "A guaranteed critical shot: 600%.", glyph = "HS"),
    ActiveSkill("bounty_shot", "Bounty Shot", null, Sub.BOUNTY_HUNTER, ADVANCE_LVL, 10f, SkillKind.STRIKE, 3.0, color = 0xFF3DFFD0, desc = "300% damage. A kill drops triple credits.", glyph = "BO"),
    ActiveSkill("black_hole", "Black Hole", null, Sub.RIFTWEAVER, ADVANCE_LVL, 15f, SkillKind.AREA_TARGET, 2.6, radius = 150f, color = 0xFF8A5BFF, desc = "A collapsing rift: 260% to everything nearby.", glyph = "BH"),
    ActiveSkill("starfall", "Starfall", null, Sub.STARCALLER, ADVANCE_LVL, 15f, SkillKind.BARRAGE, 2.0, hits = 4, radius = 260f, color = 0xFFFF8AE6, desc = "Four falling stars on random foes: 200% each.", glyph = "SF"),
)

fun skillsFor(h: Hero): List<ActiveSkill> =
    ACTIVE_SKILLS.filter { (it.cls == h.cls && it.sub == null) || (it.sub != null && it.sub == h.sub) }

// =====================================================================
//  Monster shards (bestiary bonuses)
// =====================================================================

/** Shards needed for tiers I..IV. */
val SHARD_TIERS = listOf(1, 10, 50, 250)
const val SHARD_CHANCE = 0.012

data class ShardDef(val monster: String, val bonus: String, val per: Double, val desc: String)

var SHARDS: Map<String, ShardDef> = listOf(
    ShardDef("rock_mite", "hp", 0.02, "Max HP"),
    ShardDef("glow_slug", "xp", 0.02, "Class XP"),
    ShardDef("dune_skitter", "move", 0.02, "Move speed"),
    ShardDef("sand_bat", "drop", 0.02, "Drop rate"),
    ShardDef("crystal_crawler", "mine", 0.04, "Mining power"),
    ShardDef("shard_bat", "crit", 0.005, "Crit chance"),
    ShardDef("cap_slug", "harv", 0.04, "Harvesting power"),
    ShardDef("gem_lizard", "credits", 0.03, "Credits from monsters"),
    ShardDef("spore_shambler", "afk", 0.01, "AFK gain rate"),
    ShardDef("fang_lizard", "dmg", 0.02, "Damage"),
    ShardDef("thorn_bat", "critd", 0.04, "Crit damage"),
    ShardDef("vine_crawler", "regen", 0.0008, "HP regen per second"),
    ShardDef("hive_drone", "atkspd", 0.015, "Attack speed"),
    ShardDef("hive_warrior", "def", 3.0, "Defense"),
    ShardDef("hive_spitter", "skill", 0.03, "Skill damage"),
    ShardDef("royal_guard", "smith", 0.01, "Bonus forge chance"),
    ShardDef("hive_queen", "dmg", 0.05, "Damage"),
).associateBy { it.monster }

fun shardTier(count: Int): Int = SHARD_TIERS.count { count >= it }

// =====================================================================
//  Refinery
// =====================================================================

data class RefineDef(val bar: String, val ore: String, val oreQty: Int, val secs: Int, val smithXp: Double, val lvl: Int)

var REFINES: List<RefineDef> = listOf(
    RefineDef("copper_bar", "copper_ore", 3, 15, 3.0, 1),
    RefineDef("iron_bar", "iron_ore", 3, 30, 8.0, 5),
    RefineDef("prism_bar", "prism_shard", 3, 60, 18.0, 12),
    RefineDef("void_bar", "void_ore", 3, 120, 40.0, 20),
)

// =====================================================================
//  Colony upgrades
// =====================================================================

data class UpgradeDef(val id: String, val name: String, val desc: String, val max: Int, val base: Double, val growth: Double) {
    fun cost(lv: Int): Double = base * growth.pow(lv)
}

var UPGRADES: List<UpgradeDef> = listOf(
    UpgradeDef("spawn", "Spawn Beacon", "+1 monster on every combat stage", 4, 500.0, 3.0),
    UpgradeDef("respawn", "Respawn Accelerator", "Monsters respawn 12% faster", 5, 400.0, 2.5),
    UpgradeDef("bags", "Cargo Bag", "+4 inventory slots for every starfarer", 5, 300.0, 2.5),
    UpgradeDef("furnace", "Extra Furnace", "+1 refinery furnace", 2, 2000.0, 4.0),
    UpgradeDef("magnet", "Loot Magnet", "Ground loot auto-collects 1s sooner", 3, 800.0, 3.0),
    UpgradeDef("bunks", "Bunk Beds", "+2% AFK gain rate for every starfarer", 5, 1500.0, 2.6),
    UpgradeDef("mess", "Mess Hall", "+3% class XP for every starfarer", 5, 1200.0, 2.6),
    UpgradeDef("dummy", "Training Dummy", "+2% damage for every starfarer", 10, 1000.0, 2.2),
)

const val BASE_INV_SLOTS = 20
const val BASE_FURNACES = 2

// =====================================================================
//  Quests (Quartermaster Vex) & daily tasks
// =====================================================================

enum class QType { VISIT, KILL, HAVE, GATHER, SMELT, FORGE, LEVEL, SKILL_LVL, ADVANCE, BOSS }

data class Quest(
    val title: String,
    val text: String,
    val type: QType,
    val key: String,
    val n: Int,
    val credits: Int,
    val items: List<Pair<String, Int>> = emptyList(),
    val teleports: Int = 0,
)

var QUESTS: List<Quest> = listOf(
    Quest("Welcome to Kepler-9", "Head through the right portal and scout the Crater Fields.", QType.VISIT, "1", 1, 100),
    Quest("Pest Control", "Rock Mites are chewing the landing struts. Defeat 15.", QType.KILL, "rock_mite", 15, 150, listOf("med_gel" to 5)),
    Quest("Gooey Business", "Bring me 10 Slug Gel for the medics.", QType.HAVE, "slug_gel", 10, 200),
    Quest("Into the Mines", "Take the town's left portal down into the Shallow Mines.", QType.VISIT, "$SHALLOW_MINES", 1, 200),
    Quest("Ore Haul", "Mine 20 Copper Ore.", QType.GATHER, "copper_ore", 20, 300),
    Quest("Fire up the Furnace", "Smelt 5 Copper Bars at the Forge's Refinery.", QType.SMELT, "copper_bar", 5, 350),
    Quest("Getting Stronger", "Reach level 10.", QType.LEVEL, "", 10, 500, teleports = 5),
    Quest("Rustwind Calling", "Push on into the Rustwind Dunes.", QType.VISIT, "2", 1, 400),
    Quest("Forge Ahead", "Forge any Iron gear.", QType.FORGE, "iron_", 1, 700),
    Quest("Crystal Clear", "Defeat 50 Crystal Crawlers.", QType.KILL, "crystal_crawler", 50, 900, listOf("med_gel" to 10)),
    Quest("Deep Down", "Reach Mining level 10 to open the Deep Mines.", QType.SKILL_LVL, "MINING", 10, 1000),
    Quest("Grotto Glow", "Find the Glowcap Grotto.", QType.VISIT, "4", 1, 1000, listOf("nano_gel" to 3)),
    Quest("Veteran", "Reach level 20.", QType.LEVEL, "", 20, 2000, teleports = 10),
    Quest("Jungle Fever", "Defeat 100 Fang Lizards.", QType.KILL, "fang_lizard", 100, 3000),
    Quest("Advancement", "Reach level 30 and choose a subclass.", QType.ADVANCE, "", 1, 5000, teleports = 10),
    Quest("The Sigil", "Forge a Hive Sigil.", QType.FORGE, "hive_sigil", 1, 5000),
    Quest("Long Live the Queen", "Defeat the Hive Queen.", QType.BOSS, "hive_queen", 1, 10000, listOf("queen_jelly" to 2)),
)

data class DailyTask(val type: QType, val key: String, val n: Int, val credits: Int, var base: Long = 0, var claimed: Boolean = false)

// =====================================================================
//  Daily login & Solar Flare event
// =====================================================================

data class LoginReward(val credits: Int = 0, val items: List<Pair<String, Int>> = emptyList(), val teleports: Int = 0)

val LOGIN_REWARDS = listOf(
    LoginReward(credits = 200),
    LoginReward(items = listOf("med_gel" to 5)),
    LoginReward(teleports = 3),
    LoginReward(credits = 600),
    LoginReward(items = listOf("nano_gel" to 3)),
    LoginReward(teleports = 10),
    LoginReward(credits = 2000, items = listOf("nano_gel" to 5)),
)

/** Solar Flare: double class XP for the first 30 minutes of every 4th hour (local time). */
const val FLARE_EVERY_H = 4
const val FLARE_MINUTES = 30

// =====================================================================
//  Mini-bosses (one per combat stage, appear after enough kills)
// =====================================================================

data class MiniBossDef(val map: Int, val name: String, val monster: String)

const val MINI_EVERY = 150

var MINI_BOSSES: List<MiniBossDef> = listOf(
    MiniBossDef(1, "Mite Matriarch", "rock_mite"),
    MiniBossDef(2, "Dune Tyrant", "dune_skitter"),
    MiniBossDef(3, "Crystal Colossus", "crystal_crawler"),
    MiniBossDef(4, "Glowcap Elder", "cap_slug"),
    MiniBossDef(5, "Spore Behemoth", "spore_shambler"),
    MiniBossDef(6, "Thornwing Alpha", "thorn_bat"),
    MiniBossDef(7, "Drone Overseer", "hive_drone"),
    MiniBossDef(8, "Royal Champion", "royal_guard"),
)

/** Stat multipliers for special monsters. */
data class MobMods(val hp: Double, val atk: Double, val size: Float, val reward: Double, val dropMult: Double)

val ELITE = MobMods(4.0, 1.6, 1.25f, 5.0, 3.0)
val MINI = MobMods(25.0, 2.2, 2.0f, 30.0, 3.0)
const val ELITE_CHANCE = 0.03

// =====================================================================
//  Hive Queen difficulty tiers
// =====================================================================

data class BossTier(val name: String, val hp: Double, val atk: Double, val loot: Double)

val QUEEN_TIERS = listOf(
    BossTier("Normal", 1.0, 1.0, 1.0),
    BossTier("Hard", 3.0, 1.6, 2.0),
    BossTier("Nightmare", 9.0, 2.5, 4.0),
)

// =====================================================================
//  Gear rolls & enhancement
// =====================================================================

/** Rolled bonus lines and enhancement level of one gear instance. */
class GearRoll(val bonus: Map<String, Double>, var plus: Int = 0)

const val MAX_PLUS = 10
const val PLUS_STEP = 0.08

/** Base value per roll line, before scaling with item level. */
val ROLL_POOLS: Map<Slot, Map<String, Double>> = mapOf(
    Slot.WEAPON to mapOf("dmg" to 0.04, "crit" to 0.012, "critd" to 0.08, "atkspd" to 0.03),
    Slot.HELMET to mapOf("hp" to 0.05, "xp" to 0.04, "drop" to 0.04, "regen" to 0.001),
    Slot.ARMOR to mapOf("hp" to 0.06, "afk" to 0.02, "drop" to 0.04, "regen" to 0.001),
    Slot.TRINKET to mapOf("dmg" to 0.03, "xp" to 0.04, "afk" to 0.02, "drop" to 0.04, "crit" to 0.01),
    Slot.PICK to mapOf("mine" to 0.08, "afk" to 0.02, "xp" to 0.03),
    Slot.SICKLE to mapOf("harv" to 0.08, "afk" to 0.02, "xp" to 0.03),
)

/** Enhancement material for an item level band. */
fun enhanceMat(lvl: Int): String = when {
    lvl >= 36 -> "queen_jelly"
    lvl >= 28 -> "void_bar"
    lvl >= 15 -> "prism_bar"
    lvl >= 9 -> "iron_bar"
    else -> "copper_bar"
}

val NORMAL_MODS = MobMods(1.0, 1.0, 1f, 1.0, 1.0)
