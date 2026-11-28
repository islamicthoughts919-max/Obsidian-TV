package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.cast.CastCommand
import com.example.cast.CastDevice
import com.example.cast.CastPlayRequest
import com.example.cast.CastReceiverCallbacks
import com.example.cast.CastRemoteStatus
import com.example.cast.ObsidianCastManager
import com.example.data.model.AspectRatioMode
import com.example.data.model.BouquetId
import com.example.data.model.BouquetItem
import com.example.data.model.Channel
import com.example.data.model.ChannelQuality
import com.example.data.model.GuideData
import com.example.data.model.LanguageCount
import com.example.data.model.QualityFilter
import com.example.data.model.StreamSource
import com.example.data.parser.ChannelClassifier
import com.example.data.prefs.TvPreferencesStore
import com.example.data.repository.StremioIptvRepository
import com.example.player.LivePlayerCallbacks
import com.example.player.LiveTvPlayerController
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class TvPlayerViewModel(application: Application) : AndroidViewModel(application) {

  companion object {
    private const val BANNER_AUTO_HIDE_MS = 5_000L
    private const val DIALER_AUTO_TUNE_MS = 1_500L
    private const val STREAM_CONNECT_TIMEOUT_MS = 20_000L
    private const val STATUS_BANNER_CLEAR_MS = 5_000L
    private const val EXIT_CONFIRM_WINDOW_MS = 2_500L
  }

  private val repository = StremioIptvRepository()
  private val prefsStore = TvPreferencesStore(application.applicationContext)

  private val _uiState = MutableStateFlow(TvPlayerUiState())
  val uiState: StateFlow<TvPlayerUiState> = _uiState.asStateFlow()

  private var rawBouquetNames: List<String> = emptyList()
  private var channelById: Map<String, Channel> = emptyMap()
  private var channelByNumber: Map<Int, Channel> = emptyMap()

  private var tuneJob: Job? = null
  private var bannerHideJob: Job? = null
  private var statusMessageJob: Job? = null
  private var dialerJob: Job? = null
  private var connectTimeoutJob: Job? = null
  private var exitPromptJob: Job? = null
  private var castStatusPollJob: Job? = null

  private var hasAttemptedSdFailoverForCurrentTune: Boolean = false
  private var currentTuneToken: Long = 0L

  private val castManager: ObsidianCastManager =
    ObsidianCastManager(
      context = application.applicationContext,
      callbacks =
        object : CastReceiverCallbacks {
          override fun getCurrentStatus(): CastRemoteStatus {
            val s = _uiState.value
            val sibling = s.pairedSiblingChannel
            return CastRemoteStatus(
              deviceName = castManager.localDeviceName,
              isTv = castManager.isTvDevice,
              channelId = s.currentChannel?.id,
              channelNumber = s.currentChannel?.channelNumber,
              channelName = s.currentChannel?.name,
              qualityLabel = s.currentChannel?.quality?.label,
              resolution = s.detectedResolution ?: s.activeStreamSource?.qualityBadge,
              playbackStatus = s.playbackStatus.name,
              aspectRatioKey = s.aspectRatioMode.storageKey,
              hasPairedSibling = sibling != null,
              pairedSiblingIsSd = sibling?.quality == ChannelQuality.SD,
              hasManifest = s.manifestUrl.isNotBlank(),
            )
          }

          override fun onIncomingCastPlay(request: CastPlayRequest) {
            viewModelScope.launch { handleIncomingCastPlay(request) }
          }

          override fun onIncomingCommand(command: CastCommand) {
            viewModelScope.launch { handleIncomingCastCommand(command) }
          }

          override fun onIncomingSyncConfig(
            senderName: String,
            manifestUrl: String,
            streamProxy: String?,
          ) {
            viewModelScope.launch {
              handleIncomingSyncConfig(senderName, manifestUrl, streamProxy)
            }
          }
        },
    )

  val playerController: LiveTvPlayerController =
    LiveTvPlayerController(
      context = application.applicationContext,
      callbacks =
        object : LivePlayerCallbacks {
          override fun onPlaybackStateChanged(isBuffering: Boolean, isPlaying: Boolean) {
            if (isPlaying) {
              connectTimeoutJob?.cancel()
              _uiState.update {
                it.copy(
                  playbackStatus = PlaybackStatus.PLAYING,
                  playbackErrorMessage = null,
                  isGeoBlockedError = false,
                  lastStreamDiagnostic = "200 OK · Playing (${it.activeStreamSource?.qualityBadge ?: "Live"})",
                )
              }
            } else if (isBuffering) {
              _uiState.update { state ->
                if (state.playbackStatus != PlaybackStatus.ERROR) {
                  state.copy(playbackStatus = PlaybackStatus.BUFFERING)
                } else {
                  state
                }
              }
            }
          }

          override fun onVideoResolutionDetected(resolutionLabel: String?) {
            _uiState.update { it.copy(detectedResolution = resolutionLabel) }
          }

          override fun onStreamPlaybackError(errorMessage: String, isGeoBlocked: Boolean) {
            handlePlaybackFailure(errorMessage, isGeoBlocked)
          }
        },
    )

  init {
    viewModelScope.launch {
      // Read initial persisted preferences first
      val initialPrefs = prefsStore.preferencesFlow.first()
      playerController.configureProxy(initialPrefs.streamProxy)
      _uiState.update {
        it.copy(
          manifestUrl = initialPrefs.manifestUrl,
          favoriteChannelIds = initialPrefs.favoriteChannelIds,
          recentChannelIds = initialPrefs.recentChannelIds,
          qualityFilter = initialPrefs.qualityFilter,
          aspectRatioMode = initialPrefs.aspectRatioMode,
          streamProxy = initialPrefs.streamProxy,
        )
      }

      // Keep reacting to preference updates
      launch {
        prefsStore.preferencesFlow.collect { prefs ->
          playerController.configureProxy(prefs.streamProxy)
          _uiState.update { current ->
            val updated =
              current.copy(
                manifestUrl = prefs.manifestUrl,
                favoriteChannelIds = prefs.favoriteChannelIds,
                recentChannelIds = prefs.recentChannelIds,
                qualityFilter = prefs.qualityFilter,
                aspectRatioMode = prefs.aspectRatioMode,
                streamProxy = prefs.streamProxy,
              )
            recomputeDerivedLists(updated)
          }
        }
      }

      // Observe Cast Receiver & Discovery flows
      _uiState.update { it.copy(isTvDevice = castManager.isTvDevice) }
      launch {
        castManager.isReceiverRunning.collect { running ->
          _uiState.update { it.copy(isCastReceiverActive = running) }
        }
      }
      launch {
        castManager.localReceiverAddress.collect { addr ->
          _uiState.update { it.copy(localReceiverAddress = addr) }
        }
      }
      launch {
        castManager.isScanning.collect { scanning ->
          _uiState.update { it.copy(isScanningCastDevices = scanning) }
        }
      }
      launch {
        castManager.discoveredDevices.collect { devices ->
          _uiState.update { it.copy(discoveredCastDevices = devices) }
        }
      }
      // Auto-enable LAN Cast Receiver on Android TV so mobile finds it immediately
      if (castManager.isTvDevice) {
        castManager.startReceiver()
      }

      loadGuideInternal(
        manifestUrl = initialPrefs.manifestUrl,
        forceRefresh = false,
        preferredResumeChannelId = initialPrefs.lastChannelId,
      )
    }
  }

  fun refreshGuide() {
    val url = _uiState.value.manifestUrl
    val currentId = _uiState.value.currentChannel?.id
    viewModelScope.launch {
      loadGuideInternal(
        manifestUrl = url,
        forceRefresh = true,
        preferredResumeChannelId = currentId,
      )
    }
  }

  fun saveManifestUrlAndReload(newUrl: String) {
    val cleaned = newUrl.trim()
    viewModelScope.launch {
      prefsStore.saveManifestUrl(cleaned)
      _uiState.update {
        it.copy(
          manifestUrl = cleaned,
          overlayMode = if (cleaned.isNotEmpty()) TvOverlayMode.FULLSCREEN else TvOverlayMode.SETTINGS_DRAWER,
        )
      }
      loadGuideInternal(
        manifestUrl = cleaned,
        forceRefresh = true,
        preferredResumeChannelId = null,
      )
    }
  }

  fun resetManifestUrlToDefault() {
    saveManifestUrlAndReload(StremioIptvRepository.DEFAULT_MANIFEST_URL)
  }

  fun saveStreamProxy(proxySpec: String) {
    val clean = proxySpec.trim()
    playerController.configureProxy(clean)
    viewModelScope.launch {
      prefsStore.saveStreamProxy(clean)
      _uiState.update { it.copy(streamProxy = clean) }
      showStatusMessage(
        if (clean.isEmpty()) "Direct playback enabled"
        else "Proxy applied · $clean"
      )
      retryCurrentChannel()
    }
  }

  private suspend fun loadGuideInternal(
    manifestUrl: String,
    forceRefresh: Boolean,
    preferredResumeChannelId: String?,
  ) {
    if (manifestUrl.isBlank()) {
      _uiState.update {
        it.copy(
          guideLoadState = GuideLoadState.NeedsManifestUrl,
          overlayMode = TvOverlayMode.SETTINGS_DRAWER,
          isBannerVisible = false,
        )
      }
      return
    }

    _uiState.update { it.copy(guideLoadState = GuideLoadState.Loading) }

    val result = repository.loadGuide(manifestUrl = manifestUrl, forceRefresh = forceRefresh)
    result
      .onSuccess { guide ->
        applyLoadedGuide(guide, preferredResumeChannelId)
      }
      .onFailure { err ->
        _uiState.update {
          it.copy(
            guideLoadState =
              GuideLoadState.Error(err.message ?: "Unable to connect to Stremio manifest."),
          )
        }
      }
  }

  private fun applyLoadedGuide(guide: GuideData, preferredResumeChannelId: String?) {
    rawBouquetNames = guide.bouquetNames
    channelById = guide.channels.associateBy { it.id }
    channelByNumber = guide.channels.associateBy { it.channelNumber }

    _uiState.update { current ->
      val next =
        current.copy(
          guideLoadState = GuideLoadState.Loaded(guide.addonName, guide.loadedAtMillis),
          allChannels = guide.channels,
          manifestUrl = guide.manifestUrl,
        )
      recomputeDerivedLists(next)
    }

    // Decide initial channel to tune:
    // 1. Resume last watched channel if present in guide
    // 2. Otherwise first valid HD non-dummy-test channel
    // 3. Fallback to first non-dummy-test channel, then first channel
    val resumeChannel = preferredResumeChannelId?.let { channelById[it] }
    val defaultFirstChannel =
      guide.channels.firstOrNull { !it.isDummyTest && it.quality == ChannelQuality.HD }
        ?: guide.channels.firstOrNull { !it.isDummyTest }
        ?: guide.channels.firstOrNull()

    val channelToTune = resumeChannel ?: defaultFirstChannel
    if (channelToTune != null) {
      tuneChannel(channelToTune, closeOverlays = false)
    }
  }

  fun tuneChannel(
    channel: Channel,
    closeOverlays: Boolean = true,
    isAutomaticSdFailover: Boolean = false,
    bannerNotice: String? = null,
  ) {
    tuneJob?.cancel()
    connectTimeoutJob?.cancel()

    val token = ++currentTuneToken
    if (!isAutomaticSdFailover) {
      hasAttemptedSdFailoverForCurrentTune = false
    }

    // If phone is currently casting to a TV, hand off channel directly to TV instead of playing locally
    val activeCastTarget = _uiState.value.connectedCastDevice
    if (activeCastTarget != null && !isAutomaticSdFailover) {
      val pairedSibling = channel.pairedChannelId?.let { channelById[it] }
      _uiState.update { state ->
        state.copy(
          currentChannel = channel,
          pairedSiblingChannel = pairedSibling,
          overlayMode = if (closeOverlays) TvOverlayMode.FULLSCREEN else state.overlayMode,
        )
      }
      viewModelScope.launch {
        prefsStore.saveLastAndRecentChannel(channel.id)
        castChannelToDevice(activeCastTarget, channel)
      }
      return
    }

    val pairedSibling = channel.pairedChannelId?.let { channelById[it] }

    _uiState.update { state ->
      state.copy(
        currentChannel = channel,
        pairedSiblingChannel = pairedSibling,
        streamSources = emptyList(),
        activeStreamIndex = 0,
        detectedResolution = null,
        playbackStatus = PlaybackStatus.RESOLVING,
        playbackErrorMessage = null,
        isGeoBlockedError = false,
        overlayMode = if (closeOverlays) TvOverlayMode.FULLSCREEN else state.overlayMode,
      )
    }

    if (bannerNotice != null) {
      showStatusMessage(bannerNotice)
    } else if (!isAutomaticSdFailover) {
      clearStatusMessage()
    }
    showBannerWithAutoHide()

    viewModelScope.launch {
      prefsStore.saveLastAndRecentChannel(channel.id)
    }

    tuneJob =
      viewModelScope.launch {
        val manifestUrl = _uiState.value.manifestUrl
        val result =
          repository.resolveStreams(
            manifestUrl = manifestUrl,
            origType = channel.origType,
            channelId = channel.id,
          )

        if (token != currentTuneToken) return@launch

        result
          .onSuccess { sources ->
            if (sources.isEmpty()) {
              handleStreamResolutionOrPlaybackExhausted(
                channel = channel,
                reason = "No playable live stream URL found for ${channel.name}.",
              )
            } else {
              _uiState.update {
                it.copy(
                  streamSources = sources,
                  activeStreamIndex = 0,
                  playbackStatus = PlaybackStatus.BUFFERING,
                  playbackErrorMessage = null,
                )
              }
              startPlaybackAtIndex(sources, 0, token)
            }
          }
          .onFailure { err ->
            handleStreamResolutionOrPlaybackExhausted(
              channel = channel,
              reason = err.message ?: "Failed to resolve live stream.",
            )
          }
      }
  }

  fun selectStreamSource(index: Int) {
    val sources = _uiState.value.streamSources
    if (index !in sources.indices) return
    val token = currentTuneToken
    connectTimeoutJob?.cancel()
    _uiState.update {
      it.copy(
        activeStreamIndex = index,
        playbackStatus = PlaybackStatus.BUFFERING,
        playbackErrorMessage = null,
      )
    }
    showBannerWithAutoHide()
    startPlaybackAtIndex(sources, index, token)
  }

  fun switchToPairedSibling() {
    val sibling = _uiState.value.pairedSiblingChannel ?: return
    val notice =
      if (sibling.quality == ChannelQuality.SD) "Switched to SD feed"
      else "Switched to HD feed"
    tuneChannel(
      channel = sibling,
      closeOverlays = false,
      isAutomaticSdFailover = false,
      bannerNotice = notice,
    )
  }

  fun retryCurrentChannel() {
    val current = _uiState.value.currentChannel ?: return
    tuneChannel(current, closeOverlays = false)
  }

  private fun startPlaybackAtIndex(sources: List<StreamSource>, index: Int, token: Long) {
    val source = sources.getOrNull(index) ?: return
    playerController.playStream(source)

    // Guard against hanging/dead IPTV servers that never emit an error callback
    connectTimeoutJob?.cancel()
    connectTimeoutJob =
      viewModelScope.launch {
        delay(STREAM_CONNECT_TIMEOUT_MS)
        if (
          token == currentTuneToken &&
            _uiState.value.playbackStatus != PlaybackStatus.PLAYING
        ) {
          handlePlaybackFailure("Stream timed out", isGeoBlocked = false)
        }
      }
  }

  private fun handlePlaybackFailure(errorMessage: String, isGeoBlocked: Boolean) {
    connectTimeoutJob?.cancel()
    val state = _uiState.value
    val channel = state.currentChannel ?: return
    val nextIndex = state.activeStreamIndex + 1

    _uiState.update { it.copy(lastStreamDiagnostic = errorMessage) }

    // Stage 1 Failover: Try the next stream source for the same channel
    if (nextIndex < state.streamSources.size) {
      _uiState.update {
        it.copy(
          activeStreamIndex = nextIndex,
          playbackStatus = PlaybackStatus.BUFFERING,
          playbackErrorMessage = null,
          isGeoBlockedError = false,
        )
      }
      showStatusMessage("Primary source failed · Trying backup stream")
      showBannerWithAutoHide()
      startPlaybackAtIndex(state.streamSources, nextIndex, currentTuneToken)
      return
    }

    // Stage 2 Failover: All sources exhausted -> If HD and paired SD exists, switch to SD!
    handleStreamResolutionOrPlaybackExhausted(channel, errorMessage, isGeoBlocked)
  }

  private fun handleStreamResolutionOrPlaybackExhausted(
    channel: Channel,
    reason: String,
    isGeoBlocked: Boolean = false,
  ) {
    val pairedSibling = channel.pairedChannelId?.let { channelById[it] }
    if (
      channel.quality == ChannelQuality.HD &&
        pairedSibling != null &&
        pairedSibling.quality == ChannelQuality.SD &&
        !hasAttemptedSdFailoverForCurrentTune
    ) {
      hasAttemptedSdFailoverForCurrentTune = true
      tuneChannel(
        channel = pairedSibling,
        closeOverlays = false,
        isAutomaticSdFailover = true,
        bannerNotice = "HD unavailable · Switched to SD",
      )
      return
    }

    _uiState.update {
      it.copy(
        playbackStatus = PlaybackStatus.ERROR,
        playbackErrorMessage = reason,
        isGeoBlockedError = isGeoBlocked,
        lastStreamDiagnostic = reason,
      )
    }
    showBannerWithAutoHide(keepOpen = true)
  }

  // Channel Zapping (CH+ / CH- / Prev / Next)
  fun zapChannel(delta: Int) {
    val state = _uiState.value
    val pool =
      if (
        state.filteredChannels.size > 1 &&
          state.currentChannel != null &&
          state.filteredChannels.any { it.id == state.currentChannel.id }
      ) {
        state.filteredChannels
      } else {
        state.allChannels.filter { !it.isDummyTest }.ifEmpty { state.allChannels }
      }

    if (pool.isEmpty()) return
    val currentIdx = pool.indexOfFirst { it.id == state.currentChannel?.id }
    val nextIdx =
      if (currentIdx < 0) 0
      else ((currentIdx + delta) % pool.size + pool.size) % pool.size
    tuneChannel(pool[nextIdx], closeOverlays = false)
  }

  // Numeric Dialer (0-9 keys -> 1.5s auto-tune)
  fun onDigitPressed(digit: Int) {
    if (digit !in 0..9) return
    val currentDigits = _uiState.value.dialedDigits
    val updated = (currentDigits + digit.toString()).takeLast(4)
    val parsedNum = updated.toIntOrNull()
    val preview = parsedNum?.let { channelByNumber[it] }

    _uiState.update {
      it.copy(
        dialedDigits = updated,
        dialedPreviewChannel = preview,
      )
    }

    dialerJob?.cancel()
    dialerJob =
      viewModelScope.launch {
        delay(DIALER_AUTO_TUNE_MS)
        commitDialedChannel()
      }
  }

  private fun commitDialedChannel() {
    val digits = _uiState.value.dialedDigits
    val number = digits.toIntOrNull()
    val match = number?.let { channelByNumber[it] }
    _uiState.update { it.copy(dialedDigits = "", dialedPreviewChannel = null) }
    if (match != null) {
      tuneChannel(match, closeOverlays = true)
    } else if (digits.isNotEmpty()) {
      showStatusMessage("Channel $digits not found")
      showBannerWithAutoHide()
    }
  }

  // Filter & Navigation controls
  fun selectBouquet(bouquetId: BouquetId) {
    _uiState.update { current ->
      val next = current.copy(selectedBouquet = bouquetId)
      recomputeDerivedLists(next)
    }
  }

  fun selectQualityFilter(filter: QualityFilter) {
    viewModelScope.launch { prefsStore.saveQualityFilter(filter) }
    _uiState.update { current ->
      val next = current.copy(qualityFilter = filter)
      recomputeDerivedLists(next)
    }
  }

  fun selectLanguage(language: String?) {
    _uiState.update { current ->
      val next = current.copy(selectedLanguage = language)
      recomputeDerivedLists(next)
    }
  }

  fun updateSearchQuery(query: String) {
    _uiState.update { current ->
      val next = current.copy(searchQuery = query)
      recomputeDerivedLists(next)
    }
  }

  fun toggleFavorite(channelId: String? = _uiState.value.currentChannel?.id) {
    val id = channelId ?: return
    viewModelScope.launch { prefsStore.toggleFavorite(id) }
  }

  fun clearRecentChannels() {
    viewModelScope.launch {
      prefsStore.clearRecentChannels()
      _uiState.update { current ->
        recomputeDerivedLists(current.copy(recentChannelIds = emptyList()))
      }
      showStatusMessage("Recent history cleared")
    }
  }

  fun cycleAspectRatio() {
    val nextMode = _uiState.value.aspectRatioMode.next()
    selectAspectRatio(nextMode)
  }

  fun selectAspectRatio(mode: AspectRatioMode) {
    viewModelScope.launch { prefsStore.saveAspectRatio(mode) }
    _uiState.update { it.copy(aspectRatioMode = mode) }
    showStatusMessage("Aspect Ratio · ${mode.label}")
    showBannerWithAutoHide()
  }

  // Overlays & Banner HUD
  fun openGuide() {
    bannerHideJob?.cancel()
    _uiState.update {
      it.copy(
        overlayMode = TvOverlayMode.GUIDE,
        isBannerVisible = false,
        exitConfirmPromptVisible = false,
      )
    }
  }

  fun openSourcesDrawer() {
    bannerHideJob?.cancel()
    _uiState.update {
      it.copy(
        overlayMode = TvOverlayMode.SOURCES_DRAWER,
        isBannerVisible = false,
        exitConfirmPromptVisible = false,
      )
    }
  }

  fun openSettingsDrawer() {
    bannerHideJob?.cancel()
    _uiState.update {
      it.copy(
        overlayMode = TvOverlayMode.SETTINGS_DRAWER,
        isBannerVisible = false,
        exitConfirmPromptVisible = false,
      )
    }
  }

  fun openCastDrawer() {
    bannerHideJob?.cancel()
    castManager.refreshLocalReceiverAddress()
    castManager.startDiscovery()
    _uiState.update {
      it.copy(
        overlayMode = TvOverlayMode.CAST_DRAWER,
        isBannerVisible = false,
        exitConfirmPromptVisible = false,
        castConnectionError = null,
      )
    }
  }

  fun rescanCastDevices() {
    castManager.refreshLocalReceiverAddress()
    castManager.startDiscovery()
  }

  fun toggleCastReceiver(enable: Boolean) {
    if (enable) {
      val started = castManager.startReceiver()
      if (!started) {
        _uiState.update { it.copy(castConnectionError = "Unable to start local TV receiver.") }
      }
    } else {
      castManager.stopReceiver()
    }
  }

  fun connectToCastDevice(device: CastDevice) {
    viewModelScope.launch {
      _uiState.update { it.copy(castConnectionError = null) }
      // Pause phone's local video so only the TV plays the live stream
      playerController.pause()
      castManager.stopDiscovery()
      _uiState.update {
        it.copy(
          connectedCastDevice = device,
          overlayMode = TvOverlayMode.FULLSCREEN,
          isBannerVisible = false,
        )
      }
      startCastStatusPolling(device)

      val current = _uiState.value.currentChannel
      if (current != null) {
        castChannelToDevice(device, current)
      } else {
        refreshCastStatusOnce(device)
      }
    }
  }

  fun connectToCastAddress(rawAddress: String) {
    viewModelScope.launch {
      _uiState.update { it.copy(castConnectionError = null) }
      val result = castManager.probeAddress(rawAddress)
      result
        .onSuccess { device -> connectToCastDevice(device) }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              castConnectionError =
                err.message ?: "Could not reach Obsidian TV at that IP on this Wi-Fi.",
            )
          }
        }
    }
  }

  fun castCurrentChannelToConnectedTv() {
    val device = _uiState.value.connectedCastDevice ?: return
    val channel = _uiState.value.currentChannel ?: return
    viewModelScope.launch { castChannelToDevice(device, channel) }
  }

  fun syncManifestToConnectedTv() {
    val device = _uiState.value.connectedCastDevice ?: return
    val manifest = _uiState.value.manifestUrl
    if (manifest.isBlank()) return
    val proxy = _uiState.value.streamProxy.ifBlank { null }
    viewModelScope.launch {
      castManager
        .sendSyncConfig(device, manifest, proxy)
        .onSuccess {
          showStatusMessage("Synced guide URL to ${device.name}")
          delay(600)
          refreshCastStatusOnce(device)
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(castConnectionError = err.message ?: "Failed to sync URL to TV.")
          }
        }
    }
  }

  fun sendCastCommand(command: CastCommand) {
    val device = _uiState.value.connectedCastDevice ?: return
    viewModelScope.launch {
      castManager
        .sendCommand(device, command)
        .onSuccess {
          delay(350)
          refreshCastStatusOnce(device)
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(castConnectionError = err.message ?: "Lost connection to ${device.name}.")
          }
        }
    }
  }

  fun disconnectCastDevice() {
    castStatusPollJob?.cancel()
    castStatusPollJob = null
    _uiState.update {
      it.copy(
        connectedCastDevice = null,
        castRemoteStatus = null,
        castConnectionError = null,
      )
    }
    val current = _uiState.value.currentChannel
    if (current != null) {
      tuneChannel(current, closeOverlays = true)
    }
  }

  private suspend fun castChannelToDevice(device: CastDevice, channel: Channel) {
    val state = _uiState.value
    val resolvedSources =
      if (state.currentChannel?.id == channel.id && state.streamSources.isNotEmpty()) {
        state.streamSources
      } else if (state.manifestUrl.isNotBlank()) {
        repository
          .resolveStreams(
            manifestUrl = state.manifestUrl,
            origType = channel.origType,
            channelId = channel.id,
          )
          .getOrDefault(emptyList())
      } else {
        emptyList()
      }

    val payload =
      CastPlayRequest(
        senderName = castManager.localDeviceName,
        channelId = channel.id,
        channelNumber = channel.channelNumber,
        channelName = channel.name,
        origType = channel.origType,
        logoUrl = channel.logoUrl,
        bouquet = channel.primaryBouquet,
        language = channel.language,
        quality = channel.quality,
        streamSources = resolvedSources,
        manifestUrl = state.manifestUrl.ifBlank { null },
        streamProxy = state.streamProxy.ifBlank { null },
      )

    castManager
      .sendCastChannel(device, payload)
      .onSuccess {
        showStatusMessage("Casting ${channel.name} to ${device.name}")
        delay(350)
        refreshCastStatusOnce(device)
      }
      .onFailure { err ->
        _uiState.update {
          it.copy(castConnectionError = err.message ?: "Failed to cast to ${device.name}.")
        }
      }
  }

  private fun startCastStatusPolling(device: CastDevice) {
    castStatusPollJob?.cancel()
    castStatusPollJob =
      viewModelScope.launch {
        while (isActive && _uiState.value.connectedCastDevice?.id == device.id) {
          refreshCastStatusOnce(device)
          delay(2_000)
        }
      }
  }

  private suspend fun refreshCastStatusOnce(device: CastDevice) {
    castManager.fetchStatus(device).onSuccess { status ->
      _uiState.update { it.copy(castRemoteStatus = status, castConnectionError = null) }
    }
  }

  private fun handleIncomingCastPlay(request: CastPlayRequest) {
    val state = _uiState.value
    // Apply proxy from sender if TV doesn't have one set
    if (state.streamProxy.isBlank() && !request.streamProxy.isNullOrBlank()) {
      playerController.configureProxy(request.streamProxy)
      viewModelScope.launch { prefsStore.saveStreamProxy(request.streamProxy) }
    }

    // 1. Prefer tuning natively from TV's own loaded guide (gives full HD/SD & backup failover)
    val matchedChannel =
      channelById[request.channelId]
        ?: request.channelNumber.takeIf { it > 0 }?.let { channelByNumber[it] }
        ?: state.allChannels.firstOrNull {
          it.name.equals(request.channelName, ignoreCase = true)
        }

    if (matchedChannel != null) {
      tuneChannel(
        channel = matchedChannel,
        closeOverlays = true,
        bannerNotice = "Cast from ${request.senderName} · ${matchedChannel.name}",
      )
      return
    }

    // 2. Direct stream handoff: play the handed-off stream sources directly on TV ExoPlayer!
    if (request.streamSources.isNotEmpty()) {
      tuneDirectCastStream(request)
    }

    // 3. If TV has no manifest configured yet, quietly save & load sender's guide in background
    if (state.manifestUrl.isBlank() && !request.manifestUrl.isNullOrBlank()) {
      viewModelScope.launch {
        prefsStore.saveManifestUrl(request.manifestUrl)
        _uiState.update { it.copy(manifestUrl = request.manifestUrl) }
        val result = repository.loadGuide(manifestUrl = request.manifestUrl, forceRefresh = true)
        result.onSuccess { guide ->
          rawBouquetNames = guide.bouquetNames
          channelById = guide.channels.associateBy { it.id }
          channelByNumber = guide.channels.associateBy { it.channelNumber }
          _uiState.update { current ->
            val next =
              current.copy(
                guideLoadState = GuideLoadState.Loaded(guide.addonName, guide.loadedAtMillis),
                allChannels = guide.channels,
                manifestUrl = guide.manifestUrl,
              )
            recomputeDerivedLists(next)
          }
          // If no stream sources were included in the cast request, tune now that guide loaded!
          if (request.streamSources.isEmpty()) {
            val loadedMatch =
              channelById[request.channelId]
                ?: request.channelNumber.takeIf { it > 0 }?.let { channelByNumber[it] }
            if (loadedMatch != null) {
              tuneChannel(
                channel = loadedMatch,
                closeOverlays = true,
                bannerNotice = "Cast from ${request.senderName} · ${loadedMatch.name}",
              )
            }
          }
        }
      }
    }
  }

  private fun tuneDirectCastStream(request: CastPlayRequest) {
    tuneJob?.cancel()
    connectTimeoutJob?.cancel()
    val token = ++currentTuneToken
    hasAttemptedSdFailoverForCurrentTune = false

    val directChannel =
      Channel(
        id = request.channelId,
        origType = request.origType,
        channelNumber = request.channelNumber.takeIf { it > 0 } ?: 100,
        name = request.channelName,
        logoUrl = request.logoUrl,
        bouquets = listOf(request.bouquet),
        language = request.language,
        quality = request.quality,
        normalizedName = request.channelName.lowercase(),
        pairedChannelId = null,
        isDummyTest = false,
      )

    _uiState.update { state ->
      state.copy(
        currentChannel = directChannel,
        pairedSiblingChannel = null,
        streamSources = request.streamSources,
        activeStreamIndex = 0,
        detectedResolution = null,
        playbackStatus = PlaybackStatus.BUFFERING,
        playbackErrorMessage = null,
        isGeoBlockedError = false,
        overlayMode = TvOverlayMode.FULLSCREEN,
      )
    }

    showStatusMessage("Cast from ${request.senderName} · ${request.channelName}")
    showBannerWithAutoHide()
    startPlaybackAtIndex(request.streamSources, 0, token)
  }

  private fun handleIncomingCastCommand(command: CastCommand) {
    when (command) {
      CastCommand.ZAP_NEXT -> zapChannel(1)
      CastCommand.ZAP_PREV -> zapChannel(-1)
      CastCommand.SWITCH_HD_SD -> switchToPairedSibling()
      CastCommand.CYCLE_ASPECT -> cycleAspectRatio()
      CastCommand.RETRY -> retryCurrentChannel()
    }
  }

  private fun handleIncomingSyncConfig(
    senderName: String,
    manifestUrl: String,
    streamProxy: String?,
  ) {
    if (!streamProxy.isNullOrBlank()) {
      playerController.configureProxy(streamProxy)
      viewModelScope.launch { prefsStore.saveStreamProxy(streamProxy) }
    }
    showStatusMessage("Synced IPTV guide from $senderName")
    saveManifestUrlAndReload(manifestUrl)
  }

  fun closeOverlays() {
    if (_uiState.value.overlayMode == TvOverlayMode.CAST_DRAWER) {
      castManager.stopDiscovery()
    }
    _uiState.update { it.copy(overlayMode = TvOverlayMode.FULLSCREEN) }
    if (_uiState.value.connectedCastDevice == null) {
      showBannerWithAutoHide()
    }
  }

  fun revealBanner() {
    if (_uiState.value.overlayMode == TvOverlayMode.FULLSCREEN) {
      showBannerWithAutoHide()
    }
  }

  fun toggleBanner() {
    val state = _uiState.value
    if (state.overlayMode != TvOverlayMode.FULLSCREEN) return
    if (state.isBannerVisible) {
      bannerHideJob?.cancel()
      _uiState.update { it.copy(isBannerVisible = false) }
    } else {
      showBannerWithAutoHide()
    }
  }

  fun onBannerInteracted() {
    if (_uiState.value.overlayMode == TvOverlayMode.FULLSCREEN && _uiState.value.isBannerVisible) {
      showBannerWithAutoHide()
    }
  }

  /**
   * Handles Android TV Back key:
   * Returns true if consumed internally; returns false when the Activity should exit.
   */
  fun handleBackPress(): Boolean {
    val state = _uiState.value
    if (state.dialedDigits.isNotEmpty()) {
      dialerJob?.cancel()
      _uiState.update { it.copy(dialedDigits = "", dialedPreviewChannel = null) }
      return true
    }

    if (state.overlayMode != TvOverlayMode.FULLSCREEN) {
      closeOverlays()
      return true
    }

    if (state.isBannerVisible && state.playbackStatus != PlaybackStatus.ERROR) {
      bannerHideJob?.cancel()
      _uiState.update { it.copy(isBannerVisible = false) }
      return true
    }

    if (state.exitConfirmPromptVisible) {
      exitPromptJob?.cancel()
      return false
    }

    _uiState.update {
      it.copy(
        exitConfirmPromptVisible = true,
        isBannerVisible = false,
      )
    }
    exitPromptJob?.cancel()
    exitPromptJob =
      viewModelScope.launch {
        delay(EXIT_CONFIRM_WINDOW_MS)
        _uiState.update { it.copy(exitConfirmPromptVisible = false) }
      }
    return true
  }

  fun pausePlayback() {
    playerController.pause()
  }

  fun resumePlayback() {
    if (_uiState.value.connectedCastDevice == null) {
      playerController.resume()
    }
  }

  private fun showBannerWithAutoHide(keepOpen: Boolean = false) {
    bannerHideJob?.cancel()
    _uiState.update { state ->
      if (state.overlayMode == TvOverlayMode.FULLSCREEN) {
        state.copy(isBannerVisible = true)
      } else {
        state
      }
    }
    if (!keepOpen) {
      bannerHideJob =
        viewModelScope.launch {
          delay(BANNER_AUTO_HIDE_MS)
          _uiState.update { state ->
            if (state.overlayMode == TvOverlayMode.FULLSCREEN) {
              state.copy(isBannerVisible = false)
            } else {
              state
            }
          }
        }
    }
  }

  private fun showStatusMessage(message: String) {
    statusMessageJob?.cancel()
    _uiState.update { it.copy(bannerStatusMessage = message) }
    statusMessageJob =
      viewModelScope.launch {
        delay(STATUS_BANNER_CLEAR_MS)
        _uiState.update { it.copy(bannerStatusMessage = null) }
      }
  }

  private fun clearStatusMessage() {
    statusMessageJob?.cancel()
    _uiState.update { it.copy(bannerStatusMessage = null) }
  }

  private fun recomputeDerivedLists(state: TvPlayerUiState): TvPlayerUiState {
    val all = state.allChannels
    val favIds = state.favoriteChannelIds
    val recentIds = state.recentChannelIds

    // 1. Bouquet rail counts (respecting QualityFilter so user sees accurate available counts)
    val qualityFilteredAll = applyQualityFilter(all, state.qualityFilter)
    val favChannels = qualityFilteredAll.filter { favIds.contains(it.id) }
    val recentMap = qualityFilteredAll.associateBy { it.id }
    val recentChannels = recentIds.mapNotNull { recentMap[it] }

    val bouquets = mutableListOf<BouquetItem>()
    bouquets.add(
      BouquetItem(
        id = BouquetId.AllChannels,
        label = "All Channels",
        stbNumber = null,
        count = qualityFilteredAll.size,
      )
    )
    bouquets.add(
      BouquetItem(
        id = BouquetId.Favorites,
        label = "Favorites",
        stbNumber = null,
        count = favChannels.size,
      )
    )
    bouquets.add(
      BouquetItem(
        id = BouquetId.Recent,
        label = "Recent",
        stbNumber = null,
        count = recentChannels.size,
      )
    )

    val orderedGenres =
      rawBouquetNames.ifEmpty {
        all.flatMap { it.bouquets }.distinct()
      }
    orderedGenres.forEachIndexed { idx, genre ->
      val count = qualityFilteredAll.count { it.bouquets.contains(genre) }
      bouquets.add(
        BouquetItem(
          id = BouquetId.Genre(genre),
          label = genre,
          stbNumber = idx + 1,
          count = count,
        )
      )
    }

    // 2. Channels within selected bouquet (with QualityFilter applied)
    val bouquetScoped =
      when (val b = state.selectedBouquet) {
        BouquetId.AllChannels -> qualityFilteredAll
        BouquetId.Favorites -> favChannels
        BouquetId.Recent -> recentChannels
        is BouquetId.Genre -> qualityFilteredAll.filter { it.bouquets.contains(b.genreName) }
      }

    // 3. Live language counts across all 14 supported languages within current bouquet + quality filter
    val langCounts =
      ChannelClassifier.SUPPORTED_LANGUAGES.map { lang ->
        LanguageCount(
          language = lang,
          count = bouquetScoped.count { it.language.equals(lang, ignoreCase = true) },
        )
      }

    // 4. Apply language filter & search query
    val languageScoped =
      if (state.selectedLanguage.isNullOrBlank()) {
        bouquetScoped
      } else {
        bouquetScoped.filter { it.language.equals(state.selectedLanguage, ignoreCase = true) }
      }

    val query = state.searchQuery.trim().lowercase()
    val finalFiltered =
      if (query.isEmpty()) {
        languageScoped
      } else {
        languageScoped.filter { ch ->
          ch.name.lowercase().contains(query) ||
            ch.channelNumber.toString().contains(query) ||
            ch.language.lowercase().contains(query) ||
            ch.bouquets.any { it.lowercase().contains(query) }
        }
      }

    // Keep paired sibling refreshed if channels updated
    val refreshedCurrent = state.currentChannel?.id?.let { channelById[it] } ?: state.currentChannel
    val refreshedPaired = refreshedCurrent?.pairedChannelId?.let { channelById[it] }

    return state.copy(
      bouquetItems = bouquets,
      languageCounts = langCounts,
      filteredChannels = finalFiltered,
      currentChannel = refreshedCurrent,
      pairedSiblingChannel = refreshedPaired,
    )
  }

  private fun applyQualityFilter(
    channels: List<Channel>,
    filter: QualityFilter,
  ): List<Channel> =
    when (filter) {
      QualityFilter.HD_FIRST ->
        channels.sortedWith(
          compareBy<Channel>(
            { it.isDummyTest },
            { if (it.quality == ChannelQuality.HD) 0 else 1 },
            { it.channelNumber },
          )
        )
      QualityFilter.HD_ONLY -> channels.filter { it.quality == ChannelQuality.HD }
      QualityFilter.SD_ONLY -> channels.filter { it.quality == ChannelQuality.SD }
    }

  override fun onCleared() {
    super.onCleared()
    tuneJob?.cancel()
    bannerHideJob?.cancel()
    statusMessageJob?.cancel()
    dialerJob?.cancel()
    connectTimeoutJob?.cancel()
    exitPromptJob?.cancel()
    castStatusPollJob?.cancel()
    castManager.shutdown()
    playerController.release()
  }
}
