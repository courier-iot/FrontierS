package com.courieriot.frontier.game

import kotlin.math.roundToInt

// =====================================================================
//  v1.6 item expansion: gear sets, relics, class weapons, supplies,
//  talent tomes, mini-boss trophies and gems.
// =====================================================================

/** Linear interpolation of the tier stat table at item level [lvl]. */
private fun tierStat(lvl: Int, f: (Tier) -> Int): Double {
    val ts = TIERS
    if (lvl <= ts.first().lvl) return f(ts.first()).toDouble()
    for (i in 0 until ts.size - 1) {
        val a = ts[i]
        val b = ts[i + 1]
        if (lvl <= b.lvl) {
            val t = (lvl - a.lvl).toDouble() / (b.lvl - a.lvl)
            return f(a) + (f(b) - f(a)) * t
        }
    }
    val a = ts[ts.size - 2]
    val b = ts.last()
    return f(b) + (f(b) - f(a)).toDouble() / (b.lvl - a.lvl) * (lvl - b.lvl)
}

/** One combat stage's gear set: pieces are a helmet, a suit and an emblem (trinket). */
data class SetDef(
    val key: String,
    val name: String,
    val stage: Int,
    val lvl: Int,
    val color: Long,
    val mats: List<String>,
    val bar: String,
    val trophy: String,
    val two: Map<String, Double>,
    val three: Map<String, Double>,
    val emblem: Map<String, Double>,
    val pieces: List<String> = listOf("set_${key}_helm", "set_${key}_armor", "set_${key}_emblem"),
)

val SETS: List<SetDef> = listOf(
    SetDef("crater", "Crater Scout", 1, 3, 0xFFB08060, listOf("mite_shell", "slug_gel"), "copper_bar", "trophy_matriarch",
        mapOf("hp" to 0.08, "xp" to 0.05), mapOf("t#strike" to 0.25, "drop" to 0.05), mapOf("xp" to 0.05)),
    SetDef("dune", "Dune Walker", 2, 6, 0xFFD8A060, listOf("dune_shell", "sand_wing"), "copper_bar", "trophy_tyrant",
        mapOf("move" to 0.10), mapOf("t#line" to 0.30, "atkspd" to 0.05), mapOf("move" to 0.06)),
    SetDef("crystal", "Crystal Warden", 3, 10, 0xFF7DF9FF, listOf("crystal_leg", "bat_wing"), "iron_bar", "trophy_colossus",
        mapOf("crit" to 0.03), mapOf("t#mining" to 0.40, "mine" to 0.15), mapOf("mine" to 0.08)),
    SetDef("glowcap", "Glowcap Mystic", 4, 14, 0xFF3AD8A0, listOf("cap_goo", "gem_scale"), "iron_bar", "trophy_elder",
        mapOf("xp" to 0.10), mapOf("t#area" to 0.30, "afk" to 0.05), mapOf("xp" to 0.06)),
    SetDef("spore", "Sporeborn", 5, 18, 0xFFD0FF5A, listOf("spore_sack", "lizard_fang"), "prism_bar", "trophy_behemoth",
        mapOf("harv" to 0.15), mapOf("t#harvest" to 0.40, "drop" to 0.10), mapOf("harv" to 0.08)),
    SetDef("thorn", "Thornguard", 6, 22, 0xFFFF7A5A, listOf("thorn_wing", "vine_silk"), "prism_bar", "trophy_alpha",
        mapOf("critd" to 0.20), mapOf("t#multi" to 0.30, "crit" to 0.03), mapOf("critd" to 0.10)),
    SetDef("hive", "Hiveforged", 7, 26, 0xFFC6FF3D, listOf("hive_chitin", "mandible"), "void_bar", "trophy_overseer",
        mapOf("def" to 10.0, "hp" to 0.10), mapOf("t#buff" to 0.25, "smith" to 0.05), mapOf("hp" to 0.08)),
    SetDef("royal", "Royal Bastion", 8, 31, 0xFFFF9A3D, listOf("acid_gland", "royal_plate"), "void_bar", "trophy_champion",
        mapOf("dmg" to 0.10), mapOf("t#all" to 0.20, "cdr" to 0.08), mapOf("dmg" to 0.08)),
    SetDef("queen", "Queen's Regalia", 9, 36, 0xFFFF5BE1, listOf("royal_plate", "acid_gland"), "void_bar", "queen_jelly",
        mapOf("dmg" to 0.10, "hp" to 0.10), mapOf("t#all" to 0.25, "rank" to 1.0), emptyMap(),
        pieces = listOf("queen_helm", "queen_mantle", "queen_crown")),
)
val SET_BY_KEY: Map<String, SetDef> by lazy { SETS.associateBy { it.key } }

