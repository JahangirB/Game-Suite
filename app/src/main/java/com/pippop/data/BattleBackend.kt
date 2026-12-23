package com.pippop.data

import com.pippop.game.ships.Ship
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject

/**
 * A puzzle the opener's phone made, as their Ready carries it ("big"): the board's text, its
 * answer and, for Jigsaw, Sums and Hidden word, the marks (left out otherwise, as older apps do).
 */
data class SentPuzzle(val puzzle: String, val solution: String, val marks: String? = null) {
    fun toJson(): JSONObject = JSONObject().put("puzzle", puzzle).put("solution", solution).put("marks", marks)

    companion object {
        fun from(json: JSONObject) = SentPuzzle(
            json.optString("puzzle"), json.optString("solution"), if (json.isNull("marks")) null else json.optString("marks"),
        )
    }
}

/**
 * A way to reach a battle room. Every call returns the room as this player sees it (the
 * JSON both servers send). Polling servers return null [pushes]; live ones push changes.
 */
interface BattleBackend {
    /** Room updates and errors the server sends on its own, or null if the app must poll [sync]. */
    val pushes: Flow<JSONObject>?

    /** False while a live connection is down and being re-established. */
    val connected: StateFlow<Boolean>

    suspend fun ping(): JSONObject
    suspend fun create(code: String, me: Hello, game: GameKind): JSONObject

    /** Joins as a new player, or rejoins as [playerId] from an earlier session. */
    suspend fun join(code: String, me: Hello, playerId: String? = null): JSONObject
    suspend fun ready(code: String, playerId: String, ready: Boolean, difficulty: Difficulty?): JSONObject

    /** Uploads [board] if given; [version] lets a polling server answer just "unchanged". */
    suspend fun sync(code: String, playerId: String, board: String?, version: Int?): JSONObject
    suspend fun emoji(code: String, playerId: String, reaction: Reaction): JSONObject

    /** Says one of the player's own lines ([ChatLines]) like a reaction. Only to a server with the "lines" cap. */
    suspend fun line(code: String, playerId: String, text: String): JSONObject = throw ApiException("Lines need the latest Pip & Pop.")

    /** Sends the sticker [id] from the downloadable packs like a reaction (`p:<id>`, [PackKey]). Only to a server with the "packs" cap. */
    suspend fun sticker(code: String, playerId: String, id: String): JSONObject = throw ApiException("Stickers need the latest Pip & Pop.")

    /** Ship Battle: ready with [fleet] (or not ready). */
    suspend fun readyShips(code: String, playerId: String, ready: Boolean, fleet: List<Ship>): JSONObject

    /** Ship Battle: fire at the opponent's sea. */
    suspend fun fire(code: String, playerId: String, x: Int, y: Int): JSONObject

    /** Turn games: play [move] ({"col": n} in Connect Four). Readiness goes through [ready]. */
    suspend fun move(code: String, playerId: String, move: JSONObject): JSONObject

    /** Word Ladder: secretly picks [word]. Only to a server with the Word Ladder game (the app asks for it through the room's game list). */
    suspend fun pick(code: String, playerId: String, word: String): JSONObject = throw ApiException("Word Ladder needs the latest Pip & Pop.")

    /** Number Cross: ready (or not); the host's Ready carries the next [puzzle], built on their phone. */
    suspend fun readyNumbers(code: String, playerId: String, ready: Boolean, puzzle: JSONObject?): JSONObject

    /** Slide Race: ready (or not); the host's Ready carries the shuffled start [tiles]. */
    suspend fun readySlide(code: String, playerId: String, ready: Boolean, tiles: List<Int>?): JSONObject

    /** Letter Grid: ready (or not); the host's Ready carries the next grid's 16 [letters]. */
    suspend fun readyGrid(code: String, playerId: String, ready: Boolean, letters: String?): JSONObject

    /** Air Hockey: the host reports the score [host, guest] after a goal. */
    suspend fun hockeyScore(code: String, playerId: String, score: List<Int>): JSONObject

    /**
     * Real-time play (Air Hockey): sends [data] straight to the other phones, unanswered and
     * unstored. Anything sent to this phone arrives in [pushes] as {"type": "live", "data": …}.
     */
    fun sendLive(data: JSONObject) {}

    /** Dominoes: the host sets the next match's rules (teams, drawing, target). */
    suspend fun setOptions(code: String, playerId: String, options: JSONObject): JSONObject

    /** Word Race and Draw & Guess: guess [word]. Readiness goes through [ready]. */
    /** A guess; [hard] says Word Race's hard mode is on (found letters must be used again). */
    suspend fun guess(code: String, playerId: String, word: String, hard: Boolean = false): JSONObject

    /** Draw & Guess: add a stroke. The reply is only an acknowledgement, not a room state. */
    suspend fun stroke(code: String, playerId: String, stroke: JSONObject): JSONObject

