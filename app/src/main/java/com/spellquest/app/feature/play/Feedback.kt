package com.spellquest.app.feature.play

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.spellquest.app.core.game.GameState
import com.spellquest.app.core.game.Phase
import com.spellquest.app.design.*
import kotlinx.coroutines.delay

@Composable
internal fun ForestGuardian(modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) { Mascot(Modifier.size(70.dp)) }
}

@Composable
internal fun AnswerFeedback(state: GameState, reducedMotion: Boolean, advance: () -> Unit) {
    LaunchedEffect(state.id, state.index, state.phase) {
        delay(if (reducedMotion) 600 else 1200)
        advance()
    }
    val correct = state.phase == Phase.CORRECT
    Box(
        Modifier.fillMaxSize().background(
            (if (correct) Moss else Color(0xFFBB765D)).copy(alpha = .94f)
        ),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Mascot(Modifier.size(110.dp))
            Spacer(Modifier.height(12.dp))
            Title(if (correct) "Amazing!" else "Nice try!", 36, Color.White)
            if (correct) Note("+${state.gained} points", Color.White)
            else Note("You wrote ${state.lastAnswer}", Color.White)
            Spacer(Modifier.height(20.dp))
            TextButton(onClick = advance) { Text("Continue", color = Color.White) }
        }
    }
}

@Composable
internal fun Confirmation(
    choices: List<String>,
    onRetry: () -> Unit,
    onSubmit: (String) -> Unit,
) {
    var answer by remember(choices) { mutableStateOf(choices.firstOrNull().orEmpty()) }
    AlertDialog(
        onDismissRequest = onRetry,
        title = { Text("Is this what you wrote?") },
        text = {
            Column {
                OutlinedTextField(answer, { answer = it }, label = { Text("Recognized spelling") })
                choices.drop(1).take(3).forEach { candidate ->
                    TextButton(onClick = { answer = candidate }) { Text(candidate) }
                }
            }
        },
        confirmButton = { TextButton(onClick = { if (answer.isNotBlank()) onSubmit(answer) }) { Text("Use this spelling") } },
        dismissButton = { TextButton(onClick = onRetry) { Text("Try writing again") } },
    )
}
