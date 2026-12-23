package com.pippop.ui

import androidx.compose.runtime.Composable
import com.pippop.game.hockey.Body
import com.pippop.game.hockey.Hockey
import com.pippop.game.hockey.HockeyFrame
import com.pippop.game.hockey.Side
import com.pippop.ui.screens.TwoHockeyContent
import org.junit.Test

/** Two on one phone: mid-game at 4 – 2 (the far side's score turned), the pause, and the result. */
class ScreenshotTwoHockeyTest : ScreenshotBase() {
    private val noop: (Side, Float, Float) -> Unit = { _, _, _ -> }

    @Composable
    private fun screen(state: TwoHockeyUiState) = TwoHockeyContent(state, noop, {}, {}, {}, {})

    private val playing = TwoHockeyUiState(
        started = true,
        frame = HockeyFrame(Body(0.62f, 0.95f, -0.3f, -0.9f), Body(0.4f, 1.3f), Body(0.55f, 0.32f), 4, 2),
    )
    private val over = playing.copy(frame = playing.frame.copy(bottomScore = Hockey.GOALS, topScore = 5), winner = Side.BOTTOM)

    @Test fun twoHockeyPlayingLight() = shot("two-hockey", dark = false) { screen(playing) }

    @Test fun twoHockeyPlayingDark() = shot("two-hockey", dark = true) { screen(playing) }

    @Test fun twoHockeyCountdownLight() = shot("two-hockey-countdown", dark = false) { screen(playing.copy(seconds = 3, frame = HockeyFrame(Body(0.5f, 0.8f), Body(0.5f, 1.36f), Body(0.5f, 0.24f)))) }

    @Test fun twoHockeyPausedLight() = shot("two-hockey-paused", dark = false) { screen(playing.copy(paused = true)) }

    @Test fun twoHockeyPausedDark() = shot("two-hockey-paused", dark = true) { screen(playing.copy(paused = true)) }

    @Test fun twoHockeyResultLight() = shot("two-hockey-result", dark = false) { screen(over) }

    @Test fun twoHockeyResultDark() = shot("two-hockey-result", dark = true) { screen(over) }
}
