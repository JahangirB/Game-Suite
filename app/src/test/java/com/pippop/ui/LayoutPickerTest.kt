package com.pippop.ui

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pippop.game.SudokuShape
import com.pippop.ui.screens.LayoutButton
import com.pippop.ui.theme.PipPopTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The layout button and "Choose a layout": marking a picture only previews, "Use" applies, Back changes nothing. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi", application = Application::class)
class LayoutPickerTest {
    @get:Rule
    val compose = createComposeRule()

    private var shape by mutableStateOf(SudokuShape.CLASSIC)
    private val picked = mutableListOf<SudokuShape>()

    private fun show(choices: List<SudokuShape> = SudokuShape.offered, canPick: Boolean = true, enabled: Boolean = true) {
        compose.setContent {
            PipPopTheme(darkTheme = false) {
                Column {
                    LayoutButton(shape, choices, onPick = {
                        picked += it
                        shape = it
                    }, canPick = canPick, enabled = enabled)
                }
            }
        }
    }

    private fun open() = compose.onNodeWithContentDescription("Change.", substring = true).performClick()

    private fun tile(shape: SudokuShape) =
        compose.onNodeWithContentDescription("${shape.label}, " + if (shape.joined) "joined grids" else "one grid")

    private fun choosing() = compose.onAllNodesWithText("Choose a layout")

    @Test fun theButtonIsOneThingThatSaysWhatItShows() {
        shape = SudokuShape.HEART
        show()
        compose.onNodeWithContentDescription("Layout: Heart, 3 joined grids. Change.").assertHasClickAction().assertHeightIsAtLeast(48.dp)
    }

    @Test fun openingMarksTheCurrentLayoutAndShowsItsRule() {
        shape = SudokuShape.RING
        show()
        open()
        choosing().assertCountEquals(1)
        tile(SudokuShape.RING).assertIsSelected().assertIsDisplayed()
        compose.onNodeWithText(SudokuShape.RING.rule).assertExists()
        compose.onNodeWithText("4 joined grids, 288 squares").assertExists()
        compose.onAllNodes(isSelectable()).assertCountEquals(16)
        compose.onNode(isHeading() and androidx.compose.ui.test.hasText("One grid") and androidx.compose.ui.test.hasText("big squares")).assertExists()
        compose.onNode(isHeading() and androidx.compose.ui.test.hasText("Joined grids") and androidx.compose.ui.test.hasText("small to big")).assertExists()
    }

    @Test fun markingPreviewsAndUseApplies() {
        show()
        open()
        tile(SudokuShape.HEART).performScrollTo().performClick()
        tile(SudokuShape.HEART).assertIsSelected()
        tile(SudokuShape.CLASSIC).assertIsNotSelected()
        compose.onNodeWithText("3 joined grids, 189 squares").assertExists()
        assertEquals(emptyList<SudokuShape>(), picked)
        compose.onNodeWithText("Use Heart").performClick()
        assertEquals(listOf(SudokuShape.HEART), picked)
        choosing().assertCountEquals(0)
        compose.onNodeWithContentDescription("Layout: Heart, 3 joined grids. Change.").assertExists()
    }

    @Test fun theMarkedPictureStaysInViewWhenThePanelGrows() {
        show()
        open()
        // Classic's panel is low and leaves Big Cross half in view; its own is taller.
        tile(SudokuShape.CROSS).performClick().assertIsSelected()
        compose.waitForIdle()
        val node = tile(SudokuShape.CROSS).fetchSemanticsNode()
        assertEquals(node.size.height.toFloat(), node.boundsInRoot.height, 1f)
    }

    @Test fun theBackArrowChangesNothing() {
        show()
        open()
        tile(SudokuShape.TWIN).performScrollTo().performClick()
        compose.onNodeWithContentDescription("Back").performClick()
        choosing().assertCountEquals(0)
        assertEquals(emptyList<SudokuShape>(), picked)
        // Opening again starts from the layout in use, not from what was marked.
        open()
        tile(SudokuShape.CLASSIC).assertIsSelected()
    }

    @Test fun theSystemBackChangesNothing() {
        show()
        open()
        tile(SudokuShape.TWIN).performScrollTo().performClick()
        compose.onNode(isDialog()).assertExists()
        Espresso.pressBack()
        compose.waitForIdle()
        choosing().assertCountEquals(0)
        assertEquals(emptyList<SudokuShape>(), picked)
    }

    @Test fun anOlderRoomsFiveAreAllThereIs() {
        val five = listOf(SudokuShape.CLASSIC, SudokuShape.TWIN, SudokuShape.STAIRS, SudokuShape.WINDMILL, SudokuShape.CROSS)
        show(choices = five)
        open()
        compose.onAllNodes(isSelectable()).assertCountEquals(5)
        for (s in five) tile(s).assertExists()
        tile(SudokuShape.HEART).assertDoesNotExist()
    }

    @Test fun someoneWhoDoesNotSetUpCannotChangeIt() {
        shape = SudokuShape.FAN
        show(canPick = false)
        compose.onNodeWithContentDescription("Layout: Fan, 3 joined grids.").assertHasNoClickAction()
        compose.onNodeWithText("Change").assertDoesNotExist()
        choosing().assertCountEquals(0)
    }

    @Test fun whileSomethingIsSentItWaits() {
        show(enabled = false)
        compose.onNodeWithContentDescription("Layout: Classic, One grid. Change.").performClick()
        choosing().assertCountEquals(0)
    }

    @Test fun theOfferedLayoutsRunOneGridFirstThenSmallToBig() {
        assertEquals(SudokuShape.entries.toSet(), SudokuShape.offered.toSet())
        assertEquals(16, SudokuShape.offered.size)
        assertEquals(SudokuShape.CLASSIC, SudokuShape.offered.first())
        assertEquals(List(7) { false } + List(9) { true }, SudokuShape.offered.map { it.joined })
        val joined = SudokuShape.offered.filter { it.joined }
        assertEquals(joined.map { it.playable }.sorted(), joined.map { it.playable })
    }
}
