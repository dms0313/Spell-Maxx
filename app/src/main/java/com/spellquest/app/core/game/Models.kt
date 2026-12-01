package com.spellquest.app.core.game

enum class Mode { PRACTICE, QUIZ, ARCADE }
enum class Challenge { RUSH, SURVIVAL, COMBO, BOSS, ADVENTURE }
enum class InputMode { AUTO, INK, KEYBOARD }
enum class LetterCase { ANY, UPPER, LOWER }
enum class Pace { STANDARD, CHALLENGING, RELAXED }
enum class Phase { INPUT, RECOGNIZING, CONFIRMING, CORRECT, INCORRECT, PAUSED, COMPLETED }

data class GameConfig(
    val mode: Mode = Mode.PRACTICE, val challenge: Challenge = Challenge.RUSH,
    val grade: Int = 0, val count: Int = 10, val leftHanded: Boolean = false,
    val input: InputMode = InputMode.AUTO, val category: String = "", val adaptive: Boolean = true,
    val letterCase: LetterCase = LetterCase.ANY, val speechRate: Float = 1f,
    val timed: Boolean = false, val hints: Boolean = true, val pace: Pace = Pace.STANDARD,
    val missedOnly: Boolean = false, val listId: String? = null, val adventureNode: Int? = null,
) {
    val isTimed get() = pace != Pace.RELAXED && (timed || mode == Mode.ARCADE && challenge == Challenge.RUSH)
    val hasHints get() = hints && mode == Mode.PRACTICE
}

data class Word(
    val id: String, val spelling: String, val grade: Int = 0, val difficulty: Int = 1,
    val category: String = "Custom", val definition: String = "", val sentence: String = "",
    val tags: List<String> = emptyList(), val recording: String? = null,
)

data class Player(
    val id: String, val name: String, val avatar: Int, val grade: Int, val leftHanded: Boolean = false,
    val xp: Int = 0, val stars: Int = 0, val dailyGoal: Int = 5,
    val ink: Int = 0, val background: Int = 0, val accessory: Int = 0, val border: Int = 0,
) {
    val level get() = Progression.level(xp).level
}

data class WordList(val id: String, val name: String, val words: List<Word>, val favorite: Boolean = false)
data class Settings(
    val theme: String = "System", val highContrast: Boolean = false, val reducedMotion: Boolean = false,
    val textScale: Float = 1f, val dyslexiaFont: Boolean = false, val strokeWidth: Float = 4f,
    val guidelines: Boolean = true, val dottedLine: Boolean = true, val stylusOnly: Boolean = false,
    val letterBoxes: Boolean = false, val confirmInk: Boolean = true, val autoSpeak: Boolean = true,
    val speechVolume: Float = 1f, val effectsVolume: Float = .7f, val musicVolume: Float = 0f,
    val pitch: Float = 1f, val voice: String = "", val encouragement: Boolean = false,
    val recordingEnabled: Boolean = false, val mutedEffects: Set<String> = emptySet(),
)

data class AnswerRecord(val word: Word, val answer: String, val correct: Boolean, val attempts: Int)
data class GameState(
    val id: String, val playerId: String, val config: GameConfig, val queue: List<Word>,
    val index: Int = 0, val phase: Phase = Phase.INPUT, val beforePause: Phase = Phase.INPUT,
    val score: Int = 0, val stars: Int = 0, val xp: Int = 0, val combo: Int = 0,
    val hearts: Int = 3, val bossHealth: Int = 5, val remainingMs: Long = 0L,
    val elapsedMs: Long = 0, val questionMs: Long = 0,
    val hintCount: Int = 0, val attempts: Int = 0, val lastAnswer: String = "",
    val gained: Int = 0, val draft: String = "", val answers: List<AnswerRecord> = emptyList(),
    val startingLevel: Int = 1, val previousAccuracy: Int? = null,
    val startedAt: Long = System.currentTimeMillis(), val finishedAt: Long = 0L,
) {
    val word get() = queue[index]
    val total get() = queue.size
    val multiplier get() = Scoring.multiplier(combo)
    val correct get() = answers.count { it.correct }
    val incorrect get() = answers.size - correct
    val accuracy get() = percent(correct, answers.size)
    val missed get() = answers.filter { !it.correct || it.attempts > 1 }.map { it.word }.distinctBy { it.id }
}
internal fun percent(numerator: Int, denominator: Int) = if (denominator == 0) 0 else
    kotlin.math.round(100.0 * numerator / denominator).toInt()

data class Mastery(
    val wordId: String, val spelling: String, val grade: Int, val category: String,
    val presented: Int = 0, val correct: Int = 0, val incorrect: Int = 0, val firstCorrect: Int = 0,
    val hints: Int = 0, val consecutive: Int = 0, val points: Int = 0, val lastAt: Long = 0, val dueAt: Long = 0,
) {
    val classification: String get() = when (points) {
        0 -> if (presented == 0) "New" else "Learning"
        in 1..29 -> "Learning"
        in 30..59 -> "Practicing"
        in 60..84 -> "Familiar"
        else -> "Mastered"
    }
}
data class SessionSummary(
    val id: String, val mode: Mode, val challenge: Challenge, val score: Int, val correct: Int,
    val total: Int, val elapsedMs: Long, val finishedAt: Long, val stars: Int,
    val adventureNode: Int? = null,
) { val accuracy get() = percent(correct, total) }

data class PlayerStats(
    val mastery: List<Mastery> = emptyList(), val history: List<SessionSummary> = emptyList(),
    val achievements: List<String> = emptyList(), val streak: Int = 0, val todayWords: Int = 0,
    val nodes: Map<Int, Int> = emptyMap(),
) {
    val totalWords get() = mastery.sumOf { it.presented }
    val mastered get() = mastery.count { it.points >= 85 }
    val accuracy get() = percent(mastery.sumOf { it.correct }, mastery.sumOf { it.correct + it.incorrect })
}
