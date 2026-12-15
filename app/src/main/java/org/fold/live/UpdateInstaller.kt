package org.fold.live

import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Downloads the new APK, checks that it is really this app signed with the same key, and hands
 * it to Android's installer. Android may still ask the user to confirm the update.
 */
internal object UpdateInstaller {
 /** One line shown on the Home tab while an update is in progress. */
 var status by mutableStateOf("")
 var busy by mutableStateOf(false)

 private fun folder(context:Context)=File(context.cacheDir,"update")

 /** Removes a downloaded file that is no longer needed. */
 fun cleanup(context:Context){runCatching{folder(context).deleteRecursively()}}

 /** Starts the update the user approved. Needs the "install unknown apps" permission once. */
 fun start(activity:Activity,info:UpdateInfo){
  if(busy)return
  if(!activity.packageManager.canRequestPackageInstalls()){
   status="Allow Fold Live to install updates, then tap Update again."
   activity.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+activity.packageName)))
   return
  }
  val context=activity.applicationContext
  busy=true
  status="Downloading…"
  Thread{
   try{
    val file=download(context,info)
    status="Checking the file…"
    verify(context,file)
    status="Installing…"
    install(context,file)
   }catch(e:Exception){
    cleanup(context)
    status="Update failed: "+(e.message?:e.javaClass.simpleName)
    busy=false
   }
  }.start()
 }

 @Throws(IOException::class)
 private fun download(context:Context,info:UpdateInfo):File{
  if(!info.apkUrl.startsWith("https://"))throw IOException("The download address is not secure")
  val target=File(folder(context),"FoldLive-update.apk")
  target.parentFile?.mkdirs()
  target.delete()
  val connection=URL(info.apkUrl).openConnection() as HttpURLConnection
  try{
   connection.connectTimeout=15_000
   connection.readTimeout=30_000
   connection.setRequestProperty("User-Agent","FoldLive-update-check")
   if(connection.responseCode!=200)throw IOException("Download answered ${connection.responseCode}")
   val total=if(info.size>0)info.size else connection.contentLengthLong
   val digest=MessageDigest.getInstance("SHA-256")
   var done=0L
   var shown=-1
   connection.inputStream.use{input->
    target.outputStream().use{output->
     val buffer=ByteArray(64*1024)
     while(true){
      val read=input.read(buffer)
      if(read<0)break
      output.write(buffer,0,read)
      digest.update(buffer,0,read)
      done+=read
      if(total>0){
       val percent=(done*100/total).toInt()
       if(percent!=shown){shown=percent;status="Downloading… $percent%"}
      }
     }
    }
   }
   if(info.size>0&&done!=info.size)throw IOException("The download is incomplete")
   val actual=digest.digest().joinToString(""){"%02x".format(it)}
   if(info.sha256.isNotEmpty()&&!actual.equals(info.sha256,ignoreCase=true))throw IOException("The download does not match GitHub's checksum")
  }catch(e:Exception){
   target.delete()
   throw e
  }finally{connection.disconnect()}
  return target
 }

 /** The file must be this app, newer, and signed with the same key as the installed one. */
 @Throws(IOException::class)
 private fun verify(context:Context,file:File){
  val pm=context.packageManager
  val archive=pm.getPackageArchiveInfo(file.path,PackageManager.GET_SIGNING_CERTIFICATES)
   ?:throw IOException("The file is not a valid app")
  if(archive.packageName!=context.packageName)throw IOException("This file is for a different app (${archive.packageName})")
  val installed=pm.getPackageInfo(context.packageName,PackageManager.GET_SIGNING_CERTIFICATES)
  if(archive.longVersionCode<=installed.longVersionCode)throw IOException("The file is not newer than the installed app")
  val mine=signers(installed)
  val theirs=signers(archive)
  if(mine.isEmpty()||mine!=theirs)throw IOException("The file is signed with a different key")
 }

 private fun signers(info:PackageInfo):Set<String>{
  val signing=info.signingInfo?:return emptySet()
  val certificates=if(signing.hasMultipleSigners())signing.apkContentsSigners else signing.signingCertificateHistory
  return certificates.orEmpty().map{signature->
   MessageDigest.getInstance("SHA-256").digest(signature.toByteArray()).joinToString(""){"%02x".format(it)}
  }.toSet()
 }

 @Throws(IOException::class)
 private fun install(context:Context,file:File){
  val installer=context.packageManager.packageInstaller
  val params=PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
  params.setAppPackageName(context.packageName)
  params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
  val id=installer.createSession(params)
  installer.openSession(id).use{session->
   file.inputStream().use{input->
    session.openWrite("base.apk",0,file.length()).use{output->
     input.copyTo(output)
     session.fsync(output)
    }
   }
   val result=PendingIntent.getBroadcast(
    context,id,
    Intent(context,UpdateInstallReceiver::class.java).setPackage(context.packageName),
    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
   )
   session.commit(result.intentSender)
  }
 }
}

/** Receives Android's answer about the install: asks the user to confirm, or reports the result. */
class UpdateInstallReceiver:BroadcastReceiver() {
 override fun onReceive(context:Context,intent:Intent){
  when(intent.getIntExtra(PackageInstaller.EXTRA_STATUS,PackageInstaller.STATUS_FAILURE)){
   PackageInstaller.STATUS_PENDING_USER_ACTION->{
    val confirm=intent.getParcelableExtra(Intent.EXTRA_INTENT,Intent::class.java)
    if(confirm!=null){
     UpdateInstaller.status="Confirm the update on the screen."
     confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
     runCatching{context.startActivity(confirm)}
    }
   }
   PackageInstaller.STATUS_SUCCESS->{
    UpdateInstaller.cleanup(context)
    UpdateInstaller.status="Updated."
    UpdateInstaller.busy=false
   }
   PackageInstaller.STATUS_FAILURE_ABORTED->{
    UpdateInstaller.cleanup(context)
    UpdateInstaller.status="Update cancelled."
    UpdateInstaller.busy=false
   }
   else->{
    UpdateInstaller.cleanup(context)
    UpdateInstaller.status="Update failed: "+(intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)?:"unknown reason")
    UpdateInstaller.busy=false
   }
  }
 }
}
