package org.fold.live

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

/** The notification that tells the user a new version exists. Tapping it opens the app. */
internal object UpdateNotifier {
 private const val CHANNEL="fold_update"
 private const val NOTIFICATION_ID=2203

 fun show(context:Context,info:UpdateInfo){
  if(context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return
  val manager=context.getSystemService(NotificationManager::class.java)
  manager.createNotificationChannel(NotificationChannel(CHANNEL,"App updates",NotificationManager.IMPORTANCE_DEFAULT))
  val open=PendingIntent.getActivity(
   context,0,
   Intent(context,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
   PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
  )
  val notification=android.app.Notification.Builder(context,CHANNEL)
   .setSmallIcon(android.R.drawable.stat_sys_download_done)
   .setContentTitle("Fold Live ${info.version} is available")
   .setContentText("Tap to open the app and update.")
   .setContentIntent(open)
   .setAutoCancel(true)
   .build()
  manager.notify(NOTIFICATION_ID,notification)
 }

 fun cancel(context:Context){context.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)}
}
