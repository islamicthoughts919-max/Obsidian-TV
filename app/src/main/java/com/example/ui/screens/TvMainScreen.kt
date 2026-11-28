package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import com.example.R
import com.example.data.model.ChannelQuality
import com.example.ui.components.CastDrawerOverlay
import com.example.ui.components.CastRemoteControlOverlay
import com.example.ui.components.ChannelDialerBadge
import com.example.ui.components.EpgGuideOverlay
import com.example.ui.components.NowPlayingBanner
import com.example.ui.components.SideDrawerOverlay
import com.example.ui.components.TvFocusButton
import com.example.ui.components.VideoPlayerSurface
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianHdCyan
import com.example.ui.theme.ObsidianIndigo
import com.example.ui.theme.ObsidianIndigoBright
import com.example.ui.theme.ObsidianLiveRed
import com.example.ui.theme.ObsidianSdViolet
import com.example.ui.theme.ObsidianSurfaceTranslucent
import com.example.ui.theme.ObsidianTextPrimary
import com.example.ui.theme.ObsidianTextSecondary
import com.example.ui.viewmodel.GuideLoadState
import com.example.ui.viewmodel.PlaybackStatus
import com.example.ui.viewmodel.TvOverlayMode
import com.example.ui.viewmodel.TvPlayerViewModel

