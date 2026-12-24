package com.pippop.game

import com.pippop.data.Difficulty
import kotlin.random.Random

/**
 * Puzzles for the phone-made layouts ([SudokuShape]), with exactly one solution over the whole
 * board. Made on the phone that opens the game (and for solo), as Number Cross puzzles are. The
 * same seed gives the same puzzle. How Jigsaw and Sums are made follows
 * docs/proposals/sudoku-layouts/reference.mjs.
 */
object BigGenerator {
    /** [marks] is what the puzzle carries besides its numbers (see [SudokuRules.checkMarks]); null when none. */
    class Result(val shape: SudokuShape, val puzzle: String, val solution: String, val marks: String? = null)

    /** Squares to fill, out of 81: the level's own number, but more for Sums, whose totals help. */
    fun holes(shape: SudokuShape, level: Difficulty) = if (shape == SudokuShape.SUMS) SUMS_HOLES[level.ordinal] else level.holes

    /** A puzzle of [level]. Hidden word takes one of [words] (nine different capital letters each). */
    fun generate(shape: SudokuShape, level: Difficulty, random: Random = Random.Default, words: List<String> = emptyList()): Result =
        generate(shape, holes(shape, level), random, words)

    /**
     * A random full board, then cells taken out in random order wherever the board keeps one
     * solution, until the share of [holes] in 81 is reached (or no more can go). A one-grid twist
     * that gets stuck short of it starts again with another board, and after [BOARDS] of them takes
     * the one with the most squares to fill.
     */
    fun generate(shape: SudokuShape, holes: Int, random: Random = Random.Default, words: List<String> = emptyList()): Result {
        val target = shape.playable * holes / 81
        val word = if (shape == SudokuShape.WORD) words.random(random) else null
        val boards = if (shape.phoneMade && !shape.joined) BOARDS else 1
        var best: Result? = null
        var most = -1
        for (n in 0 until boards) {
            val solver = when (shape) {
                SudokuShape.JIGSAW -> jigsawBoard(random)
                SudokuShape.SUMS -> sumsBoard(random)
                else -> fullBoard(shape, random)
            }
            if (word != null) spell(solver, word)
            val solution = shape.encode(solver.grid.toList())
            var order = (0 until shape.cells).filter { shape.onBoard(it) }.shuffled(random)
            if (word != null) {
                // Seven squares of the word's row go first (any of one row can), so at most two of its letters are given.
                val first = MIDDLE_ROW.shuffled(random).take(7)
                order = first + order.filter { it !in first }
            }
            val budget = when {
                shape in FULL_BUDGET -> BUDGET
                shape.joined -> NEW_JOINED_BUDGET
                else -> HARD_BUDGET
            }
            var removed = 0
            for (i in order) {
                if (removed >= target) break
                val digit = solver.grid[i]
                solver.unset(i)
                if (solver.count(2, budget) == 1) removed++ else solver.set(i, digit)
            }
            if (removed > most) {
                most = removed
                val marks = if (word != null) word.toList().sorted().joinToString("") else solver.rules.marks
                best = Result(shape, shape.encode(solver.grid.toList()), solution, marks)
            }
            if (removed >= target) break
        }
        return best!!
    }

    private fun fullBoard(shape: SudokuShape, random: Random): Solver {
        val solver = Solver(shape.rules())
        while (!solver.fill(random)) solver.clear()
        return solver
    }

    /** Some sets of pieces take very long to fill, so give up early, twice, and cut new pieces. */
    private fun jigsawBoard(random: Random): Solver {
        while (true) {
            val solver = Solver(SudokuShape.JIGSAW.rules(pieces(random)))
            repeat(2) { if (solver.fill(random, JIGSAW_FILL)) return solver }
        }
    }

    /**
     * Nine pieces of nine joined squares, as Jigsaw marks: start from the boxes and swap squares
     * across borders, keeping the board the same after a half turn.
     */
    private fun pieces(random: Random): String {
        var of = IntArray(81) { Sudoku.box(it) }
        var swaps = 0
        var tries = 0
        while (swaps < 26 && tries++ < 20_000) {
            val a = random.nextInt(81)
            val g = of[a]
            val h = SudokuRules.beside(a).map { of[it] }.filter { it != g }.randomOrNull(random) ?: continue
            val b = (0 until 81).filter { i -> of[i] == h && i != a && SudokuRules.beside(i).any { of[it] == g } }.randomOrNull(random) ?: continue
            val next = of.copyOf()
            next[a] = h
            next[b] = g
            if (80 - a != b) {
                next[80 - a] = 8 - h
                next[80 - b] = 8 - g
            }
            val whole = (0 until 9).all { p -> (0 until 81).filter { next[it] == p }.let { it.size == 9 && SudokuRules.joined(it) } }
            if (whole && (0 until 81).all { next[80 - it] == 8 - next[it] }) {
                of = next
                swaps++
            }
        }
        return of.joinToString("")
    }

