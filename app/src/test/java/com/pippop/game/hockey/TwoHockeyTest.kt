package com.pippop.game.hockey

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TwoHockeyTest {
    private val dt = 1 / 60f

    /** A live match: the countdown is over. */
    private fun live(goals: Int = Hockey.GOALS, table: HockeyTable = HockeyTable()) =
        TwoHockeyMatch(goals, table).also { m -> while (m.countdown > 0f) m.tick(dt); assertTrue(m.live) }

    @Test fun eachFingerFollowsOnlyItsOwnHalf() {
        val touch = TwoTouch()
        assertEquals(Side.BOTTOM, touch.down(10, Hockey.H * 0.8f))
        assertEquals(Side.TOP, touch.down(11, Hockey.H * 0.2f))
        // A second finger in a half that is already followed is ignored.
        assertNull(touch.down(12, Hockey.H * 0.9f))
        assertNull(touch.side(12))
        // The bottom finger slides past the line and still moves the bottom mallet only.
        assertEquals(Side.BOTTOM, touch.side(10))
        assertEquals(Side.BOTTOM, touch.down(10, Hockey.H * 0.1f))
        assertEquals(Side.TOP, touch.side(11))
        // Lifting frees the half for the next finger.
        touch.up(10)
        assertNull(touch.side(10))
        assertEquals(Side.BOTTOM, touch.down(12, Hockey.H * 0.9f))
    }

    @Test fun twoMalletsMoveAtTheSameTime() {
        val m = live()
        val before = m.frame
        m.move(Side.BOTTOM, 0.2f, 1.3f)
        m.move(Side.TOP, 0.8f, 0.3f)
        repeat(30) { m.tick(dt) }
        val f = m.frame
        assertTrue("bottom moved left", f.bottom.x < before.bottom.x - 0.1f)
        assertTrue("top moved right", f.top.x > before.top.x + 0.1f)
        assertTrue(f.bottom.y > Hockey.H / 2 && f.top.y < Hockey.H / 2)
        // A finger that slid far into the other half only pushes its mallet to the line.
        m.move(Side.BOTTOM, 0.5f, 0.1f)
        repeat(300) { m.tick(dt) }
        assertTrue(m.frame.bottom.y >= Hockey.H / 2 + Hockey.PADDLE_R - 1e-4f)
    }

    private fun puckAt(y: Float, vy: Float, bottomScore: Int = 0, topScore: Int = 0) = HockeyTable(
        HockeyFrame(Body(0.5f, y, 0f, vy), Body(0.1f, 1.4f), Body(0.9f, 0.2f), bottomScore, topScore),
    )

    @Test fun aGoalAtEachEndScoresForTheRightPlayer() {
        val up = live(table = puckAt(0.3f, -2f))
        while (up.lastScorer == null) up.tick(dt)
        assertTrue("the goal message shows", up.goalLeft > 0f)
        repeat(120) { up.tick(dt) }
        assertEquals(1, up.frame.bottomScore)
        assertEquals(0, up.frame.topScore)
        assertEquals(Side.BOTTOM, up.lastScorer)
        assertEquals(0f, up.goalLeft, 0f)

        val down = live(table = puckAt(1.3f, 2f))
        repeat(120) { down.tick(dt) }
        assertEquals(0, down.frame.bottomScore)
        assertEquals(1, down.frame.topScore)
        assertEquals(Side.TOP, down.lastScorer)
    }

    @Test fun aMatchEndsWithTheRightWinner() {
        val bottomWins = live(table = puckAt(0.3f, -2f, bottomScore = Hockey.GOALS - 1, topScore = 3))
        assertNull(bottomWins.winner)
        repeat(120) { bottomWins.tick(dt) }
        assertEquals(Side.BOTTOM, bottomWins.winner)
        assertEquals(Hockey.GOALS, bottomWins.frame.bottomScore)

        val topWins = live(table = puckAt(1.3f, 2f, bottomScore = 2, topScore = Hockey.GOALS - 1))
        repeat(120) { topWins.tick(dt) }
        assertEquals(Side.TOP, topWins.winner)

        // Over is over: nothing moves after the winning goal.
        val frozen = topWins.frame
        repeat(60) { topWins.tick(dt) }
        assertEquals(frozen, topWins.frame)
    }

    @Test fun firstToANumberOfGoals() {
        val m = live(goals = 1, table = puckAt(0.3f, -2f))
        repeat(120) { m.tick(dt) }
        assertEquals(Side.BOTTOM, m.winner)
    }

    @Test fun pauseStopsTheClockAndThePuck() {
        val m = live(table = puckAt(0.9f, -0.4f))
        repeat(10) { m.tick(dt) }
        val frame = m.frame
        val clock = m.elapsed
        m.pause()
        repeat(600) { m.tick(dt) }
        assertEquals(frame, m.frame)
        assertEquals(clock, m.elapsed, 0f)
        m.resume()
        repeat(10) { m.tick(dt) }
        assertTrue(m.elapsed > clock)
        assertTrue(m.frame.puck.y != frame.puck.y)
    }

    @Test fun nothingMovesDuringTheCountdown() {
        val m = TwoHockeyMatch(table = puckAt(0.9f, -0.4f))
        val start = m.frame
        repeat(60) { m.tick(dt) }
        assertEquals(start, m.frame)
        assertTrue(m.countdown > 0f)
    }
}
