package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.cast.CastCommand
import com.example.data.model.AspectRatioMode
import com.example.ui.theme.ChannelNumberTextStyle
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianHdCyan
import com.example.ui.theme.ObsidianIndigo
import com.example.ui.theme.ObsidianIndigoBright
import com.example.ui.theme.ObsidianSdViolet
import com.example.ui.theme.ObsidianTextPrimary
import com.example.ui.theme.ObsidianTextSecondary
import com.example.ui.theme.QualityTagTextStyle
import com.example.ui.viewmodel.TvPlayerUiState

/**
 * Displayed on the mobile phone when actively casting to an Android TV.
 * Local phone video playback stays paused while the TV streams directly, turning the phone
 * into a frosted-glass bridge remote controller.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CastRemoteControlOverlay(
  state: TvPlayerUiState,
  onSendCommand: (CastCommand) -> Unit,
  onOpenGuide: () -> Unit,
  onOpenCastDrawer: () -> Unit,
  onSyncManifest: () -> Unit,
  onDisconnect: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val device = state.connectedCastDevice ?: return
  val remote = state.castRemoteStatus
  val channelName = remote?.channelName ?: state.currentChannel?.name ?: "Ready to cast"
  val channelNumber = remote?.channelNumber ?: state.currentChannel?.channelNumber
  val aspectLabel = AspectRatioMode.fromKey(remote?.aspectRatioKey).label

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(
          Brush.radialGradient(
            colors =
              listOf(
                ObsidianIndigo.copy(alpha = 0.24f),
                ObsidianBackground.copy(alpha = 0.94f),
                Color.Black,
              )
          )
        )
        .padding(horizontal = 20.dp, vertical = 20.dp),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().testTag("cast_remote_control_card"),
      shape = RoundedCornerShape(22.dp),
      color = Color(0xCC12162A),
      border = BorderStroke(1.dp, ObsidianIndigoBright.copy(alpha = 0.45f)),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // Connected TV pill
        Row(
          modifier =
            Modifier
              .clip(RoundedCornerShape(20.dp))
              .background(ObsidianIndigo.copy(alpha = 0.28f))
              .border(1.dp, ObsidianHdCyan.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
              .padding(horizontal = 12.dp, vertical = 5.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.CastConnected,
            contentDescription = null,
            tint = ObsidianHdCyan,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = "PLAYING ON ${device.name.uppercase()}",
            style = QualityTagTextStyle,
            color = ObsidianHdCyan,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        // Now playing on TV
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            if (channelNumber != null && channelNumber > 0) {
              Text(
                text = "CH $channelNumber",
                style = ChannelNumberTextStyle,
                color = ObsidianIndigoBright,
              )
            }
            Text(
              text = channelName,
              style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
              color = ObsidianTextPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          val metaParts =
            listOfNotNull(
              remote?.qualityLabel,
              remote?.resolution,
              remote?.playbackStatus?.lowercase()?.replaceFirstChar { it.uppercase() },
              "Direct TV stream",
            )
          Text(
            text = metaParts.joinToString("  ·  "),
            style = MaterialTheme.typography.bodySmall,
            color = ObsidianTextSecondary,
            textAlign = TextAlign.Center,
          )
        }

        Spacer(modifier = Modifier.height(2.dp))

        // Remote Bridge Controls
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          TvFocusButton(
            label = stringResource(R.string.action_prev_channel),
            icon = Icons.Filled.SkipPrevious,
            compact = true,
            glassStyle = true,
            onClick = { onSendCommand(CastCommand.ZAP_PREV) },
            modifier = Modifier.testTag("cast_remote_prev_button"),
          )
          TvFocusButton(
            label = stringResource(R.string.action_next_channel),
            icon = Icons.Filled.SkipNext,
            compact = true,
            glassStyle = true,
            onClick = { onSendCommand(CastCommand.ZAP_NEXT) },
            modifier = Modifier.testTag("cast_remote_next_button"),
          )
          if (remote?.hasPairedSibling == true) {
            val switchToSd = remote.pairedSiblingIsSd
            TvFocusButton(
              label =
                if (switchToSd) stringResource(R.string.action_switch_to_sd)
                else stringResource(R.string.action_switch_to_hd),
              icon = Icons.Filled.HighQuality,
              iconTint = if (switchToSd) ObsidianSdViolet else ObsidianHdCyan,
              compact = true,
              glassStyle = true,
              onClick = { onSendCommand(CastCommand.SWITCH_HD_SD) },
              modifier = Modifier.testTag("cast_remote_hdsd_button"),
            )
          }
          TvFocusButton(
            label = aspectLabel,
            icon = Icons.Filled.AspectRatio,
            compact = true,
            glassStyle = true,
            onClick = { onSendCommand(CastCommand.CYCLE_ASPECT) },
            modifier = Modifier.testTag("cast_remote_aspect_button"),
          )
          TvFocusButton(
            label = stringResource(R.string.action_retry),
            icon = Icons.Filled.Refresh,
            compact = true,
            glassStyle = true,
            onClick = { onSendCommand(CastCommand.RETRY) },
            modifier = Modifier.testTag("cast_remote_retry_button"),
          )
          TvFocusButton(
            label = stringResource(R.string.action_guide),
            icon = Icons.AutoMirrored.Filled.List,
            prominent = true,
            compact = true,
            glassStyle = true,
            onClick = onOpenGuide,
            modifier = Modifier.testTag("cast_remote_guide_button"),
          )
          if (remote?.hasManifest == false && state.manifestUrl.isNotBlank()) {
            TvFocusButton(
              label = stringResource(R.string.cast_sync_manifest),
              icon = Icons.Filled.CloudSync,
              selected = true,
              compact = true,
              glassStyle = true,
              onClick = onSyncManifest,
              modifier = Modifier.testTag("cast_remote_sync_button"),
            )
          }
          TvFocusButton(
            label = stringResource(R.string.action_cast),
            icon = Icons.Filled.CastConnected,
            compact = true,
            glassStyle = true,
            onClick = onOpenCastDrawer,
            modifier = Modifier.testTag("cast_remote_devices_button"),
          )
          TvFocusButton(
            label = stringResource(R.string.cast_disconnect),
            icon = Icons.Filled.LinkOff,
            compact = true,
            glassStyle = true,
            onClick = onDisconnect,
            modifier = Modifier.testTag("cast_remote_disconnect_button"),
          )
        }
      }
    }
  }
}
