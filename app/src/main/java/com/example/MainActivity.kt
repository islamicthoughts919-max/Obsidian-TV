package com.example

import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.ui.screens.TvMainScreen
import com.example.ui.theme.ObsidianTvTheme
import com.example.ui.viewmodel.PlaybackStatus
import com.example.ui.viewmodel.TvOverlayMode
import com.example.ui.viewmodel.TvPlayerViewModel

class MainActivity : ComponentActivity() {

  private val tvViewModel: TvPlayerViewModel by viewModels()
  private val swallowedKeyCodes = HashSet<Int>()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    enterImmersiveCinemaMode()

    setContent {
      ObsidianTvTheme {
        TvMainScreen(
          viewModel = tvViewModel,
          onExitApp = { finish() },
        )
      }
    }
  }

  override fun onWindowFocusChanged(hasFocus: Boolean) {
    super.onWindowFocusChanged(hasFocus)
    if (hasFocus) {
      enterImmersiveCinemaMode()
    }
  }

  override fun onStart() {
    super.onStart()
    tvViewModel.resumePlayback()
  }

  override fun onStop() {
    super.onStop()
    tvViewModel.pausePlayback()
  }

  /**
   * Complete Android TV / Google TV / Fire TV remote key interception:
   * - DPAD_UP / CHANNEL_UP / PAGE_UP: Instant Next channel zap in fullscreen
   * - DPAD_DOWN / CHANNEL_DOWN / PAGE_DOWN: Instant Previous channel zap in fullscreen
   * - DPAD_LEFT / DPAD_RIGHT: Reveals frosted bottom tray when hidden, then navigates tray buttons
   * - DPAD_CENTER / ENTER: Opens EPG Guide when watching fullscreen with tray hidden
   * - KEYCODE_0 .. KEYCODE_9: Direct channel number dialer (1.5s auto-tune)
   * - GUIDE / MENU / INFO: Quick jump to EPG Guide, Settings, or Banner
   *
   * Also swallows matching ACTION_UP for intercepted keys so releasing OK/D-Pad never fires a
   * phantom click inside a newly opened overlay, and never intercepts Left/Right/OK when a
   * fullscreen error/setup card is waiting for button focus.
   */
  override fun dispatchKeyEvent(event: KeyEvent): Boolean {
    val keyCode = event.keyCode

    if (event.action == KeyEvent.ACTION_UP && swallowedKeyCodes.remove(keyCode)) {
      return true
    }

    if (event.action == KeyEvent.ACTION_DOWN) {
      val state = tvViewModel.uiState.value
      val hasChannels = state.allChannels.isNotEmpty()
      val hasInteractiveFullscreenCard =
        !hasChannels || state.playbackStatus == PlaybackStatus.ERROR || state.isCastingToTv

      if (state.overlayMode == TvOverlayMode.FULLSCREEN) {
        // 1. Numeric keys 0-9 (direct channel number dialer when guide has channels)
        if (keyCode in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 && hasChannels) {
          if (event.repeatCount == 0) {
            tvViewModel.onDigitPressed(keyCode - KeyEvent.KEYCODE_0)
          }
          swallowedKeyCodes.add(keyCode)
          return true
        }

        // 2. Hardware TV remote & D-Pad shortcuts in fullscreen
        when (keyCode) {
          KeyEvent.KEYCODE_DPAD_UP,
          KeyEvent.KEYCODE_CHANNEL_UP,
          KeyEvent.KEYCODE_PAGE_UP -> {
            if (hasChannels) {
              if (event.repeatCount == 0) {
                tvViewModel.zapChannel(1)
              }
              swallowedKeyCodes.add(keyCode)
              return true
            }
          }
          KeyEvent.KEYCODE_DPAD_DOWN,
          KeyEvent.KEYCODE_CHANNEL_DOWN,
          KeyEvent.KEYCODE_PAGE_DOWN -> {
            if (hasChannels) {
              if (event.repeatCount == 0) {
                tvViewModel.zapChannel(-1)
              }
              swallowedKeyCodes.add(keyCode)
              return true
            }
          }
          KeyEvent.KEYCODE_GUIDE,
          KeyEvent.KEYCODE_TV_DATA_SERVICE -> {
            tvViewModel.openGuide()
            swallowedKeyCodes.add(keyCode)
            return true
          }
          KeyEvent.KEYCODE_MENU,
          KeyEvent.KEYCODE_SETTINGS -> {
            tvViewModel.openSettingsDrawer()
            swallowedKeyCodes.add(keyCode)
            return true
          }
          KeyEvent.KEYCODE_INFO -> {
            tvViewModel.revealBanner()
            swallowedKeyCodes.add(keyCode)
            return true
          }
          KeyEvent.KEYCODE_DPAD_CENTER,
          KeyEvent.KEYCODE_ENTER,
          KeyEvent.KEYCODE_NUMPAD_ENTER -> {
            if (!state.isBannerVisible && !hasInteractiveFullscreenCard) {
              if (event.repeatCount == 0) {
                tvViewModel.openGuide()
              }
              swallowedKeyCodes.add(keyCode)
              return true
            }
          }
          KeyEvent.KEYCODE_DPAD_LEFT,
          KeyEvent.KEYCODE_DPAD_RIGHT -> {
            if (!state.isBannerVisible && !hasInteractiveFullscreenCard) {
              if (event.repeatCount == 0) {
                tvViewModel.revealBanner()
              }
              swallowedKeyCodes.add(keyCode)
              return true
            } else if (state.isBannerVisible) {
              tvViewModel.onBannerInteracted()
            }
          }
        }
      }
    }
    return super.dispatchKeyEvent(event)
  }

  private fun enterImmersiveCinemaMode() {
    WindowCompat.setDecorFitsSystemWindows(window, false)
    val controller = WindowInsetsControllerCompat(window, window.decorView)
    controller.systemBarsBehavior =
      WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    controller.hide(WindowInsetsCompat.Type.systemBars())
  }
}
