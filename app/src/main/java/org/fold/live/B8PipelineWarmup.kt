package org.fold.live

import android.graphics.*
import android.hardware.HardwareBuffer
import android.os.*
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * The GPU compiles the glass effect only when it is first drawn, and Android keeps no copy on disk for this app. Inside an
 * app that first drawing froze Fold Live for 2-3 s in the middle of the fold (recorded on 2026-12-23), so the first
 * opening and closing after every restart of the process failed. Here the same drawing code runs once per process into an
 * invisible buffer, at a calm moment. Nothing is ever shown on a panel. The long part of that freeze was the Display P3
 * variant of the effect, which GlassFrames.srgb now avoids; this covers the small sRGB variants.
 */
@android.annotation.TargetApi(35)
internal object B8PipelineWarmup {
 private const val CALM_MS=1500L
 private val main=Handler(Looper.getMainLooper())
 private val worker=Executors.newSingleThreadExecutor{job->Thread(job,"Fold-glass-warmup").apply{isDaemon=true;priority=Thread.MIN_PRIORITY}}
 private var finished=false;private var running=false;private var calmSince=0L;private var attempts=0

 /** Main thread, called four times a second by the service. Costs one comparison once finished. */
 fun tick(host:StandaloneService,busy:Boolean){
  if(finished||running)return
  if(Build.VERSION.SDK_INT<35){finished=true;return}
  val prefs=host.getSharedPreferences("standalone",0)
  val open=FoldThreshold.sanitize(prefs.getFloat("open_threshold",172f));val angle=LiveAngles.currentAngle()
  val calm=!busy&&prefs.getBoolean("enabled",false)&&prefs.getBoolean("live_b8_enabled",false)&&!prefs.getBoolean("dual",false)&&
   prefs.getBoolean(HandoffVisualPolicy.KEY,false)&&LiveAngles.fresh()&&LiveAngles.effectAllowed&&(angle<=0f||angle>=open)
  val now=SystemClock.elapsedRealtime()
  if(!calm){calmSince=0;return}
  if(calmSince==0L){calmSince=now;return}
  if(now-calmSince<CALM_MS)return
  B8PanelGeometry.initialize(host)
  val sizes=B8PanelGeometry.storedPanels(0).filterKeys{PanelIdentityPolicy.known(it)}.values.distinct()
  if(sizes.size<2){calmSince=0;return} /* Never folded yet: the panels are learned during the first fold. */
  running=true
  worker.execute{
   val started=SystemClock.elapsedRealtime();val report=StringBuilder();var failed=false
   val ok=try{sizes.all{warm(host,it.x,it.y,open,report)}}catch(e:Exception){failed=true;report.append(' ').append(e.javaClass.simpleName).append(": ").append(e.message);false}
   main.post{
    running=false;calmSince=0;if(failed)attempts++ /* A fold that interrupts it is not a failure: try again later. */;finished=ok||attempts>=3
    RecoveryLog.add("B8 GLASS_WARMUP ok=$ok panels=${sizes.size} attempt=$attempts elapsedMs=${SystemClock.elapsedRealtime()-started}$report")
    if(BuildConfig.DEBUG)android.util.Log.i("FoldWarmup","ok=$ok panels=${sizes.size} attempt=$attempts elapsedMs=${SystemClock.elapsedRealtime()-started}$report")
   }
  }
 }

 private fun <T> onMain(block:()->T):T{
  var value:Result<T>?=null;val done=CountDownLatch(1)
  main.post{value=runCatching(block);done.countDown()}
  check(done.await(10,TimeUnit.SECONDS)){"main thread busy"}
  return value!!.getOrThrow()
 }

 /** One panel: the same steps, in the same order, as an app opening on it (frosted placeholder, dissolve, app image). */
 private fun warm(host:StandaloneService,width:Int,height:Int,open:Float,report:StringBuilder):Boolean{
  val inner=minOf(width,height).toFloat()/maxOf(width,height)>.7f
  val image=picture(width,height);val other=picture(height/2,width/2)
  val program=RuntimeShader(FoldGlassShader.source)
  val effect=onMain{FrostSurface(host,standardAnimation=true,preparedProgram=program).also{it.layout(0,0,width,height)}}
  val preview=FoldPreview(other,width,height,0,true)
  val buffer=HardwareBuffer.create(width,height,HardwareBuffer.RGBA_8888,1,HardwareBuffer.USAGE_GPU_COLOR_OUTPUT or HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE)
  val renderer=HardwareBufferRenderer(buffer);val node=RenderNode("Fold glass warm-up").apply{setPosition(0,0,width,height)}
  renderer.setContentRoot(node)
  report.append(if(inner)" inner=" else " cover=")
  try{
   /* Pose, app image ready. Inside the dissolve the placeholder and the app image are drawn together. */
   val steps=if(inner)listOf(45f to false,100f to false,100f to true,102f to true,45f to true) else listOf(100f to false,100f to true,102f to true)
   for((angle,ready) in steps){
    val drawn=onMain{
     if(B8Presentation.ownsRendering())return@onMain false /* A fold began: give way at once. */
     val canvas=node.beginRecording()
     try{
      canvas.drawColor(Color.BLACK)
      preview.draw(canvas,image,ready,angle,open){target,frame,style->
       effect.configureStandardSnapshot(frame,angle,angle,inner,0)
       check(effect.drawComposite(target,frame,style)){"glass draw refused"}
      }
     }finally{node.endRecording()}
     true
    }
    if(!drawn){report.append("interrupted");return false}
    val at=SystemClock.elapsedRealtime();val finished=CountDownLatch(1)
    renderer.obtainRenderRequest().setColorSpace(ColorSpace.get(ColorSpace.Named.SRGB)).draw({it.run()}){result->
     runCatching{result.fence.awaitForever();result.fence.close()};finished.countDown()
    }
    check(finished.await(20,TimeUnit.SECONDS)){"GPU did not answer"}
    report.append(SystemClock.elapsedRealtime()-at).append(',')
    SystemClock.sleep(30)
   }
   return true
  }finally{
   renderer.close();node.discardDisplayList();buffer.close()
   main.post{preview.close();effect.releaseEmbedded()}
  }
 }

 private fun picture(width:Int,height:Int):GlassFrame{
  val w=maxOf(1,width/8);val h=maxOf(1,height/8)
  val bitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888).apply{eraseColor(Color.GRAY)}
  return GlassFrame(bitmap,width,height,SystemClock.elapsedRealtime(),levels=GlassFrames.blurLevels(bitmap))
 }
}
