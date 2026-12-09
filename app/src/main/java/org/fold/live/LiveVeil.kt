package org.fold.live

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

/** Content of the primary overlay host. Live Screen Mode was removed: the fold animation is drawn by the
 * coordinated Fold scene (B8Presentation), so this host only provides the capture-exclusion surface that the
 * Fold captures use to leave Fold Live's own layers out of their pictures. */
@Composable
internal fun FoldLiveShade() {
    AndroidView(factory = { CaptureExclusionSurface(it) }, modifier = Modifier.fillMaxSize())
}
