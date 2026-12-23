package org.fold.live
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

/** Support page and the "what's new" notice shown once after each update. */
object WhatsNew{
 const val KOFI_URL="https://ko-fi.com/3ntr0pia"
 private const val KEY="whats_new_seen"
 /** Short summary of the current version. Edit this list for every release. */
 val changes=listOf(
  "New animation: Book. Both halves of the inner screen open together from the hinge, like a book. Choose Classic or Book on the Home tab, above the glass styles.",
  "With Book, the cover screen fades out when you open the phone and lights up again when it is fully closed.",
  "The animation follows the hinge more precisely, and the first folds inside an app no longer get stuck.",
  "Fixed: the picture could appear mirrored for a moment while opening."
 )
 const val DONATE_NOTE="If you enjoy Fold Live, please consider making a small donation."

 private fun prefs(context:Context)=context.getSharedPreferences("updates",Context.MODE_PRIVATE)
 /** True once per installed version, so the notice appears only after an update. */
 fun pending(context:Context)=prefs(context).getInt(KEY,0)!=BuildConfig.VERSION_CODE
 fun markSeen(context:Context){prefs(context).edit().putInt(KEY,BuildConfig.VERSION_CODE).apply()}
 fun openDonation(context:Context){
  try{context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(KOFI_URL)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}catch(_:Exception){}
 }
}

/** Can only be closed with its two buttons (no back, no tap outside). */
@Composable
fun WhatsNewDialog(context:Context,onClose:()->Unit){
 AlertDialog(
  onDismissRequest={},
  properties=DialogProperties(dismissOnBackPress=false,dismissOnClickOutside=false),
  title={Text("What's new in ${BuildConfig.VERSION_NAME}")},
  text={
   Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
    WhatsNew.changes.forEach{Text("• $it")}
    Spacer(Modifier.height(4.dp))
    Text(WhatsNew.DONATE_NOTE,fontWeight=FontWeight.Bold)
   }
  },
  dismissButton={TextButton(onClick={WhatsNew.openDonation(context);onClose()}){Text("Donate")}},
  confirmButton={TextButton(onClick={onClose()}){Text("OK")}}
 )
}
