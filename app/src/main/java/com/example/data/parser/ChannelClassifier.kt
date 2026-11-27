package com.example.data.parser

import com.example.data.model.Channel
import com.example.data.model.ChannelQuality

data class RawChannelEntry(
  val id: String,
  val origType: String,
  val name: String,
  val logoUrl: String?,
  val bouquets: List<String>,
  val description: String? = null,
)

object ChannelClassifier {

  val SUPPORTED_LANGUAGES: List<String> =
    listOf(
      "Hindi",
      "English",
      "Telugu",
      "Tamil",
      "Gujarati",
      "Bengali",
      "Kannada",
      "Punjabi",
      "Malayalam",
      "Marathi",
      "Odia",
      "Assamese",
      "Bhojpuri",
      "Urdu",
    )

  private val hdPattern = Regex("""(?:\b(?:HD|FHD|UHD|4K)\b|HD\+)""", RegexOption.IGNORE_CASE)
  private val dummyTestPattern = Regex("""(?:plus\s*test|\btest\d*\b)""", RegexOption.IGNORE_CASE)
  private val qualityStripPattern =
    Regex("""(?:\b(?:HD|FHD|UHD|4K|SD)\b|HD\+)""", RegexOption.IGNORE_CASE)
  private val punctuationPattern = Regex("""[^\p{L}\p{N}\s]+""")
  private val multiSpacePattern = Regex("""\s+""")

  fun detectQuality(name: String): ChannelQuality =
    if (hdPattern.containsMatchIn(name)) ChannelQuality.HD else ChannelQuality.SD

  fun isDummyTestChannel(name: String, id: String = ""): Boolean =
    dummyTestPattern.containsMatchIn(name) || dummyTestPattern.containsMatchIn(id)

  fun normalizeForPairing(name: String): String {
    val withoutQuality = qualityStripPattern.replace(name, " ")
    val withoutPunct = punctuationPattern.replace(withoutQuality, " ")
    return multiSpacePattern.replace(withoutPunct.trim(), " ").lowercase()
  }

