package com.pippop.data.nearby

import com.pippop.data.ApiException
import com.pippop.data.Avatar
import com.pippop.data.Difficulty
import com.pippop.data.GameKind
import com.pippop.data.Reaction
import com.pippop.data.SentPuzzle
import com.pippop.data.ChatLines
import com.pippop.data.PackKey
import com.pippop.data.toJson
import com.pippop.game.golf.GolfLevel
import com.pippop.game.Generator
import com.pippop.game.dominoes.DominoMatch
import com.pippop.game.dominoes.DominoOptions
import com.pippop.game.bingo.Bingo
import com.pippop.game.code.CodeBreaker
import com.pippop.game.slide.Slide
import com.pippop.game.slide.SlideLevel
import com.pippop.game.grid.LetterGrid
import com.pippop.game.hockey.Hockey
import org.json.JSONArray
import com.pippop.game.numbers.NumberCross
import com.pippop.game.numbers.NumberLevel
import com.pippop.game.numbers.NumberPuzzle
import com.pippop.game.turns.TurnMatch
import com.pippop.game.words.WordLevel
import com.pippop.game.words.WordList
import com.pippop.game.words.Words
import com.pippop.game.ships.Fleet
import com.pippop.game.ships.Sea
import com.pippop.game.ships.Ship
import com.pippop.game.ships.Shot
import kotlin.random.Random
import org.json.JSONObject
import java.util.UUID

/**
 * The battle rules for a nearby game, run on the host's phone. They match the servers
 * (backend/cloudflare/src/room.js) and produce the same JSON views, so the rest of the
 * app treats a nearby room like an online one.
 */
