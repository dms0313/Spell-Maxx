package com.spellquest.app.core.audio

import android.content.Intent
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun rememberQuestAudio(): QuestAudio {
    val context = LocalContext.current.applicationContext
    val audio = remember(context) { QuestAudio(context) }
    DisposableEffect(audio) { onDispose { audio.close() } }
    return audio
}

@Composable
fun VoicePicker(selected: String, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    TextButton(onClick = { open = true }) { Text(selected.ifEmpty { "Choose an offline voice" }) }
    if (open) {
        val audio = rememberQuestAudio()
        val voices by audio.voices.collectAsState()
        val availability by audio.voiceStatus.collectAsState()
        AlertDialog(onDismissRequest = { open = false }, title = { Text("Pronunciation voice") }, text = {
            Column(Modifier.heightIn(max = 350.dp).verticalScroll(rememberScrollState())) {
                if (availability == VoiceStatus.STARTING) Text("Checking this device…")
                if (availability == VoiceStatus.MISSING) VoiceRecovery { audio.startEngine() }
                TextButton(onClick = { onSelect(""); open = false }) { Text("Device default") }
                voices.forEach { v -> TextButton(onClick = { onSelect(v.name); open = false }) {
                    Text("${v.locale.displayCountry} · ${v.name}")
                } }
            }
        }, confirmButton = { TextButton(onClick = { open = false }) { Text("Done") } })
    }
}

@Composable
fun VoiceRecovery(onCheck: () -> Unit) {
    val context = LocalContext.current
    var message by remember { mutableStateOf("An offline English voice is needed for pronunciation.") }
    Text(message)
    TextButton(onClick = {
        val launched = runCatching { context.startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)) }.isSuccess
        if (!launched) message = "Open Android settings, search for Text-to-speech, and install English voice data."
    }) { Text("Install voice data") }
    TextButton(onClick = onCheck) { Text("Check again") }
}

