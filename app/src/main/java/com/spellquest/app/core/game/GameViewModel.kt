package com.spellquest.app.core.game

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.spellquest.app.core.data.*
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@OptIn(ExperimentalCoroutinesApi::class)
class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = GameStore(QuestDatabase.open(application))
    private val prefs = Preferences(application)
    private val selected = MutableStateFlow<String?>(null)
    private val lock = Mutex()
    private val active = MutableStateFlow<GameState?>(null)
    private val configuration = MutableStateFlow(GameConfig())
    private val feedback = MutableStateFlow<String?>(null)
    private val initialized = MutableStateFlow(false)
    private var lastTick = SystemClock.elapsedRealtime()
    private val bank = MutableStateFlow(emptyList<Word>())
    val game = active.asStateFlow()
    val words = bank.asStateFlow()
    val ready = initialized.asStateFlow()
    val lastConfig = configuration.asStateFlow()
    val message = feedback.asStateFlow()
    val profiles = repo.profiles.stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
    val player = combine(selected,profiles) { id,players -> players.firstOrNull { it.id == id } }
        .stateIn(viewModelScope,SharingStarted.Eagerly,null)
    val lists = selected.flatMapLatest { id -> if (id == null) flowOf(emptyList()) else repo.lists(id) }
        .flowOn(Dispatchers.Default).stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
    val stats = selected.flatMapLatest { id -> if (id == null) flowOf(PlayerStats()) else repo.stats(id) }
        .stateIn(viewModelScope,SharingStarted.Eagerly,PlayerStats())
    val settings = prefs.settings.stateIn(viewModelScope,SharingStarted.Eagerly,Settings())

    init {
        command {
            try {
                val people = repo.profiles.first()
                switch(people.firstOrNull { it.id == prefs.player() } ?: people.firstOrNull())
                val library = withContext(Dispatchers.IO) {
                    application.assets.open("words.tsv").bufferedReader(Charsets.UTF_8).useLines { rows ->
                        rows.drop(1).filter { it.isNotBlank() }.map { row ->
                            val f = row.split('\t')
                            Word(f[0],f[1],f[2].toInt(),f[3].toInt(),f[4],f[5],f[6],f[7].split(',').filter(String::isNotBlank))
                        }.toList()
                    }
                }
                bank.value = library
            } finally { initialized.value = true }
        }
        viewModelScope.launch {
            while (true) {
                delay(250)
                lock.withLock {
                    val old = active.value ?: return@withLock
                    try { tick(old) } catch (cancel: CancellationException) { throw cancel }
                    catch (e: Exception) { feedback.value = e.localizedMessage }
                }
            }
        }
    }

    private fun command(block: suspend () -> Unit) {
        viewModelScope.launch {
            lock.withLock {
                try { block() } catch (cancel: CancellationException) { throw cancel }
                catch (e: Exception) { feedback.value = e.localizedMessage ?: "Please try again." }
            }
        }
    }
    fun clearMessage() { feedback.value = null }

    private suspend fun switch(next: Player?) {
        val id = next?.id
        selected.value = id
        active.value = null
        configuration.value = if (id == null) GameConfig() else
            prefs.config(id) ?: GameConfig(grade = next.grade,leftHanded = next.leftHanded)
        if (id != null) active.value = repo.restore(id)
        prefs.select(id)
        lastTick = SystemClock.elapsedRealtime()
    }
    fun selectProfile(id: String) = command {
        if (id != selected.value) {
            active.value?.let { pauseInside(it) }
            switch(requireNotNull(repo.dao.player(id)).model())
        }
    }
    fun createProfile(name: String,avatar: Int,grade: Int,leftHanded: Boolean = false) = command {
        require(name.isNotBlank()) { "Enter a nickname." }
        val next = Player(UUID.randomUUID().toString(),name.trim().take(36),avatar,grade.coerceIn(0,5),leftHanded)
        active.value?.let { pauseInside(it) }
        repo.dao.put(next.row())
        switch(next)
    }
    fun updatePlayer(value: Player) = command {
        require(value.name.isNotBlank()) { "Enter a nickname." }
        val old = requireNotNull(repo.dao.player(value.id))
        val updated = value.copy(name = value.name.trim().take(36),grade = value.grade.coerceIn(0,5),
            dailyGoal = value.dailyGoal.coerceIn(1,200),xp = old.xp,stars = old.stars)
        repo.dao.put(updated.row())
        if (value.id == selected.value && (old.grade != updated.grade || old.leftHanded != updated.leftHanded)) {
            configuration.value = configuration.value.copy(grade = updated.grade,leftHanded = updated.leftHanded)
            prefs.config(value.id,configuration.value)
        }
    }
    fun deleteProfile(id: String) = command {
        val remaining = repo.profiles.first().filter { it.id != id }
        repo.dao.deletePlayer(id)
        prefs.forget(id)
        if (id == selected.value) switch(remaining.firstOrNull())
    }
    fun resetProgress() = command {
        val id = selected.value ?: return@command
        repo.reset(id)
        active.value = null
    }
    fun updateSettings(value: Settings) = command { prefs.save(value) }
    fun rememberConfig(value: GameConfig) = command {
        val id = selected.value ?: return@command
        prefs.config(id,value)
        configuration.value = value
    }
    fun start(config: GameConfig,onStarted: () -> Unit = {}) = command { startInside(config); onStarted() }
    fun quickPlay(onStarted: () -> Unit = {}) = command { startInside(configuration.value); onStarted() }
    fun practiceMissed(onStarted: () -> Unit = {}) = command {
        val previous = requireNotNull(active.value)
        require(previous.missed.isNotEmpty()) { "There are no missed words in this session." }
        startInside(previous.config.copy(mode = Mode.PRACTICE,count = previous.missed.size,hints = true,
            timed = false,missedOnly = false,adventureNode = null),previous.missed)
        onStarted()
    }
    private suspend fun startInside(config: GameConfig,missed: List<Word>? = null) {
        val id = requireNotNull(selected.value) { "Choose a player first." }
        val safe = config.copy(grade = config.grade.coerceIn(0,5),count = config.count.coerceIn(1,200))
        val next = repo.start(id,safe,bank.value,missed)
        active.value = next
        configuration.value = safe
        lastTick = SystemClock.elapsedRealtime()
        prefs.config(id,safe)
    }

    private suspend fun tick(source: GameState): GameState {
        val now = SystemClock.elapsedRealtime()
        val delta = (now - lastTick).coerceAtLeast(0L)
        lastTick = now
        if (source.phase != Phase.INPUT || delta == 0L) return source
        val remaining = if (source.config.isTimed) (source.remainingMs - delta).coerceAtLeast(0) else 0L
        val next = source.copy(remainingMs = remaining,elapsedMs = source.elapsedMs + delta,questionMs = source.questionMs + delta)
        active.value = when {
            next.config.isTimed && remaining == 0L -> repo.finish(next,System.currentTimeMillis())
            else -> {
                if (source.elapsedMs / 2000 != next.elapsedMs / 2000)
                    repo.dao.clock(source.playerId,source.id,next.elapsedMs,next.remainingMs,next.questionMs)
                next
            }
        }
        return requireNotNull(active.value)
    }

    // Queue intents per question. Capturing the attempt prevents a buffered second tap from
    // becoming a new attempt after feedback or from submitting on the following question.
    private fun action(change: suspend (GameState) -> GameState) {
        val issued = active.value ?: return
        command {
            val current = active.value ?: return@command
            if (issued.id != current.id || issued.index != current.index || issued.attempts != current.attempts) return@command
            val before = tick(current)
            active.value = change(before)
            lastTick = SystemClock.elapsedRealtime()
        }
    }
    fun beginRecognition() = action { if (it.phase == Phase.INPUT) repo.phase(it,it.copy(phase = Phase.RECOGNIZING)) else it }
    fun confirmRecognition() = action { if (it.phase == Phase.RECOGNIZING) repo.phase(it,it.copy(phase = Phase.CONFIRMING)) else it }
    fun cancelRecognition() = action { if (it.phase in setOf(Phase.CONFIRMING,Phase.RECOGNIZING)) repo.phase(it,it.copy(phase = Phase.INPUT)) else it }
    fun submit(answer: String) = action { repo.submit(it,answer.take(256),System.currentTimeMillis()) }
    fun hint() = action(repo::hint)
    fun advance() = action { repo.advance(it,System.currentTimeMillis()) }
    fun finish() = action { repo.finish(it,System.currentTimeMillis()) }
    private suspend fun pauseInside(s: GameState): GameState {
        if (s.phase == Phase.PAUSED || s.phase == Phase.COMPLETED) return s
        val before = if (s.phase in setOf(Phase.RECOGNIZING,Phase.CONFIRMING)) Phase.INPUT else s.phase
        return repo.phase(s,s.copy(phase = Phase.PAUSED,beforePause = before))
    }
    fun pause() = action(::pauseInside)
    fun resume() = action { if (it.phase == Phase.PAUSED) repo.phase(it,it.copy(phase = it.beforePause)) else it }

    fun saveDraft(value: String) {
        val s = active.value ?: return
        saveDraft(s.id,s.index,value)
    }
    fun saveDraft(sessionId: String,index: Int,value: String) = command {
        val s = active.value ?: return@command
        if (s.id != sessionId || s.index != index || s.phase == Phase.COMPLETED || s.draft == value) return@command
        repo.dao.draft(s.playerId,s.id,value)
        active.value = s.copy(draft = value)
    }

    fun saveList(value: WordList,onSaved: () -> Unit = {}) = command {
        val id = requireNotNull(selected.value)
        require(value.name.isNotBlank() && value.words.isNotEmpty()) { "Enter a list name and at least one spelling word." }
        val listId = value.id.ifBlank { UUID.randomUUID().toString() }
        val words = value.words.distinctBy { Scoring.normalize(it.spelling) }.map {
            require(it.spelling.isNotBlank() && it.spelling.length <= 80) { "Each spelling entry needs a word of up to 80 characters." }
            it.copy(id = it.id.ifBlank { UUID.randomUUID().toString() },spelling = it.spelling.trim())
        }
        repo.dao.put(ListRow(id,listId,value.name.trim().take(80),Codec.words(words),value.favorite))
        onSaved()
    }
    fun duplicateList(id: String) = command {
        val owner = requireNotNull(selected.value)
        val old = requireNotNull(repo.dao.list(owner,id))
        repo.dao.put(old.copy(id = UUID.randomUUID().toString(),name = old.name + " (copy)"))
    }
    fun deleteList(id: String) = command { selected.value?.let { repo.dao.deleteList(it,id) } }
    fun toggleFavorite(id: String) = command {
        val row = requireNotNull(repo.dao.list(requireNotNull(selected.value),id))
        repo.dao.put(row.copy(favorite = !row.favorite))
    }
    fun exportCsv(): String = ProgressExport.csv(stats.value)
}
