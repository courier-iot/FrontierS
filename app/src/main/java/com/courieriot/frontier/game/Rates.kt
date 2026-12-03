package com.courieriot.frontier.game

/**
 * Live per-hour readouts for where the hero is standing: XP, credits, kills and drops.
 * Every few seconds it samples the account's running totals; the rate is the change over the last
 * [WINDOW] seconds. Moving to another map or switching hero starts a fresh measurement.
 */
class Rates {
    private class Sample(val t: Double, val xp: Long, val credits: Long, val kills: Long, val drops: Long)

    private val samples = ArrayDeque<Sample>()
    private var clock = 0.0
    private var acc = 0.0
    private var where = -1
    private var who: Hero? = null

    var xpH = 0.0; private set
    var creditsH = 0.0; private set
    var killsH = 0.0; private set
    var dropsH = 0.0; private set
    /** Seconds of data behind the current numbers. */
    var span = 0.0; private set

    fun reset() {
        samples.clear()
        xpH = 0.0; creditsH = 0.0; killsH = 0.0; dropsH = 0.0; span = 0.0
    }

    fun tick(game: Game, dt: Float) {
        clock += dt
        acc += dt
        val h = game.hero
        if (h !== who || game.world.mapIdx != where) {
            who = h
            where = game.world.mapIdx
            reset()
        }
        if (acc < STEP) return
        acc = 0.0
        val a = game.acc
        samples.addLast(Sample(clock, a.counter("earn:xp"), a.counter("earn:credits"), a.counter("kill:any"), a.counter("earn:drops")))
        while (samples.size > 2 && clock - samples.first().t > WINDOW) samples.removeFirst()
        val first = samples.first()
        val last = samples.last()
        span = last.t - first.t
        if (span < 20.0) return
        val k = 3600.0 / span
        xpH = (last.xp - first.xp) * k
        creditsH = (last.credits - first.credits) * k
        killsH = (last.kills - first.kills) * k
        dropsH = (last.drops - first.drops) * k
    }

    companion object {
        const val STEP = 5.0
        const val WINDOW = 600.0
    }
}
