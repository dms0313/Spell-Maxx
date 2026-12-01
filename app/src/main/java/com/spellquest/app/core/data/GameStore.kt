package com.spellquest.app.core.data

import androidx.room.withTransaction
import com.spellquest.app.core.game.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

internal class GameStore(val db: QuestDatabase) {
    val dao = db.game()
    val profiles = dao.players().map { rows -> rows.map(PlayerRow::model) }
    fun lists(playerId: String) = dao.lists(playerId).map { rows -> rows.map(ListRow::model) }

    fun stats(id: String) = combine(dao.mastery(id),dao.history(id),dao.awards(id),dao.days(id)) { words,history,awards,days ->
        val today = LocalDate.now()
        val dates = days.mapTo(mutableSetOf()) { it.day }
        var day = if (today.toString() in dates) today else today.minusDays(1)
        var streak = 0
        while (day.toString() in dates) { streak++; day = day.minusDays(1) }
        val nodes = history.filter { it.adventureNode != null && it.rating > 0 }
            .groupBy { it.adventureNode!! }.mapValues { (_, rows) -> rows.maxOf { it.rating } }
        PlayerStats(words.map(MasteryRow::model),history.map(HistoryRow::model),awards,streak,
            days.firstOrNull { it.day == today.toString() }?.words ?: 0,nodes)
    }

    suspend fun restore(playerId: String) = db.withTransaction {
        val row = dao.active(playerId) ?: return@withTransaction null
        val saved = Codec.state(row)
        val result = when (saved.phase) {
            Phase.COMPLETED,Phase.PAUSED -> saved
            Phase.RECOGNIZING,Phase.CONFIRMING -> saved.copy(phase = Phase.PAUSED,beforePause = Phase.INPUT)
            else -> saved.copy(phase = Phase.PAUSED,beforePause = saved.phase)
        }
        if (result != saved) write(saved,result)
        result
    }

    suspend fun start(playerId: String,config: GameConfig,library: List<Word>,missed: List<Word>? = null): GameState = db.withTransaction {
        val player = requireNotNull(dao.player(playerId)) { "Choose a player first." }
        val pool = when {
            missed != null -> missed
            config.listId != null -> dao.list(playerId,config.listId)?.model()?.words.orEmpty()
            else -> library
        }
        val stats = dao.mastery(playerId).first().associate { it.wordId to it.model() }
        val now = System.currentTimeMillis()
        val selected = if (missed != null) missed.distinctBy { it.id } else Learning.select(pool,stats,config,now)
        require(selected.isNotEmpty()) { "No words match these choices. Try another category, list, or grade." }
        val history = dao.history(playerId).first()
        val prior = history.firstOrNull { it.mode == config.mode.name && (config.mode != Mode.ARCADE || it.challenge == config.challenge.name) }
        val seconds = if (config.mode == Mode.ARCADE && config.challenge == Challenge.RUSH) 60
            else selected.size * if (config.pace == Pace.CHALLENGING) 30 else 60
        val state = GameState(UUID.randomUUID().toString(),playerId,config,selected,
            remainingMs = if (config.isTimed) seconds * 1_000L else 0,
            startingLevel = player.model().level,previousAccuracy = prior?.model()?.accuracy,startedAt = now)
        present(state,now)
        dao.put(state.row())
        state
    }

    private fun GameState.row() = ActiveRow(playerId,id,Codec.words(queue),Codec.snapshot(this),draft,elapsedMs,remainingMs,questionMs)
    private suspend fun write(before: GameState,after: GameState) {
        if (before.queue !== after.queue) dao.put(after.row()) else
            dao.snapshot(after.playerId,after.id,Codec.snapshot(after),after.draft,after.elapsedMs,after.remainingMs,after.questionMs)
    }
    private suspend fun current(old: GameState): Boolean {
        val row = dao.active(old.playerId) ?: return false
        return row.id == old.id && row.snapshot == Codec.snapshot(old)
    }
    private suspend fun present(s: GameState,now: Long) {
        val old = dao.mastery(s.playerId,s.word.id)?.model() ?: Learning.blank(s.word)
        dao.put(old.copy(presented = old.presented + 1,lastAt = now).row(s.playerId))
    }

    suspend fun phase(old: GameState,next: GameState): GameState = db.withTransaction {
        if (next != old && current(old)) { write(old,next); next } else old
    }

    suspend fun hint(old: GameState): GameState = db.withTransaction {
        if (old.phase != Phase.INPUT || !old.config.hasHints || old.hintCount >= old.word.spelling.length || !current(old)) return@withTransaction old
        val stat = requireNotNull(dao.mastery(old.playerId,old.word.id))
        dao.put(stat.copy(hints = stat.hints + 1))
        old.copy(hintCount = old.hintCount + 1).also { write(old,it) }
    }

