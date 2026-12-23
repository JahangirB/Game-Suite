package com.pippop.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import com.pippop.ui.theme.Digits
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pippop.data.GameKind
import com.pippop.game.hockey.Hockey
import com.pippop.game.hockey.Side
import com.pippop.ui.TwoHockeyUiState
import com.pippop.ui.TwoHockeyViewModel
import com.pippop.ui.art.Outcome
import com.pippop.ui.art.ResultAnimation
import com.pippop.ui.theme.AppTheme
import com.pippop.ui.theme.DisplayFont
import com.pippop.ui.theme.LineHeight
import com.pippop.ui.theme.Shapes
import com.pippop.ui.theme.Space
import com.pippop.ui.theme.TextSize

/** The two players' names: the near one (bottom) and the far one (top). */
internal const val NEAR_PLAYER = "Player 1"
internal const val FAR_PLAYER = "Player 2"

/**
 * Air Hockey for two people with one phone laid flat between them. The table fills the screen,
 * each player has the mallet in their half, and everything the far player reads is turned 180°.
 */
@Composable
fun TwoHockeyScreen(state: TwoHockeyUiState, vm: TwoHockeyViewModel, onHome: () -> Unit) {
    // Started from the game's sheet; with nothing under way (the app was restored here) there is nothing to show.
    if (!state.started) { BackToHome(onHome); return }
    // Back pauses; from the pause it resumes. (The app going to the background pauses too, in PipPopApp.)
    BackHandler(enabled = state.winner == null && !state.paused) { vm.pause() }
    BackHandler(enabled = state.paused) { vm.resume() }
    TwoHockeyContent(state, onTouch = vm::move, onPause = vm::pause, onResume = vm::resume, onRematch = vm::start, onLeave = onHome)
}

/** What [TwoHockeyScreen] draws, apart from its view model (so screenshots and tests can drive it). */
@Composable
fun TwoHockeyContent(
    state: TwoHockeyUiState,
    onTouch: (Side, Float, Float) -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRematch: () -> Unit,
    onLeave: () -> Unit,
) {
    val p = AppTheme.palette
    val over = state.winner != null
    BoxWithConstraints(Modifier.fillMaxSize().background(p.background), contentAlignment = Alignment.Center) {
        // The table as big as the screen allows, with its own proportions.
        val ratio = Hockey.W / Hockey.H
        val width = if (maxWidth / maxHeight < ratio) maxWidth else maxHeight * ratio
        Box(Modifier.size(width, width / ratio)) {
            HockeyRink(
                state.frame, MyDisc, TheirDisc, onMove = null, modifier = Modifier.fillMaxSize(),
                onTouch = if (state.paused || over || state.seconds > 0) null else onTouch,
                turnFarSide = true,
            )
            if (state.seconds > 0) {
                // Near the centre line, clear of the mallets (which start well back in each half).
                Half(far = false) { CountdownText(state.seconds, p.primaryText) }
                Half(far = true) {
                    Text(style = Digits, text = "${state.seconds}", color = p.primaryText, fontSize = TextSize.Countdown, fontWeight = FontWeight.Bold)
                }
            }
            state.goalBy?.let { Half(far = it == Side.TOP) { Text("Goal!", color = p.primaryText, fontSize = TextSize.DisplayL, fontFamily = DisplayFont, fontWeight = FontWeight.Bold) } }
            if (!over && !state.paused) PauseButton(onPause, Modifier.align(Alignment.Center))
        }
        if (state.paused) PauseCard(onResume, onLeave)
        state.winner?.let { ResultHalves(it, state, onRematch, onLeave) }
    }
}

/** One player's half of the table, its content centred; the far half is turned for the person on that side. */
@Composable
private fun BoxScope.Half(far: Boolean, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().fillMaxHeight(0.5f).align(if (far) Alignment.TopCenter else Alignment.BottomCenter).let { if (far) it.rotate(180f) else it },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Top,
    ) { Spacer(Modifier.height(40.dp)); content() }
}

