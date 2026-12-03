package com.courieriot.frontier

import com.courieriot.frontier.game.*
import com.courieriot.frontier.game.Account
import com.courieriot.frontier.game.BOSS_MAP
import com.courieriot.frontier.game.Cls
import com.courieriot.frontier.game.ContentIO
import com.courieriot.frontier.game.GearReg
import com.courieriot.frontier.game.Game
import com.courieriot.frontier.game.ITEMS
import com.courieriot.frontier.game.MAPS
import com.courieriot.frontier.game.MONSTERS
import com.courieriot.frontier.game.REFINES
import com.courieriot.frontier.game.Save
import com.courieriot.frontier.game.Slot
import com.courieriot.frontier.game.TOWN
import com.courieriot.frontier.game.claimQuest
import com.courieriot.frontier.game.currentQuest
import com.courieriot.frontier.game.enhance
import com.courieriot.frontier.game.gearPlus
import com.courieriot.frontier.game.mintGear
import com.courieriot.frontier.game.queueSmelt
import com.courieriot.frontier.game.questDone
import com.courieriot.frontier.game.tickRefinery
import com.courieriot.frontier.game.weaponId
import com.courieriot.frontier.game.xpToLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

/**
 * Headless game tests. They run on GitHub Actions before every APK build
 * (gradle :app:testReleaseUnitTest), so broken maps, saves or balance fail the build early.
 */
class GameTests {
    companion object {
        private val contentFile = File("src/main/assets/content/world1.json")

        @BeforeClass
        @JvmStatic
        fun loadContent() {
            if (contentFile.exists()) assertNull("content file should load", ContentIO.load(contentFile.readText()))
        }
    }

    private fun run(g: Game, secs: Float) {
        var t = 0f
        while (t < secs) { g.step(1f / 30f); t += 1f / 30f }
    }

    @Test
    fun contentFileMatchesBuiltInFormat() {
        if (!contentFile.exists()) return
        val again = ContentIO.exportText()
        assertNull(ContentIO.load(again))
        assertEquals("content round-trips", again, ContentIO.exportText())
        assertTrue(ITEMS.size > 50 && MONSTERS.size > 10 && MAPS.size >= 10)
    }

    @Test
    fun brokenContentIsRejected() {
        val bad = ContentIO.exportText().replaceFirst("\"rock_mite\", \"glow_slug\"", "\"rock_mite\", \"no_such_monster\"")
        val err = ContentIO.load(bad)
        assertTrue("expected an error", err != null)
        assertTrue("game still has its monsters", MONSTERS.containsKey("rock_mite"))
    }

    @Test
    fun everyPlatformIsReachableOnEveryMap() {
        for ((mi, m) in MAPS.withIndex()) {
            val g = Game()
            g.createHero("P", Cls.GUNSLINGER)
            g.world.enter(mi)
            for (a in m.all.indices) for (b in m.all.indices) {
                val path = g.world.findPath(a, b, (m.all[b].x1 + m.all[b].x2) / 2)
                assertTrue("map $mi: no path from platform $a to $b", path.isNotEmpty())
            }
        }
    }

    @Test
    fun ropesNodesAndPortalsLineUp() {
        for ((mi, m) in MAPS.withIndex()) {
            for (r in m.ropes) {
                val b = m.all[r.bottom]; val t = m.all[r.top]
                assertTrue("map $mi rope $r off its platforms", r.x in b.x1..b.x2 && r.x in t.x1..t.x2)
            }
            for (n in m.nodes) {
                val p = m.all[n.plat]
                assertTrue("map $mi node $n off its platform", n.x - 28f >= p.x1 && n.x <= p.x2)
            }
            if (m.left >= 0) assertTrue("map $mi left portal not mirrored", MAPS[m.left].right == mi || MAPS[m.left].left == mi)
            if (m.right >= 0) assertTrue("map $mi right portal not mirrored", MAPS[m.right].left == mi || MAPS[m.right].right == mi)
        }
    }

    @Test
    fun newHeroCanFarmStageOne() {
        val g = Game()
        g.createHero("T", Cls.VANGUARD)
        g.travel(1)
        run(g, 300f)
        assertTrue("should kill monsters", g.acc.mapKills[1] > 50)
        assertTrue("should level up", g.hero!!.lvl >= 3)
    }

    @Test
    fun afkGivesGains() {
        val g = Game()
        g.createHero("T", Cls.VOIDMAGE)
        g.travel(1)
        val h = g.hero!!
        g.parkActive()
        h.afkSince -= 3600_000
        g.claimAfk(h)
        val r = g.pendingReports.last()
        assertTrue("AFK hour should kill things", r.kills > 50)
    }

