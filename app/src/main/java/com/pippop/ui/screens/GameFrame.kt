package com.pippop.ui.screens

import com.pippop.game.SudokuShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import com.pippop.ui.theme.Mark
import com.pippop.ui.theme.readableOn
import com.pippop.ui.theme.seatMark
import com.pippop.ui.theme.Digits
import com.pippop.ui.theme.LineHeight
import com.pippop.ui.theme.TextSize
import com.pippop.ui.theme.Shapes
import com.pippop.ui.theme.Space
import com.pippop.ui.theme.Radius
import com.pippop.ui.theme.SeatColors
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pippop.data.Avatar
import com.pippop.data.GameKind
import com.pippop.data.PlayerInfo
import com.pippop.data.RoomState
import com.pippop.ui.BattleUiState
import com.pippop.ui.theme.OpponentColor
import com.pippop.ui.ShownReaction
import com.pippop.ui.art.ReactionImage
import com.pippop.ui.art.ShownReactionImage
import com.pippop.ui.art.GameIcon
import com.pippop.ui.art.color
import com.pippop.ui.art.rules
import com.pippop.ui.art.sudokuRules
import com.pippop.ui.theme.AppTheme
import com.pippop.ui.theme.DisplayFont

/** One button in the dock at the bottom of a game. */
/** A dock button; a [badge] above zero shows as a small count on it (new things to look at). */
class DockAction(val label: String, val icon: ImageVector, val enabled: Boolean = true, val badge: Int = 0, val onClick: () -> Unit)

/** A player in the chips at the top of a game. [active] gets a glow in the game's colour. */
class ChipPlayer(
    val name: String,
    val avatar: Avatar?,
    val color: Color,
    val detail: String? = null,
    val reaction: ShownReaction? = null,
    val active: Boolean = false,
    /** The seat's shape on the avatar (you ●, then ▲, ■, ◆). */
    val mark: Mark? = null,
    /** This is you: your own line is read as "You said" and is not announced. */
    val mine: Boolean = false,
    /** A count shown round the avatar's top corner (the words they found in Word Hunt); say it in [detail] too. */
    val badge: Int? = null,
    /** Makes the chip a button; [onClickLabel] says what it does ("Show Maya's words"). */
    val onClick: (() -> Unit)? = null,
    val onClickLabel: String? = null,
    /** What a screen reader says for the chip when it is a button (by default its name and detail). */
    val description: String? = null,
)

/**
 * The layout every game shares: a title, the two players as chips, the game itself, and a
 * dock of round buttons at the bottom, within reach of your thumb. [tray] shows just above
 * the dock while [trayVisible] (the reactions).
 *
 * The game fits the screen without scrolling: boards take the room left over through
 * [BoardArea]. Only [scrollable] screens (a choice of levels or modes before a game) scroll.
 * [popup] (the result at the end of a match) covers the game but not the dock, which keeps working;
 * with [resultUnder] it is a card under the game instead.
 */
