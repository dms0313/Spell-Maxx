package com.spellquest.app.core.game

import java.text.Normalizer
import java.util.Locale
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.random.Random

data class ScoreRules(
    val base: Int = 100, val first: Int = 25, val speed: Int = 50, val review: Int = 10,
    val practiceFinish: Int = 50, val perfectQuiz: Int = 250, val bossFinish: Int = 500,
)
object Scoring {
    fun normalize(text: String): String =
        Normalizer.normalize(text.trim(), Normalizer.Form.NFC).lowercase(Locale.ROOT)

    fun matches(answer: String, word: String, letterCase: LetterCase = LetterCase.ANY): Boolean {
        val trimmed = answer.trim()
        val allowed = when (letterCase) {
            LetterCase.ANY -> true
            LetterCase.UPPER -> trimmed == trimmed.uppercase(Locale.ROOT)
            LetterCase.LOWER -> trimmed == trimmed.lowercase(Locale.ROOT)
        }
        return allowed && normalize(trimmed) == normalize(word)
    }

    fun multiplier(combo: Int): Double = when {
        combo >= 15 -> 4.0
        combo >= 10 -> 3.0
        combo >= 5 -> 2.0
        combo >= 3 -> 1.5
        else -> 1.0
    }

    fun answer(state: GameState, mastered: Boolean, rules: ScoreRules = ScoreRules()): Int {
        val first = if (state.attempts == 0) rules.first else 0
        val speed = if (state.config.isTimed) (rules.speed * (1 - state.questionMs / 30_000.0).coerceIn(0.0, 1.0)).roundToInt() else 0
        val bonus = (first + speed + if (mastered) rules.review else 0) / (1 + state.hintCount)
        val factor = if (state.config.mode == Mode.ARCADE) multiplier(state.combo + 1) else 1.0
        return ((rules.base + bonus) * factor).roundToInt().coerceAtLeast(0)
    }
}

data class Level(val level: Int, val progress: Int, val required: Int)
object Progression {
    fun level(totalXp: Int, base: Int = 100, exponent: Double = 1.35): Level {
        require(base > 0 && exponent > 0)
        var level = 1
        var left = totalXp.coerceAtLeast(0)
        var needed = base
        while (left >= needed) {
            left -= needed
            level++
            needed = (base * level.toDouble().pow(exponent)).roundToInt()
        }
        return Level(level, left, needed)
    }
}

object Learning {
    private const val DAY = 86_400_000L
    fun blank(word: Word) = Mastery(word.id, word.spelling, word.grade, word.category)

    fun evaluate(old: Mastery, correct: Boolean, first: Boolean, hints: Int, now: Long): Mastery {
        val recall = if (correct && first && hints == 0) old.consecutive + 1 else 0
        val delta = when {
            !correct -> -18
            !first || hints > 0 -> 9
            else -> 24
        }
        val interval = when (recall) { 0 -> 1; 1 -> 2; 2 -> 4; 3 -> 8; else -> 16 }
        return old.copy(correct = old.correct + if (correct) 1 else 0,
            incorrect = old.incorrect + if (correct) 0 else 1,
            firstCorrect = old.firstCorrect + if (correct && first) 1 else 0,
            consecutive = recall, points = (old.points + delta).coerceIn(0,100),
            lastAt = now, dueAt = now + interval * DAY)
    }

    fun select(pool: List<Word>, mastery: Map<String, Mastery>, config: GameConfig,
               now: Long, random: Random = Random.Default): List<Word> {
        val choices = pool.distinctBy { it.id }.filter {
            (config.listId != null || it.grade == config.grade) &&
                (config.category.isBlank() || config.category == it.category || config.category in it.tags) &&
                (!config.missedOnly || (mastery[it.id]?.incorrect ?: 0) > 0)
        }.shuffled(random)
        val limit = config.count.coerceIn(1, 200)
        if (!config.adaptive) return choices.take(limit)
        val recent = mastery.values.filter { it.grade == config.grade && it.correct + it.incorrect > 0 }.sortedByDescending { it.lastAt }.take(12)
        val accuracy = if (recent.isEmpty()) 60 else percent(recent.sumOf { it.firstCorrect }, recent.sumOf { it.presented }.coerceAtLeast(1))
        val difficulty = when { config.pace == Pace.CHALLENGING || accuracy >= 85 -> 3
            accuracy < 55 || config.pace == Pace.RELAXED -> 1
            else -> 2 }
        val buckets = choices.groupBy { word ->
            val item = mastery[word.id]
            when {
                item == null || item.presented == 0 -> 2
                item.incorrect > 0 && item.consecutive < 2 -> 0
                item.dueAt <= now -> 1
                item.points >= 85 -> 3
                else -> 4
            }
        }.mapValues { (_, words) -> ArrayDeque(words.sortedBy { kotlin.math.abs(it.difficulty - difficulty) }) }
        val result = mutableListOf<Word>()
        val pattern = listOf(0, 2, 1, 2, 0, 1, 3, 4)
        while (result.size < minOf(limit, choices.size)) {
            for (key in pattern) {
                buckets[key]?.removeFirstOrNull()?.let(result::add)
                if (result.size >= limit) break
            }
        }
        return result
    }
}

