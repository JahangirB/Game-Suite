package com.pippop.ui

import com.pippop.ui.screens.Tone
import com.pippop.ui.screens.TALLY_ME
import com.pippop.ui.screens.inMatch
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pippop.data.Avatar
import com.pippop.data.BrokenRecord
import com.pippop.data.Records
import com.pippop.data.ApiException
import com.pippop.data.BattleBackend
import com.pippop.data.Difficulty
import com.pippop.data.DrawStroke
import com.pippop.data.DrawView
import com.pippop.data.GameKind
import com.pippop.game.connect4.ConnectFour
import com.pippop.game.dominoes.DominoOptions
import com.pippop.game.dominoes.Dominoes
import com.pippop.game.bingo.Bingo
import com.pippop.game.blocks.Blocks
import com.pippop.game.blocks.Placement
import com.pippop.game.code.CodeBreaker
import com.pippop.game.golf.Golf
import com.pippop.game.golf.GolfLastShot
import com.pippop.game.golf.ShotKind
import com.pippop.game.golf.GolfLevel
import com.pippop.game.slide.Slide
import com.pippop.game.slide.SlideLevel
import com.pippop.game.grid.LetterGrid
import com.pippop.game.grid.LetterGridGenerator
import com.pippop.game.hockey.Body
import com.pippop.game.hockey.Hockey
import com.pippop.game.hockey.HockeyFrame
import com.pippop.game.hockey.HockeyTable
import com.pippop.game.hockey.Side
import com.pippop.game.hockey.ahead
import com.pippop.game.hockey.flip
import com.pippop.game.numbers.NumberCrossGenerator
import com.pippop.game.numbers.NumberLevel
import com.pippop.game.ttt.Ttt
import com.pippop.game.ttt.TttPosition
import com.pippop.game.words.WordLevel
import com.pippop.game.words.WordList
import com.pippop.game.words.Words
import com.pippop.data.Hello
import com.pippop.data.SavedPartner
import com.pippop.data.Invite
import com.pippop.data.ProfileStore
import com.pippop.data.ChatLines
import com.pippop.data.Faces
import com.pippop.data.MemoryPhotos
import com.pippop.data.PackKey
import com.pippop.data.PackReceiver
import com.pippop.data.PackShown
import com.pippop.data.PackSticker
import com.pippop.data.StickerStore
import com.pippop.data.Reaction
import com.pippop.data.RoomState
import com.pippop.data.SentPuzzle
import com.pippop.data.MatchRecord
import com.pippop.data.GameFacts
import com.pippop.data.ScoreStore
import com.pippop.data.RoomStatus
import com.pippop.data.TurnsView
import com.pippop.data.nearby.NearbyGuest
import com.pippop.data.nearby.NearbyHost
import com.pippop.data.parseRoom
import com.pippop.game.BoardState
import com.pippop.game.ships.Fleet
import com.pippop.game.ships.Ship
import com.pippop.push.Push
import com.pippop.push.PushApi
import com.pippop.game.Sudoku
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/** Online goes through the host's server; nearby connects two phones directly, no internet. */
enum class BattleMode { ONLINE, NEARBY }

/**
 * A reaction on screen and when it appeared. A [line] a player wrote, or the name of a [pack] sticker that was
 * slow to arrive, is shown in a bubble and has no reaction; a sticker from the downloadable packs is [pack].
 */
data class ShownReaction(val reaction: Reaction?, val at: Long, val line: String? = null, val pack: PackSticker? = null, val seq: Int = 0)

/**
 * Kylian Dictador taking the game over, on this phone's clock. [until] is when his song ends:
 * every reaction bar reads it, and nothing else can be sent until then. Only his reaction does this;
 * his card in Colour Clash is just eight cards.
 */
object Takeover {
    val until = MutableStateFlow(0L)

    fun locked(now: Long = System.currentTimeMillis()) = now < until.value

    /** Starts [reaction]'s takeover at [at], if it has one. */
    fun takeOver(reaction: Reaction, at: Long) {
        if (reaction.takesOverMs > 0) until.value = maxOf(until.value, at + reaction.takesOverMs)
    }
}

/** Memory Pairs: the opener's photos being made and sent to the room, for the lobby's "3 of 8 sent". [thumbs] are the photos made so far, by place. */
data class MemoryPicking(val total: Int, val sent: Int = 0, val thumbs: Map<Int, String> = emptyMap(), val failed: Int = 0)

/**
 * Who an invitation came from, as the notification says. [isInvite] is false for "your turn", which has no invitation to decline.
 */
data class InviteFrom(val device: String?, val name: String, val avatar: Avatar?, val isInvite: Boolean = true)

/** An invitation for [game], held until the player adds it to the shelf or says "Not now". */
data class PendingInvite(val code: String, val game: GameKind, val from: InviteFrom)

data class BattleUiState(
    val hostCode: String = Invite.randomCode(),
    val joinCode: String = "",
    val busy: Boolean = false,
    val message: String? = null,
    /** What kind of news [message] is, for its mark. */
    val messageTone: Tone = Tone.Neutral,
    val mode: BattleMode = BattleMode.ONLINE,
    /** The game to open when hosting. */
    val hostGame: GameKind = GameKind.SUDOKU,
    val room: RoomState? = null,
    val board: BoardState? = null,
    val selected: Int? = null,
    val notesMode: Boolean = false,
    /** Server clock minus local clock, so both phones count down to the same instant. */
    val clockOffsetMs: Long = 0,
    val reconnecting: Boolean = false,
    /** The newest reaction from anyone else (it plays large over the game). */
    val opponentReaction: ShownReaction? = null,
    /** Each other player's latest reaction, by name, for their chip. */
    val otherReactions: Map<String, ShownReaction> = emptyMap(),
    val myReaction: ShownReaction? = null,
    /** The photos of the room's other players, fetched once each, by the id the room state carries ([Faces]). */
    val faces: Map<Int, String> = emptyMap(),
    /** Memory Pairs: the deck's photos, fetched once each, by the id the room state carries per pair ([MemoryPhotos]). */
    val memoryPics: Map<Int, String> = emptyMap(),
    /** Memory Pairs: the opener's photos being sent, or null. */
    val memoryPicking: MemoryPicking? = null,
    /** Ship Battle: the fleet you will be ready with (shuffle until you like it). */
    val fleetDraft: List<Ship> = Fleet.random(),
    /** A move or shot is on its way; it already shows where the rules allow (see [playMove]). */
    val firing: Boolean = false,
    /** Ship Battle: the cell of the shot on its way, marked until the server says hit or miss. */
    val pendingShot: Pair<Int, Int>? = null,
    /** Memory Pairs: the card being turned while the server reveals its picture. */
    val pendingCard: Int? = null,
    /** Word Race: the letters typed for the next guess, and the round they belong to. */
    val wordInput: String = "",
    /** Word Race: goes up each time a guess is refused, to shake the row being typed. */
    val wordShake: Int = 0,
    val wordRound: Int = -1,
    /** Draw & Guess: the strokes on the canvas this turn (yours appear before the server confirms them). */
    val drawStrokes: List<DrawStroke> = emptyList(),
    /** Number Cross: your entries (one per blank), the blank picked to fill next, and the round they belong to. */
    val numberEntries: List<String>? = null,
    /** Number Cross: the entries before each placement this round, for Undo (latest last). */
    val numberHistory: List<List<String>> = emptyList(),
    val numberSelected: Int? = null,
    val numbersRound: Int = -1,
    /** Slide Race: your slides so far this round, and the round they belong to. */
    val slideMoves: List<Int> = emptyList(),
    /** Slide Race: the photo being slid (base64 JPEG) and its id, once fetched. */
    val slidePhoto: String? = null,
    val slidePhotoId: Int? = null,
    val slideRound: Int = -1,
    /** Bingo: the squares you dabbed, for round [bingoRound]. */
    val bingoDabs: Set<Int> = emptySet(),
    val bingoRound: Int = -1,
    /**
     * The nearby room's code: the host reads it out, the other phone types it. The last one is
     * kept, so the same two phones meet again without typing.
     */
    val nearbyCode: String = "",
    /** Something that went wrong, with its fix; shown until dismissed or fixed. */
    val problem: Problem? = null,
    /** Wins since connecting, by name ("You" for this phone): the result's "Tonight" line. */
    val tally: Map<String, Int> = emptyMap(),
    /** A record the latest result broke, with the round it was for (so a later game never shows it): the card's gold line. */
    val record: BrokenRecord? = null,
    val recordRound: Int = -1,
    /** An invitation to a game that is not on this phone's shelf, waiting for "Add and join" or "Not now". */
    val pendingInvite: PendingInvite? = null,
) {
    /** Like the server status, but switches to PLAYING the moment the shared start time passes. */
    fun phase(serverNow: Long): RoomStatus? {
        val room = room ?: return null
        val startAt = room.startAt
        return if (room.status == RoomStatus.COUNTDOWN && startAt != null && serverNow >= startAt) {
            RoomStatus.PLAYING
        } else {
            room.status
        }
    }

    fun serverNow() = System.currentTimeMillis() + clockOffsetMs

    fun canEdit() = phase(serverNow()) == RoomStatus.PLAYING && board != null
}

class BattleViewModel(app: Application) : AndroidViewModel(app) {
    private val store = ProfileStore.get(app)
    private val haptics = Haptics.get(app)
    private val sfx = Sfx.get(app)

    private val _state = MutableStateFlow(
        // The last partner's code stays filled in, so reconnecting needs no typing.
        store.profile.value.let { p ->
            BattleUiState(
                hostCode = p.partner?.code ?: Invite.randomCode(),
                joinCode = p.partner?.code.orEmpty(),
                nearbyCode = p.nearbyCode.ifEmpty { Invite.randomCode() },
            )
        },
    )
    val state: StateFlow<BattleUiState> = _state.asStateFlow()

    private var backend: BattleBackend? = null
    private var playerId: String? = null
    private var sessionJob: Job? = null
    private val syncNow = Channel<Unit>(Channel.CONFLATED)
    private var loadedRound = -1
    /** The Ship Battle round after which the draft fleet was last reshuffled. */
    private var reshuffledRound = -1
    // Draw & Guess: the round and turn, and the clear count, the shown strokes belong to.
    private var strokesTurn = -1 to -1
    private var strokesClears = 0
    private var recordedRound = -1

    /** The game and round last noted as played (for the home's recent games), so each start counts once. */
    private var notedStart: Pair<GameKind, Int>? = null

    /** The round last added to the Scoreboard, so each match counts once. */
    private var scoredRound = -1
    private var lastSentBoard: String? = null
    private var bestRoundTripMs = Long.MAX_VALUE
    /** Room version from the last full reply; -1 forces the server to send everything. */
    private var lastVersion = -1
    /** When the opponent's progress last changed, to poll faster while they are active. */
    private var opponentActiveAt = 0L
    private var lastOpponentEmojiSeq = -1
    private val foreground = MutableStateFlow(true)
    /** The server of the current online session, remembered with the partner. */
    private var sessionServer: Pair<String, String>? = null

    init {
        // A photo chosen or removed while in a room reaches the others at once (where the server has the cap).
        viewModelScope.launch {
            store.profile.map { it.face }.distinctUntilChanged().collect { _state.value.room?.let(::syncFaces) }
        }
        // A declined invitation shows on screen too when the app is open.
        viewModelScope.launch {
            Push.events.collect { event ->
                if (event.type == "invite_reply" && !event.accepted) showMessage("${event.fromName} can't play right now.")
            }
        }
    }

    // --- Start screen -------------------------------------------------------------------------

    fun setHostCode(value: String) = _state.update { it.copy(hostCode = cleanCode(value)) }
    fun newHostCode() = _state.update { it.copy(hostCode = Invite.randomCode()) }
    fun setJoinCode(value: String) = _state.update { it.copy(joinCode = cleanCode(value)) }
    fun setNearbyCode(value: String) = _state.update { it.copy(nearbyCode = cleanCode(value)) }
    fun newNearbyCode() = _state.update { it.copy(nearbyCode = Invite.randomCode()) }
    fun dismissMessage() = _state.update { it.copy(message = null) }
    fun dismissProblem() = _state.update { it.copy(problem = null) }
    fun showProblem(problem: Problem) = _state.update { it.copy(problem = problem) }
    fun setHostGame(game: GameKind) = _state.update { it.copy(hostGame = game) }

    /** Fills in the server link and password (saved to the profile) and the secret code from an invite. */
    fun pasteInvite(text: String?) {
        val invite = Invite.parse(text.orEmpty())
        if (invite.scriptUrl == null && invite.code == null) {
            showMessage("No room code in the copied message.")
            return
        }
        invite.scriptUrl?.let { url ->
            // Messages no longer carry a password: keep the one you have for the same link.
            if (url != store.profile.value.scriptUrl || invite.password != null) store.setServerPassword(invite.password.orEmpty())
            store.setScriptUrl(url)
        }
        invite.code?.let { code -> _state.update { it.copy(joinCode = code) } }
    }

