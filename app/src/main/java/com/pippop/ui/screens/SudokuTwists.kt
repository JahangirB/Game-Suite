package com.pippop.ui.screens

import com.pippop.ui.theme.TextSize
import com.pippop.ui.theme.AppTheme
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.Composable
import androidx.compose.material3.Text
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.pippop.game.SudokuRules
import com.pippop.game.SumGroup
import com.pippop.game.SudokuShape
import com.pippop.ui.theme.SudokuPalette
import com.pippop.ui.theme.Twist

// How the one-grid twists look: tints, Jigsaw's pieces, Sums' dashed groups and the small previews.

/**
 * The tint of each of the 81 squares (null: plain paper). Rainbow tints by the place in the box,
 * Jigsaw by piece; the others tint their special squares.
 */
internal fun twistTints(rules: SudokuRules, dark: Boolean): List<Color?> {
    val pieces = IntArray(81) { rules.pieceOf(it) }
    val colours = if (pieces[0] >= 0) pieceColours(pieces) else null
    return List(81) { i ->
        val r = i / 9
        val c = i % 9
        val special = when (rules.shape) {
            SudokuShape.DIAGONAL -> r == c || r + c == 8
            SudokuShape.WINDOWS -> r % 4 != 0 && c % 4 != 0
            SudokuShape.WORD -> r == 4
            else -> false
        }
        when {
            rules.shape == SudokuShape.RAINBOW -> Twist.rainbow(dark)[r % 3 * 3 + c % 3]
            colours != null -> Twist.pieces(dark)[colours[pieces[i]]]
            special -> Twist.special(dark)
            else -> null
        }
    }
}

/**
 * A tint for each Jigsaw piece (0 to 4), no two touching pieces alike, always the same for the
 * same pieces. [of] is each square's piece. It tries a different tint first for each piece, so
 * the board is colourful, and steps back when it gets stuck (five always suffice on a flat map).
 */
internal fun pieceColours(of: IntArray): IntArray {
    val touches = Array(9) { HashSet<Int>() }
    for (i in 0 until 81) {
        for (j in intArrayOf(if (i % 9 < 8) i + 1 else -1, if (i < 72) i + 9 else -1)) {
            if (j >= 0 && of[i] != of[j]) {
                touches[of[i]] += of[j]
                touches[of[j]] += of[i]
            }
        }
    }
    val out = IntArray(9) { -1 }
    fun paint(piece: Int): Boolean {
        if (piece == 9) return true
        for (k in 0 until 5) {
            val colour = (piece * 2 + k) % 5
            if (touches[piece].any { out[it] == colour }) continue
            out[piece] = colour
            if (paint(piece + 1)) return true
            out[piece] = -1
        }
        return false
    }
    paint(0)
    return out
}

/** A highlighted square on a twist keeps its own [paper], shaded: a square in a group with the chosen one. */
internal fun twistPeer(paper: Color, p: SudokuPalette) = lerp(paper, p.text, Twist.peerMix(p.dark))

/** The chosen square (which also has its coral ring). */
internal fun twistSelected(paper: Color, p: SudokuPalette) = lerp(paper, p.text, Twist.selectedMix(p.dark))

/** A square holding the same number as the chosen one: warmed toward the player's coral. */
internal fun twistSame(paper: Color, p: SudokuPalette) = lerp(paper, p.me, Twist.sameMix(p.dark))

/** Sums' dashed line: your ink's blue, deepened so it holds on the highlighted squares. */
internal fun sumDash(p: SudokuPalette) = lerp(p.entry, p.text, 0.45f)

/** Thick lines wherever two squares side by side belong to different Jigsaw pieces. */
internal fun DrawScope.pieceBorders(of: (Int) -> Int, color: Color, width: Float) {
    val step = size.width / 9
    for (i in 0 until 81) {
        val x = (i % 9 + 1) * step
        val y = (i / 9 + 1) * step
        // Square caps, so the steps of a border meet without nicks.
        if (i % 9 < 8 && of(i) != of(i + 1)) drawLine(color, Offset(x, y - step), Offset(x, y), width, StrokeCap.Square)
        if (i < 72 && of(i) != of(i + 9)) drawLine(color, Offset(x - step, y), Offset(x, y), width, StrokeCap.Square)
    }
}

/**
 * The dashed line just inside each Sums group's edge. The first square of a group gives its top
 * left corner to the total: [gap] is the room left there (zero: none).
 */
