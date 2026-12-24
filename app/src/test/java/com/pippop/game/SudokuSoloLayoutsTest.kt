package com.pippop.game

import com.pippop.data.Difficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A new game on [shape]: the shared cases' good puzzle, or a fresh one for the layouts they leave
 * out (Classic and the first joined ones).
 */
internal fun soloGame(shape: SudokuShape): SoloGame = when {
    shape == SudokuShape.CLASSIC -> SoloGame.new(Difficulty.EASY, Generator.generate(Difficulty.EASY.holes))
    SudokuCases.all.any { it.getString("shape") == shape.key && it.isNull("error") } -> SudokuCases.good(shape.key).let {
        SoloGame.new(Difficulty.EASY, BigGenerator.Result(shape, it.getString("puzzle"), it.getString("solution"), SudokuCases.text(it, "marks")))
    }
    else -> SoloGame.new(Difficulty.BEGINNER, BigGenerator.generate(shape, Difficulty.BEGINNER))
}

/** A whole solo game on every one of the sixteen layouts. */
class SudokuSoloLayoutsTest {
    private fun SoloGame.at(index: Int) = if (selected == index) this else select(index)

    private fun SoloGame.gaps() = board.cells.indices.filter { !board.givens[it] && board.cells[it] == 0 }

    /** A digit for [index] that is not the answer. */
    private fun SoloGame.wrongDigit(index: Int) = (1..9).first { it != solution[index] }

    private fun SoloGame.filled() = gaps().fold(this) { g, i -> g.at(i).enter(g.solution[i]) }

    @Test
    fun everyLayoutPlaysFromStartToWin() {
        for (shape in SudokuShape.entries) {
            val start = soloGame(shape)
            val rules = start.board.rules
            val name = shape.key
            val (first, second) = start.gaps()

            // A note goes when a peer takes that digit, and only peers lose it.
            val digit = start.solution[first]
            val peer = start.gaps().first { it in rules.peers[first] }
            var game = start.toggleNotesMode().at(peer).enter(digit).toggleNotesMode()
            assertEquals(name, listOf(digit), game.board.noteDigits(peer))
            game = game.at(first).enter(digit)
            assertTrue(name, game.board.noteDigits(peer).isEmpty())
            assertEquals(name, 0, game.mistakes)

            game = game.at(second).enter(game.wrongDigit(second))
            assertEquals(name, 1, game.mistakes)
            assertEquals(name, setOf(second), game.wrongCells)
            game = game.enter(0)
            assertEquals(name, 0, game.board.cells[second])
            assertEquals(name, game.wrongDigit(second), game.undo().board.cells[second])

            // The long press and "fill all" never pencil in a digit a peer has: a group's too, on Sums.
            val pressed = game.fillNotes(second)
            val all = game.fillNotes(null)
            for (i in all.gaps()) {
                val taken = rules.peers[i].map { all.board.cells[it] }.toSet()
                assertTrue(name, all.board.noteDigits(i).none { it in taken })
                assertTrue(name, all.solution[i] in all.board.noteDigits(i))
            }
            assertEquals(name, all.board.notes[second], pressed.board.notes[second])
            for (i in game.board.cells.indices.filter { !shape.onBoard(it) }) assertEquals(name, 0, all.board.notes[i])

            val hinted = game.at(second).hint()
            assertEquals(name, game.solution[second], hinted.board.cells[second])

            val paused = hinted.tick(3000).pause()
            assertEquals(name, paused, paused.tick(1000).hint())
            val reopened = SoloSave.decode(SoloSave.encode(paused))!!
            assertEquals(name, paused.board.cells, reopened.board.cells)
            assertEquals(name, paused.board.notes, reopened.board.notes)
            assertEquals(name, rules, reopened.board.rules)
            assertEquals(name, paused.solution, reopened.solution)
            assertEquals(name, SoloStatus.PAUSED, reopened.status)

            val won = reopened.resume().filled()
            assertEquals(name, SoloStatus.WON, won.status)
            assertTrue(name, won.board.conflicts().isEmpty())
            // Every unit the layout has (diagonals, windows, pieces…) ends full, so each one sweeps.
            assertTrue(name, rules.units.all { u -> u.all { won.board.cells[it] != 0 } })

            // Hints alone finish a puzzle too, picking only squares on the board.
            var lost = start
            val at = lost.gaps().first()
            repeat(lost.maxMistakes) { lost = lost.at(at).enter(lost.wrongDigit(at)).enter(0) }
            assertEquals(name, SoloStatus.LOST, lost.status)
            val again = lost.restart()
            assertEquals(name, start.puzzle, again.puzzle)
            assertEquals(name, start.board.rules.marks, again.board.rules.marks)
            assertEquals(name, start.board.cells, again.board.cells)
            assertEquals(name, shape, again.shape)
        }
    }

    @Test
    fun theHintPickerFindsOnlySquaresToFill() {
        for (shape in SudokuShape.entries) {
            var game = soloGame(shape)
            repeat(game.hintsLeft) {
                val before = game.board.cells
                game = game.copy(selected = null).hint()
                val changed = before.indices.single { before[it] != game.board.cells[it] }
                assertTrue(shape.key, shape.onBoard(changed))
            }
            assertFalse(shape.key, game.board.cells.indices.any { !shape.onBoard(it) && game.board.cells[it] != 0 })
        }
    }

    @Test
    fun aHiddenWordSpellsItsWordAndNoOtherLayoutHasOne() {
        for (shape in SudokuShape.entries) {
            val game = soloGame(shape)
            val word = game.board.rules.word(game.solution)
            if (shape != SudokuShape.WORD) assertNull(shape.key, word)
            else {
                val letters = SudokuCases.text(SudokuCases.good("word"), "marks")!!
                assertEquals((36..44).joinToString("") { letters[game.solution[it] - 1].toString() }, word!!.uppercase())
                assertEquals(word.lowercase().replaceFirstChar(Char::uppercase), word)
            }
        }
    }
}
