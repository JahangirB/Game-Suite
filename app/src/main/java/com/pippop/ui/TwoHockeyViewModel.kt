package com.pippop.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pippop.game.hockey.HockeyFrame
import com.pippop.game.hockey.Side
import com.pippop.game.hockey.TwoHockeyMatch
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.ceil

/** Two on this phone: [started] once a match was begun, [seconds] of "get ready" left (0 while playing). */
data class TwoHockeyUiState(
    val started: Boolean = false,
    val frame: HockeyFrame = HockeyFrame.start(),
    val seconds: Int = 0,
    val paused: Boolean = false,
    /** Who scored just now, while the goal message shows. */
    val goalBy: Side? = null,
    val winner: Side? = null,
)

/** Air Hockey for two people on one phone. A local game: no records, no scoreboard. */
class TwoHockeyViewModel : ViewModel() {
    private var match = TwoHockeyMatch()
    private var loop: Job? = null
    private val _state = MutableStateFlow(TwoHockeyUiState())
    val state: StateFlow<TwoHockeyUiState> = _state.asStateFlow()

    fun start() {
        loop?.cancel()
        match = TwoHockeyMatch()
        publish()
        loop = viewModelScope.launch {
            var last = System.nanoTime()
            while (true) {
                delay(16)
                val now = System.nanoTime()
                match.tick((now - last) / 1e9f)
                last = now
                publish()
                if (match.winner != null) break
            }
        }
    }

    fun move(side: Side, x: Float, y: Float) = match.move(side, x, y)

    /** Both players wait; [resume] carries on. */
    fun pause() { if (!_state.value.started) return; match.pause(); publish() }

    fun resume() { if (!_state.value.started) return; match.resume(); publish() }

    private fun publish() {
        val m = match
        _state.value = TwoHockeyUiState(
            started = true,
            frame = m.frame,
            seconds = ceil(m.countdown).toInt(),
            paused = m.paused,
            goalBy = if (m.goalLeft > 0f) m.lastScorer else null,
            winner = m.winner,
        )
    }
}
