package com.spellquest.app.core.data

import com.spellquest.app.core.game.*
import org.json.JSONArray
import org.json.JSONObject

internal object Codec {
    private fun obj(vararg pairs: Pair<String, Any?>) = JSONObject().apply {
        pairs.forEach { (key, value) -> if (value != null) put(key,value) }
    }
    private fun JSONObject.optional(key: String) = if (isNull(key)) null else getString(key)
    private inline fun <reified T: Enum<T>> JSONObject.enum(key: String, default: T) =
        enumValues<T>().firstOrNull { it.name == optString(key) } ?: default
    private fun <T> JSONArray.mapObjects(convert: (JSONObject) -> T) =
        (0 until length()).map { convert(getJSONObject(it)) }
    private fun JSONArray?.strings() = this?.let { (0 until length()).map(::getString) }.orEmpty()
    private fun JSONObject.float(key: String, default: Float) = optDouble(key,default.toDouble()).toFloat()

    fun word(w: Word) = obj("id" to w.id, "s" to w.spelling, "g" to w.grade, "d" to w.difficulty,
        "cat" to w.category, "def" to w.definition, "ex" to w.sentence, "tags" to JSONArray(w.tags), "audio" to w.recording)
    fun word(j: JSONObject) = Word(j.getString("id"), j.getString("s"), j.optInt("g"), j.optInt("d",1),
        j.optString("cat","Custom"), j.optString("def"), j.optString("ex"), j.optJSONArray("tags").strings(), j.optional("audio"))
    fun words(words: List<Word>) = JSONArray(words.map(::word)).toString()
    fun words(raw: String) = JSONArray(raw).mapObjects(::word)

    fun config(c: GameConfig) = obj("mode" to c.mode.name,"challenge" to c.challenge.name,
        "grade" to c.grade,"count" to c.count,"left" to c.leftHanded,"input" to c.input.name,
        "category" to c.category,"adaptive" to c.adaptive,"case" to c.letterCase.name,
        "rate" to c.speechRate.toDouble(),"timed" to c.timed,"hints" to c.hints,"pace" to c.pace.name,
        "missed" to c.missedOnly,"list" to c.listId,"node" to c.adventureNode)
    fun config(j: JSONObject) = GameConfig(j.enum("mode",Mode.PRACTICE), j.enum("challenge",Challenge.RUSH),
        j.optInt("grade"),j.optInt("count",10),j.optBoolean("left"),j.enum("input",InputMode.AUTO),
        j.optString("category"),j.optBoolean("adaptive",true),j.enum("case",LetterCase.ANY),
        j.float("rate",1f),j.optBoolean("timed"),j.optBoolean("hints",true),j.enum("pace",Pace.STANDARD),
        j.optBoolean("missed"),j.optional("list"),if (j.has("node")) j.getInt("node") else null)

    // Queues and recognition drafts live separately so a stylus lift never rewrites the question bank.
    fun snapshot(s: GameState) = obj("config" to config(s.config), "i" to s.index, "phase" to s.phase.name,
        "before" to s.beforePause.name,"score" to s.score,"stars" to s.stars,"xp" to s.xp,
        "combo" to s.combo,"hearts" to s.hearts,"boss" to s.bossHealth,"hints" to s.hintCount,
        "tries" to s.attempts,"last" to s.lastAnswer,"gained" to s.gained,"level" to s.startingLevel,
        "prev" to s.previousAccuracy,"start" to s.startedAt,"end" to s.finishedAt,
        "answers" to JSONArray(s.answers.map { obj("word" to it.word.id,"a" to it.answer,
            "c" to it.correct,"n" to it.attempts) })).toString()

    fun state(row: ActiveRow): GameState {
        val j = JSONObject(row.snapshot)
        val queue = words(row.queue)
        val bank = queue.associateBy { it.id }
        return GameState(row.id,row.playerId,config(j.getJSONObject("config")),queue,
            index = j.getInt("i"),phase = j.enum("phase",Phase.INPUT),beforePause = j.enum("before",Phase.INPUT),
            score = j.optInt("score"),stars = j.optInt("stars"),xp = j.optInt("xp"),combo = j.optInt("combo"),
            hearts = j.optInt("hearts",3),bossHealth = j.optInt("boss",5),remainingMs = row.remainingMs,
            elapsedMs = row.elapsedMs,questionMs = row.questionMs,hintCount = j.optInt("hints"),
            attempts = j.optInt("tries"),lastAnswer = j.optString("last"),gained = j.optInt("gained"),
            draft = row.draft,answers = j.getJSONArray("answers").mapObjects {
                AnswerRecord(bank.getValue(it.getString("word")),it.getString("a"),it.getBoolean("c"),it.getInt("n")) },
            startingLevel = j.optInt("level",1),previousAccuracy = if (j.has("prev")) j.getInt("prev") else null,
            startedAt = j.getLong("start"),finishedAt = j.optLong("end"))
    }

    fun settings(s: Settings) = obj("theme" to s.theme,"contrast" to s.highContrast,"motion" to s.reducedMotion,
        "text" to s.textScale.toDouble(),"font" to s.dyslexiaFont,"stroke" to s.strokeWidth.toDouble(),
        "lines" to s.guidelines,"dots" to s.dottedLine,"stylus" to s.stylusOnly,"boxes" to s.letterBoxes,
        "confirm" to s.confirmInk,"auto" to s.autoSpeak,"speech" to s.speechVolume.toDouble(),
        "effects" to s.effectsVolume.toDouble(),"music" to s.musicVolume.toDouble(),"pitch" to s.pitch.toDouble(),
        "voice" to s.voice,"cheer" to s.encouragement,"record" to s.recordingEnabled,
        "muted" to JSONArray(s.mutedEffects.toList())).toString()
    fun settings(raw: String): Settings {
        val j = JSONObject(raw)
        return Settings(j.optString("theme","System"),j.optBoolean("contrast"),j.optBoolean("motion"),
            j.float("text",1f),j.optBoolean("font"),j.float("stroke",4f),j.optBoolean("lines",true),
            j.optBoolean("dots",true),j.optBoolean("stylus"),j.optBoolean("boxes"),j.optBoolean("confirm",true),
            j.optBoolean("auto",true),j.float("speech",1f),j.float("effects",.7f),j.float("music",0f),
            j.float("pitch",1f),j.optString("voice"),j.optBoolean("cheer"),j.optBoolean("record"),
            j.optJSONArray("muted").strings().toSet())
    }
}
