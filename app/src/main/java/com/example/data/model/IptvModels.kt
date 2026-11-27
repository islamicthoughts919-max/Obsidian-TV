package com.example.data.model

enum class ChannelQuality(val label: String) {
  HD("HD"),
  SD("SD"),
}

enum class QualityFilter(val storageKey: String, val label: String) {
  HD_FIRST("hd_first", "HD First"),
  HD_ONLY("hd_only", "HD Only"),
  SD_ONLY("sd_only", "SD Only");

  companion object {
    fun fromKey(key: String?): QualityFilter =
      entries.firstOrNull { it.storageKey == key } ?: HD_FIRST
  }
}

enum class AspectRatioMode(val storageKey: String, val label: String) {
  FIT("fit", "Fit"),
  SAFE("safe", "Safe"),
  SIXTEEN_NINE("16_9", "16:9"),
  ZOOM("zoom", "Zoom"),
  STRETCH("stretch", "Stretch"),
  FOUR_THREE("4_3", "4:3");

  fun next(): AspectRatioMode {
    val all = entries
    return all[(ordinal + 1) % all.size]
  }

  companion object {
    fun fromKey(key: String?): AspectRatioMode =
      entries.firstOrNull { it.storageKey == key } ?: FIT
  }
}

data class Channel(
  val id: String,
  val origType: String,
  val channelNumber: Int,
  val name: String,
  val logoUrl: String?,
  val bouquets: List<String>,
  val language: String,
  val quality: ChannelQuality,
  val normalizedName: String,
  val pairedChannelId: String?,
  val isDummyTest: Boolean,
) {
  val primaryBouquet: String
    get() = bouquets.firstOrNull() ?: "General"

  val isHd: Boolean
    get() = quality == ChannelQuality.HD

  val monogram: String
    get() {
      val words =
        name
          .replace(Regex("[^A-Za-z0-9\\s]"), " ")
          .trim()
          .split(Regex("\\s+"))
          .filter { it.isNotEmpty() }
      return when {
        words.isEmpty() -> "TV"
        words.size == 1 -> words[0].take(2).uppercase()
        else -> "${words[0].first()}${words[1].first()}".uppercase()
      }
    }
}

sealed interface BouquetId {
  val key: String

  data object AllChannels : BouquetId {
    override val key: String = "ALL"
  }

  data object Favorites : BouquetId {
    override val key: String = "FAVORITES"
  }

  data object Recent : BouquetId {
    override val key: String = "RECENT"
  }

  data class Genre(val genreName: String) : BouquetId {
    override val key: String = "GENRE:$genreName"
  }
}

data class BouquetItem(
  val id: BouquetId,
  val label: String,
  val stbNumber: Int?,
  val count: Int,
)

data class LanguageCount(
  val language: String,
  val count: Int,
)

data class StreamSource(
  val url: String,
  val label: String,
  val qualityBadge: String,
  val isAutoHls: Boolean,
  val requestHeaders: Map<String, String>,
)

data class GuideData(
  val manifestUrl: String,
  val addonName: String,
  val channels: List<Channel>,
  val bouquetNames: List<String>,
  val loadedAtMillis: Long,
)
