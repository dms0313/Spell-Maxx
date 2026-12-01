package com.spellquest.app.feature.stats

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.spellquest.app.core.game.*
import com.spellquest.app.design.*
import com.spellquest.app.feature.home.Metric
import java.time.*

private fun date(at:Long)=Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).toLocalDate()
private fun duration(ms:Long)="${ms/60000}m ${(ms/1000)%60}s"
@Composable fun Journal(s:PlayerStats,back:()->Unit){
    var days by rememberSaveable{mutableIntStateOf(7)}
    Page("Spelling journal","Learning progress for this explorer.",back){
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){Metric("book","${s.totalWords}","Practiced",Modifier.weight(1f));Metric("award","${s.mastered}","Mastered",Modifier.weight(1f));Metric("check","${s.accuracy}%","Accuracy",Modifier.weight(1f))}
        Panel{Title("Activity",21);Choices("Time range",listOf(7,30),days,{if(it==7)"Last week" else "Last month"}){days=it}
            val last=LocalDate.now()
            val totals=(days-1 downTo 0).map{d->s.history.filter{date(it.finishedAt)==last.minusDays(d.toLong())}.sumOf{it.total}}
            Row(Modifier.fillMaxWidth().height(74.dp),horizontalArrangement=Arrangement.spacedBy(2.dp),verticalAlignment=Alignment.Bottom){
                totals.forEach{Box(Modifier.weight(1f).height((4+64*it/(totals.maxOrNull()?:1).coerceAtLeast(1)).dp).clip(RoundedCornerShape(3.dp)).background(if(it>0)Moss else Leaf))}
            }
            Note("${totals.sum()} completed words over $days days.")}
        Panel{Title("Accuracy by grade",21);(0..5).forEach{grade->AccuracyLine(gradeName(grade),s.mastery.filter{it.grade==grade})}}
        if(s.mastery.isNotEmpty())Panel{Title("Accuracy by category",21);s.mastery.groupBy{it.category}.forEach{(category,m)->AccuracyLine(category,m)}}
        Panel{Title("Words to revisit",21);Note(s.mastery.filter{it.incorrect>0}.sortedByDescending{it.incorrect}.take(8).joinToString("  ·  "){"${it.spelling} (${it.incorrect})"}.ifBlank{"Missed words will appear here."})
            Title("Improved recall",19);Note(s.mastery.filter{it.incorrect>0 && it.consecutive>0}.sortedByDescending{it.consecutive}.take(8).joinToString("  ·  "){it.spelling}.ifBlank{"Review missed words to track improvement."})}
        Panel{Title("Session history",21);Note("${s.history.size} sessions • ${duration(s.history.sumOf{it.elapsedMs})} active practice")
            val arcade=s.history.filter{it.mode==Mode.ARCADE}
            if(arcade.isNotEmpty())Note("Arcade • Latest ${arcade.first().score} points • Best ${arcade.maxOf{it.score}}")
            var limit by rememberSaveable{mutableIntStateOf(12)}
            s.history.take(limit).forEach{Text("${date(it.finishedAt)}   ·   ${it.mode.name.pretty()}",fontWeight=FontWeight.Bold);Note("${it.correct}/${it.total} correct • ${it.accuracy}% • ${it.score} points")}
            if(s.history.size>limit)TextButton(onClick={limit+=20}){Text("Show older sessions")}
        }
    }
}
@Composable private fun AccuracyLine(title:String,items:List<Mastery>){
    val all=items.sumOf{it.correct+it.incorrect}
    val fraction=if(all==0)0f else items.sumOf{it.correct}.toFloat()/all
    Row{Text(title,Modifier.weight(1f));Note(if(all==0)"No attempts" else "${(fraction*100).toInt()}%")}
    LinearProgressIndicator(progress={fraction},modifier=Modifier.fillMaxWidth(),color=Moss,trackColor=Leaf)
}
@Composable fun Results(g:GameState,p:Player,review:Boolean,home:()->Unit,missed:()->Unit,openReview:()->Unit){
    Page(if(review)"Words to revisit" else "Round complete",if(review)"Practice the words that took another try." else "${g.config.mode.name.pretty()} • ${duration(g.elapsedMs)}"){
        if(!review){
            if(p.level>g.startingLevel)Panel{Mascot(Modifier.size(75.dp));Title("Level ${p.level}!",26);Note("Your explorer gained a level. Visit Rewards to see your collection.")}
            Title("${g.accuracy}% accuracy",31)
            if(g.config.mode==Mode.QUIZ)Label("Quiz grade  "+when(g.accuracy){in 90..100->"A";in 80..89->"B";in 70..79->"C";in 60..69->"D";else->"Keep practicing"})
            Panel{Text("${g.correct} correct • ${g.incorrect} incorrect");Text("${g.score} points • ${g.stars} stars • +${g.xp} XP")
                g.previousAccuracy?.let{Note("Previous result: $it%")}}
            if(g.missed.isNotEmpty())Entry("Review missed words","${g.missed.size} to revisit","book",openReview)
        }else g.missed.forEach{w->Panel{Title(w.spelling,20);Note(w.definition);g.answers.lastOrNull{it.word.id==w.id}?.let{if(!it.correct)Note("Your answer: ${it.answer}")}}}
        if(g.missed.isNotEmpty())Action("Practice missed words",missed,"practice")
        Action("Back to camp",home,"home")
    }
}
