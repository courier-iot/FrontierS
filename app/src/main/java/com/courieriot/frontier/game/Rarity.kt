package com.courieriot.frontier.game

/** Item rarity, shown as the icon border colour (and named in item popups). */
enum class Rarity(val title: String, val color: Long) {
    COMMON("Common", 0xFF6A7090),
    UNCOMMON("Uncommon", 0xFF4DFFA6),
    RARE("Rare", 0xFF3DE0FF),
    EPIC("Epic", 0xFFB57BFF),
    LEGENDARY("Legendary", 0xFFFFD25A),
}

private val LEGENDARY_IDS = setOf(
    "kepler_heart", "ancient_codex", "star_fragment", "tome_grand", "bag_queen", "queen_jelly",
    "queen_vanguard", "queen_gunslinger", "queen_voidmage", "queen_helm", "queen_mantle", "queen_crown",
)
private val EPIC_IDS = setOf(
    "starlit_charm", "void_pearl", "void_drill", "star_scythe", "hive_heart", "royal_seal", "bag_hive", "bag_thorn",
    "tome_vanguard", "tome_gunslinger", "tome_voidmage", "tome_trades", "boss_horn",
)
private val RARE_IDS = setOf(
    "opal", "scholar_band", "shard_prism", "bounty_ledger", "tempo_gear", "respec_token", "elite_lure", "tele_pass",
    "luck_tonic", "bag_spore", "bag_crystal", "hive_sigil", "nano_gel",
)

fun rarityOf(id: String): Rarity {
    val b = baseId(id)
    val d = item(b) ?: return Rarity.COMMON
    return when {
        b in LEGENDARY_IDS -> Rarity.LEGENDARY
        b in EPIC_IDS || d.set != null || d.slot == Slot.RELIC || b.startsWith("trophy_") -> Rarity.EPIC
        b in RARE_IDS || d.use?.startsWith("tome:") == true -> Rarity.RARE
        // class weapons with special effects, and the higher tiers of basic gear
        d.slot == Slot.WEAPON && d.bonus.keys.any { it == "cleave" || it == "chain" || it == "echo" } -> Rarity.EPIC
        d.slot != null && d.lvl >= 21 -> Rarity.RARE
        d.slot != null && d.lvl >= 9 -> Rarity.UNCOMMON
        d.slot == Slot.TRINKET -> Rarity.UNCOMMON
        d.type == ItemType.CONSUMABLE && (d.effect.isNotEmpty() || d.use != null) -> Rarity.UNCOMMON
        b == "amber" -> Rarity.UNCOMMON
        else -> Rarity.COMMON
    }
}
