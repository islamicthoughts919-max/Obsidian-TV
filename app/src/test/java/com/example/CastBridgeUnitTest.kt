package com.example

import com.example.cast.CastCommand
import com.example.cast.CastPlayRequest
import com.example.cast.CastReceiverCallbacks
import com.example.cast.CastRemoteStatus
import com.example.cast.ObsidianCastServer
import com.example.data.model.ChannelQuality
import com.example.data.model.StreamSource
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CastBridgeUnitTest {

  @Test
  fun castServer_handlesStatusCastCommandAndSyncConfig() {
    var receivedCast: CastPlayRequest? = null
    var receivedCommand: CastCommand? = null
    var syncedManifest: String? = null

    val server =
      ObsidianCastServer(
        callbacks =
          object : CastReceiverCallbacks {
            override fun getCurrentStatus(): CastRemoteStatus =
              CastRemoteStatus(
                deviceName = "Living Room TV",
                isTv = true,
                channelId = "ch_101",
                channelNumber = 101,
                channelName = "Star Sports 1 HD",
                qualityLabel = "HD",
                resolution = "1080p",
                playbackStatus = "PLAYING",
                aspectRatioKey = "safe",
                hasPairedSibling = true,
                pairedSiblingIsSd = true,
                hasManifest = true,
              )

            override fun onIncomingCastPlay(request: CastPlayRequest) {
              receivedCast = request
            }

            override fun onIncomingCommand(command: CastCommand) {
              receivedCommand = command
            }

            override fun onIncomingSyncConfig(
              senderName: String,
              manifestUrl: String,
              streamProxy: String?,
            ) {
              syncedManifest = manifestUrl
            }
          }
      )

    val port = server.start()
    assertNotNull("Server should bind to a local port", port)
    val client = OkHttpClient()
    val jsonType = "application/json; charset=utf-8".toMediaType()

    try {
      // 1. GET /status
      client.newCall(Request.Builder().url("http://127.0.0.1:$port/status").get().build()).execute().use { resp ->
        assertEquals(200, resp.code)
        val status = CastRemoteStatus.fromJson(JSONObject(resp.body!!.string()))
        assertEquals("Living Room TV", status.deviceName)
        assertEquals(101, status.channelNumber)
        assertEquals("Star Sports 1 HD", status.channelName)
        assertEquals("safe", status.aspectRatioKey)
      }

      // 2. POST /cast
      val playPayload =
        CastPlayRequest(
          senderName = "Pixel 9",
          channelId = "ch_205",
          channelNumber = 205,
          channelName = "Sony Ten 1 HD",
          origType = "tv",
          logoUrl = null,
          bouquet = "Sports",
          language = "English",
          quality = ChannelQuality.HD,
          streamSources =
            listOf(
              StreamSource(
                url = "https://example.com/live/master.m3u8",
                label = "Auto HLS",
                qualityBadge = "Auto HLS",
                isAutoHls = true,
                requestHeaders = mapOf("User-Agent" to "ObsidianTV"),
              )
            ),
          manifestUrl = "https://example.com/manifest.json",
        )
      val castReq =
        Request.Builder()
          .url("http://127.0.0.1:$port/cast")
          .post(playPayload.toJson().toString().toRequestBody(jsonType))
          .build()
      client.newCall(castReq).execute().use { resp ->
        assertEquals(200, resp.code)
      }
      assertEquals("Sony Ten 1 HD", receivedCast?.channelName)
      assertEquals(1, receivedCast?.streamSources?.size)
      assertEquals("ObsidianTV", receivedCast?.streamSources?.first()?.requestHeaders?.get("User-Agent"))

      // 3. POST /command
      val cmdReq =
        Request.Builder()
          .url("http://127.0.0.1:$port/command")
          .post(JSONObject().put("command", CastCommand.CYCLE_ASPECT.wireValue).toString().toRequestBody(jsonType))
          .build()
      client.newCall(cmdReq).execute().use { resp ->
        assertEquals(200, resp.code)
      }
      assertEquals(CastCommand.CYCLE_ASPECT, receivedCommand)

      // 4. POST /sync-config
      val syncReq =
        Request.Builder()
          .url("http://127.0.0.1:$port/sync-config")
          .post(
            JSONObject()
              .put("senderName", "Pixel 9")
              .put("manifestUrl", "https://example.com/addon/manifest.json")
              .toString()
              .toRequestBody(jsonType)
          )
          .build()
      client.newCall(syncReq).execute().use { resp ->
        assertEquals(200, resp.code)
      }
      assertTrue(syncedManifest == "https://example.com/addon/manifest.json")
    } finally {
      server.stop()
    }
  }
}
