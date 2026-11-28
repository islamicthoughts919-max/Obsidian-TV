package com.example.ui.components

import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import com.example.R
import com.example.data.model.AspectRatioMode
import com.example.data.model.ChannelQuality
import com.example.data.model.StreamSource
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianHdCyan
import com.example.ui.theme.ObsidianIndigo
import com.example.ui.theme.ObsidianIndigoBright
import com.example.ui.theme.ObsidianIndigoFocusBg
import com.example.ui.theme.ObsidianIndigoSurface
import com.example.ui.theme.ObsidianSdViolet
import com.example.ui.theme.ObsidianSuccess
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianSurfaceTranslucent
import com.example.ui.theme.ObsidianTextMuted
import com.example.ui.theme.ObsidianTextPrimary
import com.example.ui.theme.ObsidianTextSecondary
import com.example.ui.theme.QualityTagTextStyle
import com.example.ui.viewmodel.TvOverlayMode
import com.example.ui.viewmodel.TvPlayerUiState

@Composable
fun SideDrawerOverlay(
  state: TvPlayerUiState,
  onSwitchTab: (TvOverlayMode) -> Unit,
  onSelectStreamSource: (Int) -> Unit,
  onSelectAspectRatio: (AspectRatioMode) -> Unit,
  onSwitchHdSd: () -> Unit,
  onSaveManifestUrl: (String) -> Unit,
  onResetManifestUrl: () -> Unit,
  onSaveStreamProxy: (String) -> Unit,
  onClearRecents: () -> Unit,
  onRefreshGuide: () -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isVisible =
    state.overlayMode == TvOverlayMode.SOURCES_DRAWER ||
      state.overlayMode == TvOverlayMode.SETTINGS_DRAWER
  val isSourcesTab = state.overlayMode == TvOverlayMode.SOURCES_DRAWER

  var manifestDraft by remember(state.manifestUrl) { mutableStateOf(state.manifestUrl) }
  LaunchedEffect(state.manifestUrl) { manifestDraft = state.manifestUrl }
  var proxyDraft by remember(state.streamProxy) { mutableStateOf(state.streamProxy) }
  LaunchedEffect(state.streamProxy) { proxyDraft = state.streamProxy }

  val context = LocalContext.current
  val focusManager = LocalFocusManager.current
  val keyboardController = LocalSoftwareKeyboardController.current
  val manifestFieldFocusRequester = remember { FocusRequester() }
  val saveManifestFocusRequester = remember { FocusRequester() }
  val sourcesTabFocusRequester = remember { FocusRequester() }
  val firstSourceFocusRequester = remember { FocusRequester() }

  AnimatedVisibility(
    visible = isVisible,
    enter = fadeIn() + slideInHorizontally { it / 2 },
    exit = fadeOut() + slideOutHorizontally { it / 2 },
    modifier = modifier.fillMaxSize(),
  ) {
    // Move Android TV D-Pad focus immediately into the drawer once composed
    LaunchedEffect(state.overlayMode) {
      delay(180)
      when (state.overlayMode) {
        TvOverlayMode.SETTINGS_DRAWER -> {
          runCatching { manifestFieldFocusRequester.requestFocus() }
        }
        TvOverlayMode.SOURCES_DRAWER -> {
          val focusedSource =
            if (state.streamSources.isNotEmpty()) {
              runCatching { firstSourceFocusRequester.requestFocus() }.isSuccess
            } else {
              false
            }
          if (!focusedSource) {
            runCatching { sourcesTabFocusRequester.requestFocus() }
          }
        }
        else -> Unit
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
            .widthIn(min = 340.dp, max = 420.dp)
            .fillMaxWidth(0.42f)
            .testTag("side_drawer_overlay"),
        shape = RoundedCornerShape(20.dp),
        color = ObsidianSurfaceTranslucent,
        border = BorderStroke(1.dp, ObsidianBorder),
      ) {
        Column(
          modifier = Modifier.fillMaxSize().padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          // Drawer Header + Mode Switcher + Close
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              TvFocusButton(
                label = stringResource(R.string.action_sources),
                icon = Icons.Filled.Tune,
                selected = isSourcesTab,
                onClick = { onSwitchTab(TvOverlayMode.SOURCES_DRAWER) },
                modifier =
                  Modifier
                    .focusRequester(sourcesTabFocusRequester)
                    .testTag("drawer_tab_sources"),
              )
              TvFocusButton(
                label = stringResource(R.string.action_settings),
                icon = Icons.Filled.Settings,
                selected = !isSourcesTab,
                onClick = { onSwitchTab(TvOverlayMode.SETTINGS_DRAWER) },
                modifier = Modifier.testTag("drawer_tab_settings"),
              )
            }

            TvFocusIconButton(
              icon = Icons.Filled.Close,
              contentDescription = stringResource(R.string.cd_close_panel),
              onClick = onClose,
              size = 48.dp,
              filledBackground = true,
              modifier = Modifier.testTag("drawer_close_button"),
            )
          }

          HorizontalDivider(color = ObsidianBorder)

          Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(18.dp),
          ) {
            if (isSourcesTab) {
              // 1. Paired HD <-> SD Switch Card (when sibling exists)
              val sibling = state.pairedSiblingChannel
              if (sibling != null) {
                val switchToSd = sibling.quality == ChannelQuality.SD
                DrawerSectionTitle(stringResource(R.string.section_sibling_feed))
                Surface(
                  shape = RoundedCornerShape(14.dp),
                  color = ObsidianSurfaceElevated,
                  border = BorderStroke(1.dp, ObsidianBorder),
                ) {
                  Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    Text(
                      text =
                        if (switchToSd) {
                          "Paired SD feed available: ${sibling.name} (CH ${sibling.channelNumber})"
                        } else {
                          "Paired HD feed available: ${sibling.name} (CH ${sibling.channelNumber})"
                        },
                      style = MaterialTheme.typography.bodySmall,
                      color = ObsidianTextSecondary,
                    )
                    TvFocusButton(
                      label =
                        if (switchToSd) stringResource(R.string.action_switch_to_sd)
                        else stringResource(R.string.action_switch_to_hd),
                      icon = Icons.Filled.HighQuality,
                      iconTint = if (switchToSd) ObsidianSdViolet else ObsidianHdCyan,
                      selected = true,
                      onClick = onSwitchHdSd,
                      modifier = Modifier.fillMaxWidth().testTag("drawer_hd_sd_switch_button"),
                    )
                  }
                }
              }

              // 2. Stream Sources List
              DrawerSectionTitle(stringResource(R.string.section_stream_sources))
              if (state.streamSources.isEmpty()) {
                Text(
                  text = stringResource(R.string.label_no_sources),
                  style = MaterialTheme.typography.bodySmall,
                  color = ObsidianTextMuted,
                )
              } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  state.streamSources.forEachIndexed { idx, source ->
                    StreamSourceRow(
                      source = source,
                      index = idx,
                      selected = idx == state.activeStreamIndex,
                      onClick = { onSelectStreamSource(idx) },
                      modifier =
                        if (idx == 0) Modifier.focusRequester(firstSourceFocusRequester)
                        else Modifier,
                    )
                  }
                }
              }

              // 3. Aspect Ratio Selector (Fit / Safe / 16:9 / Zoom / Stretch / 4:3)
              DrawerSectionTitle(stringResource(R.string.section_aspect_ratio))
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AspectRatioMode.entries.chunked(2).forEach { rowModes ->
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    rowModes.forEach { mode ->
                      TvFocusButton(
                        label = mode.label,
                        selected = state.aspectRatioMode == mode,
                        onClick = { onSelectAspectRatio(mode) },
                        modifier = Modifier.weight(1f).testTag("aspect_option_${mode.storageKey}"),
                      )
                    }
                  }
                }
                Text(
                  text = stringResource(R.string.aspect_sports_hint),
                  style = MaterialTheme.typography.bodySmall,
                  color = ObsidianTextMuted,
                )
              }
            } else {
              // SETTINGS & REMOTE TAB
              if (state.isCastReceiverActive && !state.localReceiverAddress.isNullOrBlank()) {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = ObsidianIndigoSurface,
                  border = BorderStroke(1.dp, ObsidianHdCyan.copy(alpha = 0.5f)),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text(
                      text = "Cast from Phone · TV IP",
                      style = MaterialTheme.typography.labelSmall,
                      color = ObsidianTextSecondary,
                    )
                    Text(
                      text = state.localReceiverAddress,
                      style = MaterialTheme.typography.labelMedium,
                      color = ObsidianHdCyan,
                    )
                  }
                }
              }
              DrawerSectionTitle(stringResource(R.string.section_manifest_url))
              OutlinedTextField(
                value = manifestDraft,
                onValueChange = { manifestDraft = it.replace("\n", "").replace("\r", "") },
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .focusRequester(manifestFieldFocusRequester)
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
                    .testTag("settings_manifest_url_input"),
                placeholder = {
                  Text(
                    text = stringResource(R.string.hint_manifest_url),
                    style = MaterialTheme.typography.bodySmall,
                    color = ObsidianTextMuted,
                  )
                },
                textStyle = MaterialTheme.typography.bodySmall.copy(color = ObsidianTextPrimary),
                singleLine = true,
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
                      focusManager.moveFocus(FocusDirection.Down)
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

              Text(
                text = stringResource(R.string.settings_tv_input_hint),
                style = MaterialTheme.typography.labelSmall,
                color = ObsidianTextMuted,
              )

              TvFocusButton(
                label = stringResource(R.string.action_save_manifest),
                icon = Icons.Filled.Save,
                prominent = true,
                onClick = {
                  keyboardController?.hide()
                  onSaveManifestUrl(manifestDraft)
                },
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .focusRequester(saveManifestFocusRequester)
                    .testTag("settings_save_manifest_button"),
              )

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                TvFocusButton(
                  label = stringResource(R.string.action_paste),
                  icon = Icons.Filled.ContentPaste,
                  onClick = {
                    val clipboard =
                      context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    val pasted =
                      clipboard
                        ?.primaryClip
                        ?.getItemAt(0)
                        ?.coerceToText(context)
                        ?.toString()
                        ?.trim()
                    if (!pasted.isNullOrBlank()) {
                      manifestDraft = pasted
                      runCatching { saveManifestFocusRequester.requestFocus() }
                    }
                  },
                  modifier = Modifier.weight(1f).testTag("settings_paste_manifest_button"),
                )
                TvFocusButton(
                  label = stringResource(R.string.action_reset_default),
                  icon = Icons.Filled.Restore,
                  onClick = onResetManifestUrl,
                  modifier = Modifier.weight(1f).testTag("settings_reset_manifest_button"),
                )
              }

              // Optional HTTP Proxy (for non-Indian IP testing)
              DrawerSectionTitle(stringResource(R.string.section_stream_proxy))
              OutlinedTextField(
                value = proxyDraft,
                onValueChange = { proxyDraft = it.replace("\n", "").replace("\r", "") },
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
                    .testTag("settings_stream_proxy_input"),
                singleLine = true,
                placeholder = {
                  Text(
                    text = stringResource(R.string.hint_stream_proxy),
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
                      focusManager.moveFocus(FocusDirection.Down)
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
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                TvFocusButton(
                  label = stringResource(R.string.action_save_proxy),
                  icon = Icons.Filled.Save,
                  onClick = {
                    keyboardController?.hide()
                    onSaveStreamProxy(proxyDraft)
                  },
                  modifier = Modifier.weight(1f).testTag("settings_save_proxy_button"),
                )
                TvFocusButton(
                  label = stringResource(R.string.action_clear_proxy),
                  icon = Icons.Filled.Restore,
                  onClick = {
                    proxyDraft = ""
                    onSaveStreamProxy("")
                  },
                  modifier = Modifier.testTag("settings_clear_proxy_button"),
                )
              }

              // Playback Diagnostics readout
              if (!state.lastStreamDiagnostic.isNullOrBlank()) {
                DrawerSectionTitle(stringResource(R.string.section_stream_diagnostics))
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
                      text = state.lastStreamDiagnostic,
                      style = MaterialTheme.typography.bodySmall,
                      color = ObsidianTextPrimary,
                    )
                    Text(
                      text =
                        if (state.streamProxy.isBlank()) "Mode: Direct on-device connection"
                        else "Mode: HTTP Proxy (${state.streamProxy})",
                      style = MaterialTheme.typography.labelSmall,
                      color = ObsidianTextMuted,
                    )
                  }
                }
              }

              // Guide Cache & Manual Refresh
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = ObsidianSurfaceElevated,
                border = BorderStroke(1.dp, ObsidianBorder),
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(14.dp),
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Text(
                    text = stringResource(R.string.label_guide_cached, state.allChannels.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = ObsidianTextSecondary,
                  )
                  TvFocusButton(
                    label = stringResource(R.string.action_refresh_guide),
                    icon = Icons.Filled.Refresh,
                    onClick = onRefreshGuide,
                    modifier = Modifier.fillMaxWidth().testTag("settings_refresh_guide_button"),
                  )
                  if (state.recentChannelIds.isNotEmpty()) {
                    TvFocusButton(
                      label = "${stringResource(R.string.action_clear_recents)} (${state.recentChannelIds.size})",
                      icon = Icons.Filled.DeleteSweep,
                      onClick = onClearRecents,
                      modifier = Modifier.fillMaxWidth().testTag("settings_clear_recents_button"),
                    )
                  }
                }
              }

              // Remote Shortcut Cheat Sheet
              DrawerSectionTitle(stringResource(R.string.section_remote_shortcuts))
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = ObsidianSurfaceElevated,
                border = BorderStroke(1.dp, ObsidianBorder),
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(14.dp),
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  ShortcutHintRow("Up / Down", "Next / Prev channel (or CH+/-)")
                  ShortcutHintRow("Left / Right", "Open & browse bottom tray")
                  ShortcutHintRow("OK / Enter", "Open Guide or select item")
                  ShortcutHintRow("0 – 9", "Direct channel number dial")
                  ShortcutHintRow("Back", "Hide tray, close panel, or exit")
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun DrawerSectionTitle(text: String) {
  Text(
    text = text.uppercase(),
    style = QualityTagTextStyle,
    color = ObsidianTextMuted,
  )
}

