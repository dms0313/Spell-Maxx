package com.spellquest.app.feature.adventure

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.spellquest.app.core.game.*
import com.spellquest.app.design.*
import com.spellquest.app.feature.home.worlds

private val stops=listOf("Trailhead","Lookout","Guardian's glade")
@Composable fun TrailMap(stats:PlayerStats,onWorld:(Int)->Unit){
    Page("Adventure map","Follow eighteen spelling challenges across six worlds."){
        worlds.forEachIndexed{i,name->
            val open=i==0 || (stats.nodes[i*3-1]?:0)>0
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(paper).border(1.dp,hair,RoundedCornerShape(18.dp)).clickable{onWorld(i)}){
                Landscape(i,Modifier.fillMaxWidth().height(112.dp),open)
                Row(Modifier.fillMaxWidth().padding(15.dp),verticalAlignment=Alignment.CenterVertically){
                    Column(Modifier.weight(1f)){Label("World ${i+1}");Title(name,23)}
                    Glyph(if(open)"flag" else "lock",MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}
@Composable fun WorldDetail(world:Int,stats:PlayerStats,back:()->Unit,start:(Int)->Unit){
    Page(worlds[world],"World ${world+1} • ${gradeName(world)}",back){
        Landscape(world,Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(20.dp)))
        stops.forEachIndexed{i,stop->
            val node=world*3+i;val open=node==0 || (stats.nodes[node-1]?:0)>0
            Panel{Label(if(i==2)"Boss battle" else "Challenge ${i+1}");Title(stop,22)
                val rating=stats.nodes[node]?:0
                if(rating>0)Text("★".repeat(rating)+"☆".repeat(3-rating),color=MaterialTheme.colorScheme.primary)
                if(open)Action(if(rating>0)"Play again" else "Start challenge",{start(node)},"play")
                else Note("Complete the previous challenge to open this stop.")}
        }
    }
}
private val awards=listOf("First Word" to "Spell a word correctly.","Perfect Ten" to "Finish a perfect quiz of at least ten words.","Spelling Superstar" to "Earn spelling experience.","100 Words Mastered" to "Master one hundred words.","Comeback Champion" to "Recall a previously missed word.","Combo Master" to "Build a spelling combo.","Phonics Explorer" to "Explore the adventure trail.","Boss Defeated" to "Complete a boss battle.")
@Composable fun Badges(s:PlayerStats,back:()->Unit){
    Page("Achievement gallery","${s.achievements.size} earned",back){
        (awards+ s.achievements.filter{n->awards.none{it.first==n}}.map{it to "Earned on the trail."}).forEach{(name,detail)->
            Row(Modifier.fillMaxWidth().padding(7.dp),horizontalArrangement=Arrangement.spacedBy(16.dp),verticalAlignment=Alignment.CenterVertically){
                Box(Modifier.size(49.dp).clip(CircleShape).background(if(name in s.achievements)Amber else Leaf),contentAlignment=Alignment.Center){Glyph(if(name in s.achievements)"award" else "lock",Pine)}
                Column{Title(name,18);Note(if(name in s.achievements)"Earned" else detail)}
            }
        }
    }
}
@Composable fun Rewards(p:Player,s:PlayerStats,change:(Player)->Unit,badges:()->Unit){
    @Composable fun Item(title:String,unlock:Boolean,active:Boolean,detail:String,equip:()->Unit){
        Row(Modifier.fillMaxWidth().padding(vertical=5.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(title,fontWeight=FontWeight.Bold);Note(detail)}
            if(unlock)TextButton(onClick=equip){Text(if(active)"Unequip" else "Equip")} else Glyph("lock",muted,18.dp)}
    }
    Page("Reward collection","Collect trail keepsakes as you practice."){
        Panel{Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)){Avatar(p.avatar,Modifier.size(66.dp),p.border!=0,p.accessory!=0);Column{Label("Your explorer");Title(p.name,23)}};Entry("Achievement gallery","${s.achievements.size} badges earned","award",badges)}
        Panel{Title("Explorer wardrobe",21)
            Item("Violet handwriting ink",p.stars>=3,p.ink==1,"Earn 3 stars"){change(p.copy(ink=1-p.ink))}
            Item("Meadow writing paper",p.stars>=5,p.background==1,"Earn 5 stars"){change(p.copy(background=1-p.background))}
            Item("Golden profile border",p.level>=2,p.border==1,"Reach level 2"){change(p.copy(border=1-p.border))}
            Item("Trail star pin",p.stars>=10,p.accessory==1,"Earn 10 stars"){change(p.copy(accessory=1-p.accessory))}
            Item("Panda companion",p.level>=3,p.avatar==5,"Reach level 3"){change(p.copy(avatar=if(p.avatar==5)0 else 5))}
        }
        Panel{Title("Sticker album",21);Text(listOf(1 to "🍃",5 to "🌼",10 to "🍄",20 to "🪶",40 to "🌙").joinToString("   "){if(p.stars>=it.first)it.second else "◇"},fontSize=25.sp);Note("A sticker at 1, 5, 10, 20 and 40 stars.")}
        Panel{Title("Adventure trophies",21);worlds.forEachIndexed{i,name->Note(if((s.nodes[i*3+2]?:0)>0)"★   $name" else "◇   $name")}}
    }
}
