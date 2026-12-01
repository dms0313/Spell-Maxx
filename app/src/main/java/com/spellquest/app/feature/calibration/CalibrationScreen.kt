package com.spellquest.app.feature.calibration

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.spellquest.app.core.game.Settings
import com.spellquest.app.core.recognition.*
import com.spellquest.app.design.*
import com.spellquest.app.feature.play.InkEditor
import com.spellquest.app.feature.play.InkPad
import kotlinx.coroutines.launch

@Composable
internal fun rememberReader(): HandwritingRecognitionManager {
    val reader = remember { HandwritingRecognitionManager() }
    DisposableEffect(reader) { onDispose { reader.close() } }
    LaunchedEffect(reader) { reader.check() }
    return reader
}

@Composable
fun ModelSetupScreen(onContinue: () -> Unit) {
    BackHandler(onBack = onContinue)
    val reader = rememberReader()
    val state by reader.status.collectAsState()
    val scope = rememberCoroutineScope()
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Mascot(Modifier.size(90.dp))
            Label("Expedition equipment")
            Title("Pack your handwriting kit", 35)
            Note("Download the English handwriting model once, then write and play offline. Your strokes stay on this device.")
            ModelStatusPanel(state) { scope.launch { reader.download() } }
            Action(if (state == ModelStatus.READY) "Continue" else "Continue with keyboard", onContinue)
        }
    }
}

@Composable
internal fun ModelStatusPanel(status: ModelStatus, download: () -> Unit) {
    Panel(Modifier.fillMaxWidth()) {
        Text(when (status) {
            ModelStatus.READY -> "English handwriting is ready"
            ModelStatus.CHECKING -> "Checking for handwriting data…"
            ModelStatus.DOWNLOADING -> "Downloading English handwriting…"
            ModelStatus.MISSING -> "English handwriting · about 20 MB"
            ModelStatus.UNAVAILABLE -> "Handwriting download unavailable"
        }, style = MaterialTheme.typography.titleMedium)
        when (status) {
            ModelStatus.DOWNLOADING, ModelStatus.CHECKING -> LinearProgressIndicator(Modifier.fillMaxWidth())
            ModelStatus.MISSING, ModelStatus.UNAVAILABLE -> {
                if (status == ModelStatus.UNAVAILABLE) Note("Check your connection and available storage, then try again.")
                OutlinedButton(onClick = download) { Text(if (status == ModelStatus.MISSING) "Download handwriting" else "Retry download") }
            }
            ModelStatus.READY -> Note("Ready for offline writing.")
        }
    }
}

@Composable
fun CalibrationScreen(onBack: () -> Unit, settings: Settings = Settings(), onSettings: (Settings) -> Unit = {}) {
    BackHandler(onBack = onBack)
    val reader = rememberReader()
    val status by reader.status.collectAsState()
    val scope = rememberCoroutineScope()
    var current by remember(settings) { mutableStateOf(settings) }
    fun update(next: Settings) { current = next; onSettings(next) }
    val editor = remember { InkEditor(InkDocument(cells = current.letterBoxes)) {} }
    var result by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    Page("Handwriting studio", "Try writing in your usual style. You can change the tools until writing feels comfortable.", onBack) {
        if (status != ModelStatus.READY) ModelStatusPanel(status) { scope.launch { reader.download() } }
        Panel {
            Label(if (editor.document.cells) "Try one letter" else "Try any word")
            InkPad(editor, current, false, Modifier.fillMaxWidth().height(190.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Action(if (busy) "Reading…" else "Read my writing", {
                    val sample = editor.document
                    busy = true
                    scope.launch {
                        result = when (val reading = reader.read(sample)) {
                            is Reading.Candidates -> "I read “${reading.values.first()}”."
                            is Reading.Retry -> reading.reason
                        }
                        busy = false
                    }
                }, "practice", enabled = editor.document.hasInk && status == ModelStatus.READY && !busy)
                TextButton(onClick = { editor.clear(); result = "" }) { Text("Clear") }
            }
            if (result.isNotBlank()) Note(result)
        }
        Panel {
            Label("Writing tools")
            Text("Stroke width · ${current.strokeWidth.toInt()}")
            Slider(value = current.strokeWidth, onValueChange = { update(current.copy(strokeWidth = it)) }, valueRange = 1f..12f)
            Toggle("Writing guidelines", current.guidelines) { update(current.copy(guidelines = it)) }
            Toggle("Dotted middle line", current.dottedLine) { update(current.copy(dottedLine = it)) }
            Toggle("Stylus only", current.stylusOnly) { update(current.copy(stylusOnly = it)) }
            Toggle("One letter per cell", current.letterBoxes) {
                update(current.copy(letterBoxes = it)); editor.set(InkDocument(cells = it)); result = ""
            }
            Toggle("Confirm recognized words", current.confirmInk) { update(current.copy(confirmInk = it)) }
        }
    }
}