object GameRules {
    fun submitted(state: GameState, answer: String, old: Mastery): GameState {
        if (state.phase !in setOf(Phase.INPUT, Phase.RECOGNIZING, Phase.CONFIRMING) || answer.isBlank()) return state
        val correct = Scoring.matches(answer, state.word.spelling, state.config.letterCase)
        val gained = if (correct) Scoring.answer(state, old.points >= 85) else 0
        val xp = if (correct) 12 + (if (old.incorrect > 0) 4 else 0) else 0
        val record = AnswerRecord(state.word, answer.trim(), correct, state.attempts + 1)
        val recordNow = correct || state.config.mode != Mode.PRACTICE
        val arcade = state.config.mode == Mode.ARCADE
        return state.copy(phase = if (correct) Phase.CORRECT else Phase.INCORRECT,
            score = state.score + gained, xp = state.xp + xp, stars = state.stars + if (correct) 1 else 0,
            combo = if (correct) state.combo + 1 else 0, lastAnswer = record.answer, gained = gained,
            attempts = record.attempts, answers = if (recordNow) state.answers + record else state.answers,
            hearts = if (arcade && state.config.challenge == Challenge.SURVIVAL && !correct) (state.hearts - 1).coerceAtLeast(0) else state.hearts,
            bossHealth = if (arcade && state.config.challenge == Challenge.BOSS && correct) (state.bossHealth - 1).coerceAtLeast(0) else state.bossHealth,
            remainingMs = state.remainingMs + if (arcade && state.config.challenge == Challenge.RUSH && correct && state.config.isTimed) 3_000 else 0)
    }

    fun endless(config: GameConfig) = config.mode == Mode.ARCADE &&
        (config.challenge == Challenge.SURVIVAL || config.challenge == Challenge.RUSH && config.isTimed || config.challenge == Challenge.BOSS)

    fun shouldFinish(state: GameState): Boolean = when {
        state.hearts == 0 || state.bossHealth == 0 -> true
        state.phase == Phase.INCORRECT && state.config.mode == Mode.PRACTICE -> false
        else -> !endless(state.config) && state.index == state.total - 1
    }

    fun completed(state: GameState, now: Long, rules: ScoreRules = ScoreRules()): GameState {
        if (state.phase == Phase.COMPLETED) return state
        val pendingMiss = state.config.mode == Mode.PRACTICE && state.attempts > 0 &&
            state.answers.size <= state.index
        val final = if (pendingMiss) state.copy(answers = state.answers +
            AnswerRecord(state.word, state.lastAnswer, false, state.attempts)) else state
        val full = final.answers.size >= final.total
        val boss = final.config.mode == Mode.ARCADE && final.config.challenge == Challenge.BOSS && final.bossHealth == 0
        val scoreBonus = when {
            boss -> rules.bossFinish
            full && final.config.mode == Mode.QUIZ && final.incorrect == 0 -> rules.perfectQuiz
            full && final.config.mode == Mode.PRACTICE -> rules.practiceFinish
            else -> 0
        }
        val improved = final.previousAccuracy?.let { final.accuracy > it } == true
        val xpBonus = (if (full || boss) 20 else 0) + (if (boss) 40 else 0) + (if (improved && full) 10 else 0)
        return final.copy(phase = Phase.COMPLETED, finishedAt = now, score = final.score + scoreBonus,
            xp = final.xp + xpBonus, stars = final.stars + if (boss) 3 else 0, draft = "")
    }
}
