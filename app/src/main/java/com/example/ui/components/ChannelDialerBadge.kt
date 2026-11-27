package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Channel
import com.example.ui.theme.DialerNumberTextStyle
import com.example.ui.theme.ObsidianIndigo
import com.example.ui.theme.ObsidianIndigoBright
import com.example.ui.theme.ObsidianSurfaceTranslucent
import com.example.ui.theme.ObsidianTextMuted
import com.example.ui.theme.ObsidianTextPrimary
import com.example.ui.theme.ObsidianTextSecondary

@Composable
fun ChannelDialerBadge(
  digits: String,
  previewChannel: Channel?,
  modifier: Modifier = Modifier,
) {
  AnimatedVisibility(
    visible = digits.isNotEmpty(),
    enter = fadeIn() + scaleIn(initialScale = 0.92f),
    exit = fadeOut() + scaleOut(targetScale = 0.92f),
    modifier = modifier.statusBarsPadding().padding(top = 24.dp, end = 28.dp),
  ) {
    Surface(
      modifier = Modifier.testTag("channel_dialer_badge"),
      shape = RoundedCornerShape(16.dp),
      color = ObsidianSurfaceTranslucent,
      border = BorderStroke(1.5.dp, ObsidianIndigo),
    ) {
      Column(
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = "CH",
            style = MaterialTheme.typography.labelLarge,
            color = ObsidianIndigoBright,
          )
          Text(
            text = digits,
            style = DialerNumberTextStyle,
            color = ObsidianTextPrimary,
          )
        }
        Text(
          text = previewChannel?.name ?: "Tuning channel…",
          style = MaterialTheme.typography.bodySmall,
          color = if (previewChannel != null) ObsidianTextSecondary else ObsidianTextMuted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}
