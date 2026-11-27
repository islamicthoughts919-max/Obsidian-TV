package com.example

import com.example.data.model.ChannelQuality
import com.example.data.parser.ChannelClassifier
import com.example.data.parser.RawChannelEntry
import com.example.data.repository.StremioIptvRepository
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class IptvParserUnitTest {

  @Test
  fun `classifier sorts HD first assigns 101 plus numbers pairs HD and SD and marks dummy tests`() {
    val raw =
      listOf(
        RawChannelEntry("ch_star_sd", "tv", "Star Plus", null, listOf("Entertainment")),
        RawChannelEntry("ch_test", "tv", "Plus Test 1", null, listOf("Entertainment")),
        RawChannelEntry("ch_colors_hd", "tv", "Colors HD", null, listOf("Entertainment")),
        RawChannelEntry("ch_colors_sd", "tv", "Colors", null, listOf("Entertainment")),
        RawChannelEntry("ch_star_hd", "tv", "Star Plus HD", null, listOf("Entertainment")),
        RawChannelEntry("ch_maa_hd", "tv", "Star Maa HD+", null, listOf("Entertainment")),
      )

    val processed = ChannelClassifier.processChannels(raw)

    // HD channels first (alphabetical: Colors HD, Star Maa HD+, Star Plus HD), then SD, then dummy test
    assertEquals("Colors HD", processed[0].name)
    assertEquals(101, processed[0].channelNumber)
    assertEquals(ChannelQuality.HD, processed[0].quality)

    assertEquals("Star Maa HD+", processed[1].name)
    assertEquals(102, processed[1].channelNumber)
    assertEquals("Telugu", processed[1].language)

    assertEquals("Star Plus HD", processed[2].name)
    assertEquals(103, processed[2].channelNumber)
    assertEquals("Hindi", processed[2].language)

    // Paired HD <-> SD siblings
    assertEquals("ch_colors_sd", processed[0].pairedChannelId)
    assertEquals("ch_star_sd", processed[2].pairedChannelId)

    val colorsSd = processed.first { it.id == "ch_colors_sd" }
    assertEquals("ch_colors_hd", colorsSd.pairedChannelId)
    assertEquals(ChannelQuality.SD, colorsSd.quality)

    // Dummy test pushed to end and flagged
    val dummy = processed.last()
    assertTrue(dummy.isDummyTest)
    assertFalse(processed[0].isDummyTest)
  }

  @Test
  fun `stream ranker skips externalUrl only items puts Auto HLS at index 0 and extracts proxy headers`() {
    val streams =
      JSONArray().apply {
        put(JSONObject().put("name", "Donate").put("externalUrl", "https://example.com/donate"))
        put(
          JSONObject()
            .put("name", "720p Direct")
            .put("url", "http://stream.example.com/720p.ts")
        )
        put(
          JSONObject()
            .put("name", "Auto HLS")
            .put("title", "Adaptive HLS")
            .put("url", "https://stream.example.com/master.m3u8")
            .put(
              "behaviorHints",
              JSONObject().put(
                "proxyHeaders",
                JSONObject().put(
                  "request",
                  JSONObject()
                    .put("User-Agent", "CustomIPTVAgent/1.0")
                    .put("Referer", "https://origin.example.com/"),
                ),
              ),
            )
        )
      }

    val repo = StremioIptvRepository()
    val ranked = repo.parseAndRankStreams(streams)

    assertEquals(2, ranked.size)
    assertTrue(ranked[0].isAutoHls)
    assertEquals("https://stream.example.com/master.m3u8", ranked[0].url)
    assertEquals("CustomIPTVAgent/1.0", ranked[0].requestHeaders["User-Agent"])
    assertEquals("https://origin.example.com/", ranked[0].requestHeaders["Referer"])
    assertNotNull(ranked[1])
  }
}
