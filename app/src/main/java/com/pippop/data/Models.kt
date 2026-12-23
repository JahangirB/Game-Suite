package com.pippop.data

import com.pippop.game.golf.GolfLevel
import com.pippop.game.balloon.BalloonView
import com.pippop.game.golf.GolfView
import com.pippop.game.blocks.BlocksView
import com.pippop.game.clash.ClashView
import com.pippop.game.ludo.LudoView
import com.pippop.game.dominoes.DominoOptions
import com.pippop.game.dominoes.DominoView
import com.pippop.game.numbers.NumberLevel
import com.pippop.game.slide.SlideLevel
import com.pippop.game.words.WordLevel
import com.pippop.game.ships.Ship
import com.pippop.game.ships.Shot
import org.json.JSONArray
import org.json.JSONObject

/** The games a battle room can hold. */
enum class GameKind(val key: String, val label: String) {
    SUDOKU("sudoku", "Sudoku"),
    SHIPS("ships", "Ship Battle"),
    CONNECT4("connect4", "Connect Four"),
    DOTS("dots", "Dots & Boxes"),
    MEMORY("memory", "Memory Pairs"),
    WORDS("words", "Word Race"),
    DRAW("draw", "Draw & Guess"),
    TTT("ttt", "Tic-Tac-Toe"),
    DOMINOES("dominoes", "Dominoes"),
    NUMBERS("numbers", "Number Cross"),
    HOCKEY("hockey", "Air Hockey"),
    CLASH("clash", "Colour Clash"),
    LUDO("ludo", "Ludo"),
    GRID("grid", "Letter Grid"),
    BALLOON("balloon", "Balloon Words"),
    CODE("code", "Code Breaker"),
    SLIDE("slide", "Slide Race"),
    BINGO("bingo", "Bingo"),
    GOLF("golf", "Mini Golf"),
    BLOCKS("blocks", "Corner Blocks"),
    LADDER("ladder", "Word Ladder"),
    HUNT("hunt", "Word Hunt");

    /** Played in turns with moves, sharing the server's turn rules. */
    val turnBased get() = this == CONNECT4 || this == DOTS || this == MEMORY || this == TTT || this == DOMINOES || this == CLASH || this == LUDO || this == BALLOON || this == GOLF || this == BLOCKS || this == LADDER || this == HUNT

    /** How many can play: up to four in the race games, Draw & Guess, Dots & Boxes and Memory Pairs; two in the rest. */
    val maxPlayers get() = if (this == SUDOKU || this == WORDS || this == DRAW || this == DOTS || this == MEMORY || this == DOMINOES || this == NUMBERS || this == CLASH || this == LUDO || this == GRID || this == BALLOON || this == SLIDE || this == BINGO || this == GOLF || this == BLOCKS || this == HUNT) 4 else 2

    /** Both players just tap Ready to start (no level to agree on, no fleet to place). */
    val readyOnly get() = turnBased || this == WORDS || this == DRAW || this == NUMBERS || this == HOCKEY || this == GRID || this == CODE || this == SLIDE || this == BINGO

    companion object {
        fun from(key: String?) = entries.firstOrNull { it.key == key } ?: SUDOKU
    }
}

/** Who this phone is when opening a room. [deviceId] stays the same for the app's lifetime. */
data class Hello(val name: String, val avatar: Avatar?, val deviceId: String)

enum class RoomStatus { WAITING, LOBBY, COUNTDOWN, PLAYING, FINISHED;

    companion object {
        fun from(value: String) = entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: WAITING
    }
}

/** [holes] is the number of empty cells to aim for; it must match DIFFICULTY_HOLES in backend/Code.gs. */
enum class Difficulty(val key: String, val label: String, val holes: Int) {
    BEGINNER("beginner", "Beginner", 30),
    EASY("easy", "Easy", 38),
    MEDIUM("medium", "Medium", 46),
    HARD("hard", "Hard", 50),
    EXPERT("expert", "Expert", 54),
    MASTER("master", "Master", 56);

    companion object {
        fun from(value: String?) = entries.firstOrNull { it.key == value } ?: MEDIUM
    }
}

/** Ship Battle state as one player sees it. */
data class ShipsView(
    /** "me", "opponent" or null when nobody is firing. */
    val turn: String?,
    val myFleet: List<Ship>,
    val myShots: List<Shot>,
    val theirShots: List<Shot>,
    val sunkEnemy: List<Ship>,
    /** The whole enemy fleet, only once the battle is over. */
    val enemyFleet: List<Ship>?,
    val lastShotByMe: Boolean?,
)

/**
 * A turn game as one player sees it. Owner strings use 'm' for you, 'o' for the opponent
 * and '.' for nobody.
 */