/** Stage (map index) → set, for monster drops and mini-boss loot. */
fun setForStage(map: Int): SetDef? = SETS.firstOrNull { it.stage == map && it.key != "queen" }

/** Mini-boss trophy for a stage. */
fun trophyFor(map: Int): String? = setForStage(map)?.trophy

private data class Trophy(val id: String, val name: String, val color: Long, val boss: String)

private val TROPHIES = listOf(
    Trophy("trophy_matriarch", "Matriarch Carapace", 0xFF9C8B7A, "Mite Matriarch"),
    Trophy("trophy_tyrant", "Tyrant Horn", 0xFFD8A060, "Dune Tyrant"),
    Trophy("trophy_colossus", "Colossus Core", 0xFF7DF9FF, "Crystal Colossus"),
    Trophy("trophy_elder", "Elder Spore", 0xFF3AD8A0, "Glowcap Elder"),
    Trophy("trophy_behemoth", "Behemoth Heart", 0xFFD0FF5A, "Spore Behemoth"),
    Trophy("trophy_alpha", "Alpha Quill", 0xFFFF7A5A, "Thornwing Alpha"),
    Trophy("trophy_overseer", "Overseer Eye", 0xFFC6FF3D, "Drone Overseer"),
    Trophy("trophy_champion", "Champion Crest", 0xFFFF9A3D, "Royal Champion"),
)

/** Relic (second accessory slot) per stage: built from that stage's trophy and a gem. */
private data class RelicDef(val id: String, val name: String, val lvl: Int, val stage: Int, val gem: String, val bonus: Map<String, Double>)

private val RELICS = listOf(
    RelicDef("relic_brood", "Brood Relic", 3, 1, "amber", mapOf("hp" to 0.10, "regen" to 0.001)),
    RelicDef("relic_tyrant", "Tyrant Relic", 7, 2, "amber", mapOf("dmg" to 0.06, "move" to 0.05)),
    RelicDef("relic_colossus", "Colossus Relic", 11, 3, "amber", mapOf("def" to 6.0, "mine" to 0.15)),
    RelicDef("relic_elder", "Elder Relic", 15, 4, "opal", mapOf("xp" to 0.10, "harv" to 0.15)),
    RelicDef("relic_behemoth", "Behemoth Relic", 19, 5, "opal", mapOf("hp" to 0.15, "afk" to 0.05)),
    RelicDef("relic_alpha", "Alpha Relic", 23, 6, "opal", mapOf("crit" to 0.04, "critd" to 0.15)),
    RelicDef("relic_overseer", "Overseer Relic", 27, 7, "void_pearl", mapOf("cdr" to 0.06, "skill" to 0.10)),
    RelicDef("relic_champion", "Champion Relic", 33, 8, "void_pearl", mapOf("dmg" to 0.12, "drop" to 0.10)),
)

private data class ClassWeapon(val id: String, val name: String, val cls: Cls, val lvl: Int, val bonus: Map<String, Double>, val cost: List<Pair<String, Int>>)

