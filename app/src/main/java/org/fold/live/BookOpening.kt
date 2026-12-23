package org.fold.live

import android.content.Context
import android.content.SharedPreferences

/**
 * Optional "book" animation: the cover keeps a still picture, while both halves of the inner screen open together from
 * the hinge, like the pages of a book, from the first degrees of the movement.
 */
internal object BookOpening {
 const val KEY="book_opening"
 fun enabled(prefs:SharedPreferences)=prefs.getBoolean(KEY,false)
 /** The book is really going to be drawn: Fold Live on, coordinated scene and animation on. */
 @JvmStatic fun active(context:Context):Boolean {
  val prefs=context.getSharedPreferences("standalone",0)
  return enabled(prefs)&&prefs.getBoolean("enabled",false)&&prefs.getBoolean("live_b8_enabled",false)&&prefs.getBoolean(HandoffVisualPolicy.KEY,false)
 }
 /** First pose of a panel. While closing, the inner screen was flat until now: start flat and catch up, instead of jumping to the pose. */
 fun firstPose(book:Boolean,inner:Boolean,outgoing:Boolean,raw:Float,openThreshold:Float)=
  if(book&&inner&&outgoing)maxOf(raw,FoldThreshold.sanitize(openThreshold)) else raw
 /** 1 = closed, 0 = flat. Each half turns by half of the missing angle, over the whole travel (the standard inner animation starts at 90 degrees). */
 fun progress(visual:Float,raw:Float,openThreshold:Float):Float {
  val open=FoldThreshold.sanitize(openThreshold)
  if(!visual.isFinite()||raw>=open)return 0f
  return ((open-visual)/open).coerceIn(0f,1f)
 }
 /** Pages lean back twice as much as the standard half: the "vertical compression" setting still scales it. */
 fun perspective(setting:Float)=(setting*2f).coerceIn(0f,1.2f)
 /** Texture offset for the mirrored half: the same placement, measured from the opposite border. */
 fun mirroredOffset(scale:Float,offset:Float)=1f-scale-offset
}