data class TurnsView(
    /** "me", "opponent" or null when nobody is to move. */
    val turn: String?,
    /** Connect Four: 42 cells from the top row. Ultimate Tic-Tac-Toe: 81 cells, board by board. */
    val board: String?,
    /** Connect Four: the winning cells once someone has four in a row. Ultimate Tic-Tac-Toe: the winning small boards. */
    val winLine: List<Int>,
    val lastMoveByMe: Boolean?,
    /** Connect Four and Ultimate Tic-Tac-Toe: the cell of the last move. */
    val lastCell: Int?,
    /** Dots & Boxes: who drew each line, and who owns each box (' ' where the board has none). */
    val lines: String? = null,
    val boxes: String? = null,
    /** Dots & Boxes: the board being played. */
    val dotsBoard: String = "4x4",
    val lastLine: Int? = null,
    /** Memory Pairs: each card's picture when face up or matched, and who found it. */
    val faces: List<com.pippop.game.memory.CardFace?> = emptyList(),
    val owners: String? = null,
    /** Whose turn it is, by name (with more than two players "opponent" doesn't say who). */
    val turnName: String? = null,
    /** Ultimate Tic-Tac-Toe: who won each small board ('d' drawn), and the board to play in next (null: any). */
    val smallBoards: String? = null,
    val nextBoard: Int? = null,
    /** Dominoes: the line, your hand and everyone's counts and scores. */
    val dominoes: DominoView? = null,
    /** Colour Clash: the pile, your hand and everyone's card counts. */
    val clash: ClashView? = null,
    /** Ludo: every player's colour and tokens, and your roll. */
    val ludo: LudoView? = null,
    /** Balloon Words: the word so far, the balloons and the scores. */
    val balloon: BalloonView? = null,
    /** Mini Golf: strokes, balls and the last shot. */
    val golf: GolfView? = null,
    /** Corner Blocks: the board, pieces left and squares placed. */
    val blocks: BlocksView? = null,
    /** Word Ladder: the words, the chain and whose move it is. */
    val ladder: com.pippop.game.words.LadderView? = null,
    /** Word Hunt: the grid, the word list with who found what, scores and hints. */
    val hunt: com.pippop.game.words.HuntView? = null,
)

/**
 * A Number Cross puzzle as a player sees it: [cells] row by row ('' empty, a number, an operator,
 * or '?' for a blank), the [blanks] in order, and the [bank] of numbers that fill them.
 */
data class NumberBoard(val w: Int, val h: Int, val cells: List<String>, val blanks: List<Int>, val bank: List<Int>)

/** A Number Cross round: the host's level, the board (once playing), your entries and, at the end, the solved grid. */
data class NumbersView(val level: NumberLevel, val board: NumberBoard?, val entries: List<String>?, val solution: List<String>?)

/** A Slide Race round: the host's level, the puzzle's size, the shuffled start (once playing) and your moves so far. */
data class SlideView(val level: SlideLevel, val size: Int, val start: List<Int>?, val moves: List<Int>, val photoId: Int? = null)

/**
 * A Bingo round: your card and the call order (once playing; the calls so far follow from the
 * start time), and at the end the winning card and its line.
 */
data class BingoView(val card: List<Int>?, val calls: List<Int>?, val callMs: Long, val endsAt: Long?, val winCard: List<Int>?, val line: List<Int>?)

/** One Code Breaker guess: its pegs (hidden for the other player until the end) and the black and white score. */
data class CodeGuess(val code: String?, val black: Int, val white: Int)

/**
 * A Code Breaker round: "set" while codes are being chosen, then "guess". Your own code, your
 * guesses at theirs, their scores (their guesses once it's over) and their code at the end.
 */
data class CodeView(
    val phase: String,
    val tries: Int,
    val myCode: String?,
    val theySet: Boolean,
    val mine: List<CodeGuess>,
    val theirs: List<CodeGuess>,
    val meDone: Boolean,
    val theyDone: Boolean,
    val theirCode: String?,
    /** The match's settings (4 pegs, 6 colours, repeats allowed from servers that don't say). */
    val rules: com.pippop.game.code.CodeRules = com.pippop.game.code.CodeRules(),
)

/** One word in a Letter Grid result: unique words (found by nobody else) score double. */
data class GridWord(val word: String, val unique: Boolean, val points: Int)

/** A player's Letter Grid result. */
data class GridResult(val mine: Boolean, val name: String, val score: Int, val words: List<GridWord>)

/**
 * A Letter Grid round: the 16 letters (once playing), when time is up, your words, how many
 * each other player has found (in the order of "others"), and everyone's results at the end.
 */
data class GridView(val letters: String?, val endsAt: Long?, val mine: List<String>, val counts: List<Int>, val results: List<GridResult>?)

/** Air Hockey goals: yours, theirs, and how many win. */
data class HockeyScore(val mine: Int, val theirs: Int, val target: Int)

/** One Word Race guess: the word (hidden for the opponent until the round is over) and its colours. */
data class WordGuess(val word: String?, val score: String)

/** A Word Race round as one player sees it. */
data class WordsView(
    val tries: Int,
    /** Letters in the secret word (the host's level sets it). */
    val length: Int = 5,
    val level: WordLevel = WordLevel.MEDIUM,
    val mine: List<WordGuess>,
    val theirs: List<WordGuess>,
    val meDone: Boolean,
    val theyDone: Boolean,
    /** The secret word, once the round is over. */
    val answer: String?,
    /** Everyone else's guesses (colours only until the end) and whether they are done, in the order of [RoomState.others]. */
    val others: List<OtherWords> = emptyList(),
)

