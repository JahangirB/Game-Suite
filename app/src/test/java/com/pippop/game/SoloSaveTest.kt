package com.pippop.game

import com.pippop.data.Difficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.random.Random

/** Saved games: version 3 carries the marks, and what older apps wrote still opens. */
class SoloSaveTest {
    private val words = java.io.File("src/main/assets/words/isograms.txt").readLines().filter { it.isNotBlank() }
    private val puzzle = "530070000600195000098000060800060003400803001700020006060000280000419005000080079"
    private val solution = "534678912672195348198342567859761423426853791713924856961537284287419635345286179"
    private val cells = "534970000600195000098000060800060003400803001700020006060000280000419005000080079"
    private val notes = "0,0,0,0,0,10,257,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0"

    /** A game in the middle: a right digit, a wrong one, a note, a hint and some time. */
    private fun midGame(shape: SudokuShape): SoloGame {
        var game = if (shape == SudokuShape.CLASSIC) SoloGame.new(Difficulty.EASY, Generator.generate(Difficulty.EASY.holes, Random(5)))
        else SoloGame.new(Difficulty.EASY, BigGenerator.generate(shape, Difficulty.EASY, Random(5), words))
        val gaps = game.board.cells.indices.filter { !game.board.givens[it] }
        game = game.select(gaps[0]).enter(game.solution[gaps[0]])
        game = game.select(gaps[1]).enter(game.solution[gaps[1]] % 9 + 1)
        game = game.select(gaps[2]).toggleNotesMode().enter(1).enter(9).toggleNotesMode()
        return game.select(gaps[3]).hint().tick(65_000)
    }

    private fun assertSameGame(expected: SoloGame, actual: SoloGame?) {
        assertNotNull(actual)
        actual!!
        assertEquals(expected.shape, actual.shape)
        assertEquals(expected.difficulty, actual.difficulty)
        assertEquals(expected.puzzle, actual.puzzle)
        assertEquals(expected.solution, actual.solution)
        assertEquals(expected.board.cells, actual.board.cells)
        assertEquals(expected.board.notes, actual.board.notes)
        assertEquals(expected.board.givens, actual.board.givens)
        assertEquals(expected.board.rules, actual.board.rules)
        assertEquals(expected.mistakes, actual.mistakes)
        assertEquals(expected.hintsLeft, actual.hintsLeft)
        assertEquals(expected.elapsedMs, actual.elapsedMs)
        assertEquals(SoloStatus.PAUSED, actual.status)
    }

    @Test
    fun everyLayoutRoundTripsMidGame() {
        for (shape in SudokuShape.entries) {
            val game = midGame(shape)
            assertEquals(shape.key, 1, game.mistakes)
            val text = SoloSave.encode(game)
            assertEquals(shape.key, 11, text.split("|").size)
            assertSameGame(game, SoloSave.decode(text))
        }
    }

    private fun assertTheOldGame(game: SoloGame?) {
        assertNotNull(game)
        game!!
        assertEquals(SudokuShape.CLASSIC, game.shape)
        assertNull(game.board.rules.marks)
        assertEquals(Difficulty.EASY, game.difficulty)
        assertEquals(puzzle, game.puzzle)
        assertEquals(Sudoku.parse(solution), game.solution)
        assertEquals(Sudoku.parse(cells), game.board.cells)
        assertEquals(notes.split(",").map { it.toInt() }, game.board.notes)
        assertEquals(65_000, game.elapsedMs)
        assertEquals(1, game.mistakes)
        assertEquals(2, game.hintsLeft)
    }

    @Test
    fun versionOneStillOpens() = assertTheOldGame(
        SoloSave.decode(
            "v1|easy|530070000600195000098000060800060003400803001700020006060000280000419005000080079|" +
                "534678912672195348198342567859761423426853791713924856961537284287419635345286179|" +
                "534970000600195000098000060800060003400803001700020006060000280000419005000080079|" +
                "0,0,0,0,0,10,257,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0|65000|1|2",
        ),
    )

    @Test
    fun versionTwoStillOpens() = assertTheOldGame(
        SoloSave.decode(
            "v2|easy|530070000600195000098000060800060003400803001700020006060000280000419005000080079|" +
                "534678912672195348198342567859761423426853791713924856961537284287419635345286179|" +
                "534970000600195000098000060800060003400803001700020006060000280000419005000080079|" +
                "0,0,0,0,0,10,257,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0|65000|1|2|classic",
        ),
    )

    @Test
    fun aSaveThatDoesNotHoldTogetherIsDropped() {
        fun broken(shape: SudokuShape, part: Int, change: (String) -> String) {
            val parts = SoloSave.encode(midGame(shape)).split("|").toMutableList()
            parts[part] = change(parts[part])
            assertNull("${shape.key} part $part ${parts[part]}", SoloSave.decode(parts.joinToString("|")))
        }
        // Marks that don't fit the layout, or are missing.
        broken(SudokuShape.JIGSAW, 10) { "" }
        broken(SudokuShape.JIGSAW, 10) { it.reversed().drop(1) }
        broken(SudokuShape.SUMS, 10) { it.substringBeforeLast(",") }
        broken(SudokuShape.WORD, 10) { "" }
        broken(SudokuShape.CLASSIC, 10) { "ABCDEFGHI" }
        // A puzzle that is no longer the answer's, the board's or the layout's.
        for (shape in listOf(SudokuShape.CLASSIC, SudokuShape.TWIN, SudokuShape.DIAGONAL)) {
            broken(shape, 2) { text -> text.indexOfFirst { it in '1'..'9' }.let { text.replaceRange(it, it + 1, "${(text[it] - '0') % 9 + 1}") } }
            broken(shape, 3) { it.replace('1', '2') }
        }
        broken(SudokuShape.DIAGONAL, 9) { "hexagon" }
        // Sums totals that are another puzzle's.
        broken(SudokuShape.SUMS, 10) { it.substringBefore(':') + ":" + it.substringAfter(':').split(",").reversed().joinToString(",") }
    }
}
