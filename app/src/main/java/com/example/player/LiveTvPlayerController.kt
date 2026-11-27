package com.example.player

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.hls.DefaultHlsExtractorFactory
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import com.example.data.model.StreamSource
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import okhttp3.ConnectionSpec
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient

interface LivePlayerCallbacks {
  fun onPlaybackStateChanged(isBuffering: Boolean, isPlaying: Boolean)
  fun onVideoResolutionDetected(resolutionLabel: String?)
  fun onStreamPlaybackError(errorMessage: String, isGeoBlocked: Boolean)
}

@OptIn(UnstableApi::class)
class LiveTvPlayerController(
  private val context: Context,
  private val callbacks: LivePlayerCallbacks,
) {
  companion object {
    private const val TAG = "ObsidianTV.Player"
    private const val DEFAULT_TV_USER_AGENT =
      "Mozilla/5.0 (Linux; Android 14; Android TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"
  }

  private enum class StreamFormat {
    HLS,
    DASH,
    PROGRESSIVE,
  }

  private val sessionCookieJar = InMemorySessionCookieJar()

  @Volatile private var configuredProxySpec: String = ""
  @Volatile private var streamingOkHttpClient: OkHttpClient = buildOkHttpClient("")

  fun configureProxy(proxySpec: String) {
    val clean = proxySpec.trim()
    if (clean == configuredProxySpec) return
    configuredProxySpec = clean
    streamingOkHttpClient = buildOkHttpClient(clean)
  }

  private fun buildOkHttpClient(proxySpec: String): OkHttpClient {
    val builder =
      OkHttpClient.Builder()
        .cookieJar(sessionCookieJar)
        .connectionSpecs(
          listOf(
            ConnectionSpec.MODERN_TLS,
            ConnectionSpec.COMPATIBLE_TLS,
            ConnectionSpec.CLEARTEXT,
          )
        )
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)

    parseHttpProxy(proxySpec)?.let { proxy -> builder.proxy(proxy) }
    return builder.build()
  }

  private fun parseHttpProxy(proxySpec: String): Proxy? {
    if (proxySpec.isBlank()) return null
    val stripped =
      proxySpec
        .removePrefix("http://")
        .removePrefix("https://")
        .substringAfterLast("@")
        .substringBefore("/")
        .trim()
    val colonIdx = stripped.lastIndexOf(':')
    if (colonIdx <= 0 || colonIdx >= stripped.lastIndex) return null
    val host = stripped.substring(0, colonIdx).trim()
    val port = stripped.substring(colonIdx + 1).trim().toIntOrNull() ?: return null
    if (host.isEmpty() || port !in 1..65535) return null
    return Proxy(Proxy.Type.HTTP, InetSocketAddress(host, port))
  }

  val player: ExoPlayer = createExoPlayer(context)

  private var activeSource: StreamSource? = null
  private var attemptedFormats: MutableSet<StreamFormat> = linkedSetOf()
  private var behindLiveWindowRetries: Int = 0

  private val playerListener =
    object : Player.Listener {
      override fun onPlaybackStateChanged(playbackState: Int) {
        val buffering = playbackState == Player.STATE_BUFFERING
        val readyAndPlaying = playbackState == Player.STATE_READY && player.playWhenReady
        if (readyAndPlaying) {
          behindLiveWindowRetries = 0
        }
        callbacks.onPlaybackStateChanged(isBuffering = buffering, isPlaying = readyAndPlaying)
      }

      override fun onIsPlayingChanged(isPlaying: Boolean) {
        if (isPlaying) {
          behindLiveWindowRetries = 0
        }
        val buffering = player.playbackState == Player.STATE_BUFFERING
        callbacks.onPlaybackStateChanged(isBuffering = buffering, isPlaying = isPlaying)
      }

      override fun onVideoSizeChanged(videoSize: VideoSize) {
        if (videoSize.width > 0 && videoSize.height > 0) {
          val label =
            when {
              videoSize.height >= 2160 -> "4K (${videoSize.width}×${videoSize.height})"
              videoSize.height >= 1080 -> "1080p"
              videoSize.height >= 720 -> "720p"
              videoSize.height >= 540 -> "576p"
              videoSize.height >= 450 -> "480p"
              else -> "${videoSize.height}p"
            }
          callbacks.onVideoResolutionDetected(label)
        }
      }

      override fun onPlayerError(error: PlaybackException) {
        Log.e(
          TAG,
          "PlaybackException code=${error.errorCodeName} url=${activeSource?.url}",
          error,
        )

        // 1. Live IPTV edge recovery: seek back to live window edge automatically
        if (
          error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW &&
            behindLiveWindowRetries < 2
        ) {
          behindLiveWindowRetries++
          Log.w(TAG, "Behind live window — seeking to default live edge")
          player.seekToDefaultPosition()
          player.prepare()
          player.playWhenReady = true
          return
        }

        // 2. Smart format fallback for ambiguous/redirected IPTV URLs (e.g. proxy URLs with no .m3u8/.mpd suffix)
        val source = activeSource
        if (source != null && isContainerOrManifestFormatError(error)) {
          val nextFormat = pickNextFallbackFormat(attemptedFormats)
          if (nextFormat != null) {
            Log.w(TAG, "Format mismatch on ${source.url}; retrying as $nextFormat")
            attemptedFormats.add(nextFormat)
            prepareWithFormat(source, nextFormat)
            return
          }
        }

        val geoBlocked = isGeoRestrictionError(error)
        callbacks.onStreamPlaybackError(
          errorMessage = describePlaybackError(error),
          isGeoBlocked = geoBlocked,
        )
      }
    }

  init {
    player.addListener(playerListener)
  }

  private fun createExoPlayer(context: Context): ExoPlayer {
    val renderersFactory =
      DefaultRenderersFactory(context.applicationContext)
        .setEnableDecoderFallback(true)

    val loadControl =
      DefaultLoadControl.Builder()
        .setBufferDurationsMs(
          /* minBufferMs = */ 12_000,
          /* maxBufferMs = */ 45_000,
          /* bufferForPlaybackMs = */ 1_500,
          /* bufferForPlaybackAfterRebufferMs = */ 3_000,
        )
        .build()

    val audioAttributes =
      AudioAttributes.Builder()
        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
        .setUsage(C.USAGE_MEDIA)
        .build()

    return ExoPlayer.Builder(context.applicationContext, renderersFactory)
      .setLoadControl(loadControl)
      .setAudioAttributes(audioAttributes, true)
      .build()
      .apply {
        playWhenReady = true
        videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT
      }
  }

  fun playStream(source: StreamSource) {
    callbacks.onVideoResolutionDetected(null)
    sessionCookieJar.clear()
    activeSource = source
    behindLiveWindowRetries = 0

    val initialFormat = inferInitialFormat(source)
    attemptedFormats = linkedSetOf(initialFormat)

    prepareWithFormat(source, initialFormat)
  }

  private fun prepareWithFormat(source: StreamSource, format: StreamFormat) {
    runCatching {
      val mediaSource = buildMediaSource(source, format)
      player.stop()
      player.clearMediaItems()
      player.setMediaSource(mediaSource)
      player.playWhenReady = true
      player.prepare()
    }.onFailure { err ->
      Log.e(TAG, "Failed to prepare MediaSource (${source.url})", err)
      callbacks.onStreamPlaybackError(
        errorMessage = err.message ?: "Stream initialization failed",
        isGeoBlocked = false,
      )
    }
  }

  fun pause() {
    player.playWhenReady = false
  }

  fun resume() {
    if (player.mediaItemCount > 0) {
      player.playWhenReady = true
      if (player.playbackState == Player.STATE_IDLE) {
        player.prepare()
      }
    }
  }

  fun release() {
    player.removeListener(playerListener)
    player.release()
  }

  private fun inferInitialFormat(source: StreamSource): StreamFormat {
    val lowerUrl = source.url.lowercase()
    return when {
      lowerUrl.contains(".mpd") || lowerUrl.contains("format=dash") -> StreamFormat.DASH
      lowerUrl.contains(".m3u8") ||
        lowerUrl.contains("format=hls") ||
        lowerUrl.contains("m3u") ||
        source.isAutoHls -> StreamFormat.HLS
      lowerUrl.endsWith(".mp4") || lowerUrl.endsWith(".mkv") -> StreamFormat.PROGRESSIVE
      // Most Stremio IPTV / JioTV+ proxy URLs without file extension serve HLS manifests
      else -> StreamFormat.HLS
    }
  }

  private fun pickNextFallbackFormat(attempted: Set<StreamFormat>): StreamFormat? {
    val order = listOf(StreamFormat.HLS, StreamFormat.DASH, StreamFormat.PROGRESSIVE)
    return order.firstOrNull { !attempted.contains(it) }
  }

  private fun isContainerOrManifestFormatError(error: PlaybackException): Boolean {
    return when (error.errorCode) {
      PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
      PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
      PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED,
      PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED -> true
      else -> false
    }
  }

  private fun buildMediaSource(source: StreamSource, format: StreamFormat): MediaSource {
    val headers = source.requestHeaders
    val customUserAgent =
      headers.entries.firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }?.value
        ?: DEFAULT_TV_USER_AGENT

    val extraHeaders =
      headers.filterKeys { !it.equals("User-Agent", ignoreCase = true) }

    val okHttpDataSourceFactory =
      OkHttpDataSource.Factory(streamingOkHttpClient)
        .setUserAgent(customUserAgent)
        .apply {
          if (extraHeaders.isNotEmpty()) {
            setDefaultRequestProperties(extraHeaders)
          }
        }

    val loadErrorPolicy = DefaultLoadErrorHandlingPolicy(/* minimumLoadableRetryCount = */ 4)
    val uri = Uri.parse(source.url)

    return when (format) {
      StreamFormat.HLS -> {
        val hlsExtractorFactory =
          DefaultHlsExtractorFactory(
            DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES or
              DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS,
            /* exposeCea608WhenMissingDeclarations = */ true,
          )
        val item =
          MediaItem.Builder()
            .setUri(uri)
            .setMimeType(MimeTypes.APPLICATION_M3U8)
            .build()
        HlsMediaSource.Factory(okHttpDataSourceFactory)
          .setExtractorFactory(hlsExtractorFactory)
          .setAllowChunklessPreparation(false)
          .setLoadErrorHandlingPolicy(loadErrorPolicy)
          .createMediaSource(item)
      }

      StreamFormat.DASH -> {
        val item =
          MediaItem.Builder()
            .setUri(uri)
            .setMimeType(MimeTypes.APPLICATION_MPD)
            .build()
        DashMediaSource.Factory(okHttpDataSourceFactory)
          .setLoadErrorHandlingPolicy(loadErrorPolicy)
          .createMediaSource(item)
      }

      StreamFormat.PROGRESSIVE -> {
        DefaultMediaSourceFactory(okHttpDataSourceFactory)
          .setLoadErrorHandlingPolicy(loadErrorPolicy)
          .createMediaSource(MediaItem.fromUri(uri))
      }
    }
  }

  private fun isGeoRestrictionError(error: PlaybackException): Boolean {
    val cause = error.cause
    if (cause is HttpDataSource.InvalidResponseCodeException) {
      return cause.responseCode == 403 || cause.responseCode == 451
    }
    return false
  }

  private fun describePlaybackError(error: PlaybackException): String {
    val cause = error.cause
    return when (cause) {
      is HttpDataSource.InvalidResponseCodeException -> {
        val code = cause.responseCode
        when (code) {
          403, 451 -> "HTTP $code · Geo-restricted (requires Indian IP)"
          else -> {
            val detail = cause.responseMessage?.takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty()
            "Stream HTTP $code$detail"
          }
        }
      }
      is HttpDataSource.HttpDataSourceException -> {
        val root = cause.cause?.message ?: cause.message ?: "Network error"
        "Network error · ${root.take(64)}"
      }
      else -> {
        val rootMsg = cause?.message?.takeIf { it.isNotBlank() }
        if (rootMsg != null) {
          "${error.errorCodeName}: ${rootMsg.take(64)}"
        } else {
          error.localizedMessage ?: error.errorCodeName
        }
      }
    }
  }

  /**
   * Keeps session cookies (such as JioTV / Akamai `__hdnea__` tokens) returned via `Set-Cookie`
   * on initial `.m3u8` / redirect responses and attaches them automatically to subsequent media
   * playlists and `.ts`/`.m4s` segments.
   */
  private class InMemorySessionCookieJar : CookieJar {
    private val store = ConcurrentHashMap<String, MutableList<Cookie>>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
      if (cookies.isEmpty()) return
      val host = url.host
      val bucket = store.getOrPut(host) { mutableListOf() }
      synchronized(bucket) {
        for (cookie in cookies) {
          bucket.removeAll { it.name == cookie.name && it.domain == cookie.domain && it.path == cookie.path }
          if (cookie.expiresAt >= System.currentTimeMillis()) {
            bucket.add(cookie)
          }
        }
      }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
      val now = System.currentTimeMillis()
      val matched = mutableListOf<Cookie>()
      for ((_, bucket) in store) {
        synchronized(bucket) {
          val iter = bucket.iterator()
          while (iter.hasNext()) {
            val cookie = iter.next()
            if (cookie.expiresAt < now) {
              iter.remove()
            } else if (cookie.matches(url)) {
              matched.add(cookie)
            }
          }
        }
      }
      return matched
    }

    fun clear() {
      store.clear()
    }
  }
}
