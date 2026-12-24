package com.pippop.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.pippop.game.SudokuShape
import com.pippop.ui.theme.AppTheme
import com.pippop.ui.theme.BodyFont
import com.pippop.ui.theme.DisplayFont
import com.pippop.ui.theme.LineHeight
import com.pippop.ui.theme.Radius
import com.pippop.ui.theme.Shapes
import com.pippop.ui.theme.Space
import com.pippop.ui.theme.TextSize

// Picking a Sudoku layout: one button showing the layout, and the full screen it opens.

/** "One grid", or how many grids are joined. */
internal val SudokuShape.kindLine get() = if (joined) "${grids.size} joined grids" else "One grid"

/** The kind with the number of squares, for the chooser's panel. */
internal val SudokuShape.sizeLine get() = "$kindLine, $playable squares"

/**
 * The layout being played, as one button that opens "Choose a layout" over [choices]; [onPick]
 * hears the layout used. Without [canPick] it only shows the layout, greyed, for those who don't
 * set the game up. Without [enabled] (something is being sent) it waits, greyed. [note] adds what
 * else the player should know about a layout where it is chosen.
 */
@Composable
fun LayoutButton(
    shape: SudokuShape,
    choices: List<SudokuShape>,
    onPick: (SudokuShape) -> Unit,
    canPick: Boolean = true,
    enabled: Boolean = true,
    note: (SudokuShape) -> String? = ::joinedNote,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    LayoutCard(shape, canPick, enabled) { open = true }
    if (open && canPick) {
        LayoutDialog(shape, choices, note, onUse = {
            open = false
            onPick(it)
        }, onBack = { open = false })
    }
}

/** What joined grids do differently, which one grid doesn't need told. */
internal fun joinedNote(shape: SudokuShape): String? =
    if (shape.joined) "A digit in a gold box counts in each grid. Pinch or double-tap to zoom." else null

/** The button of [LayoutButton], one thing to a screen reader. */
@Composable
internal fun LayoutCard(shape: SudokuShape, canPick: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val p = AppTheme.palette
    val live = canPick && enabled
    val spoken = "Layout: ${shape.label}, ${shape.kindLine}." + if (canPick) " Change." else ""
    Row(
        Modifier.fillMaxWidth()
            .then(if (live) Modifier.pressedEdge(p.ink, Radius.M) else Modifier)
            .clip(Shapes.M)
            .background(p.card)
            .border(if (live) 2.dp else 1.dp, if (live) p.ink else p.hairline, Shapes.M)
            .then(if (canPick) Modifier.clickable(enabled = enabled, onClick = onClick) else Modifier)
            .clearAndSetSemantics {
                contentDescription = spoken
                if (canPick) role = Role.Button
                if (!live) disabled()
                if (live) onClick {
                    onClick()
                    true
                }
            }
            .heightIn(min = 64.dp)
            .padding(horizontal = Space.M, vertical = Space.S),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.M),
    ) {
        ShapePreview(shape, Modifier.size(48.dp).alpha(if (live) 1f else 0.5f))
        Column(Modifier.weight(1f)) {
            Text(shape.label, color = if (live) p.text else p.muted, fontSize = TextSize.BodyL, fontWeight = FontWeight.Bold, lineHeight = LineHeight.BodyL)
            Text(shape.kindLine, color = p.muted, fontSize = TextSize.Label, lineHeight = LineHeight.Label)
        }
        if (canPick) Text("Change", color = if (live) p.primaryText else p.muted, fontSize = TextSize.Body, fontWeight = FontWeight.Bold)
    }
}

