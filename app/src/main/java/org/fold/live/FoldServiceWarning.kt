package org.fold.live

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect

/**
 * Finds a second copy of this app family (Duo Fold Live) whose accessibility service is on at the same time as ours.
 * Only exact service components count: installing the other app is not a conflict.
 */
internal object FoldServiceCheck {
    private const val OWN_SERVICE = "org.fold.live.StandaloneService"
    private const val DUO_SERVICE = "org.duofold.live.StandaloneService"
    private val copies = mapOf(
        "org.foldlive" to "Fold Live",
        "org.foldlive.test" to "Fold Live Test",
        "org.duofold.live" to "Duo Fold Live",
        "org.duofold.live.test" to "Duo Fold Live Test"
    )

    private fun serviceOf(pkg: String): String = if (pkg.startsWith("org.duofold.")) DUO_SERVICE else OWN_SERVICE

    fun other(current: String, components: Sequence<String>): String? {
        if (current !in copies) return null
        var own = false
        var peer: String? = null
        for (id in components) {
            val pkg = id.substringBefore('/')
            val cls = id.substringAfter('/', "")
            val name = copies[pkg] ?: continue
            if (cls != serviceOf(pkg) && cls != ".StandaloneService") continue
            if (pkg == current) own = true else peer = name
            if (own && peer != null) return peer
        }
        return null
    }

    fun read(context: Context): String? {
        val configured = try {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
        } catch (_: SecurityException) { null }
        if (configured != null) return other(context.packageName, configured.splitToSequence(':'))
        return try {
            val manager = context.getSystemService(AccessibilityManager::class.java) ?: return null
            val services = manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            other(context.packageName, services.asSequence().mapNotNull { it.id })
        } catch (_: SecurityException) { null }
    }
}

/** Red card at the top of Home when two copies have accessibility on. Watches only while the screen is visible. */
@Composable
internal fun FoldServiceWarning() {
    if (BuildConfig.IS_PLAY) return
    val context = LocalContext.current
    var other by remember(context) { mutableStateOf<String?>(null) }
    LifecycleResumeEffect(context) {
        val resolver = context.contentResolver
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { other = FoldServiceCheck.read(context) }
        }
        val registered = try {
            resolver.registerContentObserver(Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES), false, observer)
            true
        } catch (_: SecurityException) { false }
        other = FoldServiceCheck.read(context)
        onPauseOrDispose { if (registered) resolver.unregisterContentObserver(observer) }
    }
    val peer = other ?: return
    Card(
        Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer)
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Two fold apps are enabled", Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium)
            Text("This app and $peer both have accessibility enabled. Running both can leave a display black.",
                style = MaterialTheme.typography.bodyMedium)
            Text("In the copy you don’t use, turn off its accessibility service.",
                style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = {
                try { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                catch (_: android.content.ActivityNotFoundException) {
                    Toast.makeText(context, "Open Settings → Accessibility → Installed apps.", Toast.LENGTH_LONG).show()
                }
            }, colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onErrorContainer)) {
                Text("Open accessibility settings")
            }
        }
    }
}