private val CLASS_WEAPONS = listOf(
    ClassWeapon("rust_cleaver", "Rustwind Cleaver", Cls.VANGUARD, 6, mapOf("cleave" to 0.10), listOf("dune_shell" to 18, "copper_bar" to 4, "trophy_tyrant" to 1)),
    ClassWeapon("crystal_greatsword", "Crystal Greatsword", Cls.VANGUARD, 14, mapOf("cleave" to 0.15, "crit" to 0.03), listOf("crystal_leg" to 20, "iron_bar" to 6, "trophy_colossus" to 1)),
    ClassWeapon("mandible_maul", "Mandible Maul", Cls.VANGUARD, 27, mapOf("cleave" to 0.20, "dmg" to 0.10), listOf("mandible" to 20, "void_bar" to 5, "trophy_overseer" to 1)),
    ClassWeapon("dune_repeater", "Dune Repeater", Cls.GUNSLINGER, 6, mapOf("chain" to 0.10), listOf("sand_wing" to 18, "copper_bar" to 4, "trophy_tyrant" to 1)),
    ClassWeapon("prism_railgun", "Prism Railgun", Cls.GUNSLINGER, 14, mapOf("chain" to 0.15, "critd" to 0.20), listOf("bat_wing" to 20, "prism_bar" to 3, "trophy_colossus" to 1)),
    ClassWeapon("acid_spitter", "Acid Spitter", Cls.GUNSLINGER, 27, mapOf("chain" to 0.25, "dmg" to 0.08), listOf("acid_gland" to 14, "void_bar" to 5, "trophy_overseer" to 1)),
    ClassWeapon("glowcap_staff", "Glowcap Staff", Cls.VOIDMAGE, 6, mapOf("echo" to 0.08), listOf("slug_gel" to 25, "copper_bar" to 4, "trophy_tyrant" to 1)),
    ClassWeapon("starbloom_wand", "Starbloom Wand", Cls.VOIDMAGE, 14, mapOf("echo" to 0.12, "xp" to 0.08), listOf("cap_goo" to 18, "starbloom" to 6, "trophy_colossus" to 1)),
    ClassWeapon("hive_scepter", "Hive Scepter", Cls.VOIDMAGE, 27, mapOf("echo" to 0.18, "aoe" to 0.15), listOf("hive_chitin" to 20, "void_bar" to 5, "trophy_overseer" to 1)),
)

/** Bags: each starfarer can use each one once for permanent extra inventory slots. */
private data class BagDef(val id: String, val name: String, val slots: Int, val stage: Int, val value: Int, val color: Long, val cost: List<Pair<String, Int>>)

private val BAGS = listOf(
    BagDef("bag_scout", "Scout Pouch", 2, 1, 150, 0xFFB08060, listOf("mite_shell" to 25, "slug_gel" to 15)),
    BagDef("bag_dune", "Dune Satchel", 3, 2, 400, 0xFFD8A060, listOf("dune_shell" to 25, "sand_wing" to 20, "copper_bar" to 3)),
    BagDef("bag_crystal", "Crystal Pack", 3, 3, 900, 0xFF7DF9FF, listOf("crystal_leg" to 25, "bat_wing" to 20, "iron_bar" to 3)),
    BagDef("bag_spore", "Spore Duffel", 4, 5, 2000, 0xFFD0FF5A, listOf("spore_sack" to 30, "lizard_fang" to 20, "prism_bar" to 3)),
    BagDef("bag_thorn", "Thorn Haversack", 4, 6, 3500, 0xFFFF7A5A, listOf("vine_silk" to 25, "thorn_wing" to 25, "prism_bar" to 4)),
    BagDef("bag_hive", "Hive Hoard Bag", 5, 7, 6000, 0xFFC6FF3D, listOf("hive_chitin" to 30, "royal_plate" to 15, "void_bar" to 4)),
    BagDef("bag_queen", "Queen's Coffer", 6, 9, 12000, 0xFFFF5BE1, listOf("queen_jelly" to 2, "royal_plate" to 30, "void_bar" to 6)),
)
val BAG_SLOTS: Map<String, Int> by lazy { BAGS.associate { it.id to it.slots } }

/** The bag a stage's mini-boss can drop. */
fun bagForStage(map: Int): String? = BAGS.firstOrNull { it.stage == map }?.id

val TOME_FOR_CLASS = mapOf(Cls.VANGUARD to "tome_vanguard", Cls.GUNSLINGER to "tome_gunslinger", Cls.VOIDMAGE to "tome_voidmage")

