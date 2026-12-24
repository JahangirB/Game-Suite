package com.pippop.ui

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pippop.data.ApiException
import com.pippop.data.BattleBackend
import com.pippop.data.Difficulty
import com.pippop.data.GameKind
import com.pippop.data.Hello
import com.pippop.data.Reaction
import com.pippop.data.SentPuzzle
import com.pippop.data.SoloRecordStore
import com.pippop.data.nearby.LocalRoom
import com.pippop.data.parseRoom
import com.pippop.game.SoloGame
import com.pippop.game.SoloSave
import com.pippop.game.SoloStatus
import com.pippop.game.SudokuShape
import com.pippop.game.soloGame
import com.pippop.game.ships.Ship
import com.pippop.ui.screens.GameScreen
import com.pippop.ui.screens.SoloScreen
import com.pippop.ui.screens.SudokuGrid
import com.pippop.ui.screens.togetherLine
import com.pippop.ui.theme.PipPopTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A room of one Sudoku layout on the host's phone, for the screens and view models. */
internal object SudokuRooms {
    const val T0 = 1_000_000L

    fun sent(shape: SudokuShape): SentPuzzle = soloGame(shape).let { SentPuzzle(it.puzzle, shape.encode(it.solution), it.board.rules.marks) }

    /** Sam opened the game and set it up; Maya has joined. */
    fun lobby(shape: SudokuShape, mode: String = "race") =
        LocalRoom("LAY123", "Sam", null).apply {
            join("Maya", null, null, listOf("sudoku", LocalRoom.BIG_SUDOKU, LocalRoom.SUDOKU_OPENER, LocalRoom.SUDOKU_LAYOUTS))
            setOptions(LocalRoom.HOST, JSONObject().put("mode", mode).put("shape", shape.key).put("level", "easy"))
        }

    fun started(shape: SudokuShape, mode: String = "race") = lobby(shape, mode).apply {
        setReady(LocalRoom.GUEST, true, null, T0)
        setReady(LocalRoom.HOST, true, Difficulty.EASY, T0, sent(shape))
    }
}

/** A connection that only hands back what it is told to; [readyBig] throws [refusal]. */
private class FakeBackend(var refusal: Exception) : BattleBackend {
    var sentPuzzles = 0
    override val pushes: Flow<JSONObject>? = null
    override val connected = MutableStateFlow(true)
    override suspend fun readyBig(code: String, playerId: String, ready: Boolean, difficulty: Difficulty?, big: SentPuzzle?): JSONObject {
        sentPuzzles++
        throw refusal
    }
    private fun no(): Nothing = throw ApiException("Not in this test.")
    override suspend fun ping() = no()
    override suspend fun create(code: String, me: Hello, game: GameKind) = no()
    override suspend fun join(code: String, me: Hello, playerId: String?) = no()
    override suspend fun ready(code: String, playerId: String, ready: Boolean, difficulty: Difficulty?) = no()
    override suspend fun sync(code: String, playerId: String, board: String?, version: Int?) = no()
    override suspend fun emoji(code: String, playerId: String, reaction: Reaction) = no()
    override suspend fun readyShips(code: String, playerId: String, ready: Boolean, fleet: List<Ship>) = no()
    override suspend fun fire(code: String, playerId: String, x: Int, y: Int) = no()
    override suspend fun move(code: String, playerId: String, move: JSONObject) = no()
    override suspend fun readyNumbers(code: String, playerId: String, ready: Boolean, puzzle: JSONObject?) = no()
    override suspend fun readySlide(code: String, playerId: String, ready: Boolean, tiles: List<Int>?) = no()
    override suspend fun readyGrid(code: String, playerId: String, ready: Boolean, letters: String?) = no()
    override suspend fun hockeyScore(code: String, playerId: String, score: List<Int>) = no()
    override suspend fun setOptions(code: String, playerId: String, options: JSONObject) = no()
    override suspend fun guess(code: String, playerId: String, word: String, hard: Boolean) = no()
    override suspend fun stroke(code: String, playerId: String, stroke: JSONObject) = no()
    override suspend fun clearDrawing(code: String, playerId: String) = no()
    override suspend fun leave(code: String, playerId: String) = Unit
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi", application = Application::class)
class SudokuLayoutsScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val app = ApplicationProvider.getApplicationContext<Application>()

    private fun idleUntil(done: () -> Boolean) {
        val end = System.currentTimeMillis() + 60_000
        while (!done()) {
            check(System.currentTimeMillis() < end) { "Timed out" }
            Thread.sleep(10)
            shadowOf(Looper.getMainLooper()).idle()
        }
    }

