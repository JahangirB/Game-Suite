package com.pippop.data

import android.app.Application
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneOffset

/** The made-up games the scoreboard tests use: what they are. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = Application::class)
class SampleGamesTest {
    private val utc = ZoneOffset.UTC
    private val now = LocalDateTime.of(2026, 11, 14, 21, 0).toInstant(utc).toEpochMilli()

    @Test fun aboutSixtyGamesWithMayaOverFourMonthsAllMarked() {
        val m = SampleGames.matches(now, utc)
        assertEquals(60, m.size)
        assertTrue(m.all { it.sample && it.others == listOf("Maya") && it.at <= now })
        val months = m.map { YearMonth.from(Instant.ofEpochMilli(it.at).atZone(utc)) }.toSet()
        assertEquals(setOf(YearMonth.of(2026, 11), YearMonth.of(2026, 10), YearMonth.of(2026, 9), YearMonth.of(2026, 8)), months)
        assertTrue(m.count { it.durationMs != null } > 50)
        assertTrue(m.any { it.myScore != null && it.theirScore != null })
        assertTrue(m.any { it.winnerCount != null })
        assertTrue(m.any { it.winner == null } && m.any { it.won("You") } && m.any { it.won("Maya") })
    }

    @Test fun soloRecordsForEightGames() {
        val games = SampleGames.soloRecords(now).keys.map { it.game }.toSet()
        assertEquals(8, games.size)
        assertTrue(SampleGames.soloRecords(now).values.all { it.sample })
    }

    @Test fun theScoreboardHasSomethingToShow() {
        val sb = Scoreboard.of(SampleGames.matches(now, utc), now, utc)
        assertEquals("Maya", sb.partner)
        assertEquals(3, sb.trophies.size)
    }
}
