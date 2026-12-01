package com.spellquest.app.feature.play

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spellquest.app.core.audio.VoiceStatus
import com.spellquest.app.core.game.*
import com.spellquest.app.core.recognition.*
import com.spellquest.app.design.*

internal fun modeName(state: GameState) = when (state.config.mode) {
    Mode.PRACTICE -> "Practice trail"
    Mode.QUIZ -> "Spelling quiz"
    Mode.ARCADE -> when (state.config.challenge) {
        Challenge.RUSH -> "Spell rush"
        Challenge.SURVIVAL -> "Survival"
        Challenge.COMBO -> "Combo challenge"
        Challenge.BOSS -> "Boss battle"
        Challenge.ADVENTURE -> "Adventure trail"
    }
}

@Composable
internal fun QuestStatus(state: GameState, pause: () -> Unit, wide: Boolean, short: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(onClick = pause, modifier = Modifier.size(48.dp).semantics { contentDescription = "Pause game" }) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(2) { Spacer(Modifier.size(4.dp,17.dp).background(MaterialTheme.colorScheme.primary,RoundedCornerShape(2.dp))) }
                }
            }
            Column(Modifier.weight(1f)) {
                Text(modeName(state), fontWeight = FontWeight.Bold, fontSize = if (short) 18.sp else 22.sp, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
                Text("Word ${state.index+1} of ${state.total}", color = muted, fontSize = 13.sp)
            }
            if (state.config.isTimed) Text("${(state.remainingMs.coerceAtLeast(0L)+999)/1000}s",fontWeight=FontWeight.Bold)
            if (state.config.mode == Mode.ARCADE && state.config.challenge == Challenge.SURVIVAL)
                Text("♥ ${state.hearts}", Modifier.semantics { contentDescription = "${state.hearts} hearts" }, color=Color(0xffa23c58))
            if (wide || state.combo >= 3) Text("${state.multiplier.toString().removeSuffix(".0")}×", color=muted)
            if (wide) Text("★ ${state.stars}   ·   ${state.xp} XP", color=muted)
            Text("${state.score} pts", fontSize=15.sp, fontWeight=FontWeight.Bold,
                modifier=Modifier.clip(RoundedCornerShape(12.dp)).background(Leaf).padding(horizontal=11.dp,vertical=6.dp),color=Pine)
        }
        LinearProgressIndicator(progress = { state.index.toFloat()/state.total.coerceAtLeast(1) },
            modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape), color = Moss, trackColor = hair)
    }
}

