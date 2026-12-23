package com.pippop.game

import org.junit.Test

/** The puzzle maker on the new joined grids. */
class JoinedPuzzleTest {
    @Test fun butterfly() = checkPuzzles(SudokuShape.BUTTERFLY)
    @Test fun fan() = checkPuzzles(SudokuShape.FAN)
    @Test fun heart() = checkPuzzles(SudokuShape.HEART)
    @Test fun smile() = checkPuzzles(SudokuShape.SMILE)
    @Test fun ring() = checkPuzzles(SudokuShape.RING)
}