@Composable
fun GameFrame(
    title: String,
    subtitle: String?,
    players: List<ChipPlayer>,
    /** The game's colour; it must be a GameKind colour for the backdrop to show. */
    glow: Color,
    dock: List<DockAction> = emptyList(),
    /**
     * The game's menu. With one, the dock is Menu, the game's own [tools] and React (when
     * [onReact] is given): the same all game, with [tools] that work only on your turn greyed
     * while it isn't ([myTurn]).
     */
    menu: GameMenu? = null,
    tools: List<DockTool> = emptyList(),
    myTurn: Boolean = true,
    onReact: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
    trayVisible: Boolean = false,
    tray: @Composable () -> Unit = {},
    scrollable: Boolean = false,
    popup: (@Composable BoxScope.() -> Unit)? = null,
    /**
     * Draws [popup] as a card under the game's content instead of a sheet over it: the screen
     * drops what only serves play once the game is over, the board moves up and takes what
     * room is left. Only for games whose board and card fit the screen together.
     */
    resultUnder: Boolean = false,
    /**
     * The players can fold into one bar to give the board more room: by a swipe up, the "Hide
     * players" button, or by itself when [focusWhen] turns true (your turn to fire). Tapping
     * the bar or swiping down brings them back.
     */
    swipeToFocus: Boolean = false,
    focusWhen: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val p = AppTheme.palette
    var menuOpen by remember { mutableStateOf(false) }
    if (menuOpen && menu != null) GameMenuSheet(menu) { menuOpen = false }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(focusWhen) { if (focusWhen && swipeToFocus) focused = true }
    val swipe = if (!swipeToFocus) Modifier else Modifier.pointerInput(Unit) {
        // A real swipe, well past the drift a tap on the board is allowed.
        val far = FOLD_SWIPE_DP.dp.toPx()
        var pulled = 0f
        detectVerticalDragGestures(
            onDragStart = { pulled = 0f },
            onDragEnd = { if (pulled < -far) focused = true else if (pulled > far) focused = false },
        ) { _, dy -> pulled += dy }
    }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth().gameBackdrop(glow)) {
            Column(
                Modifier.fillMaxSize().graphicsLayer().then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                    .then(swipe)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (swipeToFocus && focused) FoldedPlayers(players, glow) { focused = false }
                if (!(swipeToFocus && focused)) Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(title, color = p.text, fontSize = TextSize.DisplayM, fontFamily = DisplayFont, fontWeight = FontWeight.Bold, lineHeight = LineHeight.DisplayM)
                        if (subtitle != null) Text(subtitle, color = p.muted, fontSize = TextSize.Body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Box(Modifier.padding(start = 8.dp)) { trailing() }
                    LocalTonight.current?.let { Box(Modifier.padding(start = 8.dp)) { TonightPill(it) } }
                }
                if (players.isNotEmpty() && !(swipeToFocus && focused)) {
                    // Three or four players share the row as smaller chips.
                    val compact = players.size > 2
                    // While someone plays, everyone else's chip dims, so whose turn it is reads at a glance.
                    val someoneActive = players.any { it.active }
                    // A line someone just said is a bubble that hangs below their chip, over the board.
                    val saying = players.any { it.reaction?.line != null }
                    Row(horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp), modifier = Modifier.fillMaxWidth().zIndex(if (saying) 1f else 0f)) {
                        players.forEachIndexed { i, it ->
                            val side = if (i == 0) Alignment.Start else if (i == players.lastIndex) Alignment.End else Alignment.CenterHorizontally
                            PlayerChip(it, glow, Modifier.weight(1f), compact, side, dimmed = someoneActive && !it.active)
                        }
                    }
                    if (swipeToFocus) {
                        Text(
                            "⌃  Hide players", color = p.primaryText, fontSize = TextSize.Label, fontWeight = FontWeight.Bold, textAlign = TextAlign.End,
                            modifier = Modifier.fillMaxWidth().clickable { focused = true },
                        )
                    }
                }
                content()
                if (resultUnder && popup != null) {
                    Box(Modifier.fillMaxWidth()) { CompositionLocalProvider(LocalResultUnder provides true) { popup() } }
                }
            }
            if (!resultUnder) popup?.invoke(this)
        }
        if (trayVisible) {
            Surface(color = p.card, border = BorderStroke(2.dp, p.ink), shape = Shapes.Top) {
                Box(Modifier.fillMaxWidth().padding(12.dp)) { tray() }
            }
        }
        GameDock(if (menu != null) menuDock({ menuOpen = true }, tools, myTurn, onReact) else dock)
    }
}

/** How far a swipe must go to fold or unfold the players. */
private const val FOLD_SWIPE_DP = 48

/**
 * The room left in a game screen, for a board [aspect] wide per unit of height: the board
 * gets the largest size that fits, centred. [weight] shares the room when there are two boards.
 */
@Composable
fun ColumnScope.BoardArea(aspect: Float, weight: Float = 1f, content: @Composable (Modifier) -> Unit) {
    BoxWithConstraints(Modifier.weight(weight).fillMaxWidth().testTag("boardArea"), contentAlignment = Alignment.Center) {
        val width = if (maxHeight == Dp.Infinity) maxWidth else minOf(maxWidth, maxHeight * aspect)
        content(Modifier.width(width).height(width / aspect))
    }
}

