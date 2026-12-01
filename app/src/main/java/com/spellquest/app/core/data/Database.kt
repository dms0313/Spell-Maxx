package com.spellquest.app.core.data

import android.content.Context
import androidx.room.*
import com.spellquest.app.core.game.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "players")
internal data class PlayerRow(@PrimaryKey val id: String, val name: String, val avatar: Int, val grade: Int,
    val leftHanded: Boolean, val xp: Int, val stars: Int, val dailyGoal: Int,
    val ink: Int, val background: Int, val accessory: Int, val border: Int) {
    fun model() = Player(id,name,avatar,grade,leftHanded,xp,stars,dailyGoal,ink,background,accessory,border)
}
internal fun Player.row() = PlayerRow(id,name,avatar,grade,leftHanded,xp,stars,dailyGoal,ink,background,accessory,border)

@Entity(tableName = "active_games", primaryKeys = ["playerId"],
    foreignKeys = [ForeignKey(entity = PlayerRow::class,parentColumns = ["id"],childColumns = ["playerId"],onDelete = ForeignKey.CASCADE)])
internal data class ActiveRow(val playerId: String,val id: String,val queue: String,val snapshot: String,
    val draft: String,val elapsedMs: Long,val remainingMs: Long,val questionMs: Long)

@Entity(tableName = "mastery", primaryKeys = ["playerId","wordId"],
    foreignKeys = [ForeignKey(entity = PlayerRow::class,parentColumns = ["id"],childColumns = ["playerId"],onDelete = ForeignKey.CASCADE)])
internal data class MasteryRow(val playerId: String,val wordId: String,val spelling: String,val grade: Int,
    val category: String,val presented: Int,val correct: Int,val incorrect: Int,val firstCorrect: Int,
    val hints: Int,val consecutive: Int,val points: Int,val lastAt: Long,val dueAt: Long) {
    fun model() = Mastery(wordId,spelling,grade,category,presented,correct,incorrect,firstCorrect,hints,consecutive,points,lastAt,dueAt)
}
internal fun Mastery.row(playerId: String) = MasteryRow(playerId,wordId,spelling,grade,category,presented,correct,incorrect,firstCorrect,hints,consecutive,points,lastAt,dueAt)

@Entity(tableName = "word_lists", primaryKeys = ["playerId","id"],
    foreignKeys = [ForeignKey(entity = PlayerRow::class,parentColumns = ["id"],childColumns = ["playerId"],onDelete = ForeignKey.CASCADE)])
internal data class ListRow(val playerId: String,val id: String,val name: String,val contents: String,val favorite: Boolean) {
    fun model() = WordList(id,name,Codec.words(contents),favorite)
}

@Entity(tableName = "sessions", indices = [Index("playerId")],
    foreignKeys = [ForeignKey(entity = PlayerRow::class,parentColumns = ["id"],childColumns = ["playerId"],onDelete = ForeignKey.CASCADE)])
internal data class HistoryRow(@PrimaryKey val id: String,val playerId: String,val mode: String,val challenge: String,
    val score: Int,val correct: Int,val total: Int,val elapsedMs: Long,val finishedAt: Long,val stars: Int,val adventureNode: Int?,val rating: Int) {
    fun model() = SessionSummary(id,Mode.valueOf(mode),Challenge.valueOf(challenge),score,correct,total,elapsedMs,finishedAt,stars,adventureNode)
}

@Entity(tableName = "achievements", primaryKeys = ["playerId","name"],
    foreignKeys = [ForeignKey(entity = PlayerRow::class,parentColumns = ["id"],childColumns = ["playerId"],onDelete = ForeignKey.CASCADE)])
internal data class AwardRow(val playerId: String,val name: String,val earnedAt: Long)

@Entity(tableName = "daily_activity", primaryKeys = ["playerId","day"],
    foreignKeys = [ForeignKey(entity = PlayerRow::class,parentColumns = ["id"],childColumns = ["playerId"],onDelete = ForeignKey.CASCADE)])
internal data class DailyRow(val playerId: String,val day: String,val words: Int,val goalEarned: Boolean)

