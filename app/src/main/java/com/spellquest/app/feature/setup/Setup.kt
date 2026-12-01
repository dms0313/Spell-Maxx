package com.spellquest.app.feature.setup

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.spellquest.app.core.game.*
import com.spellquest.app.design.*

val challengeNames=mapOf(Challenge.RUSH to "Spell Rush",Challenge.SURVIVAL to "Survival",Challenge.COMBO to "Combo Challenge",Challenge.BOSS to "Boss Battle",Challenge.ADVENTURE to "Adventure Challenge")
val challengeDetails=listOf("Race the clock and earn extra time.","Keep spelling while you have hearts.","Build a chain of correct answers.","Meet a friendly forest guardian.","Follow the trail to the next location.")
@Composable fun ChallengePicker(back:()->Unit,choose:(Challenge)->Unit){
    Page("Arcade challenges","Choose how you want to play.",back){
        Challenge.entries.forEachIndexed{i,v->Panel{Entry(challengeNames.getValue(v),challengeDetails[i],listOf("arcade","leaf","fire","award","map")[i]){choose(v)}}}
    }
}
@Composable fun Setup(config:GameConfig,change:(GameConfig)->Unit,words:List<Word>,lists:List<WordList>,back:()->Unit,start:()->Unit){
    val c=config
    var options by rememberSaveable{mutableStateOf(false)}
    var count by rememberSaveable{mutableStateOf(c.count.toString())}
    val available=remember(words,c.grade){words.filter{it.grade==c.grade}.map{it.category}.distinct().sorted()}
    Page(if(c.mode==Mode.ARCADE)challengeNames.getValue(c.challenge) else c.mode.name.pretty(),"Choose your spelling round.",back){
        Panel{
            Choices("Grade", (0..5).toList(),c.grade,{if(it==0)"K" else it.toString()}){change(c.copy(grade=it,category=""))}
            Choices("Words per round",listOf(5,10,15,20),c.count){count=it.toString();change(c.copy(count=it))}
            if(options || c.count !in listOf(5,10,15,20)) OutlinedTextField(count,{v->if(v.length<=3 && v.all(Char::isDigit)){count=v;v.toIntOrNull()?.let{change(c.copy(count=it.coerceIn(1,200)))}}},label={Text("Custom word count (1–200)")},singleLine=true)
            if(lists.isNotEmpty())Choices("Word list",listOf<String?>(null)+lists.map{it.id},c.listId,{id->lists.find{it.id==id}?.name?:"Built-in words"}){change(c.copy(listId=it))}
        }
        Action("Start round",start,"play",Modifier.fillMaxWidth())
        Entry(if(options)"Hide round options" else "More round options","Input, word selection and pace","settings"){options=!options}
        if(options)Panel{
            Choices("Writing hand",listOf(false,true),c.leftHanded,{if(it)"Left" else "Right"}){change(c.copy(leftHanded=it))}
            Choices("Input",InputMode.entries,c.input,{when(it){InputMode.INK->"Handwriting";InputMode.AUTO->"Automatic";InputMode.KEYBOARD->"Keyboard"}}){change(c.copy(input=it))}
            Choices("Handwriting case",LetterCase.entries,c.letterCase,{it.name.pretty()}){change(c.copy(letterCase=it))}
            Choices("Gameplay",Pace.entries,c.pace,{it.name.pretty()}){change(c.copy(pace=it))}
            if(c.listId==null)Choices("Category",listOf("")+available,c.category,{it.ifBlank{"All words"}}){change(c.copy(category=it))}
            Toggle("Adaptive word selection",c.adaptive){change(c.copy(adaptive=it))}
            Toggle("Previously missed words only",c.missedOnly){change(c.copy(missedOnly=it))}
            if(c.mode==Mode.PRACTICE) Toggle("Allow hints",c.hints){change(c.copy(hints=it))}
            if(!(c.mode==Mode.ARCADE && c.challenge==Challenge.RUSH))Toggle("Enable timer",c.timed){change(c.copy(timed=it))}
            Choices("Pronunciation",listOf(.7f,1f,1.15f),c.speechRate,{when(it){.7f->"Slow";1f->"Standard";else->"Brisk"}}){change(c.copy(speechRate=it))}
        }
    }
}

