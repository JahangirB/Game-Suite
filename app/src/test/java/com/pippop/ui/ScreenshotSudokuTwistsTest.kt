package com.pippop.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import androidx.compose.ui.unit.dp
import com.pippop.game.BoardState
import com.pippop.game.SudokuShape
import com.pippop.ui.screens.CoopInk
import com.pippop.ui.screens.NumberPad
import com.pippop.ui.screens.ShapePreview
import com.pippop.ui.screens.SudokuGrid
import com.pippop.ui.screens.remainingDigits
import com.pippop.ui.theme.AppTheme
import com.pippop.ui.theme.LightPalette
import com.pippop.ui.theme.PipPopTheme
import com.pippop.ui.theme.TextSize
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * The one-grid twists part way through a game (a chosen square, entries, notes, one clash), and
 * the small pictures of all sixteen layouts.
 */
class ScreenshotSudokuTwistsTest : ScreenshotBase() {
    private class Mid(val board: BoardState, val selected: Int)

    /** The good case of [shape] from the shared cases, played a little. */
    private fun midGame(shape: SudokuShape): Mid {
        val cases = JSONArray(javaClass.getResource("/sudokulayouts-cases.json")!!.readText())
        val case = (0 until cases.length()).map { cases.getJSONObject(it) }.first { it.getString("shape") == shape.key && it.isNull("error") }
        var board = BoardState.fromPuzzle(case.getString("puzzle"), shape, case.optString("marks").takeUnless { case.isNull("marks") })
        val solution = shape.parse(case.getString("solution"))
        // Sums: an empty square that carries a total gets all nine notes, another a total and a number.
        val firsts = board.rules.sums.map { it.cells[0] }.filter { board.cells[it] == 0 }
        val full = firsts.firstOrNull { it / 9 in 2..6 }
        val entered = firsts.firstOrNull { it != full && it / 9 < 4 }
        if (entered != null) board = board.place(entered, solution[entered])
        var empty = board.cells.indices.filter { board.cells[it] == 0 && board.notes[it] == 0 }
        for (i in empty.filter { it != full }.filterIndexed { k, _ -> k % 4 == 0 }) board = board.place(i, solution[i])
        empty = board.cells.indices.filter { board.cells[it] == 0 && board.notes[it] == 0 }
        for ((k, i) in empty.withIndex()) if (k % 5 == 1 && i != full) for (d in listOf(1, 3, 4, 8, 9).take(2 + k % 4)) board = board.toggleNote(i, d)
        // One clash: a number a row neighbour already has.
        val wrong = empty.first { i -> i != full && board.notes[i] == 0 && i / 9 == 6 }
        board = board.place(wrong, board.cells.slice(54..62).first { it != 0 })
        // Last, so no later number takes notes away again.
        if (full != null) for (d in 1..9) board = board.toggleNote(full, d)
        // The chosen square: a number near the middle, so its groups and its twins light up.
        val selected = board.cells.indices.filter { board.cells[it] != 0 && it != wrong }.minBy { Math.abs(it / 9 - 4) * 2 + Math.abs(it % 9 - 2) }
        return Mid(board, selected)
    }

