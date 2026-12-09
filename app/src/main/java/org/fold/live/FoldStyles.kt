package org.fold.live

import android.graphics.RuntimeShader
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

internal const val STYLE_CLEAR=0
internal const val STYLE_BLUR=1
internal const val STYLE_LIQUID=2

/** Three large tiles to pick the glass drawn while folding. Each swatch renders the material over the same picture. */
@Composable internal fun GlassStylePicker(names:List<String>,selected:Int,onSelect:(Int)->Unit){
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
  names.forEachIndexed{style,name->
   val chosen=style==selected
   Surface(modifier=Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).selectable(selected=chosen,role=Role.RadioButton){onSelect(style)},
    shape=RoundedCornerShape(22.dp),color=glassFill(),contentColor=MaterialTheme.colorScheme.onSurface,
    border=if(chosen)BorderStroke(2.5.dp,MaterialTheme.colorScheme.primary) else glassRim()){
    Column(Modifier.padding(8.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)){
     Swatch(style,Modifier.fillMaxWidth().height(128.dp).clip(RoundedCornerShape(16.dp)))
     Text((if(chosen)"✓ " else "")+name,style=MaterialTheme.typography.labelLarge,color=if(chosen)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,maxLines=1)
    }
   }
  }
 }
}

@Composable private fun Swatch(style:Int,modifier:Modifier){
 val shader=remember{RuntimeShader(SWATCH)}
 Box(modifier.drawWithCache{
  shader.setFloatUniform("size",size.width,size.height)
  val brush=ShaderBrush(shader)
  onDrawBehind{shader.setFloatUniform("style",style.toFloat());drawRect(brush)}
 })
}

/** One small picture (wallpaper, light stripes, six icons) seen through each material. The Liquid branch follows the
 * rules of the fold shader in FoldGlass.kt: a round bevel that bends the picture inwards near the border, colour
 * dispersion along it, a rim lit from the top-left and the picture's own colours glowing on the edge. */
private const val SWATCH="""
uniform float2 size;
uniform float style;

float roundBox(float2 p,float2 b,float r){
 float2 q=abs(p)-b+float2(r);
 return length(max(q,float2(0.0)))+min(max(q.x,q.y),0.0)-r;
}
half3 tile(int i){
 if(i==0)return half3(1.0,0.82,0.25);
 if(i==1)return half3(0.96,0.96,0.98);
 if(i==2)return half3(0.20,0.85,0.45);
 if(i==3)return half3(1.0,0.30,0.38);
 if(i==4)return half3(0.10,0.11,0.14);
 return half3(0.25,0.75,1.0);
}
half3 scene(float2 p,float soft){
 float2 uv=p/size;
 float t=clamp(uv.x*0.4+uv.y*0.6,0.0,1.0);
 half3 c=mix(half3(0.18,0.40,1.0),half3(0.55,0.28,0.98),half(smoothstep(0.0,0.55,t)));
 c=mix(c,half3(1.0,0.46,0.34),half(smoothstep(0.5,1.0,t)));
 float wave=sin((p.x+p.y*0.6)/size.x*13.0);
 c=mix(c,half3(0.10,0.90,0.82),half(0.5*smoothstep(0.55-soft*1.5,0.8+soft*1.5,wave)));
 float r=size.x*0.125;
 float aa=0.8+soft*size.x*0.22;
 for(int i=0;i<6;i++){
  float column=mod(float(i),2.0);
  float row=floor(float(i)*0.5);
  float2 center=size*float2(0.31+0.38*column,0.22+0.28*row);
  float d=roundBox(p-center,float2(r),r*0.55);
  c=mix(c,tile(i),half(1.0-smoothstep(-aa,aa,d)));
 }
 return c;
}
half3 saturate3(half3 c,float amount){
 half lum=dot(c,half3(0.299,0.587,0.114));
 return mix(half3(lum),c,half(amount));
}
half4 main(float2 p){
 float2 uv=p/size;
 if(style<0.5)return half4(scene(p,0.0),1.0);
 if(style<1.5){
  // Progressive blur, as in the animation: sharp on the still side, frosted towards the hinge.
  float soft=smoothstep(0.12,0.9,uv.x);
  float radius=soft*size.x*0.11;
  half3 sum=scene(p,soft)*0.2;
  for(int i=0;i<8;i++){
   float a=float(i)*0.7853982;
   sum+=scene(p+float2(cos(a),sin(a))*radius,soft)*0.1;
  }
  return half4(mix(sum,sum*0.82+half3(0.07),half(soft)),1.0);
 }
 float inset=size.x*0.07;
 float2 center=size*0.5;
 float2 q=p-center;
 float2 box=center-float2(inset);
 float corner=size.x*0.24;
 float d=roundBox(q,box,corner);
 half3 outside=scene(p,0.0)*half(0.86-0.18*(1.0-smoothstep(0.0,inset,d)));
 if(d>1.0)return half4(outside,1.0);
 float depth=max(-d,0.0);
 float2 n=float2(roundBox(q+float2(1.0,0.0),box,corner)-roundBox(q-float2(1.0,0.0),box,corner),
                 roundBox(q+float2(0.0,1.0),box,corner)-roundBox(q-float2(0.0,1.0),box,corner));
 n=n/max(length(n),0.0001);
 float width=size.x*0.24;
 float edge=1.0-clamp(depth/width,0.0,1.0);
 float bend=1.0-sqrt(max(1.0-edge*edge,0.0));
 float2 shift=-n*bend*size.x*0.22;
 half3 color=scene(p+shift,0.0);
 color.r=mix(color.r,scene(p+shift*1.28,0.0).r,half(clamp(bend*1.2,0.0,1.0)));
 color.b=mix(color.b,scene(p+shift*0.72,0.0).b,half(clamp(bend*1.2,0.0,1.0)));
 color=saturate3(color,1.3);
 float f=depth/size.x;
 color=mix(color,clamp(color*1.35+half3(0.06),half3(0.0),half3(1.0)),half(0.10+0.16*exp(-f*9.0)));
 color=mix(color,clamp(saturate3(color,2.2)*1.3+half3(0.04),half3(0.0),half3(1.0)),half(0.45*exp(-f*14.0)));
 half3 mirrored=clamp(saturate3(scene(p-n*size.x*0.09,0.15),2.4)*1.4,half3(0.0),half3(1.0));
 color=mix(color,mirrored,half(0.7*exp(-f*34.0)));
 float sheen=0.2+0.8*clamp(1.15-uv.x*0.7-uv.y*0.7,0.0,1.0);
 float back=clamp(uv.x*0.7+uv.y*0.7-0.55,0.0,1.0);
 float rim=1.0-smoothstep(0.0,size.x*0.028,depth);
 color+=half3(half(rim*(0.95*sheen+0.55*back)+0.10*exp(-f*16.0)*sheen));
 color=clamp(color,half3(0.0),half3(1.0));
 return half4(mix(outside,color,half(1.0-smoothstep(-1.0,1.0,d))),1.0);
}
"""