@Composable
fun TvMainScreen(
  viewModel: TvPlayerViewModel,
  onExitApp: () -> Unit,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()

  // Intercept Back to close drawer -> close guide -> double-back exit
  BackHandler(enabled = true) {
    val consumed = viewModel.handleBackPress()
    if (!consumed) {
      onExitApp()
    }
  }

  Box(
    modifier =
      Modifier
        .fillMaxSize()
        .background(ObsidianBackground)
        .pointerInput(state.overlayMode) {
          detectTapGestures {
            if (state.overlayMode == TvOverlayMode.FULLSCREEN) {
              viewModel.toggleBanner()
            }
          }
        },
  ) {
    // 1. Full-bleed Media3 Live Video Layer
    VideoPlayerSurface(
      player = viewModel.playerController.player,
      aspectRatioMode = state.aspectRatioMode,
      modifier = Modifier.fillMaxSize(),
    )

    // 2. Centered Guide Loading / Setup / Error State
    when (val guideState = state.guideLoadState) {
      GuideLoadState.NeedsManifestUrl -> {
        if (state.allChannels.isEmpty() && state.overlayMode == TvOverlayMode.FULLSCREEN) {
          CenterErrorCard(
            title = stringResource(R.string.setup_manifest_title),
            message = stringResource(R.string.setup_manifest_subtitle),
            primaryLabel = stringResource(R.string.action_settings),
            onPrimaryClick = viewModel::openSettingsDrawer,
            secondaryLabel = stringResource(R.string.action_retry),
            onSecondaryClick = viewModel::refreshGuide,
          )
        }
      }

      GuideLoadState.Loading -> {
        if (state.allChannels.isEmpty()) {
          CenterStatusCard(
            title = stringResource(R.string.app_name),
            subtitle = stringResource(R.string.status_loading_guide),
            showSpinner = true,
          )
        }
      }

      is GuideLoadState.Error -> {
        if (state.allChannels.isEmpty() && state.overlayMode == TvOverlayMode.FULLSCREEN) {
          CenterErrorCard(
            title = stringResource(R.string.status_guide_error),
            message = guideState.message,
            primaryLabel = stringResource(R.string.action_retry),
            onPrimaryClick = viewModel::refreshGuide,
            secondaryLabel = stringResource(R.string.action_settings),
            onSecondaryClick = viewModel::openSettingsDrawer,
          )
        }
      }

      is GuideLoadState.Loaded -> Unit
    }

    // 3. Playback Error Card (only when fullscreen & no overlay open)
    if (
      state.overlayMode == TvOverlayMode.FULLSCREEN &&
        state.playbackStatus == PlaybackStatus.ERROR &&
        state.currentChannel != null
    ) {
      val sibling = state.pairedSiblingChannel
      val errorTitle =
        if (state.isGeoBlockedError) {
          stringResource(R.string.status_geo_blocked_title)
        } else {
          state.currentChannel?.name ?: stringResource(R.string.status_stream_error)
        }
      val errorDetails =
        if (state.isGeoBlockedError) {
          "${state.playbackErrorMessage.orEmpty()}\n\n${stringResource(R.string.status_geo_blocked_hint)}"
        } else {
          state.playbackErrorMessage ?: stringResource(R.string.status_stream_error)
        }
      CenterErrorCard(
        title = errorTitle,
        message = errorDetails,
        primaryLabel = stringResource(R.string.action_retry),
        onPrimaryClick = viewModel::retryCurrentChannel,
        secondaryLabel =
          when {
            state.isGeoBlockedError -> stringResource(R.string.action_settings)
            sibling != null ->
              if (sibling.quality == ChannelQuality.SD) stringResource(R.string.action_switch_to_sd)
              else stringResource(R.string.action_switch_to_hd)
            else -> stringResource(R.string.action_guide)
          },
        onSecondaryClick = {
          when {
            state.isGeoBlockedError -> viewModel.openSettingsDrawer()
            sibling != null -> viewModel.switchToPairedSibling()
            else -> viewModel.openGuide()
          }
        },
        secondaryTint =
          when {
            state.isGeoBlockedError -> null
            sibling?.quality == ChannelQuality.SD -> ObsidianSdViolet
            sibling?.quality == ChannelQuality.HD -> ObsidianHdCyan
            else -> null
          },
      )
    }

    // 3b. Mobile Cast Bridge Controller (shown while casting directly to TV)
    if (state.isCastingToTv && state.overlayMode == TvOverlayMode.FULLSCREEN) {
      CastRemoteControlOverlay(
        state = state,
        onSendCommand = viewModel::sendCastCommand,
        onOpenGuide = viewModel::openGuide,
        onOpenCastDrawer = viewModel::openCastDrawer,
        onSyncManifest = viewModel::syncManifestToConnectedTv,
        onDisconnect = viewModel::disconnectCastDevice,
        modifier = Modifier.fillMaxSize(),
      )
    }

    // 4. Auto-Hiding Now-Playing Banner (Bottom HUD)
    NowPlayingBanner(
      state = state,
      visible =
        !state.isCastingToTv &&
          state.overlayMode == TvOverlayMode.FULLSCREEN &&
          state.isBannerVisible,
      onPrevChannel = { viewModel.zapChannel(-1) },
      onNextChannel = { viewModel.zapChannel(1) },
      onSwitchHdSd = viewModel::switchToPairedSibling,
      onCycleAspectRatio = viewModel::cycleAspectRatio,
      onOpenSources = viewModel::openSourcesDrawer,
      onToggleFavorite = { viewModel.toggleFavorite() },
      onOpenGuide = viewModel::openGuide,
      onOpenCast = viewModel::openCastDrawer,
      onOpenSettings = viewModel::openSettingsDrawer,
      onRetry = viewModel::retryCurrentChannel,
      onBannerInteraction = viewModel::onBannerInteracted,
      modifier = Modifier.align(Alignment.BottomCenter),
    )

    // 5. Translucent EPG Channel Guide Overlay (Left / Center)
    EpgGuideOverlay(
      state = state,
      visible = state.overlayMode == TvOverlayMode.GUIDE,
      onSelectBouquet = viewModel::selectBouquet,
      onSelectQualityFilter = viewModel::selectQualityFilter,
      onSelectLanguage = viewModel::selectLanguage,
      onSearchQueryChanged = viewModel::updateSearchQuery,
      onTuneChannel = { ch -> viewModel.tuneChannel(ch, closeOverlays = true) },
      onToggleFavorite = { id -> viewModel.toggleFavorite(id) },
      onClearRecents = viewModel::clearRecentChannels,
      onRefreshGuide = viewModel::refreshGuide,
      onOpenCast = viewModel::openCastDrawer,
      onOpenSettings = viewModel::openSettingsDrawer,
      onCloseGuide = viewModel::closeOverlays,
      modifier = Modifier.align(Alignment.CenterStart),
    )

    // 6. Right-Aligned Sources & Settings Drawer
    SideDrawerOverlay(
      state = state,
      onSwitchTab = { target ->
        if (target == TvOverlayMode.SOURCES_DRAWER) viewModel.openSourcesDrawer()
        else viewModel.openSettingsDrawer()
      },
      onSelectStreamSource = viewModel::selectStreamSource,
      onSelectAspectRatio = viewModel::selectAspectRatio,
      onSwitchHdSd = viewModel::switchToPairedSibling,
      onSaveManifestUrl = viewModel::saveManifestUrlAndReload,
      onResetManifestUrl = viewModel::resetManifestUrlToDefault,
      onSaveStreamProxy = viewModel::saveStreamProxy,
      onClearRecents = viewModel::clearRecentChannels,
      onRefreshGuide = viewModel::refreshGuide,
      onClose = viewModel::closeOverlays,
      modifier = Modifier.align(Alignment.CenterEnd),
    )

    // 6b. Right-Aligned LAN Cast Bridge Drawer
    CastDrawerOverlay(
      state = state,
      onRescanDevices = viewModel::rescanCastDevices,
      onConnectDevice = viewModel::connectToCastDevice,
      onConnectManualAddress = viewModel::connectToCastAddress,
      onCastCurrentChannel = viewModel::castCurrentChannelToConnectedTv,
      onSyncManifestToTv = viewModel::syncManifestToConnectedTv,
      onDisconnectCast = viewModel::disconnectCastDevice,
      onToggleReceiver = viewModel::toggleCastReceiver,
      onClose = viewModel::closeOverlays,
      modifier = Modifier.align(Alignment.CenterEnd),
    )

    // 7. Direct Numeric Channel Dialer Badge (Top-Right)
    ChannelDialerBadge(
      digits = state.dialedDigits,
      previewChannel = state.dialedPreviewChannel,
      modifier = Modifier.align(Alignment.TopEnd),
    )

    // 8. Double-Back Exit Confirmation Toast
    AnimatedVisibility(
      visible = state.exitConfirmPromptVisible,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 36.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(24.dp),
        color = ObsidianSurfaceTranslucent,
        border = BorderStroke(1.dp, ObsidianIndigo),
      ) {
        Text(
          text = stringResource(R.string.status_press_back_again),
          style = MaterialTheme.typography.labelLarge,
          color = ObsidianTextPrimary,
          modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
        )
      }
    }
  }
}

