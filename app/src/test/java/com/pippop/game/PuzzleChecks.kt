package com.pippop.game

import com.pippop.data.Difficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import kotlin.random.Random

/** Hidden word's list, as the app has it. */
val isograms by lazy { java.io.File("src/main/assets/words/isograms.txt").readLines().filter { it.isNotBlank() } }

/** Makes [PUZZLES] seeded puzzles of [shape], the levels in turn, checks each, and prints the Master times. */
fun checkPuzzles(shape: SudokuShape, also: (BigGenerator.Result) -> Unit = {}) {
    val master = ArrayList<Long>()
    for (n in 0 until PUZZLES) {
        val level = Difficulty.entries[n % Difficulty.entries.size]
        val name = "${shape.key} ${level.key} seed $n"
        val start = System.nanoTime()
        val made = BigGenerator.generate(shape, level, Random(n), isograms)
        val ms = (System.nanoTime() - start) / 1_000_000
        if (level == Difficulty.MASTER) master += ms
        assertTrue("$name took $ms ms", ms < 2000)
        assertNull(name, shape.check(made.puzzle, made.solution, made.marks))
        assertEquals(name, 1, BigGenerator.countSolutions(shape, made.puzzle, marks = made.marks))
        assertEquals(name, shape.playable * BigGenerator.holes(shape, level) / 81, made.puzzle.count { it == '0' })
        also(made)
    }
    master.sort()
    println("${shape.key} master: n=${master.size} median=${master[master.size / 2]} ms, worst=${master.last()} ms")
}

private const val PUZZLES = 200
