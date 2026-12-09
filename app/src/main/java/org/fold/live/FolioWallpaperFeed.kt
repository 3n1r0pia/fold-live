package org.fold.live

import android.content.Context
import android.net.Uri
import org.fold.live.wallpaperlayer.WallpaperCrop
import org.fold.live.wallpaperlayer.WallpaperRestore
import org.json.JSONObject
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Keeps the wallpaper layer in step with Folio. There is no setting: when Folio is the Home app and
 * supplies a wallpaper (its own picture or one the user picked), that picture is copied for the
 * cover and inner screens and the layer shows it under the Home. Otherwise the layer stays off.
 * Folio serves the pictures through the same signature-protected provider as its Home picture.
 */
internal object FolioWallpaperFeed {
 private val FOLIO=setOf("com.mccal.folio","com.mccal.folio.dev")
 private const val ID_KEY="folio_wallpaper_identity"
 private const val COVER="wallpaper-folio-cover.jpg"
 private const val INNER="wallpaper-folio-inner.jpg"
 @Volatile private var busy=false
 @Volatile private var lastCheck=0L
 @Volatile var status="Folio wallpaper: not checked yet";private set

 /** Called from the background supervisor; cheap when nothing changed. Work runs off the calling thread. */
 fun sync(context:Context){
  val now=android.os.SystemClock.elapsedRealtime()
  if(busy||now-lastCheck<3000)return
  lastCheck=now;busy=true
  val app=context.applicationContext
  Thread({
   try{run(app)}catch(e:Exception){status="Folio wallpaper failed: ${e.javaClass.simpleName} ${e.message}"}finally{busy=false}
  },"Folio wallpaper feed").start()
 }

 private fun run(app:Context){
  val pkg=FolioHomeSnapshot.homePackage(app)?.takeIf{it in FOLIO}
  if(pkg==null){off(app,"Home is not Folio");return}
  val identity=queryIdentity(app,pkg)
  if(identity==null){status="Folio wallpaper: provider not answering";return}
  if(identity.isEmpty()){off(app,"Folio uses the Android wallpaper");return}
  val prefs=app.getSharedPreferences("standalone",0)
  val files=app.filesDir
  val current=prefs.getString(ID_KEY,"")==identity&&File(files,COVER).exists()&&File(files,INNER).exists()&&File(files,"photo.jpg").exists()
  if(!current){
   val sizes=panelSizes(app)
   if(sizes.first==null&&sizes.second==null){status="Folio wallpaper: screen sizes not known yet";return}
   val cover=sizes.first?.let{fetch(app,pkg,it.x,it.y,COVER)}
   val inner=sizes.second?.let{fetch(app,pkg,it.x,it.y,INNER)}
   val coverFile=cover?:inner?:run{status="Folio wallpaper: picture unavailable";return}
   val innerFile=inner?:coverFile
   /* A missing panel reuses the other panel's picture; the layer crops it to size. */
   if(cover==null)Files.copy(innerFile.toPath(),File(files,COVER).toPath(),StandardCopyOption.REPLACE_EXISTING)
   if(inner==null)Files.copy(coverFile.toPath(),File(files,INNER).toPath(),StandardCopyOption.REPLACE_EXISTING)
   val photo=File(files,"photo.jpg");val photoTmp=File(files,"photo.tmp")
   Files.copy(File(files,INNER).toPath(),photoTmp.toPath(),StandardCopyOption.REPLACE_EXISTING)
   Files.move(photoTmp.toPath(),photo.toPath(),StandardCopyOption.REPLACE_EXISTING)
   fun entry(file:String)=JSONObject().put("file",file).put("zoom",1.0).put("x",0.5).put("y",0.5)
   val manifest=JSONObject().put("legacyStamp",photo.lastModified()).put("cover",entry(COVER)).put("inner",entry(INNER))
   val tmp=File(files,"wallpaper-album.tmp")
   tmp.writeText(manifest.toString())
   Files.move(tmp.toPath(),File(files,"wallpaper-album.json").toPath(),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE)
   prefs.edit().putString(ID_KEY,identity).apply()
   RecoveryLog.add("Folio wallpaper copied for the layer: $identity")
  }
  if(!WallpaperRestore.enabled(app))try{WallpaperRestore.setEnabled(app,true)}catch(e:Exception){status="Folio wallpaper ready; waiting: ${e.message}";return}
  status="Folio wallpaper active: $identity"
 }

 private fun off(app:Context,why:String){
  status="Folio wallpaper off: $why"
  if(WallpaperRestore.enabled(app))try{WallpaperRestore.setEnabled(app,false)}catch(e:Exception){status+=" (${e.message})"}
 }

 /** Empty string = Folio draws no wallpaper of its own; null = Folio did not answer. */
 private fun queryIdentity(app:Context,pkg:String):String?=runCatching{
  app.contentResolver.query(Uri.parse("content://$pkg.homesnapshot/wallpaper/identity"),null,null,null,null)?.use{cursor->
   if(!cursor.moveToFirst())return@use ""
   val column=cursor.getColumnIndex("identity")
   if(column<0)null else cursor.getString(column).orEmpty()
  }
 }.getOrNull()

 /** Cover and inner panel size at rotation 0, taken from the geometry the animation already stored. */
 private fun panelSizes(app:Context):Pair<android.graphics.Point?,android.graphics.Point?>{
  B8PanelGeometry.initialize(app)
  val sizes=B8PanelGeometry.storedPanels(0).values
  return Pair(sizes.firstOrNull{WallpaperCrop.cover(it.x,it.y)},sizes.firstOrNull{!WallpaperCrop.cover(it.x,it.y)})
 }

 private fun fetch(app:Context,pkg:String,width:Int,height:Int,name:String):File?{
  val target=File(app.filesDir,name);val tmp=File(app.filesDir,"$name.tmp")
  return runCatching{
   val uri=Uri.parse("content://$pkg.homesnapshot/wallpaper/${width}x${height}_r0")
   app.contentResolver.openInputStream(uri)?.use{input->tmp.outputStream().use{input.copyTo(it)}}?:return null
   if(tmp.length()<1024)return null
   Files.move(tmp.toPath(),target.toPath(),StandardCopyOption.REPLACE_EXISTING)
   target
  }.getOrNull().also{tmp.delete()}
 }
}
