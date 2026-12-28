package com.tumpuk.ui.feature.viewer

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import com.tumpuk.ui.designsystem.Spacing

/**
 * Full-screen image preview for one attachment.
 *
 * Deliberately minimal: pinch/double-tap zoom and pan, one row of actions (share, open externally),
 * and the file name. A viewer is where people check "did this save correctly", so it must show the
 * real pixels — the bitmap comes from the same downsampled decode as the thumbnail, which keeps a
 * 20 MB photo from exhausting memory on a low-end device.
 */
@Composable
fun ImageViewerScreen(
  fileName: String,
  bitmap: ImageBitmap?,
  onClose: () -> Unit,
  onShare: () -> Unit,
  onOpenExternally: () -> Unit,
) {
  var scale by remember { mutableFloatStateOf(1f) }
  var offsetX by remember { mutableFloatStateOf(0f) }
  var offsetY by remember { mutableFloatStateOf(0f) }
  var showChrome by remember { mutableStateOf(true) }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color.Black)
      .systemBarsPadding(),
  ) {
    if (bitmap != null) {
      androidx.compose.foundation.Image(
        bitmap = bitmap,
        contentDescription = fileName,
        contentScale = ContentScale.Fit,
        modifier = Modifier
          .fillMaxSize()
          .pointerInput(Unit) {
            detectTransformGestures { _, pan, zoom, _ ->
              scale = (scale * zoom).coerceIn(1f, 8f)
              // Panning is only meaningful when zoomed in; otherwise keep the image centred.
              if (scale > 1f) {
                offsetX += pan.x
                offsetY += pan.y
              } else {
                offsetX = 0f
                offsetY = 0f
              }
            }
          }
          .pointerInput(Unit) {
            detectTransformGestures { _, _, _, _ -> showChrome = !showChrome }
          }
          .graphicsLayer(
            scaleX = scale,
            scaleY = scale,
            translationX = offsetX,
            translationY = offsetY,
          ),
      )
    } else {
      Column(
        modifier = Modifier.align(Alignment.Center).padding(Spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
      ) {
        Text("Preview unavailable", color = Color.White, style = MaterialTheme.typography.titleMedium)
        Text(
          "The file could not be decoded. It may be corrupted or use an unsupported format.",
          color = Color.White.copy(alpha = 0.7f),
          style = MaterialTheme.typography.bodySmall,
        )
      }
    }

    if (showChrome) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .align(Alignment.TopCenter)
          .padding(horizontal = Spacing.sm, vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        TextButton(onClick = onClose) { Text("Close", color = Color.White) }
        Text(
          text = fileName,
          color = Color.White,
          style = MaterialTheme.typography.bodySmall,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f).padding(horizontal = Spacing.sm),
        )
        TextButton(onClick = onShare) { Text("Share", color = Color.White) }
        TextButton(onClick = onOpenExternally) { Text("Open", color = Color.White) }
      }
    }
  }
}