    @Test
    fun saveRoundTripKeepsProgress() {
        val g = Game()
        g.createHero("Saver", Cls.GUNSLINGER)
        g.travel(1)
        run(g, 120f)
        g.acc.add(g.mintGear("iron_helmet"), 1)
        val text = Save.encode(g.acc)
        val a = Save.decode(text)!!
        assertEquals(g.acc.heroes[0].lvl, a.heroes[0].lvl)
        assertEquals(g.acc.cargo, a.cargo)
        assertEquals(g.acc.gear.keys, a.gear.keys)
        assertEquals(text, Save.encode(a))
    }

    @Test
    fun oldVersionOneSavesStillLoad() {
        val v1 = """{"v":1,"credits":123,"cargo":{"mite_shell":4},"mapKills":[0,5],
            "heroes":[{"name":"Old","cls":"VANGUARD","lvl":7,"xp":3,"stats":[9,5,5,5],
            "equip":{"WEAPON":"copper_vanguard"},"map":1}]}"""
        val a: Account = Save.decode(v1)!!
        assertEquals(7, a.heroes[0].lvl)
        assertEquals(4, a.count("mite_shell"))
        assertTrue(Save.isValid(Save.encode(a)))
    }

    @Test
    fun firstQuestCompletes() {
        val g = Game()
        g.createHero("Q", Cls.VANGUARD)
        g.travel(1)
        assertTrue(g.questDone())
        val before = g.acc.questIdx
        g.claimQuest()
        assertEquals(before + 1, g.acc.questIdx)
        assertTrue(g.currentQuest() != null)
    }

    @Test
    fun refineryMakesBars() {
        val g = Game()
        g.createHero("R", Cls.GUNSLINGER)
        g.acc.add("copper_ore", 30)
        g.queueSmelt(0, REFINES[0], 10)
        g.acc.furnaces[0].started -= 10 * 60_000
        g.tickRefinery()
        assertEquals(10, g.acc.count("copper_bar"))
    }

    @Test
    fun enhancingNeverDestroysGear() {
        val g = Game()
        g.createHero("E", Cls.VANGUARD)
        g.acc.add("copper_bar", 500)
        g.acc.credits = 1e9
        val w = g.hero!!.equip[Slot.WEAPON]!!
        repeat(30) { g.enhance(g.lastEnhanced ?: w, Slot.WEAPON) }
        val now = g.hero!!.equip[Slot.WEAPON]!!
        assertTrue("weapon still equipped", now.startsWith(weaponId("copper", Cls.VANGUARD)))
        assertTrue("reached a + level", gearPlus(now) > 0)
        assertTrue(GearReg.get(now) != null)
    }

    @Test
    fun stagesGetHarderInOrder() {
        // each combat stage's monsters should be at least as high level as the previous stage's
        var last = 0
        for (i in 1 until BOSS_MAP) {
            val lv = MAPS[i].mobs.minOf { MONSTERS.getValue(it).lvl }
            assertTrue("stage $i is easier than stage ${i - 1}", lv >= last)
            last = lv
        }
        assertTrue(xpToLevel(30) > xpToLevel(10) * 10)
    }

    @Test
    fun townIsMapZero() {
        assertTrue(MAPS[TOWN].town)
    }

    // ---------------- v1.6: abilities, sets, supplies ----------------

    @Test
    fun talentPointsComeEveryThreeLevels() {
        val g = Game()
        g.createHero("P", Cls.VANGUARD)
        val h = g.hero!!
        assertEquals("starter attack is free", 0, h.talentPts)
        assertEquals(1, h.rank("power_slam"))
        assertEquals("power_slam", h.load.bar[0])
        repeat(8) { h.addXp(xpToLevel(h.lvl) - h.xp + 0.01) } // Lv 9
        assertEquals(8, h.skillPts)
        assertEquals("Lv 3, 6, 9", 3, h.talentPts)
        g.rankUp("whirlwind")
        assertEquals(1, h.rank("whirlwind"))
        assertTrue("auto-placed on the hotbar", "whirlwind" in h.load.bar)
        g.rankUp("iron_lunge") // needs Battle Rhythm 3
        assertEquals(0, h.rank("iron_lunge"))
        g.addPassive("v_spd", 3)
        g.rankUp("iron_lunge")
        assertEquals(1, h.rank("iron_lunge"))
        assertEquals(1, h.talentPts)
    }