    suspend fun submit(old: GameState,answer: String,now: Long): GameState = db.withTransaction {
        if (!current(old)) return@withTransaction old
        val item = requireNotNull(dao.mastery(old.playerId,old.word.id)).model()
        var next = GameRules.submitted(old,answer,item)
        if (next === old) return@withTransaction old
        val correct = next.phase == Phase.CORRECT
        val updated = Learning.evaluate(item,correct,old.attempts == 0,old.hintCount,now)
        dao.put(updated.row(old.playerId))
        val player = requireNotNull(dao.player(old.playerId))
        val day = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate().toString()
        if (old.attempts == 0) {
            val activity = dao.day(old.playerId,day) ?: DailyRow(old.playerId,day,0,false)
            val reached = !activity.goalEarned && activity.words + 1 >= player.dailyGoal
            dao.put(activity.copy(words = activity.words + 1,goalEarned = activity.goalEarned || reached))
            if (reached) next = next.copy(xp = next.xp + 15)
        }
        if (item.points < 85 && updated.points >= 85) next = next.copy(xp = next.xp + 10)
        if (correct) unlock(old.playerId,"First Word",now)
        if (next.combo >= 10) unlock(old.playerId,"Combo Master",now)
        if (correct && item.incorrect > 0) unlock(old.playerId,"Comeback Champion",now)
        if (item.points < 85 && updated.points >= 85 &&
            dao.mastery(old.playerId).first().count { it.points >= 85 } >= 100)
            unlock(old.playerId,"100 Words Mastered",now)
        if (player.stars + next.stars - old.stars >= 50) unlock(old.playerId,"Spelling Superstar",now)
        credit(player,old,next)
        write(old,next)
        next
    }

    private suspend fun unlock(playerId: String,name: String,now: Long) = dao.unlock(AwardRow(playerId,name,now))
    private suspend fun credit(player: PlayerRow,old: GameState,next: GameState) {
        val xp = next.xp - old.xp
        val stars = next.stars - old.stars
        if (xp != 0 || stars != 0) dao.put(player.copy(xp = player.xp + xp,stars = player.stars + stars))
    }

    suspend fun advance(s: GameState,now: Long): GameState = db.withTransaction {
        if (s.phase != Phase.CORRECT && s.phase != Phase.INCORRECT || !current(s)) return@withTransaction s
        if (GameRules.shouldFinish(s)) return@withTransaction completeInside(s,now)
        if (s.phase == Phase.INCORRECT && s.config.mode == Mode.PRACTICE) {
            return@withTransaction s.copy(phase = Phase.INPUT,draft = "").also { write(s,it) }
        }
        val queue = if (s.index + 1 < s.total) s.queue else {
            // Endless challenges cycle the original selection, shuffled each lap.
            val lap = s.queue.distinctBy { it.id }.shuffled().toMutableList()
            if (lap.size > 1 && lap.first().id == s.word.id) java.util.Collections.swap(lap,0,1)
            s.queue + lap
        }
        s.copy(index = s.index + 1,queue = queue,phase = Phase.INPUT,hintCount = 0,attempts = 0,
            lastAnswer = "",gained = 0,draft = "",questionMs = 0).also { present(it,now); write(s,it) }
    }

    suspend fun finish(old: GameState,now: Long): GameState = db.withTransaction {
        if (old.phase == Phase.COMPLETED || !current(old)) old else completeInside(old,now)
    }
    private suspend fun completeInside(old: GameState,now: Long): GameState {
        val next = GameRules.completed(old,now)
        val player = requireNotNull(dao.player(next.playerId))
        val boss = next.config.mode == Mode.ARCADE && next.config.challenge == Challenge.BOSS
        val won = if (boss) next.bossHealth == 0 else next.answers.size == next.total && next.accuracy >= 60
        val rating = if (!won) 0 else when { next.accuracy >= 95 -> 3; next.accuracy >= 80 -> 2; else -> 1 }
        if (next.answers.isNotEmpty()) {
            if (next.config.mode == Mode.QUIZ && next.correct >= 10 && next.incorrect == 0) unlock(next.playerId,"Perfect Ten",now)
            if (boss && won) unlock(next.playerId,"Boss Defeated",now)
            if (next.config.adventureNode != null && won) unlock(next.playerId,"Phonics Explorer",now)
            dao.add(HistoryRow(next.id,next.playerId,next.config.mode.name,next.config.challenge.name,next.score,
                next.correct,next.answers.size,next.elapsedMs,now,next.stars,next.config.adventureNode,rating))
        }
        credit(player,old,next)
        write(old,next)
        return next
    }

    suspend fun reset(id: String) = db.withTransaction {
        val player = requireNotNull(dao.player(id))
        dao.clearGame(id); dao.clearHistory(id); dao.clearAwards(id); dao.clearDays(id); dao.clearMastery(id)
        dao.put(player.copy(xp = 0,stars = 0,ink = 0,background = 0,accessory = 0,border = 0))
    }
}
