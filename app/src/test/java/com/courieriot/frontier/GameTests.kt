package com.courieriot.frontier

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
        assertTrue("should level up", g.hero!!.lvl >= 5)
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
}