    fun testConnection() = runBusy {
        val url = checkedUrl() ?: return@runBusy
        val server = BattleBackend.forUrl(url, store.profile.value.serverPassword)
        try {
            val kind = if (server.ping().optString("kind") == "cloudflare") "Cloudflare" else "Google Script"
            // Timed on a second call, once the connection is set up: about what each move waits.
            val start = System.currentTimeMillis()
            server.ping()
            showMessage("Connected to the $kind server. Round trip: ${System.currentTimeMillis() - start} ms.", Tone.Good)
        } finally {
            server.close()
        }
    }

    /**
     * "Start a room": opens an online room with [BattleUiState.hostCode] and waits in the menu
     * for the others; you pick a game together once they're in. (The room is made with Sudoku,
     * the one game a server that can't switch games plays.)
     */
    fun host() {
        val code = _state.value.hostCode
        if (code.length < 4) return showMessage("The room code needs at least 4 letters or digits.")
        val url = checkedUrl() ?: return
        startOnline(url) { b, me -> b.create(code, me, GameKind.SUDOKU) }
    }

    /** A server from before [game] existed opens a Sudoku room instead; say so rather than play the wrong game. */
    private fun checkGame(room: JSONObject, game: GameKind) {
        if (GameKind.from(room.optString("game")) != game) {
            throw ApiException("The online server needs an update to play ${game.label}. See \"Updating the server\" in the README.", fatal = true)
        }
    }

    fun join() {
        val code = _state.value.joinCode
        if (code.length < 4) return showMessage("Type the code you were sent.")
        val url = checkedUrl() ?: return
        startOnline(url, code = code) { b, me -> b.join(code, me) }
    }

    /**
     * One tap to play with the last partner: same server, same secret code. Whoever taps
     * first opens the room and the other joins it; an old room is simply rejoined.
     */
    fun playWithPartner(game: GameKind = _state.value.hostGame) {
        val partner = store.profile.value.partner ?: return
        if (game != GameKind.SUDOKU && BattleBackend.isAppsScript(partner.serverUrl)) {
            return showMessage("${game.label} can't be played on this online link. Play it nearby, or see \"Choosing a server\" in the README.")
        }
        store.setScriptUrl(partner.serverUrl)
        store.setServerPassword(partner.password)
        _state.update { it.copy(joinCode = partner.code, hostCode = partner.code, hostGame = game) }
        startOnline(partner.serverUrl, partner.password, then = game, code = partner.code) { b, me ->
            openPartnerRoom(b, partner.code, me, partner.myPlayerId, game)
        }
    }

    private suspend fun openPartnerRoom(b: BattleBackend, code: String, me: Hello, playerId: String?, game: GameKind): JSONObject {
        var id = playerId
        repeat(3) {
            try {
                return b.join(code, me, id)
            } catch (e: ApiException) {
                when (e.reason) {
                    // A new room under the same code: join it as a new player.
                    "not_member" -> {
                        id = null
                        return@repeat
                    }
                    // Nobody is there: open it below.
                    "not_found", "closed" -> Unit
                    else -> throw e
                }
            }
            try {
                return b.create(code, me, game).also { checkGame(it, game) }
            } catch (e: ApiException) {
                // The partner opened it a moment ago: join it on the next round.
                if (e.reason != "code_taken") throw e
            }
        }
        throw ApiException("Couldn't open the game. Try again in a moment.")
    }

    fun forgetPartner() = store.setPartner(null)

    /** Opens the partner's room and sends them a notification inviting them to it. */
    fun invitePartner(game: GameKind) {
        val partner = store.profile.value.partner ?: return
        val to = partner.deviceId
            ?: return showMessage("Play one online game together first, then you can invite.")
        if (!PushApi.supports(partner.serverUrl)) return showMessage("This online link can't send invitations. See \"Choosing a server\" in the README.")
        store.setScriptUrl(partner.serverUrl)
        store.setServerPassword(partner.password)
        _state.update { it.copy(hostGame = game) }
        startOnline(partner.serverUrl, partner.password, then = game, code = partner.code) { b, me ->
            val json = openPartnerRoom(b, partner.code, me, partner.myPlayerId, game)
            try {
                PushApi(partner.serverUrl, partner.password).invite(me.deviceId, to, partner.code, game)
                showMessage("Invitation sent to ${partner.name}.", Tone.Good)
                store.notificationsNeeded()
            } catch (e: Exception) {
                // The room is open either way; the partner can still tap Play.
                showMessage(e.message ?: "Could not send the invitation.", Tone.Bad)
            }
            json
        }
    }

    /**
     * "Play" on an invitation: join the partner's room with the code from the notification. A game that is not on the
     * shelf waits for "Add and join" ([confirmInvite]) or "Not now" ([declineInvite]) before anything is joined.
     */
    fun acceptInvite(code: String, game: GameKind, from: InviteFrom = InviteFrom(null, "Your partner", null)) {
        // Invitations work both ways: offer notifications so the next one reaches this phone too.
        store.notificationsNeeded()
        // Tapping "your turn" while already in that room needs nothing more.
        if (_state.value.room?.code == code) return
        if (game !in store.profile.value.shelf) {
            _state.update { it.copy(pendingInvite = PendingInvite(code, game, from)) }
            return
        }
        joinInvite(code, game)
    }

    /** "Add and join": the game goes on the shelf and the invitation carries on as it would have. */
    fun confirmInvite() {
        val pending = _state.value.pendingInvite ?: return
        _state.update { it.copy(pendingInvite = null) }
        store.addToShelf(pending.game)
        joinInvite(pending.code, pending.game)
    }

    /** "Not now": an invitation is declined as its Decline button does (the partner hears you can't play); a turn is just left. */
    fun declineInvite() {
        val pending = _state.value.pendingInvite ?: return
        _state.update { it.copy(pendingInvite = null) }
        val profile = store.profile.value
        val server = profile.partner ?: return
        val to = pending.from.device ?: return
        if (!pending.from.isInvite) return
        viewModelScope.launch {
            try {
                PushApi(server.serverUrl, server.password).reply(profile.deviceId, to, accepted = false, code = pending.code)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Nothing to do: the inviter will simply not see you join.
            }
        }
    }

    private fun joinInvite(code: String, game: GameKind) {
        val partner = store.profile.value.partner
        if (partner == null) {
            _state.update { it.copy(joinCode = code) }
            return join()
        }
        if (partner.code != code) store.setPartner(partner.copy(code = code, myPlayerId = null))
        playWithPartner(game)
    }

    private fun startOnline(
        url: String,
        password: String = store.profile.value.serverPassword,
        then: GameKind? = null,
        code: String = "",
        open: suspend (BattleBackend, Hello) -> JSONObject,
    ) {
        startSession(BattleBackend.forUrl(url, password), BattleMode.ONLINE, server = url to password, then = then, code = code, open = open)
    }

    // --- Nearby (offline) battles -------------------------------------------------------------

    /**
     * This phone opens a nearby room with [BattleUiState.nearbyCode] and waits. Only a phone
     * given the code can join; the code is kept for next time.
     */
    fun hostNearby() {
        val code = _state.value.nearbyCode
        if (code.length < 4) return showMessage("The room code needs at least 4 letters or digits.")
        if (Problems.bluetoothOff(getApplication())) return showProblem(Problems.bluetooth)
        store.setNearbyCode(code)
        val p = store.profile.value
        val host = NearbyHost(getApplication(), displayName(p.name), p.avatar)
        // The room waits in the menu; you pick a game together once the others are in.
        startSession(host, BattleMode.NEARBY) { b, me -> b.create(code, me, GameKind.SUDOKU) }
    }

    /** Finds the nearby room with [BattleUiState.nearbyCode] and joins it. */
    fun joinNearby() {
        val code = _state.value.nearbyCode
        if (code.length < 4) return showMessage("Enter the room code from the other phone.")
        if (Problems.bluetoothOff(getApplication())) return showProblem(Problems.bluetooth)
        store.setNearbyCode(code)
        startSession(NearbyGuest(getApplication()), BattleMode.NEARBY, code = code) { b, me -> b.join(code, me) }
    }

    // --- Sessions -----------------------------------------------------------------------------

    /**
     * Connects with [open], then (in a room that plays game after game) goes to [then]'s lobby,
     * or to the menu when null, where everyone sees where the others are. A match this player
     * is back in stays on screen.
     */
    private fun startSession(
        newBackend: BattleBackend,
        mode: BattleMode,
        server: Pair<String, String>? = null,
        then: GameKind? = null,
        /** The code being joined, for a message that says which room wasn't found. */
        code: String = "",
        open: suspend (BattleBackend, Hello) -> JSONObject,
    ) = runBusy {
        val p = store.profile.value
        val sentAt = System.currentTimeMillis()
        val json = try {
            open(newBackend, Hello(displayName(p.name), p.avatar, p.deviceId))
        } catch (e: Exception) {
            newBackend.close()
            if (e is CancellationException) throw e
            // A failure with a known fix shows that fix instead of a bare message.
            val problem = Problems.connecting(e, getApplication(), mode == BattleMode.NEARBY, code, p.partner?.name)
            if (problem != null) {
                _state.update { it.copy(problem = problem) }
                return@runBusy
            }
            throw e
        }
        backend = newBackend
        sessionServer = server
        playerId = json.getString("playerId")
        loadedRound = -1
        recordedRound = -1
        scoredRound = -1
        notedStart = null
        lastSentBoard = null
        bestRoundTripMs = Long.MAX_VALUE
        lastVersion = -1
        lastOpponentEmojiSeq = -1
        talliedRound = -1
        _state.update { it.copy(mode = mode, opponentReaction = null, myReaction = null, tally = emptyMap(), record = null, recordRound = -1) }
        val room = applyResponse(json, sentAt, record = false)
        // Joining a finished room must not count its old result again.
        if (room.status == RoomStatus.FINISHED) {
            recordedRound = room.round
            scoredRound = room.round
        }
        if (newBackend.pushes != null) startListening(newBackend) else startPolling()
        val id = playerId
        val inMatch = room.status == RoomStatus.COUNTDOWN || room.status == RoomStatus.PLAYING
        // A match you paused stays paused: going to the menu now would give it up.
        if (room.inSession && id != null && !(inMatch && (room.atGame || room.pausedByMe))) {
            val sent = System.currentTimeMillis()
            val answer = try {
                if (then != null) newBackend.openGame(room.code, id, then) else newBackend.toMenu(room.code, id)
            } catch (e: ApiException) {
                throw if (then != null) serverTooOld(e, then, mode == BattleMode.ONLINE) else e
            }
            applyResponse(answer, sent, record = false)
        }
    }

    // --- One connection, many games -----------------------------------------------------------

    /** Opens [game] in the room you're connected to, or joins it if it's the open one. The others see where you went. */
    fun openGame(game: GameKind) = runBusy {
        val room = _state.value.room ?: return@runBusy
        val id = playerId ?: return@runBusy
        _state.update { it.copy(hostGame = game) }
        val sentAt = System.currentTimeMillis()
        val answer = try {
            requireBackend().openGame(room.code, id, game)
        } catch (e: ApiException) {
            throw serverTooOld(e, game, _state.value.mode == BattleMode.ONLINE)
        }
        applyResponse(answer, sentAt)
    }

    /**
     * Back to the games, still connected. Giving up a match being played is the caller's
     * question to ask. A room that plays only one game is left instead.
     */
    fun backToGames() {
        val room = _state.value.room ?: return
        val id = playerId ?: return
        val b = backend ?: return
        if (!room.inSession) return leave()
        // The menu shows at once; the room's answer follows.
        _state.update { it.copy(room = room.copy(me = room.me.copy(at = null))) }
        viewModelScope.launch {
            try {
                val sentAt = System.currentTimeMillis()
                applyResponse(b.toMenu(room.code, id), sentAt)
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                if (e.fatal) endSession(e.message) else showMessage(e.message, Tone.Bad)
            } catch (e: IOException) {
                showMessage("Network problem: ${e.message ?: "no connection"}", Tone.Bad)
            }
        }
    }

    /**
     * Pause the match being played: the menu shows, the match waits up to ten minutes for you
     * and your partner sees you're away. [resume] (or opening the game again) comes back.
     */
    fun pause() {
        val room = _state.value.room ?: return
        if (!room.inSession) return
        _state.update { it.copy(room = room.copy(me = room.me.copy(at = null, pausedMs = PAUSE_MS))) }
        send { b, id -> b.pause(room.code, id, true) }
    }

    /** Back to the match you paused. */
    fun resume() {
        val room = _state.value.room ?: return
        _state.update { it.copy(room = room.copy(me = room.me.copy(at = room.game, pausedMs = null))) }
        send { b, id -> b.pause(room.code, id, false) }
    }

    /** Ask your partner to start this match again ([want]), or take the ask back. */
    fun wantRestart(want: Boolean = true) {
        val room = _state.value.room ?: return
        _state.update { it.copy(room = room.copy(me = room.me.copy(wantsRestart = want))) }
        send { b, id -> b.restart(room.code, id, want) }
    }