    /** A game with every gap but the last one filled, and that one chosen. */
    private fun nearlyWon(game: SoloGame): SoloGame {
        val gaps = game.board.cells.indices.filter { !game.board.givens[it] }
        val filled = gaps.dropLast(1).fold(game) { g, i -> g.copy(board = g.board.place(i, g.solution[i])) }
        return filled.copy(selected = gaps.last())
    }

    /** The app opened on [saved], with its chosen square chosen again (a save doesn't keep it). */
    private fun solo(saved: SoloGame): SoloViewModel {
        app.getSharedPreferences("arcade_sudoku_solo", Context.MODE_PRIVATE).edit().putString("game", SoloSave.encode(saved)).commit()
        return SoloViewModel(app).also { it.resume(); it.select(saved.selected!!) }
    }

    /** Enters the last digit of a [nearlyWon] game. */
    private fun SoloViewModel.win(saved: SoloGame) = enter(saved.solution[saved.selected!!])

    @Test
    fun onlyClassicSetsABestTime() {
        val records = SoloRecordStore.get(app)
        for (shape in SudokuShape.entries.filter { it.phoneMade }) {
            val saved = nearlyWon(soloGame(shape))
            val vm = solo(saved)
            vm.win(saved)
            assertEquals(shape.key, SoloStatus.WON, vm.state.value.game!!.status)
            assertTrue(shape.key, records.records.value.isEmpty())
            assertNull(shape.key, records.broke.value)
        }
        val classic = SoloGame.new(Difficulty.EASY, com.pippop.game.Generator.generate(Difficulty.EASY.holes))
        val saved = nearlyWon(classic).copy(elapsedMs = 90_000)
        solo(saved).win(saved)
        assertFalse(records.records.value.isEmpty())
    }

    @Test
    fun aSecondTapOnNewPuzzleMakesNoSecondGame() {
        val vm = SoloViewModel(app)
        vm.startNew(Difficulty.BEGINNER, SudokuShape.DIAGONAL)
        assertTrue(vm.state.value.generating)
        vm.startNew(Difficulty.BEGINNER, SudokuShape.WINDOWS)
        idleUntil { !vm.state.value.generating }
        repeat(20) { Thread.sleep(10); shadowOf(Looper.getMainLooper()).idle() }
        assertEquals(SudokuShape.DIAGONAL, vm.state.value.game!!.shape)
        vm.pause()
    }

    @Test
    fun theHiddenWordIsSaidOnlyOnceItIsWon() {
        val start = soloGame(SudokuShape.WORD)
        val word = start.board.rules.word(start.solution)!!
        var state by mutableStateOf(SoloUiState(nearlyWon(start)))
        val vm = SoloViewModel(app)
        compose.mainClock.autoAdvance = false
        compose.setContent { PipPopTheme(darkTheme = false) { SoloScreen(state, vm, onHome = {}) } }
        fun said() = compose.onAllNodes(hasText(word, substring = true, ignoreCase = true), useUnmergedTree = true).fetchSemanticsNodes().size +
            compose.onAllNodes(hasContentDescription(word, substring = true, ignoreCase = true), useUnmergedTree = true).fetchSemanticsNodes().size
        fun show(game: SoloGame) {
            state = SoloUiState(game)
            compose.mainClock.advanceTimeBy(2000)
        }
        show(nearlyWon(start))
        assertEquals(0, said())
        show(start.copy(status = SoloStatus.LOST, mistakes = 3))
        assertEquals(0, said())
        val last = nearlyWon(start)
        show(last.enter(last.solution[last.selected!!]))
        compose.onNodeWithText("The word was \"$word\".").assertExists()
    }

    @Test
    fun emptySquaresAreSpokenAsEmpty() {
        val start = soloGame(SudokuShape.DIAGONAL)
        val gaps = start.board.cells.indices.count { start.board.cells[it] == 0 }
        compose.setContent { PipPopTheme(darkTheme = false) { SoloScreen(SoloUiState(start), SoloViewModel(app), onHome = {}) } }
        compose.onAllNodes(hasContentDescription("Empty")).fetchSemanticsNodes().let { assertEquals(gaps, it.size) }
    }

    @Test
    @Config(qualifiers = "w360dp-h780dp-xxhdpi")
    fun pencilNotesAreNeverCutOff() {
        var shape by mutableStateOf(SudokuShape.CLASSIC)
        compose.setContent {
            PipPopTheme(darkTheme = false) {
                // An empty square with all nine notes, on a small phone.
                val board = soloGame(shape).board
                val empty = board.cells.indices.first { board.cells[it] == 0 }
                SudokuGrid((1..9).fold(board) { b, d -> b.toggleNote(empty, d) }, emptySet(), null, hidden = false, solution = null, onSelect = {})
            }
        }
        for (next in SudokuShape.entries.filter { !it.joined }) {
            shape = next
            compose.waitForIdle()
            val cut = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes()
                .flatMap { node -> mutableListOf<TextLayoutResult>().also { node.config[SemanticsActions.GetTextLayoutResult].action!!(it) } }
                .count { it.didOverflowHeight }
            assertEquals(next.key, 0, cut)
        }
    }