  fun detectLanguage(name: String, bouquets: List<String> = emptyList(), description: String? = null): String {
    val n = name.lowercase()
    val combined =
      buildString {
        append(n)
        if (!description.isNullOrBlank()) {
          append(' ')
          append(description.lowercase())
        }
      }

    // 1. Explicit language names or unambiguous regional tokens
    when {
      containsAny(n, "telugu", "tollywood") -> return "Telugu"
      containsAny(n, "tamil", "tamizh", "kollywood") -> return "Tamil"
      containsAny(n, "malayalam", "malayala", "kerala", "cochin", "kochi") -> return "Malayalam"
      containsAny(n, "kannada", "karnataka", "bengaluru", "sandalwood") -> return "Kannada"
      containsAny(n, "bengali", "bangla", "kolkata", "calcutta") -> return "Bengali"
      containsAny(n, "marathi", "maharashtra", "sahyadri", "mumbaiya") -> return "Marathi"
      containsAny(n, "gujarati", "gujarat", "girnar", "ahmedabad") -> return "Gujarati"
      containsAny(n, "punjabi", "punjab", "jalandhar", "gurbani", "sikh", "sangat") -> return "Punjabi"
      containsAny(n, "odia", "oriya", "odisha", "kalinga", "utkal") -> return "Odia"
      containsAny(n, "assamese", "assam", "guwahati", "northeast", "north east") -> return "Assamese"
      containsAny(n, "bhojpuri", "bhojpur", "biskope", "filamchi") -> return "Bhojpuri"
      containsAny(n, "urdu", "kashir", "gulistan", "salaam", "tehzeeb", "munsif") -> return "Urdu"
      containsAny(n, "hindi", "hindustan", "bharat") -> return "Hindi"
      containsAny(n, "english") -> return "English"
    }

    // 2. Well-known regional broadcast network & channel heuristics
    when {
      // Telugu networks
      containsAny(
        n,
        "star maa",
        "maa tv",
        "maa gold",
        "maa movies",
        "maa music",
        "gemini",
        "etv ",
        "etv plus",
        "etv cinema",
        "etv abhiruchi",
        "etv life",
        "etv andhra",
        "etv telangana",
        "tv9 tel",
        "ntv",
        "sakshi",
        "abn andhra",
        "v6 news",
        "t news",
        "hmtv",
        "10tv",
        "tv5 news",
        "mahaa news",
        "svbc",
        "bhakti tv",
        "saptagiri",
        "yadagiri",
        "vanitha tv",
        "raj news tel",
        "kushi tv",
        "zee cinemalu",
        "zee tel",
      ) -> return "Telugu"

      // Tamil networks
      containsAny(
        n,
        "sun tv",
        "sun music",
        "sun news",
        "sun life",
        "ktv",
        "adithya",
        "chutti",
        "star vijay",
        "vijay tv",
        "vijay super",
        "vijay takkar",
        "vijay music",
        "polimer",
        "kalaignar",
        "isaiaruvi",
        "sirippoli",
        "seithigal",
        "jaya tv",
        "jaya max",
        "jaya plus",
        "j movie",
        "puthiya thalaimurai",
        "thanthi",
        "news7",
        "sathiyam",
        "makkal",
        "vasanth",
        "captain tv",
        "vendhar",
        "mega tv",
        "raj tv",
        "raj musix",
        "raj digital",
        "podhigai",
        "colors tam",
        "zee thirai",
        "zee tam",
        "sri sankara",
      ) -> return "Tamil"

      // Malayalam networks
      containsAny(
        n,
        "asianet",
        "mazhavil",
        "manorama",
        "flowers tv",
        "surya tv",
        "surya movies",
        "surya music",
        "surya comedy",
        "kochu tv",
        "kairali",
        "amrita tv",
        "mathrubhumi",
        "mediaone",
        "media one",
        "reporter tv",
        "24 news",
        "janam tv",
        "jeevan tv",
        "kaumudy",
        "safari tv",
        "shalom",
        "goodness",
        "harvest tv",
        "kappa tv",
        "dd malayalam",
        "zee keralam",
      ) -> return "Malayalam"

      // Kannada networks
      containsAny(
        n,
        "star suvarna",
        "suvarna",
        "udaya",
        "chintu tv",
        "public tv",
        "public movies",
        "public music",
        "kasthuri",
        "raj music kan",
        "siri kannada",
        "digvijay",
        "power tv",
        "prajaa",
        "dd chandana",
        "colors kan",
        "colors super",
        "zee kan",
        "zee picchar",
        "tv9 kan",
        "news18 kan",
      ) -> return "Kannada"

      // Bengali networks
      containsAny(
        n,
        "star jalsha",
        "jalsha",
        "abp ananda",
        "aakash aath",
        "akash aath",
        "sangeet bangla",
        "dhoom music",
        "rupashi",
        "rongeen",
        "calcutta news",
        "cn tv",
        "r plus",
        "tv9 ban",
        "news18 ban",
        "24 ghanta",
        "zee 24 ghanta",
        "sony aath",
        "enterr10 bangla",
        "sun bangla",
        "colors ban",
        "zee ban",
        "dd bangla",
        "ctvn",
      ) -> return "Bengali"

      // Marathi networks
      containsAny(
        n,
        "star pravah",
        "pravah picture",
        "abp majha",
        "zee talkies",
        "zee yuva",
        "zee 24 taas",
        "zee chitramandir",
        "saam tv",
        "lokshahi",
        "jai maharashtra",
        "fakt marathi",
        "sangeet marathi",
        "maiboli",
        "shemaroo marathibana",
        "sony marathi",
        "sun marathi",
        "colors mar",
        "zee mar",
        "tv9 mar",
        "news18 lokmat",
      ) -> return "Marathi"

      // Gujarati networks
      containsAny(
        n,
        "sandesh news",
        "vtv guj",
        "gstv",
        "abp asmita",
        "mantavya",
        "zee 24 kalak",
        "cnbc bajaar",
        "colors guj",
        "tv9 guj",
        "news18 guj",
        "dd girnar",
        "lakshya",
      ) -> return "Gujarati"

      // Punjabi networks
      containsAny(
        n,
        "ptc ",
        "ptc punjabi",
        "ptc chak de",
        "ptc news",
        "ptc music",
        "ptc simran",
        "pitaara",
        "mh one",
        "mh1",
        "chardikla",
        "balle balle",
        "tashan",
        "9x tashan",
        "josh",
        "living india",
        "hamdard",
        "primetv",
        "dd punjabi",
        "zee pun",
      ) -> return "Punjabi"

      // Odia networks
      containsAny(
        n,
        "tarang",
        "alankar",
        "prarthana",
        "otv",
        "kanak news",
        "prameya",
        "news7 odia",
        "argus",
        "nandighosha",
        "sidharth",
        "zee sarthak",
        "colors odia",
        "dd odia",
        "mbc tv",
        "kamyab",
      ) -> return "Odia"

      // Assamese networks
      containsAny(
        n,
        "prag news",
        "dy365",
        "dy 365",
        "news live",
        "pratidin time",
        "jonack",
        "rengoni",
        "ramdhenu",
        "rang tv",
        "indradhanu",
        "assam talks",
        "nk tv",
        "dd assam",
      ) -> return "Assamese"

      // Bhojpuri networks
      containsAny(
        n,
        "b4u bhojpuri",
        "zee ganga",
        "big ganga",
        "dishum",
        "sangeet bhojpuri",
        "dabangg",
        "oscar movies bhojpuri",
        "dhamaka movies",
      ) -> return "Bhojpuri"

      // Urdu networks
      containsAny(
        n,
        "dd urdu",
        "etv urdu",
        "zee salaam",
        "alemi samay",
        "4tv news",
        "channel win",
        "peace tv urdu",
      ) -> return "Urdu"

      // English networks (international news, English movies, sports, infotainment, kids)
      containsAny(
        n,
        "cnn",
        "bbc",
        "cnbc tv18",
        "cnbc-tv18",
        "bloomberg",
        "al jazeera",
        "dw ",
        "france 24",
        "rt ",
        "nhk",
        "wion",
        "republic tv",
        "republic world",
        "times now",
        "mirror now",
        "et now",
        "ndtv 24x7",
        "ndtv profit",
        "india today",
        "india ahead",
        "newsx",
        "hbo",
        "star movies",
        "movies now",
        "mnx",
        "mn+",
        "romedy now",
        "sony pix",
        "warner",
        "wb ",
        "&flix",
        "&prive",
        "star world",
        "colors infinity",
        "comedy central",
        "axn",
        "zee cafe",
        "vh1",
        "mtv beats int",
        "discovery science",
        "discovery turbo",
        "tlc",
        "fox life",
        "national geographic",
        "nat geo",
        "animal planet",
        "history tv18",
        "sony bbc earth",
        "travelxp",
        "travel xp",
        "eurosport",
        "star sports select",
        "star sports 1",
        "star sports 2",
        "star sports 3",
        "sony sports ten 1",
        "sony sports ten 2",
        "sony sports ten 5",
        "sony ten 1",
        "sony ten 2",
        "sony ten 5",
        "sports18 1",
        "sports 18",
        "dd sports",
        "dd india",
        "fashion tv",
        "ftv",
        "foodxp",
        "food food",
        "jimjam",
        "baby tv",
        "cbeebies",
        "boomerang",
        "disney international",
        "nick jr",
      ) && !containsAny(n, "hindi", "tamil", "telugu", "kannada", "malayalam", "bengali", "marathi") ->
        return "English"

      // Hindi networks
      containsAny(
        n,
        "star plus",
        "star bharat",
        "star gold",
        "star utsav",
        "colors",
        "rishtey",
        "cineplex",
        "sony sab",
        "sony max",
        "sony pal",
        "sony wah",
        "sony yay",
        "sony entertainment",
        "set ",
        "set hd",
        "set max",
        "zee tv",
        "zee cinema",
        "zee anmol",
        "zee action",
        "zee classic",
        "zee bollywood",
        "zee news",
        "zee business",
        "zee hindustan",
        "&tv",
        "& tv",
        "&pictures",
        "&xplor",
        "aaj tak",
        "abp news",
        "india tv",
        "news18 india",
        "news 24",
        "news nation",
        "ndtv india",
        "cnbc awaaz",
        "good news today",
        "tv9 bharatvarsh",
        "bharat samachar",
        "dd national",
        "dd news",
        "dd bharati",
        "dd kisan",
        "sansad tv",
        "dangal",
        "shemaroo",
        "b4u",
        "9xm",
        "9x jalwa",
        "mastiii",
        "zing",
        "zoom",
        "mtv",
        "bindass",
        "utv",
        "goldmines",
        "manoranjan",
        "enterr10",
        "big magic",
        "epic",
        "sanskar",
        "aastha",
        "satsang",
        "bhakti",
        "shraddha",
        "sadhn",
        "ishwar",
        "divya",
        "peace of mind",
        "arihant",
        "paras",
        "jinvaani",
        "pogo",
        "hungama",
        "cartoon network",
        "nick",
        "sonic",
        "disney",
        "gubbare",
        "discovery kids",
        "star sports 1 hindi",
        "sony ten 3",
        "sony sports ten 3",
        "sports18 khel",
        "naaptol",
        "shop",
        "ezmall",
      ) -> return "Hindi"
    }

    // 3. Description fallback check
    for (lang in SUPPORTED_LANGUAGES) {
      if (combined.contains(lang.lowercase())) return lang
    }

    // 4. Bouquet-aware smart default (Indian IPTV manifest defaults mainly to Hindi or English)
    val bLower = bouquets.joinToString(" ").lowercase()
    return when {
      containsAny(bLower, "business", "infotainment", "lifestyle", "educational") &&
        !containsAny(n, "samachar", "khabar", "aaj", "bharat", "desh", "gyan") -> "English"
      else -> "Hindi"
    }
  }

