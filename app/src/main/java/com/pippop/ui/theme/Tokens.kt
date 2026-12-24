package com.pippop.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The app's named design values. Screens use these (and [SudokuPalette]) instead of typing
 * colours, corner radii and gaps inline, so a change is made once and shows everywhere.
 * `scripts/check-tokens.sh` (run by CI) rejects raw values outside this package and `ui/art`.
 */

/** Corner radii: XS for tiny marks, S for small tiles, M for chips and small buttons, L for buttons, cards and sheets. */
object Radius {
    val XS = 4.dp
    val S = 8.dp
    val M = 12.dp
    val L = 20.dp
}

/** The shapes made from [Radius], plus [Full] for pills and round chips. */
object Shapes {
    val XS = RoundedCornerShape(Radius.XS)
    val S = RoundedCornerShape(Radius.S)
    val M = RoundedCornerShape(Radius.M)
    val L = RoundedCornerShape(Radius.L)
    val Full = RoundedCornerShape(50)
    /** A sheet or tray rising from the bottom: only its top corners round. */
    val Top = RoundedCornerShape(topStart = Radius.L, topEnd = Radius.L)
}

/**
 * Text sizes. The display steps use [DisplayFont], the rest [BodyFont]. [Countdown] is the
 * big 3-2-1 before a race.
 */
object TextSize {
    val Countdown = 96.sp
    val Score = 64.sp
    val DisplayL = 34.sp
    val DisplayM = 26.sp
    val Title = 20.sp
    val BodyL = 16.sp
    val Body = 14.sp
    val Label = 12.sp
    val Micro = 11.sp
}

/** The line height that goes with each [TextSize]. */
object LineHeight {
    val DisplayL = 36.sp
    val DisplayM = 28.sp
    val Title = 24.sp
    val BodyL = 22.sp
    val Body = 20.sp
    val Label = 16.sp
    val Micro = 14.sp
}

/** Letter spacing for game codes, so each character stands apart. */
object Tracking {
    val Code = 6.sp
    /** The room code in its big box. */
    val CodeLarge = 10.sp
}

/**
 * Digits of equal width, for timers, scores and percentages: "1:11" and "1:08" take the
 * same room, so the text doesn't shift as it counts.
 */
val Digits = TextStyle(fontFeatureSettings = "tnum")

/** Gaps and padding. */
object Space {
    val XS = 4.dp
    val S = 8.dp
    val M = 12.dp
    val L = 16.dp
    val XL = 20.dp
    val XXL = 24.dp
    val XXXL = 32.dp
}

/** Widths that cap a piece of content, so it doesn't stretch on a tablet or in landscape. */
object Size {
    /** The widest a dialog card gets. */
    val DialogMax = 480.dp
}

/**
 * The colours of playing pieces, shared by the games that colour pieces by player or suit
 * (Ludo, Colour Clash, Code Breaker, Balloon Words, Bingo, Connect Four, Dots & Boxes).
 */
object Pieces {
    val Red = Color(0xFFE8505B)
    val Yellow = Color(0xFFFFC93C)
    val Green = Color(0xFF20A47B)
    val Blue = Color(0xFF3D7BF7)
    val Purple = Color(0xFF7B6CF0)
    val Orange = Color(0xFFFF8A3D)
    val Pink = Color(0xFFEC6FA9)
    /** Code Breaker's seventh colour, in the harder setting. */
    val Teal = Color(0xFF14B8A6)
    /** Code Breaker's safe: its steel door, dark body and dial face, a light that's off, and the gold bars. */
    val SafeSteel = Color(0xFF6E7B8E)
    val SafeDark = Color(0xFF3B4454)
    val SafeDial = Color(0xFFCBD3DE)
    val SafeLightOff = Color(0xFF2A303A)
    val GoldBar = Color(0xFFE0A93A)
    /** The gold card behind Memory's extra pictures in the big deck. */
    val Gold = Color(0xFFF5C451)
}

/**
 * Colours of boards and table things that keep their look in both themes: a Ludo board or a
 * domino is light even in dark mode, so it is drawn with this fixed [Ink], not the theme's.
 */
