package org.fold.live
import kotlin.math.abs
import kotlin.math.exp
/**
 * Samsung's hinge sensor delivers a new whole-degree angle only every ~40 ms (25 per second, measured 16 Dec 2026), while the
 * screens draw 120 times a second. Between two readings this estimates where the hinge is going from the last two
 * readings and leads the raw angle by at most one reading interval, so the picture keeps moving instead of stepping.
 * The lead is capped, fades away when no reading arrives (the hinge stopped) and is dropped at once on a reversal.
 * Mode 0 changes nothing.
 */
internal class AnglePredictor {
 private var lastRaw=Float.NaN
 private var lastAt=0L
 private var vel=0f // degrees per millisecond
 fun target(raw:Float,nowMs:Long,mode:Int):Float {
  if(mode<=0||!raw.isFinite()||!lastRaw.isFinite()||abs(raw-lastRaw)>45f){lastRaw=raw;lastAt=nowMs;vel=0f;return raw}
  if(raw!=lastRaw){
   val dt=(nowMs-lastAt).coerceAtLeast(1L)
   if(dt>120L)vel=0f else{
    val measured=(raw-lastRaw)/dt
    vel=if(vel*measured<0f)measured*.5f else vel+.5f*(measured-vel)
   }
   lastRaw=raw;lastAt=nowMs
  }
  val age=(nowMs-lastAt).toFloat()
  val lead=if(age<=HORIZON_MS)age else HORIZON_MS*(1f-(age-HORIZON_MS)/HORIZON_MS).coerceIn(0f,1f)
  return (raw+(vel*lead).coerceIn(-MAX_LEAD,MAX_LEAD)).coerceIn(0f,180f)
 }
 companion object{
  const val HORIZON_MS=40f
  const val MAX_LEAD=4f
  /** Smoothing time per mode: 0 = the previous 120 ms, 1 = balanced, 2 = responsive. */
  fun smoothingMs(mode:Int)=when(mode){1->70f;2->40f;else->FrameSmoothing.DEFAULT_MS}
 }
}

/** Causal, bounded interpolation; no prediction or overshoot when folding reverses. */
internal object FrameSmoothing {
 const val SMOOTH_MS=120f
 const val FAST_MS=30f
 const val DEFAULT_MS=SMOOTH_MS
 /** Time between two drawn frames from their vsync timestamps, shared by both panels even when one is dispatched late. */
 fun frameIntervalMs(previousNanos:Long,currentNanos:Long,preferredRate:Float):Float =
  if(previousNanos>0L&&currentNanos>previousNanos)(currentNanos-previousNanos)/1_000_000f
  else if(preferredRate.isFinite()&&preferredRate>0f)1000f/preferredRate else 1000f/120f
 // Slim build: the Motion smoothness setting was removed; motion is always smoothed at 120 ms.
 fun sanitize(value:Float)=DEFAULT_MS
 fun start(current:Float,target:Float,inner:Boolean,windowReveal:Boolean,startupEasing:Boolean):Float =
  if(!current.isFinite()&&!inner&&target<=12f&&windowReveal&&startupEasing)0f else current
 fun step(current:Float,target:Float,dtMs:Float,smoothingMs:Float=DEFAULT_MS):Float {
  return interpolate(current,target,dtMs.coerceIn(1f,50f),smoothingMs)
 }
 /** Independent buffers can pause during a display remap. Account for that
  * elapsed time instead of discarding it, then converge before endpoint removal.
  * Only lag toward the endpoint is limited; reversals still start at this pose. */
 fun handoffStep(current:Float,target:Float,dtMs:Float,smoothingMs:Float,openThreshold:Float):Float {
  val next=interpolate(current,target,dtMs.coerceIn(1f,250f),smoothingMs)
  if(!target.isFinite())return next
  val goal=target.coerceIn(0f,180f)
  val open=FoldThreshold.sanitize(openThreshold)
  val remaining=if(next>goal)goal else (open-goal).coerceAtLeast(0f)
  val lag=remaining*.25f
  return next.coerceIn(goal-lag,goal+lag)
 }
 private fun interpolate(current:Float,target:Float,elapsed:Float,smoothingMs:Float):Float {
  if(!target.isFinite())return current
  val goal=target.coerceIn(0f,180f)
  if(!current.isFinite())return goal
  val next=current+(goal-current)*(1f-exp(-elapsed/smoothingMs.coerceIn(10f,400f)))
  return if(abs(next-goal)<.01f)goal else next.coerceIn(minOf(current,goal),maxOf(current,goal))
 }
}
