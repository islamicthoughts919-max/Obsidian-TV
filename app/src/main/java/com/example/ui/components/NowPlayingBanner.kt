package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import com.example.R
import com.example.data.model.ChannelQuality
import com.example.ui.theme.ChannelNumberTextStyle
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianFavoriteGold
import com.example.ui.theme.ObsidianHdCyan
import com.example.ui.theme.ObsidianIndigo
import com.example.ui.theme.ObsidianIndigoBright
import com.example.ui.theme.ObsidianLiveRed
import com.example.ui.theme.ObsidianSdViolet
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
  onOpenCast: () -> Unit,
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
    val trayShape = RoundedCornerShape(20.dp)
    val guideFocusRequester = remember { FocusRequester() }

    LaunchedEffect(visible, channel.id, state.playbackStatus) {
      if (visible && state.playbackStatus != PlaybackStatus.ERROR) {
        delay(120)
        runCatching { guideFocusRequester.requestFocus() }
      }
    }

    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .background(
            Brush.verticalGradient(
              colors =
                listOf(
                  Color.Transparent,
                  ObsidianBackground.copy(alpha = 0.42f),
                  ObsidianBackground.copy(alpha = 0.72f),
                )
            )
          )
          .navigationBarsPadding()
          .padding(horizontal = 20.dp, vertical = 14.dp),
    ) {
      // Frosted Obsidian Glass Tray
      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .clip(trayShape)
            .background(
              Brush.verticalGradient(
                colors =
                  listOf(
                    Color(0xAD1A1F38),
                    Color(0xA6111426),
                    Color(0xBD090B16),
                  )
              )
            )
            .border(
              width = 1.dp,
              brush =
                Brush.linearGradient(
                  colors =
                    listOf(
                      Color.White.copy(alpha = 0.28f),
                      Color.White.copy(alpha = 0.10f),
                      ObsidianIndigoBright.copy(alpha = 0.34f),
                    )
                ),
              shape = trayShape,
            )
            .testTag("now_playing_banner"),
      ) {
        // Subtle top glass specular highlight hairline
        Box(
          modifier =
            Modifier
              .fillMaxWidth()
              .height(1.dp)
              .background(
                Brush.horizontalGradient(
                  colors =
                    listOf(
                      Color.Transparent,
                      Color.White.copy(alpha = 0.32f),
                      Color.Transparent,
                    )
                )
              )
              .align(Alignment.TopCenter),
        )

        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
          verticalArrangement = Arrangement.spacedBy(11.dp),
        ) {
          // Top info row: Channel Number + Logo + Name + Metadata + Status pill
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier =
                Modifier
                  .clip(RoundedCornerShape(10.dp))
                  .background(ObsidianIndigo.copy(alpha = 0.24f))
                  .border(1.dp, ObsidianIndigoBright.copy(alpha = 0.48f), RoundedCornerShape(10.dp))
                  .padding(horizontal = 10.dp, vertical = 6.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = channel.channelNumber.toString(),
                style = ChannelNumberTextStyle.copy(fontSize = 18.sp),
                color = ObsidianIndigoBright,
              )
            }

            Spacer(modifier = Modifier.width(12.dp))

            ChannelLogoBadge(
              logoUrl = channel.logoUrl,
              monogram = channel.monogram,
              channelKey = channel.id,
              size = 44.dp,
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text = channel.name,
                  style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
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
                style = MaterialTheme.typography.bodySmall,
                color = ObsidianTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }

            if (!state.bannerStatusMessage.isNullOrBlank()) {
              Spacer(modifier = Modifier.width(10.dp))
              StatusChipPill(
                text = state.bannerStatusMessage,
                accentColor = ObsidianWarning,
              )
            } else if (
              state.playbackStatus == PlaybackStatus.BUFFERING ||
                state.playbackStatus == PlaybackStatus.RESOLVING
            ) {
              Spacer(modifier = Modifier.width(10.dp))
              Row(
                modifier =
                  Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(1.dp, ObsidianIndigoBright.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                CircularProgressIndicator(
                  modifier = Modifier.size(13.dp),
                  strokeWidth = 2.dp,
                  color = ObsidianIndigoBright,
                )
                Text(
                  text =
                    if (state.playbackStatus == PlaybackStatus.RESOLVING) "Loading"
                    else "Buffering",
                  style = MaterialTheme.typography.labelMedium,
                  color = ObsidianTextPrimary,
                )
              }
            } else if (state.playbackStatus == PlaybackStatus.ERROR) {
              Spacer(modifier = Modifier.width(10.dp))
              StatusChipPill(
                text = "Offline",
                accentColor = ObsidianLiveRed,
              )
            }
          }

          // Subtle frosted glass separator
          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color.White.copy(alpha = 0.10f)),
          )

          // Compact One-Word Action Row so all options fit cleanly across one line
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            TvFocusButton(
              label = stringResource(R.string.action_prev_channel),
              icon = Icons.Filled.SkipPrevious,
              contentDescription = stringResource(R.string.cd_prev_channel),
              compact = true,
              glassStyle = true,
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
              compact = true,
              glassStyle = true,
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
                compact = true,
                glassStyle = true,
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
                compact = true,
                glassStyle = true,
                onClick = {
                  onBannerInteraction()
                  onRetry()
                },
                onFocusChangedCallback = onBannerInteraction,
                modifier = Modifier.testTag("banner_retry_button"),
              )
            }

            TvFocusButton(
              label = state.aspectRatioMode.label,
              icon = Icons.Filled.AspectRatio,
              contentDescription = stringResource(R.string.cd_aspect_ratio),
              compact = true,
              glassStyle = true,
              onClick = {
                onBannerInteraction()
                onCycleAspectRatio()
              },
              onFocusChangedCallback = onBannerInteraction,
              modifier = Modifier.testTag("banner_aspect_ratio_button"),
            )

            TvFocusButton(
              label = stringResource(R.string.action_sources),
              icon = Icons.Filled.Tune,
              contentDescription = stringResource(R.string.cd_sources),
              compact = true,
              glassStyle = true,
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
              compact = true,
              glassStyle = true,
              onClick = {
                onBannerInteraction()
                onToggleFavorite()
              },
              onFocusChangedCallback = onBannerInteraction,
              modifier = Modifier.testTag("banner_favorite_button"),
            )

            TvFocusButton(
              label = stringResource(R.string.action_cast),
              icon = if (state.isCastingToTv) Icons.Filled.CastConnected else Icons.Filled.Cast,
              iconTint = if (state.isCastingToTv) ObsidianHdCyan else null,
              contentDescription = stringResource(R.string.cd_cast),
              selected = state.isCastingToTv,
              compact = true,
              glassStyle = true,
              onClick = onOpenCast,
              onFocusChangedCallback = onBannerInteraction,
              modifier = Modifier.testTag("banner_cast_button"),
            )

            TvFocusButton(
              label = stringResource(R.string.action_guide),
              icon = Icons.AutoMirrored.Filled.List,
              contentDescription = stringResource(R.string.cd_guide),
              prominent = true,
              compact = true,
              glassStyle = true,
              onClick = onOpenGuide,
              onFocusChangedCallback = onBannerInteraction,
              modifier =
                Modifier
                  .focusRequester(guideFocusRequester)
                  .testTag("banner_guide_button"),
            )

            TvFocusButton(
              label = stringResource(R.string.action_settings),
              icon = Icons.Filled.Settings,
              contentDescription = stringResource(R.string.cd_settings),
              compact = true,
              glassStyle = true,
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
        .background(accentColor.copy(alpha = 0.20f))
        .border(1.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
        .padding(horizontal = 10.dp, vertical = 6.dp),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
      color = ObsidianTextPrimary,
      maxLines = 1,
    )
  }
}
