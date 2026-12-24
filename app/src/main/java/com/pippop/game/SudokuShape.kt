package com.pippop.game

/**
 * The layouts: how Sudoku grids are joined into one board, and the one-grid twists. Each grid is a
 * 9 x 9 Sudoku placed at a (row, column) in cells; where grids overlap, the shared 3 x 3 boxes
 * belong to every grid covering them, so a digit there counts in each. CLASSIC is the one grid of
 * normal Sudoku. A twist is one grid with a rule added ([SudokuRules]). [rule] is the line the
 * player reads.
 *
 * A board is [size] x [size] cells, row-major; cells outside every grid are off the board
 * ('-' in text, 0 in a list). The server has the same shapes (backend/cloudflare/src/shapes.js).
 */
enum class SudokuShape(val key: String, val label: String, val grids: List<Pair<Int, Int>>, val rule: String) {
    CLASSIC("classic", "Classic", listOf(0 to 0), "Every row, column and box holds 1 to 9."),
    TWIN("twin", "Twin", listOf(0 to 0, 6 to 6), "Two grids that share one corner box."),
    STAIRS("stairs", "Staircase", listOf(0 to 0, 6 to 6, 12 to 12), "Three grids going down like stairs."),
    CROSS("cross", "Big Cross", listOf(0 to 0, 0 to 12, 6 to 6, 12 to 0, 12 to 12), "A middle grid with one on each corner."),
    WINDMILL("windmill", "Windmill", listOf(0 to 3, 3 to 12, 6 to 6, 12 to 9, 9 to 0), "Four grids turning around a middle one."),
    BUTTERFLY("butterfly", "Butterfly", listOf(0 to 0, 0 to 3, 3 to 0, 3 to 3), "Four grids almost on top of each other."),
    FAN("fan", "Fan", listOf(0 to 0, 3 to 3, 6 to 6), "Three grids spread like cards in a hand."),
    HEART("heart", "Heart", listOf(0 to 0, 0 to 6, 6 to 3), "Two grids at the top, one hanging below."),
    // Wider than tall: three empty rows above and below keep the board square.
    SMILE("smile", "Smile", listOf(3 to 0, 3 to 12, 9 to 3, 9 to 9), "Two grids at the top corners, two joined below."),
    RING("ring", "Ring", listOf(0 to 6, 6 to 0, 6 to 12, 12 to 6), "Four grids around an empty middle."),
    DIAGONAL("diagonal", "Diagonal", listOf(0 to 0), "Both diagonals also hold 1 to 9."),
    WINDOWS("windows", "Windows", listOf(0 to 0), "Four windows also hold 1 to 9."),
    RAINBOW("rainbow", "Rainbow", listOf(0 to 0), "The same place in every box is one colour. Each colour holds 1 to 9."),
    JIGSAW("jigsaw", "Jigsaw", listOf(0 to 0), "Nine odd-shaped pieces hold 1 to 9 instead of the boxes."),
    SUMS("sums", "Sums", listOf(0 to 0), "The numbers inside a dashed line add up to its total and never repeat."),
    WORD("word", "Hidden word", listOf(0 to 0), "Nine letters instead of numbers. The coloured middle row spells a word.");

    val size = grids.maxOf { maxOf(it.first, it.second) + 9 }
    val cells = size * size

    /** More than one grid: a zooming board, shared gold boxes, five mistakes, hints and team lives. */
    val joined get() = grids.size > 1

    /** Everything but Classic: the opener's phone makes the puzzle, the room checks it, and it sets no best time. */
    val phoneMade get() = this != CLASSIC

    /** A layout added after the first joined ones: only an app with the "sudoku-layouts" token knows it. */
    val added get() = ordinal > WINDMILL.ordinal

    /** Which grids cover each cell (empty: off the board). */
    val gridsAt: Array<IntArray> = Array(cells) { i ->
        val r = i / size
        val c = i % size
        grids.indices.filter { g -> r - grids[g].first in 0..8 && c - grids[g].second in 0..8 }.toIntArray()
    }

    fun onBoard(i: Int) = gridsAt[i].isNotEmpty()

    /** Cells on the board. */
    val playable = gridsAt.count { it.isNotEmpty() }

    /** How many times each digit appears in a solved board: 9 for every grid, less the shared boxes. */
    val perDigit get() = playable / 9

    /** Cells in more than one grid. */
    fun shared(i: Int) = gridsAt[i].size > 1

    /** The rules of a board without marks, built once when first asked for. */
    private val unmarked by lazy { SudokuRules(this) }

    /** The rules of a puzzle of this layout with these [marks] (null or empty: none). */
    fun rules(marks: String? = null): SudokuRules = if (marks.isNullOrEmpty()) unmarked else SudokuRules(this, marks)

    /** The board as text: digits, '0' for empty and '-' off the board. */
    fun encode(cells: List<Int>): String = String(CharArray(this.cells) { if (onBoard(it)) '0' + cells[it] else '-' })

    /** Text to digits; off-board cells read 0. */
    fun parse(text: String): List<Int> {
        require(text.length == cells) { "A ${label} board has $cells cells" }
        return text.mapIndexed { i, ch -> if (ch == '-' || !onBoard(i)) 0 else ch.digitToInt() }
    }

    /** Whether [text] is a board of this shape: '-' exactly off the board, digits on it. */
    fun fits(text: String) = text.length == cells && text.indices.all { i -> if (onBoard(i)) text[i] in '0'..'9' else text[i] == '-' }

    /**
     * Checks a puzzle another phone made (the same checks as the server's): both boards fit, the
     * [marks] fit the layout, the answer is full and breaks no rule, the givens are the answer's,
     * and there's something to do. Returns what's wrong, or null.
     */
    fun check(puzzle: String, solution: String, marks: String? = null): String? {
        if (!phoneMade) return "Unknown board shape."
        if (!fits(puzzle) || !fits(solution)) return "That puzzle doesn\u2019t fit the board."
        SudokuRules.checkMarks(this, marks)?.let { return it }
        if ('0' in solution) return "The puzzle\u2019s answer isn\u2019t complete."
        if (rules(marks).conflicts(parse(solution)).isNotEmpty()) return "The puzzle\u2019s answer breaks the rules."
        if (puzzle.indices.any { puzzle[it] in '1'..'9' && puzzle[it] != solution[it] }) return "The puzzle doesn\u2019t match its answer."
        if (puzzle.count { it == '0' } < playable / 4) return "The puzzle has too few empty squares."
        return null
    }

    companion object {
        fun from(key: String?) = entries.firstOrNull { it.key == key } ?: CLASSIC

        /**
         * The layouts a game can be played on, in the order "Choose a layout" shows them: the one
         * grid ones (Classic first), then the joined grids from small to big.
         */
        val offered = listOf(
            CLASSIC, DIAGONAL, WINDOWS, RAINBOW, JIGSAW, WORD, SUMS,
            BUTTERFLY, TWIN, FAN, HEART, STAIRS, SMILE, RING, WINDMILL, CROSS,
        )
    }
}
