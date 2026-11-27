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
import com.example.ui.viewmodel.TvOverlayMode
import com.example.ui.viewmodel.TvPlayerViewModel

class MainActivity : ComponentActivity() {

  private val tvViewModel: TvPlayerViewModel by viewModels()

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
   * - CHANNEL_UP / CHANNEL_DOWN & PAGE_UP / PAGE_DOWN: Instant next/prev channel zap in fullscreen
   * - KEYCODE_0 .. KEYCODE_9: Direct channel number dialer (1.5s auto-tune)
   * - DPAD_CENTER / ENTER: Opens EPG Guide when watching fullscreen without banner focus
   * - DPAD_UP / DOWN / LEFT / RIGHT: Reveals Now-Playing banner when hidden in fullscreen
   * - GUIDE / MENU / INFO: Quick jump to EPG Guide, Settings, or Banner
   */
  override fun dispatchKeyEvent(event: KeyEvent): Boolean {
    if (event.action == KeyEvent.ACTION_DOWN) {
      val state = tvViewModel.uiState.value
      val keyCode = event.keyCode

      // 1. Numeric keys 0-9 (only when not typing inside a search or manifest URL text field)
      if (keyCode in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 &&
          state.overlayMode == TvOverlayMode.FULLSCREEN
      ) {
        tvViewModel.onDigitPressed(keyCode - KeyEvent.KEYCODE_0)
        return true
      }

      // 2. Instant Channel Zapping (CH+/- and Page Up/Down) while watching fullscreen
      if (state.overlayMode == TvOverlayMode.FULLSCREEN) {
        when (keyCode) {
          KeyEvent.KEYCODE_CHANNEL_UP,
          KeyEvent.KEYCODE_PAGE_UP -> {
            tvViewModel.zapChannel(1)
            return true
          }
          KeyEvent.KEYCODE_CHANNEL_DOWN,
          KeyEvent.KEYCODE_PAGE_DOWN -> {
            tvViewModel.zapChannel(-1)
            return true
          }
          KeyEvent.KEYCODE_GUIDE,
          KeyEvent.KEYCODE_TV_DATA_SERVICE -> {
            tvViewModel.openGuide()
            return true
          }
          KeyEvent.KEYCODE_MENU,
          KeyEvent.KEYCODE_SETTINGS -> {
            tvViewModel.openSettingsDrawer()
            return true
          }
          KeyEvent.KEYCODE_INFO -> {
            tvViewModel.revealBanner()
            return true
          }
          KeyEvent.KEYCODE_DPAD_CENTER,
          KeyEvent.KEYCODE_ENTER,
          KeyEvent.KEYCODE_NUMPAD_ENTER -> {
            // If banner is hidden, OK/Enter immediately opens the EPG channel guide
            if (!state.isBannerVisible) {
              tvViewModel.openGuide()
              return true
            }
          }
          KeyEvent.KEYCODE_DPAD_UP,
          KeyEvent.KEYCODE_DPAD_DOWN,
          KeyEvent.KEYCODE_DPAD_LEFT,
          KeyEvent.KEYCODE_DPAD_RIGHT -> {
            if (!state.isBannerVisible) {
              tvViewModel.revealBanner()
              return true
            } else {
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
