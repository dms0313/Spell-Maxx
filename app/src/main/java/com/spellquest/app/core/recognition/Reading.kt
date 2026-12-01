package com.spellquest.app.core.recognition

import java.util.Locale

enum class ModelStatus { CHECKING, MISSING, DOWNLOADING, READY, UNAVAILABLE }

sealed interface Reading {
    data class Candidates(val values: List<String>) : Reading {
        val ambiguous get() = values.size > 1
    }
    data class Retry(val reason: String) : Reading
}

fun interface InkReader {
    suspend fun read(document: InkDocument): Reading
}

/** ML Kit text models provide ranking but no calibrated confidence scores. */
object CandidateRanking {
    fun combine(groups: List<List<String>>, cells: Boolean): Reading {
        if (groups.isEmpty()) return Reading.Retry("Write something first.")
        var prefixes = listOf("" to 0)
        for (group in groups) {
            val ranked = group.map(String::trim).filter(String::isNotEmpty)
                .distinctBy { it.lowercase(Locale.ROOT) }
            // A multi-character first reading in a letter cell needs another look.
            if (ranked.isEmpty() || (cells && ranked.first().length != 1)) {
                return Reading.Retry("I couldn’t read that ${if (cells) "letter" else "line"}. Want to try again?")
            }
            val choices = ranked.filter { !cells || it.length == 1 }.take(5)
            prefixes = prefixes.flatMap { (prefix, cost) ->
                choices.mapIndexed { rank, choice -> (prefix + choice) to (cost + rank) }
            }.sortedBy { it.second }.distinctBy { it.first.lowercase(Locale.ROOT) }.take(5)
        }
        return Reading.Candidates(prefixes.map { it.first })
    }
}

