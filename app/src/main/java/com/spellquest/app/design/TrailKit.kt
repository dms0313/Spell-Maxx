package com.spellquest.app.design

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.spellquest.app.core.game.Settings

val Pine = Color(0xFF204C3E)
val Moss = Color(0xFF47705A)
val Amber = Color(0xFFFFCC77)
val Violet = Color(0xFF66559F)
val Leaf = Color(0xFFDEE8CA)
val Cream = Color(0xFFF8F6EB)
val Night = Color(0xFF172C25)
val paper @Composable get()=MaterialTheme.colorScheme.surface
val ink @Composable get()=MaterialTheme.colorScheme.onSurface
val muted @Composable get()=MaterialTheme.colorScheme.onSurfaceVariant
val hair @Composable get()=MaterialTheme.colorScheme.outlineVariant
@Composable fun TrailTheme(settings:Settings=Settings(),content:@Composable ()->Unit) {
    val dark=when(settings.theme){"Dark"->true;"Light"->false;else->isSystemInDarkTheme()}
    val colors=if(dark) darkColorScheme(primary=Color(0xFFB8D7AB), onPrimary=Night, background=Night, surface=Color(0xFF223B32),onBackground=Color.White,onSurface=Color.White,onSurfaceVariant=Color(0xFFE0E9DB),outlineVariant=Color(0xFF647B69))
        else lightColorScheme(primary=Pine,onPrimary=Color.White,background=if(settings.highContrast) Color.White else Cream,surface=Color(0xFFFFFDF5),onBackground=Night,onSurface=if(settings.highContrast) Color.Black else Night,onSurfaceVariant=if(settings.highContrast) Color.Black else Color(0xFF53665A),outlineVariant=Color(0xFFD6D9C8))
    val density=LocalDensity.current
    val font=if(settings.dyslexiaFont) FontFamily(androidx.compose.ui.text.font.Font(com.spellquest.app.R.font.lexend)) else FontFamily.SansSerif
    MaterialTheme(colorScheme=colors) {
        CompositionLocalProvider(LocalDensity provides Density(density.density,density.fontScale*settings.textScale)) {
            ProvideTextStyle(MaterialTheme.typography.bodyLarge.copy(fontFamily=font,color=colors.onSurface)){content()}
        }
    }
}
private val drawings=mapOf(
 "home" to "M3 10 L12 3 L21 10 M5 9 V21 H10 V15 H14 V21 H19 V9",
 "map" to "M2 6 L8 3 L16 6 L22 3 V18 L16 21 L8 18 L2 21 Z M8 3 V18 M16 6 V21",
 "book" to "M12 6 Q7 2 2 4 V18 Q8 16 12 20 Q16 16 22 18 V4 Q17 2 12 6 V20",
 "award" to "M12 2 L15 4 L19 5 L20 9 L21 12 L18 15 L15 17 L12 18 L9 17 L5 15 L3 11 L4 7 L7 4 Z M7 16 L6 22 L10 20 L12 22 L13 18 M15 17 L18 22 L19 17",
 "star" to "M12 2 L15 8 L22 9 L17 14 L18 21 L12 18 L6 21 L7 14 L2 9 L9 8 Z",
 "stats" to "M3 21 H22 M5 17 V12 H8 V17 Z M11 17 V8 H14 V17 Z M17 17 V3 H20 V17 Z",
 "settings" to "M3 6 H9 M15 6 H21 M3 12 H14 M19 12 H21 M3 18 H6 M12 18 H21 M9 3 H14 V9 H9 Z M14 10 H18 V14 H14 Z M7 16 H11 V20 H7 Z",
 "leaf" to "M4 18 Q0 5 20 3 Q20 20 7 19 M3 22 L15 9",
 "practice" to "M4 20 L6 13 L16 3 Q18 1 21 5 L10 17 Z M6 13 L10 17 M14 5 L18 9",
 "quiz" to "M7 4 H4 V22 H20 V4 H17 M8 2 H16 V6 H8 Z M8 12 L10 14 L15 9 M8 18 H16",
 "arcade" to "M14 2 L4 14 H11 L9 22 L21 9 H13 Z",
 "play" to "M7 3 L21 12 L7 21 Z",
 "arrow" to "M4 12 H20 M14 6 L20 12 L14 18",
 "back" to "M20 12 H4 M10 6 L4 12 L10 18",
 "chevron" to "M9 5 L16 12 L9 19",
 "compass" to "M12 2 A10 10 0 1 1 11.99 2 M16 7 L14 14 L7 17 L10 10 Z",
 "flag" to "M5 22 V3 Q10 0 14 4 Q18 7 21 3 V14 Q17 18 13 14 Q9 10 5 13",
 "fire" to "M12 2 Q14 8 17 10 L18 7 Q25 18 15 21 Q4 25 4 15 Q4 11 8 7 Q7 13 11 13 Q15 11 12 2 Z",
 "user" to "M12 2 A4 4 0 1 1 11.99 2 M3 21 Q3 13 12 13 Q21 13 21 21 Z",
 "check" to "M3 13 L9 19 L21 5",
 "lock" to "M5 10 H19 V21 H5 Z M8 10 V7 A4 4 0 0 1 16 7 V10",
 "plus" to "M12 4 V20 M4 12 H20",
 "speaker" to "M2 9 H6 L12 4 V20 L6 15 H2 Z M16 8 Q20 12 16 16 M19 5 Q26 12 19 19",
 "sun" to "M12 6 A6 6 0 1 1 11.99 6 M12 1 V3 M12 21 V23 M1 12 H3 M21 12 H23 M4 4 L6 6 M18 18 L20 20",
 "badge" to "M12 1 L22 5 V12 Q22 18 12 23 Q2 18 2 12 V5 Z M7 13 L12 6 L17 13 H14 L18 17 H6 L10 13 Z"
)
@Composable fun Glyph(name:String,color:Color=ink,size:Dp=22.dp){
    val path=remember(name){PathParser().parsePathString(drawings[name]?:drawings.getValue("compass")).toPath()}
    Canvas(Modifier.size(size)){withTransform({scale(this@Canvas.size.width/24f,this@Canvas.size.height/24f,Offset.Zero)}){drawPath(path,color,style=Stroke(1.65f,cap=StrokeCap.Round,join=StrokeJoin.Round))}}
}
@Composable fun Title(text:String,size:Int=30,color:Color=ink){
    Text(text,fontWeight=FontWeight.ExtraBold,fontSize=size.sp,lineHeight=(size+4).sp,letterSpacing=(-.6).sp,color=color)
}
@Composable fun Label(text:String,color:Color=muted){
    Text(text.uppercase(),fontSize=11.sp,letterSpacing=1.25.sp,lineHeight=15.sp,fontWeight=FontWeight.Bold,color=color)
}
@Composable fun Note(text:String,color:Color=muted){Text(text,color=color,fontSize=15.sp,lineHeight=21.sp)}
@Composable fun Action(text:String,onClick:()->Unit,icon:String="arrow",modifier:Modifier=Modifier,enabled:Boolean=true,accent:Color=Pine){
    Button(onClick=onClick,enabled=enabled,modifier=modifier.heightIn(min=48.dp),shape=RoundedCornerShape(13.dp),
        colors=ButtonDefaults.buttonColors(containerColor=accent,contentColor=Color.White),
        contentPadding=PaddingValues(horizontal=18.dp,vertical=10.dp)){
        Text(text,fontWeight=FontWeight.Bold);Spacer(Modifier.width(10.dp));Glyph(icon,Color.White,17.dp)
    }
}
@Composable fun Panel(modifier:Modifier=Modifier,content:@Composable ColumnScope.()->Unit){
    Column(modifier.clip(RoundedCornerShape(20.dp)).background(paper).border(1.dp,hair,RoundedCornerShape(20.dp)).padding(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp),content=content)
}
@Composable fun Entry(title:String,detail:String="",icon:String="chevron",onClick:()->Unit){
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick=onClick).heightIn(min=54.dp).padding(7.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
        Glyph(icon,MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f)){Text(title,fontWeight=FontWeight.Bold);if(detail.isNotBlank())Note(detail)}
        Glyph("chevron",muted,16.dp)
    }
}
@Composable fun Page(title:String,description:String="",back:(()->Unit)?=null,body:@Composable ColumnScope.()->Unit){
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=20.dp,vertical=16.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
        if(back!=null) TextButton(onClick=back){Glyph("back",MaterialTheme.colorScheme.primary,18.dp);Spacer(Modifier.width(8.dp));Text("Back")}
        Title(title);if(description.isNotEmpty()) Note(description)
        body()
        Spacer(Modifier.height(12.dp))
    }
}
@Composable fun Toggle(title:String,value:Boolean,change:(Boolean)->Unit){
    Row(Modifier.fillMaxWidth().heightIn(min=48.dp).clickable{change(!value)},verticalAlignment=Alignment.CenterVertically){
        Text(title,Modifier.weight(1f));Switch(checked=value,onCheckedChange=null)
    }
}
@OptIn(ExperimentalLayoutApi::class)
@Composable fun <T> Choices(title:String, values:List<T>, current:T, label:(T)->String={it.toString()}, select:(T)->Unit){
    Column(verticalArrangement=Arrangement.spacedBy(4.dp)){Label(title)
        FlowRow(horizontalArrangement=Arrangement.spacedBy(7.dp)){values.forEach{FilterChip(selected=it==current,onClick={select(it)},label={Text(label(it))})}}
    }
}
fun String.pretty()=lowercase().replace('_',' ').replaceFirstChar{it.uppercase()}
fun gradeName(g:Int)=if(g==0)"Kindergarten" else "Grade $g"
val avatarNames=listOf("Fox","Owl","Bear","Rabbit","Cat","Panda")
val avatars=listOf("🦊","🦉","🐻","🐰","🐱","🐼")
@Composable fun Avatar(index:Int,modifier:Modifier=Modifier.size(52.dp),border:Boolean=false,accessory:Boolean=false){
    Box(modifier.clip(CircleShape).background(Leaf).then(if(border) Modifier.border(3.dp,Amber,CircleShape) else Modifier),contentAlignment=Alignment.Center){
        if(index==0)Mascot(Modifier.fillMaxSize(.85f)) else Text(avatars[index.mod(avatars.size)],fontSize=26.sp)
        if(accessory)Text("★",Modifier.align(Alignment.BottomEnd),fontSize=16.sp,color=Violet)
    }
}
