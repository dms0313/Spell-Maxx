package com.spellquest.app.core.game

import java.util.UUID

object WordImports {
    /** With no header every comma or line break separates words. A CSV header may add metadata. */
    fun parse(text: String, grade: Int = 0): List<Word> {
        val records = mutableListOf<List<String>>()
        val row = mutableListOf<String>()
        val field = StringBuilder()
        var quoted = false
        var i = 0
        val source = text.removePrefix("\uFEFF")
        fun fieldEnd() { row += field.toString().trim(); field.clear() }
        fun rowEnd() { fieldEnd(); records += row.toList(); row.clear() }
        while (i < source.length) {
            when (val ch = source[i]) {
                '"' -> if (quoted && source.getOrNull(i + 1) == '"') { field.append('"'); i++ }
                    else quoted = !quoted
                ',', '\t' -> if (quoted) field.append(ch) else fieldEnd()
                '\r', '\n' -> if (quoted) field.append(ch) else {
                    rowEnd()
                    if (ch == '\r' && source.getOrNull(i + 1) == '\n') i++
                }
                else -> field.append(ch)
            }
            i++
        }
        require(!quoted) { "A quoted field in this list is missing its closing quote." }
        rowEnd()
        val header = records.first().map { it.lowercase() }
        val spellIndex = header.indexOfFirst { it == "spelling" || it == "word" }
        fun word(s: String, definition: String = "", sentence: String = "", difficulty: Int = 1): Word? {
            val spelling = s.trim()
            if (spelling.isEmpty()) return null
            require(spelling.length <= 80 && spelling.any(Char::isLetter)) { "Each spelling entry needs a word of up to 80 characters." }
            return Word("", spelling,grade.coerceIn(0,5),difficulty.coerceIn(1,5),
                definition = definition.take(500),sentence = sentence.take(800))
        }
        val imported = if (spellIndex >= 0) records.drop(1).mapNotNull { fields ->
            fun col(key: String) = fields.getOrNull(header.indexOf(key)).orEmpty()
            word(fields.getOrNull(spellIndex).orEmpty(),col("definition"),col("sentence"),col("difficulty").toIntOrNull() ?: 1)
        } else records.flatten().mapNotNull { word(it) }
        return imported.distinctBy { Scoring.normalize(it.spelling) }.map {
            it.copy(id = UUID.nameUUIDFromBytes(("custom:" + Scoring.normalize(it.spelling)).toByteArray(Charsets.UTF_8)).toString())
        }
    }
}
