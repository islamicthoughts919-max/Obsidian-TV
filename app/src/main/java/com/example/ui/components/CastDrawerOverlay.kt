package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.cast.CastDevice
import com.example.ui.theme.ChannelNumberTextStyle
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianHdCyan
import com.example.ui.theme.ObsidianIndigo
import com.example.ui.theme.ObsidianIndigoBright
import com.example.ui.theme.ObsidianIndigoFocusBg
import com.example.ui.theme.ObsidianIndigoSurface
import com.example.ui.theme.ObsidianLiveRed
import com.example.ui.theme.ObsidianSuccess
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianSurfaceTranslucent
import com.example.ui.theme.ObsidianTextMuted
import com.example.ui.theme.ObsidianTextPrimary
import com.example.ui.theme.ObsidianTextSecondary
import com.example.ui.theme.QualityTagTextStyle
import com.example.ui.viewmodel.TvOverlayMode
import com.example.ui.viewmodel.TvPlayerUiState
import kotlinx.coroutines.delay

@Composable
fun CastDrawerOverlay(
  state: TvPlayerUiState,
  onRescanDevices: () -> Unit,
  onConnectDevice: (CastDevice) -> Unit,
  onConnectManualAddress: (String) -> Unit,
  onCastCurrentChannel: () -> Unit,
  onSyncManifestToTv: () -> Unit,
  onDisconnectCast: () -> Unit,
  onToggleReceiver: (Boolean) -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isVisible = state.overlayMode == TvOverlayMode.CAST_DRAWER
  var manualAddress by remember { mutableStateOf("") }
  val focusManager = LocalFocusManager.current
  val keyboardController = LocalSoftwareKeyboardController.current
  val rescanFocusRequester = remember { FocusRequester() }

  AnimatedVisibility(
    visible = isVisible,
    enter = fadeIn() + slideInHorizontally { it / 2 },
    exit = fadeOut() + slideOutHorizontally { it / 2 },
    modifier = modifier.fillMaxSize(),
  ) {
    LaunchedEffect(isVisible) {
      if (isVisible) {
        delay(160)
        runCatching { rescanFocusRequester.requestFocus() }
      }
    }

    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .background(ObsidianBackground.copy(alpha = 0.45f))
          .safeDrawingPadding()
          .padding(horizontal = 20.dp, vertical = 16.dp),
      contentAlignment = Alignment.CenterEnd,
    ) {
      Surface(
        modifier =
          Modifier
            .fillMaxHeight()
            .widthIn(min = 340.dp, max = 440.dp)
            .fillMaxWidth(0.45f)
            .testTag("cast_drawer_overlay"),
        shape = RoundedCornerShape(20.dp),
        color = ObsidianSurfaceTranslucent,
        border = BorderStroke(1.dp, ObsidianBorder),
      ) {
        Column(
          modifier = Modifier.fillMaxSize().padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          // Header
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector =
                  if (state.isCastingToTv) Icons.Filled.CastConnected else Icons.Filled.Cast,
                contentDescription = null,
                tint = if (state.isCastingToTv) ObsidianHdCyan else ObsidianIndigoBright,
                modifier = Modifier.size(22.dp),
              )
              Column {
                Text(
                  text = stringResource(R.string.cast_drawer_title),
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                  color = ObsidianTextPrimary,
                )
                Text(
                  text = stringResource(R.string.cast_drawer_subtitle),
                  style = MaterialTheme.typography.labelSmall,
                  color = ObsidianTextSecondary,
                )
              }
            }

            TvFocusIconButton(
              icon = Icons.Filled.Close,
              contentDescription = stringResource(R.string.cd_close_panel),
              onClick = onClose,
              size = 48.dp,
              filledBackground = true,
              modifier = Modifier.testTag("cast_drawer_close_button"),
            )
          }

          HorizontalDivider(color = ObsidianBorder)

          Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            // 1. Active Cast Connection Card (when phone is connected to TV)
            val connected = state.connectedCastDevice
            if (connected != null) {
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = ObsidianIndigoSurface,
                border = BorderStroke(1.dp, ObsidianIndigoBright.copy(alpha = 0.7f)),
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(14.dp),
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Tv,
                      contentDescription = null,
                      tint = ObsidianHdCyan,
                      modifier = Modifier.size(20.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = "Connected to ${connected.name}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = ObsidianTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      val nowPlaying =
                        state.castRemoteStatus?.channelName?.let { ch ->
                          val num = state.castRemoteStatus.channelNumber?.let { "CH $it · " } ?: ""
                          "$num$ch · ${state.castRemoteStatus.playbackStatus}"
                        } ?: connected.addressLabel
                      Text(
                        text = nowPlaying,
                        style = MaterialTheme.typography.labelSmall,
                        color = ObsidianTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                  }

                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    if (state.currentChannel != null) {
                      TvFocusButton(
                        label = stringResource(R.string.cast_send_channel),
                        icon = Icons.Filled.PlayArrow,
                        prominent = true,
                        compact = true,
                        onClick = onCastCurrentChannel,
                        modifier = Modifier.weight(1f).testTag("cast_send_current_button"),
                      )
                    }
                    if (state.manifestUrl.isNotBlank()) {
                      TvFocusButton(
                        label = stringResource(R.string.cast_sync_manifest),
                        icon = Icons.Filled.CloudSync,
                        compact = true,
                        onClick = onSyncManifestToTv,
                        modifier = Modifier.weight(1f).testTag("cast_sync_manifest_button"),
                      )
                    }
                  }

                  TvFocusButton(
                    label = stringResource(R.string.cast_disconnect),
                    icon = Icons.Filled.LinkOff,
                    compact = true,
                    onClick = onDisconnectCast,
                    modifier = Modifier.fillMaxWidth().testTag("cast_disconnect_button"),
                  )
                }
              }
            }

            // 2. Discovered TVs on Same Wi-Fi
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text = stringResource(R.string.cast_section_nearby).uppercase(),
                  style = QualityTagTextStyle,
                  color = ObsidianTextMuted,
                )
                if (state.isScanningCastDevices) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(12.dp),
                    strokeWidth = 1.8.dp,
                    color = ObsidianIndigoBright,
                  )
                }
              }
              TvFocusButton(
                label = stringResource(R.string.cast_rescan),
                icon = Icons.Filled.Refresh,
                compact = true,
                onClick = onRescanDevices,
                modifier =
                  Modifier
                    .focusRequester(rescanFocusRequester)
                    .testTag("cast_rescan_button"),
              )
            }

            if (state.discoveredCastDevices.isEmpty()) {
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = ObsidianSurfaceElevated,
                border = BorderStroke(1.dp, ObsidianBorder),
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(14.dp),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Text(
                    text = stringResource(R.string.cast_no_devices_title),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = ObsidianTextPrimary,
                  )
                  Text(
                    text = stringResource(R.string.cast_no_devices_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = ObsidianTextSecondary,
                  )
                }
              }
            } else {
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.discoveredCastDevices.forEachIndexed { idx, device ->
                  val isConnected =
                    state.connectedCastDevice?.host == device.host &&
                      state.connectedCastDevice.port == device.port
                  CastDeviceRow(
                    device = device,
                    index = idx,
                    connected = isConnected,
                    onClick = { onConnectDevice(device) },
                  )
                }
              }
            }

            // 3. Connect by TV IP Address (reliable fallback when routers block mDNS)
            Text(
              text = stringResource(R.string.cast_section_manual_ip).uppercase(),
              style = QualityTagTextStyle,
              color = ObsidianTextMuted,
            )
            OutlinedTextField(
              value = manualAddress,
              onValueChange = { manualAddress = it.replace("\n", "").replace("\r", "") },
              modifier =
                Modifier
                  .fillMaxWidth()
                  .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.type == KeyEventType.KeyDown) {
                      when (keyEvent.key) {
                        Key.DirectionDown -> {
                          focusManager.moveFocus(FocusDirection.Down)
                          true
                        }
                        Key.DirectionUp -> {
                          focusManager.moveFocus(FocusDirection.Up)
                          true
                        }
                        Key.DirectionCenter,
                        Key.Enter,
                        Key.NumPadEnter -> {
                          keyboardController?.show()
                          false
                        }
                        else -> false
                      }
                    } else {
                      false
                    }
                  }
                  .testTag("cast_manual_ip_input"),
              singleLine = true,
              placeholder = {
                Text(
                  text = stringResource(R.string.cast_hint_manual_ip),
                  style = MaterialTheme.typography.bodySmall,
                  color = ObsidianTextMuted,
                )
              },
              textStyle = MaterialTheme.typography.bodySmall.copy(color = ObsidianTextPrimary),
              shape = RoundedCornerShape(12.dp),
              keyboardOptions =
                KeyboardOptions(
                  keyboardType = KeyboardType.Uri,
                  imeAction = ImeAction.Done,
                ),
              keyboardActions =
                KeyboardActions(
                  onDone = {
                    keyboardController?.hide()
                    if (manualAddress.isNotBlank()) {
                      onConnectManualAddress(manualAddress)
                    }
                  },
                ),
              colors =
                OutlinedTextFieldDefaults.colors(
                  focusedBorderColor = ObsidianIndigoBright,
                  unfocusedBorderColor = ObsidianBorder,
                  focusedContainerColor = ObsidianIndigoFocusBg.copy(alpha = 0.45f),
                  unfocusedContainerColor = ObsidianBackground.copy(alpha = 0.7f),
                  cursorColor = ObsidianIndigoBright,
                ),
            )

            if (!state.castConnectionError.isNullOrBlank()) {
              Text(
                text = state.castConnectionError,
                style = MaterialTheme.typography.bodySmall,
                color = ObsidianLiveRed,
              )
            }

            TvFocusButton(
              label = stringResource(R.string.cast_connect_ip),
              icon = Icons.Filled.Link,
              prominent = true,
              onClick = {
                keyboardController?.hide()
                onConnectManualAddress(manualAddress)
              },
              modifier = Modifier.fillMaxWidth().testTag("cast_connect_ip_button"),
            )

            // 4. This Device as Cast Receiver (TV shows its LAN IP here!)
            Text(
              text = stringResource(R.string.cast_section_this_device).uppercase(),
              style = QualityTagTextStyle,
              color = ObsidianTextMuted,
            )
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = ObsidianSurfaceElevated,
              border = BorderStroke(1.dp, ObsidianBorder),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Wifi,
                    contentDescription = null,
                    tint = if (state.isCastReceiverActive) ObsidianSuccess else ObsidianTextMuted,
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text =
                      if (state.isCastReceiverActive) stringResource(R.string.cast_receiver_ready)
                      else stringResource(R.string.cast_receiver_off),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = ObsidianTextPrimary,
                  )
                }

                if (state.isCastReceiverActive && !state.localReceiverAddress.isNullOrBlank()) {
                  Row(
                    modifier =
                      Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ObsidianBackground.copy(alpha = 0.75f))
                        .border(1.dp, ObsidianIndigo.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text(
                      text = "TV IP",
                      style = QualityTagTextStyle,
                      color = ObsidianTextMuted,
                    )
                    Text(
                      text = state.localReceiverAddress,
                      style = ChannelNumberTextStyle,
                      color = ObsidianHdCyan,
                      modifier = Modifier.testTag("cast_local_receiver_address"),
                    )
                  }
                }

                Text(
                  text = stringResource(R.string.cast_receiver_hint),
                  style = MaterialTheme.typography.bodySmall,
                  color = ObsidianTextSecondary,
                )

                TvFocusButton(
                  label =
                    if (state.isCastReceiverActive) stringResource(R.string.cast_stop_receiver)
                    else stringResource(R.string.cast_start_receiver),
                  icon = Icons.Filled.Tv,
                  selected = state.isCastReceiverActive,
                  compact = true,
                  onClick = { onToggleReceiver(!state.isCastReceiverActive) },
                  modifier = Modifier.fillMaxWidth().testTag("cast_toggle_receiver_button"),
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CastDeviceRow(
  device: CastDevice,
  index: Int,
  connected: Boolean,
  onClick: () -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val isFocused by interactionSource.collectIsFocusedAsState()

  val bgColor by animateColorAsState(
    targetValue =
      when {
        isFocused -> ObsidianIndigoFocusBg
        connected -> ObsidianIndigoSurface
        else -> ObsidianSurfaceElevated
      },
    label = "cast_device_bg",
  )

  val borderColor by animateColorAsState(
    targetValue =
      when {
        isFocused -> ObsidianIndigoBright
        connected -> ObsidianHdCyan
        else -> ObsidianBorder
      },
    label = "cast_device_border",
  )

  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = 56.dp)
        .clip(RoundedCornerShape(12.dp))
        .background(bgColor)
        .border(if (isFocused) 2.dp else 1.dp, borderColor, RoundedCornerShape(12.dp))
        .clickable(
          interactionSource = interactionSource,
          indication = ripple(color = ObsidianIndigoBright),
          onClick = onClick,
        )
        .padding(horizontal = 12.dp, vertical = 10.dp)
        .testTag("cast_device_item_$index"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Icon(
      imageVector = if (connected) Icons.Filled.CastConnected else Icons.Filled.Tv,
      contentDescription = null,
      tint = if (connected || isFocused) ObsidianHdCyan else ObsidianIndigoBright,
      modifier = Modifier.size(22.dp),
    )

    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = device.name,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        color = ObsidianTextPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      val sub =
        buildString {
          append(device.addressLabel)
          if (!device.currentChannelName.isNullOrBlank()) {
            append("  ·  ")
            append(device.currentChannelName)
          }
        }
      Text(
        text = sub,
        style = MaterialTheme.typography.labelSmall,
        color = ObsidianTextSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    if (connected) {
      Text(
        text = "LIVE",
        style = QualityTagTextStyle,
        color = ObsidianSuccess,
      )
    }
  }
}