/** Another player's Word Race round. */
data class OtherWords(val guesses: List<WordGuess>, val done: Boolean)

/**
 * A Draw & Guess stroke: a polyline in 0-1 coordinates (x, y pairs), one of the pen colours (5 is
 * the eraser), thin (1), thick (2) or huge (3). A [fill] pours its colour into the closed shape
 * round its one point; [start] marks the first piece of a line (undo takes back a whole line).
 */
class DrawStroke(val points: FloatArray, val color: Int, val width: Int, val fill: Boolean = false, val start: Boolean = false) {
    fun toJson(): JSONObject = JSONObject()
        .put("points", JSONArray((0 until points.size / 2).map { JSONArray().put(points[it * 2].toDouble()).put(points[it * 2 + 1].toDouble()) }))
        .put("color", color)
        .put("width", width)
        .apply {
            if (fill) put("fill", true)
            if (start) put("start", true)
        }

    companion object {
        fun from(json: JSONObject): DrawStroke {
            val pts = json.optJSONArray("points") ?: JSONArray()
            val flat = FloatArray(pts.length() * 2)
            for (i in 0 until pts.length()) {
                val pt = pts.optJSONArray(i) ?: continue
                flat[i * 2] = pt.optDouble(0).toFloat()
                flat[i * 2 + 1] = pt.optDouble(1).toFloat()
            }
            return DrawStroke(flat, json.optInt("color"), json.optInt("width", 1), json.optBoolean("fill"), json.optBoolean("start"))
        }
    }
}

/** How a Draw & Guess turn ended. */
data class DrawTurnResult(
    val word: String,
    val guessed: Boolean,
    val points: Int,
    val drewIt: Boolean,
    val drawerName: String? = null,
    val guesserName: String? = null,
    val guessedIt: Boolean = false,
    /** The turn's drawing, for its replay and the sketchbook. */
    val strokes: List<DrawStroke> = emptyList(),
    /** The race: everyone who got it, in order. */
    val rights: List<String> = emptyList(),
)

/** A player's points in the guess race. */
data class DrawScore(val name: String, val me: Boolean, val points: Int)

/** A Draw & Guess match as one player sees it. */
data class DrawView(
    val turn: Int,
    val turns: Int,
    /** True when you draw this turn, false when you guess, null between matches. */
    val drawing: Boolean?,
    /** The secret word, for the drawer only. */
    val word: String?,
    /** The word as underscores, for the guesser. */
    val hint: String?,
    /** When this turn's time runs out (server clock). */
    val endsAt: Long?,
    val strokes: List<DrawStroke>,
    /** How many times the drawer cleared this turn's drawing. */
    val clears: Int = 0,
    /** Wrong guesses this turn: (by me, word), and who made each. */
    val guesses: List<Pair<Boolean, String>>,
    val score: Int,
    val lastTurn: DrawTurnResult?,
    val drawerName: String? = null,
    val guessers: List<String?> = emptyList(),
    /** "team" (one shared score) or "race" (everyone else guesses at once, each their own score). */
    val mode: String = "team",
    /** The race: you got this turn's word (and now see it). */
    val gotIt: Boolean = false,
    /** The race: everyone's points. */
    val scores: List<DrawScore> = emptyList(),
    /** For each guess in [guesses]: a right one (its word hidden). */
    val rightGuesses: List<Boolean> = emptyList(),
) {
    val race get() = mode == "race"
}

/**
 * A player's latest reaction; [seq] goes up with every new one. A line they wrote is [line] with no [reaction];
 * a sticker from the downloadable packs is [pack], the sticker's id, with no [reaction].
 */
data class EmojiEvent(val reaction: Reaction?, val seq: Int, val line: String? = null, val pack: String? = null)

data class PlayerInfo(
    val name: String,
    val avatar: Avatar?,
    /** The other phone's permanent id, used to invite them again later (Cloudflare only). */
    val deviceId: String?,
    val emoji: EmojiEvent?,
    val ready: Boolean,
    /** The level this player is ready for; null until they choose one. */
    val difficulty: Difficulty?,
    /** Percentage of correctly solved cells; only sent for the opponent (and for you after a match). */
    val progress: Int?,
    val finishMs: Long?,
    val left: Boolean,
    val idleMs: Long,
    /** Whether a live connection is up; null for the polling (Apps Script) server. */
    val online: Boolean?,
    /** Left or lost their connection during the match being played, which goes on without them. */
    val out: Boolean = false,
    /**
     * The game this player's screen is on, or null in the menu. Servers that play one game per
     * room don't say; everyone there is at the room's game.
     */
    val at: GameKind? = null,
    /** Paused mid-match: how long the match still waits for them, else null. */
    val pausedMs: Long? = null,
    /** Asked to start this match again. */
    val wantsRestart: Boolean = false,
    /** Word Race: playing in hard mode. */
    val hard: Boolean = false,
    /** Sudoku together: the digits this player put in. */
    val placed: Int = 0,
    /** The id of this player's photo ([Faces]); fetched once by it. Null: none, or a server without the cap. */
    val photoId: Int? = null,
)