internal fun addExpansionItems(l: MutableList<ItemDef>) {
    fun mat(id: String, name: String, value: Int, color: Long, desc: String) =
        l.add(ItemDef(id, name, ItemType.MATERIAL, value, color, desc = desc))

    // mini-boss trophies & gems
    for (t in TROPHIES) mat(t.id, t.name, 400, t.color, "Trophy from the ${t.boss}. Used for set emblems, relics and class weapons.")
    mat("amber", "Raw Amber", 40, 0xFFFFB35A, "Sometimes found while mining copper and iron.")
    mat("opal", "Star Opal", 120, 0xFFE0E8FF, "Sometimes found in Prism Clusters.")
    mat("void_pearl", "Void Pearl", 300, 0xFFD08AFF, "Sometimes found in Void Veins.")

    // gear sets
    for (s in SETS) {
        val k = 0.9
        if (s.key == "queen") {
            l.add(ItemDef("queen_helm", "Queen's Diadem", ItemType.GEAR, 9000, s.color, slot = Slot.HELMET, lvl = 36,
                def = (tierStat(36) { it.hDef } * 1.05).roundToInt(), hp = (tierStat(36) { it.hHp } * 1.05).roundToInt(),
                bonus = mapOf("dmg" to 0.05), desc = "Dropped by the Hive Queen. Set: Queen's Regalia.", set = s.key))
            l.add(ItemDef("queen_mantle", "Queen's Mantle", ItemType.GEAR, 11000, s.color, slot = Slot.ARMOR, lvl = 36,
                def = (tierStat(36) { it.aDef } * 1.05).roundToInt(), hp = (tierStat(36) { it.aHp } * 1.05).roundToInt(),
                bonus = mapOf("hp" to 0.05), desc = "Dropped by the Hive Queen. Set: Queen's Regalia.", set = s.key))
            continue
        }
        val v = tierStat(s.lvl) { it.value }.roundToInt() + 40
        l.add(ItemDef(s.pieces[0], "${s.name} Hood", ItemType.GEAR, v, s.color, slot = Slot.HELMET, lvl = s.lvl,
            def = (tierStat(s.lvl) { it.hDef } * k).roundToInt(), hp = (tierStat(s.lvl) { it.hHp } * k).roundToInt(),
            desc = "Set: ${s.name}.", set = s.key))
        l.add(ItemDef(s.pieces[1], "${s.name} Coat", ItemType.GEAR, (v * 1.4).roundToInt(), s.color, slot = Slot.ARMOR, lvl = s.lvl,
            def = (tierStat(s.lvl) { it.aDef } * k).roundToInt(), hp = (tierStat(s.lvl) { it.aHp } * k).roundToInt(),
            desc = "Set: ${s.name}.", set = s.key))
        l.add(ItemDef(s.pieces[2], "${s.name} Emblem", ItemType.GEAR, v * 2, s.color, slot = Slot.TRINKET, lvl = s.lvl,
            bonus = s.emblem, desc = "Set: ${s.name}.", set = s.key))
    }

    // relics
    for (r in RELICS) {
        val c = TROPHIES[r.stage - 1].color
        l.add(ItemDef(r.id, r.name, ItemType.GEAR, 300 + r.lvl * 90, c, slot = Slot.RELIC, lvl = r.lvl, bonus = r.bonus,
            desc = "Relic: a second accessory slot."))
    }

    // class weapons with special effects
    for (w in CLASS_WEAPONS) {
        val atk = (tierStat(w.lvl) { it.atk } * 1.05).roundToInt()
        val effect = when (w.cls) {
            Cls.VANGUARD -> "Cleaves through crowds."
            Cls.GUNSLINGER -> "Shots can chain to a second foe."
            Cls.VOIDMAGE -> "Blasts can echo for a second hit."
        }
        l.add(ItemDef(w.id, w.name, ItemType.GEAR, tierStat(w.lvl) { it.value }.roundToInt() * 2, TROPHIES[if (w.lvl < 10) 1 else if (w.lvl < 20) 2 else 6].color,
            slot = Slot.WEAPON, cls = w.cls, lvl = w.lvl, atk = atk, bonus = w.bonus, desc = "${w.cls.title} weapon. $effect"))
    }

    // extra trinkets & tools
    l.add(ItemDef("shard_prism", "Shard Prism", ItemType.GEAR, 900, 0xFF7DF9FF, slot = Slot.TRINKET, lvl = 12, bonus = mapOf("shard" to 0.15, "drop" to 0.05)))
    l.add(ItemDef("bounty_ledger", "Bounty Ledger", ItemType.GEAR, 1400, 0xFFFFD25A, slot = Slot.TRINKET, lvl = 16, bonus = mapOf("credits" to 0.20, "drop" to 0.05)))
    l.add(ItemDef("tempo_gear", "Tempo Gear", ItemType.GEAR, 2600, 0xFFC0CCD8, slot = Slot.TRINKET, lvl = 24, bonus = mapOf("cdr" to 0.05, "atkspd" to 0.05)))
    // XP & loot charms: three simple ones, three rare ones
    l.add(ItemDef("study_lens", "Study Lens", ItemType.GEAR, 120, 0xFFB57BFF, slot = Slot.TRINKET, lvl = 2, bonus = mapOf("xp" to 0.01), desc = "A cheap scope for watching how monsters move."))
    l.add(ItemDef("field_journal", "Field Journal", ItemType.GEAR, 500, 0xFFC79BFF, slot = Slot.RELIC, lvl = 8, bonus = mapOf("xp" to 0.02), desc = "Notes from every stage you've cleared."))
    l.add(ItemDef("scholar_band", "Scholar's Band", ItemType.GEAR, 1200, 0xFFD8B0FF, slot = Slot.TRINKET, lvl = 15, bonus = mapOf("xp" to 0.03), desc = "A crystal band that hums when you learn something."))
    mat("star_fragment", "Star Fragment", 5000, 0xFFFFF0A0, "Extremely rare. Any monster might drop one (about 1 in 50,000; mini-bosses far more often).")
    l.add(ItemDef("starlit_charm", "Starlit Charm", ItemType.GEAR, 20000, 0xFFFFF0A0, slot = Slot.TRINKET, lvl = 10, bonus = mapOf("xp" to 0.09, "drop" to 0.09), desc = "Rare. Forged around a Star Fragment."))
    l.add(ItemDef("ancient_codex", "Ancient Codex", ItemType.GEAR, 60000, 0xFFFFC23D, slot = Slot.RELIC, lvl = 20, bonus = mapOf("xp" to 0.12, "drop" to 0.12), desc = "Rare. Bound from the trophy of every mini-boss on Kepler-9."))
    l.add(ItemDef("kepler_heart", "Heart of Kepler", ItemType.GEAR, 200000, 0xFFFF5BE1, slot = Slot.TRINKET, lvl = 36, bonus = mapOf("xp" to 0.18, "drop" to 0.18), desc = "Legendary. The Hive Queen very rarely drops one; forging it is a huge undertaking."))
    l.add(ItemDef("void_drill", "Void Drill", ItemType.GEAR, 4000, 0xFFB57BFF, slot = Slot.PICK, lvl = 30, power = 34, bonus = mapOf("t#mining" to 0.20), desc = "Mining tool. Boosts mining skills."))
    l.add(ItemDef("star_scythe", "Starbloom Scythe", ItemType.GEAR, 4000, 0xFFFFE27A, slot = Slot.SICKLE, lvl = 30, power = 34, bonus = mapOf("t#harvest" to 0.20), desc = "Harvesting tool. Boosts harvest skills."))

    // supplies: cooked food (heal + 10 min effect)
    fun food(id: String, name: String, value: Int, color: Long, heal: Double, effect: Map<String, Double>) =
        l.add(ItemDef(id, name, ItemType.CONSUMABLE, value, color, heal = heal, effect = effect, dur = 600,
            desc = "Cooked food. Tap USE: heals ${(heal * 100).toInt()}% and gives ${effect.entries.joinToString { bonusText(it.key, it.value) }} for 10 min."))
    food("moss_stew", "Moss Stew", 20, 0xFF8DFF7A, 0.25, mapOf("hp" to 0.10))
    food("spore_bread", "Spore Bread", 45, 0xFFFFB35A, 0.30, mapOf("xp" to 0.08))
    food("glowcap_skewer", "Glowcap Skewer", 70, 0xFF3AD8A0, 0.35, mapOf("harv" to 0.20, "mine" to 0.10))
    food("starbloom_tea", "Starbloom Tea", 110, 0xFFFFE27A, 0.40, mapOf("regen" to 0.002))
    food("jungle_curry", "Jungle Curry", 160, 0xFFFF7A3D, 0.50, mapOf("dmg" to 0.10))

    // tonics (15 min effect)
    fun tonic(id: String, name: String, value: Int, color: Long, effect: Map<String, Double>) =
        l.add(ItemDef(id, name, ItemType.CONSUMABLE, value, color, effect = effect, dur = 900,
            desc = "Tap USE: ${effect.entries.joinToString { bonusText(it.key, it.value) }} for 15 min."))
    tonic("xp_tonic", "Wisdom Tonic", 150, 0xFFB57BFF, mapOf("xp" to 0.25))
    tonic("might_tonic", "Might Tonic", 150, 0xFFFF5A3D, mapOf("dmg" to 0.15))
    tonic("swift_tonic", "Swift Tonic", 150, 0xFF3DE0FF, mapOf("atkspd" to 0.12, "move" to 0.10))
    tonic("gather_tonic", "Gatherer's Tonic", 150, 0xFF5AFF8A, mapOf("mine" to 0.25, "harv" to 0.25))
    tonic("luck_tonic", "Lucky Tonic", 200, 0xFFFFD25A, mapOf("drop" to 0.25, "shard" to 0.15))

    // utility
    fun util(id: String, name: String, value: Int, color: Long, use: String, desc: String) =
        l.add(ItemDef(id, name, ItemType.CONSUMABLE, value, color, use = use, desc = desc))
    util("return_beacon", "Return Beacon", 40, 0xFF7DF9FF, "beacon", "Tap USE: warp straight back to the Landing Zone.")
    util("tele_pass", "Teleport Pass", 500, 0xFF3DA0FF, "telepass", "Tap USE: +5 teleports.")
    util("elite_lure", "Elite Lure", 200, 0xFFFFD25A, "lure", "Tap USE on a combat stage: elites appear far more often for 2 min.")
    util("boss_horn", "War Horn", 600, 0xFFFF9A3D, "horn", "Tap USE on a combat stage: summons its mini-boss right away.")
    util("respec_token", "Respec Token", 800, 0xFFFF8AE6, "respec", "Resets your Talents or Skills for free (RESET on the Abilities page).")

    // bags
    for (b in BAGS) l.add(ItemDef(b.id, b.name, ItemType.CONSUMABLE, b.value, b.color, use = "bag",
        desc = "Tap USE: +${b.slots} inventory slots for this starfarer, permanently. Each starfarer can use one ${b.name}."))

    // talent tomes
    fun tome(id: String, name: String, color: Long, use: String, who: String) =
        l.add(ItemDef(id, name, ItemType.CONSUMABLE, 1000, color, use = use,
            desc = "+1 rank to one $who skill, on top of your points (up to +$TOME_MAX each). Use it from the Abilities page."))
    tome("tome_vanguard", "Tome of Blades", 0xFFFF9A3D, "tome:VANGUARD", "Vanguard")
    tome("tome_gunslinger", "Tome of Rounds", 0xFF3DE0FF, "tome:GUNSLINGER", "Gunslinger")
    tome("tome_voidmage", "Tome of the Void", 0xFFB57BFF, "tome:VOIDMAGE", "Void Mage")
    tome("tome_trades", "Tome of Trades", 0xFF5AFF8A, "tome:res", "resource")
    tome("tome_grand", "Grand Tome", 0xFFFF5BE1, "tome:any", "")
}

