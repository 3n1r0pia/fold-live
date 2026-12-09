package org.fold.live

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import java.util.concurrent.Executors

/**
 * The rounded screen corners chosen in Folio (Home > rounded corners and their size), read through Folio's provider
 * (content://<folio>.homesnapshot/corner). The animated windows are rounded the same way. 0 when Folio is not the Home,
 * has the corners off, or does not answer. Never blocks: the value is refreshed in the background every few seconds.
 */
internal object FolioCorner {
 private val worker=Executors.newSingleThreadExecutor()
 @Volatile private var px=0f
 @Volatile private var lastAsk=-100000L

 /** Corner radius in pixels to use right now (last known value). */
 fun radiusPx(context:Context):Float{
  val now=SystemClock.elapsedRealtime()
  if(now-lastAsk>3000){
   lastAsk=now
   val app=context.applicationContext
   worker.execute{px=read(app)}
  }
  return px
 }

 private fun read(app:Context):Float=runCatching{
  val pkg=FolioHomeSnapshot.homePackage(app)?.takeIf{FolioHomeSnapshot.available(app)}?:return@runCatching 0f
  app.contentResolver.query(Uri.parse("content://$pkg.homesnapshot/corner"),null,null,null,null)?.use{c->
   if(!c.moveToFirst())return@use 0f
   val on=c.getInt(c.getColumnIndexOrThrow("enabled"))==1
   val dp=c.getFloat(c.getColumnIndexOrThrow("radius_dp"))
   if(on&&dp.isFinite())dp.coerceIn(0f,200f)*app.resources.displayMetrics.density else 0f
  }?:0f
 }.getOrDefault(0f)
}