@Composable
private fun CenterStatusCard(
  title: String,
  subtitle: String,
  showSpinner: Boolean,
) {
  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    Surface(
      modifier = Modifier.widthIn(max = 420.dp).testTag("center_status_card"),
      shape = RoundedCornerShape(20.dp),
      color = ObsidianSurfaceTranslucent,
      border = BorderStroke(1.dp, ObsidianBorder),
    ) {
      Column(
        modifier = Modifier.padding(horizontal = 32.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.LiveTv,
          contentDescription = null,
          tint = ObsidianIndigoBright,
          modifier = Modifier.size(38.dp),
        )
        Text(
          text = title,
          style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
          color = ObsidianTextPrimary,
        )
        if (showSpinner) {
          CircularProgressIndicator(
            modifier = Modifier.size(28.dp),
            strokeWidth = 2.5.dp,
            color = ObsidianIndigo,
          )
        }
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = ObsidianTextSecondary,
          textAlign = TextAlign.Center,
        )
      }
    }
  }
}

@Composable
private fun CenterErrorCard(
  title: String,
  message: String,
  primaryLabel: String,
  onPrimaryClick: () -> Unit,
  secondaryLabel: String,
  onSecondaryClick: () -> Unit,
  secondaryTint: androidx.compose.ui.graphics.Color? = null,
) {
  val primaryFocusRequester = remember { FocusRequester() }
  LaunchedEffect(title) {
    delay(120)
    runCatching { primaryFocusRequester.requestFocus() }
  }

  Box(
    modifier = Modifier.fillMaxSize().padding(bottom = 120.dp),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      modifier = Modifier.widthIn(max = 480.dp).testTag("center_error_card"),
      shape = RoundedCornerShape(20.dp),
      color = ObsidianSurfaceTranslucent,
      border = BorderStroke(1.dp, ObsidianLiveRed.copy(alpha = 0.5f)),
    ) {
      Column(
        modifier = Modifier.padding(horizontal = 28.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.ErrorOutline,
          contentDescription = null,
          tint = ObsidianLiveRed,
          modifier = Modifier.size(34.dp),
        )
        Text(
          text = title,
          style = MaterialTheme.typography.titleLarge,
          color = ObsidianTextPrimary,
          textAlign = TextAlign.Center,
        )
        Text(
          text = message,
          style = MaterialTheme.typography.bodySmall,
          color = ObsidianTextSecondary,
          textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          TvFocusButton(
            label = primaryLabel,
            icon = Icons.Filled.Refresh,
            prominent = true,
            onClick = onPrimaryClick,
            modifier =
              Modifier
                .focusRequester(primaryFocusRequester)
                .testTag("error_primary_button"),
          )
          TvFocusButton(
            label = secondaryLabel,
            icon = if (secondaryTint != null) Icons.Filled.HighQuality else Icons.Filled.Settings,
            iconTint = secondaryTint,
            onClick = onSecondaryClick,
            modifier = Modifier.testTag("error_secondary_button"),
          )
        }
      }
    }
  }
}
