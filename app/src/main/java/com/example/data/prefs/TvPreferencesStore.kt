package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AspectRatioMode
import com.example.data.model.QualityFilter
import com.example.data.repository.StremioIptvRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.tvPreferencesDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "obsidian_tv_prefs")

data class TvUserPreferences(
  val manifestUrl: String = StremioIptvRepository.DEFAULT_MANIFEST_URL,
  val lastChannelId: String? = null,
  val favoriteChannelIds: Set<String> = emptySet(),
  val recentChannelIds: List<String> = emptyList(),
  val qualityFilter: QualityFilter = QualityFilter.HD_FIRST,
  val aspectRatioMode: AspectRatioMode = AspectRatioMode.FIT,
  val streamProxy: String = "",
)

class TvPreferencesStore(private val context: Context) {

  private object Keys {
    val MANIFEST_URL = stringPreferencesKey("manifest_url")
    val LAST_CHANNEL_ID = stringPreferencesKey("last_channel_id")
    val FAVORITE_IDS = stringSetPreferencesKey("favorite_channel_ids")
    val RECENT_IDS = stringPreferencesKey("recent_channel_ids_ordered")
    val QUALITY_FILTER = stringPreferencesKey("quality_filter")
    val ASPECT_RATIO = stringPreferencesKey("aspect_ratio_mode")
    val STREAM_PROXY = stringPreferencesKey("stream_proxy")
  }

  val preferencesFlow: Flow<TvUserPreferences> =
    context.tvPreferencesDataStore.data.map { prefs ->
      val recentRaw = prefs[Keys.RECENT_IDS].orEmpty()
      val recentList =
        if (recentRaw.isBlank()) emptyList()
        else recentRaw.split("|").filter { it.isNotBlank() }

      TvUserPreferences(
        manifestUrl =
          prefs[Keys.MANIFEST_URL]?.takeIf { it.isNotBlank() }
            ?: StremioIptvRepository.DEFAULT_MANIFEST_URL,
        lastChannelId = prefs[Keys.LAST_CHANNEL_ID]?.takeIf { it.isNotBlank() },
        favoriteChannelIds = prefs[Keys.FAVORITE_IDS] ?: emptySet(),
        recentChannelIds = recentList,
        qualityFilter = QualityFilter.fromKey(prefs[Keys.QUALITY_FILTER]),
        aspectRatioMode = AspectRatioMode.fromKey(prefs[Keys.ASPECT_RATIO]),
        streamProxy = prefs[Keys.STREAM_PROXY].orEmpty().trim(),
      )
    }

  suspend fun saveManifestUrl(url: String) {
    val clean = url.trim().ifEmpty { StremioIptvRepository.DEFAULT_MANIFEST_URL }
    context.tvPreferencesDataStore.edit { prefs -> prefs[Keys.MANIFEST_URL] = clean }
  }

  suspend fun saveLastAndRecentChannel(channelId: String) {
    context.tvPreferencesDataStore.edit { prefs ->
      prefs[Keys.LAST_CHANNEL_ID] = channelId
      val current =
        prefs[Keys.RECENT_IDS]
          .orEmpty()
          .split("|")
          .filter { it.isNotBlank() && it != channelId }
      val updated = (listOf(channelId) + current).take(30)
      prefs[Keys.RECENT_IDS] = updated.joinToString("|")
    }
  }

  suspend fun toggleFavorite(channelId: String) {
    context.tvPreferencesDataStore.edit { prefs ->
      val current = prefs[Keys.FAVORITE_IDS] ?: emptySet()
      prefs[Keys.FAVORITE_IDS] =
        if (current.contains(channelId)) current - channelId else current + channelId
    }
  }

  suspend fun saveQualityFilter(filter: QualityFilter) {
    context.tvPreferencesDataStore.edit { prefs -> prefs[Keys.QUALITY_FILTER] = filter.storageKey }
  }

  suspend fun saveAspectRatio(mode: AspectRatioMode) {
    context.tvPreferencesDataStore.edit { prefs -> prefs[Keys.ASPECT_RATIO] = mode.storageKey }
  }

  suspend fun clearRecentChannels() {
    context.tvPreferencesDataStore.edit { prefs ->
      prefs[Keys.RECENT_IDS] = ""
    }
  }

  suspend fun saveStreamProxy(proxySpec: String) {
    context.tvPreferencesDataStore.edit { prefs ->
      prefs[Keys.STREAM_PROXY] = proxySpec.trim()
    }
  }
}
