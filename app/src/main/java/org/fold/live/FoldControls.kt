package org.fold.live

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Small circled "i" that opens an explanation. */
@Composable internal fun InfoButton(title:String,help:String){
 var show by remember{mutableStateOf(false)}
 TextButton(onClick={show=true},contentPadding=PaddingValues(0.dp),modifier=Modifier.size(40.dp).semantics{contentDescription="More information: $title"}){Text("ⓘ")}
 if(show)AlertDialog(onDismissRequest={show=false},title={Text(title)},text={Column(Modifier.verticalScroll(rememberScrollState())){Text(help)}},confirmButton={TextButton(onClick={show=false}){Text("Done")}})
}

@Composable internal fun SwitchRow(label:String,checked:Boolean,help:String?=null,locked:Boolean=false,onChange:(Boolean)->Unit){
 Row(Modifier.fillMaxWidth().heightIn(min=48.dp),verticalAlignment=Alignment.CenterVertically){
  Text(label,Modifier.weight(1f),style=MaterialTheme.typography.bodyLarge)
  if(help!=null)InfoButton(label,help)
  Switch(checked,onChange,enabled=!locked,modifier=Modifier.semantics{contentDescription=label},colors=SwitchDefaults.colors(
   checkedThumbColor=Color.White,checkedTrackColor=Color(0xff34c759),checkedBorderColor=Color.Transparent,
   uncheckedThumbColor=Color.White,uncheckedTrackColor=MaterialTheme.colorScheme.outline.copy(alpha=.45f),uncheckedBorderColor=Color.Transparent))
 }
}

/** Name on the left, value on the right, slider underneath; "Reset" sits next to the value. */
@Composable internal fun SliderRow(label:String,shown:String,value:Float,range:ClosedFloatingPointRange<Float>,onChange:(Float)->Unit,onDone:()->Unit={},steps:Int=0,help:String?=null,onReset:(()->Unit)?=null){
 Column(Modifier.fillMaxWidth()){
  Row(Modifier.fillMaxWidth().heightIn(min=40.dp),verticalAlignment=Alignment.CenterVertically){
   Text(label,Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium)
   if(help!=null)InfoButton(label,help)
   if(onReset!=null)TextButton(onClick=onReset,contentPadding=PaddingValues(horizontal=8.dp),modifier=Modifier.semantics{contentDescription="Reset $label"}){Text(stringResource(R.string.ui_reset),style=MaterialTheme.typography.bodySmall)}
   Text(shown,style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.onSurfaceVariant)
  }
  Slider(value=value,onValueChange=onChange,valueRange=range,steps=steps,onValueChangeFinished=onDone,modifier=Modifier.semantics{contentDescription=label})
 }
}

/** The highlight behind equally sized choices: it slides to the selected one with a small bounce. */
@Composable private fun BoxScope.SlidingSelector(count:Int,selected:Int,vertical:Boolean,gap:Dp,color:Color,shape:Shape){
 BoxWithConstraints(Modifier.matchParentSize()){
  val cell=((if(vertical)maxHeight else maxWidth)-gap*(count-1))/count
  val position by animateDpAsState((cell+gap)*selected,spring(dampingRatio=.72f,stiffness=Spring.StiffnessMediumLow),label="selector")
  val place=if(vertical)Modifier.offset(y=position).fillMaxWidth().height(cell) else Modifier.offset(x=position).width(cell).fillMaxHeight()
  Box(place.clip(shape).background(color))
 }
}

/** Where the buttons of the Folio check lead (change here if the pages move). */
internal const val FOLIO_RELEASES_URL="https://github.com/3n1r0pia/folio/releases/latest"
internal const val ISSUES_URL="https://github.com/3n1r0pia/fold-live/issues"

/** One line of the connection status: a tick or a cross, the name, and what to do when it fails. */
@Composable internal fun StatusCheck(label:String,ok:Boolean,detail:String=""){
 Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
  Text(if(ok)"✓" else "✕",color=if(ok)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,style=MaterialTheme.typography.titleMedium)
  Column{
   Text(label,style=MaterialTheme.typography.bodyMedium)
   if(!ok&&detail.isNotBlank())Text(detail,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
  }
 }
}

/** iOS-style segmented control. */
@Composable internal fun Segmented(options:List<String>,selected:Int,onSelect:(Int)->Unit){
 Box(Modifier.fillMaxWidth().clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer).padding(3.dp)){
  SlidingSelector(options.size,selected,false,0.dp,MaterialTheme.colorScheme.primary,CircleShape)
  Row(Modifier.fillMaxWidth()){
   options.forEachIndexed{index,label->
    val tint by animateColorAsState(if(index==selected)MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,label="segment")
    Box(Modifier.weight(1f).clip(CircleShape).selectable(selected=index==selected,role=Role.Tab){onSelect(index)}.padding(vertical=9.dp),contentAlignment=Alignment.Center){
     Text(label,style=MaterialTheme.typography.labelLarge,color=tint)
    }
   }
  }
 }
}

/** Floating glass navigation: an icon-only rail on the right side, vertically centered. */
@Composable internal fun FoldNavigation(labels:List<String>,selected:Int,vertical:Boolean,onSelect:(Int)->Unit,modifier:Modifier=Modifier){
 val items:@Composable (Modifier)->Unit={itemModifier->
  labels.forEachIndexed{index,label->
   val tint by animateColorAsState(if(index==selected)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,label="tab")
   Column(itemModifier.clip(RoundedCornerShape(24.dp)).selectable(selected=index==selected,role=Role.Tab){onSelect(index)}.semantics{contentDescription=label}.padding(vertical=13.dp,horizontal=6.dp),horizontalAlignment=Alignment.CenterHorizontally){
    TabGlyph(index,tint)
   }
  }
 }
 Surface(modifier,shape=RoundedCornerShape(30.dp),color=if(darkGlass())Color(0xee1c1d24) else Color(0xeeffffff),contentColor=MaterialTheme.colorScheme.onSurface,border=glassRim(),shadowElevation=8.dp){
  Box(Modifier.padding(6.dp)){
   SlidingSelector(labels.size,selected,vertical,6.dp,MaterialTheme.colorScheme.secondaryContainer,RoundedCornerShape(24.dp))
   if(vertical)Column(Modifier.width(56.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){items(Modifier.fillMaxWidth())}
   else Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){items(Modifier.weight(1f))}
  }
 }
}
/** 0 = folded phone (Home), 1 = two sliders (Effect), 2 = three dots (More). */
@Composable private fun TabGlyph(index:Int,tint:Color){
 Canvas(Modifier.size(22.dp)){
  val w=size.width;val h=size.height;val line=2.dp.toPx()
  when(index){
   0->{
    drawRoundRect(tint,Offset(w*.08f,h*.1f),Size(w*.38f,h*.8f),CornerRadius(w*.12f),style=Stroke(line))
    drawRoundRect(tint,Offset(w*.54f,h*.1f),Size(w*.38f,h*.8f),CornerRadius(w*.12f))
   }
   1->{
    drawLine(tint,Offset(w*.08f,h*.3f),Offset(w*.92f,h*.3f),line)
    drawLine(tint,Offset(w*.08f,h*.72f),Offset(w*.92f,h*.72f),line)
    drawCircle(tint,w*.14f,Offset(w*.66f,h*.3f))
    drawCircle(tint,w*.14f,Offset(w*.34f,h*.72f))
   }
   else->listOf(.18f,.5f,.82f).forEach{drawCircle(tint,w*.1f,Offset(w*it,h*.5f))}
  }
 }
}
