package org.fold.live

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** A release published on GitHub that can replace the installed app. */
internal data class UpdateInfo(
 val tag:String,
 val version:String,
 val apkUrl:String,
 val size:Long,
 val sha256:String,
 val notes:String,
)

/** Result of one check. `info` is set only when a newer version exists. */
internal class UpdateOutcome(val info:UpdateInfo?,val error:String?)

/**
 * Asks GitHub once in a while whether the newest public release is newer than this app.
 * Only the release list of the Fold Live repository is requested. Nothing about the user
 * or the phone is sent (GitHub still sees the network address, like any web request).
 */
internal object UpdateChecker {
 private const val LATEST_URL="https://api.github.com/repos/3n1r0pia/fold-live/releases/latest"
 private const val PREFS="updates"
 const val DAY_MS=24L*60*60*1000

 /** What the Home tab shows. Null when nothing newer is known. */
 val pendingState=mutableStateOf<UpdateInfo?>(null)

 private fun prefs(context:Context)=context.getSharedPreferences(PREFS,Context.MODE_PRIVATE)

 /** Only the GitHub build updates itself; the Play build never does. */
 val available=!BuildConfig.IS_PLAY

 fun enabled(context:Context)=available&&prefs(context).getBoolean("enabled",true)
 fun setEnabled(context:Context,on:Boolean){prefs(context).edit().putBoolean("enabled",on).apply()}
 fun lastCheck(context:Context)=prefs(context).getLong("lastCheck",0L)

 /** Loads the saved result into [pendingState]; forgets it once the app has been updated. */
 fun load(context:Context){
  val saved=prefs(context).getString("pending",null)
  val info=saved?.let{runCatching{fromJson(JSONObject(it))}.getOrNull()}
  pendingState.value=if(info!=null&&UpdateVersion.isNewer(info.tag,BuildConfig.VERSION_NAME))info else null
 }

 /** Remembers that the user was told about this version; true the first time only. */
 fun markNotified(context:Context,info:UpdateInfo):Boolean{
  val p=prefs(context)
  if(p.getString("notifiedTag","")==info.tag)return false
  p.edit().putString("notifiedTag",info.tag).apply()
  return true
 }

 /** Blocking network call: run it away from the main thread. */
 fun check(context:Context):UpdateOutcome{
  return try{
   val latest=fetchLatest()
   val p=prefs(context).edit().putLong("lastCheck",System.currentTimeMillis())
   val newer=latest?.takeIf{UpdateVersion.isNewer(it.tag,BuildConfig.VERSION_NAME)}
   if(newer!=null)p.putString("pending",toJson(newer).toString()) else p.remove("pending")
   p.apply()
   pendingState.value=newer
   UpdateOutcome(newer,null)
  }catch(e:Exception){
   UpdateOutcome(null,e.message?:e.javaClass.simpleName)
  }
 }

 /** Checks when a day has passed since the last successful check. */
 fun checkIfStale(context:Context):UpdateOutcome?{
  if(!enabled(context))return null
  if(System.currentTimeMillis()-lastCheck(context)<DAY_MS)return null
  return check(context)
 }

 @Throws(IOException::class)
 private fun fetchLatest():UpdateInfo?{
  val connection=URL(LATEST_URL).openConnection() as HttpURLConnection
  try{
   connection.connectTimeout=15_000
   connection.readTimeout=20_000
   connection.setRequestProperty("Accept","application/vnd.github+json")
   connection.setRequestProperty("User-Agent","FoldLive-update-check")
   val code=connection.responseCode
   if(code==404)return null
   if(code!=200)throw IOException("GitHub answered $code")
   val body=connection.inputStream.use{it.readBytes().toString(Charsets.UTF_8)}
   return parse(JSONObject(body))
  }finally{connection.disconnect()}
 }

 /** Picks the first .apk attached to the release. The installer re-checks the file itself. */
 internal fun parse(release:JSONObject):UpdateInfo?{
  if(release.optBoolean("draft")||release.optBoolean("prerelease"))return null
  val tag=release.optString("tag_name")
  val assets=release.optJSONArray("assets")?:return null
  for(index in 0 until assets.length()){
   val asset=assets.getJSONObject(index)
   if(!asset.optString("name").endsWith(".apk",ignoreCase=true))continue
   val url=asset.optString("browser_download_url")
   /* Only files hosted in this project's own releases are ever downloaded. */
   if(!url.startsWith("https://github.com/3n1r0pia/fold-live/releases/download/"))continue
   val digest=asset.optString("digest").removePrefix("sha256:").lowercase()
   return UpdateInfo(
    tag=tag,
    version=UpdateVersion.parts(tag).joinToString(".").ifEmpty{tag},
    apkUrl=url,
    size=asset.optLong("size",0L),
    sha256=if(digest.matches(Regex("[0-9a-f]{64}")))digest else "",
    notes=release.optString("body").trim(),
   )
  }
  return null
 }

 private fun toJson(info:UpdateInfo)=JSONObject()
  .put("tag",info.tag).put("version",info.version).put("apkUrl",info.apkUrl)
  .put("size",info.size).put("sha256",info.sha256).put("notes",info.notes)

 private fun fromJson(json:JSONObject)=UpdateInfo(
  tag=json.getString("tag"),version=json.getString("version"),apkUrl=json.getString("apkUrl"),
  size=json.optLong("size",0L),sha256=json.optString("sha256"),notes=json.optString("notes"),
 )
}