/** The button on the centre line: it pauses both players. */
@Composable
private fun PauseButton(onClick: () -> Unit, modifier: Modifier) {
    val p = AppTheme.palette
    Box(
        modifier.size(48.dp).clip(CircleShape).background(p.card, CircleShape).border(2.dp, p.ink, CircleShape)
            .clickable(role = Role.Button, onClickLabel = "Pause", onClick = onClick)
            .semantics { contentDescription = "Pause" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(18.dp)) {
            val bar = size.width * 0.28f
            drawRoundRect(p.ink, Offset(size.width * 0.12f, 0f), Size(bar, size.height), CornerRadius(bar / 3))
            drawRoundRect(p.ink, Offset(size.width * 0.6f, 0f), Size(bar, size.height), CornerRadius(bar / 3))
        }
    }
}

/** "Paused" with Resume and Leave for each player: the far set faces the far player. Either one acts for both. */
@Composable
private fun PauseCard(onResume: () -> Unit, onLeave: () -> Unit) {
    val p = AppTheme.palette
    Box(Modifier.fillMaxSize().background(p.scrim.copy(alpha = 0.5f)).clickable(enabled = false) {}, contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(Space.XL).width(260.dp).clip(Shapes.L).background(p.card, Shapes.L).border(3.dp, p.ink, Shapes.L).padding(Space.L),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.M),
        ) {
            PausePlayer(onResume, onLeave, Modifier.rotate(180f))
            Box(Modifier.fillMaxWidth().height(1.dp).background(p.hairline))
            PausePlayer(onResume, onLeave, Modifier)
        }
    }
}

@Composable
private fun PausePlayer(onResume: () -> Unit, onLeave: () -> Unit, modifier: Modifier) {
    val p = AppTheme.palette
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.S)) {
        Text("Paused", color = p.text, fontSize = TextSize.DisplayM, fontFamily = DisplayFont, fontWeight = FontWeight.Bold, lineHeight = LineHeight.DisplayM)
        PrimaryButton("Resume", onResume, Modifier.fillMaxWidth())
        SecondaryButton("Leave", onLeave, Modifier.fillMaxWidth())
    }
}

/** The result: two halves, one per player, each the right way up for them, and Rematch and Back to games between. */
@Composable
private fun ResultHalves(winner: Side, state: TwoHockeyUiState, onRematch: () -> Unit, onLeave: () -> Unit) {
    val p = AppTheme.palette
    Column(Modifier.fillMaxSize().background(p.card)) {
        ResultHalf(Side.TOP, winner, state, onRematch, onLeave, Modifier.weight(1f).rotate(180f))
        Box(Modifier.fillMaxWidth().height(2.dp).background(p.ink))
        ResultHalf(Side.BOTTOM, winner, state, onRematch, onLeave, Modifier.weight(1f))
    }
}

@Composable
private fun ResultHalf(side: Side, winner: Side, state: TwoHockeyUiState, onRematch: () -> Unit, onLeave: () -> Unit, modifier: Modifier) {
    val p = AppTheme.palette
    val won = side == winner
    val mine = if (side == Side.BOTTOM) state.frame.bottomScore else state.frame.topScore
    val theirs = if (side == Side.BOTTOM) state.frame.topScore else state.frame.bottomScore
    val name = if (side == Side.BOTTOM) NEAR_PLAYER else FAR_PLAYER
    Column(modifier.fillMaxWidth().padding(horizontal = Space.L), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        ResultAnimation(GameKind.HOCKEY, if (won) Outcome.WIN else Outcome.LOSE, Modifier.width(120.dp))
        Text(
            if (won) "You win!" else "You lose", color = p.primaryText, fontSize = TextSize.DisplayL, fontFamily = DisplayFont, fontWeight = FontWeight.Bold,
            lineHeight = LineHeight.DisplayM, textAlign = TextAlign.Center, modifier = Modifier.padding(top = Space.S),
        )
        Text("$name · $mine – $theirs", color = p.primaryText, fontSize = TextSize.Body, fontWeight = FontWeight.SemiBold)
        Row(Modifier.padding(top = Space.M), horizontalArrangement = Arrangement.spacedBy(Space.M)) {
            PrimaryButton("Rematch", onRematch, Modifier.weight(1f))
            SecondaryButton("Back to games", onLeave, Modifier.weight(1f))
        }
    }
}