/** The players folded into one bar: each with their score, and a way back to the full row. */
@Composable
private fun FoldedPlayers(players: List<ChipPlayer>, glow: Color, onOpen: () -> Unit) {
    val p = AppTheme.palette
    Surface(
        onClick = onOpen,
        color = p.card,
        shape = Shapes.Full,
        border = BorderStroke(2.dp, p.ink),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                players.joinToString("  ·  ") { listOfNotNull(it.name, it.detail).joinToString(" ") },
                style = Digits, color = p.text, fontSize = TextSize.Label, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            Text("Players ⌄", color = if (players.any { it.active }) glow else p.primaryText, fontSize = TextSize.Label, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PlayerChip(player: ChipPlayer, glow: Color, modifier: Modifier, compact: Boolean = false, bubbleSide: Alignment.Horizontal = Alignment.Start, dimmed: Boolean = false) {
    val p = AppTheme.palette
    val edge = if (player.active) glow else p.ink
    // Where the chip is on screen, so a wide bubble can be kept inside it.
    var left by remember { mutableFloatStateOf(0f) }
    val root = with(LocalDensity.current) { LocalConfiguration.current.screenWidthDp.dp.roundToPx() }
    Box(modifier.onGloballyPositioned { left = it.positionInRoot().x }) {
    PlayerChipCard(player, glow, edge, compact, Modifier.alpha(if (dimmed) 0.55f else 1f))
    // A line they said, by their chip: it hangs below the card and may be wider than it.
    player.reaction?.line?.let { line ->
        Bubble(
            line, player.name,
            // BottomStart is only its height: no height of its own, so it hangs from the chip's bottom edge.
            Modifier.align(Alignment.BottomStart).layout { m, c ->
                val margin = 14.dp.roundToPx()
                val limit = minOf(240.dp.roundToPx(), root - 2 * margin)
                val placeable = m.measure(androidx.compose.ui.unit.Constraints(maxWidth = limit))
                layout(c.maxWidth, 0) {
                    // Which side of the chip it lines up with, then kept inside the screen.
                    var x = when (bubbleSide) {
                        Alignment.End -> c.maxWidth - placeable.width
                        Alignment.CenterHorizontally -> (c.maxWidth - placeable.width) / 2
                        else -> 0
                    }
                    val lo = margin - left.toInt()
                    x = x.coerceIn(lo, (root - margin - placeable.width - left.toInt()).coerceAtLeast(lo))
                    placeable.place(x, 4.dp.roundToPx())
                }
            },
            mine = player.mine,
        )
    }
    }
}

/** A small round count on a chip's avatar. The number is also in the chip's text, so it is never the only way to know. */
@Composable
private fun CountBadge(count: Int, modifier: Modifier = Modifier) {
    val p = AppTheme.palette
    Box(
        modifier.defaultMinSize(minWidth = 18.dp, minHeight = 18.dp).clip(CircleShape).background(p.ink).border(1.5.dp, p.card, CircleShape).padding(horizontal = 3.dp)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) { Text(count.toString(), style = Digits, color = readableOn(p.ink), fontSize = TextSize.Micro, fontWeight = FontWeight.Black, maxLines = 1) }
}

@Composable
private fun PlayerChipCard(player: ChipPlayer, glow: Color, edge: Color, compact: Boolean, modifier: Modifier) {
    val p = AppTheme.palette
    val tap = player.onClick
    Surface(
        color = p.card,
        shape = Shapes.L,
        border = BorderStroke(if (player.active) 3.dp else 2.dp, edge),
        modifier = modifier.fillMaxWidth().pressedEdge(edge, Radius.L).then(
            if (tap == null) Modifier else Modifier.clip(Shapes.L).clickable(role = Role.Button, onClickLabel = player.onClickLabel, onClick = tap)
                .semantics(mergeDescendants = true) { contentDescription = player.description ?: listOfNotNull(player.name, player.detail?.replace('\n', ' ')).joinToString(", ") },
        ),
    ) {
        if (compact) {
            // Avatar over name and detail, so four fit across a phone.
            Column(Modifier.padding(horizontal = 6.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(contentAlignment = Alignment.TopEnd) {
                    PlayerAvatar(player.name, player.color, size = 30, avatar = player.avatar, mark = player.mark)
                    if (player.badge != null) CountBadge(player.badge, Modifier.align(Alignment.TopStart).offset(x = (-5).dp, y = (-4).dp))
                    if (player.reaction != null) ShownReactionImage(player.reaction, 20.dp)
                }
                Text(player.name, color = p.text, fontWeight = FontWeight.Bold, fontSize = TextSize.Label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (player.detail != null) {
                    // A detail with a line break (two short facts) takes two lines, so four chips still fit across.
                    Text(player.detail, style = Digits, color = if (player.active) glow else p.muted, fontWeight = FontWeight.SemiBold, fontSize = TextSize.Micro, maxLines = if ('\n' in player.detail) 2 else 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                }
            }
            return@Surface
        }
        Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box {
                PlayerAvatar(player.name, player.color, size = 34, avatar = player.avatar, mark = player.mark)
                if (player.badge != null) CountBadge(player.badge, Modifier.align(Alignment.TopStart).offset(x = (-5).dp, y = (-4).dp))
            }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(player.name, color = p.text, fontWeight = FontWeight.Bold, fontSize = TextSize.BodyL, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (player.detail != null) {
                    Text(player.detail, style = Digits, color = if (player.active) glow else p.muted, fontWeight = FontWeight.SemiBold, fontSize = TextSize.Label, maxLines = 1)
                }
            }
            if (player.reaction != null) ShownReactionImage(player.reaction, 28.dp)
        }
    }
}


/**
 * Chips for you and everyone else in a battle. [detail] gives the line under each name;
 * [active] marks whoever is playing now.
 */
fun battleChips(
    room: RoomState,
    state: BattleUiState,
    now: Long,
    myColor: Color,
    detail: (PlayerInfo, Boolean) -> String?,
    active: (PlayerInfo, Boolean) -> Boolean = { _, _ -> false },
    otherColor: (Int) -> Color = { SeatColors[it % SeatColors.size] },
    /** A count on each avatar, and what tapping the chip does: (label, what a screen reader says, action), or null for nothing. */
    badge: (PlayerInfo, Boolean) -> Int? = { _, _ -> null },
    onClick: (PlayerInfo, Boolean) -> Triple<String, String, () -> Unit>? = { _, _ -> null },
): List<ChipPlayer> = listOf(
    ChipPlayer(
        "You", room.me.avatar, myColor, detail(room.me, true), visibleReaction(state.myReaction, now), active(room.me, true), seatMark(0), mine = true,
        badge = badge(room.me, true), onClick = onClick(room.me, true)?.third, onClickLabel = onClick(room.me, true)?.first, description = onClick(room.me, true)?.second,
    ),
) + room.others.mapIndexed { i, other ->
    // Presence shows in the chip's detail line, not glued onto the name where it truncates.
    val presence = when {
        other.left -> "Left"
        other.pausedMs != null -> "Paused"
        other.online == false -> "Away"
        else -> null
    }
    ChipPlayer(
        other.name, other.avatar, otherColor(i), presence ?: detail(other, false),
        visibleReaction(state.otherReactions[other.name] ?: state.opponentReaction.takeIf { room.others.size == 1 }, now),
        active(other, false),
        seatMark(i + 1),
        badge = badge(other, false), onClick = onClick(other, false)?.third, onClickLabel = onClick(other, false)?.first,
        // A chip that says "Left", "Paused" or "Away" in its detail says it to a screen reader too.
        description = onClick(other, false)?.second?.let { said -> if (presence != null) "$said, ${presence.lowercase()}" else said },
    )
}

@Composable
private fun GameDock(actions: List<DockAction>) {
    val p = AppTheme.palette
    Column(Modifier.testTag("dock")) {
        Box(Modifier.fillMaxWidth().height(2.dp).background(p.ink))
        Row(
            Modifier.fillMaxWidth().background(p.card).padding(top = 8.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            actions.forEach { action ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .clip(Shapes.M)
                        .clickable(enabled = action.enabled, onClick = action.onClick)
                        .alpha(if (action.enabled) 1f else 0.4f)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    // The button, and a count of new things on its corner (outside the round clip).
                    Box {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(46.dp).pressedEdge(p.ink, 23.dp, 2.dp).clip(CircleShape).background(p.accent).border(2.dp, p.ink, CircleShape),
                        ) { Icon(action.icon, contentDescription = null, tint = p.text, modifier = Modifier.size(22.dp)) }
                        if (action.badge > 0) {
                            Text(
                                "${action.badge}", color = p.onPrimary, fontSize = TextSize.Micro, fontWeight = FontWeight.Bold,
                                modifier = Modifier.align(Alignment.TopEnd).clip(CircleShape).background(p.primary).padding(horizontal = 5.dp),
                            )
                        }
                    }
                    Text(action.label, color = p.text, fontSize = TextSize.Label, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * How to play [kind]: a handful of short points, each with a title to find your place by, from the dock's
 * Rules button and the game's sheet. "Show me how" plays the game's walk-through (where it has one).
 */
@Composable
fun RulesSheet(
    kind: GameKind,
    extra: (@Composable () -> Unit)? = null,
    /** Sudoku, inside a game: the board it is on, said first. */
    layout: SudokuShape? = null,
    onDismiss: () -> Unit,
) {
    val p = AppTheme.palette
    // "Show me how" plays the game's tutorial again, then comes back to the rules.
    var showing by remember { mutableStateOf(false) }
    if (showing) return TutorialDialog(kind) { showing = false }
    ToySheet(onDismiss = onDismiss, skipPartiallyExpanded = true) {
        RulesSheetBody(kind, extra, onShowHow = { showing = true }, onDismiss = onDismiss, layout = layout)
    }
}

/** What the rules sheet holds (also drawn by screenshots, where the sheet's own window is not in the root). */
@Composable
internal fun RulesSheetBody(kind: GameKind, extra: (@Composable () -> Unit)?, onShowHow: () -> Unit, onDismiss: () -> Unit, layout: SudokuShape? = null) {
    val p = AppTheme.palette
    run {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = Space.XL).padding(bottom = Space.L),
            verticalArrangement = Arrangement.spacedBy(Space.M),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.M)) {
                Box(
                    Modifier.size(36.dp).clip(Shapes.S).background(kind.color).border(2.dp, p.ink, Shapes.S),
                    contentAlignment = Alignment.Center,
                ) { GameIcon(kind, Modifier.size(22.dp)) }
                Text(
                    "How to play ${kind.label}", color = p.text, fontSize = TextSize.DisplayM, fontFamily = DisplayFont,
                    fontWeight = FontWeight.Bold, lineHeight = LineHeight.DisplayM, modifier = Modifier.weight(1f),
                )
            }
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Space.S)) {
                layout?.let { LayoutRule(it) }
                val points = layout?.let(::sudokuRules) ?: kind.rules
                points.forEachIndexed { i, point ->
                    Row {
                        Text(point.title, color = p.primaryText, fontSize = TextSize.Body, fontWeight = FontWeight.Bold, modifier = Modifier.width(108.dp))
                        Text(point.body, color = p.text, fontSize = TextSize.Body, modifier = Modifier.weight(1f))
                    }
                    if (i < points.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(p.hairline))
                }
                extra?.invoke()
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Space.M)) {
                if (hasTutorial(kind)) SecondaryButton("Show me how", onShowHow, Modifier.weight(1f))
                PrimaryButton("Got it", onDismiss, Modifier.weight(1f))
            }
        }
    }
}

/** The board this game is on, above the usual points: its picture, name and rule. */
@Composable
private fun LayoutRule(shape: SudokuShape) {
    val p = AppTheme.palette
    val more = when {
        shape == SudokuShape.SUMS -> "The total is the small number in the corner."
        shape == SudokuShape.WORD -> "It's an everyday word. You see it when you finish."
        else -> null
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Space.M)) {
        ShapePreview(shape, Modifier.size(72.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
            Text(shape.label, color = p.primaryText, fontSize = TextSize.Body, fontWeight = FontWeight.Bold)
            Text(shape.rule, color = p.text, fontSize = TextSize.Body)
            more?.let { Text(it, color = p.text, fontSize = TextSize.Body) }
        }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(p.hairline))
}
