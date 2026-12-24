package com.pippop.game

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The puzzles the server checks too (backend/cloudflare/test/sudokulayouts.test.js), good and bad. */
object SudokuCases {
    val all: List<JSONObject> by lazy {
        val array = JSONArray(javaClass.classLoader!!.getResourceAsStream("sudokulayouts-cases.json")!!.reader().readText())
        (0 until array.length()).map(array::getJSONObject)
    }

    fun text(case: JSONObject, key: String): String? = if (case.isNull(key)) null else case.getString(key)

    /** The good puzzle of [shape]. */
    fun good(shape: String) = all.first { it.getString("shape") == shape && it.isNull("error") }
}

class SudokuLayoutCasesTest {
    @Test
    fun theSharedCasesAreAllJudgedAsWritten() {
        assertTrue(SudokuCases.all.isNotEmpty())
        for (case in SudokuCases.all) {
            val shape = SudokuShape.from(case.getString("shape"))
            assertEquals(case.getString("name"), case.getString("shape"), shape.key)
            val got = shape.check(case.getString("puzzle"), case.getString("solution"), SudokuCases.text(case, "marks"))
            assertEquals(case.getString("name"), SudokuCases.text(case, "error"), got)
        }
    }
}
