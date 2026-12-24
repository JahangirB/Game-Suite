package com.pippop.data.nearby

import com.pippop.data.ApiException
import com.pippop.data.Avatar
import com.pippop.data.BattleBackend
import com.pippop.data.Difficulty
import com.pippop.data.GameKind
import com.pippop.data.RoomState
import com.pippop.data.RoomStatus
import com.pippop.data.SentPuzzle
import com.pippop.data.parseRoom
import com.pippop.game.BoardState
import com.pippop.game.SudokuCases
import com.pippop.game.SudokuShape
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** The newer Sudoku layouts over Nearby: the same rules as the server's (sudokulayouts.test.js). */
class LocalSudokuLayoutsTest {
    private val t0 = 1_000_000L
    private val joined = listOf("butterfly", "fan", "heart", "smile", "ring")
    private val new = joined + listOf("diagonal", "windows", "rainbow", "jigsaw", "sums", "word")
    private val newApp = listOf("sudoku", LocalRoom.BIG_SUDOKU, LocalRoom.SUDOKU_OPENER, LocalRoom.SUDOKU_LAYOUTS)
    private val olderApp = newApp - LocalRoom.SUDOKU_LAYOUTS

    private fun sent(shape: String) = SudokuCases.good(shape).let { SentPuzzle(it.getString("puzzle"), it.getString("solution"), SudokuCases.text(it, "marks")) }

    private fun room(games: List<String> = newApp) = LocalRoom("LAY123", "Alice", Avatar.FOX).apply { join("Bob", Avatar.OWL, null, games) }

    private fun options(shape: String, mode: String = "race") = JSONObject().put("mode", mode).put("shape", shape).put("level", "easy")

    private fun start(shape: String, mode: String, r: LocalRoom = room()): LocalRoom {
        r.setOptions(LocalRoom.HOST, options(shape, mode))
        r.setReady(LocalRoom.GUEST, true, null, t0)
        r.setReady(LocalRoom.HOST, true, Difficulty.EASY, t0, sent(shape))
        assertEquals("started", r.status)
        return r
    }

    private fun LocalRoom.seen(role: String, now: Long): RoomState = parseRoom(view(role, now))

    private fun gaps(puzzle: String) = puzzle.indices.filter { puzzle[it] == '0' }

    @Test
    fun everyNewLayoutRunsAsARaceWithItsMarksInTheRoom() {
        for (shape in new) {
            val c = sent(shape)
            val r = start(shape, "race")
            for (now in listOf(r.startAt!! - 1, r.startAt!!)) {
                val v = r.seen(LocalRoom.GUEST, now)
                assertEquals(shape, v.shape.key)
                assertEquals(c.puzzle, v.puzzle)
                assertEquals(c.marks, v.marks)
                assertNull(v.solution)
            }
            val v = r.seen(LocalRoom.GUEST, r.startAt!!)
            var board = BoardState.fromPuzzle(v.puzzle!!, v.shape, v.marks)
            assertEquals(c.marks, board.rules.marks)
            for (i in gaps(c.puzzle).take(5)) board = board.place(i, c.solution[i] - '0')
            assertTrue(shape, r.submitBoard(LocalRoom.GUEST, v.shape.encode(board.cells), r.startAt!!))
            assertTrue(r.seen(LocalRoom.HOST, r.startAt!!).opponent!!.progress!! > 0)
            r.submitBoard(LocalRoom.HOST, c.solution, r.startAt!! + 1000)
            val done = r.seen(LocalRoom.HOST, r.startAt!! + 1000)
            assertEquals("me", done.winner)
            assertEquals(c.solution, done.solution)
            assertEquals(c.marks, done.marks)
        }
    }

