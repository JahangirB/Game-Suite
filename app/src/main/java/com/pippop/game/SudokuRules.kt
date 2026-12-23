package com.pippop.game

/** A Sums group: its [cells] in reading order, which add up to [total] and never repeat a number. */
class SumGroup(val cells: IntArray, val total: Int)

/**
 * The rules of one board: its layout and, for Jigsaw, Sums and Hidden word, the puzzle's [marks]
 * (one text; see [checkMarks] for each form). Marks that don't fit count as none, so a bad text
 * never breaks the board: [SudokuShape.check] is what refuses it. Ask [SudokuShape.rules] for one.
 */
data class SudokuRules(val shape: SudokuShape, val marks: String? = null) {
    private val good = marks?.takeIf { checkMarks(shape, it) == null }

    private val pieces: IntArray? = good?.takeIf { shape == SudokuShape.JIGSAW }?.let { text -> IntArray(81) { text[it] - '0' } }

    /** The Sums groups, in letter order; none on other layouts. */
    val sums: List<SumGroup> = good?.takeIf { shape == SudokuShape.SUMS }?.let { text ->
        val totals = text.substring(82).split(",")
        groupsOf(text.substring(0, 81)).mapIndexed { g, cells -> SumGroup(cells, totals[g].toInt()) }
    }.orEmpty()

    private val sumAt: Array<SumGroup?> = arrayOfNulls<SumGroup>(shape.cells).also { at -> for (g in sums) for (i in g.cells) at[i] = g }

    /** The Hidden word's nine letters, the first standing for digit 1; null on other layouts. */
    val letters: String? = good?.takeIf { shape == SudokuShape.WORD }

    /** The word a Hidden word's [solution] spells along its middle row ("Blueprint"); null on other layouts. */
    fun word(solution: List<Int>): String? = letters?.let { l ->
        (36..44).map { l[solution[it] - 1] }.joinToString("").lowercase().replaceFirstChar(Char::uppercase)
    }

    /** The Sums group of a square, if it has one. */
    fun sumOf(i: Int): SumGroup? = sumAt[i]

    /** The Jigsaw piece of a square, 0 to 8; -1 on other layouts. */
    fun pieceOf(i: Int): Int = pieces?.get(i) ?: -1

    /**
     * Every group of nine squares that holds 1 to 9, as cell lists: each grid's rows, columns and
     * boxes (Jigsaw: pieces instead of boxes), then the layout's extra groups. One that two grids
     * share is listed once.
     */
    val units: List<IntArray> by lazy {
        buildList {
            // (Inside buildList, plain `size` would be the list's.)
            val size = shape.size
            val rows = HashSet<Int>()
            val columns = HashSet<Int>()
            val boxes = HashSet<Int>()
            for ((gr, gc) in shape.grids) {
                for (k in 0 until 9) {
                    if (rows.add((gr + k) * size + gc)) add(IntArray(9) { (gr + k) * size + gc + it })
                    if (columns.add(gr * size + gc + k)) add(IntArray(9) { (gr + it) * size + gc + k })
                    val br = gr + (k / 3) * 3
                    val bc = gc + (k % 3) * 3
                    if (shape != SudokuShape.JIGSAW && boxes.add(br * size + bc)) add(IntArray(9) { (br + it / 3) * size + bc + it % 3 })
                }
            }
            pieces?.let { of -> for (p in 0 until 9) add((0 until 81).filter { of[it] == p }.toIntArray()) }
            // The twists below are one grid, so a square is row * 9 + column.
            when (shape) {
                SudokuShape.DIAGONAL -> {
                    add(IntArray(9) { it * 10 })
                    add(IntArray(9) { it * 9 + 8 - it })
                }
                SudokuShape.WINDOWS -> for (r in listOf(1, 5)) for (c in listOf(1, 5)) add(IntArray(9) { (r + it / 3) * 9 + c + it % 3 })
                // One colour is the same place in every box.
                SudokuShape.RAINBOW -> for (k in 0 until 9) add(IntArray(9) { (it / 3 * 3 + k / 3) * 9 + it % 3 * 3 + k % 3 })
                else -> {}
            }
        }
    }