internal fun DrawScope.sumLines(groups: List<SumGroup>, color: Color, width: Float, inset: Float, dash: Float, gap: (Int) -> Size) {
    val step = size.width / 9
    val path = Path()
    fun line(x0: Float, y0: Float, x1: Float, y1: Float) {
        path.moveTo(x0, y0)
        path.lineTo(x1, y1)
    }
    for (group in groups) {
        val cells = group.cells.toHashSet()
        for (i in group.cells) {
            val r = i / 9
            val c = i % 9
            fun has(dr: Int, dc: Int) = r + dr in 0..8 && c + dc in 0..8 && (r + dr) * 9 + c + dc in cells
            val left = has(0, -1)
            val right = has(0, 1)
            val up = has(-1, 0)
            val down = has(1, 0)
            val x = c * step
            val y = r * step
            val corner = if (i == group.cells[0]) gap(group.total) else Size.Zero
            // Each side that is on the group's edge, run on into a neighbour of the same group.
            val x0 = if (left) x else x + inset
            val x1 = if (right) x + step else x + step - inset
            val y0 = if (up) y else y + inset
            val y1 = if (down) y + step else y + step - inset
            if (!up) line(maxOf(x0, x + corner.width), y + inset, x1, y + inset)
            if (!down) line(x0, y + step - inset, x1, y + step - inset)
            if (!left) line(x + inset, maxOf(y0, y + corner.height), x + inset, y1)
            if (!right) line(x + step - inset, y0, x + step - inset, y1)
            // The inside of a bend: join the two neighbours' lines round the corner.
            for (dr in intArrayOf(-1, 1)) for (dc in intArrayOf(-1, 1)) {
                if (!has(dr, 0) || !has(0, dc) || has(dr, dc)) continue
                val cx = if (dc < 0) x else x + step
                val cy = if (dr < 0) y else y + step
                line(cx, cy - dr * inset, cx - dc * inset, cy - dr * inset)
                line(cx - dc * inset, cy - dr * inset, cx - dc * inset, cy)
            }
        }
    }
    drawPath(path, color, style = Stroke(width, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash * 0.7f))))
}

// The Jigsaw and Sums previews show a sample, since the real marks come with each puzzle.
private const val SAMPLE_PIECES = "000012222000011125011114225333414225333444555366474555366477778367778888666678888"
private val SAMPLE_SUMS = listOf(
    intArrayOf(0, 1, 2, 9, 10, 11), intArrayOf(5, 6, 7, 8, 14, 15), intArrayOf(27, 28, 36, 37, 45, 46),
    intArrayOf(31, 39, 40, 41, 49), intArrayOf(34, 35, 43, 44, 52, 53), intArrayOf(63, 64, 65, 66, 72, 73),
    intArrayOf(69, 70, 71, 78, 79, 80),
).map { SumGroup(it, 0) }

/** A twist's small picture: its tints, pieces or dashed groups, on the 9 x 9 board. */
internal fun DrawScope.twistPreview(shape: SudokuShape, p: SudokuPalette) {
    val step = size.width / 9
    val rules = shape.rules(SAMPLE_PIECES.takeIf { shape == SudokuShape.JIGSAW })
    val tints = twistTints(rules, p.dark)
    drawRect(p.boardBackground)
    for (i in 0 until 81) {
        // A little deeper than on the board, so it shows on something this small.
        val tint = tints[i]?.let { lerp(it, p.text, Twist.peerMix(p.dark)) } ?: continue
        drawRect(tint, Offset(i % 9 * step, i / 9 * step), Size(step + 0.5f, step + 0.5f))
    }
    val line = 1.dp.toPx()
    if (shape == SudokuShape.JIGSAW) {
        pieceBorders(rules::pieceOf, p.lineThick, line)
        drawRect(p.lineThick, style = Stroke(line))
    } else {
        for (r in 0 until 3) for (c in 0 until 3) {
            drawRect(p.lineThick, Offset(c * step * 3, r * step * 3), Size(step * 3, step * 3), style = Stroke(line))
        }
    }
    if (shape == SudokuShape.SUMS) sumLines(SAMPLE_SUMS, sumDash(p), line, step * 0.3f, 2.dp.toPx()) { Size.Zero }
}

/** A finished Hidden word's answer, in the result. */
@Composable
internal fun HiddenWordLine(word: String) =
    Text("The word was \"$word\".", color = AppTheme.palette.text, fontSize = TextSize.Body, fontWeight = FontWeight.Bold)
