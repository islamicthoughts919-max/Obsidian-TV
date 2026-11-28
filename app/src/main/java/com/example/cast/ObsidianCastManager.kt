package com.example.cast

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Manages mDNS/NSD discovery, TV Receiver registration, and HTTP cast bridge requests
 * between Mobile Obsidian TV and Android TV Obsidian TV over local Wi-Fi.
 */
class ObsidianCastManager(
  context: Context,
  callbacks: CastReceiverCallbacks,
) {
  companion object {
    const val SERVICE_TYPE = "_obsidiantv._tcp."
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    fun isRunningOnTv(context: Context): Boolean {
      val uiMode =
        (context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager)?.currentModeType
      if (uiMode == Configuration.UI_MODE_TYPE_TELEVISION) return true
      val pm = context.packageManager
      return pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK) ||
        pm.hasSystemFeature(PackageManager.FEATURE_TELEVISION)
    }

    fun buildFriendlyDeviceName(isTv: Boolean): String {
      val model = Build.MODEL?.trim().orEmpty()
      val manufacturer = Build.MANUFACTURER?.trim().orEmpty()
      val base =
        when {
          model.isBlank() -> if (isTv) "Android TV" else "Android Phone"
          manufacturer.isNotBlank() && !model.startsWith(manufacturer, ignoreCase = true) ->
            "${manufacturer.replaceFirstChar { it.uppercase() }} $model"
          else -> model
        }
      return if (isTv && !base.contains("TV", ignoreCase = true)) "$base TV" else base
    }
  }

  private val appContext = context.applicationContext
  val isTvDevice: Boolean = isRunningOnTv(appContext)
  val localDeviceName: String = buildFriendlyDeviceName(isTvDevice)

  private val nsdManager: NsdManager? =
    runCatching { appContext.getSystemService(Context.NSD_SERVICE) as? NsdManager }.getOrNull()
  private val wifiManager: WifiManager? =
    runCatching { appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager }.getOrNull()
  private var multicastLock: WifiManager.MulticastLock? = null

  private val server = ObsidianCastServer(callbacks)
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private val httpClient: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(4, TimeUnit.SECONDS)
      .readTimeout(6, TimeUnit.SECONDS)
      .writeTimeout(6, TimeUnit.SECONDS)
      .build()

  private var registrationListener: NsdManager.RegistrationListener? = null
  private var registeredServiceName: String? = null
  private var discoveryListener: NsdManager.DiscoveryListener? = null
  private val resolveQueue = ConcurrentLinkedQueue<NsdServiceInfo>()
  private val isResolving = AtomicBoolean(false)

  private val _isReceiverRunning = MutableStateFlow(false)
  val isReceiverRunning: StateFlow<Boolean> = _isReceiverRunning.asStateFlow()

  private val _localReceiverAddress = MutableStateFlow<String?>(null)
  val localReceiverAddress: StateFlow<String?> = _localReceiverAddress.asStateFlow()

  private val _isScanning = MutableStateFlow(false)
  val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

  private val _discoveredDevices = MutableStateFlow<List<CastDevice>>(emptyList())
  val discoveredDevices: StateFlow<List<CastDevice>> = _discoveredDevices.asStateFlow()

  fun startReceiver(): Boolean {
    val port = server.start() ?: return false
    val localIp = server.resolveLocalLanIpv4()
    _isReceiverRunning.value = true
    _localReceiverAddress.value = if (localIp != null) "$localIp:$port" else "Port $port"
    registerNsdService(port)
    return true
  }

  fun stopReceiver() {
    unregisterNsdService()
    server.stop()
    _isReceiverRunning.value = false
    _localReceiverAddress.value = null
  }

  fun refreshLocalReceiverAddress() {
    if (server.isRunning) {
      val ip = server.resolveLocalLanIpv4()
      _localReceiverAddress.value =
        if (ip != null) "$ip:${server.boundPort}" else "Port ${server.boundPort}"
    }
  }

  fun startDiscovery() {
    stopDiscovery()
    val manager = nsdManager ?: return
    acquireMulticastLock()
    _isScanning.value = true

    val listener =
      object : NsdManager.DiscoveryListener {
        override fun onStartDiscoveryFailed(serviceType: String?, errorCode: Int) {
          _isScanning.value = false
        }

        override fun onStopDiscoveryFailed(serviceType: String?, errorCode: Int) {
          _isScanning.value = false
        }

        override fun onDiscoveryStarted(serviceType: String?) {
          _isScanning.value = true
        }

        override fun onDiscoveryStopped(serviceType: String?) {
          _isScanning.value = false
        }

        override fun onServiceFound(serviceInfo: NsdServiceInfo) {
          val svcName = serviceInfo.serviceName ?: return
          if (svcName == registeredServiceName) return
          resolveQueue.add(serviceInfo)
          drainResolveQueue()
        }

        override fun onServiceLost(serviceInfo: NsdServiceInfo) {
          val lostName = serviceInfo.serviceName ?: return
          _discoveredDevices.update { list -> list.filterNot { it.id == lostName } }
        }
      }

    discoveryListener = listener
    runCatching {
      manager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
    }.onFailure {
      discoveryListener = null
      _isScanning.value = false
    }
  }

  fun stopDiscovery() {
    val listener = discoveryListener
    discoveryListener = null
    if (listener != null) {
      runCatching { nsdManager?.stopServiceDiscovery(listener) }
    }
    resolveQueue.clear()
    isResolving.set(false)
    _isScanning.value = false
    releaseMulticastLock()
  }

  @Suppress("DEPRECATION")
  private fun drainResolveQueue() {
    val manager = nsdManager ?: return
    if (!isResolving.compareAndSet(false, true)) return

    val next = resolveQueue.poll()
    if (next == null) {
      isResolving.set(false)
      return
    }

    runCatching {
      manager.resolveService(
        next,
        object : NsdManager.ResolveListener {
          override fun onResolveFailed(serviceInfo: NsdServiceInfo?, errorCode: Int) {
            isResolving.set(false)
            drainResolveQueue()
          }

          override fun onServiceResolved(resolved: NsdServiceInfo) {
            val host = resolved.host?.hostAddress
            val port = resolved.port
            val serviceName = resolved.serviceName ?: "Obsidian TV"
            isResolving.set(false)

            if (!host.isNullOrBlank() && port > 0 && !isSelfEndpoint(host, port)) {
              scope.launch {
                val probed = probeDevice(host, port).getOrNull()
                val device =
                  probed?.copy(id = serviceName)
                    ?: CastDevice(
                      id = serviceName,
                      name = serviceName.removePrefix("ObsidianTV-").ifBlank { "Obsidian TV" },
                      host = host,
                      port = port,
                      isTv = true,
                    )
                upsertDiscoveredDevice(device)
              }
            }
            drainResolveQueue()
          }
        },
      )
    }.onFailure {
      isResolving.set(false)
      drainResolveQueue()
    }
  }

  private fun isSelfEndpoint(host: String, port: Int): Boolean {
    if (!server.isRunning || port != server.boundPort) return false
    val myIp = server.resolveLocalLanIpv4()
    return host == myIp || host == "127.0.0.1"
  }

  private fun upsertDiscoveredDevice(device: CastDevice) {
    _discoveredDevices.update { current ->
      val filtered =
        current.filterNot {
          it.id == device.id || (it.host == device.host && it.port == device.port)
        }
      (filtered + device).sortedWith(compareByDescending<CastDevice> { it.isTv }.thenBy { it.name })
    }
  }

  private fun registerNsdService(port: Int) {
    unregisterNsdService()
    val manager = nsdManager ?: return
    val serviceInfo =
      NsdServiceInfo().apply {
        serviceName = "ObsidianTV-${localDeviceName.take(28)}"
        serviceType = SERVICE_TYPE
        setPort(port)
      }

    val listener =
      object : NsdManager.RegistrationListener {
        override fun onServiceRegistered(info: NsdServiceInfo) {
          registeredServiceName = info.serviceName
        }

        override fun onRegistrationFailed(info: NsdServiceInfo?, errorCode: Int) {
          registeredServiceName = null
        }

        override fun onServiceUnregistered(info: NsdServiceInfo?) {
          registeredServiceName = null
        }

        override fun onUnregistrationFailed(info: NsdServiceInfo?, errorCode: Int) = Unit
      }

    registrationListener = listener
    runCatching {
      manager.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, listener)
    }
  }

  private fun unregisterNsdService() {
    val listener = registrationListener
    registrationListener = null
    if (listener != null) {
      runCatching { nsdManager?.unregisterService(listener) }
    }
    registeredServiceName = null
  }

  private fun acquireMulticastLock() {
    runCatching {
      if (multicastLock == null) {
        multicastLock =
          wifiManager?.createMulticastLock("obsidian_cast_mdns")?.apply {
            setReferenceCounted(false)
          }
      }
      if (multicastLock?.isHeld == false) {
        multicastLock?.acquire()
      }
    }
  }

  private fun releaseMulticastLock() {
    runCatching {
      if (multicastLock?.isHeld == true) {
        multicastLock?.release()
      }
    }
  }

  suspend fun probeAddress(rawAddress: String): Result<CastDevice> {
    val clean = rawAddress.trim().removePrefix("http://").removePrefix("https://").substringBefore("/")
    if (clean.isBlank()) {
      return Result.failure(IllegalArgumentException("Enter the TV's IP address (e.g. 192.168.1.42)"))
    }
    val parts = clean.split(":")
    val host = parts[0].trim()
    val port = parts.getOrNull(1)?.trim()?.toIntOrNull() ?: ObsidianCastServer.DEFAULT_PORT
    if (host.isBlank() || port !in 1..65535) {
      return Result.failure(IllegalArgumentException("Invalid TV IP or port"))
    }
    return probeDevice(host, port).onSuccess { upsertDiscoveredDevice(it) }
  }

  suspend fun probeDevice(host: String, port: Int): Result<CastDevice> =
    withContext(Dispatchers.IO) {
      runCatching {
        val req = Request.Builder().url("http://$host:$port/status").get().build()
        httpClient.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) error("TV responded with HTTP ${resp.code}")
          val body = resp.body?.string().orEmpty()
          val status = CastRemoteStatus.fromJson(JSONObject(body))
          CastDevice(
            id = "$host:$port",
            name = status.deviceName,
            host = host,
            port = port,
            isTv = status.isTv,
            currentChannelName = status.channelName,
            currentChannelNumber = status.channelNumber,
            lastSeenMillis = System.currentTimeMillis(),
          )
        }
      }
    }

  suspend fun fetchStatus(device: CastDevice): Result<CastRemoteStatus> =
    withContext(Dispatchers.IO) {
      runCatching {
        val req = Request.Builder().url("http://${device.host}:${device.port}/status").get().build()
        httpClient.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) error("HTTP ${resp.code}")
          CastRemoteStatus.fromJson(JSONObject(resp.body?.string().orEmpty()))
        }
      }
    }

  suspend fun sendCastChannel(device: CastDevice, payload: CastPlayRequest): Result<Unit> =
    postJson(device, "/cast", payload.toJson())

  suspend fun sendCommand(device: CastDevice, command: CastCommand): Result<Unit> =
    postJson(device, "/command", JSONObject().apply { put("command", command.wireValue) })

  suspend fun sendSyncConfig(
    device: CastDevice,
    manifestUrl: String,
    streamProxy: String?,
  ): Result<Unit> =
    postJson(
      device,
      "/sync-config",
      JSONObject().apply {
        put("senderName", localDeviceName)
        put("manifestUrl", manifestUrl)
        put("streamProxy", streamProxy ?: "")
      },
    )

  private suspend fun postJson(device: CastDevice, path: String, json: JSONObject): Result<Unit> =
    withContext(Dispatchers.IO) {
      runCatching {
        val req =
          Request.Builder()
            .url("http://${device.host}:${device.port}$path")
            .post(json.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()
        httpClient.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) {
            error("TV rejected request (HTTP ${resp.code})")
          }
        }
      }
    }

  fun shutdown() {
    stopDiscovery()
    stopReceiver()
    scope.cancel()
  }
}
