package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.ChannelQuality
import com.example.ui.theme.ChannelNumberTextStyle
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianFavoriteGold
import com.example.ui.theme.ObsidianHdCyan
import com.example.ui.theme.ObsidianIndigo
import com.example.ui.theme.ObsidianIndigoBright
import com.example.ui.theme.ObsidianLiveRed
import com.example.ui.theme.ObsidianSdViolet
import com.example.ui.theme.ObsidianSurfaceTranslucent
import com.example.ui.theme.ObsidianTextMuted
import com.example.ui.theme.ObsidianTextPrimary
import com.example.ui.theme.ObsidianTextSecondary
import com.example.ui.theme.ObsidianWarning
import com.example.ui.viewmodel.PlaybackStatus
import com.example.ui.viewmodel.TvPlayerUiState

@Composable
fun NowPlayingBanner(
  state: TvPlayerUiState,
  visible: Boolean,
  onPrevChannel: () -> Unit,
  onNextChannel: () -> Unit,
  onSwitchHdSd: () -> Unit,
  onCycleAspectRatio: () -> Unit,
  onOpenSources: () -> Unit,
  onToggleFavorite: () -> Unit,
  onOpenGuide: () -> Unit,
  onOpenSettings: () -> Unit,
  onRetry: () -> Unit,
  onBannerInteraction: () -> Unit,
  modifier: Modifier = Modifier,
) {
  AnimatedVisibility(
    visible = visible && state.currentChannel != null,
    enter = fadeIn() + slideInVertically { it / 2 },
    exit = fadeOut() + slideOutVertically { it / 2 },
    modifier = modifier,
  ) {
    val channel = state.currentChannel ?: return@AnimatedVisibility
    val pairedSibling = state.pairedSiblingChannel

    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .background(
            Brush.verticalGradient(
              colors =
                listOf(
                  Color.Transparent,
                  ObsidianBackground.copy(alpha = 0.72f),
                  ObsidianBackground.copy(alpha = 0.94f),
                )
            )
          )
          .navigationBarsPadding()
          .padding(horizontal = 28.dp, vertical = 20.dp),
    ) {
      Surface(
        modifier = Modifier.fillMaxWidth().testTag("now_playing_banner"),
        shape = RoundedCornerShape(18.dp),
        color = ObsidianSurfaceTranslucent,
        border = BorderStroke(1.dp, ObsidianBorder),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          // Top info row: Channel Number + Logo + Name + Metadata + Status pill
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            // Tabular Channel Number Badge
            Box(
              modifier =
                Modifier
                  .clip(RoundedCornerShape(10.dp))
                  .background(ObsidianIndigo.copy(alpha = 0.18f))
                  .border(1.dp, ObsidianIndigo.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                  .padding(horizontal = 12.dp, vertical = 8.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = channel.channelNumber.toString(),
                style = ChannelNumberTextStyle.copy(fontSize = 20.sp),
                color = ObsidianIndigoBright,
              )
            }

            Spacer(modifier = Modifier.width(14.dp))

            ChannelLogoBadge(
              logoUrl = channel.logoUrl,
              monogram = channel.monogram,
              channelKey = channel.id,
              size = 52.dp,
            )

            Spacer(modifier = Modifier.width(14.dp))

            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text = channel.name,
                  style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                  color = ObsidianTextPrimary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f, fill = false),
                )
                QualityPill(quality = channel.quality)
                if (state.playbackStatus == PlaybackStatus.PLAYING) {
                  LiveIndicatorPill()
                }
              }

              // Bouquet · Language · HD/SD · Stream Quality
              val streamQualityLabel =
                state.detectedResolution
                  ?: state.activeStreamSource?.qualityBadge
                  ?: if (state.playbackStatus == PlaybackStatus.RESOLVING) "Resolving…" else "Auto HLS"

              val metaText =
                listOf(
                  channel.primaryBouquet,
                  channel.language,
                  channel.quality.label,
                  streamQualityLabel,
                ).joinToString("  ·  ")

              Text(
                text = metaText,
                style = MaterialTheme.typography.bodyMedium,
                color = ObsidianTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }

            // Right-side status / failover notice or buffering pill
            if (!state.bannerStatusMessage.isNullOrBlank()) {
              Spacer(modifier = Modifier.width(12.dp))
              StatusChipPill(
                text = state.bannerStatusMessage,
                accentColor = ObsidianWarning,
              )
            } else if (
              state.playbackStatus == PlaybackStatus.BUFFERING ||
                state.playbackStatus == PlaybackStatus.RESOLVING
            ) {
              Spacer(modifier = Modifier.width(12.dp))
              Row(
                modifier =
                  Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(ObsidianIndigo.copy(alpha = 0.16f))
                    .border(1.dp, ObsidianIndigo.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                CircularProgressIndicator(
                  modifier = Modifier.size(14.dp),
                  strokeWidth = 2.dp,
                  color = ObsidianIndigoBright,
                )
                Text(
                  text =
                    if (state.playbackStatus == PlaybackStatus.RESOLVING) {
                      stringResource(R.string.status_resolving_stream)
                    } else {
                      stringResource(R.string.status_buffering)
                    },
                  style = MaterialTheme.typography.labelMedium,
                  color = ObsidianTextPrimary,
                )
              }
            } else if (state.playbackStatus == PlaybackStatus.ERROR) {
              Spacer(modifier = Modifier.width(12.dp))
              StatusChipPill(
                text = stringResource(R.string.status_stream_error),
                accentColor = ObsidianLiveRed,
              )
            }
          }

          // Subtle horizontal divider
          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(ObsidianBorder.copy(alpha = 0.7f)),
          )

          // Action Row (D-Pad scrollable & focusable)
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            TvFocusButton(
              label = stringResource(R.string.action_prev_channel),
              icon = Icons.Filled.SkipPrevious,
              contentDescription = stringResource(R.string.cd_prev_channel),
              onClick = {
                onBannerInteraction()
                onPrevChannel()
              },
              onFocusChangedCallback = onBannerInteraction,
              modifier = Modifier.testTag("banner_prev_button"),
            )

            TvFocusButton(
              label = stringResource(R.string.action_next_channel),
              icon = Icons.Filled.SkipNext,
              contentDescription = stringResource(R.string.cd_next_channel),
              onClick = {
                onBannerInteraction()
                onNextChannel()
              },
              onFocusChangedCallback = onBannerInteraction,
              modifier = Modifier.testTag("banner_next_button"),
            )

            if (pairedSibling != null) {
              val switchToSd = pairedSibling.quality == ChannelQuality.SD
              TvFocusButton(
                label =
                  if (switchToSd) stringResource(R.string.action_switch_to_sd)
                  else stringResource(R.string.action_switch_to_hd),
                icon = Icons.Filled.HighQuality,
                iconTint = if (switchToSd) ObsidianSdViolet else ObsidianHdCyan,
                contentDescription = stringResource(R.string.cd_hd_sd_switch),
                selected = true,
                onClick = {
                  onBannerInteraction()
                  onSwitchHdSd()
                },
                onFocusChangedCallback = onBannerInteraction,
                modifier = Modifier.testTag("banner_hd_sd_switch_button"),
              )
            }

            if (state.playbackStatus == PlaybackStatus.ERROR) {
              TvFocusButton(
                label = stringResource(R.string.action_retry),
                icon = Icons.Filled.Refresh,
                prominent = true,
                onClick = {
                  onBannerInteraction()
                  onRetry()
                },
                onFocusChangedCallback = onBannerInteraction,
                modifier = Modifier.testTag("banner_retry_button"),
              )
            }

            TvFocusButton(
              label = "${stringResource(R.string.action_aspect_ratio)}: ${state.aspectRatioMode.label}",
              icon = Icons.Filled.AspectRatio,
              contentDescription = stringResource(R.string.cd_aspect_ratio),
              onClick = {
                onBannerInteraction()
                onCycleAspectRatio()
              },
              onFocusChangedCallback = onBannerInteraction,
              modifier = Modifier.testTag("banner_aspect_ratio_button"),
            )

            TvFocusButton(
              label =
                if (state.streamSources.size > 1) {
                  "${stringResource(R.string.action_sources)} (${state.streamSources.size})"
                } else {
                  stringResource(R.string.action_sources)
                },
              icon = Icons.Filled.Tune,
              contentDescription = stringResource(R.string.cd_sources),
              onClick = onOpenSources,
              onFocusChangedCallback = onBannerInteraction,
              modifier = Modifier.testTag("banner_sources_button"),
            )

            TvFocusButton(
              label =
                if (state.isCurrentChannelFavorite) stringResource(R.string.action_unfavorite)
                else stringResource(R.string.action_favorite),
              icon =
                if (state.isCurrentChannelFavorite) Icons.Filled.Star
                else Icons.Outlined.StarBorder,
              iconTint = if (state.isCurrentChannelFavorite) ObsidianFavoriteGold else null,
              contentDescription = stringResource(R.string.cd_favorite_icon),
              selected = state.isCurrentChannelFavorite,
              onClick = {
                onBannerInteraction()
                onToggleFavorite()
              },
              onFocusChangedCallback = onBannerInteraction,
              modifier = Modifier.testTag("banner_favorite_button"),
            )

            TvFocusButton(
              label = stringResource(R.string.action_guide),
              icon = Icons.AutoMirrored.Filled.List,
              contentDescription = stringResource(R.string.cd_guide),
              prominent = true,
              onClick = onOpenGuide,
              onFocusChangedCallback = onBannerInteraction,
              modifier = Modifier.testTag("banner_guide_button"),
            )

            TvFocusButton(
              label = stringResource(R.string.action_settings),
              icon = Icons.Filled.Settings,
              contentDescription = stringResource(R.string.cd_settings),
              onClick = onOpenSettings,
              onFocusChangedCallback = onBannerInteraction,
              modifier = Modifier.testTag("banner_settings_button"),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun StatusChipPill(
  text: String,
  accentColor: Color,
) {
  Box(
    modifier =
      Modifier
        .clip(RoundedCornerShape(10.dp))
        .background(accentColor.copy(alpha = 0.16f))
        .border(1.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
        .padding(horizontal = 12.dp, vertical = 7.dp),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
      color = ObsidianTextPrimary,
      maxLines = 1,
    )
  }
}