    /** Ready for another round of whatever game is open (the same as its Rematch), or not ready any more. */
    fun rematch() {
        val room = _state.value.room ?: return
        when (room.game) {
            GameKind.SHIPS -> readyShips()
            GameKind.NUMBERS -> readyNumbers()
            GameKind.GRID -> readyGrid()
            GameKind.SLIDE -> readySlide()
            GameKind.SUDOKU -> if (room.picksByOpener) readySudoku() else chooseLevel(room.me.difficulty ?: room.difficulty ?: Difficulty.MEDIUM)
            else -> readyTurns()
        }
    }

    /**
     * Opens [game] for everyone in the room to follow: your partner gets the invite. A match
     * being played is given up first (the caller asks).
     */
    fun switchGame(game: GameKind) = runBusy {
        val room = _state.value.room ?: return@runBusy
        val id = playerId ?: return@runBusy
        val b = requireBackend()
        if (room.status == RoomStatus.COUNTDOWN || room.status == RoomStatus.PLAYING) {
            val sent = System.currentTimeMillis()
            applyResponse(b.toMenu(room.code, id), sent)
        }
        _state.update { it.copy(hostGame = game) }
        val sentAt = System.currentTimeMillis()
        applyResponse(b.openGame(room.code, id, game), sentAt)
    }

    /** Sends [call] to the room and applies its answer; failures show as a message. */
    private fun send(call: suspend (BattleBackend, String) -> org.json.JSONObject) {
        val id = playerId ?: return
        val b = backend ?: return
        viewModelScope.launch {
            try {
                val sentAt = System.currentTimeMillis()
                applyResponse(call(b, id), sentAt)
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                if (e.fatal) endSession(e.message) else showMessage(e.message, Tone.Bad)
            } catch (e: IOException) {
                showMessage("Network problem: ${e.message ?: "no connection"}", Tone.Bad)
            }
        }
    }

    private fun checkedUrl(): String? {
        val url = store.profile.value.scriptUrl
        if (!url.startsWith("https://")) {
            showMessage("To play online, paste the message you were sent: it has the link.")
            return null
        }
        return url
    }

    /** For tests: a session on [b] whose first reply is [json], without connecting. */
    internal fun attach(b: BattleBackend, id: String, json: JSONObject) {
        backend = b
        playerId = id
        applyResponse(json, sentAt = null, record = false)
    }

    // --- Lobby and match ----------------------------------------------------------------------

    /** A puzzle of any layout but Classic, made off the main thread. */
    private suspend fun makeSudoku(shape: com.pippop.game.SudokuShape, level: Difficulty) = withContext(Dispatchers.Default) {
        com.pippop.game.words.Isograms.load(getApplication<Application>())
        com.pippop.game.BigGenerator.generate(shape, level, words = com.pippop.game.words.Isograms.words)
    }

    /**
     * Tapping a level marks you ready for it; tapping your chosen level again cancels.
     * The round starts once both players are ready with the same level.
     */
    fun chooseLevel(level: Difficulty) {
        val room = _state.value.room ?: return
        val cancel = room.me.ready && room.me.difficulty == level
        val me = if (cancel) room.me.copy(ready = false) else room.me.copy(ready = true, difficulty = level)
        val shape = room.sudokuShape
        if (!cancel && room.game == GameKind.SUDOKU && shape.phoneMade && room.setsOptions) {
            // Any layout but Classic: this phone makes the puzzle (in a moment) and sends it with Ready.
            sendReady(room.copy(me = me)) { b, id ->
                val made = makeSudoku(shape, level)
                b.readyBig(room.code, id, true, level, SentPuzzle(made.puzzle, made.solution, made.marks))
            }
            return
        }
        sendReady(room.copy(me = me)) { b, id -> b.ready(room.code, id, !cancel, level) }
    }

    /**
     * Sudoku where whoever opened the game picks ([RoomState.sudokuOpener]): the Ready button. Whoever
     * opened it is ready for the level they chose (on any layout but Classic their phone makes the
     * puzzle and sends it); everyone else is just ready.
     */
    fun readySudoku() {
        val room = _state.value.room ?: return
        val ready = !room.me.ready
        val level = room.sudokuLevel ?: Difficulty.MEDIUM
        val shape = room.sudokuShape
        val shown = room.copy(me = room.me.copy(ready = ready, difficulty = if (ready && room.setsOptions) level else room.me.difficulty))
        if (ready && room.setsOptions && shape.phoneMade) {
            sendReady(shown) { b, id ->
                val made = makeSudoku(shape, level)
                b.readyBig(room.code, id, true, level, SentPuzzle(made.puzzle, made.solution, made.marks))
            }
        } else {
            sendReady(shown) { b, id -> b.ready(room.code, id, ready, if (room.setsOptions) level else null) }
        }
    }

    /** Sudoku, where the opener picks: the level for the next round; everyone gets ready again. */
    fun setSudokuLevel(level: Difficulty) {
        val room = _state.value.room ?: return
        if (!room.setsOptions || room.sudokuLevel == level) return
        sendReady(room.copy(sudokuLevel = level, me = room.me.copy(ready = false))) { b, id ->
            b.setOptions(room.code, id, sudokuOptions(room, level = level))
        }
    }

    /** Sudoku's options as sent: Race or Together, the board and, where the opener picks, the level. */
    private fun sudokuOptions(room: RoomState, together: Boolean = room.sudokuTogether, shape: com.pippop.game.SudokuShape = room.sudokuShape, level: Difficulty? = room.sudokuLevel) =
        JSONObject().put("mode", if (together) "together" else "race").put("shape", shape.key).apply { if (room.sudokuOpener && level != null) put("level", level.key) }

    /** A line from another player arrives: `line_sent`, a little quieter, silent while Their moves is off. */
    private fun playLineSent() {
        sfx.play(Sound.LINE_SENT, Sfx.OTHERS, others = true)
    }

    /** Sends a quick reaction; it shows next to your name on both phones. */
    fun react(reaction: Reaction) {
        val room = _state.value.room ?: return
        val id = playerId ?: return
        val b = backend ?: return
        val now = System.currentTimeMillis()
        if (Takeover.locked(now)) return
        Takeover.takeOver(reaction, now)
        store.noteReactionSent(reaction)
        _state.update { it.copy(myReaction = ShownReaction(reaction, now)) }
        viewModelScope.launch {
            try {
                val sentAt = System.currentTimeMillis()
                applyResponse(b.emoji(room.code, id, reaction), sentAt)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // A lost reaction is not worth an error message.
            }
        }
    }

    /**
     * What a reaction tray does with a tap on one of the player's lines: [afterSend] runs once it is sent
     * (the tray closes). Null where the server has no "lines" cap, so the tray shows no lines and text
     * is never sent to a server that would not understand it.
     */
    fun lineSender(afterSend: () -> Unit = {}): ((String) -> Unit)? {
        val room = _state.value.room ?: return null
        if (ChatLines.CAP !in room.caps) return null
        return { text -> sendLine(text); afterSend() }
    }

    /** Says [text] (one of the player's lines) next to your name on every phone. Only to a server with the "lines" cap. */
    fun sendLine(text: String) {
        val room = _state.value.room ?: return
        val id = playerId ?: return
        val b = backend ?: return
        if (ChatLines.CAP !in room.caps) return
        val line = ChatLines.clean(text)
        if (line.isEmpty()) return
        val now = System.currentTimeMillis()
        if (Takeover.locked(now)) return
        _state.update { it.copy(myReaction = ShownReaction(null, now, line)) }
        viewModelScope.launch {
            try {
                val sentAt = System.currentTimeMillis()
                applyResponse(b.line(room.code, id, line), sentAt)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // A lost line is not worth an error message.
            }
        }
    }

    /** The stickers kept on this phone; where a sticker someone sent is fetched when this phone does not have it. */
    private val packStore by lazy { StickerStore.get(getApplication()) }
    private val packReceiver by lazy { PackReceiver(packStore) }

    /**
     * What a reaction tray does with a tap on a downloaded sticker: [afterSend] runs once it is sent (the tray
     * closes). Null where the server has no "packs" cap, so the tray has no "+" and no pack stickers, and a
     * `p:` key is never sent to a server that would not understand it.
     */
    fun packSender(afterSend: () -> Unit = {}): ((String) -> Unit)? {
        val room = _state.value.room ?: return null
        if (PackKey.CAP !in room.caps) return null
        return { id -> sendPack(id); afterSend() }
    }

    /** Sends the downloaded sticker [id] ([PackKey]) next to your name on every phone. Only to a server with the "packs" cap. */
    fun sendPack(id: String) {
        val room = _state.value.room ?: return
        val me = playerId ?: return
        val b = backend ?: return
        if (PackKey.CAP !in room.caps || !PackKey.validId(id)) return
        val sticker = packStore.get(id) ?: return
        val now = System.currentTimeMillis()
        if (Takeover.locked(now)) return
        _state.update { it.copy(myReaction = ShownReaction(null, now, pack = sticker)) }
        viewModelScope.launch {
            try {
                val sentAt = System.currentTimeMillis()
                applyResponse(b.sticker(room.code, me, id), sentAt)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // A lost sticker is not worth an error message.
            }
        }
    }