/**
 * Sudoku together: the one grid everyone fills. [by] marks who put each digit there: 'm' for
 * you, '1' to '3' for the room's others in order, '.' for givens and gaps; [cursors] follows
 * the others too (-1: none). [miss] is the last wrong digit, which cost a life.
 */
data class CoopView(
    val board: String,
    val by: String,
    val lives: Int,
    val maxLives: Int,
    val miss: CoopMiss?,
    val cursors: List<Int>,
    val result: String?,
)

data class CoopMiss(val cell: Int, val digit: Int, val mine: Boolean, val seq: Int)

data class RoomState(
    val code: String,
    val role: String,
    val game: GameKind,
    val status: RoomStatus,
    /** The level of the current or last round; null before the first round starts. */
    val difficulty: Difficulty?,
    val round: Int,
    val startAt: Long?,
    val puzzle: String?,
    val solution: String?,
    /** "me", "opponent" or null while nobody has won. */
    val winner: String?,
    /** "solved", "sunk", "four", "draw", "forfeit" or "timeout". */
    val endReason: String?,
    val me: PlayerInfo,
    /** The first of [others]: the opponent in a two-player game. */
    val opponent: PlayerInfo?,
    val ships: ShipsView?,
    val turns: TurnsView?,
    val words: WordsView? = null,
    val draw: DrawView? = null,
    val numbers: NumbersView? = null,
    /** Air Hockey: the score as the server last heard it from the host. */
    val hockey: HockeyScore? = null,
    val grid: GridView? = null,
    /** Code Breaker ([code] is the room's code). */
    val codeGame: CodeView? = null,
    val slide: SlideView? = null,
    val bingo: BingoView? = null,
    /** Sudoku together's shared grid; null in a race. */
    val coop: CoopView? = null,
    val serverTime: Long,
    /** Everyone else in the room, in seat order (up to three). */
    val others: List<PlayerInfo> = listOfNotNull(opponent),
    /** The winner's name, whoever it is. */
    val winnerName: String? = null,
    val maxPlayers: Int = 2,
    /** Dominoes: the host's rules for the match. */
    val options: DominoOptions? = null,
    /** Tic-Tac-Toe: the host chose normal 3 × 3 instead of Ultimate. */
    val tttClassic: Boolean = false,
    /** Mini Golf: the level chosen for the next game's holes; null from a server without levels. */
    val golfLevel: GolfLevel? = null,
    /** Word Ladder: the word length and turn timer the opener chose. */
    val ladderOptions: com.pippop.game.words.LadderOptions = com.pippop.game.words.LadderOptions(),
    /** Word Hunt: the level, backwards and timer the opener chose (never a seed). */
    val huntOptions: com.pippop.game.words.HuntOptions = com.pippop.game.words.HuntOptions(),
    /** Memory Pairs: the deck size the opener picked (16 from servers that don't say). */
    val memoryCards: Int = 16,
    /** Draw & Guess: the guess race (everyone else guesses at once) instead of the team game. */
    val drawRace: Boolean = false,
    /** Sudoku: everyone fills one grid instead of racing. */
    val sudokuTogether: Boolean = false,
    /** Sudoku: the server offers Race or Together (older ones only race). */
    val sudokuModes: Boolean = false,
    /** Sudoku: the board the opener picked for the next round. */
    val sudokuShape: com.pippop.game.SudokuShape = com.pippop.game.SudokuShape.CLASSIC,
    /** Sudoku: the server offers boards of joined grids. */
    val sudokuShapes: Boolean = false,
    /** Sudoku: how this round's grids are joined ([puzzle] is that shape's size squared). */
    val shape: com.pippop.game.SudokuShape = com.pippop.game.SudokuShape.CLASSIC,
    /** Sudoku: what this round's puzzle carries besides its numbers ([com.pippop.game.SudokuRules]); null when none. */
    val marks: String? = null,
    /** Sudoku: the room named a layout this app doesn't have ([shape] then reads Classic). */
    val unknownShape: Boolean = false,
    /** Dots & Boxes: the board the opener picked ("4x4", "5x5", "6x6" or "heart"). */
    val dotsBoard: String = "4x4",
    /** Code Breaker: the settings the opener picked. */
    val codeRules: com.pippop.game.code.CodeRules = com.pippop.game.code.CodeRules(),
    /** Whether this player sets the open game's options: whoever opened it (the host at first). */
    val setsOptions: Boolean = role == "host",
    /** What the server can do ("sudoku-opener" and so on); empty from a server that sends none. */
    val caps: List<String> = emptyList(),
    /** Sudoku: the server says whoever opened the game picks the level and the others tap Ready. */
    val sudokuOpener: Boolean = false,
    /** Memory Pairs: the server says every player in the room has the "memory-photos" token, so the deck may be their photos. */
    val memoryPhotos: Boolean = false,
    /** Memory Pairs: the opener chose "Your photos" for the deck (only sent while [memoryPhotos]). */
    val memoryDeckPhotos: Boolean = false,
    /** Memory Pairs: the id of each pair's photo, or null where none has been sent yet (empty unless [memoryDeckPhotos]). */
    val memoryPhotoIds: List<Int?> = emptyList(),
    /** Sudoku: the level the opener picked for the next round (only sent while [sudokuOpener]). */
    val sudokuLevel: Difficulty? = null,
    /** Whether the room plays game after game (players have [PlayerInfo.at]); older servers play one. */
    val inSession: Boolean = false,
) {
    /** Sudoku: this round's puzzle is one this app can't draw (a newer server's layout or marks). */
    val needsUpdate get() = game == GameKind.SUDOKU && puzzle != null &&
        (unknownShape || !shape.fits(puzzle) || com.pippop.game.SudokuRules.checkMarks(shape, marks) != null)

    val isHost get() = role == "host"

    /**
     * Sudoku where whoever opened the game picks the level, Race or Together and the board, and the others
     * only tap Ready: the server says so ([sudokuOpener]) and has the "sudoku-opener" cap. Otherwise
     * everyone taps a level and it starts when the taps match.
     */
    /** Memory Pairs: "Your photos" may be offered: the server has the cap and every player has the token. */
    val memoryPhotosOffered get() = game == GameKind.MEMORY && MemoryPhotos.offered(caps, memoryPhotos)

    /** Memory Pairs: the deck is the players' photos now. */
    val memoryPhotosOn get() = memoryPhotosOffered && memoryDeckPhotos

    /** Memory Pairs: how many of the deck's photos have been sent, and how many it needs. */
    val memoryPhotosSent get() = memoryPhotoIds.count { it != null }
    val memoryPairs get() = memoryCards / 2

    val picksByOpener get() = game == GameKind.SUDOKU && sudokuOpener && "sudoku-opener" in caps

    /** Sudoku: the layouts this room can be set to; the newer ones only where it knows them. */
    val sudokuChoices get() = com.pippop.game.SudokuShape.offered.filter { !it.added || com.pippop.data.nearby.LocalRoom.SUDOKU_LAYOUTS in caps }

    /** Sudoku together: one grid for everyone. */
    val together get() = game == GameKind.SUDOKU && sudokuTogether

    /** Whether your screen is on the open game (its lobby, match or result), not the menu. */
    val atGame get() = me.at == game

    /** You paused the match being played and are in the menu meanwhile. */
    val pausedByMe get() = me.pausedMs != null

    /** Others in the room at the open game. */
    val othersAtGame get() = present.filter { it.at == game }

    /** Others still in the room. */
    val present get() = others.filter { !it.left }
}

