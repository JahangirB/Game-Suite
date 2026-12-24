package com.pippop.ui

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.pippop.data.GameKind
import com.pippop.data.RoomState
import com.pippop.data.nearby.LocalRoom
import com.pippop.data.parseRoom
import com.pippop.game.BoardState
import com.pippop.game.SoloStatus
import com.pippop.game.SudokuShape
import com.pippop.game.soloGame
import com.pippop.ui.screens.GameScreen
import com.pippop.ui.screens.RulesSheetBody
import com.pippop.ui.screens.SoloScreen
import com.pippop.ui.screens.ToySheetCard
import com.pippop.ui.theme.AppTheme
import org.junit.Test

/** The layouts in play: results, countdowns, the rules inside a game and the solution shown at the end. */
class ScreenshotSudokuLayoutsPlayTest : ScreenshotBase() {
    private val app get() = ApplicationProvider.getApplicationContext<Application>()

    @Composable
    private fun soloWon() {
        val start = soloGame(SudokuShape.WORD)
        val gaps = start.board.cells.indices.filter { !start.board.givens[it] }
        val game = start.copy(
            board = gaps.fold(start.board) { b, i -> b.place(i, start.solution[i]) },
            status = SoloStatus.WON, elapsedMs = 312_000, mistakes = 1,
        )
        SoloScreen(SoloUiState(game), SoloViewModel(app), onHome = {})
    }

    /** The guest's phone in [room] at [now], some way through the puzzle. */
    @Composable
    private fun play(room: RoomState, now: Long) {
        var board = BoardState.fromPuzzle(room.puzzle!!, room.shape, room.marks)
        val solution = room.shape.parse(SudokuRooms.sent(room.shape).solution)
        for (i in board.cells.indices.filter { !board.givens[it] }.filterIndexed { k, _ -> k % 3 == 0 }) board = board.place(i, solution[i])
        val state = BattleUiState(room = room, board = board, clockOffsetMs = now - System.currentTimeMillis())
        GameScreen(state, BattleViewModel(app), onLeave = {})
    }

    private fun countdown(shape: SudokuShape, dark: Boolean) = shot("countdown-${shape.key}", dark) {
        val room = SudokuRooms.started(shape, "together")
        val now = room.startAt!! - 2500
        play(parseRoom(room.view(LocalRoom.GUEST, now)), now)
    }

    /** A race Maya (the guest) has lost: Sam solved it. */
    private fun lost(shape: SudokuShape): Pair<RoomState, Long> {
        val room = SudokuRooms.started(shape)
        val now = room.startAt!! + 200_000
        room.submitBoard(LocalRoom.HOST, SudokuRooms.sent(shape).solution, now)
        return parseRoom(room.view(LocalRoom.GUEST, now)) to now
    }

    private fun rules(shape: SudokuShape, dark: Boolean) = shot("rules-${shape.key}", dark) {
        Box(Modifier.fillMaxSize().background(AppTheme.palette.scrim.copy(alpha = 0.35f)), contentAlignment = Alignment.BottomCenter) {
            ToySheetCard { RulesSheetBody(GameKind.SUDOKU, null, onShowHow = {}, onDismiss = {}, layout = shape) }
        }
    }

    private fun jigsawSolution(dark: Boolean) {
        val (room, now) = lost(SudokuShape.JIGSAW)
        shot("jigsaw-result", dark) { play(room, now) }
        compose.onNodeWithText("Show solution on the board").performClick()
        compose.mainClock.advanceTimeBy(1500)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/jigsaw-solution-${if (dark) "dark" else "light"}.png")
    }

    private fun raceEnd(dark: Boolean) {
        val (room, now) = lost(SudokuShape.WORD)
        shot("word-race", dark) { play(room, now) }
    }

    /** A joined board in a solo game, a third filled in and a square chosen in a gold box. */
    private fun joined(shape: SudokuShape, dark: Boolean) = shot("solo-${shape.key}", dark) {
        val start = soloGame(shape)
        val gaps = start.board.cells.indices.filter { shape.onBoard(it) && !start.board.givens[it] }
        val board = gaps.filterIndexed { k, _ -> k % 3 == 0 }.fold(start.board) { b, i -> b.place(i, start.solution[i]) }
        SoloScreen(SoloUiState(start.copy(board = board, selected = gaps.first(shape::shared))), SoloViewModel(app), onHome = {})
    }

    @Test fun butterflyLight() = joined(SudokuShape.BUTTERFLY, false)
    @Test fun butterflyDark() = joined(SudokuShape.BUTTERFLY, true)
    @Test fun fanLight() = joined(SudokuShape.FAN, false)
    @Test fun fanDark() = joined(SudokuShape.FAN, true)
    @Test fun heartLight() = joined(SudokuShape.HEART, false)
    @Test fun heartDark() = joined(SudokuShape.HEART, true)
    @Test fun smileLight() = joined(SudokuShape.SMILE, false)
    @Test fun smileDark() = joined(SudokuShape.SMILE, true)
    @Test fun ringLight() = joined(SudokuShape.RING, false)
    @Test fun ringDark() = joined(SudokuShape.RING, true)
    @Test fun soloWonLight() = shot("word-solo", false) { soloWon() }
    @Test fun soloWonDark() = shot("word-solo", true) { soloWon() }
    @Test fun raceEndLight() = raceEnd(false)
    @Test fun raceEndDark() = raceEnd(true)
    @Test fun countdownTwistLight() = countdown(SudokuShape.DIAGONAL, false)
    @Test fun countdownTwistDark() = countdown(SudokuShape.DIAGONAL, true)
    @Test fun countdownJoinedLight() = countdown(SudokuShape.BUTTERFLY, false)
    @Test fun countdownJoinedDark() = countdown(SudokuShape.BUTTERFLY, true)
    @Test fun rulesSumsLight() = rules(SudokuShape.SUMS, false)
    @Test fun rulesSumsDark() = rules(SudokuShape.SUMS, true)
    @Test fun rulesWordLight() = rules(SudokuShape.WORD, false)
    @Test fun rulesWordDark() = rules(SudokuShape.WORD, true)
    @Test fun rulesHeartLight() = rules(SudokuShape.HEART, false)
    @Test fun rulesHeartDark() = rules(SudokuShape.HEART, true)
    @Test fun jigsawLight() = jigsawSolution(false)
    @Test fun jigsawDark() = jigsawSolution(true)
}
