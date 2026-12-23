package com.pippop.game

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SudokuLayoutsTest {
    private val badMarks = "The puzzle\u2019s marks don\u2019t fit the board."
    private val breaks = "The puzzle\u2019s answer breaks the rules."

    // One Jigsaw and one Sums puzzle from docs/proposals/sudoku-layouts/reference.mjs.
    private val pieces = "000111222000111255300412255330411225364444425366774855336674885336777888666777888"
    private val jigsawAnswer = "912845763586297431473962158824613597647351289139574826395728614758136942261489375"
    private val jigsawPuzzle = "010000700086097401073000000804003000607301000139570820300708014708030000000400370"
    private val sumsMarks = "AABBCCCDDAEBBFFCGHAEEEIIGGHJJJKKKLMHNOOPPKLMHNOOPQQMMRNSTTQUURRSSTVWXUURYYYVWXUZZ" +
        ":18,23,21,6,19,8,20,14,10,17,24,14,25,12,20,10,19,21,13,16,18,9,4,9,21,14"
    private val sumsAnswer = "392648715168753294547291386719825643254369871683174952421986537836517429975432168"
    private val sumsPuzzle = "390048700008003090540090000000000000000060070000000000020980007030000420070030100"

    /** A good Classic board that, being random, breaks every twist's own rule. */
    private val classic = BigGenerator.generate(SudokuShape.CLASSIC, 40, Random(11))

    @Test
    fun squaresAndUnitsPerLayout() {
        // key to (squares, groups of nine, size)
        val expected = mapOf(
            "classic" to Triple(81, 27, 9), "twin" to Triple(153, 53, 15), "stairs" to Triple(225, 79, 21),
            "cross" to Triple(369, 131, 21), "windmill" to Triple(333, 127, 21),
            "butterfly" to Triple(144, 64, 12), "fan" to Triple(171, 73, 15), "heart" to Triple(189, 72, 15),
            "smile" to Triple(261, 98, 21), "ring" to Triple(288, 104, 21),
            "diagonal" to Triple(81, 29, 9), "windows" to Triple(81, 31, 9), "rainbow" to Triple(81, 36, 9),
            "jigsaw" to Triple(81, 27, 9), "sums" to Triple(81, 27, 9), "word" to Triple(81, 27, 9),
        )
        assertEquals(expected.keys, SudokuShape.entries.map { it.key }.toSet())
        for (shape in SudokuShape.entries) {
            val rules = shape.rules(if (shape == SudokuShape.JIGSAW) pieces else null)
            val (squares, units, size) = expected.getValue(shape.key)
            assertEquals(shape.key, squares, shape.playable)
            assertEquals(shape.key, units, rules.units.size)
            assertEquals(shape.key, size, shape.size)
            assertTrue(shape.key, rules.units.all { u -> u.size == 9 && u.all(shape::onBoard) })
            assertEquals(shape.key, units, rules.units.map { it.sorted() }.toSet().size)
            assertEquals(shape.key, shape.grids.size > 1, shape.joined)
            assertEquals(shape.key, shape != SudokuShape.CLASSIC, shape.phoneMade)
            assertEquals(shape, SudokuShape.from(shape.key))
        }
        // Smile has three empty rows above and below.
        val smile = SudokuShape.SMILE
        for (r in listOf(0, 1, 2, 18, 19, 20)) assertTrue((0 until 21).none { smile.onBoard(r * 21 + it) })
    }

    @Test
    fun todaysFiveAreStillTheOnesOffered() {
        assertEquals(listOf("classic", "twin", "stairs", "cross", "windmill"), SudokuShape.offered.map { it.key })
        assertEquals("Unknown board shape.", SudokuShape.CLASSIC.check(classic.puzzle, classic.solution))
        assertEquals(20, SudokuShape.CLASSIC.rules().peers[40].size)
        // The one cached instance, and Classic clashes as it always did.
        assertTrue(SudokuShape.TWIN.rules() === SudokuShape.TWIN.rules(""))
        val cells = Sudoku.parse(classic.puzzle).toMutableList()
        val empty = cells.indexOf(0)
        cells[empty] = cells[(empty / 9) * 9 + (0 until 9).first { cells[(empty / 9) * 9 + it] != 0 }]
        assertEquals(Sudoku.conflicts(cells), SudokuShape.CLASSIC.rules().conflicts(cells))
    }

    @Test
    fun joinedGridsPassAFullBoardAndCatchABrokenOne() {
        for (shape in listOf(SudokuShape.BUTTERFLY, SudokuShape.FAN, SudokuShape.HEART, SudokuShape.SMILE, SudokuShape.RING)) {
            val made = BigGenerator.generate(shape, 30, Random(shape.ordinal))
            assertNull(shape.key, shape.check(made.puzzle, made.solution))
            assertEquals(shape.key, 1, BigGenerator.countSolutions(shape, made.puzzle))
            assertNotNull(shape.key, shape.check(made.puzzle, broken(shape, made.solution)))
            assertEquals(made.puzzle, shape.encode(BoardState.fromPuzzle(made.puzzle, shape).cells))
        }
    }

    @Test
    fun diagonalWindowsAndRainbowAddTheirOwnGroups() {
        for (shape in listOf(SudokuShape.DIAGONAL, SudokuShape.WINDOWS, SudokuShape.RAINBOW)) {
            val made = BigGenerator.generate(shape, 40, Random(shape.ordinal))
            assertNull(shape.key, shape.check(made.puzzle, made.solution))
            assertNotNull(shape.key, shape.check(made.puzzle, broken(shape, made.solution)))
            // Good Sudoku, but not by the twist's rule.
            assertTrue(SudokuShape.CLASSIC.rules().conflicts(shape.parse(classic.solution)).isEmpty())
            assertEquals(shape.key, breaks, shape.check(classic.puzzle, classic.solution))
        }
        // What each extra group is, checked square by square.
        fun peers(shape: SudokuShape, a: Int, b: Int) = b in shape.rules().peers[a]
        assertTrue(peers(SudokuShape.DIAGONAL, 0, 80))
        assertTrue(peers(SudokuShape.DIAGONAL, 8, 72))
        assertTrue(peers(SudokuShape.WINDOWS, 1 * 9 + 1, 3 * 9 + 3))
        assertTrue(peers(SudokuShape.WINDOWS, 5 * 9 + 5, 7 * 9 + 7))
        assertTrue(peers(SudokuShape.RAINBOW, 0, 3 * 9 + 3))
        assertTrue(peers(SudokuShape.RAINBOW, 2 * 9 + 1, 8 * 9 + 7))
        for (i in listOf(80, 3 * 9 + 3)) assertTrue(!peers(SudokuShape.CLASSIC, 0, i))
    }

    @Test
    fun jigsawUsesItsPiecesInsteadOfTheBoxes() {
        val shape = SudokuShape.JIGSAW
        assertNull(shape.check(jigsawPuzzle, jigsawAnswer, pieces))
        // The answer repeats numbers inside the boxes, which Jigsaw does not mind.
        assertTrue(SudokuShape.CLASSIC.rules().conflicts(shape.parse(jigsawAnswer)).isNotEmpty())
        assertEquals(breaks, shape.check(classic.puzzle, classic.solution, pieces))
        val rules = shape.rules(pieces)
        assertEquals(3, rules.pieceOf(2 * 9))
        assertEquals(-1, SudokuShape.CLASSIC.rules().pieceOf(0))
        assertEquals(badMarks, shape.check(jigsawPuzzle, jigsawAnswer))
        assertTrue(BoardState.fromPuzzle(jigsawPuzzle, shape, pieces).rules == rules)
    }

    @Test
    fun sumsClashOnARepeatAndAWrongFullTotal() {
        val shape = SudokuShape.SUMS
        assertNull(shape.check(sumsPuzzle, sumsAnswer, sumsMarks))
        val rules = shape.rules(sumsMarks)
        val answer = shape.parse(sumsAnswer)
        assertEquals(26, rules.sums.size)
        assertTrue(rules.conflicts(answer).isEmpty())
        assertEquals(breaks, shape.check(classic.puzzle, classic.solution, sumsMarks))

        // Group A is squares 0, 1, 9 and 18: its squares are peers, even across boxes and lines.
        val a = rules.sumOf(0)!!
        assertArrayEquals(intArrayOf(0, 1, 9, 18), a.cells)
        assertEquals(18, a.total)
        for (g in rules.sums) for (i in g.cells) assertTrue(g.cells.all { it == i || it in rules.peers[i] })

        // Unfinished, a wrong total is no clash yet; full, every square of the group clashes.
        val cells = MutableList(81) { 0 }
        cells[0] = 9
        cells[1] = 8
        cells[9] = 7
        assertTrue(rules.conflicts(cells).isEmpty())
        cells[18] = 6
        assertEquals(setOf(0, 1, 9, 18), rules.conflicts(cells))

        // A repeat inside a group that is no row, column or box repeat.
        val group = rules.sums.first { g -> g.cells.any { i -> g.cells.any { j -> i != j && j !in SudokuShape.CLASSIC.rules().peers[i] } } }
        val (i, j) = group.cells.flatMap { x -> group.cells.map { x to it } }.first { (x, y) -> x != y && y !in SudokuShape.CLASSIC.rules().peers[x] }
        val two = MutableList(81) { 0 }
        two[i] = 1
        two[j] = 1
        assertEquals(setOf(i, j), rules.conflicts(two))
        // And the helper knows: a placed number leaves the group's notes.
        val board = BoardState(List(81) { 0 }, List(81) { false }, rules = rules).place(i, 1)
        assertEquals(0, board.candidates(j) and 1)

        assertEquals(breaks, shape.check(sumsPuzzle, sumsAnswer, sumsMarks.replace(":18,", ":19,")))
    }

    @Test
    fun hiddenWordHasNineLetters() {
        val shape = SudokuShape.WORD
        assertEquals("BCDEFGHIJ", shape.rules("BCDEFGHIJ").letters)
        assertNull(shape.check(classic.puzzle, classic.solution, "BCDEFGHIJ"))
        assertEquals(badMarks, shape.check(classic.puzzle, classic.solution))
    }

    @Test
    fun marksThatDoNotFitAreRefused() {
        fun refused(shape: SudokuShape, vararg marks: String?) {
            for (m in marks) assertEquals("${shape.key} $m", badMarks, SudokuRules.checkMarks(shape, m))
        }
        assertNull(SudokuRules.checkMarks(SudokuShape.JIGSAW, pieces))
        refused(
            SudokuShape.JIGSAW,
            null, "", pieces.dropLast(1), pieces + "8", "9" + pieces.drop(1),
            // A piece of ten and one of eight.
            "1" + pieces.drop(1),
            // Two squares swapped across the board: nine each, but not joined.
            "8" + pieces.substring(1, 80) + "0",
        )

        assertNull(SudokuRules.checkMarks(SudokuShape.SUMS, sumsMarks))
        val letters = sumsMarks.substring(0, 81)
        val totals = sumsMarks.substring(82)
        refused(
            SudokuShape.SUMS,
            null, "", letters, "$letters:", letters.dropLast(1) + ":" + totals, "$letters;$totals",
            // Letters out of order, and not a letter.
            "B" + letters.drop(1) + ":" + totals, "1" + letters.drop(1) + ":" + totals,
            // One total too few, too many, and not written plainly.
            "$letters:${totals.substringBeforeLast(",")}", "$letters:$totals,5", "$letters:0$totals", "$letters:$totals,",
            "$letters:${totals.replaceFirst("18", "0")}", "$letters:${totals.replaceFirst("18", " 18")}",
            "$letters:${totals.replaceFirst("18", "100")}",
            // The last square joins group A, far from the rest of it.
            letters.dropLast(1) + "A:" + totals,
            // One group of all 81 squares.
            "A".repeat(81) + ":405",
        )
        // Nine squares is the most a group can have.
        fun rows(first: Int) = "A".repeat(first) + "B".repeat(18 - first) + (2 until 9).joinToString("") { "${'A' + it}".repeat(9) }
        assertNull(SudokuRules.checkMarks(SudokuShape.SUMS, rows(9) + ":45,45,45,45,45,45,45,45,45"))
        refused(SudokuShape.SUMS, rows(10) + ":45,45,45,45,45,45,45,45,45")

        assertNull(SudokuRules.checkMarks(SudokuShape.WORD, "ABCDEFGHI"))
        refused(SudokuShape.WORD, null, "", "ABCDEFGH", "ABCDEFGHIJ", "ABCDEFGHH", "BACDEFGHI", "abcdefghi", "ABCDEFGH1")

        for (shape in listOf(SudokuShape.CLASSIC, SudokuShape.TWIN, SudokuShape.DIAGONAL)) {
            assertNull(SudokuRules.checkMarks(shape, null))
            assertNull(SudokuRules.checkMarks(shape, ""))
            refused(shape, "ABCDEFGHI", pieces)
        }
    }

    /** [solution] with two different numbers swapped round. */
    private fun broken(shape: SudokuShape, solution: String): String {
        val a = (0 until shape.cells).first { shape.onBoard(it) }
        val b = (a + 1 until shape.cells).first { shape.onBoard(it) && solution[it] != solution[a] }
        return String(solution.toCharArray().also { it[a] = solution[b]; it[b] = solution[a] })
    }
}
