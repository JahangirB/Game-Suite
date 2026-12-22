package com.pippop.game.hockey

/**
 * Who is following which finger on a table two people share. A finger that goes down in a half
 * takes that half's mallet and keeps it until it lifts, even if it slides across the line; a
 * second finger in a half already taken is ignored. Fingers are told apart by their pointer id.
 */
class TwoTouch {
    private var bottomId: Long? = null
    private var topId: Long? = null

    /** The mallet pointer [id] controls now, or null if it controls none. */
    fun side(id: Long): Side? = when (id) {
        bottomId -> Side.BOTTOM
        topId -> Side.TOP
        else -> null
    }

    /** A finger went down at table height [y]: the side it now controls, or null if that half is already followed. */
    fun down(id: Long, y: Float): Side? {
        side(id)?.let { return it }
        return if (y >= Hockey.H / 2) {
            if (bottomId == null) { bottomId = id; Side.BOTTOM } else null
        } else {
            if (topId == null) { topId = id; Side.TOP } else null
        }
    }

    fun up(id: Long) {
        if (bottomId == id) bottomId = null
        if (topId == id) topId = null
    }
}

/**
 * Two people on one phone: the same [HockeyTable] as the solo game, a mallet for each, first to
 * [goals]. Nothing here runs a clock of its own; [tick] is called with the time that passed, so a
 * paused match simply isn't ticked.
 */
class TwoHockeyMatch(val goals: Int = Hockey.GOALS, table: HockeyTable = HockeyTable()) {
    private val table = table

    val frame get() = table.frame

    /** Seconds of "get ready" left before the puck is live. */
    var countdown = COUNTDOWN_SECONDS
        private set
    var paused = false
        private set

    /** Seconds of play so far (the pause and the countdown don't count). */
    var elapsed = 0f
        private set

    /** Who scored last, shown for a moment ([goalLeft] seconds). */
    var lastScorer: Side? = null
        private set
    var goalLeft = 0f
        private set
    var winner: Side? = null
        private set

    val live get() = countdown <= 0f && !paused && winner == null

    fun pause() { if (winner == null) paused = true }
    fun resume() { paused = false }

    /** Where [side]'s finger is, in table units; the mallet follows. */
    fun move(side: Side, x: Float, y: Float) {
        if (side == Side.BOTTOM) table.moveBottom(x, y) else table.moveTop(x, y)
    }

    /** Advances [dt] seconds. Nothing moves while paused, counting down or over. */
    fun tick(dt: Float) {
        if (paused || winner != null) return
        if (countdown > 0f) { countdown = (countdown - dt).coerceAtLeast(0f); return }
        elapsed += dt
        if (goalLeft > 0f) goalLeft = (goalLeft - dt).coerceAtLeast(0f)
        val scorer = table.step(dt) ?: return
        lastScorer = scorer
        goalLeft = GOAL_MESSAGE_SECONDS
        val f = table.frame
        winner = when {
            f.bottomScore >= goals -> Side.BOTTOM
            f.topScore >= goals -> Side.TOP
            else -> null
        }
    }

    companion object {
        const val COUNTDOWN_SECONDS = 3f
        const val GOAL_MESSAGE_SECONDS = 1f
    }
}
