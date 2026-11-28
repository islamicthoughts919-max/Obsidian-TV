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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import com.example.R
import com.example.data.model.BouquetId
import com.example.data.model.BouquetItem
import com.example.data.model.Channel
import com.example.data.model.ChannelQuality
import com.example.data.model.QualityFilter
import com.example.ui.theme.ChannelNumberTextStyle
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianBorderBright
import com.example.ui.theme.ObsidianFavoriteGold
import com.example.ui.theme.ObsidianHdCyan
import com.example.ui.theme.ObsidianIndigo
import com.example.ui.theme.ObsidianIndigoBright
import com.example.ui.theme.ObsidianIndigoFocusBg
import com.example.ui.theme.ObsidianIndigoSurface
import com.example.ui.theme.ObsidianSdViolet
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianSurfaceTranslucent
import com.example.ui.theme.ObsidianTextMuted
import com.example.ui.theme.ObsidianTextPrimary
import com.example.ui.theme.ObsidianTextSecondary
import com.example.ui.theme.QualityTagTextStyle
import com.example.ui.viewmodel.TvPlayerUiState

@Composable
fun EpgGuideOverlay(
  state: TvPlayerUiState,
  visible: Boolean,
  onSelectBouquet: (BouquetId) -> Unit,
  onSelectQualityFilter: (QualityFilter) -> Unit,
  onSelectLanguage: (String?) -> Unit,
  onSearchQueryChanged: (String) -> Unit,
  onTuneChannel: (Channel) -> Unit,
  onToggleFavorite: (String) -> Unit,
  onClearRecents: () -> Unit,
  onRefreshGuide: () -> Unit,
  onOpenCast: () -> Unit,
  onOpenSettings: () -> Unit,
  onCloseGuide: () -> Unit,
  modifier: Modifier = Modifier,
) {
  AnimatedVisibility(
    visible = visible,
    enter = fadeIn() + slideInHorizontally { -it / 3 },
    exit = fadeOut() + slideOutHorizontally { -it / 3 },
    modifier = modifier.fillMaxSize(),
  ) {
    val channelListState = rememberLazyListState()
    val firstChannelFocusRequester = remember { FocusRequester() }
    val firstBouquetFocusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    // Scroll to the active channel and move Android TV D-Pad focus when the EPG Guide opens
    LaunchedEffect(visible, state.selectedBouquet, state.qualityFilter, state.selectedLanguage) {
      if (visible) {
        val activeIdx =
          state.filteredChannels.indexOfFirst { it.id == state.currentChannel?.id }
        if (activeIdx > 0) {
          channelListState.scrollToItem((activeIdx - 2).coerceAtLeast(0))
        }
        delay(140)
        val focusedChannel =
          if (state.filteredChannels.isNotEmpty()) {
            runCatching { firstChannelFocusRequester.requestFocus() }.isSuccess
          } else {
            false
          }
        if (!focusedChannel) {
          runCatching { firstBouquetFocusRequester.requestFocus() }
        }
      }
    }

    BoxWithConstraints(
      modifier =
        Modifier
          .fillMaxSize()
          .background(
            Brush.horizontalGradient(
              colors =
                listOf(
                  ObsidianBackground.copy(alpha = 0.88f),
                  ObsidianBackground.copy(alpha = 0.78f),
                  ObsidianBackground.copy(alpha = 0.28f),
                )
            )
          )
          .safeDrawingPadding()
          .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
      val railWidth = if (maxWidth > 760.dp) 236.dp else 188.dp
      val overlayWidthFraction = if (maxWidth > 900.dp) 0.84f else 0.96f

      Surface(
        modifier =
          Modifier
            .fillMaxHeight()
            .fillMaxWidth(overlayWidthFraction)
            .widthIn(max = 1080.dp)
            .testTag("epg_guide_overlay"),
        shape = RoundedCornerShape(20.dp),
        color = ObsidianSurfaceTranslucent,
        border = BorderStroke(1.dp, ObsidianBorder),
      ) {
        Row(modifier = Modifier.fillMaxSize()) {
          // LEFT RAIL: Brand + Smart Categories + Numbered Live Bouquets
          Column(
            modifier =
              Modifier
                .width(railWidth)
                .fillMaxHeight()
                .background(ObsidianBackground.copy(alpha = 0.52f))
                .padding(14.dp),
          ) {
            // Brand Header
            Row(
              modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = stringResource(R.string.app_name).uppercase(),
                  style =
                    MaterialTheme.typography.titleMedium.copy(
                      letterSpacing = 1.4.sp,
                      fontWeight = FontWeight.Bold,
                    ),
                  color = ObsidianTextPrimary,
                  maxLines = 1,
                )
                Text(
                  text = "${state.allChannels.size} channels",
                  style = MaterialTheme.typography.labelSmall,
                  color = ObsidianIndigoBright,
                )
              }
              Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                TvFocusIconButton(
                  icon = if (state.isCastingToTv) Icons.Filled.CastConnected else Icons.Filled.Cast,
                  contentDescription = stringResource(R.string.cd_cast),
                  onClick = onOpenCast,
                  tint = if (state.isCastingToTv) ObsidianHdCyan else ObsidianTextSecondary,
                  size = 38.dp,
                  iconSize = 18.dp,
                  modifier = Modifier.testTag("guide_cast_button"),
                )
                TvFocusIconButton(
                  icon = Icons.Filled.Refresh,
                  contentDescription = stringResource(R.string.action_refresh_guide),
                  onClick = onRefreshGuide,
                  tint = ObsidianTextSecondary,
                  size = 38.dp,
                  iconSize = 18.dp,
                  modifier = Modifier.testTag("guide_refresh_button"),
                )
                TvFocusIconButton(
                  icon = Icons.Filled.Settings,
                  contentDescription = stringResource(R.string.cd_settings),
                  onClick = onOpenSettings,
                  tint = ObsidianTextSecondary,
                  size = 38.dp,
                  iconSize = 18.dp,
                  modifier = Modifier.testTag("guide_settings_button"),
                )
              }
            }

            HorizontalDivider(color = ObsidianBorder, thickness = 1.dp)
            Spacer(modifier = Modifier.height(10.dp))

            val smartItems = state.bouquetItems.take(3)
            val genreItems = state.bouquetItems.drop(3)

            LazyColumn(
              modifier = Modifier.fillMaxSize().testTag("bouquet_rail_list"),
              verticalArrangement = Arrangement.spacedBy(4.dp),
              contentPadding = PaddingValues(bottom = 12.dp),
            ) {
              items(smartItems, key = { it.id.key }) { item ->
                val icon =
                  when (item.id) {
                    BouquetId.AllChannels -> Icons.Filled.LiveTv
                    BouquetId.Favorites -> Icons.Filled.Star
                    BouquetId.Recent -> Icons.Filled.History
                    is BouquetId.Genre -> null
                  }
                BouquetRailRow(
                  item = item,
                  icon = icon,
                  selected = state.selectedBouquet == item.id,
                  onClick = { onSelectBouquet(item.id) },
                  modifier =
                    if (item.id == BouquetId.AllChannels) {
                      Modifier.focusRequester(firstBouquetFocusRequester)
                    } else {
                      Modifier
                    },
                )
              }

              if (genreItems.isNotEmpty()) {
                item(key = "bouquets_divider") {
                  Column(modifier = Modifier.padding(vertical = 8.dp)) {
                    HorizontalDivider(color = ObsidianBorder.copy(alpha = 0.8f))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                      text = "BOUQUETS (${genreItems.size})",
                      style = QualityTagTextStyle,
                      color = ObsidianTextMuted,
                      modifier = Modifier.padding(horizontal = 8.dp),
                    )
                  }
                }

                items(genreItems, key = { it.id.key }) { item ->
                  BouquetRailRow(
                    item = item,
                    icon = null,
                    selected = state.selectedBouquet == item.id,
                    onClick = { onSelectBouquet(item.id) },
                  )
                }
              }
            }
          }

          // Vertical separator between rail and channel pane
          Box(
            modifier =
              Modifier
                .fillMaxHeight()
                .width(1.dp)
                .background(ObsidianBorder),
          )

          // CENTER PANE: Search + Quality Filter + Language Filter + Numbered Channel Rows
          Column(
            modifier = Modifier.weight(1f).fillMaxHeight().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            // Top Controls: Search Field + HD/SD Quality Filter + Close
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchQueryChanged,
                modifier =
                  Modifier
                    .weight(1f)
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
                          Key.DirectionLeft -> {
                            if (state.searchQuery.isEmpty()) {
                              focusManager.moveFocus(FocusDirection.Left)
                              true
                            } else {
                              false
                            }
                          }
                          Key.DirectionRight -> {
                            if (state.searchQuery.isEmpty()) {
                              focusManager.moveFocus(FocusDirection.Right)
                              true
                            } else {
                              false
                            }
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
                    .testTag("guide_search_input"),
                singleLine = true,
                placeholder = {
                  Text(
                    text = stringResource(R.string.search_channels_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ObsidianTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                },
                leadingIcon = {
                  Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = stringResource(R.string.cd_search_icon),
                    tint = ObsidianTextSecondary,
                    modifier = Modifier.size(18.dp),
                  )
                },
                trailingIcon = {
                  if (state.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChanged("") }) {
                      Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.cd_clear_search),
                        tint = ObsidianTextSecondary,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                  }
                },
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = ObsidianTextPrimary),
                shape = RoundedCornerShape(12.dp),
                colors =
                  OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ObsidianIndigoBright,
                    unfocusedBorderColor = ObsidianBorder,
                    focusedContainerColor = ObsidianIndigoFocusBg.copy(alpha = 0.45f),
                    unfocusedContainerColor = ObsidianBackground.copy(alpha = 0.65f),
                    cursorColor = ObsidianIndigoBright,
                  ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions =
                  KeyboardActions(
                    onSearch = {
                      keyboardController?.hide()
                      focusManager.moveFocus(FocusDirection.Down)
                    },
                  ),
              )

              // Quality Filter: HD First [default], HD Only, SD Only
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                QualityFilter.entries.forEach { filter ->
                  TvFocusChip(
                    label = filter.label,
                    selected = state.qualityFilter == filter,
                    onClick = { onSelectQualityFilter(filter) },
                    modifier = Modifier.testTag("quality_filter_${filter.storageKey}"),
                  )
                }
              }

              TvFocusIconButton(
                icon = Icons.Filled.Close,
                contentDescription = stringResource(R.string.cd_close_panel),
                onClick = onCloseGuide,
                size = 48.dp,
                filledBackground = true,
                modifier = Modifier.testTag("guide_close_button"),
              )
            }

            // Horizontal Language Filter Bar with live counts across the 14 languages
            val totalForAllLangs = state.languageCounts.sumOf { it.count }
            LazyRow(
              modifier = Modifier.fillMaxWidth().testTag("language_filter_row"),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              item(key = "lang_all") {
                TvFocusChip(
                  label = stringResource(R.string.filter_language_all),
                  count = totalForAllLangs,
                  selected = state.selectedLanguage == null,
                  onClick = { onSelectLanguage(null) },
                  modifier = Modifier.testTag("lang_chip_all"),
                )
              }
              items(state.languageCounts, key = { it.language }) { item ->
                if (item.count > 0 || state.selectedLanguage == item.language) {
                  TvFocusChip(
                    label = item.language,
                    count = item.count,
                    selected = state.selectedLanguage == item.language,
                    onClick = { onSelectLanguage(item.language) },
                    modifier = Modifier.testTag("lang_chip_${item.language.lowercase()}"),
                  )
                }
              }
            }

            // Clear Recents quick action row when browsing Recent history
            if (state.selectedBouquet == BouquetId.Recent && state.recentChannelIds.isNotEmpty()) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = "Recently watched (${state.recentChannelIds.size})",
                  style = MaterialTheme.typography.labelMedium,
                  color = ObsidianTextSecondary,
                )
                TvFocusButton(
                  label = stringResource(R.string.action_clear_recents),
                  icon = Icons.Filled.DeleteSweep,
                  compact = true,
                  onClick = onClearRecents,
                  modifier = Modifier.testTag("guide_clear_recents_button"),
                )
              }
            }

            // Channel List
            if (state.filteredChannels.isEmpty()) {
              Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
              ) {
                Column(
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.LiveTv,
                    contentDescription = null,
                    tint = ObsidianTextMuted,
                    modifier = Modifier.size(38.dp),
                  )
                  Text(
                    text = stringResource(R.string.guide_empty_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = ObsidianTextPrimary,
                  )
                  Text(
                    text = stringResource(R.string.guide_empty_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = ObsidianTextSecondary,
                  )
                }
              }
            } else {
              LazyColumn(
                state = channelListState,
                modifier = Modifier.fillMaxSize().testTag("epg_channel_list"),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
              ) {
                items(
                  items = state.filteredChannels,
                  key = { it.id },
                ) { channel ->
                  val isCurrent = state.currentChannel?.id == channel.id
                  val isFavorite = state.favoriteChannelIds.contains(channel.id)
                  val activeInFiltered =
                    state.filteredChannels.any { it.id == state.currentChannel?.id }
                  val isFirstOrActive =
                    isCurrent ||
                      (!activeInFiltered &&
                        state.filteredChannels.firstOrNull()?.id == channel.id)

                  ChannelEpgRow(
                    channel = channel,
                    isPlaying = isCurrent,
                    isFavorite = isFavorite,
                    onClick = { onTuneChannel(channel) },
                    onToggleFavorite = { onToggleFavorite(channel.id) },
                    modifier =
                      if (isFirstOrActive) {
                        Modifier.focusRequester(firstChannelFocusRequester)
                      } else {
                        Modifier
                      },
                  )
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
private fun BouquetRailRow(
  item: BouquetItem,
  icon: ImageVector?,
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
        else -> Color.Transparent
      },
    label = "bouquet_bg",
  )

  val borderColor by animateColorAsState(
    targetValue =
      when {
        isFocused -> ObsidianIndigoBright
        selected -> ObsidianIndigo.copy(alpha = 0.65f)
        else -> Color.Transparent
      },
    label = "bouquet_border",
  )

  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = 44.dp)
        .clip(RoundedCornerShape(10.dp))
        .background(bgColor)
        .border(if (isFocused) 2.dp else 1.dp, borderColor, RoundedCornerShape(10.dp))
        .clickable(
          interactionSource = interactionSource,
          indication = ripple(color = ObsidianIndigoBright),
          onClick = onClick,
        )
        .padding(horizontal = 10.dp, vertical = 9.dp)
        .testTag("bouquet_item_${item.id.key}"),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (icon != null) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint =
          when {
            isFocused || selected -> ObsidianIndigoBright
            item.id == BouquetId.Favorites -> ObsidianFavoriteGold
            else -> ObsidianTextSecondary
          },
        modifier = Modifier.size(17.dp),
      )
      Spacer(modifier = Modifier.width(10.dp))
    } else if (item.stbNumber != null) {
      Text(
        text = item.stbNumber.toString().padStart(2, '0'),
        style = MaterialTheme.typography.labelSmall,
        color = if (selected || isFocused) ObsidianIndigoBright else ObsidianTextMuted,
        modifier = Modifier.width(24.dp),
      )
    }

    Text(
      text = item.label,
      style =
        MaterialTheme.typography.bodyMedium.copy(
          fontWeight = if (selected || isFocused) FontWeight.SemiBold else FontWeight.Normal,
        ),
      color = if (selected || isFocused) ObsidianTextPrimary else ObsidianTextSecondary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )

    Spacer(modifier = Modifier.width(6.dp))

    Text(
      text = item.count.toString(),
      style = MaterialTheme.typography.labelSmall,
      color = if (selected || isFocused) ObsidianIndigoBright else ObsidianTextMuted,
    )
  }
}