    @Composable
    private fun play(shape: SudokuShape) = Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        val mid = midGame(shape)
        val errors = mid.board.conflicts()
        SudokuGrid(mid.board, errors, mid.selected, hidden = false, solution = null, onSelect = {})
        NumberPad(remainingDigits(mid.board, errors), enabled = true, onDigit = {}, letters = mid.board.rules.letters)
    }

    private fun both(shape: SudokuShape, dark: Boolean) = shot("twist-${shape.key}", dark) { play(shape) }

    @Test fun diagonalLight() = both(SudokuShape.DIAGONAL, false)
    @Test fun diagonalDark() = both(SudokuShape.DIAGONAL, true)
    @Test fun windowsLight() = both(SudokuShape.WINDOWS, false)
    @Test fun windowsDark() = both(SudokuShape.WINDOWS, true)
    @Test fun rainbowLight() = both(SudokuShape.RAINBOW, false)
    @Test fun rainbowDark() = both(SudokuShape.RAINBOW, true)
    @Test fun jigsawLight() = both(SudokuShape.JIGSAW, false)
    @Test fun jigsawDark() = both(SudokuShape.JIGSAW, true)
    @Test fun sumsLight() = both(SudokuShape.SUMS, false)
    @Test fun sumsDark() = both(SudokuShape.SUMS, true)
    @Test fun wordLight() = both(SudokuShape.WORD, false)
    @Test fun wordDark() = both(SudokuShape.WORD, true)

    // Classic, with all nine notes in some squares and a few in others.
    @Composable
    private fun classicNotes() = Column(Modifier.padding(12.dp)) {
        var board = BoardState.fromPuzzle("530070000600195000098000060800060003400803001700020006060000280000419005000080079")
        val empty = board.cells.indices.filter { board.cells[it] == 0 }
        for ((k, i) in empty.withIndex()) for (d in if (k % 3 == 0) (1..9).toList() else listOf(1, 5, 7, 8, 9)) board = board.toggleNote(i, d)
        SudokuGrid(board, emptySet(), 40, hidden = false, solution = null, onSelect = {})
    }

    @Test fun classicNotesLight() = shot("classic-notes", dark = false) { classicNotes() }
    @Test fun classicNotesDark() = shot("classic-notes", dark = true) { classicNotes() }

    // A small phone; the board sizes its own text, so large text changes only the keys' labels.
    @Test @Config(qualifiers = "w360dp-h780dp-xxhdpi", fontScale = 1.3f)
    fun sumsSmallPhone() = shot("twist-sums-360-large", dark = false) { play(SudokuShape.SUMS) }

    // Together: each player's ink and a ring where the partner is, on the busiest tints.
    @Composable
    private fun together() = Column(Modifier.padding(12.dp)) {
        val mid = midGame(SudokuShape.RAINBOW)
        val placed = mid.board.cells.indices.filter { !mid.board.givens[it] && mid.board.cells[it] != 0 }
        val inks = placed.withIndex().associate { (k, i) -> i to CoopInk[k % CoopInk.size] }
        val empty = mid.board.cells.indices.filter { mid.board.cells[it] == 0 }
        val rings = mapOf(empty[3] to CoopInk[1], mid.selected to CoopInk[2])
        SudokuGrid(mid.board, emptySet(), mid.selected, false, null, {}, inkOf = { inks[it] }, rings = rings)
    }

    @Test fun togetherLight() = shot("twist-together", dark = false) { together() }
    @Test fun togetherDark() = shot("twist-together", dark = true) { together() }

    // Before the start and while paused: no numbers, and no Jigsaw pieces or totals either.
    @Composable
    private fun hidden() = Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        for (shape in listOf(SudokuShape.JIGSAW, SudokuShape.SUMS)) {
            val mid = midGame(shape)
            SudokuGrid(mid.board, emptySet(), mid.selected, hidden = true, solution = null, onSelect = {}, modifier = Modifier.size(320.dp))
        }
    }

    @Test fun hiddenLight() = shot("twist-hidden", dark = false) { hidden() }

    @Composable
    private fun previews() = Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        for (row in SudokuShape.entries.chunked(4)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                for (shape in row) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ShapePreview(shape, Modifier.size(48.dp))
                    Text(shape.label, color = AppTheme.palette.text, fontSize = TextSize.Label)
                }
            }
        }
    }

    @Test fun previewsLight() = shot("layout-previews", dark = false) { previews() }
    @Test fun previewsDark() = shot("layout-previews", dark = true) { previews() }

    @Test fun theChosenSquareSaysItsTotalOrPiece() {
        val sums = midGame(SudokuShape.SUMS)
        val jigsaw = midGame(SudokuShape.JIGSAW)
        compose.setContent {
            PipPopTheme(darkTheme = false) {
                Column {
                    for (mid in listOf(sums, jigsaw)) SudokuGrid(mid.board, emptySet(), mid.selected, false, null, {}, Modifier.size(360.dp))
                }
            }
        }
        val total = sums.board.rules.sumOf(sums.selected)!!.total
        compose.onNode(hasContentDescription("group total $total", substring = true))
            .assertExists()
        compose.onNode(hasContentDescription(", piece ${jigsaw.board.rules.pieceOf(jigsaw.selected) + 1}", substring = true)).assertExists()
    }

    @Test fun hiddenWordKeysSayTheirLetters() {
        val word = midGame(SudokuShape.WORD).board
        compose.setContent { PipPopTheme(darkTheme = false) { NumberPad({ 2 }, true, {}, word.rules.letters) } }
        compose.onNode(hasContentDescription("B, 2 left")).assertExists()
        compose.onNode(hasContentDescription("1, 2 left")).assertDoesNotExist()
    }

    /** Classic keeps its paper, its row and box highlight and its chosen square. */
    @Test fun classicIsDrawnAsBefore() {
        compose.mainClock.autoAdvance = false
        val board = BoardState.fromPuzzle("530070000600195000098000060800060003400803001700020006060000280000419005000080079")
        compose.setContent { PipPopTheme(darkTheme = false) { SudokuGrid(board, emptySet(), 2, false, null, {}, Modifier.size(360.dp)) } }
        compose.mainClock.advanceTimeBy(1500)
        val file = java.io.File("build/outputs/roborazzi/classic-check.png")
        compose.onRoot().captureRoboImage(file.path)
        val image = BitmapFactory.decodeFile(file.path)
        val cell = image.width / 9f
        // Near a corner of a square, clear of its number and lines.
        fun paperAt(i: Int) = image.getPixel(((i % 9 + 0.15f) * cell).toInt(), ((i / 9 + 0.15f) * cell).toInt())
        fun same(expected: Color, i: Int) = assertEquals("square $i", expected.toArgb(), paperAt(i))
        same(LightPalette.cellSameDigit, 2)
        same(LightPalette.cellPeer, 6)
        same(LightPalette.boardBackground, 30)
        same(androidx.compose.ui.graphics.lerp(LightPalette.boardBackground, LightPalette.cellPeer, 0.6f), 33)
    }
}
