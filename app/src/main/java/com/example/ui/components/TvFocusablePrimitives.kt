package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.ChannelQuality
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianBorderBright
import com.example.ui.theme.ObsidianHdCyan
import com.example.ui.theme.ObsidianHdCyanBg
import com.example.ui.theme.ObsidianIndigo
import com.example.ui.theme.ObsidianIndigoBright
import com.example.ui.theme.ObsidianIndigoFocusBg
import com.example.ui.theme.ObsidianIndigoSurface
import com.example.ui.theme.ObsidianLiveRed
import com.example.ui.theme.ObsidianSdViolet
import com.example.ui.theme.ObsidianSdVioletBg
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianTextMuted
import com.example.ui.theme.ObsidianTextPrimary
import com.example.ui.theme.ObsidianTextSecondary
import com.example.ui.theme.QualityTagTextStyle
import kotlin.math.abs

@Composable
fun TvFocusButton(
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  icon: ImageVector? = null,
  iconTint: Color? = null,
  contentDescription: String? = label,
  selected: Boolean = false,
  prominent: Boolean = false,
  compact: Boolean = false,
  glassStyle: Boolean = false,
  onFocusChangedCallback: (() -> Unit)? = null,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val isFocused by interactionSource.collectIsFocusedAsState()
  LaunchedEffect(isFocused) {
    if (isFocused) {
      onFocusChangedCallback?.invoke()
    }
  }

  val scale by animateFloatAsState(
    targetValue = if (isFocused) 1.04f else 1f,
    animationSpec = spring(stiffness = 500f, dampingRatio = 0.8f),
    label = "tv_button_scale",
  )

  val backgroundColor by animateColorAsState(
    targetValue =
      when {
        isFocused -> ObsidianIndigoFocusBg
        prominent -> if (glassStyle) ObsidianIndigo.copy(alpha = 0.86f) else ObsidianIndigo
        selected -> ObsidianIndigoSurface
        glassStyle -> Color.White.copy(alpha = 0.09f)
        else -> ObsidianSurfaceElevated
      },
    label = "tv_button_bg",
  )

  val borderColor by animateColorAsState(
    targetValue =
      when {
        isFocused -> ObsidianIndigoBright
        selected || prominent -> ObsidianIndigoBright.copy(alpha = 0.85f)
        glassStyle -> Color.White.copy(alpha = 0.16f)
        else -> ObsidianBorder
      },
    label = "tv_button_border",
  )

  val contentColor =
    when {
      isFocused || prominent -> ObsidianTextPrimary
      selected -> ObsidianIndigoBright
      else -> ObsidianTextPrimary
    }

  val horizontalPadding = if (compact) 10.dp else 14.dp
  val verticalPadding = if (compact) 8.dp else 10.dp
  val iconSize = if (compact) 16.dp else 18.dp
  val iconGap = if (compact) 5.dp else 8.dp
  val shape = RoundedCornerShape(if (compact) 10.dp else 10.dp)

  Surface(
    modifier =
      modifier
        .scale(scale)
        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
        .clip(shape)
        .clickable(
          interactionSource = interactionSource,
          indication = ripple(color = ObsidianIndigoBright),
          onClick = onClick,
        ),
    shape = shape,
    color = backgroundColor,
    border = BorderStroke(if (isFocused) 2.dp else 1.dp, borderColor),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = horizontalPadding, vertical = verticalPadding),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      if (icon != null) {
        Icon(
          imageVector = icon,
          contentDescription = contentDescription,
          tint = iconTint ?: contentColor,
          modifier = Modifier.size(iconSize),
        )
        if (label.isNotEmpty()) {
          Spacer(modifier = Modifier.width(iconGap))
        }
      }
      if (label.isNotEmpty()) {
        Text(
          text = label,
          style =
            if (compact) MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
            else MaterialTheme.typography.labelLarge,
          color = contentColor,
          maxLines = 1,
          softWrap = false,
          overflow = TextOverflow.Clip,
        )
      }
    }
  }
}

@Composable
fun TvFocusChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  count: Int? = null,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val isFocused by interactionSource.collectIsFocusedAsState()
  val scale by animateFloatAsState(
    targetValue = if (isFocused) 1.04f else 1f,
    animationSpec = spring(stiffness = 500f, dampingRatio = 0.8f),
    label = "tv_chip_scale",
  )

  val bgColor by animateColorAsState(
    targetValue =
      when {
        isFocused -> ObsidianIndigoFocusBg
        selected -> ObsidianIndigo
        else -> ObsidianSurfaceElevated
      },
    label = "tv_chip_bg",
  )

  val borderColor by animateColorAsState(
    targetValue =
      when {
        isFocused -> ObsidianIndigoBright
        selected -> ObsidianIndigoBright
        else -> ObsidianBorder
      },
    label = "tv_chip_border",
  )

  Surface(
    modifier =
      modifier
        .scale(scale)
        .defaultMinSize(minHeight = 40.dp)
        .clip(RoundedCornerShape(20.dp))
        .clickable(
          interactionSource = interactionSource,
          indication = ripple(color = ObsidianIndigoBright),
          onClick = onClick,
        ),
    shape = RoundedCornerShape(20.dp),
    color = bgColor,
    border = BorderStroke(if (isFocused) 2.dp else 1.dp, borderColor),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium.copy(
          fontWeight = if (selected || isFocused) FontWeight.Bold else FontWeight.Medium,
        ),
        color = if (selected || isFocused) ObsidianTextPrimary else ObsidianTextSecondary,
        maxLines = 1,
      )
      if (count != null) {
        Text(
          text = count.toString(),
          style = MaterialTheme.typography.labelSmall,
          color =
            if (selected || isFocused) ObsidianTextPrimary.copy(alpha = 0.85f)
            else ObsidianTextMuted,
        )
      }
    }
  }
}