@Composable
private fun ChannelEpgRow(
  channel: Channel,
  isPlaying: Boolean,
  isFavorite: Boolean,
  onClick: () -> Unit,
  onToggleFavorite: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val isFocused by interactionSource.collectIsFocusedAsState()

  val bgColor by animateColorAsState(
    targetValue =
      when {
        isFocused -> ObsidianIndigoFocusBg
        isPlaying -> ObsidianIndigoSurface
        else -> ObsidianSurfaceElevated.copy(alpha = 0.75f)
      },
    label = "channel_row_bg",
  )

  val borderColor by animateColorAsState(
    targetValue =
      when {
        isFocused -> ObsidianIndigoBright
        isPlaying -> ObsidianIndigo
        else -> ObsidianBorder.copy(alpha = 0.75f)
      },
    label = "channel_row_border",
  )

  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = 62.dp)
        .clip(RoundedCornerShape(12.dp))
        .background(bgColor)
        .border(if (isFocused) 2.dp else 1.dp, borderColor, RoundedCornerShape(12.dp))
        .clickable(
          interactionSource = interactionSource,
          indication = ripple(color = ObsidianIndigoBright),
          onClick = onClick,
        )
        .padding(horizontal = 12.dp, vertical = 9.dp)
        .testTag("channel_row_${channel.channelNumber}"),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    // Active playing vertical accent bar
    Box(
      modifier =
        Modifier
          .width(3.dp)
          .height(34.dp)
          .clip(RoundedCornerShape(2.dp))
          .background(
            when {
              isPlaying -> ObsidianIndigoBright
              isFocused -> ObsidianIndigo
              else -> Color.Transparent
            }
          ),
    )

    Spacer(modifier = Modifier.width(10.dp))

    // Sequential Set-Top Box Channel Number (101, 102, ...)
    Text(
      text = channel.channelNumber.toString(),
      style = ChannelNumberTextStyle,
      color = if (isPlaying || isFocused) ObsidianIndigoBright else ObsidianTextSecondary,
      modifier = Modifier.width(44.dp),
    )

    ChannelLogoBadge(
      logoUrl = channel.logoUrl,
      monogram = channel.monogram,
      channelKey = channel.id,
      size = 42.dp,
    )

    Spacer(modifier = Modifier.width(12.dp))

    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = channel.name,
          style =
            MaterialTheme.typography.titleMedium.copy(
              fontWeight = if (isPlaying || isFocused) FontWeight.Bold else FontWeight.SemiBold,
            ),
          color = ObsidianTextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false),
        )
        if (isPlaying) {
          LiveIndicatorPill()
        }
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
      ) {
        QualityPill(quality = channel.quality)
        Text(
          text = "${channel.language}  ·  ${channel.primaryBouquet}",
          style = MaterialTheme.typography.bodySmall,
          color = ObsidianTextSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (channel.pairedChannelId != null) {
          val siblingTag = if (channel.quality == ChannelQuality.HD) "+SD" else "+HD"
          val siblingColor =
            if (channel.quality == ChannelQuality.HD) ObsidianSdViolet else ObsidianHdCyan
          Text(
            text = siblingTag,
            style = QualityTagTextStyle,
            color = siblingColor,
            modifier =
              Modifier
                .clip(RoundedCornerShape(4.dp))
                .border(0.7.dp, siblingColor.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
                .padding(horizontal = 5.dp, vertical = 1.dp),
          )
        }
      }
    }

    TvFocusIconButton(
      icon = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
      contentDescription = stringResource(R.string.cd_favorite_icon),
      onClick = onToggleFavorite,
      tint = if (isFavorite) ObsidianFavoriteGold else ObsidianBorderBright,
      size = 48.dp,
      iconSize = 20.dp,
      modifier = Modifier.testTag("favorite_toggle_${channel.channelNumber}"),
    )
  }
}
