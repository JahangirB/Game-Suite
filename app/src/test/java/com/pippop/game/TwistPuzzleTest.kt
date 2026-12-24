package com.pippop.game

import com.pippop.data.Difficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** The puzzle maker on the one-grid twists. */
class TwistPuzzleTest {
    @Test fun diagonal() = checkPuzzles(SudokuShape.DIAGONAL) { assertNull(it.marks) }
    @Test fun windows() = checkPuzzles(SudokuShape.WINDOWS) { assertNull(it.marks) }
    @Test fun rainbow() = checkPuzzles(SudokuShape.RAINBOW) { assertNull(it.marks) }
    @Test fun jigsaw() = checkPuzzles(SudokuShape.JIGSAW) { made ->
        val marks = made.marks!!
        // The same after a half turn, the pieces renumbered.
        for (i in 0 until 81) assertEquals(8 - (marks[i] - '0'), marks[80 - i] - '0')
    }

    @Test fun sums() {
        var checked = 0
        checkPuzzles(SudokuShape.SUMS) { made ->
            val rules = made.shape.rules(made.marks)
            assertTrue(rules.sums.all { it.cells.size in 1..5 })
            // The maker narrows by totals as it counts; a plain count of a few says the same.
            if (checked++ < 12) assertEquals(1, plainCount(rules, made.puzzle))
        }
    }

    @Test fun hiddenWord() = checkPuzzles(SudokuShape.WORD) { made ->
        val letters = made.marks!!
        val row = 36 until 45
        val word = row.map { letters[made.solution[it] - '1'] }.joinToString("")
        assertTrue(word, word in isograms)
        assertEquals(letters, word.toList().sorted().joinToString(""))
        assertTrue(word, row.count { made.puzzle[it] != '0' } <= 2)
    }

    @Test
    fun theSameSeedGivesTheSamePuzzle() {
        for (shape in SudokuShape.entries) {
            val (a, b) = List(2) { BigGenerator.generate(shape, Difficulty.HARD, Random(7), isograms) }
            assertEquals(shape.key, Triple(a.puzzle, a.solution, a.marks), Triple(b.puzzle, b.solution, b.marks))
        }
    }

    @Test
    fun sumsFillsMoreSquaresThanTheOthers() {
        assertEquals(listOf(40, 50, 58, 64, 68, 72), Difficulty.entries.map { BigGenerator.holes(SudokuShape.SUMS, it) })
        for (shape in SudokuShape.entries - SudokuShape.SUMS) {
            assertEquals(Difficulty.entries.map { it.holes }, Difficulty.entries.map { BigGenerator.holes(shape, it) })
        }
    }

    @Test
    fun aSoloGameKeepsTheMarks() {
        for (shape in listOf(SudokuShape.JIGSAW, SudokuShape.SUMS, SudokuShape.WORD)) {
            val made = BigGenerator.generate(shape, Difficulty.EASY, Random(3), isograms)
            assertNotNull(made.marks)
            val game = SoloGame.new(Difficulty.EASY, made)
            assertEquals(made.marks, game.board.rules.marks)
            assertEquals(made.marks, game.restart().board.rules.marks)
        }
    }

    /** Answers to [puzzle] up to two, by the board's peers and totals alone. */
    private fun plainCount(rules: SudokuRules, puzzle: String): Int {
        val grid = IntArray(81) { puzzle[it] - '0' }
        fun fits(i: Int, d: Int): Boolean {
            if (rules.peers[i].any { grid[it] == d }) return false
            val group = rules.sumOf(i)!!
            val sum = d + group.cells.sumOf { grid[it] }
            return if (group.cells.all { it == i || grid[it] != 0 }) sum == group.total else sum < group.total
        }
        fun count(): Int {
            var best = -1
            var digits = emptyList<Int>()
            for (i in 0 until 81) {
                if (grid[i] != 0) continue
                val can = (1..9).filter { fits(i, it) }
                if (best < 0 || can.size < digits.size) {
                    best = i
                    digits = can
                }
                if (can.size <= 1) break
            }
            if (best < 0) return 1
            var found = 0
            for (d in digits) {
                grid[best] = d
                found += count()
                grid[best] = 0
                if (found >= 2) break
            }
            return found
        }
        return count()
    }
}
