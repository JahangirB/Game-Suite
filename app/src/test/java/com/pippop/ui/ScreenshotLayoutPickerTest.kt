package com.pippop.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.pippop.data.GameKind
import com.pippop.game.SudokuShape
import com.pippop.ui.screens.LayoutChooser
import com.pippop.ui.screens.SoloSetupContent
import com.pippop.ui.screens.ToySheetCard
import com.pippop.ui.screens.joinedNote
import com.pippop.ui.screens.soloNote
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * "Choose a layout" and the solo setup's layout button. The room's button, as the opener, as the
 * other player and in the in-game menu, is in [ScreenshotLobbySudokuTest].
 */
class ScreenshotLayoutPickerTest : ScreenshotBase() {
    @Composable
    private fun chooser(current: SudokuShape, choices: List<SudokuShape> = SudokuShape.offered) =
        LayoutChooser(current, choices, ::soloNote, {}, {})

    private fun both(name: String, current: SudokuShape, dark: Boolean) = shot("layout-$name", dark) { chooser(current) }

    @Test fun classicLight() = both("classic", SudokuShape.CLASSIC, false)
    @Test fun classicDark() = both("classic", SudokuShape.CLASSIC, true)
    @Test fun heartLight() = both("heart", SudokuShape.HEART, false)
    @Test fun heartDark() = both("heart", SudokuShape.HEART, true)
    @Test fun jigsawLight() = both("jigsaw", SudokuShape.JIGSAW, false)
    @Test fun jigsawDark() = both("jigsaw", SudokuShape.JIGSAW, true)

    // Big Cross is last, so the list opens at its end.
    @Test fun endLight() = both("end", SudokuShape.CROSS, false)
    @Test fun endDark() = both("end", SudokuShape.CROSS, true)

    private val five = listOf(SudokuShape.CLASSIC, SudokuShape.TWIN, SudokuShape.STAIRS, SudokuShape.WINDMILL, SudokuShape.CROSS)

    @Test fun fiveLight() = shot("layout-five", dark = false) { LayoutChooser(SudokuShape.TWIN, five, ::joinedNote, {}, {}) }
    @Test fun fiveDark() = shot("layout-five", dark = true) { LayoutChooser(SudokuShape.TWIN, five, ::joinedNote, {}, {}) }

    @Test @Config(qualifiers = "w360dp-h640dp-xxhdpi")
    fun smallLight() = shot("layout-360x640", dark = false) { chooser(SudokuShape.HEART) }

    @Test @Config(qualifiers = "w360dp-h780dp-xxhdpi", fontScale = 1.3f)
    fun largeTextLight() = shot("layout-360-large", dark = false) { chooser(SudokuShape.WORD) }

    @Test @Config(qualifiers = "w360dp-h640dp-xxhdpi", fontScale = 2f)
    fun hugeTextDark() = shot("layout-360-huge", dark = true) { chooser(SudokuShape.BUTTERFLY) }

    @Test @Config(qualifiers = "w780dp-h360dp-land-xxhdpi")
    fun landscapeLight() = shot("layout-landscape", dark = false) { chooser(SudokuShape.RING) }

    @Composable
    private fun solo() = Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        ToySheetCard {
            SoloSetupContent(GameKind.SUDOKU, mapOf("level" to "medium", "shape" to "heart"), { _, _ -> }, "Play solo · Medium", {})
        }
    }

    @Test fun soloLight() = shot("layout-solo-setup", dark = false) { solo() }
    @Test fun soloDark() = shot("layout-solo-setup", dark = true) { solo() }
}
