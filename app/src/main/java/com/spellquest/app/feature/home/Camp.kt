package com.spellquest.app.feature.home

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.*
import com.spellquest.app.R
import com.spellquest.app.core.game.*
import com.spellquest.app.design.*

val worlds=listOf("Alphabet Forest","Phonics Farm","Vowel Valley","Word Wizard Academy","Crystal Caves","Spelling Space Station")
val modeNames=listOf("Practice","Quiz","Arcade")
private val modeLines=listOf("Learn at your own pace","Put your spelling to the test","Take on a challenge")
private val modeColors=listOf(Color(0xFFDBEACB),Color(0xFFE7E0F4),Color(0xFFFFE6C1))
private val modeInks=listOf(Pine,Violet,Color(0xFF85491E))
@Composable fun Brand(){
    Row(horizontalArrangement=Arrangement.spacedBy(9.dp),verticalAlignment=Alignment.CenterVertically){
        Glyph("badge",Amber,31.dp);Text(stringResource(R.string.app_name),fontSize=24.sp,fontWeight=FontWeight.Black,color=Color.White,letterSpacing=(-.8).sp)
    }
}
@Composable fun Home(p:Player,s:PlayerStats,resumable:Boolean,go:(String)->Unit,mode:(Mode)->Unit,quick:()->Unit){
    val level=Progression.level(p.xp)
    val next=(0..17).firstOrNull{(s.nodes[it]?:0)==0}?:17
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=20.dp,vertical=18.dp),verticalArrangement=Arrangement.spacedBy(17.dp)){
        Row(verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){Label("Explorer camp");Title("Hi, ${p.name}!",32)}
            Avatar(p.avatar,Modifier.size(48.dp).clickable{go("profiles")},p.border!=0,p.accessory!=0)
        }
        BoxWithConstraints(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Pine)){
            val wide=maxWidth>=600.dp
            if(wide) Row(verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(.9f).padding(24.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                    Label("Adventure trail",Amber);Title(worlds[next/3],31,Color.White)
                    HeroButton{go("map")}
                }
                Landscape(next/3,Modifier.weight(1.3f).height(200.dp))
            } else Column {
                Landscape(next/3,Modifier.fillMaxWidth().height(139.dp))
                Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically){
                    Column(Modifier.weight(1f)){Label("Adventure trail",Amber);Title(worlds[next/3],22,Color.White)}
                    HeroButton{go("map")}
                }
            }
        }
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Title("Play a round",24);Spacer(Modifier.weight(1f));TextButton(onClick=quick){Glyph("play",MaterialTheme.colorScheme.primary,15.dp);Text(" Quick play")}
        }
        ModeCards(mode)
        if(resumable) Action("Resume your round",{go("resume")},"play",Modifier.fillMaxWidth(),accent=Violet)
        Title("Your field notes",23)
        BoxWithConstraints {
            val notes:@Composable ()->Unit={
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    Glyph("award",MaterialTheme.colorScheme.primary);Text("Level ${level.level}",fontWeight=FontWeight.Bold);Spacer(Modifier.weight(1f));Note("${level.progress} / ${level.required} XP")
                }
                LinearProgressIndicator(progress={level.progress.toFloat()/level.required},modifier=Modifier.fillMaxWidth(),color=Moss,trackColor=Leaf)
            }
            Column(verticalArrangement=Arrangement.spacedBy(10.dp)){Panel(Modifier.fillMaxWidth()){notes()}
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    Metric("star",p.stars.toString(),"Stars",Modifier.weight(1f));Metric("fire","${s.streak}d","Streak",Modifier.weight(1f));Metric("flag","${s.todayWords}/${p.dailyGoal}","Daily goal",Modifier.weight(1f))
                }
            }
        }
        if(s.achievements.isNotEmpty()) Entry("Latest achievement",s.achievements.last(),"award"){go("badges")}
        Entry("Statistics","See your spelling progress","stats"){go("stats")}
    }
}
@Composable private fun HeroButton(onClick:()->Unit){
    Button(onClick=onClick,shape=RoundedCornerShape(12.dp),colors=ButtonDefaults.buttonColors(containerColor=Amber,contentColor=Night),contentPadding=PaddingValues(horizontal=13.dp)){
        Text("Explore",fontWeight=FontWeight.Bold);Spacer(Modifier.width(6.dp));Glyph("arrow",Night,16.dp)
    }
}
@Composable fun Metric(icon:String,value:String,title:String,modifier:Modifier=Modifier){
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(paper).border(1.dp,hair,RoundedCornerShape(16.dp)).padding(12.dp)){
        Glyph(icon,MaterialTheme.colorScheme.primary,19.dp);Spacer(Modifier.height(4.dp));Title(value,21);Note(title)
    }
}
@Composable fun ModeCards(select:(Mode)->Unit){
    BoxWithConstraints(Modifier.fillMaxWidth()){
        val wide=maxWidth>=525.dp
        val card:@Composable (Int,Modifier)->Unit={i,mod->
            val dest=Mode.entries[i];val icon=dest.name.lowercase()
            Column(mod.clip(RoundedCornerShape(16.dp)).background(modeColors[i]).clickable{select(dest)}.padding(if(wide)18.dp else 13.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                Row(verticalAlignment=Alignment.CenterVertically){Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(Color.White.copy(.63f)),contentAlignment=Alignment.Center){Glyph(icon,modeInks[i],23.dp)}
                    Spacer(Modifier.weight(1f));Glyph("chevron",modeInks[i],15.dp)}
                Title(modeNames[i],if(wide)23 else 18,modeInks[i]);if(wide)Note(modeLines[i],modeInks[i])
            }
        }
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){for(i in 0..2) card(i,Modifier.weight(1f))}
    }
}
@Preview(widthDp=400,heightDp=860) @Composable private fun PhoneHome(){TrailTheme{Home(Player("demo","Riley",0,2),PlayerStats(),false,{},{},{})}}
@Preview(widthDp=960,heightDp=700) @Composable private fun TabletHome(){TrailTheme{Home(Player("demo","Riley",0,2),PlayerStats(),false,{},{},{})}}

