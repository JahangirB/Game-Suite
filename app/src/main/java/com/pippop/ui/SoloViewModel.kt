package com.pippop.ui

import com.pippop.data.GameKind
import com.pippop.data.SoloMetric
import com.pippop.data.SoloRecordStore
import android.app.Application
import android.content.Context
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pippop.data.Difficulty
import com.pippop.game.Generator
import com.pippop.game.SoloGame
import com.pippop.game.SoloSave
import com.pippop.game.SoloStatus
import com.pippop.game.words.Isograms
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SoloUiState(
    val game: SoloGame? = null,
    val generating: Boolean = false,
) {
    /** A game the player can pick up again from the home screen. */
    val canContinue get() = game?.isActive == true
}

/** The standalone game: no server involved. An unfinished game is kept across app restarts. */
class SoloViewModel(app: Application) : AndroidViewModel(app) {
    // The file keeps the app's first name: renaming it would lose the game in progress.
    private val prefs = app.getSharedPreferences("arcade_sudoku_solo", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(SoloUiState(game = SoloSave.decode(prefs.getString(KEY_SAVE, null))))
    val state: StateFlow<SoloUiState> = _state.asStateFlow()

    private var ticker: Job? = null

    fun startNew(difficulty: Difficulty, shape: com.pippop.game.SudokuShape = com.pippop.game.SudokuShape.CLASSIC) {
        if (_state.value.generating) return
        // Set before anything else, so a second tap finds it and makes no second game.
        _state.update { it.copy(generating = true) }
        viewModelScope.launch {
            val game = withContext(Dispatchers.Default) {
                if (shape.phoneMade) {
                    Isograms.load(getApplication<Application>())
                    SoloGame.new(difficulty, com.pippop.game.BigGenerator.generate(shape, difficulty, words = Isograms.words))
                } else SoloGame.new(difficulty, Generator.generate(difficulty.holes))
            }
            _state.update { it.copy(game = game, generating = false) }
            SoloRecordStore.current?.clearBroke()
            save(game)
            startTicker()
        }
    }

    /** Opens the saved or paused game again. */
    fun resume() {
        update { it.resume() }
        startTicker()
    }

    fun select(index: Int) = update { it.select(index) }
    fun toggleNotes() = update { it.toggleNotesMode() }
    fun enter(digit: Int) = update { it.enter(digit) }
    fun erase() = update { it.enter(0) }
    fun undo() = update { it.undo() }
    fun fillNotes(index: Int?) = update { it.fillNotes(index) }
    fun hint() = update { it.hint() }

    fun pause() = update { it.pause() }

    fun restart() {
        SoloRecordStore.current?.clearBroke()
        update { it.restart() }
        startTicker()
    }

    private fun update(change: (SoloGame) -> SoloGame) {
        val current = _state.value.game ?: return
        val next = change(current)
        if (next === current) return
        _state.update { it.copy(game = next) }
        // Best times are for Classic; every other layout is a different race.
        if (current.status == SoloStatus.PLAYING && next.status == SoloStatus.WON && !next.shape.phoneMade) {
            SoloRecordStore.current?.record(GameKind.SUDOKU, next.difficulty.key, SoloMetric.TIME, next.elapsedMs)
        }
        // Any other end (lost, or not Classic) sets no record: drop the last game's.
        else if (next.status == SoloStatus.LOST || next.status == SoloStatus.WON) SoloRecordStore.current?.clearBroke()
        save(next)
    }

    private fun save(game: SoloGame) = prefs.edit {
        if (game.isActive) putString(KEY_SAVE, SoloSave.encode(game)) else remove(KEY_SAVE)
    }

    private fun startTicker() {
        ticker?.cancel()
        ticker = viewModelScope.launch {
            var lastSaved = 0L
            while (isActive) {
                delay(TICK_MS)
                val game = _state.value.game ?: break
                if (!game.isActive) break
                if (game.status != SoloStatus.PLAYING) continue
                val next = game.tick(TICK_MS)
                _state.update { it.copy(game = next) }
                // Time is saved every few seconds; moves are saved as they happen.
                if (next.elapsedMs - lastSaved >= SAVE_EVERY_MS) {
                    lastSaved = next.elapsedMs
                    save(next)
                }
            }
        }
    }

    private companion object {
        const val KEY_SAVE = "game"
        const val TICK_MS = 1000L
        const val SAVE_EVERY_MS = 5000L
    }
}