@Composable
internal fun PromptPanel(
    state: GameState, settings: Settings, voice: VoiceStatus, compact: Boolean, helpful: String,
    pronounce: (Boolean)->Unit, clue: (String)->Unit, hint: ()->Unit, recover: ()->Unit,
    toggleTracing: ()->Unit, tracing: Boolean,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val isBoss = state.config.mode == Mode.ARCADE && state.config.challenge == Challenge.BOSS
    var pulses by remember { mutableIntStateOf(0) }
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(pulses) {
        if (pulses > 0 && !settings.reducedMotion) { pulse.animateTo(1.12f,tween(100)); pulse.animateTo(1f,tween(230)) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(19.dp)).background(Pine)
            .padding(if (compact) 10.dp else 14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            if (!compact) {
                if (isBoss) ForestGuardian(Modifier.fillMaxWidth().height(76.dp))
                else Mascot(Modifier.size(69.dp))
                Label(if (isBoss) "Forest guardian" else "Word prompt", Amber)
            }
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                IconButton(onClick={ pulses++; pronounce(false) },modifier=Modifier.size(48.dp).scale(pulse.value)
                    .clip(CircleShape).background(Amber).semantics { contentDescription = "Replay word pronunciation" }) {
                    Glyph("speaker",Pine,23.dp)
                }
                Column(modifier=Modifier.weight(1f)) {
                    Text("Hear the word",fontWeight=FontWeight.Bold,color=Color.White,fontSize=if(compact)18.sp else 16.sp)
                    if (compact && voice == VoiceStatus.MISSING && state.word.recording == null)
                        Text("Voice unavailable",color=Amber,fontSize=12.sp)
                }
                if (compact) TextButton(onClick={expanded=!expanded}) { Text(if(expanded) "Close" else "Tools",color=Color.White) }
            }
            if (isBoss) {
                Text("Guardian energy  ${state.bossHealth} / 5",color=Color.White,fontSize=13.sp)
                LinearProgressIndicator(progress={state.bossHealth/5f},modifier=Modifier.fillMaxWidth(),color=Amber,trackColor=Moss)
            }
        }
        if (!compact || expanded) {
            Column(Modifier.fillMaxWidth().then(if(compact) Modifier.heightIn(max=136.dp).verticalScroll(rememberScrollState()) else Modifier)) {
                PromptTools(compact,state,settings,voice,pronounce,clue,hint,recover,toggleTracing,tracing)
                if (helpful.isNotBlank()) Text(helpful,Modifier.padding(6.dp),fontSize=14.sp,color=muted)
            }
        } else if(helpful.isNotBlank()) Text(helpful,maxLines=2,overflow=TextOverflow.Ellipsis,fontSize=14.sp,color=muted)
        if (state.config.hasHints && state.hintCount > 0) {
            val n = state.hintCount.coerceAtMost(state.word.spelling.length)
            Text("Hint   " + state.word.spelling.take(n) + " ·".repeat((state.word.spelling.length-n).coerceAtMost(32)),
                Modifier.semantics { liveRegion=LiveRegionMode.Polite },fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.primary)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PromptTools(compact: Boolean,state: GameState,settings: Settings,voice: VoiceStatus,
    pronounce:(Boolean)->Unit,clue:(String)->Unit,hint:()->Unit,recover:()->Unit,toggleTracing:()->Unit,tracing:Boolean) {
    val actions = buildList<Pair<String,()->Unit>> {
        add("Say slowly" to { pronounce(true) })
        add("Sentence" to { clue("Sentence") })
        if(state.config.hasHints) {
            add("Definition" to { clue("Definition") })
            add("Letter hint" to hint)
            add((if(tracing) "Hide tracing" else "Trace word") to toggleTracing)
        }
        if(voice==VoiceStatus.MISSING && settings.speechVolume>0f) add("Voice setup" to recover)
    }
    FlowRow(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
        actions.forEach { (name, action) -> TextButton(onClick=action,contentPadding=PaddingValues(horizontal=8.dp)) { Text(name) } }
    }
}

internal val privateKeyboard = KeyboardOptions(keyboardType=KeyboardType.Password,capitalization=KeyboardCapitalization.None,
    autoCorrectEnabled=false)
private val inkColors = listOf(Color(0xff253b46),Color(0xff5d4984),Color(0xff246956),Color(0xff903d58))
private val paperColors = listOf(Color(0xfffffdf5),Color(0xffeff6e9),Color(0xfff6efff),Color(0xfffff1df))

@Composable
internal fun WritingWorkspace(state: GameState,settings: Settings,editor: InkEditor,model: ModelStatus,error:String,
    tracing:Boolean,inkId:Int,backgroundId:Int, short:Boolean,download:()->Unit,submit:()->Unit) {
    val doc=editor.document
    var toolsOpen by remember { mutableStateOf(false) }
    var erasing by rememberSaveable { mutableStateOf(false) }
    var askClear by remember { mutableStateOf(false) }
    val handwritingReady = model==ModelStatus.READY
    val textInput = doc.keyboard
    val handed=state.config.leftHanded
    val align = if(handed) Alignment.Start else Alignment.End
    Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(if(short) 2.dp else 7.dp)) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Label(if(textInput) "Typed answer" else if(doc.cells) "Letter ${doc.current+1}" else "Writing page ${doc.current+1}")
                if(!short) Text(if(textInput) "Type your spelling" else if(erasing) "Erase a stroke" else when(state.config.letterCase) {
                    LetterCase.ANY -> if (doc.cells) "Write one letter" else "Write your answer"
                    LetterCase.UPPER -> "Write in capitals"
                    LetterCase.LOWER -> "Write in lowercase"
                },fontSize=20.sp,fontWeight=FontWeight.Bold)
            }
            TextButton(onClick={ editor.set(doc.copy(keyboard=!textInput),false) }) { Text(if(textInput) "Handwriting" else "Keyboard") }
        }
        if(textInput) {
            OutlinedTextField(doc.typed,{ editor.set(doc.copy(typed=it.take(180)),false) },
                modifier=Modifier.fillMaxWidth().weight(1f).heightIn(min=52.dp),
                placeholder={Text("Your spelling")},singleLine=true,keyboardOptions=privateKeyboard,
                textStyle=MaterialTheme.typography.headlineMedium,shape=RoundedCornerShape(17.dp))
        } else {
            if (!handwritingReady) Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Leaf)
                .padding(horizontal=9.dp),verticalAlignment=Alignment.CenterVertically) {
                Text(when(model){ ModelStatus.DOWNLOADING->"Downloading handwriting…"; ModelStatus.CHECKING->"Checking handwriting…"
                    else->"Handwriting needs a download." },Modifier.weight(1f),fontSize=13.sp,color=Pine)
                if(model==ModelStatus.MISSING || model==ModelStatus.UNAVAILABLE)
                    TextButton(onClick=download) { Text("Download",color=Pine) }
            }
            val trace=if(tracing && state.config.hasHints) {
                val spelling=state.word.spelling.let { if(state.config.letterCase==LetterCase.UPPER) it.uppercase() else it }
                if(doc.cells) spelling.getOrNull(doc.current)?.toString().orEmpty() else spelling
            } else ""
            InkPad(editor,settings,erasing,Modifier.fillMaxWidth().weight(1f),inkColors[inkId.mod(inkColors.size)],
                paperColors[backgroundId.mod(paperColors.size)],trace)
        }
        if(error.isNotEmpty()) Text(error,Modifier.semantics { liveRegion=LiveRegionMode.Polite },color=MaterialTheme.colorScheme.primary,fontSize=14.sp)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=if(handed) Arrangement.Start else Arrangement.End,
            verticalAlignment=Alignment.CenterVertically) {
            val submitButton: @Composable ()->Unit = {
                Action("Submit answer",submit,"check",enabled=state.phase==Phase.INPUT &&
                    if(textInput) doc.typed.isNotBlank() else doc.hasInk && handwritingReady)
            }
            if(handed) submitButton()
            if(!textInput) {
                Box {
                    TextButton(onClick={toolsOpen=true}) { Text("Tools") }
                    DropdownMenu(expanded=toolsOpen,onDismissRequest={toolsOpen=false}) {
                        fun act(action:()->Unit) { toolsOpen=false; action() }
                        DropdownMenuItem(text={Text("Undo")},enabled=editor.canUndo,onClick={act(editor::undo)})
                        DropdownMenuItem(text={Text("Redo")},enabled=editor.canRedo,onClick={act(editor::redo)})
                        DropdownMenuItem(text={Text(if(erasing)"Use pen" else "Use eraser")},onClick={act { erasing=!erasing }})
                        DropdownMenuItem(text={Text("Clear writing")},enabled=doc.hasInk,onClick={act { askClear=true }})
                        DropdownMenuItem(text={Text(if(doc.cells)"Full-word writing" else "Letter cells")},onClick={act {
                            editor.set(InkDocument(cells=!doc.cells,typed=doc.typed))
                        }})
                        if(state.config.hasHints && state.hintCount>0 && !doc.hasInk)
                            DropdownMenuItem(text={Text("One cell for each letter")},onClick={act {
                                editor.set(doc.copy(cells=true,current=0,pages=List(state.word.spelling.length.coerceIn(1,128)){InkPage()}))
                            }})
                    }
                }
                if(doc.current>0) IconButton(onClick={editor.set(doc.copy(current=doc.current-1),false)},
                    modifier=Modifier.semantics { contentDescription="Previous writing page" }) { Glyph("back") }
                IconButton(onClick={
                    if(doc.current+1<doc.pages.size) editor.set(doc.copy(current=doc.current+1),false)
                    else editor.set(doc.addPage())
                }, enabled=doc.current+1<doc.pages.size || doc.page.strokes.isNotEmpty() && doc.pages.size<128,
                    modifier=Modifier.semantics { contentDescription=if(doc.cells)"Next letter cell" else "Next writing line" }) {
                    Glyph(if(doc.current+1<doc.pages.size)"arrow" else "plus")
                }
            }
            if(!handed) { Spacer(Modifier.weight(1f)); submitButton() }
        }
    }
    if(askClear) AlertDialog(onDismissRequest={askClear=false},title={Text("Clear your writing?")},
        text={Text("You can bring it back with Undo.")},confirmButton={TextButton(onClick={editor.clear();askClear=false}){Text("Clear")}},
        dismissButton={TextButton(onClick={askClear=false}){Text("Keep writing")}})
}

