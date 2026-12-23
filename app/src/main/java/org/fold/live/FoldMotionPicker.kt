package org.fold.live

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** Two tiles to pick how the inner screen moves: one half folding (classic) or both halves together (book). */
@Composable internal fun FoldMotionPicker(book:Boolean,onSelect:(Boolean)->Unit){
 Row(Modifier.fillMaxWidth().selectableGroup(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
  listOf(false to R.string.ui_motion_classic,true to R.string.ui_motion_book).forEach{(value,name)->
   val chosen=value==book
   val tint=if(chosen)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
   Surface(modifier=Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).selectable(selected=chosen,role=Role.RadioButton){if(!chosen)onSelect(value)},
    shape=RoundedCornerShape(22.dp),color=glassFill(),contentColor=MaterialTheme.colorScheme.onSurface,
    border=if(chosen)BorderStroke(2.5.dp,MaterialTheme.colorScheme.primary) else glassRim()){
    Column(Modifier.padding(horizontal=8.dp,vertical=12.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)){
     FoldMotionIcon(value,tint,Modifier.size(104.dp,72.dp))
     Text((if(chosen)"\u2713 " else "")+stringResource(name),style=MaterialTheme.typography.labelLarge,color=if(chosen)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,maxLines=1)
    }
   }
  }
 }
}

/** The phone seen from the front. A half leaning towards the viewer is narrower and its free edge is taller. */
@Composable private fun FoldMotionIcon(book:Boolean,tint:Color,modifier:Modifier){
 Canvas(modifier){
  val hinge=size.height*.36f
  val width=hinge*1.32f
  if(book){
   half(-width*.86f,hinge*.8f,hinge*1.18f,tint,filled=true)
   half(width*.86f,hinge*.8f,hinge*1.18f,tint,filled=true)
  }else{
   half(width,hinge,hinge,tint,filled=false)
   half(-width*.6f,hinge,hinge*1.28f,tint,filled=true)
  }
 }
}

/** One half of the phone from the hinge (centre) to [reach]; [inner] and [outer] are half heights at the hinge and at the free edge. */
private fun DrawScope.half(reach:Float,inner:Float,outer:Float,tint:Color,filled:Boolean){
 val x=center.x;val y=center.y;val end=x+reach
 val r=size.height*.09f*if(reach<0)-1f else 1f
 val slope=(outer-inner)/reach*r // height gained along the rounded part of the top and bottom edges
 val radius=kotlin.math.abs(r)
 val path=Path().apply{
  moveTo(x,y-inner);lineTo(end-r,y-outer+slope);quadraticTo(end,y-outer,end,y-outer+radius)
  lineTo(end,y+outer-radius);quadraticTo(end,y+outer,end-r,y+outer-slope);lineTo(x,y+inner);close()
 }
 // The half that moves is solid, darker near the hinge; the one that stays still is see-through.
 if(filled)drawPath(path,Brush.horizontalGradient(listOf(tint.copy(alpha=.75f),tint.copy(alpha=.28f)),startX=x,endX=end))
 else drawPath(path,tint.copy(alpha=.07f))
 drawPath(path,if(filled)tint else tint.copy(alpha=.55f),style=Stroke(2.dp.toPx(),cap=StrokeCap.Round,join=StrokeJoin.Round))
 if(filled)drawLine(tint,Offset(x,y-inner),Offset(x,y+inner),2.dp.toPx(),StrokeCap.Round)
}
