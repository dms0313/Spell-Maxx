package com.spellquest.app.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.dp
import kotlin.math.*

private fun DrawScope.shape(color:Color, vararg coords:Float) {
    val path=Path().apply {
        moveTo(coords[0],coords[1])
        for(i in 2 until coords.size step 2) lineTo(coords[i],coords[i+1])
        close()
    }
    drawPath(path,color)
}
private fun DrawScope.tree(x:Float,y:Float,h:Float,c:Color) {
    shape(c,x-h*.065f,y,x+h*.065f,y,x+h*.04f,y-h*.3f,x-h*.04f,y-h*.3f)
    for(i in 0..2) {
        val top=y-h*(1f-i*.19f)
        val w=h*(.13f+i*.04f)
        shape(c,x,top,x+w,top+h*.42f,x+w*.32f,top+h*.38f,x,top+h*.45f,x-w,top+h*.42f)
    }
}
private val pine=Color(0xFF193F37)
private val cream=Color(0xFFFFECCA)
private fun DrawScope.fox() {
    val ginger=Color(0xFFEB9250)
    val shade=Color(0xFFBB683F)
    shape(shade,43f,76f,66f,67f,87f,43f,93f,53f,92f,69f,81f,84f,56f,88f)
    shape(cream,79f,52f,87f,43f,93f,53f,92f,67f,86f,61f,85f,65f)
    shape(ginger,30f,48f,54f,47f,67f,84f,58f,93f,27f,93f,23f,80f)
    shape(cream,32f,56f,53f,56f,47f,79f,40f,85f)
    shape(shade,25f,91f,35f,86f,39f,93f,24f,94f)
    shape(shade,47f,92f,53f,85f,58f,93f,46f,94f)
    shape(ginger,13f,12f,32f,24f,47f,22f,62f,8f,65f,37f,61f,48f,41f,64f,18f,48f)
    shape(pine,17f,18f,28f,26f,20f,31f)
    shape(pine,58f,16f,59f,31f,50f,24f)
    shape(cream,15f,39f,27f,41f,40f,51f,51f,40f,64f,36f,60f,49f,41f,63f,22f,52f)
    drawCircle(pine,2.1f,Offset(29f,38f));drawCircle(pine,2.1f,Offset(50f,36f))
    shape(pine,36f,48f,45f,47f,41f,54f)
    shape(Color(0xFF496C70),23f,55f,41f,63f,58f,51f,58f,58f,40f,71f,24f,62f)
    shape(Color(0xFF6FA5A1),43f,67f,55f,58f,63f,70f,53f,71f,52f,77f)
}
@Composable fun Mascot(modifier:Modifier=Modifier.size(72.dp)) {
    Canvas(modifier){val scale=min(size.width,size.height)/100f
        withTransform({translate((size.width-100*scale)/2,(size.height-100*scale)/2);scale(scale,scale,Offset.Zero)}){fox()}
    }
}
/** Wide woodcut landscape. Each world has its own atmosphere, skyline and foreground. */
@Composable fun Landscape(world:Int=0, modifier:Modifier=Modifier, companion:Boolean=true) {
    val skies=listOf(0xFFF4CE87,0xFFF1CBA0,0xFFCBE1DA,0xFFE0CBE6,0xFFBBCDE5,0xFF444A70)
    val hills=listOf(0xFF87A788,0xFF9BAB78,0xFF83B6A2,0xFF9F91AB,0xFF799CAA,0xFF797DA8)
    Canvas(modifier) {
        val w=640f; val h=260f
        withTransform({scale(size.width/w,size.height/h,Offset.Zero)}) {
            val k=world.coerceIn(0,5)
            drawRect(Color(skies[k]),size=Size(w,h))
            drawCircle(Color(0xFFFFEABD),40f,Offset(468f,61f))
            if(k==5) for(i in 1..42) drawCircle(cream,1.4f,Offset((i*83%640).toFloat(),(i*47%140).toFloat()))
            for((x,y) in listOf(75f to 46f,282f to 31f,531f to 75f)) {
                drawRoundRect(cream,Offset(x,y),Size(49f,4f),androidx.compose.ui.geometry.CornerRadius(2f))
                drawRoundRect(cream,Offset(x+17,y-5),Size(27f,4f),androidx.compose.ui.geometry.CornerRadius(2f))
            }
            shape(Color(hills[k]),0f,180f,0f,116f,56f,89f,83f,106f,149f,67f,182f,99f,246f,46f,306f,103f,365f,72f,402f,104f,483f,65f,535f,97f,590f,63f,640f,84f,640f,180f)
            shape(Color(0xFFDFE5C4),223f,70f,246f,46f,269f,70f,251f,62f,243f,68f,240f,61f)
            val mid=Color(0xFF658E76);val dark=Color(0xFF395F50)
            val hill=Path().apply{moveTo(0f,103f);cubicTo(104f,97f,180f,172f,287f,137f);cubicTo(407f,95f,531f,104f,640f,140f);lineTo(w,h);lineTo(0f,h);close()}
            drawPath(hill,mid)
            for(i in 0..51){val x=(i*47%651).toFloat();val y=136f+16*sin(x/80f); tree(x,y,14f+(i*11%23),dark.copy(alpha=.65f))}
            val land=Path().apply{moveTo(0f,135f);cubicTo(100f,102f,215f,178f,301f,160f);cubicTo(439f,133f,533f,152f,640f,124f);lineTo(w,h);lineTo(0f,h);close()}
            drawPath(land,Color(0xFF96AE78))
            val trail=Path().apply{moveTo(321f,150f);cubicTo(272f,164f,452f,165f,415f,186f);cubicTo(401f,196f,310f,216f,378f,260f);lineTo(268f,260f);cubicTo(251f,217f,370f,192f,396f,181f);cubicTo(409f,170f,274f,163f,321f,150f);close()}
            drawPath(trail,Color(0xFFE8D6A5))
            for((x,y,th) in listOf(Triple(17f,198f,140f),Triple(54f,185f,92f),Triple(115f,173f,47f),Triple(509f,165f,51f),Triple(601f,186f,113f),Triple(638f,190f,157f))) tree(x,y,th,dark)
            when(k){
                1 -> {shape(Color(0xFFC77555),194f,141f,194f,114f,214f,97f,239f,114f,239f,141f);drawRect(cream,Offset(207f,122f),Size(15f,19f))}
                3 -> for(i in 0..2){val x=191f+i*22;drawRect(Color(0xFFB6A7B3),Offset(x,105f-i%2*15),Size(17f,38f));shape(pine,x-3,107f-i%2*15,x+8,88f-i%2*15,x+20,107f-i%2*15)}
                4 -> for(i in 0..3){val x=190f+i*15; shape(Color(0xFFA5D8DD),x,146f,x-6,119f,x+3,98f+i%2*12,x+11,124f)}
                5 -> {drawCircle(cream,17f,Offset(200f,118f));drawLine(cream,Offset(195f,132f),Offset(187f,146f),4f);drawLine(cream,Offset(205f,131f),Offset(215f,146f),4f)}
            }
            fun bank(start:Float,c:Color){val p=Path().apply{moveTo(0f,start);cubicTo(97f,start-18f,167f,start+21f,239f,260f);lineTo(0f,h);close()};drawPath(p,c)}
            bank(210f,Color(0xFF527C5E));bank(235f,pine)
            for(i in 0..45){val x=(i*67%640).toFloat();val y=(185+i*41%75).toFloat()
                if(x<250 || x>435){drawLine(dark,Offset(x,y),Offset(x-3,y-5),1.4f);drawLine(dark,Offset(x,y),Offset(x+2,y-4),1.4f)}
            }
            tree(636f,259f,125f,pine);tree(606f,257f,63f,pine)
            if(companion) withTransform({translate(468f,148f);scale(1.03f,1.03f,Offset.Zero)}){fox()}
        }
    }
}