object Board {
    /** A right guess's rubber stamp: dark green that reads on the always-white drawing pad. */
    val Stamp = Color(0xFF047857)
    /** Outlines and pips on light boards. */
    val Ink = Color(0xFF2B2440)
    /** A die's face. */
    val DieWhite = Color(0xFFFFFDF7)
    /** Dominoes: the table and the tiles. */
    val Felt = Color(0xFF2E7D5B)
    val Bone = Color(0xFFFFFBF2)
    /** Dominoes: the maple tile. */
    val Maple = Color(0xFFE2B77E)
    /** Dominoes: the small brass pin in the middle of a tile, and the wooden rim round the table. */
    val Brass = Color(0xFFC9A24B)
    val Wood = Color(0xFF8A5A33)
    /** A silver cup: a month that ended level. */
    val Silver = Color(0xFFC9CED6)
    /** A soft gold for "this one" highlights: a playable tile, a target, a winning line. */
    val Glow = Color(0xFFFFD23F)
    val GlowSoft = Color(0xFFFFE08A)
    /** Connect Four's and Ultimate Tic-Tac-Toe's frames. */
    val ConnectBlue = Color(0xFF2F6FD1)
    val TttBlue = Color(0xFF4F46E5)
    /** Air Hockey's rink. */
    val Ice = Color(0xFFEAF6FF)
    val IceLine = Color(0xFFB9D9F2)
}

/**
 * The other players, in seat order after you: the classic opponent orange, then plum and
 * sunflower, which no game uses as its own colour.
 */
val SeatColors = listOf(OpponentColor, Color(0xFF8E24AA), Color(0xFFE0B000))

/**
 * The one-grid Sudoku twists (Diagonal, Windows, Rainbow, Jigsaw, Sums, Hidden word): the soft
 * tints of their special squares, the same in every colourway, and how strong their highlights are.
 */
object Twist {
    /** Lavender: the diagonals, the windows and the Hidden word's row. */
    fun special(dark: Boolean) = if (dark) Color(0xFF43378A) else Color(0xFFE2DAFF)

    /** Rainbow: one for each place in a box, in reading order. */
    fun rainbow(dark: Boolean): List<Color> = if (dark) RainbowDark else RainbowLight

    /** Jigsaw: the piece tints. Five are always enough to keep touching pieces apart. */
    fun pieces(dark: Boolean): List<Color> = if (dark) PiecesDark else PiecesLight

    private val RainbowLight = listOf(
        Color(0xFFFFD6D2), Color(0xFFFFE2C4), Color(0xFFFFF1B0), Color(0xFFE3F3BD), Color(0xFFC8EFDA),
        Color(0xFFC4ECF2), Color(0xFFD0E0FF), Color(0xFFE1D6FF), Color(0xFFFBD4EA),
    )
    private val RainbowDark = listOf(
        Color(0xFF5A2A30), Color(0xFF5A3B22), Color(0xFF544A1C), Color(0xFF3D4A22), Color(0xFF1F4A38),
        Color(0xFF1C4650), Color(0xFF27396B), Color(0xFF402F74), Color(0xFF57294C),
    )
    private val PiecesLight = listOf(Color(0xFFFFE1DC), Color(0xFFDBE8FF), Color(0xFFFFF0C6), Color(0xFFD8F3E7), Color(0xFFE9E1FF))
    private val PiecesDark = listOf(Color(0xFF4D2836), Color(0xFF243560), Color(0xFF4A3D22), Color(0xFF1D433A), Color(0xFF3A2D69))

    // How much of the veil (the text colour: darkens on light, lifts on dark) or of the player's
    // coral is mixed into a square's own tint, so the tint still shows under a highlight.
    fun peerMix(dark: Boolean) = if (dark) 0.14f else 0.13f
    fun selectedMix(dark: Boolean) = if (dark) 0.26f else 0.24f
    fun sameMix(dark: Boolean) = if (dark) 0.40f else 0.42f

    /** Sums, as shares of a square: the dashed line's distance inside the edge, and the text sizes. */
    const val DashInset = 0.1f
    const val Total = 0.25f
    const val SumsDigit = 0.55f
    const val SumsNote = 0.2f
}

/** [ink] as it is when it reads at [ratio] on [background]; else moved toward black or white until it does. */
fun inkOn(ink: Color, background: Color, ratio: Float = 4.5f): Color {
    if (contrast(ink, background) >= ratio) return ink
    val end = if (contrast(Color.Black, background) >= contrast(Color.White, background)) Color.Black else Color.White
    var t = 0.05f
    while (t < 1f) {
        val moved = lerp(ink, end, t)
        if (contrast(moved, background) >= ratio) return moved
        t += 0.05f
    }
    return end
}

/** WCAG contrast ratio of two opaque colours (1 to 21). */
fun contrast(a: Color, b: Color): Float {
    val la = a.luminance() + 0.05f
    val lb = b.luminance() + 0.05f
    return maxOf(la, lb) / minOf(la, lb)
}