    @Test
    fun theCountdownSaysWhatIsShared() {
        assertEquals("One board, three lives, with Maya", togetherLine(SudokuShape.CLASSIC, LocalRoom.COOP_LIVES, "Maya"))
        assertEquals("One board, three lives, with Maya", togetherLine(SudokuShape.JIGSAW, LocalRoom.COOP_LIVES, "Maya"))
        assertEquals("4 joined grids, five lives, with Maya & Priya", togetherLine(SudokuShape.BUTTERFLY, LocalRoom.COOP_LIVES_BIG, "Maya & Priya"))
    }

    @Test
    fun theRulesFitTheLayout() {
        fun said(shape: SudokuShape) = com.pippop.ui.art.sudokuRules(shape).associate { it.title to it.body }
        assertEquals("Fill every row, column and piece with the digits 1 to 9, each exactly once.", said(SudokuShape.JIGSAW)["Goal"])
        assertEquals("Fill every row, column and 3 × 3 box with the nine letters, each exactly once.", said(SudokuShape.WORD)["Goal"])
        for (shape in SudokuShape.entries) {
            val points = said(shape)
            assertEquals(shape.key, shape.joined, "Big boards" in points && "Zoom" in points)
            assertTrue(shape.key, points.keys.containsAll(listOf("Goal", "Race", "Together", "Mistakes")))
            if (shape == SudokuShape.WORD) assertTrue(points.values.none { "digit" in it })
        }
    }

    private fun joined(room: LocalRoom, vm: BattleViewModel, backend: FakeBackend = FakeBackend(ApiException("No.")), change: (JSONObject) -> Unit = {}) {
        val now = room.startAt ?: SudokuRooms.T0
        vm.attach(backend, "p", room.view(LocalRoom.HOST, now).also(change))
    }

    @Test
    fun rejoiningAndANewRoundFollowTheRoomsShapeAndMarks() {
        val vm = BattleViewModel(app)
        val room = SudokuRooms.started(SudokuShape.SUMS, "together")
        val c = SudokuRooms.sent(SudokuShape.SUMS)
        val gap = c.puzzle.indexOf('0')
        assertTrue(room.coopPlace(LocalRoom.GUEST, gap, c.solution[gap] - '0', room.startAt!!))
        joined(room, vm)
        var board = vm.state.value.board!!
        assertEquals(c.marks, board.rules.marks)
        assertEquals(c.solution[gap] - '0', board.cells[gap])

        val next = SudokuRooms.started(SudokuShape.JIGSAW)
        joined(next, vm) { it.put("round", 2) }
        board = vm.state.value.board!!
        assertEquals(SudokuShape.JIGSAW, board.shape)
        assertEquals(SudokuRooms.sent(SudokuShape.JIGSAW).marks, board.rules.marks)
    }

    @Test
    fun aPuzzleFromANewerServerAsksForAnUpdate() {
        val vm = BattleViewModel(app)
        for (change in listOf<(JSONObject) -> Unit>(
            { it.put("shape", "spiral") },
            { it.put("marks", "something new") },
            { it.put("puzzle", "0".repeat(100)).put("shape", "spiral") },
        )) {
            joined(SudokuRooms.started(SudokuShape.JIGSAW), vm, change = change)
            assertTrue(vm.state.value.room!!.needsUpdate)
            assertNull(vm.state.value.board)
        }
        compose.setContent { PipPopTheme(darkTheme = false) { GameScreen(vm.state.value, vm, onLeave = {}) } }
        compose.onNodeWithText("This puzzle needs the latest Pip & Pop.").assertExists()
        for (shape in SudokuShape.entries.filter { it.phoneMade }) {
            val room = SudokuRooms.started(shape)
            assertFalse(shape.key, parseRoom(room.view(LocalRoom.GUEST, room.startAt!!)).needsUpdate)
        }
    }

    @Test
    fun aPuzzleThatCannotBeMadeOrIsRefusedLeavesTheButtonUsable() {
        for (failure in listOf(IllegalStateException("no puzzle"), ApiException("That puzzle doesn't fit."))) {
            val vm = BattleViewModel(app)
            val backend = FakeBackend(failure)
            joined(SudokuRooms.lobby(SudokuShape.DIAGONAL), vm, backend)
            repeat(2) { tap ->
                vm.readySudoku()
                idleUntil { backend.sentPuzzles == tap + 1 && !vm.state.value.room!!.me.ready }
                assertNotNull(vm.state.value.message)
                vm.dismissMessage()
            }
        }
    }
}
