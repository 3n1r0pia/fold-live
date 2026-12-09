package org.fold.live

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val DarkColors=darkColorScheme(
 primary=Color(0xff0a84ff),onPrimary=Color.White,primaryContainer=Color(0xff123a66),onPrimaryContainer=Color(0xffd6e9ff),
 secondary=Color(0xff30d158),onSecondary=Color(0xff04240d),secondaryContainer=Color(0x33ffffff),onSecondaryContainer=Color.White,
 background=Color(0xff05060a),surface=Color(0xff1c1d24),surfaceVariant=Color(0xff2c2d36),
 onBackground=Color(0xfff5f5f7),onSurface=Color(0xfff5f5f7),onSurfaceVariant=Color(0xffaeb0bb),
 outline=Color(0xff6c6e7a),outlineVariant=Color(0xff3a3b45),error=Color(0xffff6961))

private val LightColors=lightColorScheme(
 primary=Color(0xff007aff),onPrimary=Color.White,primaryContainer=Color(0xffd6e9ff),onPrimaryContainer=Color(0xff06305c),
 secondary=Color(0xff248a3d),onSecondary=Color.White,secondaryContainer=Color(0x14000000),onSecondaryContainer=Color(0xff111114),
 background=Color(0xffeef0f6),surface=Color(0xfffbfbfd),surfaceVariant=Color(0xffe3e4ea),
 onBackground=Color(0xff111114),onSurface=Color(0xff111114),onSurfaceVariant=Color(0xff5d5f6a),
 outline=Color(0xff8a8c96),outlineVariant=Color(0xffd3d4dc),error=Color(0xffc4271d))

/** Glass look shared with Folio: follows the system light/dark mode. Setting behavior belongs to each screen. */
@Composable internal fun FoldTheme(content: @Composable () -> Unit) {
 MaterialTheme(
  colorScheme=if(isSystemInDarkTheme())DarkColors else LightColors,
  shapes=Shapes(extraSmall=RoundedCornerShape(10.dp),small=RoundedCornerShape(14.dp),medium=RoundedCornerShape(20.dp),large=RoundedCornerShape(26.dp),extraLarge=RoundedCornerShape(32.dp)),
  typography=Typography(
   headlineLarge=TextStyle(fontSize=34.sp,lineHeight=41.sp,fontWeight=FontWeight.Bold,letterSpacing=(-.4).sp),
   headlineMedium=TextStyle(fontSize=28.sp,lineHeight=34.sp,fontWeight=FontWeight.Bold,letterSpacing=(-.3).sp),
   titleLarge=TextStyle(fontSize=20.sp,lineHeight=25.sp,fontWeight=FontWeight.SemiBold),
   titleMedium=TextStyle(fontSize=17.sp,lineHeight=22.sp,fontWeight=FontWeight.SemiBold),
   bodyLarge=TextStyle(fontSize=17.sp,lineHeight=23.sp),bodyMedium=TextStyle(fontSize=15.sp,lineHeight=21.sp),
   bodySmall=TextStyle(fontSize=13.sp,lineHeight=18.sp),labelLarge=TextStyle(fontSize=15.sp,lineHeight=20.sp,fontWeight=FontWeight.SemiBold)
  ),content=content)
}

@Composable internal fun darkGlass()=MaterialTheme.colorScheme.background.luminance()<.5f

/** Black (or light) base with faint touches of the banner's blue, violet and orange. */
@Composable internal fun Modifier.glassBackdrop():Modifier{
 val base=if(darkGlass())Color.Black else MaterialTheme.colorScheme.background
 val strength=if(darkGlass()).25f else .22f
 return background(base).drawBehind{
  fun glow(color:Color,x:Float,y:Float,r:Float){
   val center=Offset(size.width*x,size.height*y);val radius=size.maxDimension*r
   drawCircle(Brush.radialGradient(listOf(color.copy(alpha=strength),Color.Transparent),center,radius),radius,center)
  }
  glow(Color(0xff2f6bff),0f,0f,.45f)
  glow(Color(0xff7a45f5),1f,.45f,.40f)
  glow(Color(0xffff7a59),.35f,1f,.40f)
 }
}

@Composable internal fun glassFill()=if(darkGlass())Color.White.copy(alpha=.075f) else Color.White.copy(alpha=.68f)
@Composable internal fun glassRim():BorderStroke{
 val bright=if(darkGlass()).30f else .95f
 val faint=if(darkGlass()).06f else .35f
 return BorderStroke(1.dp,Brush.linearGradient(listOf(Color.White.copy(alpha=bright),Color.White.copy(alpha=faint),Color.White.copy(alpha=bright*.6f))))
}

/** One glass panel with an optional title and subtitle. */
@Composable internal fun SettingsCard(title:String,subtitle:String,content:@Composable ColumnScope.()->Unit){
 Surface(shape=RoundedCornerShape(26.dp),color=glassFill(),contentColor=MaterialTheme.colorScheme.onSurface,border=glassRim(),modifier=Modifier.fillMaxWidth()){
  Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
   if(title.isNotEmpty())Text(title,style=MaterialTheme.typography.titleMedium)
   if(subtitle.isNotEmpty())Text(subtitle,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
   content()
  }
 }
}
