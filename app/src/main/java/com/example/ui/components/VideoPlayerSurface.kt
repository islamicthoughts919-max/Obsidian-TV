package com.example.ui.components

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
      if (aspectRatioMode == AspectRatioMode.FOUR_THREE) {
        Modifier
          .fillMaxHeight()
          .aspectRatio(4f / 3f, matchHeightConstraintsFirst = true)
      } else {
        Modifier.fillMaxSize()
      }

    val resizeMode =
      when (aspectRatioMode) {
        AspectRatioMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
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
