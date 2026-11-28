package com.example.ui.components

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.model.AspectRatioMode
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianIndigo

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerSurface(
  player: Player,
  aspectRatioMode: AspectRatioMode,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(
          Brush.radialGradient(
            colors =
              listOf(
                ObsidianIndigo.copy(alpha = 0.10f),
                ObsidianBackground,
                Color.Black,
              )
          )
        ),
    contentAlignment = Alignment.Center,
  ) {
    val playerModifier =
      when (aspectRatioMode) {
        // Respect camera cutout / notches so bottom/side broadcast overlays stay clean
        AspectRatioMode.FIT ->
          Modifier
            .fillMaxSize()
            .displayCutoutPadding()

        // Overscan & rounded-corner safe frame (~92% inner viewport) so cricket scorebars
        // and bottom/top sports tickers are NEVER clipped on TVs or phones
        AspectRatioMode.SAFE ->
          Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 28.dp, vertical = 18.dp)

        // Strict locked 16:9 inside safe area (fixes broadcasts with wrong SAR metadata)
        AspectRatioMode.SIXTEEN_NINE ->
          Modifier
            .fillMaxHeight()
            .safeDrawingPadding()
            .padding(vertical = 8.dp)
            .aspectRatio(16f / 9f, matchHeightConstraintsFirst = true)

        AspectRatioMode.FOUR_THREE ->
          Modifier
            .fillMaxHeight()
            .aspectRatio(4f / 3f, matchHeightConstraintsFirst = true)

        AspectRatioMode.ZOOM,
        AspectRatioMode.STRETCH -> Modifier.fillMaxSize()
      }

    val resizeMode =
      when (aspectRatioMode) {
        AspectRatioMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        AspectRatioMode.SAFE -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        AspectRatioMode.SIXTEEN_NINE -> AspectRatioFrameLayout.RESIZE_MODE_FILL
        AspectRatioMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        AspectRatioMode.STRETCH -> AspectRatioFrameLayout.RESIZE_MODE_FILL
        AspectRatioMode.FOUR_THREE -> AspectRatioFrameLayout.RESIZE_MODE_FIT
      }

    AndroidView(
      modifier = playerModifier,
      factory = { context ->
        PlayerView(context).apply {
          this.player = player
          useController = false
          setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
          setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
          isFocusable = false
          isFocusableInTouchMode = false
          isClickable = false
          descendantFocusability = android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS
          this.resizeMode = resizeMode
        }
      },
      update = { playerView ->
        if (playerView.player !== player) {
          playerView.player = player
        }
        if (playerView.resizeMode != resizeMode) {
          playerView.resizeMode = resizeMode
        }
      },
    )
  }
}
