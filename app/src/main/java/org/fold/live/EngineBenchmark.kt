package org.fold.live

/**
 * Timing samples for comparing the Classic engine against the new one (engine2), independent of which one
 * is active. Recorded by B8Presentation at the start and end of each coordinated fold/unfold session; read
 * by the "Copy engine benchmark" button in Diagnostics. Keeps only the last few sessions (ring buffer), not
 * a full history: this is for side-by-side comparison on the phone, not a permanent log.
 */
internal object EngineBenchmark {
 data class Sample(
  val engine: String,       // "classic" or "v2" — which renderer was selected when the session started
  val firstFrameMs: Long,   // elapsed ms from session start to the first panel's first presented frame
  val bothPanelsMs: Long,   // elapsed ms until BOTH panels have presented at least one frame; -1 if only one panel was ever involved
  val fps: String,          // each panel's FoldFrameRate.report(), joined
 )

 private const val MAX = 12
 private val samples = ArrayDeque<Sample>()

 @Synchronized fun record(sample: Sample) {
  /* Live feed for the developer: `adb logcat -s FoldLiveBench`. */
  if(DiagnosticLogging.enabled)android.util.Log.i("FoldLiveBench", "engine=${sample.engine} firstFrameMs=${sample.firstFrameMs} bothPanelsMs=${sample.bothPanelsMs}\n${sample.fps}")
  samples.addLast(sample)
  while (samples.size > MAX) samples.removeFirst()
 }

 @Synchronized fun report(): String {
  if (samples.isEmpty()) return "Engine benchmark: no sessions recorded yet. Fold or unfold a few times, then copy again."
  val lines = samples.mapIndexed { i, s ->
   "${i + 1}. engine=${s.engine} firstFrameMs=${s.firstFrameMs} bothPanelsMs=${if (s.bothPanelsMs >= 0) s.bothPanelsMs.toString() else "n/a (one panel)"}\n   ${s.fps}"
  }
  return "Engine benchmark (oldest to newest, last ${samples.size} sessions):\n" + lines.joinToString("\n")
 }

 @Synchronized fun clear() { samples.clear() }
}