fun parseRoom(json: JSONObject) = RoomState(
    code = json.getString("code"),
    role = json.getString("role"),
    game = GameKind.from(json.stringOrNull("game")),
    status = RoomStatus.from(json.getString("status")),
    difficulty = json.stringOrNull("difficulty")?.let { Difficulty.from(it) },
    round = json.optInt("round"),
    startAt = json.longOrNull("startAt"),
    puzzle = json.stringOrNull("puzzle"),
    solution = json.stringOrNull("solution"),
    winner = json.stringOrNull("winner"),
    endReason = json.stringOrNull("endReason"),
    me = parsePlayer(json.getJSONObject("me"), GameKind.from(json.stringOrNull("game"))),
    opponent = json.optJSONObject("opponent")?.let { parsePlayer(it, GameKind.from(json.stringOrNull("game"))) },
    ships = json.optJSONObject("ships")?.let(::parseShips),
    turns = json.optJSONObject("turns")?.let(::parseTurns),
    words = json.optJSONObject("words")?.let(::parseWords),
    draw = json.optJSONObject("draw")?.let(::parseDraw),
    numbers = json.optJSONObject("numbers")?.let(::parseNumbers),
    grid = json.optJSONObject("grid")?.let(::parseGrid),
    codeGame = json.optJSONObject("codeGame")?.let(::parseCode),
    slide = json.optJSONObject("slide")?.let { s ->
        fun ints(k: String) = s.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.optInt(it) } }
        SlideView(SlideLevel.from(s.stringOrNull("level")), s.optInt("size", 3), ints("start"), ints("moves").orEmpty(), if (s.isNull("photoId")) null else s.optInt("photoId"))
    },
    bingo = json.optJSONObject("bingo")?.let { b ->
        fun ints(k: String) = b.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.optInt(it) } }
        BingoView(ints("card"), ints("calls"), b.optLong("callMs", 3500), b.longOrNull("endsAt"), ints("winCard"), ints("line"))
    },
    coop = json.optJSONObject("coop")?.let { c ->
        CoopView(
            board = c.optString("board"),
            by = c.optString("by"),
            lives = c.optInt("lives"),
            maxLives = c.optInt("maxLives", 3),
            miss = c.optJSONObject("miss")?.let { m -> CoopMiss(m.optInt("cell"), m.optInt("digit"), m.optBoolean("mine"), m.optInt("seq")) },
            cursors = c.optJSONArray("cursors")?.let { a -> (0 until a.length()).map { a.optInt(it, -1) } }.orEmpty(),
            result = c.stringOrNull("result"),
        )
    }?.takeIf { it.board.isNotEmpty() && it.board.length == it.by.length },
    hockey = json.optJSONObject("hockey")?.let { HockeyScore(it.optInt("mine"), it.optInt("theirs"), it.optInt("target", 7)) },
    serverTime = json.getLong("serverTime"),
    // Servers from before rooms of four send only "opponent".
    others = (json.optJSONArray("others")?.objects() ?: listOfNotNull(json.optJSONObject("opponent")))
        .map { parsePlayer(it, GameKind.from(json.stringOrNull("game"))) },
    winnerName = json.stringOrNull("winnerName"),
    maxPlayers = json.optInt("maxPlayers", 2),
    options = json.optJSONObject("options")?.let { DominoOptions.from(it) },
    tttClassic = json.optJSONObject("options")?.optString("mode") == "classic",
    drawRace = json.optJSONObject("options")?.takeIf { GameKind.from(json.stringOrNull("game")) == GameKind.DRAW }?.optString("mode") == "race",
    sudokuModes = GameKind.from(json.stringOrNull("game")) == GameKind.SUDOKU && json.optJSONObject("options")?.has("mode") == true,
    sudokuShapes = GameKind.from(json.stringOrNull("game")) == GameKind.SUDOKU && json.optJSONObject("options")?.has("shape") == true,
    sudokuShape = com.pippop.game.SudokuShape.from(json.optJSONObject("options")?.takeIf { GameKind.from(json.stringOrNull("game")) == GameKind.SUDOKU }?.optString("shape")),
    shape = com.pippop.game.SudokuShape.from(json.stringOrNull("shape")),
    marks = json.stringOrNull("marks"),
    unknownShape = json.stringOrNull("shape")?.let { key -> com.pippop.game.SudokuShape.entries.none { it.key == key } } == true,
    sudokuTogether = json.optJSONObject("options")?.takeIf { GameKind.from(json.stringOrNull("game")) == GameKind.SUDOKU }?.optString("mode") == "together",
    dotsBoard = json.optJSONObject("options")?.takeIf { GameKind.from(json.stringOrNull("game")) == GameKind.DOTS }?.optString("board")?.takeIf { it.isNotEmpty() } ?: "4x4",
    codeRules = json.optJSONObject("options")?.takeIf { GameKind.from(json.stringOrNull("game")) == GameKind.CODE }?.let { com.pippop.game.code.CodeRules.from(it) } ?: com.pippop.game.code.CodeRules(),
    memoryCards = json.optJSONObject("options")?.takeIf { GameKind.from(json.stringOrNull("game")) == GameKind.MEMORY }?.optInt("cards", 16) ?: 16,
    golfLevel = json.optJSONObject("options")?.takeIf { GameKind.from(json.stringOrNull("game")) == GameKind.GOLF }?.let { GolfLevel.from(it.optString("level")) },
    ladderOptions = json.optJSONObject("options")?.takeIf { GameKind.from(json.stringOrNull("game")) == GameKind.LADDER }?.let { com.pippop.game.words.LadderOptions.clean(it.optInt("length"), it.optInt("timer")) } ?: com.pippop.game.words.LadderOptions(),
    huntOptions = json.optJSONObject("options")?.takeIf { GameKind.from(json.stringOrNull("game")) == GameKind.HUNT }.let { com.pippop.game.words.HuntOptions.from(it) },
    setsOptions = json.optBoolean("setsOptions", json.getString("role") == "host"),
    caps = json.optJSONArray("caps")?.let { a -> (0 until a.length()).mapNotNull { a.optString(it).takeIf { s -> s.isNotEmpty() } } }.orEmpty(),
    sudokuOpener = json.optBoolean("sudokuOpener"),
    memoryPhotos = json.optBoolean("memoryPhotos"),
    memoryDeckPhotos = json.optJSONObject("options")?.takeIf { GameKind.from(json.stringOrNull("game")) == GameKind.MEMORY }?.optString("deck") == "photos",
    memoryPhotoIds = json.optJSONObject("options")?.takeIf { GameKind.from(json.stringOrNull("game")) == GameKind.MEMORY }?.optJSONArray("photos")
        ?.let { a -> (0 until a.length()).map { if (a.isNull(it)) null else a.optInt(it).takeIf { id -> id > 0 } } }.orEmpty(),
    sudokuLevel = json.optJSONObject("options")?.takeIf { GameKind.from(json.stringOrNull("game")) == GameKind.SUDOKU }
        ?.stringOrNull("level")?.let { key -> Difficulty.entries.firstOrNull { it.key == key } },
    inSession = json.getJSONObject("me").has("at"),
)