  /**
   * Takes raw deduplicated channel entries, classifies HD/SD & language, links HD <-> SD siblings,
   * sorts HD-first then SD (alphabetically within each tier), and assigns sequential Set-Top Box
   * channel numbers starting at 101.
   */
  fun processChannels(rawEntries: List<RawChannelEntry>): List<Channel> {
    if (rawEntries.isEmpty()) return emptyList()

    val classified =
      rawEntries.map { raw ->
        val quality = detectQuality(raw.name)
        val normalized = normalizeForPairing(raw.name)
        val language = detectLanguage(raw.name, raw.bouquets, raw.description)
        val dummy = isDummyTestChannel(raw.name, raw.id)
        Channel(
          id = raw.id,
          origType = raw.origType,
          channelNumber = 0,
          name = raw.name.trim(),
          logoUrl = raw.logoUrl?.takeIf { it.isNotBlank() },
          bouquets = raw.bouquets.ifEmpty { listOf("General") },
          language = language,
          quality = quality,
          normalizedName = normalized,
          pairedChannelId = null,
          isDummyTest = dummy,
        )
      }

    // Pair HD <-> SD siblings sharing the same normalized channel name
    val byNormalized = classified.groupBy { it.normalizedName }
    val pairMap = mutableMapOf<String, String>()

    byNormalized.forEach { (norm, group) ->
      if (norm.isBlank() || group.size < 2) return@forEach
      val hdCandidates = group.filter { it.quality == ChannelQuality.HD }
      val sdCandidates = group.filter { it.quality == ChannelQuality.SD }
      if (hdCandidates.isEmpty() || sdCandidates.isEmpty()) return@forEach

      for (hd in hdCandidates) {
        val bestSd =
          sdCandidates.firstOrNull { it.language == hd.language && !it.isDummyTest }
            ?: sdCandidates.firstOrNull { !it.isDummyTest }
            ?: sdCandidates.first()
        pairMap[hd.id] = bestSd.id
        if (!pairMap.containsKey(bestSd.id)) {
          pairMap[bestSd.id] = hd.id
        }
      }
      for (sd in sdCandidates) {
        if (!pairMap.containsKey(sd.id)) {
          val bestHd =
            hdCandidates.firstOrNull { it.language == sd.language && !it.isDummyTest }
              ?: hdCandidates.firstOrNull { !it.isDummyTest }
              ?: hdCandidates.first()
          pairMap[sd.id] = bestHd.id
        }
      }
    }

    // Default HD-First Order: HD channels first, followed by SD channels, then alphabetical by name
    val sorted =
      classified
        .map { ch -> ch.copy(pairedChannelId = pairMap[ch.id]) }
        .sortedWith(
          compareBy<Channel>(
            { it.isDummyTest }, // Push dummy test channels to the very end
            { if (it.quality == ChannelQuality.HD) 0 else 1 }, // HD strictly before SD
            { it.name.lowercase() },
          )
        )

    // Assign sequential Set-Top Box channel numbers starting at 101
    return sorted.mapIndexed { index, channel -> channel.copy(channelNumber = 101 + index) }
  }

  private fun containsAny(text: String, vararg tokens: String): Boolean {
    return tokens.any { rawToken ->
      val token = rawToken.trim()
      if (token.isEmpty()) return@any false
      var startIndex = 0
      while (true) {
        val idx = text.indexOf(token, startIndex)
        if (idx < 0) return@any false
        val startOk = idx == 0 || !text[idx - 1].isLetterOrDigit()
        val endIdx = idx + token.length
        val endOk = endIdx == text.length || !text[endIdx].isLetterOrDigit()
        if (startOk && endOk) return@any true
        startIndex = idx + 1
      }
      @Suppress("UNREACHABLE_CODE")
      false
    }
  }
}