    /** A full board with its Sums groups cut. */
    private fun sumsBoard(random: Random): Solver {
        val digits = fullBoard(SudokuShape.SUMS, random).grid
        val solver = Solver(SudokuShape.SUMS.rules(groups(digits, random)))
        digits.forEachIndexed { i, d -> solver.set(i, d) }
        return solver
    }

    /**
     * Sums marks for the full board [digits]: groups of 2 to 4 joined squares (5 when a lone square
     * joins one) with no repeated number, and their totals.
     */
    private fun groups(digits: IntArray, random: Random): String {
        val of = IntArray(81) { -1 }
        val groups = ArrayList<MutableList<Int>>()
        fun fits(group: List<Int>, i: Int) = group.none { digits[it] == digits[i] }
        for (i in (0 until 81).shuffled(random)) {
            if (of[i] >= 0) continue
            val group = mutableListOf(i)
            val want = 2 + random.nextInt(3)
            of[i] = groups.size
            while (group.size < want) {
                val next = group.flatMap { SudokuRules.beside(it) }.filter { of[it] < 0 && fits(group, it) }.randomOrNull(random) ?: break
                of[next] = groups.size
                group += next
            }
            groups += group
        }
        for ((g, group) in groups.withIndex()) {
            if (group.size != 1) continue
            val i = group[0]
            val into = SudokuRules.beside(i).map { of[it] }.firstOrNull { it != g && groups[it].size < 5 && fits(groups[it], i) } ?: continue
            groups[into] += i
            of[i] = into
            group.clear()
        }
        // Letters and totals go in the order the groups' first squares are read.
        val order = of.distinct()
        val letters = String(CharArray(81) { SudokuRules.GROUP_LETTERS[order.indexOf(of[it])] })
        return letters + ":" + order.joinToString(",") { g -> groups[g].sumOf { digits[it] }.toString() }
    }

    /** Swaps a full board's digits round so the middle row spells [word], its letters in A to Z order standing for 1 to 9. */
    private fun spell(solver: Solver, word: String) {
        val letters = word.toList().sorted()
        val digit = IntArray(10)
        MIDDLE_ROW.forEachIndexed { k, i -> digit[solver.grid[i]] = letters.indexOf(word[k]) + 1 }
        val swapped = IntArray(81) { digit[solver.grid[it]] }
        solver.clear()
        swapped.forEachIndexed { i, d -> solver.set(i, d) }
    }

    /** Number of solutions of [board] (text of [shape]), up to [limit]. */
    fun countSolutions(shape: SudokuShape, board: String, limit: Int = 2, marks: String? = null): Int {
        val s = Solver(shape.rules(marks))
        shape.parse(board).forEachIndexed { i, d -> if (d != 0) s.set(i, d) }
        return s.count(limit, Int.MAX_VALUE)
    }

    /** How many steps one uniqueness check may take; past it the removal is simply not kept. */
    private const val BUDGET = 200_000

    /**
     * The same for the newer layouts, where a few hopeless checks would otherwise take far too long:
     * one grid with a twist, and joined grids, whose bigger boards make every step dearer.
     */
    private const val HARD_BUDGET = 20_000
    private const val NEW_JOINED_BUDGET = 2_000

    /** Today's five layouts, which keep the longer check. */
    private val FULL_BUDGET = setOf(SudokuShape.CLASSIC, SudokuShape.TWIN, SudokuShape.STAIRS, SudokuShape.CROSS, SudokuShape.WINDMILL)

    /** How many steps one try at filling a board may take, and Jigsaw's much earlier give-up. */
    private const val FILL = 20_000
    private const val JIGSAW_FILL = 1_500

    /** How many boards a one-grid twist tries for the wanted number of squares to fill. */
    private const val BOARDS = 20

    private val SUMS_HOLES = intArrayOf(40, 50, 58, 64, 68, 72)
    private val MIDDLE_ROW = (36..44).toList()