/** [game] is the room's open game, where players of a one-game room always are. */
private fun parsePlayer(json: JSONObject, game: GameKind) = PlayerInfo(
    name = json.optString("name", "Player"),
    avatar = Avatar.from(json.stringOrNull("avatar")),
    deviceId = json.stringOrNull("deviceId"),
    emoji = json.optJSONObject("emoji")?.let { e ->
        if (e.optString("key") == ChatLines.KEY) {
            ChatLines.clean(e.opt("text") as? String).takeIf { it.isNotEmpty() }?.let { EmojiEvent(null, e.optInt("seq"), it) }
        } else {
            val key = e.optString("key")
            val pack = PackKey.idOf(key)
            if (pack != null) EmojiEvent(null, e.optInt("seq"), pack = pack)
            else Reaction.from(key)?.let { EmojiEvent(it, e.optInt("seq")) }
        }
    },
    ready = json.optBoolean("ready"),
    difficulty = json.stringOrNull("difficulty")?.let { Difficulty.from(it) },
    progress = if (json.isNull("progress")) null else json.optInt("progress"),
    finishMs = json.longOrNull("finishMs"),
    left = json.optBoolean("left"),
    idleMs = json.optLong("idleMs"),
    online = if (json.has("online")) json.optBoolean("online") else null,
    out = json.optBoolean("out"),
    at = if (!json.has("at")) game else json.stringOrNull("at")?.let { key -> GameKind.entries.firstOrNull { it.key == key } },
    pausedMs = if (json.isNull("pausedMs")) null else json.optLong("pausedMs"),
    wantsRestart = json.optBoolean("restart"),
    hard = json.optBoolean("hard"),
    placed = json.optInt("placed"),
    photoId = if (json.isNull("photoId")) null else json.optInt("photoId").takeIf { it > 0 },
)