@Composable
fun TvFocusIconButton(
  icon: ImageVector,
  contentDescription: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  tint: Color = ObsidianTextPrimary,
  size: Dp = 44.dp,
  iconSize: Dp = 20.dp,
  filledBackground: Boolean = false,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val isFocused by interactionSource.collectIsFocusedAsState()
  val scale by animateFloatAsState(
    targetValue = if (isFocused) 1.08f else 1f,
    animationSpec = spring(stiffness = 500f, dampingRatio = 0.8f),
    label = "tv_icon_btn_scale",
  )
  val bgColor by animateColorAsState(
    targetValue =
      when {
        isFocused -> ObsidianIndigoFocusBg
        filledBackground -> ObsidianSurfaceElevated
        else -> Color.Transparent
      },
    label = "tv_icon_btn_bg",
  )
  val borderColor by animateColorAsState(
    targetValue =
      when {
        isFocused -> ObsidianIndigoBright
        filledBackground -> ObsidianBorder
        else -> Color.Transparent
      },
    label = "tv_icon_btn_border",
  )
  val shape = RoundedCornerShape(10.dp)

  Surface(
    modifier =
      modifier
        .scale(scale)
        .size(size)
        .clip(shape)
        .clickable(
          interactionSource = interactionSource,
          indication = ripple(color = ObsidianIndigoBright),
          onClick = onClick,
        ),
    shape = shape,
    color = bgColor,
    border = BorderStroke(if (isFocused) 2.dp else 1.dp, borderColor),
  ) {
    Box(contentAlignment = Alignment.Center) {
      Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        tint = if (isFocused) ObsidianTextPrimary else tint,
        modifier = Modifier.size(iconSize),
      )
    }
  }
}

@Composable
fun QualityPill(
  quality: ChannelQuality,
  modifier: Modifier = Modifier,
) {
  val isHd = quality == ChannelQuality.HD
  val bg = if (isHd) ObsidianHdCyanBg else ObsidianSdVioletBg
  val fg = if (isHd) ObsidianHdCyan else ObsidianSdViolet

  Box(
    modifier =
      modifier
        .clip(RoundedCornerShape(5.dp))
        .background(bg)
        .border(0.8.dp, fg.copy(alpha = 0.45f), RoundedCornerShape(5.dp))
        .padding(horizontal = 6.dp, vertical = 2.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = quality.label,
      style = QualityTagTextStyle,
      color = fg,
    )
  }
}

@Composable
fun LiveIndicatorPill(modifier: Modifier = Modifier) {
  Row(
    modifier =
      modifier
        .clip(RoundedCornerShape(5.dp))
        .background(ObsidianLiveRed.copy(alpha = 0.18f))
        .border(0.8.dp, ObsidianLiveRed.copy(alpha = 0.5f), RoundedCornerShape(5.dp))
        .padding(horizontal = 7.dp, vertical = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Box(
      modifier =
        Modifier
          .size(6.dp)
          .clip(CircleShape)
          .background(ObsidianLiveRed),
    )
    Text(
      text = stringResource(R.string.status_live),
      style = QualityTagTextStyle,
      color = ObsidianLiveRed,
    )
  }
}

private val monogramGradients =
  listOf(
    listOf(Color(0xFF312E81), Color(0xFF1E1B4B)),
    listOf(Color(0xFF1E3A5F), Color(0xFF0F172A)),
    listOf(Color(0xFF3B1D5A), Color(0xFF1B102E)),
    listOf(Color(0xFF134E4A), Color(0xFF0B2528)),
    listOf(Color(0xFF4C1D3D), Color(0xFF1E0F1D)),
  )

@Composable
fun ChannelLogoBadge(
  logoUrl: String?,
  monogram: String,
  channelKey: String,
  modifier: Modifier = Modifier,
  size: Dp = 44.dp,
) {
  var imageFailed by remember(logoUrl) { mutableStateOf(logoUrl.isNullOrBlank()) }
  val gradient = remember(channelKey) {
    monogramGradients[abs(channelKey.hashCode()) % monogramGradients.size]
  }

  Box(
    modifier =
      modifier
        .size(size)
        .clip(RoundedCornerShape(10.dp))
        .background(Brush.linearGradient(gradient))
        .border(1.dp, ObsidianBorderBright.copy(alpha = 0.6f), RoundedCornerShape(10.dp)),
    contentAlignment = Alignment.Center,
  ) {
    if (!imageFailed && !logoUrl.isNullOrBlank()) {
      Box(
        modifier =
          Modifier
            .fillMaxSize()
            .background(Color(0xFF14182B))
            .padding(4.dp),
        contentAlignment = Alignment.Center,
      ) {
        AsyncImage(
          model =
            ImageRequest.Builder(LocalContext.current)
              .data(logoUrl)
              .crossfade(true)
              .build(),
          contentDescription = stringResource(R.string.cd_channel_logo),
          contentScale = ContentScale.Fit,
          modifier = Modifier.fillMaxSize(),
          onError = { imageFailed = true },
        )
      }
    } else {
      Text(
        text = monogram,
        style =
          MaterialTheme.typography.titleSmall.copy(
            fontSize = if (size >= 52.dp) 18.sp else 13.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
          ),
        color = ObsidianTextPrimary,
        maxLines = 1,
      )
    }
  }
}