internal fun expansionRecipes(): List<Recipe> {
    val r = mutableListOf<Recipe>()
    // food & tonics
    r.add(Recipe("moss_stew", 2, listOf("moss_puff" to 6, "mite_shell" to 4), 15))
    r.add(Recipe("spore_bread", 2, listOf("spore_stalk" to 5, "moss_puff" to 4), 40))
    r.add(Recipe("glowcap_skewer", 2, listOf("cap_goo" to 4, "spore_stalk" to 4), 80))
    r.add(Recipe("starbloom_tea", 2, listOf("starbloom" to 3, "slug_gel" to 6), 120))
    r.add(Recipe("jungle_curry", 2, listOf("starbloom" to 3, "lizard_fang" to 4, "spore_stalk" to 6), 200))
    r.add(Recipe("xp_tonic", 1, listOf("slug_gel" to 10, "moss_puff" to 8, "spore_stalk" to 2), 100))
    r.add(Recipe("might_tonic", 1, listOf("dune_shell" to 10, "crystal_leg" to 4, "spore_stalk" to 2), 100))
    r.add(Recipe("swift_tonic", 1, listOf("sand_wing" to 10, "bat_wing" to 4, "spore_stalk" to 2), 100))
    r.add(Recipe("gather_tonic", 1, listOf("copper_ore" to 15, "moss_puff" to 15, "spore_stalk" to 2), 100))
    r.add(Recipe("luck_tonic", 1, listOf("gem_scale" to 6, "starbloom" to 2, "amber" to 1), 200))
    r.add(Recipe("return_beacon", 2, listOf("copper_bar" to 2, "crystal_leg" to 4), 60))
    r.add(Recipe("elite_lure", 1, listOf("thorn_wing" to 5, "slug_gel" to 10), 300))
    r.add(Recipe("boss_horn", 1, listOf("mandible" to 6, "royal_plate" to 4, "iron_bar" to 2), 800))
    r.add(Recipe("tome_trades", 1, listOf("amber" to 3, "opal" to 2, "starbloom" to 10), 3000))
    for (b in BAGS) r.add(Recipe(b.id, 1, b.cost, b.value / 2))
    // gear sets: hood & coat from stage materials, emblem needs the mini-boss trophy
    for (s in SETS) {
        if (s.key == "queen") {
            r.add(Recipe("queen_helm", 1, listOf("queen_jelly" to 3, "royal_plate" to 20, "void_bar" to 4), 12000))
            r.add(Recipe("queen_mantle", 1, listOf("queen_jelly" to 4, "royal_plate" to 25, "void_bar" to 6), 15000))
            continue
        }
        val (a, b) = s.mats
        val barN = if (s.lvl < 10) 3 else 2
        val c = 60 + s.lvl * 40
        r.add(Recipe(s.pieces[0], 1, listOf(a to 10, b to 8, s.bar to barN), c))
        r.add(Recipe(s.pieces[1], 1, listOf(a to 16, b to 12, s.bar to barN + 1), (c * 1.4).toInt()))
        r.add(Recipe(s.pieces[2], 1, listOf(s.trophy to 1, a to 8, b to 8), c * 2))
    }
    for (rl in RELICS) {
        val s = setForStage(rl.stage) ?: continue
        r.add(Recipe(rl.id, 1, listOf(s.trophy to 1, rl.gem to 2, s.mats[0] to 12), 200 + rl.lvl * 60))
    }
    for (w in CLASS_WEAPONS) r.add(Recipe(w.id, 1, w.cost, 150 + w.lvl * 80))
    r.add(Recipe("shard_prism", 1, listOf("crystal_leg" to 20, "opal" to 1, "bat_wing" to 10), 900))
    r.add(Recipe("bounty_ledger", 1, listOf("gem_scale" to 15, "vine_silk" to 8, "amber" to 2), 1400))
    r.add(Recipe("tempo_gear", 1, listOf("hive_chitin" to 20, "iron_bar" to 8, "opal" to 1), 2600))
    r.add(Recipe("study_lens", 1, listOf("mite_shell" to 15, "slug_gel" to 10), 300))
    r.add(Recipe("field_journal", 1, listOf("dune_shell" to 20, "sand_wing" to 15, "amber" to 1), 1200))
    r.add(Recipe("scholar_band", 1, listOf("crystal_leg" to 20, "gem_scale" to 10, "iron_bar" to 4), 3000))
    r.add(Recipe("starlit_charm", 1, listOf("star_fragment" to 1, "opal" to 3, "amber" to 5), 100_000))
    r.add(Recipe("ancient_codex", 1, TROPHIES.map { it.id to 1 } + listOf("opal" to 5, "void_pearl" to 3), 400_000))
    r.add(Recipe("kepler_heart", 1, listOf("star_fragment" to 3, "queen_jelly" to 10, "void_pearl" to 10, "trophy_champion" to 3), 1_500_000))
    r.add(Recipe("void_drill", 1, listOf("void_bar" to 6, "prism_bar" to 4, "void_pearl" to 1), 4000))
    r.add(Recipe("star_scythe", 1, listOf("starbloom" to 20, "prism_bar" to 4, "opal" to 1), 4000))
    return r
}

/** Monsters also drop pieces of their stage's set (rarely). */
internal fun withSetDrops(m: MonsterDef, stage: Int): MonsterDef {
    val s = setForStage(stage) ?: return m
    return m.copy(drops = m.drops + Drop(s.pieces[0], 0.0015) + Drop(s.pieces[1], 0.001))
}
