package com.pippop.game.words

import android.content.Context

/**
 * Hidden word's list (words/isograms.txt): everyday nine-letter words with no letter twice,
 * UPPERCASE. Loaded when a puzzle is first made.
 */
object Isograms {
    @Volatile var words: List<String> = emptyList()
        private set

    fun load(context: Context) {
        if (words.isEmpty()) words = context.assets.open("words/isograms.txt").bufferedReader().readLines().filter { it.isNotBlank() }
    }
}