/** The chooser in its own window, so it covers the sheet it was opened from. Back closes it. */
@Composable
private fun LayoutDialog(current: SudokuShape, choices: List<SudokuShape>, note: (SudokuShape) -> String?, onUse: (SudokuShape) -> Unit, onBack: () -> Unit) {
    Dialog(onDismissRequest = onBack, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val p = AppTheme.palette
        val view = LocalView.current
        // The window starts with its own bar icons and size: match the app's.
        SideEffect {
            val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
            window.setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT)
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !p.dark
                isAppearanceLightNavigationBars = !p.dark
            }
        }
        Surface(color = p.background, modifier = Modifier.fillMaxSize()) {
            LayoutChooser(current, choices, note, onUse, onBack, Modifier.windowInsetsPadding(WindowInsets.safeDrawing))
        }
    }
}

/**
 * "Choose a layout": [choices] in two groups, and a panel about the one marked, which starts as
 * [current]. A tap only marks; the panel's button uses it.
 */
@Composable
internal fun LayoutChooser(
    current: SudokuShape,
    choices: List<SudokuShape>,
    note: (SudokuShape) -> String?,
    onUse: (SudokuShape) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var key by rememberSaveable { mutableStateOf(current.key) }
    val marked = choices.firstOrNull { it.key == key } ?: choices.first()
    BoxWithConstraints(modifier.fillMaxSize().semantics { paneTitle = "Choose a layout" }) {
        val list: @Composable (Modifier) -> Unit = { m -> Column(m) {
            ScreenTopBar("Choose a layout", onBack)
            LayoutList(marked, choices, { key = it.key }, Modifier.weight(1f))
        } }
        // On its side the screen is too low for a panel under the list, so it goes beside it.
        val across = maxWidth
        if (across > maxHeight) {
            Row {
                list(Modifier.weight(1f))
                LayoutPanel(marked, note, onUse, Modifier.width(across * 0.42f).fillMaxHeight(), picture = 96)
            }
        } else {
            // A small or large-lettered screen gets a smaller picture, and the panel never takes
            // more than half: its words scroll, its button stays.
            val letters = LocalDensity.current.fontScale
            val picture = if (letters > 1.5f) 48 else if (maxHeight < 700.dp || letters > 1.15f) 72 else 96
            val cap = maxHeight * 0.5f
            Column {
                list(Modifier.weight(1f))
                LayoutPanel(marked, note, onUse, Modifier.fillMaxWidth().heightIn(max = cap), picture = picture)
            }
        }
    }
}

