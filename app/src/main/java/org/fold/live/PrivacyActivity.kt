package org.fold.live

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Disclosures are separate, with explicit acceptance before access is used. */
class PrivacyActivity:ComponentActivity(){
 override fun onCreate(savedInstanceState:Bundle?){
  super.onCreate(savedInstanceState)
  FoldAwakeDefault.reconnect();FoldAwakeDefault.tick(this@PrivacyActivity)
  setContent{FoldTheme{
   var revision by remember{mutableIntStateOf(0)}
   val access=remember(revision){RuntimeConsent.accepted(this@PrivacyActivity,"accessibility")}
   val screen=remember(revision){RuntimeConsent.accepted(this@PrivacyActivity,"screen")}
   // Surface gives readable text in both light and dark mode; without it text was black on black.
   Surface(color=androidx.compose.ui.graphics.Color.Transparent,contentColor=MaterialTheme.colorScheme.onBackground,modifier=Modifier.fillMaxSize().glassBackdrop()){
   Column(Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(24.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
    Text("Privacy & controls",style=MaterialTheme.typography.headlineMedium)
    Text("Choose whether to enable Fold Live’s access. Declining leaves the animation off. You can withdraw consent and stop background work here at any time.")
    Button(onClick={disclose("accessibility"){revision++}},enabled=!access){Text(if(access)"Accessibility use accepted" else "Review accessibility use")}
    Button(onClick={disclose("screen"){revision++}},enabled=!screen){Text(if(screen)"Screen processing accepted" else "Review screen processing")}
    if(access)OutlinedButton(onClick={startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))}){Text("Android accessibility settings")}
    Button(onClick={RuntimeControls.stopAll(this@PrivacyActivity);revision++}){Text("Stop all Fold Live background work")}
    OutlinedButton(onClick={RuntimeConsent.withdraw(this@PrivacyActivity);revision++}){Text("Withdraw both consents & stop")}
    Text("Stopping retains your preferences. Android permissions remain granted until you revoke them in Settings. Samsung’s underlying home wallpaper remains installed; choose another wallpaper in Samsung Settings if desired.",style=MaterialTheme.typography.bodySmall)
    if(access&&screen)Button(onClick={org.fold.live.wallpaperlayer.WallpaperRestore.resume(this@PrivacyActivity);StandaloneService.instance?.restart();finish()}){Text("Done")}
    else TextButton(onClick={finish()}){Text("Back without enabling")}
    HorizontalDivider()
    Text(remember{assets.open("privacy.txt").bufferedReader().use{it.readText()}},style=MaterialTheme.typography.bodySmall)
   }
   }
  }}
 }
 private fun disclose(scope:String,accepted:()->Unit){
  val accessibility=scope=="accessibility"
  AlertDialog.Builder(this@PrivacyActivity).setTitle(if(accessibility)"Accessibility service disclosure" else "Screen processing disclosure")
   .setMessage(if(accessibility)
    "Fold Live uses Android’s AccessibilityService to host non-interactive animation overlays across both displays while fold animation is enabled, including over other apps. It is not an accessibility tool for people with disabilities. It does not read node text, perform gestures, or automate taps. App and Home images are obtained separately through your authorized Shizuku helper. Processing stays local; images are saved only when you arm image diagnostics. Accept to permit this use; enabling the service in Android Settings is a separate step."
    else "While fold animation is enabled and the phone is unlocked, Fold Live’s authorized Shizuku helper captures displayed app content, which may contain personal information, to render the glass fold transitions. Frames are processed locally in memory; Fold Live does not save them as recordings or upload them. Secure/protected captures are rejected. The helper also reads filtered Samsung wallpaper/hinge diagnostics and controls display handoffs. This privileged capture route does not show Android’s MediaProjection prompt. Accept only if you want this screen processing. Stop all or withdraw consent here to stop it; diagnostic reports are stored separately as described below.")
   .setNegativeButton("Decline",null)
   .setPositiveButton("Accept"){_,_->RuntimeConsent.accept(this@PrivacyActivity,scope);accepted()}.show()
 }
}