    @Test
    fun togetherATwistHasClassicLivesAndJoinedGridsMore() {
        for (shape in new) {
            val c = sent(shape)
            val r = start(shape, "together")
            val lives = if (shape in joined) LocalRoom.COOP_LIVES_BIG else LocalRoom.COOP_LIVES
            val coop = r.seen(LocalRoom.GUEST, r.startAt!!).coop!!
            assertEquals(shape, lives, coop.maxLives)
            assertEquals(shape, lives, coop.lives)
            gaps(c.puzzle).forEach { r.coopPlace(LocalRoom.GUEST, it, c.solution[it] - '0', r.startAt!!) }
            assertEquals(shape, "solvedTogether", r.seen(LocalRoom.HOST, r.startAt!!).endReason)
        }
    }

    @Test
    fun aNewLayoutNeedsEveryoneOnAnAppThatKnowsIt() {
        assertTrue(LocalRoom.SUDOKU_LAYOUTS in LocalRoom.CAPS)
        assertTrue(LocalRoom.SUDOKU_LAYOUTS in BattleBackend.SUPPORTED_GAMES.split(","))
        val message = "Bob needs the latest Pip & Pop for this layout."
        for (shape in new) {
            val r = room(olderApp)
            r.setOptions(LocalRoom.HOST, options(shape))
            assertEquals(message, assertThrows(ApiException::class.java) { r.setReady(LocalRoom.HOST, true, Difficulty.EASY, t0, sent(shape)) }.message)
            assertEquals(message, assertThrows(ApiException::class.java) { r.setReady(LocalRoom.GUEST, true, null, t0) }.message)
            // The same player on an updated app.
            r.join("Bob", Avatar.OWL, r.playerId(LocalRoom.GUEST), newApp)
            r.setReady(LocalRoom.GUEST, true, null, t0)
        }
        val r = room(listOf("sudoku"))
        r.setOptions(LocalRoom.HOST, JSONObject().put("shape", "twin"))
        val e = assertThrows(ApiException::class.java) { r.setReady(LocalRoom.GUEST, true, Difficulty.EASY, t0) }
        assertEquals("Bob needs the latest Pip & Pop for big boards.", e.message)
    }

    @Test
    fun theTokenGoesWithThePlayerToTheNextGameAndMarksDont() {
        var r = start("jigsaw", "race")
        r.submitBoard(LocalRoom.HOST, sent("jigsaw").solution, r.startAt!!)
        r = r.openGame(LocalRoom.HOST, GameKind.DOTS)
        assertNull(r.seen(LocalRoom.HOST, t0).marks)
        r = r.openGame(LocalRoom.HOST, GameKind.SUDOKU)
        r = r.openGame(LocalRoom.GUEST, GameKind.SUDOKU)
        assertNull(r.seen(LocalRoom.HOST, t0).marks)
        start("sums", "race", r)
    }

    @Test
    fun marksAreReplacedOnTheNextRound() {
        val r = start("word", "race")
        r.submitBoard(LocalRoom.HOST, sent("word").solution, r.startAt!!)
        fun next(shape: String) {
            r.setOptions(LocalRoom.HOST, options(shape))
            r.setReady(LocalRoom.GUEST, true, null, r.startAt!!)
            r.setReady(LocalRoom.HOST, true, Difficulty.EASY, r.startAt!!, if (shape == "classic") null else sent(shape))
            assertEquals("started", r.status)
            assertEquals(if (shape == "classic") null else sent(shape).marks, r.seen(LocalRoom.HOST, r.startAt!!).marks)
            if (shape != "classic") {
                r.submitBoard(LocalRoom.HOST, sent(shape).solution, r.startAt!!)
                assertEquals(RoomStatus.FINISHED, r.seen(LocalRoom.HOST, r.startAt!!).status)
            }
        }
        next("jigsaw")
        next("diagonal")
        next("sums")
        next("classic")
    }