class LocalRoom(
    val code: String,
    hostName: String,
    hostAvatar: Avatar?,
    val game: GameKind = GameKind.SUDOKU,
    private val generate: (Int) -> Generator.Result = { Generator.generate(it) },
) {
    /** What a player last said with one tap: a reaction's key, or [ChatLines.KEY] with its words in [text]. */
    class Said(val key: String, val seq: Int, val text: String? = null)

    class Player(val id: String, val name: String, var avatar: Avatar?) {
        /** The phone this player is on, so it gets this seat back if it joins again. */
        var deviceId: String? = null
        var ready = false
        var difficulty: Difficulty? = null
        var board: String? = null
        // Number Cross: one entry per blank
        var entries: List<String> = emptyList()
        // Letter Grid: the words found this round
        var found: List<String> = emptyList()
        var progress = 0
        var finishedAt: Long? = null
        var left = false
        var connected = true
        var awaySince: Long? = null
        var emoji: Said? = null
        var emojiAt = 0L
        // Ship Battle
        var pendingFleet: List<Ship>? = null
        var fleet: List<Ship> = emptyList()
        var shots: List<Shot> = emptyList()
        // Word Race: (word, colours) per guess
        var guesses: List<Pair<String, String>> = emptyList()
        // Code Breaker: the code this player set
        var code: String? = null
        // Slide Race: every slide so far
        var slideMoves: List<Int> = emptyList()
        // Bingo: this player's card
        var card: List<Int> = emptyList()
        var solved = false
        /** Left or lost their connection during the match being played, which goes on without them. */
        var out = false
        /** The game this player's screen is on, or null in the menu. */
        var at: GameKind? = null
        /** Paused mid-match: the match waits for them until then. */
        var pausedUntil: Long? = null
        /** Asked to start this match again. */
        var restart = false
        /** Word Race: playing in hard mode. */
        var hard = false
        /** Sudoku together: the digits this player put in. */
        var placed = 0
        /** Their app plays Sudoku boards of joined grids. */
        var bigSudoku = false
        /** Their app plays the layouts added after the first joined ones ("sudoku-layouts"). */
        var sudokuLayouts = false
        /** Their app plays Sudoku where whoever opened the game picks the level. */
        var sudokuOpener = false
        /** Their app shows Memory Pairs cards with the players' own photos ("memory-photos"). */
        var memoryPhotos = false
        /** Their photo (a small JPEG as base64) and its id; kept here, never in a room state. Goes with them when they leave. */
        var face: String? = null
        var photoId: Int? = null
        /** When they last set or removed it, for the pace limit. */
        var faceAt: Long? = null
    }

    var status = "waiting"
        private set
    var startAt: Long? = null
        private set
    private var version = 0
    private var difficulty: Difficulty? = null
    private var round = 0
    private var puzzle: String? = null
    private var solution: String? = null
    private var winner: String? = null
    private var endReason: String? = null
    private var emojiSeq = 0

    /** Until when a reaction like Kylian Dictador owns the game: no other reaction meanwhile. */
    private var takenOverUntil = 0L
    private var turn: String? = null
    private var lastShot: Pair<String, Shot>? = null
    // Turn games
    private var firstTurn: String? = null
    private var turnMatch: TurnMatch? = null
    private var ladderOptions = com.pippop.game.words.LadderOptions()
    /** Word Hunt's rules (never a seed: each round makes its own). */
    private var huntOptions = com.pippop.game.words.HuntOptions()
    /** The host's Dominoes rules for the next match. */
    var options = DominoOptions()
        private set
    /** Number Cross: the host's level, the puzzle being played, and the one sent with the host's Ready. */
    var numberLevel = NumberLevel.EASY
        private set
    /** Tic-Tac-Toe: the host chose normal 3 × 3 instead of Ultimate. */
    var tttClassic = false
    /** Dots & Boxes' board. */
    var dotsBoard = "4x4"
    /** Code Breaker's settings. */
    var codeRules = com.pippop.game.code.CodeRules()
    /** Memory Pairs' deck size. */
    var memoryCards = com.pippop.game.memory.MemoryMatch.CARDS
        private set
    /** Word Race: the host's level (the length of the word). */
    var wordLevel = WordLevel.MEDIUM
        private set
    private var numbers: NumberPuzzle? = null
    private var nextPuzzle: NumberPuzzle? = null
    // Word Race
    private var answer: String? = null
    // Draw & Guess
    private var drawTurn = 0
    private var drawer = HOST
    private var drawWord = ""
    private val usedWords = mutableListOf<String>()
    private var strokes = mutableListOf<JSONObject>()
    private var drawClears = 0
    private var drawGuesses = mutableListOf<Pair<String, String>>()
    private var drawScore = 0
    /** Draw & Guess: "team" (one score) or "race" (everyone else guesses at once, each their own score). */
    var drawMode = "team"
    private var drawRaceMode = "team"
    private val drawScores = mutableMapOf<String, Int>()
    /** The race: who got this turn's word, in order. */
    private var drawRight = mutableListOf<String>()
    private var lastDrawTurn: JSONObject? = null
    private var turnEndsAt = 0L
    private var drawTurns = DRAW_TURNS
    /** Sudoku: everyone fills one grid ("together") instead of racing on their own. */
    var sudokuTogether = false
        private set
    /** Sudoku: how the next round's grids are joined, and how this round's are. */
    var sudokuShape = com.pippop.game.SudokuShape.CLASSIC
        private set
    /** Sudoku: the level the opener picked for the next round (used while [openerMode]). */
    var sudokuLevel = Difficulty.MEDIUM
        private set
    private var roundShape = com.pippop.game.SudokuShape.CLASSIC
    /** A phone-made puzzle from the opener's phone, with the layout and level it was made for. */
    private var nextBig: NextBig? = null
    private class NextBig(val shape: com.pippop.game.SudokuShape, val level: Difficulty, val made: SentPuzzle)
    /** Sudoku: what this round's Jigsaw, Sums or Hidden word puzzle carries besides its numbers. */
    private var marks: String? = null
    private var coop: Coop? = null

    /** Sudoku together's shared grid: digits, who put each one ('.' for none), lives, last miss, cursors. */
    private class Coop(var board: String, var by: String, val maxLives: Int) {
        var lives = maxLives
        var miss: JSONObject? = null
        var missBy: String? = null
        var missSeq = 0
        val cursors = mutableMapOf<String, Int>()
        var result: String? = null
    }

    /** The players a match started with, in seat order. */
    private var inMatch: List<String> = listOf(HOST, GUEST)
    val players = mutableMapOf<String, Player?>(HOST to newPlayer(hostName, hostAvatar).also { it.bigSudoku = true; it.sudokuLayouts = true; it.sudokuOpener = true; it.memoryPhotos = true }, GUEST to null, P3 to null, P4 to null)

    fun playerId(role: String) = players.getValue(role)!!.id

    /** Roles with a player in them (gone ones included until the lobby clears them). */
    fun seated() = ROLES.filter { players[it] != null }

    /** Players still in the room, wherever they are in it. */
    private fun inRoom() = seated().filter { !players.getValue(it)!!.left }

    /** Players in the room who are at the open game (not in the menu or elsewhere). */
    internal fun present() = inRoom().filter { player(it).at == game }

    /** Who sets the open game's options: whoever opened it (the host at first). */
    private var openedBy = HOST

    /** Players still playing this match. */
    private fun playing() = inMatch.filter { r -> players[r]?.let { !it.left && !it.out } == true }

    /** The other players as [role] sees them: seat order starting after their own seat. */
    fun others(role: String): List<String> {
        val roles = seated()
        val i = roles.indexOf(role)
        return roles.drop(i + 1) + roles.take(maxOf(i, 0))
    }

    internal fun player(role: String) = players.getValue(role)!!

    /**
     * Joins as guest, or reconnects when [playerId] belongs to the room. Returns the role.
     * [games] lists the games the joining app knows (null for apps that predate the list).
     */
    fun join(name: String, avatar: Avatar?, playerId: String?, games: List<String>? = null, deviceId: String? = null): String {
        if (status == "closed") throw ApiException("The host closed this game.", fatal = true, reason = "closed")
        if (game.key !in (games ?: OLD_APP_GAMES)) {
            throw ApiException("This game needs the latest Pip & Pop. Update the app to join.", fatal = true, reason = "update_needed")
        }
        val big = games?.contains(BIG_SUDOKU) == true
        val layouts = games?.contains(SUDOKU_LAYOUTS) == true
        val opener = games?.contains(SUDOKU_OPENER) == true
        val photos = games?.contains(MEMORY_PHOTOS) == true
        players.entries.firstOrNull { it.value?.id == playerId && playerId != null }?.let { it.value?.bigSudoku = big; it.value?.sudokuLayouts = layouts; it.value?.sudokuOpener = opener; it.value?.memoryPhotos = photos; return it.key }
        // The same phone coming back without its player id gets its own seat back, not a second one beside it.
        if (deviceId != null) players.entries.firstOrNull { it.value?.let { p -> !p.left && p.deviceId == deviceId } == true }?.let { it.value?.bigSudoku = big; it.value?.sudokuLayouts = layouts; it.value?.sudokuOpener = opener; it.value?.memoryPhotos = photos; return it.key }
        if (playerId != null) throw ApiException("You're not in this game.", fatal = true, reason = "not_member")
        val max = game.maxPlayers
        val seat = ROLES.subList(1, max).firstOrNull { players[it]?.left != false }
            ?: throw ApiException(if (max == 2) "This game already has two players." else "This game is full: $max players.", fatal = true, reason = "full")
        if (status == "started") throw ApiException("A game is being played. Join when it ends.", fatal = true, reason = "busy")
        players[seat] = newPlayer(name, avatar).also { it.deviceId = deviceId; it.bigSudoku = big; it.sudokuLayouts = layouts; it.sudokuOpener = opener; it.memoryPhotos = photos }
        // Everyone gets ready again, so the newcomer is part of the next round.
        for (r in seated()) player(r).apply { this.ready = false; difficulty = null }
        if (status == "waiting") status = "lobby"
        version++
        return seat
    }

    /** Throws unless there is someone to play with; used by every "ready". */
    private fun checkCanReady() {
        if (status != "lobby" && status != "finished") {
            throw ApiException("You can only get ready in the lobby or after a game.")
        }
        if (present().size < 2) {
            if (inRoom().size > 1) throw ApiException("Waiting for the others to come to this game.")
            throw ApiException(if (seated().size > 1) "The other player has left." else "Waiting for someone to join.")
        }
    }

    /** Whether every player in the room is ready (and there are at least two). */
    private fun allReady() = present().let { roles -> roles.size >= 2 && roles.all { player(it).ready } }

    /** Starts a match with everyone in the room; [reset] runs on each of them. */
    private fun beginMatch(startTime: Long, reset: (Player) -> Unit = {}) {
        inMatch = present()
        round++
        status = "started"
        startAt = startTime
        winner = null
        endReason = null
        for (r in inMatch) player(r).apply {
            ready = false
            difficulty = null
            finishedAt = null
            out = false
            reset(this)
        }
    }

    /**
     * Ready for a level (or not). On any layout but Classic the opener's Ready carries [big], a
     * puzzle of their level made on their phone, and the round waits for it.
     */
    fun setReady(role: String, ready: Boolean, level: Difficulty?, now: Long, big: SentPuzzle? = null) {
        checkCanReady()
        val me = player(role)
        val opener = openerMode()
        if (!ready) {
            me.ready = false
            me.difficulty = null
        } else {
            if (opener && role == openedBy && level != null && level != sudokuLevel) {
                // The opener's Ready may carry a new level (the result's level buttons): it is the room's, and the others get ready again.
                sudokuLevel = level
                nextBig = null
                for (r in seated()) player(r).ready = false
            }
            // Where the opener picks, everyone's Ready is for the opener's level, whatever they tapped.
            val chosen = (if (opener) sudokuLevel else level) ?: throw ApiException("Choose a difficulty level.")
            if (sudokuShape.phoneMade) {
                val added = sudokuShape.added
                present().firstOrNull { !(if (added) player(it).sudokuLayouts else player(it).bigSudoku) }
                    ?.let { throw ApiException("${player(it).name} needs the latest Pip & Pop for ${if (added) "this layout" else "big boards"}.") }
                if (role == openedBy) {
                    val sent = big ?: throw ApiException("Update Pip & Pop to play big boards.")
                    sudokuShape.check(sent.puzzle, sent.solution, sent.marks)?.let { throw ApiException(it) }
                    nextBig = NextBig(sudokuShape, chosen, sent.copy(marks = sent.marks?.takeIf { it.isNotEmpty() }))
                }
            }
            me.ready = true
            me.difficulty = chosen
        }
        val levels = if (opener) setOf(sudokuLevel) else present().map { player(it).difficulty }.toSet()
        val puzzleIn = !sudokuShape.phoneMade || nextBig?.let { it.shape == sudokuShape && it.level == levels.firstOrNull() } == true
        if (allReady() && levels.size == 1 && puzzleIn) startRound(now)
        version++
    }

    /**
     * Sudoku where whoever opened the game picks the level and the others only tap Ready: while every
     * player in the room has the "sudoku-opener" token. With any app lacking it, taps must match.
     */
    internal fun openerMode() = game == GameKind.SUDOKU && inRoom().all { player(it).sudokuOpener }

    /**
     * Memory Pairs with the players' own photos: every player in the room has the "memory-photos" token. With anyone
     * lacking it the deck is the animals, whatever was chosen, and no photo is sent. As on the server (room.js).
     */
    internal fun memoryPhotosAllowed() = game == GameKind.MEMORY && inRoom().all { player(it).memoryPhotos }

    private fun startRound(now: Long) {
        val level = if (openerMode()) sudokuLevel else host.difficulty!!
        val made = nextBig
        val generated = if (sudokuShape.phoneMade && made != null) Generator.Result(made.made.puzzle, made.made.solution) else generate(level.holes)
        roundShape = if (made != null && sudokuShape.phoneMade) made.shape else com.pippop.game.SudokuShape.CLASSIC
        marks = if (sudokuShape.phoneMade) made?.made?.marks else null
        nextBig = null
        difficulty = level
        puzzle = generated.puzzle
        solution = generated.solution
        coop = if (sudokuTogether) Coop(generated.puzzle, ".".repeat(generated.puzzle.length), if (roundShape.joined) COOP_LIVES_BIG else COOP_LIVES) else null
        beginMatch(now + COUNTDOWN_MS) {
            it.board = generated.puzzle
            it.progress = 0
            it.placed = 0
        }
    }

    private fun coopRunning(now: Long) = game == GameKind.SUDOKU && coop != null && status == "started" && now >= (startAt ?: Long.MAX_VALUE)

    /** Sudoku together: puts [digit] in [cell] of the shared grid. False when someone filled it first. */
    fun coopPlace(role: String, cell: Int, digit: Int, now: Long): Boolean {
        val c = coop
        if (c == null || !coopRunning(now)) throw ApiException("The game is not running.")
        if (role !in playing()) throw ApiException("You're not in this game.")
        if (cell !in c.board.indices || digit !in 1..9) throw ApiException("Invalid move.")
        if (c.board[cell] != '0') return false
        val answer = solution!!
        if (answer[cell] == '0' + digit) {
            c.board = c.board.replaceRange(cell, cell + 1, digit.toString())
            c.by = c.by.replaceRange(cell, cell + 1, MARKS.getValue(role).toString())
            player(role).placed++
            val progress = progressOf(c.board, puzzle!!, answer)
            for (r in inMatch) players[r]?.progress = progress
            if (c.board == answer) {
                c.result = "won"
                for (r in playing()) player(r).finishedAt = now
                endMatch(null, "solvedTogether")
            }
        } else {
            c.lives = maxOf(0, c.lives - 1)
            c.missSeq++
            c.missBy = role
            c.miss = JSONObject().put("cell", cell).put("digit", digit).put("seq", c.missSeq)
            if (c.lives == 0) {
                c.result = "lost"
                for (r in playing()) player(r).finishedAt = now
                endMatch(null, "outOfLives")
            }
        }
        version++
        return true
    }

    /** Sudoku together: shows everyone which square [role] is on (-1: none). */
    fun coopCursor(role: String, cell: Int, now: Long): Boolean {
        val c = coop
        if (c == null || !coopRunning(now) || role !in playing()) return false
        if (cell < -1 || cell >= c.board.length) throw ApiException("Invalid square.")
        if (c.cursors[role] == cell) return false
        c.cursors[role] = cell
        version++
        return true
    }

    private fun coopResult() = if (game == GameKind.SUDOKU && status == "finished") coop?.result else null

    private fun coopView(role: String, shown: String): Any {
        val c = coop
        if (game != GameKind.SUDOKU || c == null || shown == "countdown") return JSONObject.NULL
        val order = others(role)
        val by = c.by.map { mark ->
            if (mark == '.') '.' else {
                val r = MARKS.entries.first { it.value == mark }.key
                if (r == role) 'm' else ('1' + maxOf(order.indexOf(r), 0))
            }
        }.joinToString("")
        return JSONObject()
            .put("board", c.board)
            .put("by", by)
            .put("lives", c.lives)
            .put("maxLives", c.maxLives)
            .put("miss", c.miss?.let { JSONObject(it.toString()).put("mine", c.missBy == role) } ?: JSONObject.NULL)
            .put("cursors", org.json.JSONArray(order.map { c.cursors[it] ?: -1 }))
            .put("result", c.result ?: JSONObject.NULL)
    }

    /** Ship Battle: ready with a fleet. The battle starts when both fleets are in. */
    fun setShipsReady(role: String, ready: Boolean, fleet: List<Ship>, now: Long, random: Random = Random.Default) {
        checkCanReady()
        val me = player(role)
        if (!ready) {
            me.ready = false
            me.pendingFleet = null
        } else {
            try {
                Fleet.validate(fleet)
            } catch (e: IllegalArgumentException) {
                throw ApiException(e.message ?: "Invalid fleet.")
            }
            me.pendingFleet = fleet
            me.ready = true
        }
        if (allReady()) {
            turn = if (random.nextBoolean()) HOST else GUEST
            lastShot = null
            beginMatch(now) { p ->
                p.fleet = p.pendingFleet!!
                p.pendingFleet = null
                p.shots = emptyList()
                p.progress = 0
            }
        }
        version++
    }

    /** Ship Battle: fire at the other player's sea; a hit fires again. */
    fun fire(role: String, x: Int, y: Int, now: Long) {
        if (game != GameKind.SHIPS || status != "started") throw ApiException("The game isn't running.")
        if (turn != role) throw ApiException("It's not your turn.")
        if (x !in 0 until Sea.SIZE || y !in 0 until Sea.SIZE) throw ApiException("Fire inside the sea.")
        val me = players.getValue(role)!!
        val enemy = players.getValue(other(role))!!
        if (me.shots.any { it.x == x && it.y == y }) throw ApiException("You already fired there.")
        val hit = enemy.fleet.any { Sea.cell(x, y) in it.cells }
        val shot = Shot(x, y, hit)
        me.shots = me.shots + shot
        lastShot = role to shot
        val hits = me.shots.count { it.hit }
        me.progress = hits * 100 / Sea.FLEET_CELLS
        if (hits == Sea.FLEET_CELLS) {
            me.finishedAt = now
            endMatch(role, "sunk")
        } else if (!hit) {
            turn = other(role)
        }
        version++
    }

    /** Turn games: ready (or not) for the next round; the starting player moves one seat on. */
    fun setTurnReady(role: String, ready: Boolean, now: Long, random: Random = Random.Default) {
        checkCanReady()
        if (ready && memoryPhotosOn()) {
            val missing = memoryPics().count { it == null }
            if (missing > 0) throw ApiException("Choose $missing more ${if (missing == 1) "photo" else "photos"} to start.")
        }
        if (ready && game == GameKind.LADDER && !com.pippop.game.words.WordLadder.loaded) throw ApiException("Still getting the words ready. Try again in a moment.")
        player(role).ready = ready
        if (allReady()) {
            val roles = present()
            val first = firstTurn?.let { nextOf(it, roles) } ?: if (roles.size == 2) roles[if (random.nextBoolean()) 0 else 1] else roles[random.nextInt(roles.size)]
            // Word Hunt is a race: a countdown, then everyone claims at once; its clock starts at startAt and each round gets a new seed.
            val race = game == GameKind.HUNT
            val startTime = if (race) now + COUNTDOWN_MS else now
            val match = TurnMatch.start(game, random, roles.map { MARKS.getValue(it) }, options, tttClassic, golfLevel, memoryCards, dotsBoard, memoryPhotosOn(), ladderOptions, huntOptions, startTime)
            // Dominoes picks its own first player (the highest double).
            val starter = match.firstMark?.let { roleOfMark(it) } ?: first
            firstTurn = starter
            // Word Ladder has no turn until both words are picked; its coin flip decides who moves first.
            turn = if (game == GameKind.LADDER || race) null else starter
            turnMatch = match
            beginMatch(startTime)
        }
        version++
    }

    /** Turn games: plays [move] ({"col"}, {"line"}, {"card"} or {"cell"}) for [role]. */
    fun move(role: String, move: JSONObject, now: Long) {
        val match = turnMatch
        if (!game.turnBased || status != "started" || match == null) throw ApiException("The game is not running.")
        // Word Ladder checks the turn itself (it also says when the words are not both in yet).
        if (game == GameKind.HUNT) return huntMove(role, move, now)
        if (game != GameKind.LADDER && turn != role) throw ApiException("It's not your turn.")
        val result = try {
            match.play(MARKS.getValue(role), move, now)
        } catch (e: IllegalArgumentException) {
            throw ApiException(e.message ?: "That move isn't allowed.")
        }
        if (result.over) {
            val winnerRole = MARKS.entries.firstOrNull { it.value == result.winner }?.key
            winnerRole?.let { players.getValue(it)!!.finishedAt = now }
            endMatch(winnerRole, if (winnerRole != null) result.reason ?: "won" else "draw")
        } else if (result.turn != null) {
            turn = roleOfMark(result.turn)
        } else if (!result.again) {
            turn = nextOf(role, playing())
        }
        version++
    }

    /** Word Hunt: a race, so there is no turn. [move] is {r1, c1, r2, c2} (a claim) or {hint: true}. */
    private fun huntMove(role: String, move: JSONObject, now: Long) {
        val match = turnMatch as com.pippop.game.words.HuntMatch
        if (role !in playing()) throw ApiException("You're not in this game.")
        // A claim that comes after the time is up ends the round (the host's clock decides, not the phone's).
        if (match.tick(now)) {
            finishHunt(match, now)
            version++
            return
        }
        val result = try {
            match.play(MARKS.getValue(role), move, now)
        } catch (e: IllegalArgumentException) {
            throw ApiException(e.message ?: "That move isn't allowed.")
        }
        if (result.over) finishHunt(match, now)
        version++
    }

    /** The round is over: the top score wins, a tie for the top is a draw (the results are in the turns view). */
    private fun finishHunt(match: com.pippop.game.words.HuntMatch, now: Long) {
        val winnerRole = match.winner?.let { roleOfMark(it) }
        winnerRole?.let { players.getValue(it)!!.finishedAt = now }
        endMatch(winnerRole, if (winnerRole != null) match.reason ?: "won" else "draw")
    }

    /**
     * Word Ladder: [role] secretly picks [word]. The other phone's pick is in no view until both
     * are in; then the coin flip sets who moves first (the room's turn follows the ladder's own).
     */
    fun pickWord(role: String, word: String, now: Long) {
        val match = turnMatch as? com.pippop.game.words.LadderMatch
        if (game != GameKind.LADDER || status != "started" || match == null) throw ApiException("The game is not running.")
        if (role !in playing()) throw ApiException("You're not in this game.")
        val result = try {
            match.setPick(MARKS.getValue(role), word, now)
        } catch (e: IllegalArgumentException) {
            throw ApiException(e.message ?: "That word isn't allowed.")
        }
        if (result.over) {
            val winnerRole = MARKS.entries.firstOrNull { it.value == result.winner }?.key
            winnerRole?.let { players.getValue(it)!!.finishedAt = now }
            endMatch(winnerRole, result.reason ?: "won")
        } else if (match.revealed) {
            turn = match.turn?.let { roleOfMark(it) }
        }
        version++
    }

    private fun roleOfMark(mark: Char) = MARKS.entries.first { it.value == mark }.key

    /** The host's choices for the next match (Dominoes: teams, drawing, points target). Everyone gets ready again. */
    fun setOptions(role: String, options: JSONObject) {
        if (role != openedBy) {
            throw ApiException(if (openedBy == HOST) "Only the host can change the rules." else "Only ${player(openedBy).name} can change the rules: they opened this game.")
        }
        if (status != "waiting" && status != "lobby" && status != "finished") throw ApiException("The rules can only change between matches.")
        when (game) {
            GameKind.DOMINOES -> this.options = DominoOptions.from(options)
            GameKind.NUMBERS -> numberLevel = NumberLevel.from(options.optString("level"))
            GameKind.WORDS -> wordLevel = WordLevel.from(options.optString("level"))
            GameKind.SLIDE -> slideLevel = SlideLevel.from(options.optString("level"))
            GameKind.TTT -> tttClassic = options.optString("mode") == "classic"
            GameKind.GOLF -> golfLevel = GolfLevel.from(options.optString("level"))
            GameKind.LADDER -> ladderOptions = com.pippop.game.words.LadderOptions.clean(options.optInt("length"), options.optInt("timer"))
            GameKind.HUNT -> huntOptions = com.pippop.game.words.HuntOptions.from(options)
            GameKind.CODE -> codeRules = com.pippop.game.code.CodeRules.from(options)
            GameKind.DOTS -> dotsBoard = com.pippop.game.dots.DotsShape.from(options.optString("board")).key
            GameKind.DRAW -> drawMode = if (options.optString("mode") == "race") "race" else "team"
            GameKind.SUDOKU -> {
                sudokuTogether = options.optString("mode") == "together"
                sudokuShape = com.pippop.game.SudokuShape.from(options.optString("shape"))
                // The level is the opener's to keep when a call (an older app's) leaves it out.
                Difficulty.entries.firstOrNull { it.key == options.optString("level") }?.let { sudokuLevel = it }
                nextBig = null
            }
            GameKind.MEMORY -> {
                // The deck's pictures are the opener's to keep when a call (an older app's) leaves them out.
                val photos = if (options.has("deck")) options.optString("deck") == "photos" else memoryDeckPhotos
                // Only a call that asks for the photos is refused; a deck kept from before (an old phone joined since) stays.
                if (options.optString("deck") == "photos" && !memoryPhotosAllowed()) throw ApiException("Your photos need the latest Pip & Pop on every phone.")
                val cards = options.optInt("cards").takeIf { it in com.pippop.game.memory.MemoryMatch.DECKS } ?: com.pippop.game.memory.MemoryMatch.CARDS
                // Another deck or another size takes the photos away; the opener picks again.
                if (cards != memoryCards || photos != memoryDeckPhotos) { memoryPicIds.clear(); memoryPicStore.clear() }
                memoryCards = cards
                memoryDeckPhotos = photos
            }
            else -> throw ApiException("This game has no options.")
        }
        for (r in seated()) player(r).ready = false
        version++
    }

    /** Whether [role] shares the win: they won, or (Dominoes teams) their partner did. */
    private fun wonWith(role: String): Boolean {
        val w = winner ?: return false
        if (w == role) return true
        val match = turnMatch as? DominoMatch ?: return false
        return game == GameKind.DOMINOES && match.teams && match.sameSide(MARKS.getValue(w), MARKS.getValue(role))
    }

    /** The winner's name, or both partners' names for a Dominoes team. */
    private fun winnerNames() = seated().filter { wonWith(it) }.joinToString(" & ") { player(it).name }.ifEmpty { null }

    /** The seat after [role], round the table, that is in [allowed]. */
    private fun nextOf(role: String, allowed: List<String>): String {
        var i = ROLES.indexOf(role)
        repeat(ROLES.size) {
            i = (i + 1) % ROLES.size
            if (ROLES[i] in allowed) return ROLES[i]
        }
        return allowed.first()
    }

    /** Word Race: ready (or not) for the next round; it starts with a countdown when both are. */
    fun setWordsReady(role: String, ready: Boolean, now: Long, random: Random = Random.Default) {
        checkCanReady()
        player(role).ready = ready
        if (allReady()) {
            answer = WordList.random(wordLevel, random)
            beginMatch(now + COUNTDOWN_MS) {
                it.guesses = emptyList()
                it.hard = false
                it.solved = false
            }
        }
        version++
    }

    /** Word Race: one guess at the secret word. */
    fun guessWord(role: String, guess: String, now: Long, hard: Boolean = false) {
        val secret = answer
        val start = startAt
        if (game != GameKind.WORDS || status != "started" || secret == null || start == null) throw ApiException("The game is not running.")
        if (now < start) throw ApiException("Wait for the countdown.")
        val me = player(role)
        if (role !in playing()) throw ApiException("You are not in this round.")
        if (me.finishedAt != null) throw ApiException("You are done with this word.")
        val word = guess.lowercase()
        if (word.length != secret.length || !Regex("[a-z]+").matches(word)) throw ApiException("Guess a ${secret.length}-letter word.")
        if (!WordList.isWord(word)) throw ApiException("\"${word.uppercase()}\" isn't in the word list.")
        // Hard mode: once on, every letter found must be used again.
        if (hard) me.hard = true
        if (me.hard) Words.hardMiss(me.guesses, word)?.let { throw ApiException("$it (hard mode).") }
        val colours = Words.score(word, secret)
        me.guesses = me.guesses + (word to colours)
        if (colours == "g".repeat(secret.length)) {
            me.solved = true
            me.finishedAt = now
        } else if (me.guesses.size >= Words.TRIES) {
            me.finishedAt = now
        }
        decideWords()
        version++
    }

    /** Ends the round once nobody can change the result any more (as on the server). */
    private fun decideWords() {
        val roles = playing()
        // The best solver so far: fewest tries, then the fastest.
        val best = roles.filter { player(it).solved }
            .minWithOrNull(compareBy<String>({ player(it).guesses.size }, { player(it).finishedAt ?: Long.MAX_VALUE }))
        val open = roles.filter { player(it).finishedAt == null }
        if (best == null) {
            if (open.isEmpty()) endMatch(null, "draw")
            return
        }
        // Someone still guessing could only win by solving in fewer tries than the best.
        if (open.all { player(it).guesses.size + 1 >= player(best).guesses.size }) endMatch(best, "solved")
    }

    private fun wordsView(role: String, shown: String): JSONObject {
        val me = player(role)
        val opponent = others(role).firstOrNull()?.let { player(it) }
        val over = shown == "finished"
        val showWords = shown == "playing" || over
        fun rows(p: Player?, withWords: Boolean) = org.json.JSONArray(
            if (!showWords || p == null) emptyList()
            else p.guesses.map { (w, sc) -> JSONObject().put("score", sc).apply { if (withWords) put("word", w) } },
        )
        return JSONObject()
            .put("tries", Words.TRIES)
            .put("length", answer?.length ?: wordLevel.lengths.first())
            .put("level", wordLevel.key)
            .put("mine", rows(me, true))
            .put("theirs", rows(opponent, over))
            .put("meDone", me.finishedAt != null)
            .put("theyDone", opponent?.finishedAt != null)
            .put("answer", if (over) answer ?: JSONObject.NULL else JSONObject.NULL)
            .put(
                "others",
                org.json.JSONArray(others(role).map { r -> JSONObject().put("guesses", rows(player(r), over)).put("done", player(r).finishedAt != null) }),
            )
    }

    /** Draw & Guess: ready (or not) for a match of [DRAW_TURNS] turns; the drawer swaps every turn. */
    // Letter Grid: the letters being played, the next grid from the host, when time is up, and the results.
    private var letters: String? = null
    private var nextGrid: String? = null
    private var gridEndsAt = 0L
    private var gridResults: JSONArray? = null

    /** Letter Grid: ready (or not); the host's Ready carries the grid. The round lasts [LetterGrid.ROUND_MS]. */
    fun setGridReady(role: String, ready: Boolean, grid: String?, now: Long) {
        checkCanReady()
        player(role).ready = ready
        if (role == HOST) {
            nextGrid = if (!ready) null else grid?.lowercase()?.takeIf { Regex("[a-z]{16}").matches(it) } ?: run {
                player(role).ready = false
                throw ApiException("The grid is not valid.")
            }
        }
        val next = nextGrid
        if (allReady() && next != null) {
            nextGrid = null
            letters = next
            gridResults = null
            beginMatch(now + COUNTDOWN_MS) { it.found = emptyList() }
            gridEndsAt = now + COUNTDOWN_MS + LetterGrid.ROUND_MS
        }
        version++
    }

    /** Letter Grid: a word found by [role]. */
    fun findWord(role: String, word: String, now: Long) {
        val start = startAt
        val l = letters
        if (game != GameKind.GRID || status != "started" || start == null || l == null) throw ApiException("The game is not running.")
        if (now < start) throw ApiException("Wait for the countdown.")
        if (now >= gridEndsAt) throw ApiException("Time's up.")
        if (role !in playing()) throw ApiException("You are not in this round.")
        val w = word.lowercase()
        LetterGrid.problem(l, w)?.let { throw ApiException(it) }
        val me = player(role)
        if (w in me.found) throw ApiException("You already found that one.")
        me.found = me.found + w
        version++
    }

    /** Letter Grid: time is up; unique words score double; the top score wins (a tie for it is a draw). */
    private fun finishGrid() {
        val roles = inMatch.filter { players[it] != null }
        val seen = roles.flatMap { player(it).found }.groupingBy { it }.eachCount()
        val scores = roles.associateWith { r -> player(r).found.sumOf { LetterGrid.points(it) * if (seen[it] == 1) 2 else 1 } }
        gridResults = JSONArray(roles.map { r ->
            JSONObject().put("role", r).put("score", scores.getValue(r)).put(
                "words",
                JSONArray(player(r).found.map { w ->
                    val unique = seen[w] == 1
                    JSONObject().put("word", w).put("unique", unique).put("points", LetterGrid.points(w) * if (unique) 2 else 1)
                }),
            )
        })
        val ranked = roles.sortedByDescending { scores.getValue(it) }
        val tie = ranked.size > 1 && scores.getValue(ranked[0]) == scores.getValue(ranked[1])
        endMatch(if (tie) null else ranked.firstOrNull(), if (tie) "draw" else "score")
    }

    private fun gridView(role: String, shown: String): JSONObject {
        val show = shown == "playing" || shown == "finished"
        val results = gridResults
        return JSONObject()
            .put("letters", if (show) letters ?: JSONObject.NULL else JSONObject.NULL)
            .put("endsAt", if (gridEndsAt > 0) gridEndsAt else JSONObject.NULL)
            .put("mine", JSONArray(player(role).found))
            .put("counts", JSONArray(others(role).map { player(it).found.size }))
            .put(
                "results",
                if (results == null) JSONObject.NULL else JSONArray(
                    (listOf(role) + others(role)).mapNotNull { r ->
                        (0 until results.length()).map { results.getJSONObject(it) }.firstOrNull { it.getString("role") == r }?.let {
                            JSONObject().put("who", if (r == role) "me" else "other").put("name", player(r).name)
                                .put("score", it.getInt("score")).put("words", it.getJSONArray("words"))
                        }
                    },
                ),
            )
    }

    // Slide Race: the host's level, the start being played and the next one from the host.
    var slideLevel = SlideLevel.EASY
    /** Slide Race: the photo every phone slides (a small JPEG as base64), and its id. */
    var slidePhoto: String? = null
        private set
    private var slidePhotoId = 0

    /** Slide Race: the opener sets (or with null removes) the photo, between matches. As on the server. */
    fun setSlidePhoto(role: String, photo: String?) {
        if (game != GameKind.SLIDE) throw ApiException("Only Slide Race has a photo.")
        if (role != openedBy) throw ApiException("Only whoever opened the game can pick the photo.")
        if (status == "started") throw ApiException("The photo can only change between games.")
        slidePhoto = photo?.takeIf { it.isNotEmpty() }?.also {
            if (it.length > MAX_PHOTO || !it.all { c -> c.isLetterOrDigit() || c == '+' || c == '/' || c == '=' }) throw ApiException("That photo is too big.")
        }
        slidePhotoId++
        for (r in seated()) player(r).ready = false
        version++
    }

    private var faceSeq = 0

    /** Memory Pairs: the opener chose the players' photos for the deck (kept while the room is not allowed them; see [memoryPhotosOn]). */
    var memoryDeckPhotos = false
        private set

    /** Memory Pairs: the photos of the deck by id, kept here and never in a room state; the ids of the places, in [memoryPicIds]. */
    private val memoryPicStore = mutableMapOf<Int, String>()
    private val memoryPicIds = mutableMapOf<Int, Int>()
    private var memSeq = 0
    private var memoryPicAt: Long? = null

    /** How many photos this room holds in memory (for tests: it must follow the ids). */
    internal val memoryPicsKept get() = memoryPicStore.size

    /** Whether the deck is the players' photos now: chosen, and allowed ([memoryPhotosAllowed]). */
    internal fun memoryPhotosOn() = game == GameKind.MEMORY && memoryDeckPhotos && memoryPhotosAllowed()

    /** The photo ids of the open deck, one per pair (null where none yet); empty unless the deck is the photos. */
    internal fun memoryPics(): List<Int?> =
        if (game != GameKind.MEMORY || !memoryDeckPhotos) emptyList() else List(memoryCards / 2) { memoryPicIds[it] }

    /**
     * The opener ([role]) sets the photo for place [slot] (a JPEG as base64, at most [MAX_MEMORY_PIC] characters) or
     * empties it with null or an empty string; between games only, and only while the deck is the photos and
     * everyone has the token. Everyone gets ready again. As on the server (memorypics.js).
     */
    fun setMemoryPic(role: String, slot: Int?, photo: String?, now: Long = System.currentTimeMillis()) {
        if (game != GameKind.MEMORY) throw ApiException("Only Memory Pairs has photos.")
        if (role != openedBy) throw ApiException("Only whoever opened the game can pick the photos.")
        if (status == "started") throw ApiException("The photos can only change between games.")
        if (!memoryPhotosAllowed() || !memoryDeckPhotos) throw ApiException("Your photos need the latest Pip & Pop on every phone.")
        if (slot == null || slot !in 0 until memoryCards / 2) throw ApiException("That deck has no such place.")
        if (!photo.isNullOrEmpty()) {
            if (photo.length > MAX_MEMORY_PIC) throw ApiException("That photo is too big.")
            if (!isJpegBase64(photo)) throw ApiException("That photo is not usable.")
        }
        if (memoryPicAt?.let { now - it < MEMORY_PIC_INTERVAL_MS } == true) throw ApiException("Slow down a little.")
        memoryPicAt = now
        memoryPicIds.remove(slot)?.let { memoryPicStore.remove(it) }
        if (!photo.isNullOrEmpty()) {
            memoryPicStore[++memSeq] = photo
            memoryPicIds[slot] = memSeq
        }
        for (r in seated()) player(r).ready = false
        version++
    }

    /** The deck's photo with this [id], or null: only while the photos are in use in the room. As on the server. */
    fun memoryPic(id: Int): String? = if (status != "closed" && memoryPhotosAllowed() && id in memoryPics()) memoryPicStore[id] else null

    /**
     * [role] sets their own photo (a JPEG as base64, at most [MAX_FACE] characters), or removes it with null or an empty
     * string. A new photo gets a new id, so phones fetch it again once. As on the server (faces.js).
     */
    fun setFace(role: String, photo: String?, now: Long = System.currentTimeMillis()) {
        val me = players[role] ?: throw ApiException("You are not in this game.")
        if (photo.isNullOrEmpty()) {
            if (me.faceAt?.let { now - it < FACE_INTERVAL_MS } == true) throw ApiException("Slow down a little.")
            me.face = null
            me.photoId = null
        } else {
            if (photo.length > MAX_FACE) throw ApiException("That photo is too big.")
            if (!isJpegBase64(photo)) throw ApiException("That photo is not usable.")
            if (me.faceAt?.let { now - it < FACE_INTERVAL_MS } == true) throw ApiException("Slow down a little.")
            me.face = photo
            me.photoId = ++faceSeq
        }
        me.faceAt = now
        version++
    }

    /** The photo with this [id], or null: only a photo of someone still in the room. As on the server. */
    fun face(id: Int): String? = players.values.firstOrNull { it != null && !it.left && it.photoId == id }?.face

    /** Mini Golf: how many islands every hole of the next game has. */
    var golfLevel = GolfLevel.EASY
        private set
    private var slideStart: List<Int>? = null
    private var nextSlide: List<Int>? = null

    /** Slide Race: ready (or not); the host's Ready carries the shuffled start. */
    fun setSlideReady(role: String, ready: Boolean, tiles: List<Int>?, now: Long) {
        checkCanReady()
        player(role).ready = ready
        val size = slideLevel.size
        if (role == HOST) {
            nextSlide = if (!ready) null else tiles?.takeIf { t ->
                t.size == size * size && t.sorted() == (0 until size * size).toList() && !Slide.isSolved(t, size)
            } ?: run {
                player(role).ready = false
                throw ApiException("The puzzle is not valid.")
            }
        }
        val next = nextSlide
        if (allReady() && next != null) {
            nextSlide = null
            slideStart = next
            beginMatch(now + COUNTDOWN_MS) {
                it.slideMoves = emptyList()
                it.progress = Slide.progress(next, size)
            }
        }
        version++
    }

    /** Slide Race: [role]'s whole list of moves so far, comma separated; returns true if it changed. */
    fun slideMoves(role: String, text: String, now: Long): Boolean {
        val me = player(role)
        val start = slideStart
        val begin = startAt
        if (game != GameKind.SLIDE || status != "started" || start == null || begin == null || now < begin || me.finishedAt != null) return false
        val size = kotlin.math.sqrt(start.size.toDouble()).toInt()
        val moves = text.split(",").filter { it.isNotEmpty() }.map { it.toIntOrNull() ?: throw ApiException("That tile can't slide.") }
        if (moves.size == me.slideMoves.size) return false
        val tiles = try {
            Slide.replay(start, size, moves)
        } catch (e: IllegalArgumentException) {
            throw ApiException(e.message ?: "That tile can't slide.")
        }
        me.slideMoves = moves
        me.progress = Slide.progress(tiles, size)
        if (Slide.isSolved(tiles, size)) {
            me.finishedAt = now
            endMatch(role, "solved")
        }
        version++
        return true
    }

    private fun slideView(role: String, shown: String): JSONObject {
        val start = slideStart
        val show = shown == "playing" || shown == "finished"
        return JSONObject()
            .put("level", slideLevel.key)
            .put("photoId", if (slidePhoto != null) slidePhotoId else JSONObject.NULL)
            .put("size", start?.let { kotlin.math.sqrt(it.size.toDouble()).toInt() } ?: slideLevel.size)
            .put("start", if (show && start != null) JSONArray(start) else JSONObject.NULL)
            .put("moves", JSONArray(player(role).slideMoves))
    }

    // Bingo: the call order and, once won, the winning line.
    private var calls: List<Int> = emptyList()
    private var bingoLine: List<Int>? = null

    /** Bingo: ready (or not); the host's phone deals the cards and shuffles the calls. */
    fun setBingoReady(role: String, ready: Boolean, now: Long, random: Random = Random.Default) {
        checkCanReady()
        player(role).ready = ready
        if (allReady()) {
            calls = Bingo.shuffledCalls(random)
            bingoLine = null
            beginMatch(now + COUNTDOWN_MS) { it.card = Bingo.dealCard(random) }
        }
        version++
    }

    /** Bingo: [role] claims a full line of numbers called so far. */
    fun claimBingo(role: String, now: Long) {
        val start = startAt
        if (game != GameKind.BINGO || status != "started" || start == null) throw ApiException("The game is not running.")
        if (now < start) throw ApiException("Wait for the countdown.")
        if (role !in playing()) throw ApiException("You are not in this round.")
        val me = player(role)
        val line = Bingo.fullLine(me.card, calls.take(Bingo.calledCount(now - start)).toSet()) ?: throw ApiException("No full line yet.")
        bingoLine = line
        me.finishedAt = now
        endMatch(role, "bingo")
        version++
    }

    private fun bingoView(role: String, shown: String): JSONObject {
        val show = shown == "playing" || shown == "finished"
        val won = winner?.let { players[it] }
        return JSONObject()
            .put("card", if (show) JSONArray(player(role).card) else JSONObject.NULL)
            .put("calls", if (show) JSONArray(calls) else JSONObject.NULL)
            .put("callMs", Bingo.CALL_MS)
            .put("endsAt", startAt?.let { it + Bingo.ROUND_MS } ?: JSONObject.NULL)
            .put("winCard", if (shown == "finished" && won != null) JSONArray(won.card) else JSONObject.NULL)
            .put("line", if (shown == "finished") bingoLine?.let { JSONArray(it) } ?: JSONObject.NULL else JSONObject.NULL)
    }

    // Code Breaker: "set" while the codes are being chosen, then "guess".
    private var codePhase = "set"

    /** Code Breaker: ready (or not); the match starts with both setting their codes. */
    fun setCodeReady(role: String, ready: Boolean, now: Long) {
        checkCanReady()
        player(role).ready = ready
        if (allReady()) {
            codePhase = "set"
            beginMatch(now) {
                it.code = null
                it.guesses = emptyList()
                it.solved = false
            }
        }
        version++
    }

    /** Code Breaker: [role] sets their code, or (once both are set) guesses the other's. */
    fun codeMove(role: String, text: String, now: Long) {
        if (game != GameKind.CODE || status != "started") throw ApiException("The game is not running.")
        val me = player(role)
        if (role !in playing()) throw ApiException("You are not in this round.")
        val c = text.lowercase()
        codeRules.problem(c)?.let { throw ApiException(it) }
        if (codePhase == "set") {
            if (me.code != null) throw ApiException("Your code is set.")
            me.code = c
            if (playing().all { player(it).code != null }) {
                codePhase = "guess"
                startAt = now + COUNTDOWN_MS
            }
            version++
            return
        }
        if (now < (startAt ?: 0)) throw ApiException("Wait for the countdown.")
        if (me.finishedAt != null) throw ApiException("You are done with this code.")
        val target = others(role).firstOrNull { it in playing() }?.let { player(it).code } ?: throw ApiException("The game is not running.")
        val (black, white) = CodeBreaker.score(c, target)
        me.guesses = me.guesses + (c to "$black$white")
        if (black == codeRules.pegs) {
            me.solved = true
            me.finishedAt = now
        } else if (me.guesses.size >= CodeBreaker.TRIES) {
            me.finishedAt = now
        }
        decideWords()
        version++
    }

    private fun codeView(role: String, shown: String): JSONObject {
        val me = player(role)
        val other = others(role).firstOrNull()?.let { player(it) }
        val over = shown == "finished"
        fun rows(p: Player?, withCodes: Boolean) = JSONArray(
            p?.guesses.orEmpty().map { (g, s) ->
                JSONObject().put("black", s[0].digitToInt()).put("white", s[1].digitToInt()).apply { if (withCodes) put("word", g) }
            },
        )
        return JSONObject()
            .put("phase", codePhase)
            .put("tries", CodeBreaker.TRIES)
            .put("pegs", codeRules.pegs).put("colours", codeRules.colours).put("repeats", codeRules.repeats)
            .put("myCode", me.code ?: JSONObject.NULL)
            .put("theySet", other?.code != null)
            .put("mine", rows(me, true))
            .put("theirs", rows(other, over))
            .put("meDone", me.finishedAt != null)
            .put("theyDone", other?.finishedAt != null)
            .put("theirCode", if (over) other?.code ?: JSONObject.NULL else JSONObject.NULL)
    }

    /** Air Hockey: the score [host, guest], kept by the host's phone. */
    private var hockeyGoals = listOf(0, 0)

    /** Air Hockey: ready (or not); the match starts when both are ready. */
    fun setHockeyReady(role: String, ready: Boolean, now: Long) {
        checkCanReady()
        player(role).ready = ready
        if (allReady()) {
            hockeyGoals = listOf(0, 0)
            beginMatch(now + COUNTDOWN_MS)
        }
        version++
    }

    /** Air Hockey: the host reports the score after a goal; first to [Hockey.GOALS] wins. */
    fun hockeyScore(role: String, score: List<Int>, now: Long) {
        val start = startAt
        if (game != GameKind.HOCKEY || status != "started" || start == null) throw ApiException("The game is not running.")
        if (role != HOST) throw ApiException("Only the host keeps the score.")
        if (now < start) throw ApiException("Wait for the countdown.")
        if (score.size != 2 || score.indices.any { score[it] < hockeyGoals[it] || score[it] > Hockey.GOALS }) throw ApiException("Invalid score.")
        hockeyGoals = score
        val winnerRole = when {
            score[0] >= Hockey.GOALS -> HOST
            score[1] >= Hockey.GOALS -> GUEST
            else -> null
        }
        if (winnerRole != null) {
            player(winnerRole).finishedAt = now
            endMatch(winnerRole, "goals")
        }
        version++
    }

    fun setDrawReady(role: String, ready: Boolean, now: Long, random: Random = Random.Default) {
        checkCanReady()
        player(role).ready = ready
        if (allReady()) {
            val roles = present()
            drawTurn = 0
            drawTurns = turnsFor(roles.size)
            drawer = roles[random.nextInt(roles.size)]
            drawScore = 0
            drawRaceMode = drawMode
            drawScores.clear()
            roles.forEach { drawScores[it] = 0 }
            drawRight = mutableListOf()
            usedWords.clear()
            lastDrawTurn = null
            beginMatch(now + COUNTDOWN_MS)
            nextDrawTurn(now + COUNTDOWN_MS, random, first = true)
        }
        version++
    }

    /** The next turn: the next player round the table draws. Ends the match after the last one. */
    private fun nextDrawTurn(now: Long, random: Random, first: Boolean = false) {
        val roles = playing()
        // The turn just played, kept for its replay (and the sketchbook).
        lastDrawTurn?.let { if (!it.has("strokes")) it.put("strokes", org.json.JSONArray(strokes)) }
        if (drawTurn >= drawTurns || roles.size < 2) {
            if (drawRaceMode == "race") {
                val ranked = roles.map { it to (drawScores[it] ?: 0) }.sortedByDescending { it.second }
                val tie = ranked.size > 1 && ranked[0].second == ranked[1].second
                return endMatch(if (tie) null else ranked[0].first, if (tie) "draw" else "score")
            }
            return endMatch(null, "done")
        }
        drawTurn++
        if (!first || drawer !in roles) {
            var i = inMatch.indexOf(drawer)
            do {
                i = (i + 1) % inMatch.size
            } while (inMatch[i] !in roles)
            drawer = inMatch[i]
        }
        val fresh = WordList.drawWords.filter { it !in usedWords }.ifEmpty { WordList.drawWords }
        drawWord = fresh.random(random)
        usedWords += drawWord
        strokes = mutableListOf()
        drawClears = 0
        drawGuesses = mutableListOf()
        drawRight = mutableListOf()
        turnEndsAt = now + DRAW_TURN_MS
    }

    private fun drawResult(guessed: Boolean, points: Int, guesser: String? = null) = JSONObject()
        .put("word", drawWord).put("guessed", guessed || drawRight.isNotEmpty()).put("points", points).put("drawer", drawer).put("guesser", guesser ?: JSONObject.NULL)
        .put("rights", org.json.JSONArray(drawRight.toList()))

    private fun checkDrawing(role: String, now: Long) {
        val start = startAt
        if (game != GameKind.DRAW || status != "started" || start == null || now < start) throw ApiException("The game is not running.")
        if (drawer != role) throw ApiException("It's not your turn to draw.")
    }

    /** Draw & Guess: the drawer adds a stroke. Returns {index, stroke}, sent to the guesser on its own. */
    fun addStroke(role: String, stroke: JSONObject, now: Long): JSONObject {
        checkDrawing(role, now)
        if (strokes.size >= 2000) throw ApiException("The drawing is full. Clear it to keep drawing.")
        val points = stroke.optJSONArray("points")
        if (points == null || points.length() !in 1..120) throw ApiException("Bad stroke.")
        for (i in 0 until points.length()) {
            val pt = points.optJSONArray(i) ?: throw ApiException("Bad stroke.")
            if (pt.optDouble(0, -1.0) !in 0.0..1.0 || pt.optDouble(1, -1.0) !in 0.0..1.0) throw ApiException("Bad stroke.")
        }
        if (stroke.optBoolean("fill") && points.length() != 1) throw ApiException("Bad stroke.")
        val clean = JSONObject().put("points", points).put("color", stroke.optInt("color").takeIf { it in 0 until DRAW_COLORS } ?: 0)
            .put("width", stroke.optInt("width").takeIf { it in 1..3 } ?: 1)
        if (stroke.optBoolean("fill")) clean.put("fill", true)
        if (stroke.optBoolean("start")) clean.put("start", true)
        strokes += clean
        return JSONObject().put("type", "stroke").put("turn", drawTurn).put("index", strokes.size - 1).put("stroke", clean)
    }

    /** The drawer takes back the last line drawn (all its pieces). As on the server (undoStroke). */
    fun undoStroke(role: String, now: Long) {
        checkDrawing(role, now)
        while (strokes.isNotEmpty()) {
            val s = strokes.removeAt(strokes.size - 1)
            if (s.optBoolean("start") || s.optBoolean("fill")) break
        }
        drawClears++
        version++
    }

    fun clearDrawing(role: String, now: Long) {
        checkDrawing(role, now)
        strokes = mutableListOf()
        drawClears++
        version++
    }

    /** Draw & Guess: the guesser tries a word; a right one scores the seconds left. */
    fun drawGuess(role: String, guess: String, now: Long, random: Random = Random.Default) {
        val start = startAt
        if (game != GameKind.DRAW || status != "started" || start == null || now < start) throw ApiException("The game is not running.")
        if (drawer == role) throw ApiException("You are drawing this turn.")
        if (role !in playing()) throw ApiException("You are not in this round.")
        val text = guess.trim().take(30)
        if (text.isEmpty()) throw ApiException("Type a guess.")
        if (drawRaceMode == "race") {
            if (role in drawRight) throw ApiException("You got it already: wait for the others.")
            if (text.lowercase().filter { it in 'a'..'z' } == drawWord) {
                val points = RACE_POINTS.getOrElse(drawRight.size) { DRAWER_POINTS }
                drawRight += role
                drawScores[role] = (drawScores[role] ?: 0) + points
                drawScores[drawer] = (drawScores[drawer] ?: 0) + DRAWER_POINTS
                drawGuesses += role to RIGHT
                if (playing().filter { it != drawer }.all { it in drawRight }) {
                    lastDrawTurn = drawResult(guessed = true, points = points, guesser = drawRight.first())
                    nextDrawTurn(now, random)
                }
            } else {
                drawGuesses += role to text.lowercase()
            }
            version++
            return
        }
        if (text.lowercase().filter { it in 'a'..'z' } == drawWord) {
            val points = maxOf(1, ((turnEndsAt - now + 999) / 1000).toInt())
            drawScore += points
            lastDrawTurn = drawResult(guessed = true, points = points, guesser = role)
            nextDrawTurn(now, random)
        } else {
            drawGuesses += role to text.lowercase()
        }
        version++
    }

    private fun drawView(role: String, shown: String): JSONObject {
        val playing = shown == "playing" || shown == "countdown"
        val mine = drawer == role
        fun nameOf(r: String?) = r?.let { players[it]?.name } ?: JSONObject.NULL
        return JSONObject()
            .put("turn", drawTurn)
            .put("turns", drawTurns)
            .put("drawer", if (playing) (if (mine) "me" else "opponent") else JSONObject.NULL)
            .put("drawerName", if (playing) nameOf(drawer) else JSONObject.NULL)
            .put("word", if (playing && (mine || role in drawRight)) drawWord else JSONObject.NULL)
            .put("mode", drawRaceMode)
            .put("gotIt", role in drawRight)
            .put("scores", org.json.JSONArray(if (drawRaceMode != "race") emptyList() else seated().filter { drawScores[it] != null }.map { r -> JSONObject().put("name", player(r).name).put("me", r == role).put("points", drawScores[r]) }))
            .put("hint", if (playing && drawWord.isNotEmpty()) drawWord.map { if (it in 'a'..'z') '_' else it }.joinToString("") else JSONObject.NULL)
            .put("endsAt", if (playing) turnEndsAt else JSONObject.NULL)
            .put("strokes", org.json.JSONArray(if (playing) strokes else emptyList<JSONObject>()))
            .put("clears", drawClears)
            .put("guesses", org.json.JSONArray(if (playing) drawGuesses.map { (by, w) -> JSONObject().put("by", if (by == role) "me" else "opponent").put("name", nameOf(by)).put("word", if (w == RIGHT) JSONObject.NULL else w).apply { if (w == RIGHT) put("right", true) } } else emptyList()))
            .put("score", drawScore)
            .put(
                "lastTurn",
                lastDrawTurn?.let {
                    val guesser = it.optString("guesser").takeIf { g -> !it.isNull("guesser") && g.isNotEmpty() }
                    JSONObject().put("word", it.getString("word")).put("guessed", it.getBoolean("guessed"))
                        .put("points", it.getInt("points")).put("drewIt", it.getString("drawer") == role)
                        .put("drawerName", nameOf(it.getString("drawer"))).put("guesserName", nameOf(guesser)).put("guessedIt", guesser == role)
                        .put("strokes", it.optJSONArray("strokes") ?: org.json.JSONArray())
                        .put("rights", org.json.JSONArray(it.optJSONArray("rights")?.let { a -> (0 until a.length()).map { k -> nameOf(a.optString(k)) } }.orEmpty()))
                } ?: JSONObject.NULL,
            )
    }

    /**
     * Number Cross: ready (or not). The host's Ready carries the next puzzle, built on their phone;
     * the match starts when everyone is ready.
     */
    fun setNumbersReady(role: String, ready: Boolean, puzzle: NumberPuzzle?, now: Long) {
        checkCanReady()
        player(role).ready = ready
        if (role == HOST) {
            nextPuzzle = if (!ready) null else try {
                NumberCross.check(puzzle ?: throw IllegalArgumentException("The puzzle is missing."))
            } catch (e: IllegalArgumentException) {
                player(role).ready = false
                throw ApiException(e.message ?: "The puzzle is not valid.")
            }
        }
        val next = nextPuzzle
        if (allReady() && next != null) {
            nextPuzzle = null
            numbers = next
            beginMatch(now + COUNTDOWN_MS) { it.entries = List(next.blanks.size) { "" }; it.progress = 0 }
        }
        version++
    }

    /** Number Cross: stores a player's entries (one per blank); returns true if anything changed. */
    fun submitNumbers(role: String, entries: List<String>, now: Long): Boolean {
        val player = player(role)
        val p = numbers
        val start = startAt
        if (status != "started" || p == null || start == null || now < start || player.finishedAt != null) return false
        if (entries.size != p.blanks.size || entries.any { it != "" && !NumberCross.isNumber(it) }) throw ApiException("Invalid board.")
        if (entries == player.entries) return false
        player.entries = entries
        player.progress = NumberCross.progressOf(p, entries)
        if (NumberCross.isSolved(p, entries)) {
            player.finishedAt = now
            endMatch(role, "solved")
        }
        version++
        return true
    }

    private fun numbersView(role: String, shown: String): JSONObject {
        val p = numbers
        val show = p != null && (shown == "playing" || shown == "finished")
        val blank = p?.blanks?.toSet().orEmpty()
        return JSONObject()
            .put("level", numberLevel.key)
            .put(
                "puzzle",
                if (p == null || !show) JSONObject.NULL else JSONObject()
                    .put("w", p.w).put("h", p.h)
                    .put("cells", org.json.JSONArray(p.grid.mapIndexed { i, t -> if (i in blank) "?" else t }))
                    .put("blanks", org.json.JSONArray(p.blanks))
                    .put("bank", org.json.JSONArray(p.bank)),
            )
            .put("entries", if (p != null && shown != "lobby" && shown != "waiting") org.json.JSONArray(player(role).entries) else JSONObject.NULL)
            .put("solution", if (shown == "finished" && p != null) org.json.JSONArray(p.grid) else JSONObject.NULL)
    }

    /** Stores a board during a match; returns true if anything changed. */
    fun submitBoard(role: String, board: String, now: Long): Boolean {
        val player = players.getValue(role)!!
        val start = startAt
        if (status != "started" || start == null || now < start || player.finishedAt != null) return false
        // Sudoku together has one grid, changed a digit at a time.
        if (game == GameKind.SUDOKU && coop != null) return false
        if (board == player.board) return false
        val given = puzzle!!
        if (if (roundShape.phoneMade) !roundShape.fits(board) else !Regex("[0-9]{81}").matches(board)) throw ApiException("Invalid board.")
        for (i in given.indices) {
            if (given[i] != '0' && board[i] != given[i]) throw ApiException("Invalid board: a given number was changed.")
        }
        player.board = board
        player.progress = progressOf(board, given, solution!!)
        if (board == solution) {
            player.finishedAt = now
            endMatch(role, "solved")
        }
        version++
        return true
    }

    /** A reaction sent on its own. */
    fun sendEmoji(role: String, reaction: Reaction, now: Long) = say(role, reaction.key, null, reaction.takesOverMs, now)

    /**
     * A line of the player's own, shown like a reaction under the key [ChatLines.KEY] with its words in the text.
     * [text] is cleaned as the other two servers clean it ([ChatLines.clean]); one that is empty then is refused.
     */
    fun sendLine(role: String, text: String, now: Long) {
        val line = ChatLines.clean(text)
        if (line.isEmpty()) throw ApiException("Write something first.")
        say(role, ChatLines.KEY, line, 0, now)
    }

    /**
     * A sticker from the downloadable packs, shown like a reaction under the key `p:<id>` ([PackKey]). A key of any
     * other shape is refused as an unknown reaction. It takes nothing over, and has the same pace limit.
     */
    fun sendPack(role: String, key: String, now: Long) {
        if (PackKey.idOf(key) == null) throw ApiException("Unknown reaction.")
        say(role, key, null, 0, now)
    }

    private fun say(role: String, key: String, text: String?, takesOverMs: Long, now: Long) {
        if (inRoom().size < 2) throw ApiException("Nobody to send it to yet.")
        val player = players.getValue(role)!!
        if (now < takenOverUntil) throw ApiException("Kylian Dictador has the floor.")
        if (now - player.emojiAt < EMOJI_INTERVAL_MS) throw ApiException("Slow down a little.")
        if (takesOverMs > 0) takenOverUntil = now + takesOverMs
        emojiSeq++
        player.emoji = Said(key, emojiSeq, text)
        player.emojiAt = now
        version++
    }

    /**
     * Takes [role] out of the match being played (they left or lost their connection). With one
     * player left, that player wins; with more, the match goes on without them.
     */
    private fun dropOut(role: String, reason: String, now: Long) {
        if (status != "started" || role !in playing()) return
        val rest = playing() - role
        if (rest.size < 2) {
            // Word Hunt keeps its results and the leaver's score: the round ends as "left" before the match does.
            (turnMatch as? com.pippop.game.words.HuntMatch)?.end("left")
            return endMatch(rest.firstOrNull(), reason)
        }
        // A dominoes hand (or team) can't play on short: the match stops there.
        if (game == GameKind.DOMINOES || game == GameKind.CLASH || game == GameKind.LUDO || game == GameKind.BALLOON || game == GameKind.GOLF || game == GameKind.BLOCKS) return endMatch(null, "left")
        player(role).out = true
        if (game == GameKind.WORDS) decideWords()
        if (game.turnBased && turn == role) turn = nextOf(role, playing())
        if (game == GameKind.DRAW && drawer == role) {
            lastDrawTurn = drawResult(guessed = false, points = 0)
            nextDrawTurn(now, Random.Default)
        }
    }

    fun leave(role: String, now: Long = System.currentTimeMillis()) {
        dropOut(role, "forfeit", now)
        // The opener's photos go with them: the deck is the animals again.
        if (game == GameKind.MEMORY && role == openedBy) {
            memoryPicStore.clear()
            memoryPicIds.clear()
            memoryDeckPhotos = false
        }
        if (role == HOST) {
            status = "closed"
            host.left = true
            // The room has ended: its photos go with it.
            memoryPicStore.clear()
            memoryPicIds.clear()
        } else if (status == "finished" || status == "started") {
            players[role]?.left = true
        } else {
            players[role] = null
            if (inRoom().size < 2) status = "waiting"
            for (r in seated()) player(r).apply { ready = false; difficulty = null }
        }
        version++
    }

    /**
     * Opens [next] for [role] in the same room, so one connection plays game after game.
     * Opening the game that is open joins it and returns this room. Opening another one,
     * between matches, returns a fresh room for it with the same code, seats and connections,
     * with this player in its lobby; everyone else stays where they were (the menu, or the
     * last game's screen), so their phones can show where this player went. Whoever opens a
     * game sets its options. As on the server (room.js openGame).
     */
    fun openGame(role: String, next: GameKind): LocalRoom {
        val me = player(role)
        if (status == "started") {
            // Back to the match this player is in, from the menu.
            if (next == game && role in playing()) {
                me.at = next
                me.pausedUntil = null
                version++
                return this
            }
            throw ApiException("A game is being played. Join when it ends.", reason = "busy")
        }
        // Two-player games use the first two seats (their rules know only host and guest).
        if (next.maxPlayers == 2 && role != HOST && role != GUEST) {
            throw ApiException("This game is for two: the first two in the room play it.", reason = "full")
        }
        if (next == game) {
            if (role !in present() && present().size >= game.maxPlayers) {
                throw ApiException("This game is full: ${game.maxPlayers} players.", reason = "full")
            }
            me.at = next
            for (r in present()) player(r).apply { ready = false; difficulty = null }
            version++
            return this
        }
        // The round number carries on, so phones never mistake the new game's first round for one they have seen.
        val fresh = LocalRoom(code, host.name, host.avatar, next, generate)
        for (r in ROLES) {
            val p = players[r]
            fresh.players[r] = if (p == null || p.left) null else Player(p.id, p.name, p.avatar).also {
                it.deviceId = p.deviceId
                it.connected = p.connected
                it.awaySince = p.awaySince
                it.emoji = p.emoji
                it.emojiAt = p.emojiAt
                it.bigSudoku = p.bigSudoku
                it.sudokuLayouts = p.sudokuLayouts
                it.sudokuOpener = p.sudokuOpener
                it.memoryPhotos = p.memoryPhotos
                it.face = p.face
                it.photoId = p.photoId
                it.faceAt = p.faceAt
                it.at = if (r == role) next else p.at
            }
        }
        fresh.version = version + 1
        fresh.emojiSeq = emojiSeq
        fresh.faceSeq = faceSeq
        fresh.memSeq = memSeq
        fresh.round = round
        fresh.startPushedRound = startPushedRound
        fresh.openedBy = role
        fresh.status = if (fresh.inRoom().size >= 2) "lobby" else "waiting"
        return fresh
    }

    /** [role] goes back to the menu and stays in the room. Leaving a match being played gives it up. */
    fun toMenu(role: String, now: Long) {
        dropOut(role, "forfeit", now)
        player(role).apply { at = null; ready = false; difficulty = null }
        version++
    }

    /**
     * [role] pauses the match ([on]) and goes to the menu without giving it up, or comes back.
     * The match waits up to [PAUSE_MS] for them. Outside a match, pausing is just the menu.
     * As on the server (room.js setPaused).
     */
    fun setPaused(role: String, on: Boolean, now: Long) {
        val me = player(role)
        if (status != "started" || role !in playing()) {
            if (on) toMenu(role, now)
            return
        }
        if (on) {
            me.at = null
            me.pausedUntil = now + PAUSE_MS
        } else {
            me.at = game
            me.pausedUntil = null
        }
        version++
    }

    /** [role] asks to start the match again, or takes it back; once everyone playing asks, it ends with no winner. */
    fun wantRestart(role: String, want: Boolean) {
        if (status != "started" || role !in playing()) throw ApiException("There is no game to start again.")
        player(role).restart = want
        if (playing().all { player(it).restart }) endMatch(null, "restart")
        version++
    }

    fun setConnected(role: String, connected: Boolean, now: Long) {
        val player = players[role] ?: return
        player.connected = connected
        player.awaySince = if (connected) null else now
        version++
    }

    /** A player away for 45 s during a match loses; returns true if that happened. */
    fun checkTimers(now: Long): Boolean {
        if (roomTimers(now)) return true
        if (needsStartPush() && now >= (startAt ?: return false)) {
            startPushedRound = round
            version++
            return true
        }
        return false
    }

    /**
     * True while a round of a game whose view hides the round (letters, tiles, card, puzzle)
     * until the countdown ends has started but not been pushed at its start time. Without that
     * push the guests see the countdown end with nothing on the board until they next send
     * something.
     */
    private fun needsStartPush() = status == "started" && game in REVEALED_AT_START && startPushedRound != round

    private var startPushedRound = -1

    private fun roomTimers(now: Long): Boolean {
        val start = startAt ?: return false
        if (status != "started") return false
        val expired = playing().firstOrNull { r -> player(r).pausedUntil?.let { now >= it } == true }
        if (expired != null) {
            player(expired).pausedUntil = null
            dropOut(expired, "timeout", now)
            version++
            return true
        }
        if (now < start) return false
        // Word Ladder's turn timer: a turn that runs out passes to the other player.
        if (game == GameKind.LADDER) (turnMatch as? com.pippop.game.words.LadderMatch)?.let { m ->
            if (m.tick(now)) {
                turn = m.turn?.let { roleOfMark(it) }
                version++
                return true
            }
        }
        // Word Hunt's clock: the round ends when the time is up.
        if (game == GameKind.HUNT) (turnMatch as? com.pippop.game.words.HuntMatch)?.let { m ->
            if (m.tick(now)) {
                finishHunt(m, now)
                version++
                return true
            }
        }
        if (game == GameKind.BINGO && now >= start + Bingo.ROUND_MS) {
            endMatch(null, "draw")
            version++
            return true
        }
        if (game == GameKind.GRID && now >= gridEndsAt) {
            finishGrid()
            version++
            return true
        }
        if (game == GameKind.DRAW && now >= turnEndsAt) {
            lastDrawTurn = drawResult(guessed = false, points = 0)
            nextDrawTurn(now, Random.Default)
            version++
            return true
        }
        val gone = playing()
            .filter { r -> player(r).let { !it.connected && it.pausedUntil == null && now - maxOf(it.awaySince ?: now, start) >= FORFEIT_MS } }
            .minByOrNull { player(it).awaySince ?: now }
            ?: return false
        dropOut(gone, "timeout", now)
        version++
        return true
    }

    private fun endMatch(winnerRole: String?, reason: String) {
        winner = winnerRole
        endReason = reason
        status = "finished"
        for ((r, p) in players) {
            if (p == null) continue
            p.ready = false
            p.difficulty = null
            p.restart = false
            p.pausedUntil = null
            // A player who paused the match comes back to its result.
            if (p.at == null && r in playing()) p.at = game
        }
    }

    /** The room as [role] sees it: the same JSON the servers send. */
    fun view(role: String, now: Long): JSONObject {
        val start = startAt
        val shown = if (status == "started") (if (start != null && now < start) "countdown" else "playing") else status
        val showPuzzle = shown == "countdown" || shown == "playing" || (shown == "finished" && round > 0)
        val otherRoles = others(role)
        val opponent = otherRoles.firstOrNull()?.let { player(it) }
        return JSONObject()
            .put("ok", true)
            .put("type", "state")
            .put("serverTime", now)
            .put("code", code)
            .put("version", version)
            .put("role", role)
            .put("game", game.key)
            // What this phone's room can do; an app shows a control only when its cap is here.
            .put("caps", org.json.JSONArray(CAPS))
            // Sudoku: the opener picks the level while everyone in the room understands it.
            .put("sudokuOpener", openerMode())
            // Memory Pairs: every player in the room has the "memory-photos" token, so the deck may be their photos.
            .put("memoryPhotos", memoryPhotosAllowed())
            .put("status", shown)
            .put("difficulty", difficulty?.key ?: JSONObject.NULL)
            // Sudoku: how the round's grids are joined (its puzzle is size x size).
            .put("shape", if (game == GameKind.SUDOKU) roundShape.key else JSONObject.NULL)
            .put("round", round)
            .put("startAt", start ?: JSONObject.NULL)
            .put("puzzle", if (showPuzzle) puzzle else JSONObject.NULL)
            // Sudoku: what a Jigsaw, Sums or Hidden word puzzle carries besides its numbers.
            .put("marks", (if (showPuzzle) marks else null) ?: JSONObject.NULL)
            .put("solution", if (shown == "finished") solution else JSONObject.NULL)
            .put(
                "winner",
                coopResult()?.let { if (it == "won" && role in inMatch) "me" else "opponent" }
                    ?: winner?.let { if (wonWith(role)) "me" else "opponent" } ?: JSONObject.NULL,
            )
            .put(
                "winnerName",
                if (coopResult() == "won") inMatch.mapNotNull { players[it]?.name }.joinToString(" & ")
                else winner?.let { winnerNames() } ?: JSONObject.NULL,
            )
            .put(
                "options",
                when (game) {
                    GameKind.DOMINOES -> options.toJson()
                    GameKind.NUMBERS -> JSONObject().put("level", numberLevel.key)
                    GameKind.WORDS -> JSONObject().put("level", wordLevel.key)
                    GameKind.SLIDE -> JSONObject().put("level", slideLevel.key)
                    GameKind.TTT -> JSONObject().put("mode", if (tttClassic) "classic" else "ultimate")
                    GameKind.GOLF -> JSONObject().put("level", golfLevel.key)
                    GameKind.LADDER -> JSONObject().put("length", ladderOptions.length).put("timer", ladderOptions.timer)
                    GameKind.HUNT -> JSONObject().put("level", huntOptions.level.key).put("backwards", huntOptions.backwards).put("timer", huntOptions.timer)
                    GameKind.MEMORY -> JSONObject().put("cards", memoryCards).apply {
                        // The deck's pictures and the photos' ids only where everyone has the token (an old room's are just the cards).
                        if (memoryPhotosAllowed()) {
                            put("deck", if (memoryDeckPhotos) "photos" else "animals")
                            if (memoryDeckPhotos) put("photos", org.json.JSONArray(memoryPics().map { it ?: JSONObject.NULL }))
                        }
                    }
                    GameKind.CODE -> codeRules.toJson()
                    GameKind.DOTS -> JSONObject().put("board", dotsBoard)
                    GameKind.DRAW -> JSONObject().put("mode", drawMode)
                    GameKind.SUDOKU -> JSONObject().put("mode", if (sudokuTogether) "together" else "race").put("shape", sudokuShape.key)
                        .apply { if (openerMode()) put("level", sudokuLevel.key) }
                    else -> JSONObject.NULL
                },
            )
            .put("endReason", endReason ?: JSONObject.NULL)
            .put("maxPlayers", game.maxPlayers)
            // Whether this player sets the open game's options: whoever opened it (the host at first).
            .put("setsOptions", role == openedBy)
            // In Ship Battle both players' progress (share of the enemy fleet hit) is public.
            .put("me", playerView(players.getValue(role)!!, shown == "finished" || game == GameKind.SHIPS, now))
            .put("opponent", opponent?.let { playerView(it, true, now) } ?: JSONObject.NULL)
            // Everyone else in seat order; "opponent" is the first of them, for two-player games.
            .put("others", org.json.JSONArray(otherRoles.map { playerView(player(it), true, now) }))
            .put("ships", if (game == GameKind.SHIPS) shipsView(role, shown) else JSONObject.NULL)
            .put("turns", if (game.turnBased) turnsView(role, shown) else JSONObject.NULL)
            .put("words", if (game == GameKind.WORDS) wordsView(role, shown) else JSONObject.NULL)
            .put("draw", if (game == GameKind.DRAW) drawView(role, shown) else JSONObject.NULL)
            .put("numbers", if (game == GameKind.NUMBERS) numbersView(role, shown) else JSONObject.NULL)
            .put("grid", if (game == GameKind.GRID) gridView(role, shown) else JSONObject.NULL)
            .put("codeGame", if (game == GameKind.CODE) codeView(role, shown) else JSONObject.NULL)
            .put("slide", if (game == GameKind.SLIDE) slideView(role, shown) else JSONObject.NULL)
            .put("bingo", if (game == GameKind.BINGO) bingoView(role, shown) else JSONObject.NULL)
            .put("coop", coopView(role, shown))
            .put(
                "hockey",
                if (game != GameKind.HOCKEY) JSONObject.NULL else {
                    val mine = if (role == HOST) 0 else 1
                    JSONObject().put("mine", hockeyGoals[mine]).put("theirs", hockeyGoals[1 - mine]).put("target", Hockey.GOALS)
                },
            )
    }

    private fun turnsView(role: String, shown: String): JSONObject {
        // Everyone else's mark shows as 'o', 'p', 'q', in the order of the view's "others".
        val seats = others(role).mapIndexed { i, r -> MARKS.getValue(r) to "opq"[i] }.toMap()
        val json = turnMatch?.view(MARKS.getValue(role), seats) ?: JSONObject()
        // A phone without the "memory-photos" token never sees a photo card: it gets the pair's plain animal.
        if (game == GameKind.MEMORY && !player(role).memoryPhotos) json.optJSONArray("faces")?.let { a ->
            json.put("faces", org.json.JSONArray((0 until a.length()).map { i -> if (a.isNull(i)) JSONObject.NULL else com.pippop.game.memory.CardFace.from(a.getString(i))?.copy(pair = null)?.key ?: a.getString(i) }))
        }
        // Word Ladder's own view already says whose turn it is (and nobody's while the words are picked).
        if (game == GameKind.LADDER) return json.put("turnName", if (shown == "playing") turn?.let { players[it]?.name } ?: JSONObject.NULL else JSONObject.NULL)
        // Word Hunt is a race: no turn, and nobody sees the grid until the countdown ends.
        if (game == GameKind.HUNT) {
            if (shown == "countdown") json.put("rows", org.json.JSONArray())
            return json.put("turn", JSONObject.NULL).put("turnName", JSONObject.NULL)
        }
        val playing = shown == "playing"
        return json.put("turn", if (playing) (if (turn == role) "me" else "opponent") else JSONObject.NULL)
            .put("turnName", if (playing) turn?.let { players[it]?.name } ?: JSONObject.NULL else JSONObject.NULL)
    }

    private fun shipsView(role: String, shown: String): JSONObject {
        val me = players.getValue(role)!!
        val opponent = players[other(role)]
        return JSONObject()
            .put("turn", if (shown == "playing") (if (turn == role) "me" else "opponent") else JSONObject.NULL)
            .put("myFleet", (me.fleet.ifEmpty { me.pendingFleet.orEmpty() }).toJson())
            .put("myShots", me.shots.toShotJson())
            .put("theirShots", opponent?.shots.orEmpty().toShotJson())
            .put("sunkEnemy", opponent?.fleet.orEmpty().filter { Fleet.isSunk(it, me.shots) }.toJson())
            .put("enemyFleet", if (shown == "finished" && opponent != null) opponent.fleet.toJson() else JSONObject.NULL)
            .put(
                "lastShot",
                lastShot?.let { (by, s) ->
                    JSONObject().put("by", if (by == role) "me" else "opponent").put("x", s.x).put("y", s.y).put("hit", s.hit)
                } ?: JSONObject.NULL,
            )
    }

    private fun playerView(p: Player, includeProgress: Boolean, now: Long): JSONObject = JSONObject()
        .put("name", p.name)
        .put("avatar", p.avatar?.key ?: JSONObject.NULL)
        // The id of their photo (fetched once with "getface"), never the photo itself.
        .put("photoId", p.photoId ?: JSONObject.NULL)
        .put("emoji", p.emoji?.let { JSONObject().put("key", it.key).put("seq", it.seq).apply { if (it.text != null) put("text", it.text) } } ?: JSONObject.NULL)
        .put("ready", p.ready)
        .put("difficulty", p.difficulty?.key ?: JSONObject.NULL)
        .put("progress", if (includeProgress) p.progress else JSONObject.NULL)
        .put("finishMs", p.finishedAt?.let { it - (startAt ?: it) } ?: JSONObject.NULL)
        .put("left", p.left)
        .put("out", p.out)
        .put("idleMs", p.awaySince?.let { maxOf(0, now - it) } ?: 0)
        .put("online", p.connected)
        // The game this player's screen is on, or null in the menu.
        .put("at", p.at?.key ?: JSONObject.NULL)
        .put("pausedMs", p.pausedUntil?.let { maxOf(0, it - now) } ?: JSONObject.NULL)
        .put("restart", p.restart)
        .put("hard", p.hard)
        .put("placed", p.placed)

    private val host get() = players.getValue(HOST)!!

    private fun List<Shot>.toShotJson() =
        org.json.JSONArray(map { JSONObject().put("x", it.x).put("y", it.y).put("hit", it.hit) })

    private fun newPlayer(name: String, avatar: Avatar?) =
        Player(UUID.randomUUID().toString(), name.trim().take(16).ifBlank { "Player" }, avatar).also { it.at = game }

    companion object {
        const val HOST = "host"
        const val GUEST = "guest"
        const val P3 = "p3"
        const val P4 = "p4"
        /** Seats in a room, in order. Two-player games use the first two. */
        val ROLES = listOf(HOST, GUEST, P3, P4)
        /** Each seat's one-letter mark on a turn game's board (as on the server). */
        /** Sudoku together: the lives everyone shares. */
        const val COOP_LIVES = 3
        /** Sudoku together on a board of joined grids. */
        const val COOP_LIVES_BIG = 5
        /** What an app that plays big Sudoku boards adds to the games it says it knows. */
        const val BIG_SUDOKU = "sudoku-big"
        /** What an app that plays Sudoku where the opener picks the level adds to the games it says it knows. */
        const val SUDOKU_OPENER = "sudoku-opener"
        /** What an app that plays the layouts added after the first joined ones says it knows, and a cap. */
        const val SUDOKU_LAYOUTS = "sudoku-layouts"

        /** What a phone hosting a room can do, sent in every room state; an app shows a control only when its cap is here. */
        const val LINES = "lines"
        const val PACKS = PackKey.CAP
        const val FACES = "faces"
        /** What an app that shows Memory Pairs cards with the players' photos adds to the games it says it knows, and a cap. */
        const val MEMORY_PHOTOS = "memory-photos"
        val CAPS = listOf(SUDOKU_OPENER, LINES, PACKS, FACES, MEMORY_PHOTOS, SUDOKU_LAYOUTS)
        /** The most base64 characters one Memory photo may take (the server's MEMPIC_MAX): 160 x 160 JPEGs are 6,000 to 12,000. */
        const val MAX_MEMORY_PIC = 16_000
        /** The least time between two Memory photos in a room (the server's MEMPIC_INTERVAL_MS). */
        const val MEMORY_PIC_INTERVAL_MS = 150L
        /** The most base64 characters a player's photo may take (the server's FACE_MAX). */
        const val MAX_FACE = 12_000
        /** The least time between one player's photo changes (the server's FACE_INTERVAL_MS). */
        const val FACE_INTERVAL_MS = 2000L

        /** Whether [s] is padded base64 of a JPEG: it starts FF D8 FF and ends FF D9. */
        fun isJpegBase64(s: String): Boolean {
            if (s.length % 4 != 0 || !s.all { it.isLetterOrDigit() && it.code < 128 || it == '+' || it == '/' || it == '=' }) return false
            val bytes = try { java.util.Base64.getDecoder().decode(s) } catch (e: IllegalArgumentException) { return false }
            return bytes.size >= 8 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte() &&
                bytes[bytes.size - 2] == 0xFF.toByte() && bytes[bytes.size - 1] == 0xD9.toByte()
        }
        val MARKS = mapOf(HOST to 'h', GUEST to 'g', P3 to '3', P4 to '4')
        const val COUNTDOWN_MS = 5000L
        const val FORFEIT_MS = 45_000L
        /** Draw & Guess: pen colours (8 and the eraser), the race's points, and a right guess in the feed. */
        const val DRAW_COLORS = 9
        /** The biggest Slide Race photo, as base64 (the server's MAX_PHOTO). */
        const val MAX_PHOTO = 40_000
        val RACE_POINTS = listOf(80, 60, 40)
        const val DRAWER_POINTS = 20
        private const val RIGHT = "\u0000right"
        /** How long a paused match waits for the player who paused it. */
        const val PAUSE_MS = 10 * 60_000L
        const val EMOJI_INTERVAL_MS = 1500L
        const val DRAW_TURNS = 4
        const val DRAW_TURN_MS = 80_000L
        // What apps from before the version check could play; they don't say which games they know.
        val OLD_APP_GAMES = listOf("sudoku", "ships")

        /** Games whose view hides the round until the countdown ends; see needsStartPush. */
        private val REVEALED_AT_START = setOf(GameKind.WORDS, GameKind.GRID, GameKind.SLIDE, GameKind.BINGO, GameKind.NUMBERS, GameKind.HUNT)

        /** The other player of a two-player game. */
        fun other(role: String) = if (role == HOST) GUEST else HOST

        /** Draw & Guess turns in a match: everyone draws twice (at least four turns). */
        fun turnsFor(players: Int) = maxOf(DRAW_TURNS, players * 2)

        fun progressOf(board: String, puzzle: String, solution: String): Int {
            var empty = 0
            var correct = 0
            for (i in puzzle.indices) {
                if (puzzle[i] != '0') continue
                empty++
                if (board[i] == solution[i]) correct++
            }
            return if (empty == 0) 100 else correct * 100 / empty
        }
    }
}
