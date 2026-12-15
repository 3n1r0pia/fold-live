package org.fold.live

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context

/** Runs about once a day, when the phone is online, and notifies about a newer release. */
class UpdateJob:JobService() {
 override fun onStartJob(params:JobParameters):Boolean{
  Thread{
   var retry=false
   try{
    if(UpdateChecker.enabled(this)){
     val outcome=UpdateChecker.check(this)
     val info=outcome.info
     if(info!=null&&UpdateChecker.markNotified(this,info))UpdateNotifier.show(this,info)
     retry=outcome.error!=null
    }
   }catch(ignored:Exception){}
   jobFinished(params,retry)
  }.start()
  return true
 }

 override fun onStopJob(params:JobParameters)=true

 companion object {
  private const val ID=7101

  /** Schedules or cancels the daily check to match the saved switch. Safe to call often. */
  /* The update check is a convenience: if Android refuses the job it must never stop the app from starting. */
  @JvmStatic fun apply(context:Context){
   try{
    val scheduler=context.getSystemService(JobScheduler::class.java)?:return
    if(!UpdateChecker.enabled(context)){scheduler.cancel(ID);return}
    if(scheduler.getPendingJob(ID)!=null)return
    scheduler.schedule(
     JobInfo.Builder(ID,ComponentName(context,UpdateJob::class.java))
      .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
      .setPeriodic(UpdateChecker.DAY_MS)
      .setPersisted(true)
      .build(),
    )
   }catch(e:RuntimeException){
    android.util.Log.w("FoldLive","Daily update check not scheduled: "+e.message)
   }
  }
 }
}