    @Test
    fun passivesBoostLinkedTalents() {
        val g = Game()
        g.createHero("L", Cls.VANGUARD)
        val h = g.hero!!
        val slam = ACTIVE_BY_ID.getValue("power_slam")
        val before = talentPower(h, slam)
        h.skillPtsEarned = 20
        g.addPassive("v_dmg", 10) // Power Strike links to strike talents
        assertTrue(talentPower(h, slam) > before)
    }

    @Test
    fun loadoutsAreSeparateAndTownOnly() {
        val g = Game()
        g.createHero("O", Cls.GUNSLINGER)
        val h = g.hero!!
        h.skillPtsEarned = 5
        g.addPassive("g_dmg", 5)
        g.travel(1)
        g.switchLoadout(1)
        assertEquals("can't swap outside town", 0, h.lo)
        g.travel(TOWN)
        g.switchLoadout(1)
        assertEquals(1, h.lo)
        assertEquals(0, h.passive("g_dmg"))
        assertEquals(5, h.skillPts)
        g.switchLoadout(0)
        assertEquals(5, h.passive("g_dmg"))
    }

    @Test
    fun respecTokenIsUsedBeforeCredits() {
        val g = Game()
        g.createHero("R", Cls.VOIDMAGE)
        val h = g.hero!!
        h.skillPtsEarned = 4
        g.addPassive("m_dmg", 4)
        g.give("respec_token", 1)
        g.acc.credits = 0.0
        g.resetPassives()
        assertEquals(0, h.passive("m_dmg"))
        assertEquals(0, g.have("respec_token"))
    }

    @Test
    fun setBonusNeedsTwoPieces() {
        val g = Game()
        g.createHero("S", Cls.VANGUARD)
        val h = g.hero!!
        h.lvl = 10
        val base = h.bonus("move")
        h.equip[Slot.HELMET] = "set_dune_helm"
        assertEquals(base, h.bonus("move"), 1e-9)
        h.equip[Slot.ARMOR] = "set_dune_armor"
        assertEquals(base + 0.10, h.bonus("move"), 1e-9)
        assertEquals(2, h.setCounts()["dune"])
    }

    @Test
    fun oreBurstMinesFaster() {
        val g = Game()
        g.createHero("M", Cls.VANGUARD)
        val h = g.hero!!
        h.lvl = 5
        h.talentPtsEarned = 5
        g.rankUp("ore_burst")
        assertEquals(1, h.rank("ore_burst"))
        g.travel(SHALLOW_MINES)
        g.world.tap(330f - 28f, 10f)
        g.world.targetNode = 0
        run(g, 60f)
        assertTrue("resource talent was cast", g.acc.counter("cast:res") > 0)
        assertTrue(g.invCount("copper_ore") > 0)
    }

    @Test
    fun tonicsWearOff() {
        val g = Game()
        g.createHero("T", Cls.GUNSLINGER)
        val h = g.hero!!
        g.give("might_tonic", 1)
        val base = h.bonus("dmg")
        g.useItem("might_tonic")
        assertEquals(base + 0.15, h.bonus("dmg"), 1e-9)
        h.effects["dmg"] = Effect(0.15, System.currentTimeMillis() - 1)
        g.tickEffects()
        assertEquals(base, h.bonus("dmg"), 1e-9)
    }

    @Test
    fun everyNewItemCanBeObtained() {
        val sources = HashSet<String>()
        RECIPES.forEach { sources.add(it.out) }
        SHOP.forEach { sources.add(it.item) }
        MONSTERS.values.forEach { m -> m.drops.forEach { sources.add(it.item) } }
        NODES.values.forEach { sources.add(it.item) }
        REFINES.forEach { sources.add(it.bar) }
        QUESTS.forEach { q -> q.items.forEach { sources.add(it.first) } }
        // drops handled in code: mini-boss trophies & tomes, queen loot, gems from veins
        sources.addAll(listOf("amber", "opal", "void_pearl", "tome_vanguard", "tome_gunslinger", "tome_voidmage", "tome_grand",
            "respec_token", "queen_crown", "queen_helm", "queen_mantle", "queen_jelly", "star_fragment", "kepler_heart"))
        MINI_BOSSES.forEach { trophyFor(it.map)?.let { t -> sources.add(t) } }
        Cls.values().forEach { sources.add(weaponId("queen", it)) }
        val missing = ITEMS.keys.filter { it !in sources }
        assertTrue("no way to get: $missing", missing.isEmpty())
        assertTrue("about 160 items", ITEMS.size >= 150)
    }

