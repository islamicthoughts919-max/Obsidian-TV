package com.example.ui.viewmodel

import com.example.cast.CastDevice
import com.example.cast.CastRemoteStatus
import com.example.data.model.AspectRatioMode
import com.example.data.model.BouquetId
import com.example.data.model.BouquetItem
import com.example.data.model.Channel
import com.example.data.model.LanguageCount
import com.example.data.model.QualityFilter
import com.example.data.model.StreamSource
import com.example.data.repository.StremioIptvRepository

sealed interface GuideLoadState {
  data object NeedsManifestUrl : GuideLoadState
  data object Loading : GuideLoadState
  data class Loaded(val addonName: String, val loadedAtMillis: Long) : GuideLoadState
  data class Error(val message: String) : GuideLoadState
}

enum class PlaybackStatus {
  IDLE,
  RESOLVING,
  BUFFERING,
  PLAYING,
  ERROR,
}

enum class TvOverlayMode {
  FULLSCREEN,
  GUIDE,
  SOURCES_DRAWER,
  SETTINGS_DRAWER,
  CAST_DRAWER,
}

data class TvPlayerUiState(
  val guideLoadState: GuideLoadState = GuideLoadState.Loading,
  val manifestUrl: String = StremioIptvRepository.DEFAULT_MANIFEST_URL,
  val allChannels: List<Channel> = emptyList(),
  val bouquetItems: List<BouquetItem> = emptyList(),
  val selectedBouquet: BouquetId = BouquetId.AllChannels,
  val qualityFilter: QualityFilter = QualityFilter.HD_FIRST,
  val selectedLanguage: String? = null, // null = All Languages
  val languageCounts: List<LanguageCount> = emptyList(),
  val searchQuery: String = "",
  val filteredChannels: List<Channel> = emptyList(),
  val favoriteChannelIds: Set<String> = emptySet(),
  val recentChannelIds: List<String> = emptyList(),
  // Active playback
  val currentChannel: Channel? = null,
  val pairedSiblingChannel: Channel? = null,
  val streamSources: List<StreamSource> = emptyList(),
  val activeStreamIndex: Int = 0,
  val detectedResolution: String? = null,
  val playbackStatus: PlaybackStatus = PlaybackStatus.IDLE,
  val playbackErrorMessage: String? = null,
  val isGeoBlockedError: Boolean = false,
  val lastStreamDiagnostic: String? = null,
  val streamProxy: String = "",
  val aspectRatioMode: AspectRatioMode = AspectRatioMode.FIT,
  // Overlays & HUD
  val overlayMode: TvOverlayMode = TvOverlayMode.FULLSCREEN,
  val isBannerVisible: Boolean = true,
  val bannerStatusMessage: String? = null,
  val dialedDigits: String = "",
  val dialedPreviewChannel: Channel? = null,
  val exitConfirmPromptVisible: Boolean = false,
  // LAN Cast Bridge (Mobile <-> TV)
  val isTvDevice: Boolean = false,
  val isCastReceiverActive: Boolean = false,
  val localReceiverAddress: String? = null,
  val isScanningCastDevices: Boolean = false,
  val discoveredCastDevices: List<CastDevice> = emptyList(),
  val connectedCastDevice: CastDevice? = null,
  val castRemoteStatus: CastRemoteStatus? = null,
  val castConnectionError: String? = null,
) {
  val activeStreamSource: StreamSource?
    get() = streamSources.getOrNull(activeStreamIndex)

  val isCurrentChannelFavorite: Boolean
    get() = currentChannel?.id?.let { favoriteChannelIds.contains(it) } == true

  val isCastingToTv: Boolean
    get() = connectedCastDevice != null
}
