package org.fold.live

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Display
import java.util.concurrent.Executors

/**
 * The incoming Home picture supplied by Folio, when Folio is the default Home.
 *
 * Capturing a launcher right after a fold catches it while Android still fades it in (HOME_CONTENT_FADED),
 * so the incoming half of the animation stayed black. Folio instead keeps a picture of its own settled Home for
 * each screen size and rotation (taken while that screen was last in use) and serves it through a provider that
 * only apps signed with the same key may read (signature permission com.mccal.folio.permission.HOME_SNAPSHOT).
 * Any failure returns null and the caller uses the normal capture.
 */
internal object FolioHomeSnapshot {
 private val FOLIO=setOf("com.mccal.folio","com.mccal.folio.dev")
 private val worker=Executors.newSingleThreadExecutor()
 private val main=Handler(Looper.getMainLooper())
 @Volatile var status="Folio Home picture: not used yet";private set

 fun homePackage(context:Context):String?=runCatching{
  context.packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),0)?.activityInfo?.packageName
 }.getOrNull()

 /** True when the default Home is Folio, so its own pictures can be asked for. */
 fun available(context:Context)=homePackage(context) in FOLIO

 /** Loads Folio's picture for [display]'s current size and rotation off the main thread; [done] runs on the main thread. */
 fun load(context:Context,physical:String,display:Display,blur:Boolean,done:(GlassFrame?,String)->Unit)=
  loadSized(context,physical,B8PanelGeometry.size(display),display.rotation,display.displayId,blur,done)

 /** Same as [load] for a panel that Android does not list right now (powered off): size and rotation come from the stored panel geometry. */
 fun loadSized(context:Context,physical:String,size:android.graphics.Point,rotation:Int,displayId:Int,blur:Boolean,done:(GlassFrame?,String)->Unit){
  val pkg=homePackage(context)
  if(pkg !in FOLIO){done(null,"Home is not Folio");return}
  val app=context.applicationContext
  worker.execute{
   val began=SystemClock.elapsedRealtime()
   var frame:GlassFrame?=null;var note:String
   var image:Bitmap?=null;var levels:List<Bitmap> = emptyList()
   try{
    val uri=Uri.parse("content://$pkg.homesnapshot/home/${size.x}x${size.y}_r$rotation")
    image=app.contentResolver.openFileDescriptor(uri,"r")?.use{fd->
     BitmapFactory.decodeFileDescriptor(fd.fileDescriptor,null,BitmapFactory.Options().apply{inPreferredConfig=Bitmap.Config.ARGB_8888})
    }?:error("picture unreadable")
    val bitmap=image!!
    val sample=Bitmap.createScaledBitmap(bitmap,64,64,true)
    val pixels=IntArray(4096)
    try{sample.getPixels(pixels,0,64,0,0,64,64)}finally{if(sample!==bitmap)sample.recycle()}
    val content=HomeContentPolicy.measure(pixels,64,64)
    levels=if(blur)GlassFrames.blurLevels(bitmap) else emptyList()
    // Start the GPU upload now so it does not land inside the first frame that draws them.
    bitmap.prepareToDraw();levels.forEach{it.prepareToDraw()}
    note="FOLIO_HOME_PICTURE ${bitmap.width}x${bitmap.height} for ${size.x}x${size.y} r$rotation loadMs=${SystemClock.elapsedRealtime()-began}; $content"
    frame=GlassFrame(bitmap,size.x,size.y,SystemClock.elapsedRealtime(),levels=levels,physicalId=physical,displayId=displayId,rotation=rotation,exclusions=note,homeContent=content)
   }catch(e:Exception){
    image?.recycle();levels.forEach{if(!it.isRecycled)it.recycle()}
    note="Folio Home picture unavailable for ${size.x}x${size.y} r$rotation: ${e.javaClass.simpleName} ${e.message}"
   }
   val result=frame;val message=note
   main.post{status=message;RecoveryLog.add("B8 $message");done(result,message)}
  }
 }
}