    @Test
    fun versionTwoSavesMigrate() {
        val v2 = """{"v":2,"credits":10,"questIdx":5,
            "heroes":[{"name":"Vet","cls":"GUNSLINGER","lvl":21,"xp":0,"stats":[5,5,5,5],
            "talentPts":2,"talents":{"g_dmg":10,"u_hp":3},"equip":{"WEAPON":"copper_gunslinger"},"map":0}]}"""
        val a = Save.decode(v2)!!
        val h = a.heroes[0]
        assertEquals(10, h.passive("g_dmg"))
        assertEquals(2, h.skillPts)
        assertEquals("Fire up the Furnace", QUESTS[a.questIdx].title)
        // old attacks kept at rank 1, plus 7 new Talent Points (Lv 21)
        assertEquals(1, h.rank("double_tap"))
        assertEquals(1, h.rank("frenzy"))
        assertEquals(0, h.rank("barrage")) // now needs Quickdraw 5
        assertEquals(7, h.talentPts)
        assertEquals(10, a.heroes[0].loadouts[1].passives["g_dmg"])
        assertEquals(Save.encode(a), Save.encode(Save.decode(Save.encode(a))!!))
    }

    // ---------------- v1.7: balance & bags ----------------

    @Test
    fun outLevelingCutsXpOnly() {
        assertEquals(1.0, outlevelMult(3, 1), 1e-9)
        assertEquals(0.91, outlevelMult(4, 1), 1e-9)
        assertEquals(0.91 * 0.91, outlevelMult(5, 1), 1e-9)
        assertTrue(stageXpMult(30, 1) < 0.1)
        assertEquals(1.0, stageXpMult(1, 1), 1e-9)
    }

    @Test
    fun bagsAddSlotsOncePerHero() {
        val g = Game()
        g.createHero("B", Cls.VANGUARD)
        val h = g.hero!!
        val base = g.invCap(h)
        g.give("bag_scout", 2)
        g.useItem("bag_scout")
        assertEquals(base + 2, g.invCap(h))
        g.useItem("bag_scout")
        assertEquals("only once per hero", base + 2, g.invCap(h))
        assertEquals(1, g.invCount("bag_scout"))
        val back = Save.decode(Save.encode(g.acc))!!
        assertTrue("bag survives save", "bag_scout" in back.heroes[0].bags)
    }

    @Test
    fun xpCharmsStayInRange() {
        for (id in listOf("study_lens", "field_journal", "scholar_band")) {
            val x = ITEMS.getValue(id).bonus["xp"]!!
            assertTrue("$id is a small XP boost", x in 0.01..0.03)
        }
        for (id in listOf("starlit_charm", "ancient_codex", "kepler_heart")) {
            val b = ITEMS.getValue(id).bonus
            assertTrue("$id rare boost 9-18%", b["xp"]!! in 0.09..0.18 && b["drop"]!! in 0.09..0.18)
            assertTrue("$id has a recipe", RECIPES.any { it.out == id })
        }
    }

    // ---------------- v1.8.1 ----------------

    @Test
    fun rarityTiers() {
        assertEquals(Rarity.LEGENDARY, rarityOf("kepler_heart"))
        assertEquals(Rarity.EPIC, rarityOf("set_dune_helm"))
        assertEquals(Rarity.EPIC, rarityOf("relic_brood"))
        assertEquals(Rarity.COMMON, rarityOf("copper_ore"))
        assertEquals(Rarity.COMMON, rarityOf("copper_vanguard"))
        for (id in ITEMS.keys) rarityOf(id) // never throws
    }

    @Test
    fun ratesMeasureWhereYouStand() {
        val g = Game()
        g.createHero("R", Cls.VANGUARD)
        g.travel(1)
        run(g, 120f)
        assertTrue("kills/h measured", g.rates.killsH > 0)
        assertTrue("xp/h measured", g.rates.xpH > 0)
        g.travel(TOWN)
        g.step(6f)
        assertEquals("new map starts a fresh reading", 0.0, g.rates.killsH, 1e-9)
    }

    @Test
    fun bagFullPredictionLeavesGameUntouched() {
        val g = Game()
        g.createHero("P", Cls.GUNSLINGER)
        g.travel(1)
        run(g, 60f)
        g.parkActive()
        val before = Save.encode(g.acc)
        val gear = GearReg.map
        g.predictBagFullSecs()
        assertTrue("registry restored", GearReg.map === gear)
        assertEquals("save unchanged", before, Save.encode(g.acc))
    }
}