    private class Solver(val rules: SudokuRules) {
        private val shape = rules.shape
        val grid = IntArray(shape.cells)
        private val used = IntArray(rules.units.size)
        // Sums: each square's group, and for each group the numbers in it, what's left of its total and its empty squares.
        private val groupOf = IntArray(shape.cells) { -1 }.also { of -> rules.sums.forEachIndexed { g, group -> group.cells.forEach { of[it] = g } } }
        private val taken = IntArray(rules.sums.size)
        private val left = IntArray(rules.sums.size) { rules.sums[it].total }
        private val empty = IntArray(rules.sums.size) { rules.sums[it].cells.size }
        private val open = (0 until shape.cells).filter { shape.onBoard(it) }.toIntArray()
        private var steps = 0

        fun clear() {
            grid.fill(0)
            used.fill(0)
            rules.sums.forEachIndexed { g, group ->
                taken[g] = 0
                left[g] = group.total
                empty[g] = group.cells.size
            }
        }

        fun set(i: Int, d: Int) {
            grid[i] = d
            for (u in rules.unitsOf[i]) used[u] = used[u] or (1 shl d)
            val g = groupOf[i]
            if (g >= 0) {
                taken[g] = taken[g] or (1 shl d)
                left[g] -= d
                empty[g]--
            }
        }

        fun unset(i: Int) {
            val bit = (1 shl grid[i]).inv()
            for (u in rules.unitsOf[i]) used[u] = used[u] and bit
            val g = groupOf[i]
            if (g >= 0) {
                taken[g] = taken[g] and bit
                left[g] += grid[i]
                empty[g]++
            }
            grid[i] = 0
        }

        private fun candidates(i: Int): Int {
            var u = 0
            for (k in rules.unitsOf[i]) u = u or used[k]
            val g = groupOf[i]
            return if (g < 0) ALL and u.inv() else ALL and u.inv() and inGroup(g)
        }

        /** The numbers group [g]'s total still allows, going by the least and most its other empty squares can add. */
        private fun inGroup(g: Int): Int {
            val free = ALL and taken[g].inv()
            var least = 0
            var most = 0
            var low = free
            var high = free
            repeat(empty[g] - 1) {
                if (low == 0) return 0
                least += Integer.numberOfTrailingZeros(low)
                low = low and (low - 1)
                val top = Integer.highestOneBit(high)
                most += Integer.numberOfTrailingZeros(top)
                high = high xor top
            }
            val from = maxOf(1, left[g] - most)
            val to = minOf(9, left[g] - least)
            return if (from > to) 0 else free and ((2 shl to) - 1) and ((1 shl from) - 1).inv()
        }

        /** The empty cell with the fewest candidates (-1: none left), and its candidates. */
        private fun pick(): Long {
            var best = -1
            var bestMask = 0
            var bestCount = 10
            for (i in open) {
                if (grid[i] != 0) continue
                val m = candidates(i)
                val n = Integer.bitCount(m)
                if (n < bestCount) {
                    best = i
                    bestMask = m
                    bestCount = n
                    if (n <= 1) break
                }
            }
            return (best.toLong() shl 32) or (bestMask.toLong() and 0xffffffffL)
        }

        /** Fills the board at random; false after too much backtracking (start again). */
        fun fill(random: Random, budget: Int = FILL): Boolean {
            steps = 0
            return fillFrom(random, budget)
        }

        private fun fillFrom(random: Random, budget: Int): Boolean {
            if (++steps > budget) return false
            val p = pick()
            val i = (p shr 32).toInt()
            if (i < 0) return true
            val mask = p.toInt()
            for (d in (1..9).filter { mask and (1 shl it) != 0 }.shuffled(random)) {
                set(i, d)
                if (fillFrom(random, budget)) return true
                unset(i)
                if (steps > budget) return false
            }
            return false
        }

        /** Solutions up to [limit]; a check that runs past [budget] steps counts as "more than one". */
        fun count(limit: Int, budget: Int): Int {
            steps = 0
            val n = countFrom(limit, budget)
            return if (steps > budget) limit else n
        }

        private fun countFrom(limit: Int, budget: Int): Int {
            if (++steps > budget) return limit
            val p = pick()
            val i = (p shr 32).toInt()
            if (i < 0) return 1
            var mask = p.toInt()
            var found = 0
            while (mask != 0) {
                val d = Integer.numberOfTrailingZeros(mask)
                mask = mask and (mask - 1)
                set(i, d)
                found += countFrom(limit - found, budget)
                unset(i)
                if (found >= limit) break
            }
            return found
        }
    }

    private const val ALL = 0b1111111110
}
