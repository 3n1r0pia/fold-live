package org.fold.live;

import android.content.SharedPreferences;

/** Hinge jitter tolerance in degrees (0-4), applied to both the closed and the fully-open end.
 * 0 = no tolerance (animation starts right at the thresholds). Replaces the old on/off switch. */
public final class HingeJitterSettings {
 public static final String KEY="hinge_jitter_degrees";
 public static final float DEFAULT=2f,MAX=4f;
 /** Parcel value for the helper: 0 = off, otherwise tenths of a degree (never 1, the legacy "on" marker). */
 private HingeJitterSettings(){}
 public static float sanitize(float value){return Float.isFinite(value)?Math.max(0f,Math.min(MAX,value)):DEFAULT;}
 public static float degrees(SharedPreferences prefs){
  if(prefs.contains(KEY))return sanitize(prefs.getFloat(KEY,DEFAULT));
  // Migrate the old switch: OFF stays off, ON (default) becomes the default tolerance.
  return prefs.getBoolean("closed_hinge_jitter_protection",true)?DEFAULT:0f;
 }
 /** Same rule for the in-memory settings cache used on the frame path (no contains(): NaN means unset). */
 public static float degrees(RuntimeSettings settings){
  float saved=settings.getFloat(KEY,Float.NaN);
  if(!Float.isNaN(saved))return sanitize(saved);
  return settings.getBoolean("closed_hinge_jitter_protection",true)?DEFAULT:0f;
 }
 public static int encode(float degrees){
  int tenths=Math.round(sanitize(degrees)*10f);
  return tenths==1?2:tenths;
 }
 /** Helper side. Legacy value 1 keeps the old margins (closed +2, open -3). */
 public static float closedMargin(int encoded){return encoded==1?2f:sanitize(encoded/10f);}
 public static float openMargin(int encoded){return encoded==1?3f:sanitize(encoded/10f);}
}
