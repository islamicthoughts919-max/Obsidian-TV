package com.example.cast

import com.example.data.model.ChannelQuality
import com.example.data.model.StreamSource
import org.json.JSONArray
import org.json.JSONObject

data class CastDevice(
  val id: String,
  val name: String,
  val host: String,
  val port: Int,
  val isTv: Boolean = true,
  val currentChannelName: String? = null,
  val currentChannelNumber: Int? = null,
  val lastSeenMillis: Long = System.currentTimeMillis(),
) {
  val addressLabel: String
    get() = "$host:$port"
}

data class CastRemoteStatus(
  val deviceName: String,
  val isTv: Boolean,
  val channelId: String?,
  val channelNumber: Int?,
  val channelName: String?,
  val qualityLabel: String?,
  val resolution: String?,
  val playbackStatus: String,
  val aspectRatioKey: String,
  val hasPairedSibling: Boolean,
  val pairedSiblingIsSd: Boolean,
  val hasManifest: Boolean,
) {
  fun toJson(): JSONObject =
    JSONObject().apply {
      put("deviceName", deviceName)
      put("isTv", isTv)
      put("channelId", channelId ?: "")
      put("channelNumber", channelNumber ?: 0)
      put("channelName", channelName ?: "")
      put("qualityLabel", qualityLabel ?: "")
      put("resolution", resolution ?: "")
      put("playbackStatus", playbackStatus)
      put("aspectRatioKey", aspectRatioKey)
      put("hasPairedSibling", hasPairedSibling)
      put("pairedSiblingIsSd", pairedSiblingIsSd)
      put("hasManifest", hasManifest)
    }

  companion object {
    fun fromJson(json: JSONObject): CastRemoteStatus {
      val chNum = json.optInt("channelNumber", 0)
      return CastRemoteStatus(
        deviceName = json.optString("deviceName", "Obsidian TV").ifBlank { "Obsidian TV" },
        isTv = json.optBoolean("isTv", true),
        channelId = json.optString("channelId", "").ifBlank { null },
        channelNumber = chNum.takeIf { it > 0 },
        channelName = json.optString("channelName", "").ifBlank { null },
        qualityLabel = json.optString("qualityLabel", "").ifBlank { null },
        resolution = json.optString("resolution", "").ifBlank { null },
        playbackStatus = json.optString("playbackStatus", "IDLE"),
        aspectRatioKey = json.optString("aspectRatioKey", "fit"),
        hasPairedSibling = json.optBoolean("hasPairedSibling", false),
        pairedSiblingIsSd = json.optBoolean("pairedSiblingIsSd", false),
        hasManifest = json.optBoolean("hasManifest", false),
      )
    }
  }
}

data class CastPlayRequest(
  val senderName: String,
  val channelId: String,
  val channelNumber: Int,
  val channelName: String,
  val origType: String,
  val logoUrl: String?,
  val bouquet: String,
  val language: String,
  val quality: ChannelQuality,
  val streamSources: List<StreamSource>,
  val manifestUrl: String? = null,
  val streamProxy: String? = null,
) {
  fun toJson(): JSONObject =
    JSONObject().apply {
      put("senderName", senderName)
      put("channelId", channelId)
      put("channelNumber", channelNumber)
      put("channelName", channelName)
      put("origType", origType)
      put("logoUrl", logoUrl ?: "")
      put("bouquet", bouquet)
      put("language", language)
      put("quality", quality.name)
      put("manifestUrl", manifestUrl ?: "")
      put("streamProxy", streamProxy ?: "")
      put(
        "sources",
        JSONArray().apply {
          streamSources.forEach { src ->
            put(
              JSONObject().apply {
                put("url", src.url)
                put("label", src.label)
                put("qualityBadge", src.qualityBadge)
                put("isAutoHls", src.isAutoHls)
                put(
                  "headers",
                  JSONObject().apply {
                    src.requestHeaders.forEach { (k, v) -> put(k, v) }
                  },
                )
              }
            )
          }
        },
      )
    }

  companion object {
    fun fromJson(json: JSONObject): CastPlayRequest? {
      val channelId = json.optString("channelId", "").trim()
      val channelName = json.optString("channelName", "").trim()
      if (channelId.isBlank() && channelName.isBlank()) return null

      val sources = mutableListOf<StreamSource>()
      val rawSources = json.optJSONArray("sources")
      if (rawSources != null) {
        for (i in 0 until rawSources.length()) {
          val obj = rawSources.optJSONObject(i) ?: continue
          val url = obj.optString("url", "").trim()
          // Only allow http/https stream URLs
          if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) {
            continue
          }
          val headers = linkedMapOf<String, String>()
          val hObj = obj.optJSONObject("headers")
          if (hObj != null) {
            val keys = hObj.keys()
            while (keys.hasNext()) {
              val k = keys.next()
              val v = hObj.optString(k, "")
              if (k.isNotBlank() && v.isNotBlank()) {
                headers[k] = v
              }
            }
          }
          sources.add(
            StreamSource(
              url = url,
              label = obj.optString("label", "Cast Stream").ifBlank { "Cast Stream" },
              qualityBadge = obj.optString("qualityBadge", "Auto HLS").ifBlank { "Auto HLS" },
              isAutoHls = obj.optBoolean("isAutoHls", false),
              requestHeaders = headers,
            )
          )
        }
      }

      val qualityStr = json.optString("quality", ChannelQuality.HD.name)
      val quality =
        if (qualityStr.equals(ChannelQuality.SD.name, ignoreCase = true)) ChannelQuality.SD
        else ChannelQuality.HD

      val manifest =
        json.optString("manifestUrl", "").trim().takeIf {
          it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
        }

      return CastPlayRequest(
        senderName = json.optString("senderName", "Mobile").ifBlank { "Mobile" },
        channelId = channelId.ifBlank { "cast_${channelName.hashCode()}" },
        channelNumber = json.optInt("channelNumber", 0).coerceAtLeast(0),
        channelName = channelName.ifBlank { "Cast Channel" },
        origType = json.optString("origType", "tv").ifBlank { "tv" },
        logoUrl = json.optString("logoUrl", "").ifBlank { null },
        bouquet = json.optString("bouquet", "Cast").ifBlank { "Cast" },
        language = json.optString("language", "Live").ifBlank { "Live" },
        quality = quality,
        streamSources = sources,
        manifestUrl = manifest,
        streamProxy = json.optString("streamProxy", "").trim().ifBlank { null },
      )
    }
  }
}

enum class CastCommand(val wireValue: String) {
  ZAP_NEXT("zap_next"),
  ZAP_PREV("zap_prev"),
  SWITCH_HD_SD("switch_hd_sd"),
  CYCLE_ASPECT("cycle_aspect"),
  RETRY("retry");

  companion object {
    fun fromWire(value: String?): CastCommand? =
      entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) }
  }
}
