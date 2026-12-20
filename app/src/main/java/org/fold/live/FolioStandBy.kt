package org.fold.live

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import java.util.concurrent.Executors

/**
 * Whether StandBy 2 is on in Folio, read through Folio's provider (content://<folio>.homesnapshot/standby). While it is,
 * "Stop animation when held still" is on by itself and the switch cannot be turned off (see [HingePausePolicy.resumeOnMovement]).
 * False when Folio is not the Home, has StandBy 2 off, or does not answer. Never blocks: the value is refreshed in the
 * background every few seconds.
 */
internal object FolioStandBy {
 private val worker=Executors.newSingleThreadExecutor()
 @Volatile private var on=false
 @Volatile private var lastAsk=-100000L

 /** True while Folio has StandBy 2 on (last known answer). */
 fun active(context:Context):Boolean{
  val now=SystemClock.elapsedRealtime()
  if(now-lastAsk>3000){
   lastAsk=now
   val app=context.applicationContext
   worker.execute{on=read(app)}
  }
  return on
 }

 private fun read(app:Context):Boolean=runCatching{
  val pkg=FolioHomeSnapshot.homePackage(app)?.takeIf{FolioHomeSnapshot.available(app)}?:return@runCatching false
  app.contentResolver.query(Uri.parse("content://$pkg.homesnapshot/standby"),null,null,null,null)?.use{c->
   c.moveToFirst()&&c.getInt(c.getColumnIndexOrThrow("standby2"))==1
  }?:false
 }.getOrDefault(false)
}