/** White or ink, whichever reads better on [background]: for text and marks on coloured fills. */
fun readableOn(background: Color): Color =
    if (contrast(Color.White, background) >= contrast(Board.Ink, background)) Color.White else Board.Ink

/**
 * [background] as a fill behind small text: kept when white or ink reaches 4.5:1 on it, else
 * darkened until white does. Pair it with [readableOn].
 */
fun textFill(background: Color): Color {
    if (contrast(readableOn(background), background) >= 4.5f) return background
    var t = 0.05f
    while (t < 1f) {
        val darker = lerp(background, Color.Black, t)
        if (contrast(Color.White, darker) >= 4.5f) return darker
        t += 0.05f
    }
    return Color.Black
}

/** Colours only one game uses: its course, stones, letters or effects. */
object GameColors {
    // Draw & Guess pens (the others are Board.Ink, Pieces.Red and Pieces.Blue).
    val PenGreen = Color(0xFF35BD88)
    val PenOrange = Color(0xFFF2A33A)
    // Ship Battle hits: sparks, smoke and spray.
    val Spark = Color(0xFFFFB13D)
    val Smoke = Color(0xFF6B6B7A)
    val Spray = Color(0xFFBFE6FF)
    // Dots & Boxes: the other player's lines.
    val TheirLine = Color(0xFFE0A21C)
    // Word Race letters: right place, in the word, not in it.
    val LetterRight = Color(0xFF3BAA5C)
    val LetterClose = Color(0xFFE2B021)
    val LetterOut = Color(0xFF8C87A3)
    // Mini Golf course.
    val Grass = Color(0xFF8BCF5A)
    val GrassDark = Color(0xFF79BE4B)
    val Rim = Color(0xFFB5E27A)
    val RimTop = Color(0xFFC9EC94)
    val CourseSide = Color(0xFF4E9A3E)
    val Sand = Color(0xFFF2D68A)
    val SandEdge = Color(0xFFD9B865)
    val SkyTop = Color(0xFF7CCBF2)
    val SkyBottom = Color(0xFFC6EBFB)
    val Flag = Color(0xFFE23B4B)
    val Cup = Color(0xFF1B1B1B)
    /** Mini Golf's ponds and the boards that bridge the drop between islands. */
    val Water = Color(0xFF4FA9E3)
    val WaterEdge = Color(0xFF2F7FB8)
    val Wood = Color(0xFFC8A27A)
    val WoodDark = Color(0xFF9C7550)
    /** Mini Golf's sticker spots on the hole map: Kylian, the fire, Stonks, the portals, the eyes. */
    val ZoneKylian = Color(0xFF6F6C78)
    val ZoneFire = Color(0xFFFF6A1F)
    val ZoneStonks = Color(0xFF1F56C0)
    val ZonePortal = Color(0xFF8A5CF0)
    val ZoneEyes = Color(0xFFEFC29C)
    // Number Cross grid and stone blocks.
    val GridFrame = Color(0xFF6E6A7C)
    val OperatorTile = Color(0xFFEDE8F7)
    val Stone = Color(0xFF9C98A8)
    val StoneLight = Color(0xFFB9B5C4)
    val StoneDark = Color(0xFF6F6B7D)
    // Balloon Words' sky and clouds: pale day, and a deeper evening for dark mode.
    val BalloonSkyTop = Color(0xFFBFE3F8)
    val BalloonSkyBottom = Color(0xFFE6F5FD)
    val BalloonSkyNightTop = Color(0xFF1B2447)
    val BalloonSkyNightBottom = Color(0xFF2C3A6B)
    val BalloonCloudNight = Color(0xFF5A6BA3)
}

/**
 * The backdrop behind a game. Light: a paler wash of the game's colour than the page, with
 * white marks, so text only gets more contrast. Dark: a deeper tint of the game's colour with
 * faint marks in the game colour. Kept this low so text and boards read as before.
 */
object Backdrop {
    private const val TintDark = 0.14f
    private const val MarkDark = 0.10f

    /** The page colour with [game]'s colour mixed in. */
    fun tint(background: Color, game: Color, dark: Boolean): Color =
        if (dark) lerp(background, lerp(game, Color.Black, 0.4f), TintDark)
        else lerp(background, lerp(game, Color.White, 0.9f), 0.5f)

    /** The colour of the faint pattern marks. */
    fun mark(game: Color, dark: Boolean): Color =
        if (dark) game.copy(alpha = MarkDark) else Color.White.copy(alpha = 0.6f)
}
