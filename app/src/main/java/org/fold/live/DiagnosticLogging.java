package org.fold.live;

import android.content.SharedPreferences;

/** One switch for every diagnostic WRITE (lifecycle log, persistent fold journal, benchmark feed to logcat).
 * Off by default: each RecoveryLog.add used to re-read, rebuild and re-save the whole log text on disk, and the
 * journal appended a line per event. Turn it on only when a log has to be read (Diagnostics card). */
public final class DiagnosticLogging {
 public static final String KEY = "diagnostic_logging";
 public static volatile boolean enabled = false;
 private DiagnosticLogging() {}
 public static boolean saved(SharedPreferences prefs) { return prefs.getBoolean(KEY, false); }
 public static void refresh(SharedPreferences prefs) { enabled = saved(prefs); }
}