    /**
     * A sticker [id] from [name]: shown once this phone has it, or as its name in a bubble if that takes
     * more than two seconds or fails ([PackReceiver]).
     */
    private fun showPack(name: String, id: String, seq: Int) {
        viewModelScope.launch {
            val got = try {
                packReceiver.receive(id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                PackShown.Name(id)
            }
            val at = System.currentTimeMillis()
            val shown = when (got) {
                is PackShown.Sticker -> ShownReaction(null, at, pack = got.sticker, seq = seq)
                is PackShown.Name -> ShownReaction(null, at, line = got.name, seq = seq)
            }
            _state.update { s ->
                // A reaction that came after this one has already been shown: this late one must not cover it.
                if ((s.otherReactions[name]?.seq ?: -1) > seq) s
                else s.copy(
                    opponentReaction = if ((s.opponentReaction?.seq ?: -1) > seq) s.opponentReaction else shown,
                    otherReactions = s.otherReactions + (name to shown),
                )
            }
        }
    }

    fun shuffleFleet() = _state.update { it.copy(fleetDraft = Fleet.random()) }

    /** Ship Battle: the fleet as arranged by hand. */
    fun setFleet(fleet: List<Ship>) = _state.update { if (it.room?.me?.ready == true) it else it.copy(fleetDraft = fleet) }

    /** Ship Battle: ready with the drafted fleet, or not ready any more. */
    fun readyShips() {
        val room = _state.value.room ?: return
        val fleet = _state.value.fleetDraft
        sendReady(room.copy(me = room.me.copy(ready = !room.me.ready))) { b, id -> b.readyShips(room.code, id, !room.me.ready, fleet) }
    }

    /** Turn games: ready for the next round, or not ready any more. */
    fun readyTurns() {
        val room = _state.value.room ?: return
        sendReady(room.copy(me = room.me.copy(ready = !room.me.ready))) { b, id -> b.ready(room.code, id, !room.me.ready, null) }
    }

    private var readying = false

    /**
     * Ready buttons: [shown] (the room with your new ready state) appears at once, and the
     * server's answer replaces it. If the server refuses or can't be reached, it is undone.
     */
    private fun sendReady(shown: RoomState, request: suspend (BattleBackend, String) -> JSONObject) {
        val before = _state.value.room ?: return
        val id = playerId ?: return
        val b = backend ?: return
        if (readying) return
        readying = true
        _state.update { it.copy(room = shown) }
        viewModelScope.launch {
            try {
                val sentAt = System.currentTimeMillis()
                applyResponse(request(b, id), sentAt)
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                undo(shown, before)
                if (e.fatal) endSession(e.message) else showMessage(e.message, Tone.Bad)
            } catch (e: IOException) {
                undo(shown, before)
                showMessage("Network problem, try again.", Tone.Bad)
            } catch (e: RuntimeException) {
                // Making the puzzle failed: the button has to work again.
                undo(shown, before)
                showMessage("Couldn't get the game ready. Try again.", Tone.Bad)
            } finally {
                readying = false
            }
        }
    }

    /** Puts [before] back if the screen still shows the guess [shown] (no newer state arrived). */
    private fun undo(shown: RoomState?, before: RoomState) {
        if (shown != null) _state.update { if (it.room === shown) it.copy(room = before) else it }
    }

    /** Connect Four: drop a disc into [col]. */
    fun dropDisc(col: Int) {
        val turns = _state.value.room?.turns ?: return
        val board = turns.board ?: return
        val cell = ConnectFour.landing(board, col) ?: return
        val shown = turns.copy(board = board.replaceAt(cell, 'm'), lastCell = cell, lastMoveByMe = true, turn = "opponent")
        playMove(JSONObject().put("col", col), shown)
    }

    /** Dots & Boxes: draw [line]. */
    fun drawLine(line: Int) {
        val turns = _state.value.room?.turns ?: return
        val lines = turns.lines ?: return
        // Whether it closes a box (and keeps the turn) is the server's call; the line shows now.
        if (lines.getOrNull(line) == '.') playMove(JSONObject().put("line", line), turns.copy(lines = lines.replaceAt(line, 'm'), lastLine = line, lastMoveByMe = true))
    }

    /** Ultimate Tic-Tac-Toe: mark [cell]. */
    fun markCell(cell: Int) {
        val turns = _state.value.room?.turns ?: return
        val pos = TttPosition(turns.board ?: return, turns.smallBoards ?: return, turns.nextBoard ?: -1)
        if (!Ttt.isLegal(pos, cell)) return
        val after = Ttt.play(pos, 'm', cell)
        val shown = turns.copy(
            board = after.cells, smallBoards = after.boards, nextBoard = after.next.takeIf { it >= 0 },
            lastCell = cell, lastMoveByMe = true, turn = "opponent",
        )
        playMove(JSONObject().put("cell", cell), shown)
    }

    /** Memory Pairs: flip [card]. */
    fun flipCard(card: Int) {
        val turns = _state.value.room?.turns ?: return
        // The picture is the server's secret: the card starts turning and finishes when it arrives.
        if (turns.owners?.getOrNull(card) == '.' && turns.faces.getOrNull(card) == null) playMove(JSONObject().put("card", card), pendingCard = card)
    }

    /** Dominoes: put hand tile [index] on [end] ("left" or "right"). */
    fun playTile(index: Int, end: String) {
        val turns = _state.value.room?.turns ?: return
        val view = turns.dominoes ?: return
        val tile = view.hand.getOrNull(index) ?: return
        if (end !in Dominoes.fits(view.line, tile)) return
        val shown = view.copy(
            line = Dominoes.place(view.line, tile, end),
            hand = view.hand.filterIndexed { i, _ -> i != index },
            counts = view.counts + ('m' to view.hand.size - 1),
        )
        playMove(JSONObject().put("tile", index).put("end", end), turns.copy(dominoes = shown, lastMoveByMe = true, turn = "opponent"))
    }

    /** Colour Clash: play hand card [index] ([colour] names the colour for a wild). */
    fun playCard(index: Int, colour: Char? = null) {
        val turns = _state.value.room?.turns ?: return
        val view = turns.clash ?: return
        if (!view.canPlay(index)) return
        val card = view.hand[index]
        val move = JSONObject().put("card", index)
        if (colour != null) move.put("colour", colour.toString())
        // The card goes on the pile at once; who plays next is the server's call.
        val shown = view.copy(
            top = card, colour = colour ?: card[0], hand = view.hand.filterIndexed { i, _ -> i != index },
            counts = view.counts + ('m' to view.hand.size - 1), drawn = false,
        )
        playMove(move, turns.copy(clash = shown, lastMoveByMe = true))
    }

    /** Balloon Words: as this round's picker, choose the secret word. */
    fun pickBalloonWord(word: String) = playMove(JSONObject().put("word", word))

    /** Balloon Words: guess [letter]. */
    fun guessBalloonLetter(letter: Char) {
        val turns = _state.value.room?.turns ?: return
        val view = turns.balloon ?: return
        if (letter in view.guessed) return
        playMove(JSONObject().put("letter", letter.toString()), turns.copy(balloon = view.copy(guessed = view.guessed + letter)))
    }

    /** Mini Golf: a [kind] shot at [angle] with [power]; this phone works out where the ball stops. */
    fun shootGolf(kind: ShotKind, power: Double, angle: Double) {
        val turns = _state.value.room?.turns ?: return
        val golf = turns.golf ?: return
        if (turns.turn != "me") return
        val hole = golf.holeAt()
        val from = golf.balls['m']
        val shot = Golf.simulate(hole, from ?: hole.tee, kind, angle, power)
        // Lost in the sea, a pond or the fire, the ball goes back on the tee.
        val rest = shot.rest(hole)
        val shown = golf.copy(
            balls = golf.balls + ('m' to rest),
            last = GolfLastShot('m', golf.hole, from, angle, power, rest, shot.holed, (golf.last?.seq ?: 0) + 1, kind, shot.skip),
        )
        playMove(
            JSONObject().put("kind", kind.key).put("angle", angle).put("power", power).put("x", rest.x).put("y", rest.y)
                .put("holed", shot.holed).put("skip", shot.skip),
            turns.copy(turn = "opponent", golf = shown),
        )
    }

    /** Corner Blocks: lay [p]; it shows at once and the server (or nearby host) checks it. */
    fun placeBlock(p: Placement) {
        val turns = _state.value.room?.turns ?: return
        val view = turns.blocks ?: return
        if (!view.allows(p)) return
        val board = view.board.toCharArray()
        for ((cx, cy) in Blocks.shape(p.piece, p.orient)) board[(p.y + cy) * view.size + p.x + cx] = 'm'
        val shown = view.copy(board = String(board), left = view.left + ('m' to view.left['m'].orEmpty() - p.piece))
        playMove(JSONObject().put("piece", p.piece).put("orient", p.orient).put("x", p.x).put("y", p.y), turns.copy(turn = "opponent", blocks = shown))
    }

    /** Ludo: roll the die (the server rolls it). */
    fun rollDie() = playMove(JSONObject().put("roll", true))

    /** Ludo: move token [index] by the roll. */
    fun moveToken(index: Int) {
        val turns = _state.value.room?.turns ?: return
        val view = turns.ludo ?: return
        val roll = view.roll ?: return
        if (index !in view.movable) return
        // The token moves at once; captures and who goes next are the server's call.
        val mine = view.tokens['m'].orEmpty().toMutableList()
        mine[index] = if (mine[index] == -1) 0 else mine[index] + roll
        playMove(JSONObject().put("token", index), turns.copy(ludo = view.copy(tokens = view.tokens + ('m' to mine), roll = null, movable = emptyList()), lastMoveByMe = true))
    }

    /** Colour Clash: take a card from the deck. */
    fun drawCard() = playMove(JSONObject().put("draw", true))

    /** Colour Clash: keep the card you drew and end your turn. */
    fun passCard() {
        val turns = _state.value.room?.turns ?: return
        playMove(JSONObject().put("pass", true), turns.copy(lastMoveByMe = true, turn = "opponent"))
    }

    /** Dominoes: take a tile from the boneyard (when nothing in your hand fits). */
    fun drawTile() = playMove(JSONObject().put("draw", true))

    /** Dominoes: pass (when nothing fits and there is nothing to draw). */
    fun passTurn() {
        val turns = _state.value.room?.turns ?: return
        playMove(JSONObject().put("pass", true), turns.copy(lastMoveByMe = true, turn = "opponent"))
    }

    /** Dominoes: whoever opened the game changes the rules of the next match; everyone gets ready again. */
    fun setDominoOptions(options: DominoOptions) {
        val room = _state.value.room ?: return
        if (!room.setsOptions || room.options == options) return
        sendReady(room.copy(options = options, me = room.me.copy(ready = false))) { b, id -> b.setOptions(room.code, id, options.toJson()) }
    }

    /** Mini Golf: whoever opened the game picks how many islands every hole has; everyone gets ready again. */
    fun setGolfLevel(level: GolfLevel) {
        val room = _state.value.room ?: return
        if (!room.setsOptions || room.golfLevel == level) return
        sendReady(room.copy(golfLevel = level, me = room.me.copy(ready = false))) { b, id ->
            b.setOptions(room.code, id, JSONObject().put("level", level.key))
        }
    }

    /** Word Ladder: whoever opened the game picks the word length (4, 5 or 6) and the turn timer (0, 30 or 60 seconds); everyone gets ready again. */
    fun setLadderOptions(options: com.pippop.game.words.LadderOptions) {
        val room = _state.value.room ?: return
        if (!room.setsOptions || room.ladderOptions == options) return
        sendReady(room.copy(ladderOptions = options, me = room.me.copy(ready = false))) { b, id ->
            b.setOptions(room.code, id, JSONObject().put("length", options.length).put("timer", options.timer))
        }
    }

    /** Word Hunt: whoever opened the game picks the level, backwards words and timer; everyone gets ready again. The seed is never sent: the room makes it. */
    fun setHuntOptions(options: com.pippop.game.words.HuntOptions) {
        val room = _state.value.room ?: return
        if (!room.setsOptions || room.huntOptions == options.copy(seed = null)) return
        sendReady(room.copy(huntOptions = options.copy(seed = null), me = room.me.copy(ready = false))) { b, id ->
            b.setOptions(
                room.code, id,
                JSONObject().put("level", options.level.key).put("backwards", options.backwards).put("timer", options.timer),
            )
        }
    }

    /** Word Hunt: claim the word between two cells, dragged from either end. The room says "Not a word here", "Already found by <mark>" or "Too late". */
    fun huntClaim(r1: Int, c1: Int, r2: Int, c2: Int) =
        huntMove(JSONObject().put("r1", r1).put("c1", c1).put("r2", r2).put("c2", c2))

    /** Word Hunt: spend this player's one hint (the room shows where an unfound word starts, and takes 2 points). */
    fun huntHint() = huntMove(JSONObject().put("hint", true))

    /** A Word Hunt move is a race, not a turn: it goes out at once, even while an earlier one is still on its way. */
    private fun huntMove(move: JSONObject) {
        val room = _state.value.room ?: return
        val id = playerId ?: return
        val b = backend ?: return
        if (room.game != GameKind.HUNT) return
        viewModelScope.launch {
            try {
                val sentAt = System.currentTimeMillis()
                applyResponse(b.move(room.code, id, move), sentAt)
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                if (!e.fatal) {
                    haptics.play(Buzz.NOT_ALLOWED)
                    sfx.play(Sound.ERROR)
                }
                if (e.fatal) endSession(e.message) else showMessage(e.message, Tone.Bad)
            } catch (e: IOException) {
                showMessage("Network problem, try again.", Tone.Bad)
            }
        }
    }

    /** Word Ladder: change one letter of the last word into [word] (UPPERCASE or not). The server says why not. */
    fun ladderMove(word: String) = playMove(JSONObject().put("word", word.uppercase()))

    /** Word Ladder: secretly pick [word] (the server checks it and keeps it from the other phone until both are in). */
    fun ladderPick(word: String) {
        val s = _state.value
        val room = s.room ?: return
        val id = playerId ?: return
        val b = backend ?: return
        if (s.firing || room.game != GameKind.LADDER) return
        _state.update { it.copy(firing = true) }
        viewModelScope.launch {
            try {
                val sentAt = System.currentTimeMillis()
                applyResponse(b.pick(room.code, id, word.uppercase()), sentAt)
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                if (!e.fatal) {
                    haptics.play(Buzz.NOT_ALLOWED)
                    sfx.play(Sound.ERROR)
                }
                if (e.fatal) endSession(e.message) else showMessage(e.message, Tone.Bad)
            } catch (e: IOException) {
                showMessage("Network problem, try again.", Tone.Bad)
            } finally {
                _state.update { it.copy(firing = false) }
            }
        }
    }

    /** Dots & Boxes: whoever opened the game picks the board; everyone gets ready again. */
    fun setDotsBoard(board: String) {
        val room = _state.value.room ?: return
        if (!room.setsOptions || room.dotsBoard == board) return
        sendReady(room.copy(dotsBoard = board, me = room.me.copy(ready = false))) { b, id -> b.setOptions(room.code, id, JSONObject().put("board", board)) }
    }

    /** Code Breaker: whoever opened the game picks the settings (pegs, colours, repeats); everyone gets ready again. */
    fun setCodeRules(rules: com.pippop.game.code.CodeRules) {
        val room = _state.value.room ?: return
        if (!room.setsOptions || room.codeRules == rules) return
        sendReady(room.copy(codeRules = rules, me = room.me.copy(ready = false))) { b, id -> b.setOptions(room.code, id, rules.toJson()) }
    }

    /**
     * Memory Pairs: whoever opened the game picks the deck size (16, 24 or 36); everyone gets ready again. A new size
     * takes the photos away (the server says so in its next state), where the deck is the photos.
     */
    fun setMemoryCards(cards: Int) {
        val room = _state.value.room ?: return
        if (!room.setsOptions || room.memoryCards == cards) return
        sendReady(room.copy(memoryCards = cards, memoryPhotoIds = emptyList(), me = room.me.copy(ready = false))) { b, id ->
            b.setOptions(room.code, id, JSONObject().put("cards", cards).apply { if (room.memoryPhotosOffered) put("deck", if (room.memoryDeckPhotos) "photos" else "animals") })
        }
    }

    /** Memory Pairs: whoever opened the game picks the animals or "Your photos" (only where [RoomState.memoryPhotosOffered]); everyone gets ready again. */
    fun setMemoryPhotosDeck(photos: Boolean) {
        val room = _state.value.room ?: return
        if (!room.setsOptions || !room.memoryPhotosOffered || room.memoryDeckPhotos == photos || _state.value.memoryPicking != null) return
        sendReady(room.copy(memoryDeckPhotos = photos, memoryPhotoIds = emptyList(), me = room.me.copy(ready = false))) { b, id ->
            b.setOptions(room.code, id, JSONObject().put("cards", room.memoryCards).put("deck", if (photos) "photos" else "animals"))
        }
    }

    /**
     * Memory Pairs: the opener's chosen [uris] are each cropped square, made small and sent once, one after the other
     * ([MemoryPhotos.plan] says where each goes; [onlyMissing] fills the empty places, else the set is replaced).
     * The lobby shows "3 of 8 sent" from [BattleUiState.memoryPicking]; a photo that cannot be read is skipped and said so.
     */
    fun sendMemoryPhotos(uris: List<android.net.Uri>, onlyMissing: Boolean) {
        val room = _state.value.room ?: return
        val me = playerId ?: return
        val b = backend ?: return
        if (!room.setsOptions || !room.memoryPhotosOn || _state.value.memoryPicking != null) return
        val plan = MemoryPhotos.plan(room.memoryPairs, room.memoryPhotoIds, uris.size, onlyMissing)
        if (plan.isEmpty()) return
        _state.update { it.copy(memoryPicking = MemoryPicking(plan.size)) }
        memoryJob = viewModelScope.launch {
            val made = mutableMapOf<Int, String>()
            var failed = 0
            var error: String? = null
            try {
                for ((slot, from) in plan) {
                    val photo = from?.let { MemoryPhotos.fromUri(getApplication(), uris[it]) }
                    if (from != null && photo == null) {
                        failed++
                        _state.update { s -> s.copy(memoryPicking = s.memoryPicking?.copy(sent = s.memoryPicking.sent + 1, failed = failed)) }
                        continue
                    }
                    // Decoded once here, off the main thread, so the thumbnail can be drawn at once.
                    if (photo != null) kotlinx.coroutines.withContext(Dispatchers.Default) { MemoryPhotos.decode(photo) }
                    try {
                        sendMemoryPic(b, room.code, me, slot, photo)
                    } catch (e: ApiException) {
                        // The server's pace limit: wait a moment and try this one again.
                        if (e.message?.contains("Slow down") != true) throw e
                        delay(MemoryPhotos.SEND_GAP_MS * 2)
                        sendMemoryPic(b, room.code, me, slot, photo)
                    }
                    if (photo != null) made[slot] = photo
                    _state.update { s -> s.copy(memoryPicking = s.memoryPicking?.copy(sent = s.memoryPicking.sent + 1, thumbs = made.toMap())) }
                    delay(MemoryPhotos.SEND_GAP_MS)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                error = e.message
            } catch (e: IOException) {
                error = "Network problem, try again."
            }
            // The photos this phone made need no fetching: the ids the room now holds for them are matched here.
            val ids = _state.value.room?.memoryPhotoIds.orEmpty()
            _state.update { s ->
                val mine = made.mapNotNull { (slot, photo) -> ids.getOrNull(slot)?.let { id -> id to photo } }.toMap()
                memoryPicsAsked.addAll(mine.keys)
                s.copy(memoryPicking = null, memoryPics = s.memoryPics + mine)
            }
            _state.value.room?.let(::syncMemoryPics)
            when {
                error != null -> showMessage(error, Tone.Bad)
                failed > 0 -> showMessage(if (failed == 1) "One photo could not be read." else "$failed photos could not be read.", Tone.Bad)
            }
        }
    }

    /** The photos being sent (see [sendMemoryPhotos]); cancelled when the session ends. */
    private var memoryJob: Job? = null

    private suspend fun sendMemoryPic(b: BattleBackend, code: String, me: String, slot: Int, photo: String?) {
        applyResponse(b.setMemoryPic(code, me, slot, photo), null)
    }

    /** Photo ids of the deck asked for in this session, so each is fetched once. */
    private val memoryPicsAsked = mutableSetOf<Int>()

    /**
     * Where the deck is the players' photos, each photo the room state names is fetched once by its id, decoded off the
     * main thread and checked before it is kept; a missing or unreadable one is left, and its cards show the plain animal.
     */
    private fun syncMemoryPics(room: RoomState) {
        // While this phone is sending, its own photos are not fetched back: they are matched to their ids at the end.
        if (!room.memoryPhotosOn || _state.value.memoryPicking != null) return
        val b = backend ?: return
        val me = playerId ?: return
        val ids = room.memoryPhotoIds.filterNotNull().toSet()
        if (_state.value.memoryPics.keys.any { it !in ids }) _state.update { s -> s.copy(memoryPics = s.memoryPics.filterKeys { it in ids }) }
        for (id in MemoryPhotos.toFetch(room.memoryPhotoIds, memoryPicsAsked)) {
            viewModelScope.launch {
                val photo = try {
                    b.memoryPic(room.code, me, id)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
                if (photo != null && kotlinx.coroutines.withContext(Dispatchers.Default) { MemoryPhotos.decode(photo) } != null) {
                    _state.update { it.copy(memoryPics = it.memoryPics + (id to photo)) }
                }
            }
        }
    }

    /** Tic-Tac-Toe: whoever opened the game picks normal (3 × 3) or Ultimate; everyone gets ready again. */
    fun setTttClassic(classic: Boolean) {
        val room = _state.value.room ?: return
        if (!room.setsOptions || room.tttClassic == classic) return
        sendReady(room.copy(tttClassic = classic, me = room.me.copy(ready = false))) { b, id ->
            b.setOptions(room.code, id, JSONObject().put("mode", if (classic) "classic" else "ultimate"))
        }
    }

    /**
     * Turn games: send one move when it is this player's turn. [shown] is the board with the
     * move already made, so it appears at once instead of after a trip to the server; the
     * server's answer replaces it, or it is undone if the move fails.
     */
    private fun playMove(move: JSONObject, shown: TurnsView? = null, pendingCard: Int? = null) {
        val s = _state.value
        val room = s.room ?: return
        val id = playerId ?: return
        val b = backend ?: return
        if (s.firing || room.turns?.turn != "me") return
        val guess = shown?.let { room.copy(turns = it) }
        _state.update { it.copy(firing = true, room = guess ?: it.room, pendingCard = pendingCard) }
        haptics.play(Buzz.MOVE)
        viewModelScope.launch {
            try {
                val sentAt = System.currentTimeMillis()
                applyResponse(b.move(room.code, id, move), sentAt)
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                undo(guess, room)
                if (!e.fatal) {
                    haptics.play(Buzz.NOT_ALLOWED)
                    sfx.play(Sound.ERROR)
                }
                if (e.fatal) endSession(e.message) else showMessage(e.message, Tone.Bad)
            } catch (e: IOException) {
                undo(guess, room)
                showMessage("Network problem, try again.", Tone.Bad)
            } finally {
                _state.update { it.copy(firing = false, pendingCard = null) }
            }
        }
    }

    private fun String.replaceAt(i: Int, c: Char) = substring(0, i) + c + substring(i + 1)

    /** Word Race: type a letter of the next guess. */
    fun typeLetter(letter: Char) = _state.update {
        if (it.wordInput.length < (it.room?.words?.length ?: 5)) it.copy(wordInput = it.wordInput + letter.lowercaseChar()) else it
    }

    fun deleteLetter() = _state.update { it.copy(wordInput = it.wordInput.dropLast(1)) }

    /** Word Race: send the typed word as a guess; it stays typed if the server refuses it. */
    fun submitWord() {
        val s = _state.value
        val room = s.room ?: return
        val id = playerId ?: return
        val b = backend ?: return
        val word = s.wordInput
        if (s.firing || word.length < (room.words?.length ?: 5)) return
        // Only real words count: say so at once instead of after a trip to the server.
        if (!WordList.isWord(word)) return showMessage("\"${word.uppercase()}\" isn't in the word list.")
        // Hard mode: a guess that leaves out a found letter shakes and says which, before sending.
        val hard = store.profile.value.wordsHard
        if (hard) {
            Words.hardMiss(room.words?.mine.orEmpty().mapNotNull { g -> g.word?.let { it to g.score } }, word)?.let {
                haptics.play(Buzz.NOT_ALLOWED)
                sfx.play(Sound.ERROR)
                _state.update { s2 -> s2.copy(wordShake = s2.wordShake + 1) }
                return showMessage("$it (hard mode).")
            }
        }
        _state.update { it.copy(firing = true) }
        viewModelScope.launch {
            try {
                val sentAt = System.currentTimeMillis()
                applyResponse(b.guess(room.code, id, word, hard), sentAt)
                _state.update { it.copy(wordInput = "") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                // Not a word, or the wrong length: it stays typed, and the phone says no.
                if (!e.fatal) {
                    haptics.play(Buzz.NOT_ALLOWED)
                    sfx.play(Sound.ERROR)
                }
                if (e.fatal) endSession(e.message) else showMessage(e.message, Tone.Bad)
            } catch (e: IOException) {
                showMessage("Network problem, try again.", Tone.Bad)
            } finally {
                _state.update { it.copy(firing = false) }
            }
        }
    }

    /**
     * Draw & Guess: the strokes to show when a room state arrives. A new turn or a newer clear
     * takes the server's list; a state from before your own clear is ignored. Otherwise the longer
     * list wins: strokes still on their way (yours, or live ones from your partner) are kept.
     */
    private fun mergeStrokes(round: Int, draw: DrawView, shown: List<DrawStroke>): List<DrawStroke> = when {
        (round to draw.turn) != strokesTurn || draw.clears > strokesClears -> {
            strokesTurn = round to draw.turn
            strokesClears = draw.clears
            draw.strokes
        }
        draw.clears < strokesClears -> shown
        draw.strokes.size >= shown.size -> draw.strokes
        else -> shown
    }

    /** Draw & Guess: a stroke your partner just drew, sent on its own. */
    private fun addLiveStroke(json: JSONObject) {
        val turn = _state.value.room?.draw?.turn ?: return
        if (json.optInt("turn") != turn) return
        val stroke = json.optJSONObject("stroke")?.let(DrawStroke::from) ?: return
        // A stroke a room state already brought must not show twice.
        _state.update { if (json.optInt("index") < it.drawStrokes.size) it else it.copy(drawStrokes = it.drawStrokes + stroke) }
    }

    /** Draw & Guess: you drew [stroke]; it shows at once and goes to your partner in the background. */
    fun sendStroke(stroke: DrawStroke) {
        val room = _state.value.room ?: return
        val id = playerId ?: return
        val b = backend ?: return
        if (room.draw?.drawing != true) return
        _state.update { it.copy(drawStrokes = it.drawStrokes + stroke) }
        val turn = room.draw?.turn ?: return
        viewModelScope.launch {
            // While the connection is coming back the send fails; try again for a few seconds.
            for (wait in STROKE_RETRY_MS) {
                try {
                    b.stroke(room.code, id, stroke.toJson())
                    return@launch
                } catch (e: CancellationException) {
                    throw e
                } catch (e: ApiException) {
                    return@launch // The turn is over or the stroke was refused: nothing to retry.
                } catch (e: IOException) {
                    delay(wait)
                    if (_state.value.room?.draw?.turn != turn || backend !== b) return@launch
                }
            }
        }
    }

    fun clearDrawing() {
        val room = _state.value.room ?: return
        val id = playerId ?: return
        val b = backend ?: return
        // Older states still hold the old drawing; they are ignored until the server counts this clear.
        strokesClears = (room.draw?.clears ?: 0) + 1
        _state.update { it.copy(drawStrokes = emptyList()) }
        viewModelScope.launch {
            try {
                val sentAt = System.currentTimeMillis()
                applyResponse(b.clearDrawing(room.code, id), sentAt)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                strokesClears = room.draw?.clears ?: 0
                showMessage("Could not clear the drawing, try again.", Tone.Bad)
            }
        }
    }

    /** Draw & Guess: take back your last line. It goes at once; the room's answer follows. */
    fun undoDrawing() {
        val room = _state.value.room ?: return
        val id = playerId ?: return
        val b = backend ?: return
        if (room.draw?.drawing != true || _state.value.drawStrokes.isEmpty()) return
        val strokes = _state.value.drawStrokes.toMutableList()
        while (strokes.isNotEmpty()) {
            val s = strokes.removeAt(strokes.size - 1)
            if (s.start || s.fill) break
        }
        strokesClears = (room.draw?.clears ?: 0) + 1
        _state.update { it.copy(drawStrokes = strokes) }
        viewModelScope.launch {
            try {
                val sentAt = System.currentTimeMillis()
                applyResponse(b.undoStroke(room.code, id), sentAt)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                strokesClears = room.draw?.clears ?: 0
                showMessage("Could not undo, try again.", Tone.Bad)
            }
        }
    }

    /** Draw & Guess: whoever opened the game picks the team game or the guess race; everyone gets ready again. */
    fun setDrawRace(race: Boolean) {
        val room = _state.value.room ?: return
        if (!room.setsOptions || room.drawRace == race) return
        sendReady(room.copy(drawRace = race, me = room.me.copy(ready = false))) { b, id -> b.setOptions(room.code, id, JSONObject().put("mode", if (race) "race" else "team")) }
    }

    /** Draw & Guess: guess what your partner is drawing. */
    fun guessDrawing(text: String) {
        val room = _state.value.room ?: return
        val id = playerId ?: return
        val b = backend ?: return
        if (text.isBlank()) return
        viewModelScope.launch {
            try {
                val sentAt = System.currentTimeMillis()
                applyResponse(b.guess(room.code, id, text), sentAt)
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                if (e.fatal) endSession(e.message) else showMessage(e.message, Tone.Bad)
            } catch (e: IOException) {
                showMessage("Network problem, try again.", Tone.Bad)
            }
        }
    }

    /** Ship Battle: fire at the opponent's sea. */
    fun fire(x: Int, y: Int) {
        val s = _state.value
        val room = s.room ?: return
        val id = playerId ?: return
        val b = backend ?: return
        val ships = room.ships ?: return
        if (s.firing || ships.turn != "me" || ships.myShots.any { it.x == x && it.y == y }) return
        _state.update { it.copy(firing = true, pendingShot = x to y) }
        haptics.play(Buzz.MOVE)
        viewModelScope.launch {
            try {
                val sentAt = System.currentTimeMillis()
                applyResponse(b.fire(room.code, id, x, y), sentAt)
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                if (!e.fatal) {
                    haptics.play(Buzz.NOT_ALLOWED)
                    sfx.play(Sound.ERROR)
                }
                if (e.fatal) endSession(e.message) else showMessage(e.message, Tone.Bad)
            } catch (e: IOException) {
                showMessage("Network problem, try again.", Tone.Bad)
            } finally {
                _state.update { it.copy(firing = false, pendingShot = null) }
            }
        }
    }

    fun select(index: Int) {
        _state.update { it.copy(selected = if (it.selected == index) null else index) }
        val s = _state.value
        val room = s.room ?: return
        // Sudoku together: the others see which square you're on.
        if (room.together && s.canEdit()) send { b, id -> b.coopCursor(room.code, id, s.selected ?: -1) }
    }

    fun toggleNotes() = _state.update { it.copy(notesMode = !it.notesMode) }

    /** Sudoku: whoever opened the game picks a race or one grid together; everyone gets ready again. */
    fun setSudokuTogether(together: Boolean) {
        val room = _state.value.room ?: return
        if (!room.setsOptions || room.sudokuTogether == together) return
        sendReady(room.copy(sudokuTogether = together, me = room.me.copy(ready = false))) { b, id ->
            b.setOptions(room.code, id, sudokuOptions(room, together = together))
        }
    }

    /** Sudoku: whoever opened the game picks the board, one grid or several joined; everyone gets ready again. */
    fun setSudokuShape(shape: com.pippop.game.SudokuShape) {
        val room = _state.value.room ?: return
        if (!room.setsOptions || room.sudokuShape == shape) return
        sendReady(room.copy(sudokuShape = shape, me = room.me.copy(ready = false))) { b, id ->
            b.setOptions(room.code, id, sudokuOptions(room, shape = shape))
        }
    }

    fun enterDigit(digit: Int) {
        val s = _state.value
        val index = s.selected ?: return
        val board = s.board ?: return
        if (!s.canEdit() || board.givens[index]) return
        val room = s.room
        if (room != null && room.together) {
            // One grid for everyone: notes stay on this phone, digits go to the room, which keeps
            // the right ones and takes a life for a wrong one. Placed digits can't be erased.
            val local = when {
                digit == 0 -> if (board.cells[index] == 0) board.place(index, 0) else board
                s.notesMode -> board.toggleNote(index, digit)
                else -> null
            }
            if (local != null) {
                if (local !== board) _state.update { it.copy(board = local) }
                return
            }
            if (board.cells[index] != 0) return
            send { b, id -> b.coopPlace(room.code, id, index, digit) }
            return
        }
        val updated = if (s.notesMode && digit != 0) board.toggleNote(index, digit) else board.place(index, digit)
        if (updated === board) return
        _state.update { it.copy(board = updated) }
        syncNow.trySend(Unit)
    }

    fun erase() = enterDigit(0)

    /** The pencil-mark helper: pencils in what square [index] could be (a long press), or every empty square (null). */
    fun fillNotes(index: Int?) {
        val s = _state.value
        val board = s.board ?: return
        if (!s.canEdit()) return
        val updated = if (index == null) board.fillAllNotes() else board.fillNotes(index)
        if (updated === board) return
        _state.update { it.copy(board = updated, selected = index ?: it.selected) }
        syncNow.trySend(Unit)
    }

    // ---- Air Hockey: real time ----------------------------------------------------------------
    //
    // The host's phone runs the table (it is the bottom player) and sends where everything is
    // 20 times a second; the guest sends where its paddle is. Each phone sees itself at the
    // bottom: the guest's view is the table turned round. Goals go to the server as the score.

    private val _hockey = MutableStateFlow<HockeyFrame?>(null)
    /** The table as this phone sees it (you at the bottom), many times a second. */
    val hockey: StateFlow<HockeyFrame?> = _hockey.asStateFlow()
    private var hockeyJob: Job? = null
    private var hockeyRound = -1
    private var hockeyTable: HockeyTable? = null
    // The guest: the last table from the host (host's view) and when it came; its own paddle.
    private var hockeySnapshot: HockeyFrame? = null
    private var hockeySnapshotAt = 0L
    private var myPaddle = HockeyFrame.start().bottom

    /** Air Hockey: your finger at (x, y), in your own view of the table. */
    fun moveHockeyPaddle(x: Float, y: Float) {
        val table = hockeyTable
        if (table != null) table.moveBottom(x, y) else myPaddle = HockeyTable.clampPaddle(Side.BOTTOM, x, y)
    }

    private fun stopHockey() {
        hockeyJob?.cancel()
        hockeyJob = null
        hockeyTable = null
    }

    /** Starts the table for a new round, and stops it when the round is over. */
    private fun syncHockey(room: RoomState) {
        val live = room.status == RoomStatus.COUNTDOWN || room.status == RoomStatus.PLAYING
        if (!live) {
            stopHockey()
            return
        }
        if (room.round == hockeyRound && hockeyJob != null) return
        stopHockey()
        hockeyRound = room.round
        hockeySnapshot = null
        myPaddle = HockeyFrame.start().bottom
        _hockey.value = HockeyFrame.start()
        hockeyJob = viewModelScope.launch { if (room.isHost) hostHockey(room.code) else guestHockey() }
    }

    private fun playingNow(): Boolean {
        val s = _state.value
        return s.phase(s.serverNow()) == RoomStatus.PLAYING
    }

    private suspend fun hostHockey(code: String) {
        val table = HockeyTable().also { hockeyTable = it }
        var last = System.nanoTime()
        var lastSent = 0L
        var reported = 0 to 0
        while (true) {
            delay(HOCKEY_FRAME_MS)
            val now = System.nanoTime()
            val dt = (now - last) / 1e9f
            last = now
            if (!playingNow()) continue
            val scorer = table.step(dt)
            val f = table.frame
            _hockey.value = f
            if (scorer != null && (f.bottomScore to f.topScore) != reported) {
                reported = f.bottomScore to f.topScore
                val score = listOf(f.bottomScore, f.topScore)
                viewModelScope.launch {
                    val id = playerId ?: return@launch
                    try {
                        applyResponse(backend?.hockeyScore(code, id, score) ?: return@launch, null)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        showMessage("Couldn't send the score; it goes with the next goal.", Tone.Bad)
                        reported = -1 to -1
                    }
                }
                if (f.bottomScore >= Hockey.GOALS || f.topScore >= Hockey.GOALS) break
            }
            val ms = System.currentTimeMillis()
            if (ms - lastSent >= HOCKEY_SEND_MS) {
                lastSent = ms
                backend?.sendLive(f.toLive())
            }
        }
    }

    private suspend fun guestHockey() {
        var lastSent = 0L
        var sentPaddle: Body? = null
        while (true) {
            delay(HOCKEY_FRAME_MS)
            val snap = hockeySnapshot
            if (snap != null) {
                // Your view is the host's table turned round; the puck moves on from where it was last seen.
                val age = (System.currentTimeMillis() - hockeySnapshotAt) / 1000f
                val mine = snap.flipped()
                _hockey.value = mine.copy(puck = mine.puck.ahead(age), bottom = myPaddle)
            } else {
                _hockey.value = _hockey.value?.copy(bottom = myPaddle)
            }
            val ms = System.currentTimeMillis()
            if (playingNow() && ms - lastSent >= HOCKEY_SEND_MS && myPaddle != sentPaddle) {
                lastSent = ms
                sentPaddle = myPaddle
                val onTable = myPaddle.flip()
                backend?.sendLive(JSONObject().put("g", JSONArray().put(onTable.x.toDouble()).put(onTable.y.toDouble())))
            }
        }
    }

    /** A live message from the other phone: the host's table, or the guest's paddle. */
    private fun onLive(data: JSONObject) {
        val table = hockeyTable
        if (table != null) {
            data.optJSONArray("g")?.let { table.moveTop(it.optDouble(0).toFloat(), it.optDouble(1).toFloat()) }
        } else {
            hockeyFrameFrom(data)?.let {
                hockeySnapshot = it
                hockeySnapshotAt = System.currentTimeMillis()
            }
        }
    }

    private fun HockeyFrame.toLive(): JSONObject {
        fun body(b: Body) = JSONArray().put(b.x.toDouble()).put(b.y.toDouble()).put(b.vx.toDouble()).put(b.vy.toDouble())
        return JSONObject().put("p", body(puck)).put("b", body(bottom)).put("t", body(top))
            .put("s", JSONArray().put(bottomScore).put(topScore))
    }

    private fun hockeyFrameFrom(data: JSONObject): HockeyFrame? {
        fun body(key: String): Body? = data.optJSONArray(key)?.let {
            Body(it.optDouble(0).toFloat(), it.optDouble(1).toFloat(), it.optDouble(2).toFloat(), it.optDouble(3).toFloat())
        }
        val score = data.optJSONArray("s")
        return HockeyFrame(body("p") ?: return null, body("b") ?: return null, body("t") ?: return null, score?.optInt(0) ?: 0, score?.optInt(1) ?: 0)
    }

    /** Letter Grid: ready (or not). The host's phone rolls the next grid and sends it with its Ready. */
    fun readyGrid() {
        val room = _state.value.room ?: return
        val ready = !room.me.ready
        val letters = if (ready && room.isHost) LetterGridGenerator().generate() else null
        sendReady(room.copy(me = room.me.copy(ready = ready))) { b, id -> b.readyGrid(room.code, id, ready, letters) }
    }

    /**
     * Letter Grid: a traced word. It is checked here first (on the grid, in the list, not
     * found already) so a miss is told at once; a good word shows in your list straight away.
     */
    fun findGridWord(word: String) {
        val room = _state.value.room ?: return
        val grid = room.grid ?: return
        val letters = grid.letters ?: return
        val id = playerId ?: return
        val b = backend ?: return
        val w = word.lowercase()
        if (w.length < 3) return
        if (w in grid.mine) return showMessage("You already found ${w.uppercase()}.")
        LetterGrid.problem(letters, w)?.let { return showMessage(it) }
        val shown = room.copy(grid = grid.copy(mine = grid.mine + w))
        _state.update { it.copy(room = shown) }
        viewModelScope.launch {
            try {
                val sentAt = System.currentTimeMillis()
                applyResponse(b.guess(room.code, id, w), sentAt)
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                undo(shown, room)
                if (e.fatal) endSession(e.message) else showMessage(e.message, Tone.Bad)
            } catch (e: IOException) {
                undo(shown, room)
                showMessage("Network problem, try again.", Tone.Bad)
            }
        }
    }

    /** Code Breaker: set your code, or (once both are set) guess theirs. Bingo claims go the same way. */
    fun sendCode(code: String) {
        val room = _state.value.room ?: return
        val id = playerId ?: return
        val b = backend ?: return
        if (_state.value.firing || (room.game == GameKind.CODE && !(room.codeGame?.rules ?: room.codeRules).isCode(code))) return
        _state.update { it.copy(firing = true) }
        viewModelScope.launch {
            try {
                val sentAt = System.currentTimeMillis()
                applyResponse(b.guess(room.code, id, code), sentAt)
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                if (e.fatal) endSession(e.message) else showMessage(e.message, Tone.Bad)
            } catch (e: IOException) {
                showMessage("Network problem, try again.", Tone.Bad)
            } finally {
                _state.update { it.copy(firing = false) }
            }
        }
    }

    /** Slide Race: ready (or not). The host's phone shuffles the next puzzle and sends it with its Ready. */
    fun readySlide() {
        val room = _state.value.room ?: return
        val ready = !room.me.ready
        val tiles = if (ready && room.isHost) Slide.shuffle(room.slide?.level?.size ?: 3) else null
        sendReady(room.copy(me = room.me.copy(ready = ready))) { b, id -> b.readySlide(room.code, id, ready, tiles) }
    }

    /** Slide Race: the host picks the size of the next puzzle; everyone gets ready again. */
    /** Slide Race: the opener sets the photo everyone slides (base64 JPEG), or null for numbers. */
    fun setSlidePhoto(photo: String?) {
        val room = _state.value.room ?: return
        if (!room.setsOptions) return
        _state.update { it.copy(slidePhoto = photo) }
        send { b, id -> b.setSlidePhoto(room.code, id, photo) }
    }

    /** Fetches the room's photo once its id is new, so it never rides along with every move. */
    private fun fetchSlidePhoto(room: RoomState) {
        val want = room.slide?.photoId
        if (want == _state.value.slidePhotoId) return
        _state.update { it.copy(slidePhotoId = want, slidePhoto = if (want == null) null else it.slidePhoto) }
        if (want == null) return
        val id = playerId ?: return
        val b = backend ?: return
        viewModelScope.launch {
            val photo = runCatching { b.slidePhoto(room.code, id) }.getOrNull()
            _state.update { if (it.slidePhotoId == want) it.copy(slidePhoto = photo) else it }
        }
    }

    /** Photos asked for in this session, so each id is fetched once. */
    private val facesAsked = mutableSetOf<Int>()

    /** What this phone last told the room's server about your own photo. */
    private var faceSent: Faces.Sent? = null

    /**
     * Your photo goes to the room's server, and the others' photos are fetched, only where the room lists the
     * cap "faces" (see [Faces.share]). Each photo is fetched once per id; a missing or unreadable one is left, and
     * that player shows as their animal.
     */
    private fun syncFaces(room: RoomState) {
        if (Faces.CAP !in room.caps) return
        val b = backend ?: return
        val me = playerId ?: return
        when (val a = Faces.share(room.caps, room.code, store.profile.value.face, room.me.photoId, faceSent)) {
            Faces.Share.Nothing -> Unit
            is Faces.Share.Send -> sendFace(room.code, a.photo)
            Faces.Share.Remove -> sendFace(room.code, null)
        }
        val ids = room.others.mapNotNull { it.photoId }.toSet()
        if (_state.value.faces.keys.any { it !in ids }) _state.update { s -> s.copy(faces = s.faces.filterKeys { it in ids }) }
        for (id in ids) {
            if (!facesAsked.add(id)) continue
            viewModelScope.launch {
                val photo = try {
                    b.face(room.code, me, id)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
                // Decoding is work, and the photo came from another phone: off the main thread, and checked first.
                if (photo != null && kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { Faces.decode(photo) } != null) {
                    _state.update { it.copy(faces = it.faces + (id to photo)) }
                    _state.value.room?.let { keepPartnerFace(it) }
                }
            }
        }
        keepPartnerFace(room)
    }

    private fun sendFace(code: String, photo: String?) {
        val me = playerId ?: return
        val b = backend ?: return
        val sent = Faces.Sent(code, photo)
        faceSent = sent
        viewModelScope.launch {
            try {
                applyResponse(b.setFace(code, me, photo), null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // No error message (the others see the animal), but the next room update tries again.
                if (faceSent == sent) faceSent = null
            }
        }
    }

    /** The saved partner's last photo, kept with them for the scoreboard and the cups once their photo has arrived. */
    private fun keepPartnerFace(room: RoomState) {
        val partner = store.profile.value.partner ?: return
        when (val a = Faces.partnerFace(partner, room.others, room.caps, _state.value.faces)) {
            Faces.PartnerFace.Keep -> Unit
            Faces.PartnerFace.Clear -> store.setPartnerFace(null)
            is Faces.PartnerFace.Set -> store.setPartnerFace(a.photo)
        }
    }

    fun setSlideLevel(level: SlideLevel) {
        val room = _state.value.room ?: return
        val slide = room.slide ?: return
        if (!room.setsOptions || slide.level == level) return
        sendReady(room.copy(slide = slide.copy(level = level, size = level.size), me = room.me.copy(ready = false))) { b, id ->
            b.setOptions(room.code, id, JSONObject().put("level", level.key))
        }
    }

    /** Bingo: dab (or un-dab) square [index] of your card; only called numbers take a dab. */
    fun dabBingo(index: Int) {
        val s = _state.value
        val room = s.room ?: return
        val bingo = room.bingo ?: return
        val card = bingo.card ?: return
        val calls = bingo.calls ?: return
        val start = room.startAt ?: return
        if (s.phase(s.serverNow()) != RoomStatus.PLAYING || index == Bingo.FREE) return
        val n = card.getOrNull(index) ?: return
        if (n !in calls.take(Bingo.calledCount(s.serverNow() - start))) return
        _state.update {
            val dabs = if (it.bingoRound == room.round) it.bingoDabs else emptySet()
            it.copy(bingoDabs = if (index in dabs) dabs - index else dabs + index, bingoRound = room.round)
        }
    }

    /** Bingo: claim a full line; the server checks it against the calls. */
    fun claimBingo() = sendCode(BINGO_CLAIM)

    /** Slide Race: a swipe anywhere on the screen slides the tile next to the gap that way. */
    fun swipeSlide(dx: Int, dy: Int) {
        val s = _state.value
        val slide = s.room?.slide ?: return
        val start = slide.start ?: return
        val tiles = Slide.replay(start, slide.size, s.slideMoves)
        Slide.tileForSwipe(tiles, slide.size, dx, dy)?.let(::tapSlideTile)
    }

    /** Slide Race: tap a tile in line with the gap; it (and any tiles between) slide over at once. */
    fun tapSlideTile(tile: Int) {
        val s = _state.value
        val slide = s.room?.slide ?: return
        val start = slide.start ?: return
        if (s.phase(s.serverNow()) != RoomStatus.PLAYING || s.slideRound != s.room?.round) return
        val tiles = Slide.replay(start, slide.size, s.slideMoves)
        val slides = Slide.slidesFor(tiles, slide.size, tile)
        if (slides.isEmpty()) return
        _state.update { it.copy(slideMoves = it.slideMoves + slides) }
        syncNow.trySend(Unit)
    }

    /** Number Cross: ready (or not). The host's phone builds the next puzzle and sends it with its Ready. */
    fun readyNumbers() {
        val room = _state.value.room ?: return
        val ready = !room.me.ready
        val puzzle = if (ready && room.isHost) NumberCrossGenerator().generate(room.numbers?.level ?: NumberLevel.EASY).toJson() else null
        sendReady(room.copy(me = room.me.copy(ready = ready))) { b, id -> b.readyNumbers(room.code, id, ready, puzzle) }
    }

    /** Word Race: the host picks the level (the length of the word); everyone gets ready again. */
    fun setWordLevel(level: WordLevel) {
        val room = _state.value.room ?: return
        val words = room.words ?: return
        if (!room.setsOptions || words.level == level) return
        sendReady(room.copy(words = words.copy(level = level, length = level.lengths.first()), me = room.me.copy(ready = false))) { b, id ->
            b.setOptions(room.code, id, JSONObject().put("level", level.key))
        }
    }

    /** Number Cross: the host picks the level of the next puzzle; everyone gets ready again. */
    fun setNumberLevel(level: NumberLevel) {
        val room = _state.value.room ?: return
        val numbers = room.numbers ?: return
        if (!room.setsOptions || numbers.level == level) return
        sendReady(room.copy(numbers = numbers.copy(level = level), me = room.me.copy(ready = false))) { b, id ->
            b.setOptions(room.code, id, JSONObject().put("level", level.key))
        }
    }

    /** Number Cross: pick blank [k] to fill (again to put it back). */
    fun selectBlank(k: Int) = _state.update { it.copy(numberSelected = if (it.numberSelected == k) null else k) }

    /** Number Cross: put [value] in the picked blank (or "" to empty it), then pick the next empty one. */
    fun placeNumber(value: String) {
        val s = _state.value
        val k = s.numberSelected ?: return
        val entries = s.numberEntries ?: return
        if (s.phase(s.serverNow()) != RoomStatus.PLAYING || k !in entries.indices) return
        if (entries[k] == value) return
        val updated = entries.toMutableList().also { it[k] = value }
        val next = if (value == "") k else (1..updated.size).map { (k + it) % updated.size }.firstOrNull { updated[it] == "" }
        _state.update { it.copy(numberEntries = updated, numberSelected = next, numberHistory = (it.numberHistory + listOf(entries)).takeLast(50)) }
        syncNow.trySend(Unit)
    }

    /** Number Cross: takes back the last number placed (or cleared). */
    fun undoNumber() {
        val s = _state.value
        val before = s.numberHistory.lastOrNull() ?: return
        if (s.phase(s.serverNow()) != RoomStatus.PLAYING) return
        val changed = s.numberEntries?.indices?.firstOrNull { s.numberEntries[it] != before.getOrNull(it) }
        _state.update { it.copy(numberEntries = before, numberHistory = it.numberHistory.dropLast(1), numberSelected = changed ?: it.numberSelected) }
        syncNow.trySend(Unit)
    }

    fun undo() {
        val s = _state.value
        val board = s.board ?: return
        if (!s.canEdit() || !board.canUndo || s.room?.together == true) return
        _state.update { it.copy(board = board.undo()) }
        syncNow.trySend(Unit)
    }

    fun leave() {
        val room = _state.value.room
        val id = playerId
        val old = backend
        endSession(null, closeBackend = false)
        if (old != null) {
            viewModelScope.launch {
                withContext(NonCancellable) {
                    if (room != null && id != null) runCatching { old.leave(room.code, id) }
                    old.close()
                }
            }
        }
    }

    /** Called by the UI when the app goes to or comes back from the background. */
    fun setForeground(value: Boolean) {
        foreground.value = value
        // In a turn game, closing the app disconnects so the server can send "your turn" pushes.
        if (_state.value.room?.game?.turnBased == true) {
            if (value) backend?.resume() else backend?.pause()
        }
    }

    /** Polling servers (Apps Script): ask for news every few seconds. */
    private fun startPolling() {
        sessionJob?.cancel()
        sessionJob = viewModelScope.launch {
            while (isActive) {
                val moved = withTimeoutOrNull(pollInterval()) { syncNow.receive() } != null
                // Quick successive moves go out together in one call.
                if (moved) delay(MOVE_BATCH_MS)
                // Outside a match there is nothing to miss, so don't poll from the background.
                if (!inMatch()) foreground.first { it }
                syncOnce(polling = true)
            }
        }
    }

    /** Live servers (Cloudflare, nearby phone): updates arrive by themselves; only send moves. */
    private fun startListening(b: BattleBackend) {
        sessionJob?.cancel()
        sessionJob = viewModelScope.launch {
            launch {
                b.pushes?.collect { json ->
                    if (json.optString("type") == "error") {
                        if (json.optBoolean("fatal")) endSession(json.optString("error")) else showMessage(json.optString("error"), Tone.Bad)
                    } else if (json.optString("type") == "live") {
                        onLive(json.optJSONObject("data") ?: return@collect)
                    } else if (json.optString("type") == "stroke") {
                        addLiveStroke(json)
                    } else if (json.has("me")) {
                        applyResponse(json, sentAt = null)
                    }
                }
            }
            launch { b.connected.collect { up -> _state.update { it.copy(reconnecting = !up) } } }
            while (isActive) {
                syncNow.receive()
                delay(MOVE_BATCH_MS)
                syncOnce(polling = false)
            }
        }
    }

    private fun inMatch(): Boolean {
        val s = _state.value
        val phase = s.phase(s.serverNow())
        return phase == RoomStatus.COUNTDOWN || phase == RoomStatus.PLAYING
    }

    /** Fast while the opponent is busy, slower when nothing is happening. */
    private fun pollInterval(): Long {
        val s = _state.value
        return when (s.phase(s.serverNow())) {
            RoomStatus.COUNTDOWN -> 2000L
            RoomStatus.PLAYING ->
                if (System.currentTimeMillis() - opponentActiveAt < ACTIVE_WINDOW_MS) 2000L else 4000L
            else -> 4000L
        }
    }

    private suspend fun syncOnce(polling: Boolean) {
        val s = _state.value
        val room = s.room ?: return
        val id = playerId ?: return
        val board = when {
            room.game == GameKind.SLIDE ->
                s.slideMoves.takeIf { it.isNotEmpty() && s.phase(s.serverNow()) == RoomStatus.PLAYING && s.slideRound == room.round }?.joinToString(",")
            room.game == GameKind.NUMBERS ->
                s.numberEntries?.takeIf { s.phase(s.serverNow()) == RoomStatus.PLAYING && s.numbersRound == room.round }?.joinToString(",")
            s.canEdit() && !room.together -> s.board!!.shape.encode(s.board.cells)
            else -> null
        }?.takeIf { it != lastSentBoard }
        // A live server pushes news by itself, so there is only something to do with a new board.
        if (!polling && board == null) return
        val sentAt = System.currentTimeMillis()
        try {
            val json = requireBackend().sync(room.code, id, board, lastVersion.takeIf { it >= 0 && polling })
            if (json.optBoolean("unchanged")) {
                // A stored board always changes the version, so "unchanged" means it was not stored.
                applyUnchanged(json, sentAt)
            } else {
                val updated = applyResponse(json, sentAt)
                // The server ignores boards that arrive before its own clock reaches the start.
                if (board != null && updated.status != RoomStatus.COUNTDOWN) {
                    lastSentBoard = board
                } else if (board != null && !polling) {
                    delay(EARLY_BOARD_RETRY_MS)
                    syncNow.trySend(Unit)
                }
            }
            if (polling) _state.update { it.copy(reconnecting = false) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiException) {
            if (e.fatal) endSession(e.message) else showMessage(e.message, Tone.Bad)
        } catch (e: IOException) {
            _state.update { it.copy(reconnecting = true) }
            delay(1000)
            // Try the move again once the connection is back.
            if (!polling) syncNow.trySend(Unit)
        }
    }

    /** Server clock minus local clock; the fastest round trip gives the most accurate value. */
    private fun clockOffset(serverTime: Long, sentAt: Long): Long {
        val receivedAt = System.currentTimeMillis()
        val roundTrip = receivedAt - sentAt
        if (roundTrip > bestRoundTripMs) return _state.value.clockOffsetMs
        bestRoundTripMs = roundTrip
        return serverTime - (sentAt + receivedAt) / 2
    }

    private fun applyUnchanged(json: JSONObject, sentAt: Long) {
        val offset = clockOffset(json.getLong("serverTime"), sentAt)
        val idle = if (json.isNull("opponentIdleMs")) null else json.optLong("opponentIdleMs")
        _state.update { s ->
            val room = s.room ?: return@update s
            s.copy(
                clockOffsetMs = offset,
                room = if (idle == null) room else room.copy(opponent = room.opponent?.copy(idleMs = idle)),
            )
        }
    }

    /** [sentAt] is when the request went out; null for pushed updates, which can't time the clock. */
    private fun applyResponse(json: JSONObject, sentAt: Long?, record: Boolean = true): RoomState {
        val room = parseRoom(json)
        // Your turn just came round in a turn game or Ship Battle.
        val before = _state.value.room
        fun myTurn(r: RoomState?) = r != null && r.atGame && r.status == RoomStatus.PLAYING && (r.turns?.turn == "me" || r.ships?.turn == "me")
        if (myTurn(room) && !myTurn(before)) {
            haptics.play(Buzz.YOUR_TURN)
            sfx.play(Sound.YOUR_TURN)
        }
        // Someone else came, went or tapped Ready (a reconnect blip is none of these).
        roomSounds(before, room).forEach { sfx.play(it, Sfx.OTHERS, others = true) }
        val offset = sentAt?.let { clockOffset(room.serverTime, it) } ?: _state.value.clockOffsetMs
        lastVersion = json.optInt("version", -1)
        if (room.others.map { it.progress } != _state.value.room?.others?.map { it.progress }) {
            opponentActiveAt = System.currentTimeMillis()
        }
        // A new Ship Battle round needs a fresh fleet.
        if (room.game == GameKind.SHIPS && room.status == RoomStatus.FINISHED && room.round != reshuffledRound) {
            reshuffledRound = room.round
            _state.update { it.copy(fleetDraft = Fleet.random()) }
        }
        // Show other players' reactions when new ones arrive (not old ones on first load).
        val now = System.currentTimeMillis()
        val fresh = room.others.mapNotNull { other ->
            other.emoji?.takeIf { lastOpponentEmojiSeq >= 0 && it.seq > lastOpponentEmojiSeq }?.let { other.name to it }
        }
        lastOpponentEmojiSeq = maxOf(lastOpponentEmojiSeq, room.others.maxOfOrNull { it.emoji?.seq ?: 0 } ?: 0)
        fresh.maxByOrNull { it.second.seq }?.second?.let { e ->
            e.reaction?.let { reaction ->
                Takeover.takeOver(reaction, now)
                reaction.sound?.let { sfx.play(it) }
            }
            if (e.line != null) playLineSent()
        }
        // A pack sticker is shown once this phone has it (see showPack); the rest show at once.
        fresh.forEach { (name, e) -> e.pack?.let { showPack(name, it, e.seq) } }
        val instant = fresh.filter { it.second.pack == null }
        _state.update { s ->
            var next = s.copy(room = room, clockOffsetMs = offset)
            instant.maxByOrNull { it.second.seq }?.let { (_, e) -> next = next.copy(opponentReaction = ShownReaction(e.reaction, now, e.line, seq = e.seq)) }
            if (instant.isNotEmpty()) next = next.copy(otherReactions = next.otherReactions + instant.map { (name, e) -> name to ShownReaction(e.reaction, now, e.line, seq = e.seq) })
            if (room.game == GameKind.WORDS && room.round != next.wordRound) next = next.copy(wordInput = "", wordRound = room.round)
            room.draw?.let { next = next.copy(drawStrokes = mergeStrokes(room.round, it, s.drawStrokes)) }
            room.slide?.takeIf { it.start != null && room.round != next.slideRound }?.let { sl ->
                lastSentBoard = null
                next = next.copy(slideMoves = sl.moves, slideRound = room.round)
            }
            room.numbers?.board?.let { board ->
                if (room.round != next.numbersRound) {
                    lastSentBoard = null
                    next = next.copy(
                        numberEntries = room.numbers?.entries?.takeIf { it.size == board.blanks.size } ?: List(board.blanks.size) { "" },
                        numberHistory = emptyList(),
                        numberSelected = null,
                        numbersRound = room.round,
                    )
                }
            }
            val puzzle = room.puzzle
            if (room.needsUpdate) {
                // Nothing here can be drawn or played; the game screen says so.
                next = next.copy(board = null, selected = null)
            } else if (puzzle != null && room.round != loadedRound) {
                loadedRound = room.round
                lastSentBoard = null
                next = next.copy(board = BoardState.fromPuzzle(puzzle, room.shape, room.marks), selected = null, notesMode = false)
            }
            // Sudoku together: everyone's digits, as the room has them.
            room.coop?.let { c -> next.board?.let { b -> next = next.copy(board = b.shared(c.board)) } }
            next
        }
        rememberPartner(room)
        if (room.game == GameKind.HOCKEY && room.atGame) syncHockey(room)
        if (room.game == GameKind.SLIDE) fetchSlidePhoto(room)
        syncFaces(room)
        syncMemoryPics(room)
        countForTonight(room)
        // A game starting (its countdown, or playing if it has none) is noted once per round, for you being in it.
        if (room.atGame && room.inMatch && notedStart != room.game to room.round) {
            notedStart = room.game to room.round
            store.noteGamePlayed(room.game)
        }
        // A match counts for the players who were in it, not for someone waiting in the menu.
        if (record && room.atGame && room.status == RoomStatus.FINISHED && room.winner != null && room.round != recordedRound) {
            recordedRound = room.round
            store.recordBattle(won = room.winner == "me")
        }
        // The Scoreboard keeps every match you finished with others, ties too (a restart isn't one).
        if (record && room.atGame && room.status == RoomStatus.FINISHED && room.round > 0 && room.round != scoredRound &&
            room.endReason != "restart" && room.others.isNotEmpty()
        ) {
            scoredRound = room.round
            val winner = when (room.winner) {
                "me" -> MatchRecord.ME
                // Together, a loss is everyone's: nobody beat you.
                "opponent" -> if (room.together) null else room.winnerName ?: room.opponent?.name
                else -> null
            }
            val facts = GameFacts.of(room)
            val scores = ScoreStore.get(getApplication())
            val result = MatchRecord(
                System.currentTimeMillis(), room.game, room.others.map { it.name }, winner,
                durationMs = facts.durationMs, myScore = facts.mine, theirScore = facts.theirs, winnerCount = facts.count,
            )
            // A record is judged against what was kept BEFORE this result: so first, then add.
            val broke = if (Records.canSet(room)) Records.againstPartner(scores.records.value, result) else null
            scores.add(result)
            _state.update { it.copy(record = broke, recordRound = room.round) }
        }
        return room
    }

    /** The round last counted in [BattleUiState.tally], so each result counts once. */
    private var talliedRound = -1

    /** Adds a finished match's winner (or winners, for a team) to the score since connecting. */
    private fun countForTonight(room: RoomState) {
        if (!room.atGame || room.status != RoomStatus.FINISHED || room.round == talliedRound) return
        talliedRound = room.round
        val winners = when (room.winner) {
            "me" -> listOf(TALLY_ME)
            "opponent" -> room.winnerName?.split(" & ").orEmpty()
            else -> emptyList()
        }
        if (winners.isEmpty()) return
        _state.update { s -> s.copy(tally = s.tally + winners.associateWith { (s.tally[it] ?: 0) + 1 }) }
    }

    /** Saves an online opponent so the next game is one tap away. */
    private fun rememberPartner(room: RoomState) {
        val (url, password) = sessionServer ?: return
        val opponent = room.opponent?.takeIf { !it.left } ?: return
        val old = store.profile.value.partner
        val partner = SavedPartner(
            face = Faces.carryOver(old, opponent.name, opponent.deviceId),
            serverUrl = url,
            password = password,
            code = room.code,
            name = opponent.name,
            avatar = opponent.avatar,
            deviceId = opponent.deviceId ?: old?.takeIf { it.name == opponent.name }?.deviceId,
            myPlayerId = playerId,
        )
        if (partner != old) {
            store.setPartner(partner)
            // A new partner or server: make sure this phone can be invited there.
            if (old == null || old.serverUrl != partner.serverUrl || old.deviceId != partner.deviceId) {
                viewModelScope.launch { Push.registerEverywhere(getApplication()) }
            }
        }
    }

    private fun endSession(message: String?, closeBackend: Boolean = true) {
        stopHockey()
        _hockey.value = null
        sessionJob?.cancel()
        sessionJob = null
        if (closeBackend) backend?.close()
        backend = null
        playerId = null
        sessionServer = null
        loadedRound = -1
        lastVersion = -1
        facesAsked.clear()
        memoryPicsAsked.clear()
        memoryJob?.cancel()
        memoryJob = null
        faceSent = null
        _state.update {
            it.copy(
                room = null, board = null, selected = null, notesMode = false, reconnecting = false,
                message = message, opponentReaction = null, otherReactions = emptyMap(), myReaction = null, faces = emptyMap(), memoryPics = emptyMap(), memoryPicking = null,
                hostCode = store.profile.value.partner?.code ?: Invite.randomCode(),
            )
        }
    }

    private fun requireBackend() = backend ?: throw ApiException("Not connected to a game.", fatal = true)

    private fun runBusy(block: suspend () -> Unit) {
        if (_state.value.busy) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                if (e.fatal && _state.value.room != null) endSession(e.message) else showMessage(e.message, Tone.Bad)
            } catch (e: IOException) {
                showMessage("Network problem: ${e.message ?: "no connection"}", Tone.Bad)
            } catch (e: Exception) {
                showMessage(e.message ?: "That didn't work. Try again in a moment.", Tone.Bad)
            } finally {
                _state.update { it.copy(busy = false) }
            }
        }
    }

    private fun showMessage(message: String?, tone: Tone = Tone.Neutral) = _state.update { it.copy(message = message, messageTone = tone) }

    override fun onCleared() {
        // The app is closing: tell the server so the opponent is not left waiting.
        val room = _state.value.room
        val id = playerId
        val old = backend
        if (old != null) {
            CoroutineScope(Dispatchers.IO).launch {
                if (room != null && id != null) runCatching { old.leave(room.code, id) }
                old.close()
            }
        }
    }

    private companion object {
        // How long a paused match waits (the room says exactly; this shows until it answers).
        const val PAUSE_MS = 10 * 60_000L
        const val MOVE_BATCH_MS = 700L
        // Bingo: a claim goes as a "guess" with this word; the server only checks the card.
        const val BINGO_CLAIM = "bingo"
        // Air Hockey: the table steps about 60 times a second and goes to the other phone 20 times a second.
        const val HOCKEY_FRAME_MS = 16L
        const val HOCKEY_SEND_MS = 50L
        val STROKE_RETRY_MS = listOf(500L, 1000L, 2000L, 4000L, 4000L)
        const val ACTIVE_WINDOW_MS = 15_000L
        const val EARLY_BOARD_RETRY_MS = 500L

        fun cleanCode(value: String) = value.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }.take(12)

        fun displayName(name: String) = name.trim().ifBlank { "Player" }
    }
}

/**
 * An online server that does not know [game] says the app is old ("update_needed"): it is the server that is. The player is told
 * that, in the words used for the games a Google Script link cannot play. Nearby, the same answer is about the other phone's app.
 */
internal fun serverTooOld(e: ApiException, game: GameKind, online: Boolean): ApiException =
    if (online && e.reason == "update_needed") ApiException("${game.label} needs the updated Cloudflare server. Play it nearby, or see \"Choosing a server\" in the README.", reason = "server_old") else e
