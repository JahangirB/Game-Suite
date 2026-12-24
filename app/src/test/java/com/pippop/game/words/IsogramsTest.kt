package com.pippop.game.words

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class IsogramsTest {
    private fun read(name: String) = File("src/main/assets/words/$name.txt").readLines().filter { it.isNotBlank() }

    @Test
    fun theListIsNineDifferentLettersSortedAndClean() {
        val words = read("isograms")
        assertTrue(words.size >= 150)
        for (w in words) assertTrue(w, w.length == 9 && w.all { it in 'A'..'Z' } && w.toSet().size == 9)
        assertEquals(words.distinct().sorted(), words)
        val blocked = read("blocklist").map { it.uppercase() }.toSet()
        assertEquals(emptyList<String>(), words.filter { it in blocked })
    }
}