    /** Draw & Guess: wipe the drawing. */
    suspend fun clearDrawing(code: String, playerId: String): JSONObject

    /** Slide Race: set the photo everyone slides (base64 JPEG), or null for numbers. */
    suspend fun setSlidePhoto(code: String, playerId: String, photo: String?): JSONObject = throw ApiException("Photos need the latest Pip & Pop.")

    /** Slide Race: the photo being slid (base64 JPEG), or null. */
    suspend fun slidePhoto(code: String, playerId: String): String? = null

    /** Your own photo for the others in the room (base64 JPEG, at most [Faces.MAX_BASE64] characters), or null to remove it. */
    suspend fun setFace(code: String, playerId: String, photo: String?): JSONObject = throw ApiException("Photos need the latest Pip & Pop.")

    /** The photo of the room's player whose room state said [id], or null. Fetched once per id. */
    suspend fun face(code: String, playerId: String, id: Int): String? = null

    /**
     * Memory Pairs with photos: the opener sets the photo for place [slot] of the deck (base64 JPEG, at most
     * [MemoryPhotos.MAX_BASE64] characters), or null to empty it. Only to a server with the "memory-photos" cap.
     */
    suspend fun setMemoryPic(code: String, playerId: String, slot: Int, photo: String?): JSONObject = throw ApiException("Your photos need the latest Pip & Pop.")

    /** The deck photo whose id the room state carried, or null. Fetched once per id. */
    suspend fun memoryPic(code: String, playerId: String, id: Int): String? = null

    /** Draw & Guess: the drawer takes back the last line. */
    suspend fun undoStroke(code: String, playerId: String): JSONObject = throw ApiException("Undo needs the latest Pip & Pop.")

    /** Sudoku on any layout but Classic: ready for [difficulty]; the opener sends the puzzle ([big]). */
    suspend fun readyBig(code: String, playerId: String, ready: Boolean, difficulty: Difficulty?, big: SentPuzzle?): JSONObject =
        if (big == null) ready(code, playerId, ready, difficulty) else throw ApiException("Big boards need the latest Pip & Pop.")

    /** Sudoku together: puts [digit] in [cell] of the shared grid. */
    suspend fun coopPlace(code: String, playerId: String, cell: Int, digit: Int): JSONObject = throw ApiException("Playing together needs the latest Pip & Pop.")

    /** Sudoku together: shows the others which square this player is on (-1: none). */
    suspend fun coopCursor(code: String, playerId: String, cell: Int): JSONObject = throw ApiException("Playing together needs the latest Pip & Pop.")

    /**
     * Opens [game] in the same room: the open game is joined, another one (between matches)
     * replaces it, with the others left where they are until they follow. Rooms that can't
     * switch games say so.
     */
    suspend fun openGame(code: String, playerId: String, game: GameKind): JSONObject =
        throw ApiException("This connection plays one game. Connect again to play another.")

    /** Back to the menu, staying in the room. Leaving a match being played gives it up. */
    suspend fun toMenu(code: String, playerId: String): JSONObject =
        throw ApiException("This connection plays one game. Connect again to play another.")
    suspend fun leave(code: String, playerId: String)

    /** Pause the match being played and go to the menu without giving it up ([on]), or come back. */
    suspend fun pause(code: String, playerId: String, on: Boolean): JSONObject =
        throw ApiException("This connection plays one game.")

    /** Ask to start the match again ([want]), or take it back. */
    suspend fun restart(code: String, playerId: String, want: Boolean): JSONObject =
        throw ApiException("This connection plays one game.")

    /** Drops any live connection. */
    fun close() {}

    /** Disconnects for now (the app went to the background) without leaving; [resume] reconnects. */
    fun pause() {}
    fun resume() {}

    companion object {
        /** The games this app can play, sent when joining so a server can ask older apps to update. */
        /** The games this app knows, "sudoku-big" (it plays Sudoku boards of joined grids) and "sudoku-opener" (whoever opens Sudoku picks the level) and "memory-photos" (it shows Memory Pairs cards with the players' photos) and "sudoku-layouts" (it plays the layouts added after the first joined ones). */
        val SUPPORTED_GAMES: String = GameKind.entries.joinToString(",") { it.key } + "," + com.pippop.data.nearby.LocalRoom.BIG_SUDOKU + "," + com.pippop.data.nearby.LocalRoom.SUDOKU_OPENER + "," + com.pippop.data.nearby.LocalRoom.MEMORY_PHOTOS + "," + com.pippop.data.nearby.LocalRoom.SUDOKU_LAYOUTS

        /** Apps Script links poll; anything else is a Cloudflare server with a live connection. */
        fun forUrl(url: String, password: String): BattleBackend =
            if (isAppsScript(url)) BattleApi(url) else CloudflareBattle(url, password)

        fun isAppsScript(url: String) =
            url.contains("script.google.com") || url.contains("script.googleusercontent.com")
    }
}
