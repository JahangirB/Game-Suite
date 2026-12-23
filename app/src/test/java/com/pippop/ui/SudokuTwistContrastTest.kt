package com.pippop.ui

import androidx.compose.ui.graphics.Color
import com.pippop.data.ColourTheme
import com.pippop.ui.screens.CoopInk
import com.pippop.ui.screens.pieceColours
import com.pippop.ui.screens.sumDash
import com.pippop.ui.screens.twistPeer
import com.pippop.ui.screens.twistSame
import com.pippop.ui.screens.twistSelected
import com.pippop.ui.theme.Twist
import com.pippop.ui.theme.contrast
import com.pippop.ui.theme.inkOn
import com.pippop.ui.theme.paletteFor
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every ink on a twist board reads on every tint, plain and highlighted, in every colourway. */
class SudokuTwistContrastTest {
    @Test fun everyInkReadsOnEveryTint() {
        for (dark in listOf(false, true)) {
            var lowest = 21f
            var lowestLine = 21f
            var faintest = 21f
            for (theme in ColourTheme.entries) {
                val p = paletteFor(theme, dark)
                val papers = listOf(p.boardBackground, Twist.special(dark)) + Twist.rainbow(dark) + Twist.pieces(dark)
                val grounds = papers.flatMap { listOf(it, twistPeer(it, p), twistSelected(it, p), twistSame(it, p)) } + p.cellWrong
                val inks: List<Color> = listOf(p.given, p.entry, p.wrong, p.good, p.note) + CoopInk
                for (ground in grounds) {
                    for (ink in inks) lowest = minOf(lowest, contrast(inkOn(ink, ground), ground))
                    lowestLine = minOf(lowestLine, contrast(sumDash(p), ground))
                }
                // A highlight must be a visible step from the square's own tint.
                for (paper in papers) for (lit in listOf(twistPeer(paper, p), twistSame(paper, p), twistSelected(paper, p))) {
                    faintest = minOf(faintest, contrast(lit, paper))
                }
            }
            val look = if (dark) "dark" else "light"
            println("Sudoku twists, $look: lowest text contrast $lowest, dashed line $lowestLine, faintest highlight $faintest")
            assertTrue("$look text: $lowest", lowest >= 4.5f)
            assertTrue("$look dashed line: $lowestLine", lowestLine >= 3f)
            assertTrue("$look highlight: $faintest", faintest >= 1.1f)
        }
    }

    @Test fun noTwoTouchingPiecesShareATint() {
        val text = "000012222000011125011114225333414225333444555366474555366477778367778888666678888"
        val of = IntArray(81) { text[it] - '0' }
        val colours = pieceColours(of)
        for (i in 0 until 81) for (j in listOfNotNull((i + 1).takeIf { i % 9 < 8 }, (i + 9).takeIf { i < 72 })) {
            if (of[i] != of[j]) assertTrue("pieces ${of[i]} and ${of[j]}", colours[of[i]] != colours[of[j]])
        }
        assertTrue(colours.all { it in Twist.pieces(false).indices })
        assertArrayEquals(colours, pieceColours(of.copyOf()))
    }
}