private fun parseShips(json: JSONObject) = ShipsView(
    turn = json.stringOrNull("turn"),
    myFleet = json.optJSONArray("myFleet").ships(),
    myShots = json.optJSONArray("myShots").shots(),
    theirShots = json.optJSONArray("theirShots").shots(),
    sunkEnemy = json.optJSONArray("sunkEnemy").ships(),
    enemyFleet = if (json.isNull("enemyFleet")) null else json.optJSONArray("enemyFleet").ships(),
    lastShotByMe = json.optJSONObject("lastShot")?.optString("by")?.let { it == "me" },
)

private fun parseDraw(json: JSONObject) = DrawView(
    turn = json.optInt("turn"),
    turns = json.optInt("turns", 4),
    drawing = json.stringOrNull("drawer")?.let { it == "me" },
    word = json.stringOrNull("word"),
    hint = json.stringOrNull("hint"),
    endsAt = json.longOrNull("endsAt"),
    strokes = json.optJSONArray("strokes").objects().map(DrawStroke::from),
    clears = json.optInt("clears"),
    guesses = json.optJSONArray("guesses").objects().map { (it.optString("by") == "me") to it.optString("word") },
    score = json.optInt("score"),
    lastTurn = json.optJSONObject("lastTurn")?.let {
        DrawTurnResult(
            it.optString("word"), it.optBoolean("guessed"), it.optInt("points"), it.optBoolean("drewIt"),
            it.stringOrNull("drawerName"), it.stringOrNull("guesserName"), it.optBoolean("guessedIt"),
            it.optJSONArray("strokes").objects().map(DrawStroke::from),
            it.optJSONArray("rights")?.let { a -> (0 until a.length()).mapNotNull { k -> a.stringOrNullAt(k) } }.orEmpty(),
        )
    },
    drawerName = json.stringOrNull("drawerName"),
    guessers = json.optJSONArray("guesses").objects().map { it.stringOrNull("name") },
    mode = json.stringOrNull("mode") ?: "team",
    gotIt = json.optBoolean("gotIt"),
    scores = json.optJSONArray("scores").objects().map { DrawScore(it.optString("name"), it.optBoolean("me"), it.optInt("points")) },
    rightGuesses = json.optJSONArray("guesses").objects().map { it.optBoolean("right") },
)

private fun JSONArray.stringOrNullAt(i: Int) = if (isNull(i)) null else optString(i)

private fun parseWords(json: JSONObject): WordsView {
    fun guesses(key: String) = json.optJSONArray(key).objects().map { WordGuess(it.stringOrNull("word"), it.optString("score")) }
    return WordsView(
        tries = json.optInt("tries", 6),
        length = json.optInt("length", 5),
        level = WordLevel.from(json.stringOrNull("level")),
        mine = guesses("mine"),
        theirs = guesses("theirs"),
        meDone = json.optBoolean("meDone"),
        theyDone = json.optBoolean("theyDone"),
        answer = json.stringOrNull("answer"),
        others = json.optJSONArray("others").objects().map { o ->
            OtherWords(o.optJSONArray("guesses").objects().map { WordGuess(it.stringOrNull("word"), it.optString("score")) }, o.optBoolean("done"))
        },
    )
}

