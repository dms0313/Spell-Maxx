package com.spellquest.app.core.game

import java.time.Instant

object ProgressExport {
    fun csv(stats: PlayerStats): String = buildString {
        fun row(vararg values: Any?) {
            append(values.joinToString(",") { field ->
                val value = field?.toString().orEmpty()
                // Escape spreadsheet formulas in user-entered word fields.
                val safe = if (value.firstOrNull() in listOf('=', '+', '-', '@', '\t', '\r')) "'$value" else value
                "\"" + safe.replace("\"", "\"\"") + "\""
            })
            append("\r\n")
        }
        row("Word","Grade","Category","Presentations","Correct","Incorrect","First attempt correct","Hints","Mastery","Review after")
        stats.mastery.forEach { w -> row(w.spelling,w.grade,w.category,w.presented,w.correct,w.incorrect,w.firstCorrect,w.hints,
            w.classification,w.dueAt.takeIf { it > 0 }?.let(Instant::ofEpochMilli)) }
        row()
        row("Session","Date","Mode","Challenge","Correct","Attempts","Accuracy (%)","Score","Stars","Active seconds")
        stats.history.forEach { s -> row(s.id,Instant.ofEpochMilli(s.finishedAt),s.mode,s.challenge,s.correct,s.total,
            s.accuracy,s.score,s.stars,s.elapsedMs / 1000) }
    }
}