    /** The units each square is in. */
    val unitsOf: Array<IntArray> by lazy {
        val lists = Array(shape.cells) { ArrayList<Int>() }
        units.forEachIndexed { u, unit -> unit.forEach { lists[it].add(u) } }
        Array(shape.cells) { lists[it].toIntArray() }
    }

    /** The squares that may not hold the same digit as each square: those of its units and its Sums group. */
    val peers: Array<IntArray> by lazy {
        Array(shape.cells) { i ->
            val others: List<Int> = unitsOf[i].flatMap { units[it].asList() } + (sumAt[i]?.cells?.asList() ?: emptyList())
            others.filter { it != i }.distinct().toIntArray()
        }
    }

    /** Filled squares that break a rule: a digit repeated in a unit or Sums group, and every square of a full group with the wrong total. */
    fun conflicts(cells: List<Int>): Set<Int> {
        val out = HashSet<Int>()
        fun repeats(group: IntArray) {
            val seen = IntArray(10) { -1 }
            for (i in group) {
                val d = cells[i]
                if (d == 0) continue
                if (seen[d] >= 0) {
                    out += i
                    out += seen[d]
                } else {
                    seen[d] = i
                }
            }
        }
        units.forEach(::repeats)
        for (g in sums) {
            repeats(g.cells)
            if (g.cells.all { cells[it] != 0 } && g.cells.sumOf { cells[it] } != g.total) g.cells.forEach { out += it }
        }
        return out
    }

    companion object {
        private const val BAD_MARKS = "The puzzle\u2019s marks don\u2019t fit the board."

        /**
         * Whether [marks] suit [shape]; returns what's wrong, or null. Jigsaw: each square's piece,
         * 81 digits 0 to 8, every piece nine joined squares. Sums: 81 letters for the groups (A to Z,
         * then a to z, in the order their first squares are read), ':' and each group's total with
         * commas; a group is 1 to 9 joined squares, so a total has at most two digits. Hidden word:
         * its nine letters, A to Z order. Other layouts have none.
         */
        fun checkMarks(shape: SudokuShape, marks: String?): String? {
            val ok = when (shape) {
                SudokuShape.JIGSAW -> marks != null && marks.length == 81 && marks.all { it in '0'..'8' } &&
                    (0 until 81).groupBy { marks[it] }.values.let { pieces -> pieces.size == 9 && pieces.all { it.size == 9 && joined(it) } }
                SudokuShape.SUMS -> marks != null && sumsFit(marks)
                SudokuShape.WORD -> marks != null && marks.length == 9 && marks.all { it in 'A'..'Z' } && (1 until 9).all { marks[it - 1] < marks[it] }
                else -> marks.isNullOrEmpty()
            }
            return if (ok) null else BAD_MARKS
        }

        internal const val GROUP_LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz"
        private val TOTAL = Regex("[1-9][0-9]?")

        private fun sumsFit(marks: String): Boolean {
            if (marks.length < 83 || marks[81] != ':') return false
            var groups = 0
            for (ch in marks.substring(0, 81)) {
                val g = GROUP_LETTERS.indexOf(ch)
                if (g < 0 || g > groups) return false
                if (g == groups) groups++
            }
            val totals = marks.substring(82).split(",")
            return totals.size == groups && totals.all(TOTAL::matches) &&
                groupsOf(marks.substring(0, 81)).all { it.size <= 9 && joined(it.asList()) }
        }

        /** The squares of each group letter, in the order the letters first appear. */
        private fun groupsOf(letters: String): List<IntArray> = (0 until 81).groupBy { letters[it] }.values.map { it.toIntArray() }

        /** The squares beside square [i] of a 9 x 9 grid. */
        internal fun beside(i: Int): List<Int> = listOfNotNull(
            (i - 1).takeIf { i % 9 > 0 }, (i + 1).takeIf { i % 9 < 8 }, (i - 9).takeIf { i >= 9 }, (i + 9).takeIf { i < 72 },
        )

        /** Whether squares of a 9 x 9 grid are all joined side by side. */
        internal fun joined(cells: List<Int>): Boolean {
            val left = cells.toHashSet()
            val queue = mutableListOf(cells.first())
            left.remove(cells.first())
            while (queue.isNotEmpty()) {
                val i = queue.removeAt(queue.lastIndex)
                for (n in beside(i)) if (left.remove(n)) queue += n
            }
            return left.isEmpty()
        }
    }
}