private fun parseCode(json: JSONObject): CodeView {
    fun rows(key: String) = json.optJSONArray(key).objects().map { CodeGuess(it.stringOrNull("word"), it.optInt("black"), it.optInt("white")) }
    return CodeView(
        phase = json.optString("phase", "set"),
        tries = json.optInt("tries", 10),
        myCode = json.stringOrNull("myCode"),
        theySet = json.optBoolean("theySet"),
        mine = rows("mine"),
        theirs = rows("theirs"),
        meDone = json.optBoolean("meDone"),
        theyDone = json.optBoolean("theyDone"),
        theirCode = json.stringOrNull("theirCode"),
        rules = com.pippop.game.code.CodeRules.from(json),
    )
}

private fun parseGrid(json: JSONObject) = GridView(
    letters = json.stringOrNull("letters"),
    endsAt = json.longOrNull("endsAt"),
    mine = json.optJSONArray("mine")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty(),
    counts = json.optJSONArray("counts")?.let { a -> (0 until a.length()).map { a.optInt(it) } }.orEmpty(),
    results = json.optJSONArray("results")?.objects()?.map { r ->
        GridResult(
            r.optString("who") == "me", r.optString("name"), r.optInt("score"),
            r.optJSONArray("words").objects().map { GridWord(it.optString("word"), it.optBoolean("unique"), it.optInt("points")) },
        )
    },
)

private fun parseNumbers(json: JSONObject): NumbersView {
    fun strings(a: JSONArray?) = a?.let { (0 until it.length()).map { i -> it.optString(i) } }
    val p = json.optJSONObject("puzzle")
    return NumbersView(
        level = NumberLevel.from(json.stringOrNull("level")),
        board = p?.let {
            NumberBoard(
                it.optInt("w"), it.optInt("h"), strings(it.optJSONArray("cells")).orEmpty(),
                it.optJSONArray("blanks")?.let { a -> (0 until a.length()).map { i -> a.optInt(i) } }.orEmpty(),
                it.optJSONArray("bank")?.let { a -> (0 until a.length()).map { i -> a.optInt(i) } }.orEmpty(),
            )
        },
        entries = strings(json.optJSONArray("entries")),
        solution = strings(json.optJSONArray("solution")),
    )
}

private fun parseTurns(json: JSONObject): TurnsView {
    val last = json.optJSONObject("lastMove")
    return TurnsView(
        turn = json.stringOrNull("turn"),
        board = json.stringOrNull("board"),
        winLine = json.optJSONArray("winLine")?.let { a -> (0 until a.length()).map { a.optInt(it) } }.orEmpty(),
        lastMoveByMe = last?.optString("by")?.let { it == "me" },
        lastCell = last?.takeIf { it.has("cell") }?.optInt("cell"),
        lines = json.stringOrNull("lines"),
        boxes = json.stringOrNull("boxes"),
        dotsBoard = json.stringOrNull("dotsBoard") ?: "4x4",
        lastLine = last?.takeIf { it.has("line") }?.optInt("line"),
        faces = json.optJSONArray("faces")?.let { a -> (0 until a.length()).map { if (a.isNull(it)) null else com.pippop.game.memory.CardFace.from(a.optString(it)) } }.orEmpty(),
        owners = json.stringOrNull("owners"),
        turnName = json.stringOrNull("turnName"),
        smallBoards = json.stringOrNull("boards"),
        nextBoard = json.optInt("next", -1).takeIf { it >= 0 },
        dominoes = if (json.has("line")) DominoView.from(json) else null,
        clash = if (json.has("top")) ClashView.from(json) else null,
        ludo = if (json.has("tokens")) LudoView.from(json) else null,
        balloon = if (json.has("pattern")) BalloonView.from(json) else null,
        golf = if (json.has("golf")) GolfView.from(json) else null,
        blocks = if (json.has("blocks")) BlocksView.from(json) else null,
        ladder = if (json.has("chain") && json.has("phase")) com.pippop.game.words.LadderView.from(json) else null,
        hunt = if ((json.has("foundCount") || json.has("words")) && json.has("hintsLeft")) com.pippop.game.words.HuntView.from(json) else null,
    )
}

private fun JSONArray?.objects(): List<JSONObject> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

private fun JSONArray?.ships() = objects().map {
    Ship(it.optInt("x"), it.optInt("y"), it.optInt("len"), it.optBoolean("horizontal"))
}

private fun JSONArray?.shots() = objects().map { Shot(it.optInt("x"), it.optInt("y"), it.optBoolean("hit")) }

/** A fleet as the servers expect it. */
fun List<Ship>.toJson(): JSONArray = JSONArray(
    map { JSONObject().put("x", it.x).put("y", it.y).put("len", it.len).put("horizontal", it.horizontal) },
)

private fun JSONObject.stringOrNull(key: String) = if (isNull(key)) null else getString(key)
private fun JSONObject.longOrNull(key: String) = if (isNull(key)) null else getLong(key)
