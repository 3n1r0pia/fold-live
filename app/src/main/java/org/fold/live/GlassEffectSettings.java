package org.fold.live;

import android.content.SharedPreferences;

/** One effect profile for Fold and Live Screen, on both physical panels. */
final class GlassEffectSettings {
 static final String RESOLUTION_KEY="effect_resolution_percent";
 private GlassEffectSettings(){}
 /** Fixed at the maximum: the resolution slider was removed. Adaptive resolution can still lower it temporarily under heat. */
 static int resolution(SharedPreferences prefs){
  return RenderQuality.DEFAULT_RESOLUTION;
 }
 static int bufferDimension(SharedPreferences prefs,int logical){
  return bufferDimension(prefs,logical,resolution(prefs));
 }
 static int bufferDimension(SharedPreferences prefs,int logical,int effectiveResolution){
  // Slim build: lightweight anti-aliasing only; the 4x supersampling buffer was removed.
  return RenderQuality.bufferDimension(logical,effectiveResolution,true,0);
 }
 static void initialize(SharedPreferences prefs){
  SharedPreferences.Editor edit=prefs.edit().putInt(RESOLUTION_KEY,resolution(prefs))
   .remove("full_resolution_glass").remove("motion_glass_invert");
  /* Adaptive resolution is always on (its switch was removed). */
  edit.putBoolean(AdaptiveResolution.ENABLED_KEY,true);
  // These already match the approved screenshot profile. Keep later user tuning.
  edit.putFloat("intensity",RenderQuality.DEFAULT_GLASS); // glass strength is locked at 50%
  if(!prefs.contains("blur_strength"))edit.putFloat("blur_strength",RenderQuality.DEFAULT_BLUR);
  edit.commit();
 }
}