/** The pictures: four to a row, fewer when a name would not fit, the marked one scrolled into view. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LayoutList(marked: SudokuShape, choices: List<SudokuShape>, onMark: (SudokuShape) -> Unit, modifier: Modifier) {
    val p = AppTheme.palette
    val scroll = rememberScrollState()
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    // Where each layout's row ends. The list opens with the marked one in view, and keeps it there
    // when the panel under it grows.
    val rowEnds = remember { mutableStateMapOf<SudokuShape, Int>() }
    val rowEnd = rowEnds[marked]
    var opened by remember { mutableStateOf(false) }
    LaunchedEffect(rowEnd, scroll.viewportSize) {
        if (rowEnd == null || scroll.viewportSize == 0) return@LaunchedEffect
        val to = rowEnd + with(density) { Space.L.roundToPx() } - scroll.viewportSize
        if (to > scroll.value) if (opened) scroll.animateScrollTo(to) else scroll.scrollTo(to)
        opened = true
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        // No name is ever broken inside a word: the longest word sets how narrow a card may be.
        // Merged, as Text does it, so the letter spacing is counted.
        val name = LocalTextStyle.current.merge(TextStyle(fontFamily = BodyFont, fontSize = TextSize.Label, fontWeight = FontWeight.Bold))
        val longest = with(density) {
            choices.flatMap { it.label.split(" ") }.maxOf { measurer.measure(it, name).size.width }.toDp()
        }
        val room = maxWidth - Space.L * 2
        val across = (4 downTo 2).firstOrNull { (room - Space.S * (it - 1)) / it - Space.XS * 4 >= longest } ?: 1
        Column(
            Modifier.fillMaxWidth().verticalScroll(scroll).selectableGroup().padding(horizontal = Space.L).padding(bottom = Space.L),
            verticalArrangement = Arrangement.spacedBy(Space.S),
        ) {
            for ((title, small, joined) in listOf(Triple("One grid", "big squares", false), Triple("Joined grids", "small to big", true))) {
                val group = choices.filter { it.joined == joined }
                if (group.isEmpty()) continue
                // With large text the small note goes under the heading rather than breaking up.
                FlowRow(
                    Modifier.padding(top = Space.S).semantics(mergeDescendants = true) { heading() },
                    horizontalArrangement = Arrangement.spacedBy(Space.S),
                ) {
                    Text(title, color = p.text, fontSize = TextSize.Title, fontFamily = DisplayFont, fontWeight = FontWeight.Bold, modifier = Modifier.alignByBaseline())
                    Text(small, color = p.muted, fontSize = TextSize.Label, modifier = Modifier.alignByBaseline())
                }
                for (row in group.chunked(across)) {
                    Row(
                        Modifier.fillMaxWidth().height(IntrinsicSize.Max).onGloballyPositioned {
                            val end = it.positionInParent().y.toInt() + it.size.height
                            for (shape in row) rowEnds[shape] = end
                        },
                        horizontalArrangement = Arrangement.spacedBy(Space.S),
                    ) {
                        for (shape in row) LayoutTile(shape, shape == marked, { onMark(shape) }, Modifier.weight(1f).fillMaxHeight())
                        repeat(across - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

/** One picture and its name. The marked one has a coral border and a fill, and is bold. */
@Composable
private fun LayoutTile(shape: SudokuShape, marked: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val p = AppTheme.palette
    Column(
        modifier.clip(Shapes.M)
            .background(if (marked) p.cellSameDigit else p.card)
            .border(if (marked) 3.dp else 1.dp, if (marked) p.primary else p.hairline, Shapes.M)
            .selectable(selected = marked, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = "${shape.label}, " + if (shape.joined) "joined grids" else "one grid" }
            .padding(horizontal = Space.XS, vertical = Space.S),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.XS),
    ) {
        ShapePreview(shape, Modifier.padding(horizontal = Space.XS).heightIn(max = 72.dp))
        Text(
            shape.label, color = p.text, fontSize = TextSize.Label, fontFamily = BodyFont, textAlign = TextAlign.Center,
            fontWeight = if (marked) FontWeight.Bold else FontWeight.SemiBold, lineHeight = LineHeight.Label,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

/** About the marked layout: a bigger picture, its name, rule and size, and the button that uses it. */
@Composable
private fun LayoutPanel(shape: SudokuShape, note: (SudokuShape) -> String?, onUse: (SudokuShape) -> Unit, modifier: Modifier, picture: Int) {
    val p = AppTheme.palette
    Surface(color = p.card, shape = Shapes.Top, border = BorderStroke(2.dp, p.ink), modifier = modifier) {
        Column(Modifier.padding(Space.L), verticalArrangement = Arrangement.spacedBy(Space.M)) {
            Row(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(Space.M),
            ) {
                // Inset so the scrolling around it does not shave the outer lines.
                ShapePreview(shape, Modifier.padding(1.dp).size(picture.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                    Text(shape.label, color = p.text, fontSize = TextSize.Title, fontFamily = DisplayFont, fontWeight = FontWeight.Bold, lineHeight = LineHeight.Title)
                    Text(shape.rule, color = p.text, fontSize = TextSize.Body, lineHeight = LineHeight.Body)
                    Text(shape.sizeLine, color = p.muted, fontSize = TextSize.Body, lineHeight = LineHeight.Body)
                    note(shape)?.let { Text(it, color = p.muted, fontSize = TextSize.Body, lineHeight = LineHeight.Body) }
                }
            }
            PrimaryButton("Use ${shape.label}", { onUse(shape) })
        }
    }
}
