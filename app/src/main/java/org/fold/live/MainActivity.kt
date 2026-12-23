package org.fold.live
import android.content.*
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import kotlin.math.roundToInt

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
class MainActivity:ComponentActivity(){
 private var developerShortcut by mutableIntStateOf(0)
 fun openDeveloperSettings(){developerShortcut++}
 /* The update notice needs notification permission: ask once, never again. */
 private fun askNotificationOnce(){
  val saved=getSharedPreferences("updates",MODE_PRIVATE)
  if(saved.getBoolean("askedNotifications",false)||checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)==android.content.pm.PackageManager.PERMISSION_GRANTED)return
  saved.edit().putBoolean("askedNotifications",true).apply()
  requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),4401)
 }

 override fun onNewIntent(intent:Intent){super.onNewIntent(intent);setIntent(intent);if(intent.getBooleanExtra(DeveloperShortcut.EXTRA,false))openDeveloperSettings()}

 private val shizukuPermission=rikka.shizuku.Shizuku.OnRequestPermissionResultListener { code,result ->
  if(code==42)runOnUiThread {
   android.widget.Toast.makeText(this,if(result==0)"Shizuku authorized" else "Shizuku authorization denied. Enable Fold Live in Shizuku → Authorized applications.",android.widget.Toast.LENGTH_LONG).show()
  }
 }
 override fun onDestroy(){rikka.shizuku.Shizuku.removeRequestPermissionResultListener(shizukuPermission);super.onDestroy()}

 /** What Fold Live still needs to animate; empty when everything is in place. */
 private fun missingPermissions():List<String>{
  val out=ArrayList<String>()
  if(!RuntimeConsent.ready(this))out.add(getString(R.string.missing_consent))
  if(!Settings.canDrawOverlays(this))out.add(getString(R.string.missing_overlay))
  if(StandaloneService.instance==null)out.add(getString(R.string.missing_accessibility))
  return out
 }
 private fun startBackground(){
  if(!RuntimeControls.wanted(this))return
  // No notification permission request: the foreground service keeps running even when notifications are denied.
  startForegroundService(Intent(this,FoldBackgroundService::class.java))
 }
 private fun toast(text:String?){android.widget.Toast.makeText(this,text,android.widget.Toast.LENGTH_LONG).show()}
 private fun copy(label:String,text:String,done:String){getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(label,text));toast(done)}
 private fun repairSetup(){startActivity(Intent(this,SetupActivity::class.java).putExtra("repair",true))}
 private fun openPrivacy(){startActivity(Intent(this,PrivacyActivity::class.java))}
 private fun licenseTexts():String=assets.list("licenses").orEmpty().joinToString("\n\n"){name->assets.open("licenses/$name").bufferedReader().use{it.readText()}}

 override fun onCreate(savedInstanceState:Bundle?){
  super.onCreate(savedInstanceState)
  enableEdgeToEdge()
  if(intent.getBooleanExtra(DeveloperShortcut.EXTRA,false))openDeveloperSettings()
  rikka.shizuku.Shizuku.addRequestPermissionResultListener(shizukuPermission)
  if(FirstRun.required(this)){WhatsNew.markSeen(this);startActivity(Intent(this,SetupActivity::class.java));finish();return}
  if(UpdateChecker.enabled(this)){Thread{UpdateChecker.checkIfStale(applicationContext)}.start();askNotificationOnce()}
  setContent{
   FoldTheme{
    val prefs=remember{getSharedPreferences("standalone",0)}
    val scope=rememberCoroutineScope()
    var tab by rememberSaveable{mutableIntStateOf(0)}
    var shapeScreen by rememberSaveable{mutableIntStateOf(0)}
    var enabled by remember{mutableStateOf(prefs.getBoolean("enabled",false))}
    var motionGlass by remember{mutableStateOf(prefs.getBoolean("motion_glass",false))}
    var motionCoverGlass by remember{mutableStateOf(prefs.getBoolean("motion_glass_cover_enabled",false))}
    val legacyMotionStrength=remember{MotionGlassMath.safe(prefs.getFloat("motion_glass_projection_strength",1f),1f,0f,2f)}
    var motionCoverStrength by remember{mutableStateOf(MotionGlassMath.safe(prefs.getFloat("motion_glass_cover_strength",legacyMotionStrength),legacyMotionStrength,0f,2f))}
    var motionInnerStrength by remember{mutableStateOf(MotionGlassMath.safe(prefs.getFloat("motion_glass_inner_strength",legacyMotionStrength),legacyMotionStrength,0f,2f))}
    var motionSmoothing by remember{mutableStateOf(prefs.getFloat("motion_glass_smoothing",90f))}
    val developerAnchor=remember{BringIntoViewRequester()}
    var whatsNew by remember{mutableStateOf(WhatsNew.pending(this@MainActivity))}
    if(whatsNew)WhatsNewDialog(this@MainActivity){WhatsNew.markSeen(this@MainActivity);whatsNew=false}
    var updatesOn by remember{mutableStateOf(UpdateChecker.enabled(this@MainActivity))}
    var checkingUpdates by remember{mutableStateOf(false)}
    var updateResult by remember{mutableStateOf("")}
    var motionPredict by remember{mutableIntStateOf(prefs.getInt("motion_predict_mode",1).coerceIn(0,2))}
    var resumePauseMovement by remember{mutableStateOf(prefs.getBoolean(HingePausePolicy.RESUME_MOVEMENT_KEY,false))}
    var holdDelay by remember{mutableFloatStateOf(HingePausePolicy.holdDuration(prefs.getInt(HingePausePolicy.HOLD_KEY,HingePausePolicy.HOLD_MS.toInt()))/1000f)}
    var jitterDegrees by remember{mutableFloatStateOf(HingeJitterSettings.degrees(prefs))}
    var diagLogging by remember{mutableStateOf(DiagnosticLogging.saved(prefs))}
    LaunchedEffect(developerShortcut){
     if(developerShortcut>0){tab=2;repeat(3){withFrameNanos{}};developerAnchor.bringIntoView(Rect(0f,0f,1f,resources.displayMetrics.heightPixels*.75f))}
    }
    var fadeSmoothing by remember{mutableFloatStateOf(FadeSettings.smoothing(prefs.getFloat("fade_smoothing_ms",FadeSettings.DEFAULT_SMOOTHING)))}
    var handoffAngle by remember{mutableFloatStateOf(HandoffSettings.angle(prefs.getFloat("handoff_angle",HandoffSettings.DEFAULT)))}
    var fadeGradualness by remember{mutableFloatStateOf(FadeSettings.gradualness(prefs.getFloat("fade_gradualness",FadeSettings.DEFAULT_GRADUALNESS)))}
    var earlyStretch by remember{mutableFloatStateOf(prefs.getFloat("early_stretch",2.7f).let{if(it.isFinite())it.coerceIn(0f,3f)/3f else .9f})}
    var endStretch by remember{mutableFloatStateOf(prefs.getFloat("end_stretch",1.25f).let{if(it.isFinite())it.coerceIn(.8f,1.5f) else 1.25f})}
    var enhancedEnd by remember{mutableStateOf(prefs.getBoolean("enhanced_end_stretch",true))}
    var coverVertical by remember{mutableFloatStateOf(prefs.getFloat("cover_vertical_compression",.9f).let{if(it.isFinite())it.coerceIn(0f,2f) else .9f})}
    var innerVertical by remember{mutableFloatStateOf(prefs.getFloat("inner_vertical_compression",.4f).let{if(it.isFinite())it.coerceIn(0f,2f) else .4f})}
    var startupEasing by remember{mutableStateOf(prefs.getBoolean("startup_easing",true))}
    var innerEarlyStretch by remember{mutableFloatStateOf(prefs.getFloat("inner_early_stretch",.9f).let{if(it.isFinite())it.coerceIn(0f,3f)/3f else .3f})}
    var innerEndStretch by remember{mutableFloatStateOf(prefs.getFloat("inner_end_stretch",.6f).let{if(it.isFinite())it.coerceIn(0f,1.5f) else .6f})}
    var innerEnhancedEnd by remember{mutableStateOf(prefs.getBoolean("inner_enhanced_end_stretch",true))}
    var innerStartupEasing by remember{mutableStateOf(prefs.getBoolean("inner_startup_easing",true))}
    var antialiasStrength by remember{mutableFloatStateOf(RenderQuality.antialias(prefs.getFloat("antialias_strength",.35f)))}
    var blurStrength by remember{mutableFloatStateOf(RenderQuality.blur(prefs.getFloat("blur_strength",RenderQuality.DEFAULT_BLUR)))}
    var bookOpening by remember{mutableStateOf(BookOpening.enabled(prefs))}
    var blurGlass by remember{mutableStateOf(RenderQuality.blurGlass(prefs))}
    var liquidGlass by remember{mutableFloatStateOf(RenderQuality.liquid(prefs.getFloat("liquid_glass",RenderQuality.DEFAULT_LIQUID)))}
    var closedThreshold by remember{mutableFloatStateOf(FoldThreshold.sanitizeClosed(prefs.getFloat("closed_threshold",2f)))}
    var threshold by remember{mutableFloatStateOf(FoldThreshold.sanitize(prefs.getFloat("open_threshold",172f)))}
    var status by remember{mutableStateOf("Connecting…")}
    var rotationRepair by remember{mutableStateOf("")}
    var repairingRotation by remember{mutableStateOf(false)}
    var exporting by remember{mutableStateOf(false)}
    var missing by remember{mutableStateOf(missingPermissions())}
    var awake by remember{mutableStateOf(FoldAwakeDefault.enabled(this@MainActivity))}
    var licenses by remember{mutableStateOf<String?>(null)}
    var advancedControls by remember{mutableStateOf(prefs.getBoolean("advanced_controls",false))}
    var advancedWarning by rememberSaveable{mutableStateOf(false)}
    // Width % (50-200, default 100) -> lg_bevel = pct/100; Intensity % (0-100, default 50) -> lg_strength = pct/50.
    // The corner roundness follows the width (FoldGlass.kt). Same limits as FoldGlass.kt.
    var lgWidth by remember{mutableFloatStateOf((prefs.getFloat("lg_bevel",1f).let{if(it.isFinite())it.coerceIn(.5f,2f) else 1f}*100f).roundToInt().toFloat())}
    var lgIntensity by remember{mutableFloatStateOf((prefs.getFloat("lg_strength",2f).let{if(it.isFinite())it.coerceIn(0f,2f) else 2f}*50f).roundToInt().toFloat())}
    var shizukuOk by remember{mutableStateOf(false)}
    var folioOk by remember{mutableStateOf(false)}
    var folioState by remember{mutableIntStateOf(0)}
    var deviceOk by remember{mutableStateOf(false)}
    /* StandBy 2 is on in Folio: "Stop animation when held still" is then on and cannot be turned off */
    var standByLocked by remember{mutableStateOf(false)}
    LaunchedEffect(Unit){while(true){missing=missingPermissions();enabled=prefs.getBoolean("enabled",false);status=LiveAngles.status+"\n"+LiveAngles.handoffStatus
     shizukuOk=runCatching{PrivilegedAccess.pingBinder()&&PrivilegedAccess.checkSelfPermission()==0}.getOrDefault(false)
     /* 0 ok, 1 Folio not installed, 2 installed but not the Home app, 3 anything else; extra folio_sim=1..3 simulates a case (adb: am start -S ... --ei folio_sim 1) */
     folioState=intent?.getIntExtra("folio_sim",-1)?.takeIf{it in 0..3}?:when{
      !listOf("com.mccal.folio","com.mccal.folio.dev").any{p->runCatching{packageManager.getPackageInfo(p,0)}.isSuccess}->1
      !FolioHomeSnapshot.available(this@MainActivity)->2
      FolioWallpaperFeed.status.let{it.contains("not answering")||it.contains("failed")}->3
      else->0}
     folioOk=folioState==0
     standByLocked=FolioStandBy.active(this@MainActivity)
     deviceOk=LiveAngles.fresh()&&missing.isEmpty()
     delay(600)}}
    BackHandler(enabled=tab!=0){tab=0}
    fun restart(){startBackground();StandaloneService.instance?.restart()}
    fun booleanSetting(key:String,value:Boolean){prefs.edit().putBoolean(key,value).apply();restart()}
    fun save(key:String,value:Float){prefs.edit().putFloat(key,value).apply();restart()}
    fun setEnabled(on:Boolean){
     if(on && !RuntimeConsent.ready(this@MainActivity))openPrivacy()
     else if(on && (!Settings.canDrawOverlays(this@MainActivity) || StandaloneService.instance==null))repairSetup()
     else{enabled=on;booleanSetting("enabled",on)}
    }
    // Blur Glass and Liquid Glass cannot be on together: choosing one turns the other off.
    fun setBlur(on:Boolean){
     blurGlass=on
     val edit=prefs.edit().putBoolean("blur_glass",on)
     if(on){liquidGlass=0f;edit.putFloat("liquid_glass",0f);if(blurStrength<=0f){blurStrength=RenderQuality.DEFAULT_BLUR;edit.putFloat("blur_strength",blurStrength)}}
     edit.apply();restart()
    }
    fun setLiquid(on:Boolean){
     liquidGlass=if(on)1f else 0f;val edit=prefs.edit().putFloat("liquid_glass",liquidGlass)
     if(on){blurGlass=false;edit.putBoolean("blur_glass",false)}
     edit.apply();restart()
    }
    fun glassStyle()=if(blurGlass)STYLE_BLUR else if(liquidGlass>0f)STYLE_LIQUID else STYLE_CLEAR
    fun chooseStyle(style:Int){
     if(style==glassStyle())return
     when(style){STYLE_BLUR->setBlur(true);STYLE_LIQUID->setLiquid(true);else->{blurGlass=false;liquidGlass=0f;prefs.edit().putBoolean("blur_glass",false).putFloat("liquid_glass",0f).apply();restart()}}
    }
    val blurSlider:@Composable ()->Unit={
     SliderRow("Blur amount","${(blurStrength*100).roundToInt()}%",blurStrength,0f..3f,{blurStrength=it},{save("blur_strength",blurStrength)},
      help="Softens pixelation, especially on the inner screen. Default: 300% (maximum).",onReset={blurStrength=RenderQuality.DEFAULT_BLUR;save("blur_strength",blurStrength)})
    }
    val intensitySlider:@Composable ()->Unit={
     SliderRow(stringResource(R.string.glass_lab_intensity),"${lgIntensity.roundToInt()}%",lgIntensity,0f..100f,{lgIntensity=it.roundToInt().toFloat()},{save("lg_strength",(lgIntensity/50f).coerceIn(0f,2f))},
      onReset={lgIntensity=100f;save("lg_strength",2f)})
    }

    val homeTab:@Composable ()->Unit={
     FoldServiceWarning()
     /* A newer release exists on GitHub (GitHub build only): one tap downloads, checks and installs it. */
     UpdateChecker.pendingState.value?.let{update->
      SettingsCard("Update available","Fold Live ${update.version} is ready to install."){
       if(UpdateInstaller.status.isNotEmpty())Text(UpdateInstaller.status,style=MaterialTheme.typography.bodySmall)
       Button(enabled=!UpdateInstaller.busy,onClick={UpdateInstaller.start(this@MainActivity,update)}){Text("Update now")}
      }
     }
     SettingsCard("",""){
      SwitchRow(stringResource(R.string.ui_animation),enabled){setEnabled(it)}
      if(enabled){
       StatusCheck(stringResource(R.string.check_shizuku),shizukuOk,stringResource(R.string.check_shizuku_help))
       StatusCheck(stringResource(R.string.check_folio),folioOk,stringResource(when(folioState){1->R.string.check_folio_missing;2->R.string.check_folio_not_home;else->R.string.check_folio_help}))
       StatusCheck(stringResource(R.string.check_device),deviceOk,if(missing.isNotEmpty())stringResource(R.string.check_device_permissions) else LiveAngles.status.lineSequence().first())
      }else Text("Off · your phone uses its normal display behavior",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
     }
     Text(stringResource(R.string.ui_your_motion),Modifier.padding(top=6.dp),style=MaterialTheme.typography.titleLarge)
     FoldMotionPicker(bookOpening){bookOpening=it;booleanSetting(BookOpening.KEY,it)}
     Text(stringResource(R.string.ui_your_glass),Modifier.padding(top=6.dp),style=MaterialTheme.typography.titleLarge)
     GlassStylePicker(listOf(stringResource(R.string.ui_glass_clear),stringResource(R.string.ui_glass_blur),stringResource(R.string.ui_glass_liquid)),glassStyle()){chooseStyle(it)}
     // Shown only while something Fold Live needs is missing (first launch goes through SetupActivity).
     if(missing.isNotEmpty()){
      SettingsCard(stringResource(R.string.permissions_needed_title),stringResource(R.string.permissions_needed_subtitle)){
       missing.forEach{Text("• "+it,style=MaterialTheme.typography.bodyMedium)}
       Button(onClick={if(!RuntimeConsent.ready(this@MainActivity))openPrivacy() else repairSetup()}){Text(stringResource(R.string.permissions_fix))}
      }
     }
     /* Folio problem card: 1 not installed, 2 not the Home app, 3 not answering */
     if(enabled&&folioState!=0){
      SettingsCard(stringResource(R.string.folio_card_title),stringResource(when(folioState){1->R.string.check_folio_missing;2->R.string.check_folio_not_home;else->R.string.check_folio_contact_text})){
       Button(onClick={
        val view:(String)->Unit={u->runCatching{startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse(u)))}}
        when(folioState){1->view(FOLIO_RELEASES_URL);2->runCatching{startActivity(android.content.Intent(android.provider.Settings.ACTION_HOME_SETTINGS))};else->view(ISSUES_URL)}
       }){Text(stringResource(when(folioState){1->R.string.check_folio_download;2->R.string.check_folio_choose_home;else->R.string.check_folio_contact}))}
      }
     }
     if(enabled && status.startsWith("Waiting for fresh wallpaper angles")){
      SettingsCard("No live hinge angles yet","Shizuku is connected, but Samsung’s wallpaper has not supplied fresh angles."){
       Text("Move the hinge with the phone unlocked. If this remains, repair the required wallpaper setup. A custom photo alone does not provide angles.")
       Button(onClick={repairSetup()}){Text("Repair wallpaper & check permissions")}
       OutlinedButton(onClick={ShizukuAccess.show(this@MainActivity,ShizukuAccess.report(this@MainActivity))}){Text("Connection report")}
      }
     }
     if(enabled && (status.contains("helper",ignoreCase=true)||status.contains("timed out",ignoreCase=true)) && !LiveAngles.fresh()){
      SettingsCard("Animation is waiting for a helper","Shizuku can be running while the Fold Live helper is still disconnected."){
       Button(onClick={FoldBackgroundService.reconnectHelpers(this@MainActivity)}){Text("Reconnect helpers")}
       Text("Allow up to 35 seconds. If the helpers still time out, stop and start Shizuku, then return here.",style=MaterialTheme.typography.bodySmall)
      }
     }
     DeviceProfileChoice{repairSetup()}
    }

    val effectTab:@Composable ()->Unit={
     SettingsCard(stringResource(R.string.ui_glass),stringResource(R.string.ui_glass_subtitle)){
      SwitchRow(stringResource(R.string.blur_glass_toggle),blurGlass,help=stringResource(R.string.blur_glass_toggle_help)){setBlur(it)}
      if(blurGlass)blurSlider()
      SwitchRow(stringResource(R.string.liquid_glass_toggle),liquidGlass>0f,help=stringResource(R.string.liquid_glass_toggle_help)){setLiquid(it)}
      if(liquidGlass>0f){
       SliderRow(stringResource(R.string.glass_lab_width),"${lgWidth.roundToInt()}%",lgWidth,50f..200f,{lgWidth=it.roundToInt().toFloat()},{save("lg_bevel",(lgWidth/100f).coerceIn(.5f,2f))},
        onReset={lgWidth=100f;save("lg_bevel",1f)})
       intensitySlider()
      }
      // Lightweight texture-filtering anti-aliasing is always on; only its strength is adjustable.
      SliderRow("Anti-aliasing strength","${(antialiasStrength*100).roundToInt()}%",antialiasStrength,.2f..0.5f,{antialiasStrength=it},{save("antialias_strength",antialiasStrength)},
       help="Smooths jagged edges and text while the image is bent by the glass. Higher is smoother but slightly softer. Default: 35%.",onReset={antialiasStrength=.35f;save("antialias_strength",.35f)})
     }

     SettingsCard(stringResource(R.string.ui_motion),""){
      // One switch for both screens; it writes the inner (motion_glass) and cover (motion_glass_cover_enabled) flags together.
      SwitchRow(stringResource(R.string.motion_glass_title),motionGlass||motionCoverGlass,help=stringResource(R.string.motion_glass_help)){
       motionGlass=it;motionCoverGlass=it
       prefs.edit().putBoolean("motion_glass",it).putBoolean("motion_glass_cover_enabled",it).apply()
       if(!it)MotionGlass.stop()
      }
      if(motionGlass||motionCoverGlass){
       SliderRow(stringResource(R.string.motion_glass_inner_sensitivity),"${(motionInnerStrength*100).roundToInt()}%",motionInnerStrength,0f..2f,{motionInnerStrength=it},{prefs.edit().putFloat("motion_glass_inner_strength",motionInnerStrength).apply()})
       SliderRow(stringResource(R.string.motion_glass_cover_sensitivity),"${(motionCoverStrength*100).roundToInt()}%",motionCoverStrength,0f..2f,{motionCoverStrength=it},{prefs.edit().putFloat("motion_glass_cover_strength",motionCoverStrength).apply()})
       SliderRow(stringResource(R.string.motion_glass_smoothing),"${motionSmoothing.roundToInt()} ms",motionSmoothing,0f..300f,{motionSmoothing=it},{prefs.edit().putFloat("motion_glass_smoothing",motionSmoothing).apply()})
       Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
        OutlinedButton(onClick={MotionGlass.recenter()}){Text(stringResource(R.string.motion_glass_recenter))}
        TextButton(onClick={motionInnerStrength=1f;motionCoverStrength=1f;motionSmoothing=90f;prefs.edit().putFloat("motion_glass_inner_strength",1f).putFloat("motion_glass_cover_strength",1f).putFloat("motion_glass_smoothing",90f).apply();MotionGlass.recenter()}){Text(stringResource(R.string.motion_glass_reset))}
       }
      }
      SwitchRow("Motion prediction",motionPredict!=0,help="The hinge angle arrives only 25 times a second. When on, the animation guesses the movement between two readings (Balanced) so it feels smoother and reacts sooner. On by default."){motionPredict=if(it)1 else 0;prefs.edit().putInt("motion_predict_mode",motionPredict).apply()}
      SwitchRow("Stop animation when held still",resumePauseMovement||standByLocked,help="Off by default: the animation stays frozen while the hinge is still. On: after the delay below it ends on the normal screen, and starts again when you move the hinge by 5°."+(if(standByLocked)"\n\nAlways on while StandBy 2 is on in Folio." else ""),locked=standByLocked){resumePauseMovement=it;booleanSetting(HingePausePolicy.RESUME_MOVEMENT_KEY,it)}
      if(resumePauseMovement||standByLocked)SliderRow("Stop delay","%.1f s".format(holdDelay),holdDelay,.5f..5f,{holdDelay=it},{prefs.edit().putInt(HingePausePolicy.HOLD_KEY,(holdDelay*10).roundToInt()*100).apply()},
       help="How long the hinge must stay still before the animation stops. Default: 1.5 s.",onReset={holdDelay=1.5f;prefs.edit().putInt(HingePausePolicy.HOLD_KEY,HingePausePolicy.HOLD_MS.toInt()).apply()})
     }

     // Shape, hinge and timing sliders stay hidden until the Advanced switch is on (their saved values still apply).
     SettingsCard("",""){
      SwitchRow(stringResource(R.string.ui_advanced),advancedControls){
       if(it)advancedWarning=true else{advancedControls=false;prefs.edit().putBoolean("advanced_controls",false).apply()}
      }
      Text(stringResource(R.string.ui_advanced_subtitle),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
     }
     if(advancedWarning)AlertDialog(onDismissRequest={advancedWarning=false},title={Text(stringResource(R.string.ui_advanced_warning_title))},
      text={Text(stringResource(R.string.ui_advanced_warning))},
      confirmButton={TextButton(onClick={advancedWarning=false;advancedControls=true;prefs.edit().putBoolean("advanced_controls",true).apply()}){Text(stringResource(R.string.ui_advanced_accept))}},
      dismissButton={TextButton(onClick={advancedWarning=false}){Text(stringResource(android.R.string.cancel))}})
     if(advancedControls){
     SettingsCard(stringResource(R.string.ui_shape),stringResource(R.string.ui_shape_subtitle)){
      Segmented(listOf(stringResource(R.string.ui_cover_screen),stringResource(R.string.ui_inner_screen)),shapeScreen){shapeScreen=it}
      val verticalHelp="100% is the original top/bottom perspective; 0% removes compression and 200% doubles it."
      if(shapeScreen==0){
       SliderRow("Vertical compression","${(coverVertical*100).roundToInt()}%",coverVertical,0f..2f,{coverVertical=it},{save("cover_vertical_compression",coverVertical)},
        help=verticalHelp,onReset={coverVertical=.9f;save("cover_vertical_compression",.9f)})
       SliderRow("Early stretch","${(earlyStretch*100).roundToInt()}%",earlyStretch,0f..1f,{earlyStretch=it},{save("early_stretch",earlyStretch*3f)},
        help="Adds stretch earlier while preserving the ending and vertical perspective. Default: 90%.",onReset={earlyStretch=.9f;save("early_stretch",2.7f)})
       SwitchRow("Startup easing",startupEasing,help="Softens the first opening frames. Turn off to compare."){startupEasing=it;booleanSetting("startup_easing",it)}
       SwitchRow("Enhanced end stretch",enhancedEnd){enhancedEnd=it;booleanSetting("enhanced_end_stretch",it)}
       if(enhancedEnd){
        SliderRow("End stretch","${(endStretch*100).roundToInt()}%",endStretch,.8f..1.5f,{endStretch=it},{save("end_stretch",endStretch)},
         help="Range: 80–150%. Default: 125%. Changes the ending stretch, not the handoff angle.",onReset={endStretch=1.25f;save("end_stretch",1.25f)})
       }
      }else{
       SliderRow("Vertical compression","${(innerVertical*100).roundToInt()}%",innerVertical,0f..2f,{innerVertical=it},{save("inner_vertical_compression",innerVertical)},
        help=verticalHelp,onReset={innerVertical=.4f;save("inner_vertical_compression",.4f)})
       SliderRow("Early stretch","${(innerEarlyStretch*100).roundToInt()}%",innerEarlyStretch,0f..1f,{innerEarlyStretch=it},{save("inner_early_stretch",innerEarlyStretch*3f)},
        help="Changes how early inner content stretches. Independent of the cover screen. Default: 30%.",onReset={innerEarlyStretch=.3f;save("inner_early_stretch",.9f)})
       SwitchRow("Startup easing",innerStartupEasing,help="Softens the inner animation near fully open, in both directions."){innerStartupEasing=it;booleanSetting("inner_startup_easing",it)}
       SwitchRow("Enhanced end stretch",innerEnhancedEnd){innerEnhancedEnd=it;booleanSetting("inner_enhanced_end_stretch",it)}
       if(innerEnhancedEnd){
        SliderRow("End stretch","${(innerEndStretch*100).roundToInt()}%",innerEndStretch,0f..1.5f,{innerEndStretch=it},{save("inner_end_stretch",innerEndStretch)},
         help="Range: 0–150%. Default: 60%. 0% removes horizontal stretch. Vertical perspective and handoff angle stay unchanged.",onReset={innerEndStretch=.6f;save("inner_end_stretch",.6f)})
       }
      }
     }

     SettingsCard(stringResource(R.string.ui_hinge),stringResource(R.string.ui_hinge_subtitle)){
      SliderRow("Fully-open threshold","${threshold.roundToInt()}°",threshold,165f..179f,{threshold=it.roundToInt().toFloat()},{save("open_threshold",threshold)},steps=13,
       help="The inner effect clears at this angle; closing starts below it. Default: 172°.",onReset={threshold=172f;save("open_threshold",172f)})
      SliderRow("Fully-closed threshold","${closedThreshold.roundToInt()}°",closedThreshold,1f..10f,{closedThreshold=it.roundToInt().toFloat()},{save("closed_threshold",closedThreshold)},steps=8,
       help="Clears the cover effect at or below this angle. Default: 2°.",onReset={closedThreshold=2f;save("closed_threshold",2f)})
      // Tolerance in degrees (0-4) added at both ends: opening starts at closed+t, closing from open starts at open-t.
      SliderRow(stringResource(R.string.hinge_jitter_title),"${"%.1f".format(jitterDegrees)}°",jitterDegrees,0f..HingeJitterSettings.MAX,{jitterDegrees=(it*2f).roundToInt()/2f},{save(HingeJitterSettings.KEY,jitterDegrees)},steps=7,
       help=stringResource(R.string.hinge_jitter_help),onReset={jitterDegrees=HingeJitterSettings.DEFAULT;save(HingeJitterSettings.KEY,jitterDegrees)})
      Text(stringResource(R.string.hinge_jitter_now,ClosedHingeGate.startAngle(closedThreshold,jitterDegrees).roundToInt(),OpenHingeGate.startAngle(threshold,jitterDegrees).roundToInt()),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
      SliderRow("Saved handoff angle","${handoffAngle.roundToInt()}°",handoffAngle,75f..115f,{handoffAngle=it.roundToInt().toFloat()},{save("handoff_angle",handoffAngle)},steps=39,
       help="On Android 15 and later the screens switch when the outgoing screenshot and brightness are ready. This angle is used when an angle trigger is needed.",onReset={handoffAngle=HandoffSettings.DEFAULT;save("handoff_angle",handoffAngle)})
      SliderRow("Black fade smoothing","${fadeSmoothing.roundToInt()} ms",fadeSmoothing,0f..120f,{fadeSmoothing=it},{prefs.edit().putFloat("fade_smoothing_ms",fadeSmoothing).apply()},
       help="Smooths the black fade as the hinge moves. Higher values add more smoothing.",onReset={fadeSmoothing=FadeSettings.DEFAULT_SMOOTHING;prefs.edit().putFloat("fade_smoothing_ms",fadeSmoothing).apply()})
      SliderRow("Black fade gradualness","${(fadeGradualness*100).roundToInt()}%",fadeGradualness,0f..1f,{fadeGradualness=it},{prefs.edit().putFloat("fade_gradualness",fadeGradualness).apply()},
       help="0% gives a sharp fade. Higher values fade earlier and reveal the new screen more slowly.",onReset={fadeGradualness=FadeSettings.DEFAULT_GRADUALNESS;prefs.edit().putFloat("fade_gradualness",fadeGradualness).apply()})
     }
     }
    }

    val moreTab:@Composable ()->Unit={
     SettingsCard("Support Fold Live",""){
      Text(WhatsNew.DONATE_NOTE+" Fold Live is free and made by one person.",style=MaterialTheme.typography.bodyMedium)
      Button(onClick={WhatsNew.openDonation(this@MainActivity)}){Text("Donate on Ko-fi")}
     }
     if(UpdateChecker.available)SettingsCard("App updates","Fold Live can look for a newer version on GitHub."){
      SwitchRow("Check for updates daily",updatesOn,help="Once a day Fold Live asks github.com/3n1r0pia/fold-live whether a newer version exists and shows a notification. Nothing about you or your phone is sent. Installing always needs your tap."){
       updatesOn=it;UpdateChecker.setEnabled(this@MainActivity,it);UpdateJob.apply(this@MainActivity);if(it)askNotificationOnce()
      }
      OutlinedButton(enabled=!checkingUpdates,onClick={
       checkingUpdates=true;updateResult="Checking…"
       Thread{
        val result=UpdateChecker.check(applicationContext)
        runOnUiThread{
         checkingUpdates=false
         updateResult=if(result.error!=null)"Could not check: "+result.error else if(result.info!=null)"Version "+result.info.version+" is available; see the Home tab." else "You have the latest version."
        }
       }.start()
      }){Text("Check now")}
      if(updateResult.isNotEmpty())Text(updateResult,style=MaterialTheme.typography.bodySmall)
     }
     SettingsCard(stringResource(R.string.ui_connection),"Shizuku and accessibility keep the effect running."){
      Button(onClick={val result=ShizukuAccess.request(this@MainActivity,42); if(result.startsWith("Permission requested"))toast(result) else ShizukuAccess.show(this@MainActivity,result)}){Text("Authorize Shizuku")}
      OutlinedButton(onClick={startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:$packageName")))}){Text("Allow overlays")}
      OutlinedButton(onClick={openPrivacy()}){Text("Enable accessibility")}
      OutlinedButton(onClick={repairSetup()}){Text("Repair required wallpaper setup")}
      OutlinedButton(onClick={FoldBackgroundService.reconnectHelpers(this@MainActivity);StandaloneService.instance?.restart()}){Text("Reconnect helpers")}
      OutlinedButton(onClick={startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:$packageName")))}){Text("App & battery settings")}
      Text("Keep Samsung’s interactive wallpaper on both screens. Stop any older fold helper. If accessibility is blocked: App info → ⋮ → Allow restricted settings.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
      ShizukuPlusDownload()
     }
     ShizukuHelp()
     SettingsCard("Auto-rotate recovery","Screen stuck in portrait or landscape?"){
      Text("Turn off the animation on the Home tab, then tap Repair auto-rotate. This enables auto-rotate on both screens. Requires authorized Shizuku.",style=MaterialTheme.typography.bodySmall)
      OutlinedButton(enabled=!enabled && !repairingRotation,onClick={
       repairingRotation=true;rotationRepair="Releasing rotation overrides…"
       FoldSettingsClient.request(this@MainActivity,"rotation_repair",null){result->
        repairingRotation=false
        rotationRepair=if(result.getBoolean("ok"))result.getString("value") ?: "Auto-rotate repaired" else result.getString("error") ?: "Repair not verified; retry with animation off"
        RecoveryLog.add(rotationRepair)
       }
      }){Text("Repair auto-rotate")}
      if(rotationRepair.isNotEmpty())Text(rotationRepair,style=MaterialTheme.typography.bodySmall)
     }
     SettingsCard(stringResource(R.string.ui_power_privacy),""){
      SwitchRow(stringResource(R.string.keep_awake_title),awake,help=stringResource(R.string.keep_awake_help)){
       if(!RuntimeConsent.ready(this@MainActivity))openPrivacy()
       else{awake=it;FoldAwakeDefault.setEnabled(this@MainActivity,it);if(it)org.fold.live.wallpaperlayer.WallpaperRestore.resume(this@MainActivity)}
      }
      Text(stringResource(R.string.keep_awake_still_locking),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
      OutlinedButton(onClick={openPrivacy()}){Text(stringResource(R.string.privacy_consent))}
      OutlinedButton(onClick={RuntimeControls.stopAll(this@MainActivity);enabled=false;awake=false}){Text(stringResource(R.string.stop_all))}
     }
     Spacer(Modifier.bringIntoViewRequester(developerAnchor))
     // Test and diagnostic tools: only visible while log recording is on.
     SettingsCard(stringResource(R.string.diagnostics_title),""){
      SwitchRow(stringResource(R.string.diag_logging_title),diagLogging,help=stringResource(R.string.diag_logging_help)){diagLogging=it;prefs.edit().putBoolean(DiagnosticLogging.KEY,it).apply();DiagnosticLogging.enabled=it}
      if(diagLogging){
       Text(status,style=MaterialTheme.typography.bodySmall)
       fun statusReport(history:Boolean)=StandaloneService.instance?.report(includeHealthHistory=history)?:"Fold Live: accessibility disconnected\n${FoldDiagnostics.report()}"
       Button(onClick={copy("Fold Live",statusReport(false),"Status report copied")}){Text(stringResource(R.string.diagnostics_copy_report))}
       OutlinedButton(onClick={copy("Fold Live",statusReport(true),"Report with health history copied")}){Text(stringResource(R.string.diagnostics_health_report))}
       OutlinedButton(onClick={ShizukuAccess.show(this@MainActivity,ShizukuAccess.report(this@MainActivity))}){Text(stringResource(R.string.diagnostics_connection_report))}
       OutlinedButton(onClick={copy("Animation report",StandaloneService.instance?.screenshotReport()?:"Accessibility disconnected","Animation report copied")}){Text(stringResource(R.string.diagnostics_animation_report))}
       Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
        OutlinedButton(onClick={copy("Engine benchmark",EngineBenchmark.report(),"Engine benchmark copied")}){Text(stringResource(R.string.diagnostics_engine_benchmark))}
        TextButton(onClick={EngineBenchmark.clear()}){Text(stringResource(R.string.diagnostics_engine_benchmark_clear))}
       }
       HorizontalDivider()
       Row(verticalAlignment=Alignment.CenterVertically){
        Text(stringResource(R.string.diagnostics_images_title),Modifier.weight(1f))
        InfoButton(stringResource(R.string.diagnostics_images_title),stringResource(R.string.diagnostics_images_help))
       }
       Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
        Button(onClick={CompositionDiagnostic.arm(this@MainActivity);toast("Image diagnostic armed for six folds")}){Text(stringResource(R.string.diagnostics_arm))}
        TextButton(onClick={CompositionDiagnostic.clear(this@MainActivity)}){Text(stringResource(R.string.diagnostics_clear))}
       }
       Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
        OutlinedButton(enabled=!exporting,onClick={scope.launch{exporting=true;try{
         val saved=withContext(Dispatchers.IO){DiagnosticDownloads.save(this@MainActivity,CompositionDiagnostic.archive(this@MainActivity))}
         toast("Saved to Downloads/FoldLive: $saved")
        }catch(e:Exception){toast("ZIP not saved: ${e.message}")}finally{exporting=false}}}){Text(stringResource(R.string.diagnostics_save_zip))}
        OutlinedButton(enabled=!exporting,onClick={scope.launch{exporting=true;try{val intent=withContext(Dispatchers.IO){CompositionDiagnostic.export(this@MainActivity)};startActivity(intent)}catch(e:Exception){toast(e.message)}finally{exporting=false}}}){Text(stringResource(R.string.diagnostics_share))}
       }
       HorizontalDivider()
       Row(verticalAlignment=Alignment.CenterVertically){
        Text(stringResource(R.string.diagnostics_ghost_title),Modifier.weight(1f))
        InfoButton(stringResource(R.string.diagnostics_ghost_title),stringResource(R.string.diagnostics_ghost_help))
       }
       var ghostMode by remember{mutableIntStateOf(IncomingGhostDiagnostic.mode)}
       IncomingGhostDiagnostic.labels.forEachIndexed{index,label->
        TextButton(onClick={IncomingGhostDiagnostic.select(index);ghostMode=index}){Text((if(ghostMode==index)"✓ " else "")+label)}
       }
      }
     }
     SettingsCard(stringResource(R.string.ui_about),""){
      Text("${stringResource(R.string.app_name)} ${BuildConfig.VERSION_NAME}",style=MaterialTheme.typography.bodyLarge)
      Text(stringResource(R.string.ui_made_by),style=MaterialTheme.typography.bodyMedium)
      Text(stringResource(R.string.ui_disclaimer),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
      // The license texts of the code Fold Live builds on must ship with the app; they are readable here.
      TextButton(onClick={licenses=licenseTexts()}){Text(stringResource(R.string.ui_licenses))}
     }
     licenses?.let{text->AlertDialog(onDismissRequest={licenses=null},title={Text(stringResource(R.string.ui_licenses))},
      text={Column(Modifier.verticalScroll(rememberScrollState())){Text(text,style=MaterialTheme.typography.bodySmall)}},
      confirmButton={TextButton(onClick={licenses=null}){Text("Done")}})}
    }

    val titles=listOf(stringResource(R.string.app_name),stringResource(R.string.ui_tab_effect),stringResource(R.string.ui_tab_more))
    val labels=listOf(stringResource(R.string.ui_tab_home),stringResource(R.string.ui_tab_effect),stringResource(R.string.ui_tab_more))
    val scrolls=listOf(rememberScrollState(),rememberScrollState(),rememberScrollState())
    Surface(color=Color.Transparent,contentColor=MaterialTheme.colorScheme.onBackground,modifier=Modifier.fillMaxSize().glassBackdrop()){
     Box(Modifier.fillMaxSize().safeDrawingPadding()){
      Box(Modifier.fillMaxSize().padding(end=88.dp),contentAlignment=Alignment.TopCenter){
       key(tab){
        Column(Modifier.fillMaxHeight().widthIn(max=640.dp).fillMaxWidth().verticalScroll(scrolls[tab]).padding(start=18.dp,end=18.dp,top=18.dp,bottom=24.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
         Text(titles[tab],style=MaterialTheme.typography.headlineLarge)
         when(tab){0->homeTab();1->effectTab();else->moreTab()}
        }
       }
      }
      FoldNavigation(labels,tab,true,{tab=it},Modifier.align(Alignment.CenterEnd).padding(end=14.dp))
     }
    }
   }
  }
 }
}