@Dao
internal interface GameDao {
    @Query("SELECT * FROM players ORDER BY rowid") fun players(): Flow<List<PlayerRow>>
    @Query("SELECT * FROM players WHERE id=:id") suspend fun player(id: String): PlayerRow?
    @Upsert suspend fun put(row: PlayerRow)
    @Query("DELETE FROM players WHERE id=:id") suspend fun deletePlayer(id: String)
    @Query("SELECT * FROM active_games WHERE playerId=:id") suspend fun active(id: String): ActiveRow?
    @Upsert suspend fun put(row: ActiveRow)
    @Query("UPDATE active_games SET draft=:draft WHERE playerId=:player AND id=:session")
    suspend fun draft(player: String,session: String,draft: String)
    @Query("UPDATE active_games SET elapsedMs=:elapsed,remainingMs=:remaining,questionMs=:question WHERE playerId=:player AND id=:session")
    suspend fun clock(player: String,session: String,elapsed: Long,remaining: Long,question: Long)
    @Query("UPDATE active_games SET snapshot=:snapshot,draft=:draft,elapsedMs=:elapsed,remainingMs=:remaining,questionMs=:question WHERE playerId=:player AND id=:session")
    suspend fun snapshot(player: String,session: String,snapshot: String,draft: String,elapsed: Long,remaining: Long,question: Long)
    @Query("SELECT * FROM mastery WHERE playerId=:id ORDER BY lastAt DESC") fun mastery(id: String): Flow<List<MasteryRow>>
    @Query("SELECT * FROM mastery WHERE playerId=:id AND wordId=:word") suspend fun mastery(id: String,word: String): MasteryRow?
    @Upsert suspend fun put(row: MasteryRow)
    @Query("SELECT * FROM word_lists WHERE playerId=:id ORDER BY favorite DESC,name COLLATE NOCASE") fun lists(id: String): Flow<List<ListRow>>
    @Query("SELECT * FROM word_lists WHERE playerId=:player AND id=:id") suspend fun list(player: String,id: String): ListRow?
    @Upsert suspend fun put(row: ListRow)
    @Query("DELETE FROM word_lists WHERE playerId=:player AND id=:id") suspend fun deleteList(player: String,id: String)
    @Query("SELECT * FROM sessions WHERE playerId=:id ORDER BY finishedAt DESC") fun history(id: String): Flow<List<HistoryRow>>
    @Insert suspend fun add(row: HistoryRow)
    @Query("SELECT name FROM achievements WHERE playerId=:id ORDER BY earnedAt DESC,rowid DESC") fun awards(id: String): Flow<List<String>>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun unlock(row: AwardRow): Long
    @Query("SELECT * FROM daily_activity WHERE playerId=:id ORDER BY day DESC") fun days(id: String): Flow<List<DailyRow>>
    @Query("SELECT * FROM daily_activity WHERE playerId=:id AND day=:day") suspend fun day(id: String,day: String): DailyRow?
    @Upsert suspend fun put(row: DailyRow)
    @Query("DELETE FROM mastery WHERE playerId=:id") suspend fun clearMastery(id: String)
    @Query("DELETE FROM sessions WHERE playerId=:id") suspend fun clearHistory(id: String)
    @Query("DELETE FROM achievements WHERE playerId=:id") suspend fun clearAwards(id: String)
    @Query("DELETE FROM daily_activity WHERE playerId=:id") suspend fun clearDays(id: String)
    @Query("DELETE FROM active_games WHERE playerId=:id") suspend fun clearGame(id: String)
}

@Database(entities = [PlayerRow::class,ActiveRow::class,MasteryRow::class,ListRow::class,
    HistoryRow::class,AwardRow::class,DailyRow::class],version = 1,exportSchema = true)
internal abstract class QuestDatabase : RoomDatabase() {
    abstract fun game(): GameDao
    companion object {
        @Volatile private var instance: QuestDatabase? = null
        fun open(context: Context): QuestDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, QuestDatabase::class.java,"spellquest.db")
                .build().also { instance = it }
        }
    }
}
