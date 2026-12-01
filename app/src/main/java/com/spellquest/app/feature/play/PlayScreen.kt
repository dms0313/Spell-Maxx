package com.spellquest.app.feature.play

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.spellquest.app.core.audio.*
import com.spellquest.app.core.game.*
import com.spellquest.app.core.recognition.*
import com.spellquest.app.design.*
import com.spellquest.app.feature.calibration.rememberReader
import kotlinx.coroutines.launch

@Composable
fun PlayScreen(vm: GameViewModel, onExit: () -> Unit, onComplete: () -> Unit) {
    val game by vm.game.collectAsState()
    val settings by vm.settings.collectAsState()
    val player by vm.player.collectAsState()
    val state = game ?: return
    val audio = rememberQuestAudio()
    val voice by audio.voiceStatus.collectAsState()
    val reader = rememberReader()
    val model by reader.status.collectAsState()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val lastPhase by rememberUpdatedState(state.phase)
    DisposableEffect(lifecycle, vm, audio) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                audio.music(0f)
                audio.stopForeground()
                if (lastPhase != Phase.COMPLETED && lastPhase != Phase.PAUSED) vm.pause()
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(state.phase, settings.musicVolume) {
        audio.music(if (state.phase == Phase.INPUT) settings.musicVolume else 0f)
        if (state.phase == Phase.PAUSED) audio.stopForeground()
        if (state.phase == Phase.COMPLETED) onComplete()
    }
    BackHandler { if (state.phase == Phase.PAUSED) vm.resume() else vm.pause() }
    key(state.id, state.index) {
        val editor = remember {
            InkEditor(DraftCodec.decode(state.draft) ?: InkDocument(cells = settings.letterBoxes,
                keyboard = state.config.input == InputMode.KEYBOARD)) { next ->
                vm.saveDraft(state.id, state.index, DraftCodec.encode(next))
            }
        }
        val scope = rememberCoroutineScope()
        val keyboard = LocalSoftwareKeyboardController.current
        var error by rememberSaveable { mutableStateOf("") }
        var choices by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
        var reading by remember { mutableStateOf(false) }
        var helpful by rememberSaveable { mutableStateOf("") }
        var autoPlayed by rememberSaveable { mutableStateOf(false) }
        var tracing by rememberSaveable { mutableStateOf(false) }
        var recovery by remember { mutableStateOf(false) }
        fun pronounce(slow: Boolean) {
            val ok = audio.speak(state.word.spelling, settings,
                state.config.speechRate * if (slow) .70f else 1f, state.word.recording)
            if (!ok && settings.speechVolume > 0f) recovery = true
            if (settings.speechVolume <= 0f) helpful = "Speech is muted. You can read a sentence clue."
        }
        LaunchedEffect(voice, state.phase, settings.autoSpeak) {
            if (!autoPlayed && state.phase == Phase.INPUT && settings.autoSpeak &&
                (voice != VoiceStatus.STARTING || state.word.recording != null)) {
                autoPlayed = true
                if (settings.speechVolume > 0f && (voice == VoiceStatus.READY || state.word.recording != null))
                    pronounce(false)
            }
        }
        LaunchedEffect(state.remainingMs / 1000) {
            if (state.phase == Phase.INPUT && state.config.isTimed && state.remainingMs in 1..3100L)
                audio.effect(Cue.COUNTDOWN, settings)
        }
        LaunchedEffect(state.phase) {
            if (state.phase == Phase.CORRECT || state.phase == Phase.INCORRECT) {
                keyboard?.hide()
                val success = state.phase == Phase.CORRECT
                val cue = when { !success -> Cue.INCORRECT; state.combo in listOf(3,5,10,15) -> Cue.COMBO; else -> Cue.CORRECT }
                audio.effect(cue, settings) {
                    if (settings.encouragement) audio.speak(if (success) "Great spelling!" else "Nice try!", settings, 1f)
                }
            }
            if (state.phase == Phase.CONFIRMING && choices.isEmpty()) vm.cancelRecognition()
        }
        fun submit() {
            if (state.phase != Phase.INPUT || reading) return
            error = ""
            val input = editor.document
            if (input.keyboard) {
                if (input.typed.isNotBlank()) { keyboard?.hide(); vm.submit(input.typed) }
                return
            }
            reading = true
            vm.beginRecognition()
            scope.launch {
                try {
                    when (val result = reader.read(input)) {
                        is Reading.Retry -> { error = result.reason; vm.cancelRecognition() }
                        is Reading.Candidates -> {
                            choices = ArrayList(result.values)
                            if (settings.confirmInk || result.ambiguous) vm.confirmRecognition()
                            else vm.submit(result.values.first())
                        }
                    }
                } finally { reading = false }
            }
        }
        fun clue(type: String) {
            val w = state.word
            val raw = if (type == "Definition") w.definition else w.sentence
            if (raw.isBlank()) { helpful = "This custom word has no ${type.lowercase()} yet."; return }
            helpful = raw.replace(Regex(Regex.escape(w.spelling), RegexOption.IGNORE_CASE), "_____")
            if (settings.speechVolume > 0f) audio.speak(raw, settings, state.config.speechRate)
        }
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val wide = maxWidth >= 680.dp || maxWidth >= 530.dp && maxHeight < 470.dp
                val short = maxHeight < 470.dp
                Column(Modifier.fillMaxSize().padding(horizontal = if (wide) 18.dp else 12.dp, vertical = if (short) 3.dp else 10.dp),
                    verticalArrangement = Arrangement.spacedBy(if (short) 3.dp else 9.dp)) {
                    QuestStatus(state, vm::pause, wide, short)
                    if (wide) {
                        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            val prompt: @Composable () -> Unit = {
                                Column(Modifier.width(if (short) 168.dp else 210.dp).verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    PromptPanel(state, settings, voice, false, helpful, ::pronounce, ::clue,
                                        { vm.hint() }, { recovery = true }, { tracing = !tracing; if (tracing) vm.hint() }, tracing)
                                }
                            }
                            if (!state.config.leftHanded) prompt()
                            Box(Modifier.weight(1f).fillMaxHeight()) {
                                WritingWorkspace(state, settings, editor, model, error, tracing,
                                    player?.ink ?: 0, player?.background ?: 0, short,
                                    { scope.launch { reader.download() } }, ::submit)
                            }
                            if (state.config.leftHanded) prompt()
                        }
                    } else {
                        PromptPanel(state, settings, voice, true, helpful, ::pronounce, ::clue,
                            { vm.hint() }, { recovery = true }, { tracing = !tracing; if (tracing) vm.hint() }, tracing)
                        WritingWorkspace(state, settings, editor, model, error, tracing,
                            player?.ink ?: 0, player?.background ?: 0, false,
                            { scope.launch { reader.download() } }, ::submit)
                    }
                }
            }
            if (state.phase == Phase.CORRECT || state.phase == Phase.INCORRECT) {
                AnswerFeedback(state, settings.reducedMotion) {
                    if (state.phase == Phase.INCORRECT && state.config.mode == Mode.PRACTICE) editor.clear()
                    vm.advance()
                }
            }
        }
        if (state.phase == Phase.RECOGNIZING) AlertDialog(onDismissRequest = {}, title = { Text("Reading your writing…") },
            text = { LinearProgressIndicator(Modifier.fillMaxWidth()) }, confirmButton = {})
        if (state.phase == Phase.CONFIRMING && choices.isNotEmpty()) Confirmation(choices, onRetry = {
            choices.clear(); vm.cancelRecognition()
        }, onSubmit = { answer -> vm.submit(answer) })
        if (state.phase == Phase.PAUSED) PauseMenu(vm::resume, onExit, vm::finish)
        if (recovery) AlertDialog(onDismissRequest = { recovery = false }, title = { Text("Pronunciation") }, text = {
            Column { VoiceRecovery { audio.startEngine(); recovery = false } }
        }, confirmButton = { TextButton(onClick = { recovery = false }) { Text("Back to game") } })
    }
}

@Composable
private fun PauseMenu(resume: () -> Unit, exit: () -> Unit, finish: () -> Unit) {
    AlertDialog(onDismissRequest = resume, title = { Title("Take a breather", 26) }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Mascot(Modifier.size(65.dp))
            Note("Your writing and progress are saved.")
            Action("Keep playing", resume, "play")
            OutlinedButton(onClick = exit) { Text("Save and leave") }
            TextButton(onClick = finish) { Text("Finish session now") }
        }
    }, confirmButton = {})
}

