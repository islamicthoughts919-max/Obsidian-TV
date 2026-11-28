package com.example.cast

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.nio.charset.StandardCharsets

interface CastReceiverCallbacks {
  fun getCurrentStatus(): CastRemoteStatus
  fun onIncomingCastPlay(request: CastPlayRequest)
  fun onIncomingCommand(command: CastCommand)
  fun onIncomingSyncConfig(senderName: String, manifestUrl: String, streamProxy: String?)
}

/**
 * Lightweight, zero-dependency local LAN HTTP/1.1 receiver for Obsidian Cast Bridge.
 * Runs exclusively on the local Wi-Fi network so a mobile phone can hand off live stream URLs
 * and remote-control commands directly to the Android TV player.
 */
class ObsidianCastServer(
  private val callbacks: CastReceiverCallbacks,
) {
  companion object {
    const val DEFAULT_PORT = 47821
    private const val MAX_BODY_BYTES = 64 * 1024
    private const val SOCKET_TIMEOUT_MS = 4_000
  }

  private var serverSocket: ServerSocket? = null
  private var serverScope: CoroutineScope? = null
  private var acceptJob: Job? = null

  @Volatile
  var boundPort: Int = 0
    private set

  val isRunning: Boolean
    get() = serverSocket?.isClosed == false && boundPort > 0

  fun start(): Int? {
    if (isRunning) return boundPort
    val socket =
      runCatching {
        ServerSocket().apply {
          reuseAddress = true
          bind(InetSocketAddress(DEFAULT_PORT))
        }
      }.getOrElse {
        runCatching {
          ServerSocket().apply {
            reuseAddress = true
            bind(InetSocketAddress(0))
          }
        }.getOrNull()
      } ?: return null

    serverSocket = socket
    boundPort = socket.localPort
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    serverScope = scope

    acceptJob =
      scope.launch {
        while (isActive && !socket.isClosed) {
          val client = runCatching { socket.accept() }.getOrNull() ?: break
          launch { handleClient(client) }
        }
      }

    return boundPort
  }

  fun stop() {
    acceptJob?.cancel()
    acceptJob = null
    runCatching { serverSocket?.close() }
    serverSocket = null
    boundPort = 0
    serverScope?.cancel()
    serverScope = null
  }

  private fun handleClient(socket: Socket) {
    socket.use { client ->
      runCatching {
        client.soTimeout = SOCKET_TIMEOUT_MS
        val input = BufferedInputStream(client.getInputStream())
        val output = client.getOutputStream()

        val requestLine = readLine(input) ?: return
        val parts = requestLine.split(" ")
        if (parts.size < 2) {
          writeJsonResponse(output, 400, """{"ok":false,"error":"bad_request"}""")
          return
        }

        val method = parts[0].uppercase()
        val path = parts[1].substringBefore("?")

        var contentLength = 0
        while (true) {
          val headerLine = readLine(input) ?: break
          if (headerLine.isEmpty()) break
          val colon = headerLine.indexOf(':')
          if (colon > 0) {
            val name = headerLine.substring(0, colon).trim()
            val value = headerLine.substring(colon + 1).trim()
            if (name.equals("Content-Length", ignoreCase = true)) {
              contentLength = value.toIntOrNull()?.coerceIn(0, MAX_BODY_BYTES) ?: 0
            }
          }
        }

        val bodyText =
          if (contentLength > 0) {
            val buf = ByteArray(contentLength)
            var totalRead = 0
            while (totalRead < contentLength) {
              val n = input.read(buf, totalRead, contentLength - totalRead)
              if (n <= 0) break
              totalRead += n
            }
            String(buf, 0, totalRead, StandardCharsets.UTF_8)
          } else {
            ""
          }

        when {
          method == "GET" && (path == "/status" || path == "/ping") -> {
            val statusJson = callbacks.getCurrentStatus().toJson().apply { put("ok", true) }
            writeJsonResponse(output, 200, statusJson.toString())
          }

          method == "POST" && path == "/cast" -> {
            val json = runCatching { JSONObject(bodyText) }.getOrNull()
            val castReq = json?.let { CastPlayRequest.fromJson(it) }
            if (castReq == null) {
              writeJsonResponse(output, 400, """{"ok":false,"error":"invalid_cast_payload"}""")
            } else {
              callbacks.onIncomingCastPlay(castReq)
              writeJsonResponse(output, 200, """{"ok":true}""")
            }
          }

          method == "POST" && path == "/command" -> {
            val json = runCatching { JSONObject(bodyText) }.getOrNull()
            val cmd = CastCommand.fromWire(json?.optString("command"))
            if (cmd == null) {
              writeJsonResponse(output, 400, """{"ok":false,"error":"unknown_command"}""")
            } else {
              callbacks.onIncomingCommand(cmd)
              writeJsonResponse(output, 200, """{"ok":true}""")
            }
          }

          method == "POST" && path == "/sync-config" -> {
            val json = runCatching { JSONObject(bodyText) }.getOrNull()
            val manifestUrl = json?.optString("manifestUrl", "")?.trim().orEmpty()
            val senderName = json?.optString("senderName", "Mobile")?.ifBlank { "Mobile" } ?: "Mobile"
            val proxy = json?.optString("streamProxy", "")?.trim()?.ifBlank { null }
            if (
              !manifestUrl.startsWith("http://", ignoreCase = true) &&
                !manifestUrl.startsWith("https://", ignoreCase = true)
            ) {
              writeJsonResponse(output, 400, """{"ok":false,"error":"invalid_manifest_url"}""")
            } else {
              callbacks.onIncomingSyncConfig(senderName, manifestUrl, proxy)
              writeJsonResponse(output, 200, """{"ok":true}""")
            }
          }

          else -> {
            writeJsonResponse(output, 404, """{"ok":false,"error":"not_found"}""")
          }
        }
      }
    }
  }

  private fun readLine(input: BufferedInputStream): String? {
    val sb = StringBuilder()
    while (sb.length < 4096) {
      val b = input.read()
      if (b == -1) return if (sb.isEmpty()) null else sb.toString()
      if (b == '\n'.code) break
      if (b != '\r'.code) sb.append(b.toChar())
    }
    return sb.toString()
  }

  private fun writeJsonResponse(output: OutputStream, statusCode: Int, jsonBody: String) {
    val bodyBytes = jsonBody.toByteArray(StandardCharsets.UTF_8)
    val reason =
      when (statusCode) {
        200 -> "OK"
        400 -> "Bad Request"
        404 -> "Not Found"
        else -> "Error"
      }
    val headers =
      buildString {
        append("HTTP/1.1 $statusCode $reason\r\n")
        append("Content-Type: application/json; charset=utf-8\r\n")
        append("Content-Length: ${bodyBytes.size}\r\n")
        append("Connection: close\r\n")
        append("\r\n")
      }
    output.write(headers.toByteArray(StandardCharsets.US_ASCII))
    output.write(bodyBytes)
    output.flush()
  }

  fun resolveLocalLanIpv4(): String? {
    val candidates = mutableListOf<Pair<Int, String>>()
    runCatching {
      val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
      while (interfaces.hasMoreElements()) {
        val iface = interfaces.nextElement()
        if (!iface.isUp || iface.isLoopback || iface.isVirtual) continue
        val name = iface.name.lowercase()
        val addresses = iface.inetAddresses
        while (addresses.hasMoreElements()) {
          val addr = addresses.nextElement()
          if (addr is Inet4Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress) {
            val ip = addr.hostAddress ?: continue
            val priority =
              when {
                name.startsWith("wlan") || name.startsWith("eth") -> 0
                ip.startsWith("192.168.") || ip.startsWith("10.") -> 1
                else -> 2
              }
            candidates.add(priority to ip)
          }
        }
      }
    }
    return candidates.minByOrNull { it.first }?.second
  }
}
