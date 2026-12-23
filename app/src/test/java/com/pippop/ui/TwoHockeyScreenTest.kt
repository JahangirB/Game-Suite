package com.pippop.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.down
import androidx.compose.ui.test.moveTo
import androidx.compose.ui.test.up
import androidx.compose.ui.test.cancel
import com.pippop.game.hockey.Body
import com.pippop.game.hockey.Hockey
import com.pippop.game.hockey.HockeyFrame
import com.pippop.game.hockey.Side
import com.pippop.ui.screens.HockeyRink
import com.pippop.ui.screens.MyDisc
import com.pippop.ui.screens.TheirDisc
import com.pippop.ui.screens.TwoHockeyContent
import com.pippop.ui.theme.PipPopTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Two people on one phone: the touches, the pause and the two halves of the result. */
class TwoHockeyScreenTest : ScreenshotBase() {
    private fun show(content: @Composable () -> Unit) = compose.setContent { PipPopTheme(darkTheme = false) { content() } }

    private val noop: (Side, Float, Float) -> Unit = { _, _, _ -> }

    @Test fun twoFingersMoveTwoMalletsAndEachKeepsItsOwn() {
        val seen = mutableListOf<Triple<Side, Float, Float>>()
        show {
            Box(Modifier.fillMaxSize()) {
                HockeyRink(HockeyFrame.start(), MyDisc, TheirDisc, null, Modifier.testTag("rink").fillMaxSize(), onTouch = { s, x, y -> seen += Triple(s, x, y) })
            }
        }
        val node = compose.onNodeWithTag("rink")
        node.performTouchInput {
            val near = Offset(width * 0.3f, height * 0.8f)
            val far = Offset(width * 0.7f, height * 0.2f)
            down(0, near)
            down(1, far)
            moveTo(0, Offset(width * 0.4f, height * 0.85f))
            moveTo(1, Offset(width * 0.6f, height * 0.15f))
            // The near finger slides past the centre line, deep into the far half.
            moveTo(0, Offset(width * 0.5f, height * 0.1f))
            moveTo(1, Offset(width * 0.55f, height * 0.12f))
            up(0)
            up(1)
        }
        compose.waitForIdle()
        val bottom = seen.filter { it.first == Side.BOTTOM }
        val top = seen.filter { it.first == Side.TOP }
        assertEquals("both fingers were heard", seen.size, bottom.size + top.size)
        assertTrue("bottom got its down and 2 moves (${bottom.size})", bottom.size >= 3)
        assertTrue("top got its down and 2 moves (${top.size})", top.size >= 3)
        // The slid finger's last position is in the far half of the table, yet it still drove the bottom mallet.
        assertTrue(bottom.last().third < Hockey.H / 2)
        // And the far finger never moved the bottom mallet: its x track is its own.
        assertTrue(top.all { it.second > 0.5f })
        assertTrue(bottom.all { it.second < 0.55f })
    }

    @Test fun aCancelledFingerFreesItsHalf() {
        val seen = mutableListOf<Side>()
        show {
            Box(Modifier.fillMaxSize()) {
                HockeyRink(HockeyFrame.start(), MyDisc, TheirDisc, null, Modifier.testTag("rink").fillMaxSize(), onTouch = { s, _, _ -> seen += s })
            }
        }
        val node = compose.onNodeWithTag("rink")
        node.performTouchInput { down(0, Offset(width * 0.3f, height * 0.8f)); cancel() }
        compose.waitForIdle()
        seen.clear()
        // A new finger in the same half is followed again.
        node.performTouchInput { down(1, Offset(width * 0.6f, height * 0.9f)); moveTo(1, Offset(width * 0.5f, height * 0.85f)); up(1) }
        compose.waitForIdle()
        assertTrue(seen.isNotEmpty() && seen.all { it == Side.BOTTOM })
    }

    @Test fun pausingBeforeAMatchStartsDoesNothing() {
        val vm = TwoHockeyViewModel()
        vm.pause()
        vm.resume()
        assertEquals(false, vm.state.value.started)
    }

    private fun midGame(paused: Boolean = false) = TwoHockeyUiState(
        started = true,
        frame = HockeyFrame(Body(0.6f, 0.9f), Body(0.4f, 1.3f), Body(0.55f, 0.3f), 4, 2),
        paused = paused,
    )

    @Test fun pauseButtonPausesAndResumeAndLeaveAreOffered() {
        var paused = 0
        var resumed = 0
        var left = 0
        var state by androidx.compose.runtime.mutableStateOf(midGame())
        show { TwoHockeyContent(state, noop, { paused++; state = midGame(true) }, { resumed++; state = midGame() }, {}, { left++ }) }
        compose.onNodeWithContentDescription("Pause").assertIsDisplayed().performClick()
        assertEquals(1, paused)
        compose.onAllNodesWithText("Resume").assertCountEquals(2)
        compose.onAllNodesWithText("Leave").assertCountEquals(2)
        // The far player's Resume (the upper one) resumes for both.
        compose.onAllNodesWithText("Resume")[0].performClick()
        assertEquals(1, resumed)
        compose.onNodeWithContentDescription("Pause").assertIsDisplayed()
        assertEquals(0, left)
    }

    @Test fun theResultShowsEachSideItsOwnWords() {
        val state = midGame().copy(frame = HockeyFrame(Body(0.5f, 0.8f), Body(0.4f, 1.3f), Body(0.55f, 0.3f), Hockey.GOALS, 3), winner = Side.BOTTOM)
        var rematch = 0
        var left = 0
        show { TwoHockeyContent(state, noop, {}, {}, { rematch++ }, { left++ }) }
        compose.onAllNodesWithText("You win!").assertCountEquals(1)
        compose.onAllNodesWithText("You lose").assertCountEquals(1)
        val win = compose.onNodeWithText("You win!").getUnclippedBoundsInRoot()
        val lose = compose.onNodeWithText("You lose").getUnclippedBoundsInRoot()
        // The winner is the near player: the win is in the bottom half, the loss in the top.
        assertTrue(win.top > lose.top)
        compose.onNodeWithText("Player 1 · 7 – 3").assertIsDisplayed()
        compose.onNodeWithText("Player 2 · 3 – 7").assertIsDisplayed()
        // Each half has its own buttons; the far half's sit in the top half of the screen.
        compose.onAllNodesWithText("Rematch").assertCountEquals(2)
        val far = compose.onAllNodesWithText("Rematch")[0]
        val near = compose.onAllNodesWithText("Rematch")[1]
        assertTrue(far.getUnclippedBoundsInRoot().top < near.getUnclippedBoundsInRoot().top)
        assertTrue(far.getUnclippedBoundsInRoot().let { it.bottom.value - it.top.value } >= 40f)
        far.performClick()
        assertEquals("the far player's Rematch restarts the match", 1, rematch)
        near.performClick()
        assertEquals(2, rematch)
        compose.onAllNodesWithText("Back to games")[0].performClick()
        assertEquals(1, left)
    }
}
