package org.fold.live;
import android.content.*;
/** Restart only saved user-enabled work after update or normal boot. */
public final class RestoreReceiver extends BroadcastReceiver {
 @Override public void onReceive(Context context,Intent intent){
  String action=intent.getAction();
  if(Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)||Intent.ACTION_BOOT_COMPLETED.equals(action)){
   UpdateJob.apply(context);FoldAwakeDefault.persist(context);FoldAwakeDefault.reconnect();org.fold.live.wallpaperlayer.WallpaperRestore.resume(context);
  }
 }
}