@Composable
private fun StreamSourceRow(
  source: StreamSource,
  index: Int,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val isFocused by interactionSource.collectIsFocusedAsState()

  val bgColor by animateColorAsState(
    targetValue =
      when {
        isFocused -> ObsidianIndigoFocusBg
        selected -> ObsidianIndigoSurface
        else -> ObsidianSurfaceElevated
      },
    label = "source_row_bg",
  )

  val borderColor by animateColorAsState(
    targetValue =
      when {
        isFocused -> ObsidianIndigoBright
        selected -> ObsidianIndigo
        else -> ObsidianBorder
      },
    label = "source_row_border",
  )

  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = 52.dp)
        .clip(RoundedCornerShape(12.dp))
        .background(bgColor)
        .border(if (isFocused) 2.dp else 1.dp, borderColor, RoundedCornerShape(12.dp))
        .clickable(
          interactionSource = interactionSource,
          indication = ripple(color = ObsidianIndigoBright),
          onClick = onClick,
        )
        .padding(horizontal = 12.dp, vertical = 10.dp)
        .testTag("stream_source_item_$index"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
      Text(
        text = source.label,
        style = MaterialTheme.typography.titleSmall,
        color = ObsidianTextPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = source.qualityBadge,
          style = QualityTagTextStyle,
          color = if (source.isAutoHls) ObsidianHdCyan else ObsidianIndigoBright,
        )
        Text(
          text = if (source.url.startsWith("https", true)) "HTTPS" else "HTTP",
          style = MaterialTheme.typography.labelSmall,
          color = ObsidianTextMuted,
        )
      }
    }

    if (selected) {
      Icon(
        imageVector = Icons.Filled.CheckCircle,
        contentDescription = null,
        tint = ObsidianSuccess,
        modifier = Modifier.size(20.dp),
      )
    }
  }
}

@Composable
private fun ShortcutHintRow(keyLabel: String, description: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      modifier =
        Modifier
          .width(92.dp)
          .clip(RoundedCornerShape(7.dp))
          .background(ObsidianBackground.copy(alpha = 0.75f))
          .border(1.dp, ObsidianBorder, RoundedCornerShape(7.dp))
          .padding(horizontal = 8.dp, vertical = 5.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      Icon(
        imageVector = Icons.Filled.Keyboard,
        contentDescription = null,
        tint = ObsidianIndigoBright,
        modifier = Modifier.size(12.dp),
      )
      Spacer(modifier = Modifier.width(5.dp))
      Text(
        text = keyLabel,
        style = QualityTagTextStyle,
        color = ObsidianTextPrimary,
        maxLines = 1,
      )
    }
    Text(
      text = description,
      style = MaterialTheme.typography.bodySmall,
      color = ObsidianTextSecondary,
      modifier = Modifier.weight(1f),
    )
  }
}