    @Test
    fun aReadyWithoutMarksStillWorks() {
        // An older app's Twin: no "marks" in what it sends.
        val made = com.pippop.game.BigGenerator.generate(SudokuShape.TWIN, 38, kotlin.random.Random(4))
        val old = SentPuzzle.from(JSONObject().put("puzzle", made.puzzle).put("solution", made.solution))
        assertNull(old.marks)
        assertTrue(!old.toJson().has("marks"))
        val r = room(olderApp)
        r.setOptions(LocalRoom.HOST, options("twin"))
        r.setReady(LocalRoom.GUEST, true, null, t0)
        r.setReady(LocalRoom.HOST, true, Difficulty.EASY, t0, old)
        assertEquals("started", r.status)
        assertTrue(r.view(LocalRoom.GUEST, t0).isNull("marks"))
    }

    @Test
    fun marksGoBothWaysThroughTheJson() {
        for (shape in listOf("jigsaw", "sums", "word")) {
            // The guest opened the game, so their Ready carries the puzzle, as text over the link.
            val wire = JSONObject().put("big", sent(shape).toJson()).toString()
            val received = SentPuzzle.from(JSONObject(wire).getJSONObject("big"))
            assertEquals(sent(shape), received)
            var r = room()
            r = r.openGame(LocalRoom.GUEST, GameKind.DOTS)
            r = r.openGame(LocalRoom.GUEST, GameKind.SUDOKU)
            r = r.openGame(LocalRoom.HOST, GameKind.SUDOKU)
            r.setOptions(LocalRoom.GUEST, options(shape))
            r.setReady(LocalRoom.HOST, true, null, t0)
            r.setReady(LocalRoom.GUEST, true, Difficulty.EASY, t0, received)
            // And the room's state, as text back again.
            val state = parseRoom(JSONObject(r.view(LocalRoom.GUEST, t0).toString()))
            assertEquals(sent(shape).marks, state.marks)
        }
    }

    @Test
    fun marksParse() {
        val state = room().view(LocalRoom.HOST, t0)
        assertNull(parseRoom(state).marks)
        assertEquals("ABCDEFGHI", parseRoom(state.put("marks", "ABCDEFGHI")).marks)
        assertNull(parseRoom(state.put("marks", JSONObject.NULL)).marks)
        state.remove("marks")
        assertNull(parseRoom(state).marks)
        // A layout this app has never heard of reads as Classic.
        assertEquals(SudokuShape.CLASSIC, parseRoom(state.put("shape", "hexagon")).shape)
    }

    @Test
    fun aRoomOffersTheNewerLayoutsOnlyWhereItKnowsThem() {
        val state = room().seen(LocalRoom.HOST, t0)
        assertEquals(SudokuShape.offered, state.sudokuChoices)
        val older = state.copy(caps = state.caps - LocalRoom.SUDOKU_LAYOUTS).sudokuChoices
        assertEquals(SudokuShape.offered.filter { !it.added }, older)
        assertEquals(new, SudokuShape.entries.filter { it.added }.map { it.key }.sortedBy(new::indexOf))
    }

    @Test
    fun hiddenWordsWordIsntSentBeforeTheRoundIsOver() {
        val c = sent("word")
        val word = c.solution.substring(36, 45).map { c.marks!![it - '1'] }.joinToString("")
        assertEquals("BLUEPRINT", word)
        for (mode in listOf("race", "together")) {
            val r = room()
            r.setOptions(LocalRoom.HOST, options("word", mode))
            r.setReady(LocalRoom.HOST, true, Difficulty.EASY, t0, c)
            val seen = mutableListOf(r.view(LocalRoom.HOST, t0), r.view(LocalRoom.GUEST, t0))
            r.setReady(LocalRoom.GUEST, true, null, t0)
            for (now in listOf(r.startAt!! - 1, r.startAt!!)) seen += listOf(r.view(LocalRoom.HOST, now), r.view(LocalRoom.GUEST, now))
            for (v in seen) {
                assertTrue(v.isNull("solution"))
                for (secret in listOf(word, c.solution, c.solution.substring(36, 45))) assertTrue(secret !in v.toString())
            }
        }
    }
}
