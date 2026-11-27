package com.example.data.repository

import android.util.Log
import com.example.data.model.GuideData
import com.example.data.model.StreamSource
import com.example.data.parser.ChannelClassifier
import com.example.data.parser.RawChannelEntry
import java.io.IOException
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

class StremioIptvRepository(
  private val client: OkHttpClient = defaultHttpClient(),
) {

  companion object {
    private const val TAG = "ObsidianTV.Repo"
    const val DEFAULT_MANIFEST_URL = ""
    private const val CACHE_TTL_MS = 30L * 60L * 1000L // 30 minutes
    private const val DEFAULT_USER_AGENT =
      "Mozilla/5.0 (Linux; Android 14; Android TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"

    private val FORBIDDEN_FORWARD_HEADERS =
      setOf(
        "host",
        "connection",
        "content-length",
        "transfer-encoding",
        "accept-encoding",
        "keep-alive",
        "upgrade",
      )

    private val FALLBACK_GENRES =
      listOf(
        "News",
        "Sports",
        "Entertainment",
        "Movies",
        "Music",
        "Educational",
        "Devotional",
        "Comedy",
        "Infotainment",
        "Business",
        "Kids",
        "Lifestyle",
        "Shopping",
        "Business News",
      )

    fun defaultHttpClient(): OkHttpClient =
      OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    fun deriveBaseUrl(manifestUrl: String): String {
      val trimmed = manifestUrl.trim().trimEnd('/')
      return if (trimmed.endsWith("/manifest.json", ignoreCase = true)) {
        trimmed.dropLast("/manifest.json".length)
      } else {
        trimmed
      }
    }

    fun encodePathSegment(value: String): String =
      URLEncoder.encode(value, "UTF-8").replace("+", "%20")
  }

  private val cacheLock = Any()
  private var cachedGuide: GuideData? = null

  suspend fun loadGuide(
    manifestUrl: String = DEFAULT_MANIFEST_URL,
    forceRefresh: Boolean = false,
  ): Result<GuideData> =
    withContext(Dispatchers.IO) {
      val normalizedUrl = manifestUrl.trim()
      if (normalizedUrl.isEmpty()) {
        return@withContext Result.failure(IOException("Please enter your Stremio manifest URL in Settings."))
      }
      val now = System.currentTimeMillis()

      if (!forceRefresh) {
        synchronized(cacheLock) {
          val existing = cachedGuide
          if (
            existing != null &&
              existing.manifestUrl == normalizedUrl &&
              (now - existing.loadedAtMillis) < CACHE_TTL_MS
          ) {
            return@withContext Result.success(existing)
          }
        }
      }

      runCatching {
        val manifestBody = fetchJsonString(normalizedUrl)
        val manifestJson = JSONObject(manifestBody)
        val addonName = manifestJson.optString("name", "Obsidian TV").ifBlank { "Obsidian TV" }
        val baseUrl = deriveBaseUrl(normalizedUrl)
        val catalogsJson = manifestJson.optJSONArray("catalogs") ?: JSONArray()

        val catalogDefs = parseCatalogDefinitions(catalogsJson)
        if (catalogDefs.isEmpty()) {
          throw IOException("Manifest does not declare any TV catalogs.")
        }

        val orderedBouquetNames = LinkedHashSet<String>()
        val mergedById = LinkedHashMap<String, MutableRawChannel>()
        val semaphore = Semaphore(permits = 6)

        val fetchTasks = buildCatalogFetchTasks(baseUrl, catalogDefs)
        val batchResults =
          coroutineScope {
            fetchTasks
              .map { task ->
                async {
                  semaphore.withPermit {
                    runCatching {
                      val json = JSONObject(fetchJsonString(task.url))
                      val metas = json.optJSONArray("metas") ?: JSONArray()
                      task to parseMetasArray(metas, task.origType, task.bouquetName)
                    }
                  }
                }
              }
              .awaitAll()
          }

        for (result in batchResults) {
          val (task, entries) = result.getOrNull() ?: continue
          if (entries.isNotEmpty()) {
            orderedBouquetNames.add(task.bouquetName)
          }
          for (entry in entries) {
            val existing = mergedById[entry.id]
            if (existing == null) {
              mergedById[entry.id] =
                MutableRawChannel(
                  id = entry.id,
                  origType = entry.origType,
                  name = entry.name,
                  logoUrl = entry.logoUrl,
                  bouquets = LinkedHashSet(entry.bouquets),
                  description = entry.description,
                )
            } else {
              existing.bouquets.addAll(entry.bouquets)
              if (existing.logoUrl.isNullOrBlank() && !entry.logoUrl.isNullOrBlank()) {
                existing.logoUrl = entry.logoUrl
              }
            }
          }
        }

        // Fallback: if all genre-scoped requests returned empty, try base catalog endpoints directly
        if (mergedById.isEmpty()) {
          for (cat in catalogDefs) {
            val fallbackUrl =
              "$baseUrl/catalog/${encodePathSegment(cat.type)}/${encodePathSegment(cat.id)}.json"
            val entries =
              runCatching {
                  val json = JSONObject(fetchJsonString(fallbackUrl))
                  val metas = json.optJSONArray("metas") ?: JSONArray()
                  parseMetasArray(metas, cat.type, cat.name.ifBlank { "Live TV" })
                }
                .getOrDefault(emptyList())

            for (entry in entries) {
              for (b in entry.bouquets) orderedBouquetNames.add(b)
              val existing = mergedById[entry.id]
              if (existing == null) {
                mergedById[entry.id] =
                  MutableRawChannel(
                    id = entry.id,
                    origType = entry.origType,
                    name = entry.name,
                    logoUrl = entry.logoUrl,
                    bouquets = LinkedHashSet(entry.bouquets),
                    description = entry.description,
                  )
              } else {
                existing.bouquets.addAll(entry.bouquets)
              }
            }
          }
        }

        if (mergedById.isEmpty()) {
          throw IOException("No channels could be loaded from this Stremio manifest.")
        }

        val rawEntries =
          mergedById.values.map { item ->
            RawChannelEntry(
              id = item.id,
              origType = item.origType,
              name = item.name,
              logoUrl = item.logoUrl,
              bouquets = item.bouquets.toList(),
              description = item.description,
            )
          }

        val processedChannels = ChannelClassifier.processChannels(rawEntries)
        val guide =
          GuideData(
            manifestUrl = normalizedUrl,
            addonName = addonName,
            channels = processedChannels,
            bouquetNames = orderedBouquetNames.toList(),
            loadedAtMillis = System.currentTimeMillis(),
          )

        synchronized(cacheLock) { cachedGuide = guide }
        guide
      }
    }

  suspend fun resolveStreams(
    manifestUrl: String,
    origType: String,
    channelId: String,
  ): Result<List<StreamSource>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val baseUrl = deriveBaseUrl(manifestUrl.ifBlank { DEFAULT_MANIFEST_URL })
        val encodedId = encodePathSegment(channelId)
        val rawColonId = encodedId.replace("%3A", ":").replace("%3a", ":")

        val candidateTypes =
          linkedSetOf(origType.ifBlank { "tv" }, "tv", "channel")
        val candidateIds = linkedSetOf(encodedId, rawColonId)

        val candidateUrls = LinkedHashSet<String>()
        for (type in candidateTypes) {
          for (idSeg in candidateIds) {
            candidateUrls.add("$baseUrl/stream/${encodePathSegment(type)}/$idSeg.json")
          }
        }

        var lastError: Throwable? = null
        for (streamUrl in candidateUrls) {
          try {
            val body = fetchJsonString(streamUrl)
            val json = JSONObject(body)
            val streamsArray = json.optJSONArray("streams") ?: JSONArray()
            val ranked = parseAndRankStreams(streamsArray, baseUrl)
            if (ranked.isNotEmpty()) {
              Log.d(TAG, "Resolved ${ranked.size} streams from $streamUrl")
              return@runCatching ranked
            }
          } catch (e: Throwable) {
            Log.w(TAG, "Stream lookup attempt failed for $streamUrl: ${e.message}")
            lastError = e
          }
        }

        if (lastError != null) {
          throw lastError
        }
        emptyList()
      }
    }

  fun parseAndRankStreams(
    streamsArray: JSONArray,
    baseUrl: String = "",
  ): List<StreamSource> {
    val parsed = mutableListOf<StreamSource>()
    val seenUrls = HashSet<String>()

    for (i in 0 until streamsArray.length()) {
      val obj = streamsArray.optJSONObject(i) ?: continue
      val rawUrlField = obj.optString("url", "").trim()
      if (rawUrlField.isEmpty()) {
        // Ignore non-playable items (e.g. donation links with only externalUrl)
        continue
      }

      // Support optional Kodi/IPTV pipe-delimited headers only when suffix clearly contains HTTP header keys
      val pipeIdx = rawUrlField.indexOf('|')
      val pipeSuffix = if (pipeIdx > 0) rawUrlField.substring(pipeIdx + 1) else ""
      val hasKodiPipeHeaders =
        pipeIdx > 0 &&
          pipeSuffix.contains('=') &&
          (pipeSuffix.contains("User-Agent", ignoreCase = true) ||
            pipeSuffix.contains("Referer", ignoreCase = true) ||
            pipeSuffix.contains("Cookie", ignoreCase = true) ||
            pipeSuffix.contains("Origin", ignoreCase = true) ||
            pipeSuffix.contains("Authorization", ignoreCase = true))

      var cleanUrl =
        (if (hasKodiPipeHeaders) rawUrlField.substring(0, pipeIdx) else rawUrlField)
          .trim()
          .replace(" ", "%20")
      if (cleanUrl.startsWith("/") && baseUrl.isNotBlank()) {
        cleanUrl = baseUrl.trimEnd('/') + cleanUrl
      }

      if (
        !cleanUrl.startsWith("http://", ignoreCase = true) &&
          !cleanUrl.startsWith("https://", ignoreCase = true)
      ) {
        continue
      }
      if (!seenUrls.add(cleanUrl)) continue

      val headers = LinkedHashMap<String, String>()
      // 1. Pipe-delimited headers if present
      if (hasKodiPipeHeaders) {
        parsePipeHeaders(pipeSuffix, headers)
      }
      // 2. Top-level stream.headers & behaviorHints.headers & behaviorHints.proxyHeaders.request
      extractRequestHeaders(obj, headers)

      val name = obj.optString("name", "").trim()
      val title = obj.optString("title", "").trim()
      val description = obj.optString("description", "").trim()
      val combinedMeta =
        listOf(name, title, description).filter { it.isNotBlank() }.joinToString(" · ")

      val isHlsUrl =
        cleanUrl.contains(".m3u8", ignoreCase = true) ||
          cleanUrl.contains("format=hls", ignoreCase = true) ||
          combinedMeta.contains("hls", ignoreCase = true)
      val isAutoLabel =
        combinedMeta.contains("auto", ignoreCase = true) ||
          combinedMeta.contains("adaptive", ignoreCase = true) ||
          combinedMeta.contains("master", ignoreCase = true)
      val hasFixedResolution =
        Regex("""\b(2160|1440|1080|720|576|480|360|240)p?\b""", RegexOption.IGNORE_CASE)
          .containsMatchIn(combinedMeta)

      val isAutoHls = isHlsUrl && (isAutoLabel || !hasFixedResolution)
      val qualityBadge = deriveQualityBadge(combinedMeta, cleanUrl, isAutoHls)
      val displayLabel =
        deriveStreamLabel(name, title, description, qualityBadge, isAutoHls, parsed.size + 1)

      parsed.add(
        StreamSource(
          url = cleanUrl,
          label = displayLabel,
          qualityBadge = qualityBadge,
          isAutoHls = isAutoHls,
          requestHeaders = headers,
        )
      )
    }

    // Rank HTTPS Auto HLS strictly at index 0, followed by other Auto HLS, other HTTPS HLS, then by resolution
    return parsed.sortedWith(
      compareBy<StreamSource>(
        { streamPriorityBucket(it) },
        { -extractResolutionScore(it.label + " " + it.qualityBadge) },
        { if (it.url.startsWith("https://", ignoreCase = true)) 0 else 1 },
      )
    )
  }

  private fun parsePipeHeaders(pipeQuery: String, out: MutableMap<String, String>) {
    pipeQuery.split("&").forEach { pair ->
      val idx = pair.indexOf('=')
      if (idx > 0) {
        val rawKey = runCatching { URLDecoder.decode(pair.substring(0, idx), "UTF-8") }.getOrDefault(pair.substring(0, idx))
        val rawVal = runCatching { URLDecoder.decode(pair.substring(idx + 1), "UTF-8") }.getOrDefault(pair.substring(idx + 1))
        putSanitizedHeader(out, rawKey, rawVal)
      }
    }
  }

  private fun extractRequestHeaders(streamJson: JSONObject, out: MutableMap<String, String>) {
    // Top-level "headers"
    readHeaderObject(streamJson.optJSONObject("headers"), out)

    val behaviorHints = streamJson.optJSONObject("behaviorHints") ?: return
    // behaviorHints.headers
    readHeaderObject(behaviorHints.optJSONObject("headers"), out)

    // behaviorHints.proxyHeaders.request (Stremio standard)
    val proxyHeaders = behaviorHints.optJSONObject("proxyHeaders") ?: return
    readHeaderObject(proxyHeaders.optJSONObject("request"), out)
  }

  private fun readHeaderObject(jsonObj: JSONObject?, out: MutableMap<String, String>) {
    if (jsonObj == null) return
    val keys = jsonObj.keys()
    while (keys.hasNext()) {
      val key = keys.next()
      val value = jsonObj.optString(key, "")
      putSanitizedHeader(out, key, value)
    }
  }

  private fun putSanitizedHeader(out: MutableMap<String, String>, rawKey: String, rawValue: String) {
    val key = rawKey.replace("\r", "").replace("\n", "").trim()
    val value = rawValue.replace("\r", "").replace("\n", "").trim()
    if (key.isEmpty() || value.isEmpty()) return
    if (FORBIDDEN_FORWARD_HEADERS.contains(key.lowercase())) return
    out[key] = value
  }

  private fun streamPriorityBucket(source: StreamSource): Int {
    val isHttps = source.url.startsWith("https://", ignoreCase = true)
    val isM3u8 = source.url.contains(".m3u8", ignoreCase = true)
    return when {
      source.isAutoHls && isHttps && isM3u8 -> 0
      source.isAutoHls && isHttps -> 1
      source.isAutoHls -> 2
      isM3u8 && isHttps -> 3
      isM3u8 -> 4
      isHttps -> 5
      else -> 6
    }
  }

  private fun extractResolutionScore(text: String): Int =
    when {
      text.contains("2160", true) || text.contains("4K", true) -> 2160
      text.contains("1080", true) || text.contains("FHD", true) -> 1080
      text.contains("720", true) -> 720
      text.contains("576", true) -> 576
      text.contains("480", true) -> 480
      text.contains("360", true) -> 360
      text.contains("240", true) -> 240
      else -> 500
    }

  private fun deriveQualityBadge(meta: String, url: String, isAutoHls: Boolean): String {
    if (isAutoHls) return "AUTO HLS"
    val resMatch =
      Regex("""\b(2160p|1440p|1080p|720p|576p|480p|360p|240p|4K|FHD|HD|SD)\b""", RegexOption.IGNORE_CASE)
        .find(meta)
    if (resMatch != null) return resMatch.value.uppercase()
    return when {
      url.contains(".m3u8", ignoreCase = true) -> "HLS"
      url.contains(".mpd", ignoreCase = true) -> "DASH"
      else -> "STREAM"
    }
  }

  private fun deriveStreamLabel(
    name: String,
    title: String,
    description: String,
    badge: String,
    isAutoHls: Boolean,
    ordinal: Int,
  ): String {
    val raw =
      listOf(title, name, description)
        .map { it.replace("\n", " · ").trim() }
        .firstOrNull { it.isNotBlank() }
    if (isAutoHls) {
      return if (raw != null && !raw.equals("auto", true) && !raw.equals("auto hls", true)) {
        "Auto HLS · ${raw.take(42)}"
      } else {
        "Auto HLS"
      }
    }
    return raw?.take(48) ?: "$badge Source $ordinal"
  }

  private fun parseCatalogDefinitions(catalogsJson: JSONArray): List<CatalogDef> {
    val result = mutableListOf<CatalogDef>()
    for (i in 0 until catalogsJson.length()) {
      val obj = catalogsJson.optJSONObject(i) ?: continue
      val type = obj.optString("type", "tv").ifBlank { "tv" }
      val id = obj.optString("id", "").trim()
      if (id.isEmpty()) continue
      val name = obj.optString("name", id).trim()

      val genres = mutableListOf<String>()
      val extraArray = obj.optJSONArray("extra")
      if (extraArray != null) {
        for (j in 0 until extraArray.length()) {
          val extraObj = extraArray.optJSONObject(j) ?: continue
          if (extraObj.optString("name").equals("genre", ignoreCase = true)) {
            val options = extraObj.optJSONArray("options")
            if (options != null) {
              for (k in 0 until options.length()) {
                val opt = options.optString(k, "").trim()
                if (opt.isNotEmpty() && !genres.contains(opt)) {
                  genres.add(opt)
                }
              }
            }
          }
        }
      }
      if (genres.isEmpty()) {
        val legacyGenres = obj.optJSONArray("genres")
        if (legacyGenres != null) {
          for (k in 0 until legacyGenres.length()) {
            val opt = legacyGenres.optString(k, "").trim()
            if (opt.isNotEmpty() && !genres.contains(opt)) {
              genres.add(opt)
            }
          }
        }
      }

      result.add(CatalogDef(type = type, id = id, name = name, genres = genres))
    }
    return result
  }

  private fun buildCatalogFetchTasks(baseUrl: String, catalogs: List<CatalogDef>): List<CatalogFetchTask> {
    val tasks = mutableListOf<CatalogFetchTask>()
    val singleCatalog = catalogs.size == 1

    for (cat in catalogs) {
      val encodedType = encodePathSegment(cat.type)
      val encodedId = encodePathSegment(cat.id)

      if (cat.genres.isNotEmpty()) {
        for (genre in cat.genres) {
          val bouquetLabel = if (singleCatalog) genre else "${cat.name} · $genre"
          val url = "$baseUrl/catalog/$encodedType/$encodedId/genre=${encodePathSegment(genre)}.json"
          tasks.add(CatalogFetchTask(url = url, origType = cat.type, bouquetName = bouquetLabel))
        }
      } else if (singleCatalog && cat.id.contains("JioTvPlus", ignoreCase = true)) {
        for (genre in FALLBACK_GENRES) {
          val url = "$baseUrl/catalog/$encodedType/$encodedId/genre=${encodePathSegment(genre)}.json"
          tasks.add(CatalogFetchTask(url = url, origType = cat.type, bouquetName = genre))
        }
      } else {
        val url = "$baseUrl/catalog/$encodedType/$encodedId.json"
        tasks.add(
          CatalogFetchTask(
            url = url,
            origType = cat.type,
            bouquetName = cat.name.ifBlank { cat.id },
          )
        )
      }
    }
    return tasks
  }

  private fun parseMetasArray(
    metas: JSONArray,
    fallbackType: String,
    bouquetName: String,
  ): List<RawChannelEntry> {
    val entries = mutableListOf<RawChannelEntry>()
    for (i in 0 until metas.length()) {
      val meta = metas.optJSONObject(i) ?: continue
      val id = meta.optString("id", "").trim()
      val name = meta.optString("name", "").trim()
      if (id.isEmpty() || name.isEmpty()) continue

      val origType = meta.optString("type", fallbackType).ifBlank { fallbackType }
      val logo =
        meta.optString("logo", "").ifBlank {
          meta.optString("poster", "").ifBlank { meta.optString("background", "") }
        }
      val description = meta.optString("description", "").takeIf { it.isNotBlank() }

      val channelBouquets = LinkedHashSet<String>()
      channelBouquets.add(bouquetName)
      val metaGenres = meta.optJSONArray("genres")
      if (metaGenres != null) {
        for (g in 0 until metaGenres.length()) {
          val genreName = metaGenres.optString(g, "").trim()
          if (genreName.isNotEmpty()) channelBouquets.add(genreName)
        }
      }

      entries.add(
        RawChannelEntry(
          id = id,
          origType = origType,
          name = name,
          logoUrl = logo.takeIf { it.isNotBlank() },
          bouquets = channelBouquets.toList(),
          description = description,
        )
      )
    }
    return entries
  }

  private fun fetchJsonString(url: String): String {
    val request =
      Request.Builder()
        .url(url)
        .header("User-Agent", DEFAULT_USER_AGENT)
        .header("Accept", "application/json, text/plain, */*")
        .build()
    client.newCall(request).execute().use { response ->
      if (!response.isSuccessful) {
        throw IOException("HTTP ${response.code} fetching $url")
      }
      return response.body?.string() ?: throw IOException("Empty response body from $url")
    }
  }

  private data class CatalogDef(
    val type: String,
    val id: String,
    val name: String,
    val genres: List<String>,
  )

  private data class CatalogFetchTask(
    val url: String,
    val origType: String,
    val bouquetName: String,
  )

  private class MutableRawChannel(
    val id: String,
    val origType: String,
    val name: String,
    var logoUrl: String?,
    val bouquets: LinkedHashSet<String>,
    val description: String?,
  )
}
