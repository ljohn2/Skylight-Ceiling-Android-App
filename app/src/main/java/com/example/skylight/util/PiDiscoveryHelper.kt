package com.example.skylight.util

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.example.skylight.data.PiControlClient
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.net.URL
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

data class DiscoveredPiService(
    val name: String,
    val url: String,
    val isSkylightMatch: Boolean
)

/**
 * Local Wi-Fi scanner for Skylight Raspberry Pi servers.
 * Combines mDNS (_http._tcp.), direct skylight.local probes, and a fast /24 port-3000
 * subnet sweep so standard Skylight servers are found even without Avahi service ads
 * or Nearby Wi-Fi permission. Always stops after [timeoutMillis] or on cancel.
 */
object PiDiscoveryHelper {

    private const val SERVICE_TYPE = "_http._tcp."
    private const val DEFAULT_TIMEOUT_MS = 6_000L
    private const val SKYLIGHT_PORT = 3000
    private const val TCP_CONNECT_TIMEOUT_MS = 220
    private const val HTTP_PROBE_TIMEOUT_MS = 900
    private val DIRECT_HOSTS = listOf("skylight.local")

    fun startDiscovery(
        context: Context,
        timeoutMillis: Long = DEFAULT_TIMEOUT_MS,
        onServiceFound: (DiscoveredPiService) -> Unit,
        onFinished: (foundCount: Int, errorMessage: String?) -> Unit
    ): () -> Unit {
        val appContext = context.applicationContext
        val nsdManager = appContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
        val mainHandler = Handler(Looper.getMainLooper())

        val finished = AtomicBoolean(false)
        val discoveryActive = AtomicBoolean(false)
        val seenUrls = LinkedHashSet<String>()
        val activeApi34Callbacks = CopyOnWriteArrayList<NsdManager.ServiceInfoCallback>()
        val executor = Executors.newFixedThreadPool(24) { runnable ->
            Thread(runnable, "skylight-lan-scan").apply { isDaemon = true }
        }

        var discoveryListener: NsdManager.DiscoveryListener? = null
        var timeoutRunnable: Runnable? = null

        fun stopAll(notifyFinished: Boolean, errorMessage: String? = null) {
            if (!finished.compareAndSet(false, true)) return
            timeoutRunnable?.let { mainHandler.removeCallbacks(it) }
            timeoutRunnable = null

            executor.shutdownNow()

            if (nsdManager != null && discoveryActive.compareAndSet(true, false)) {
                discoveryListener?.let { listener ->
                    try {
                        nsdManager.stopServiceDiscovery(listener)
                    } catch (_: Exception) {
                    }
                }
            }
            discoveryListener = null

            if (nsdManager != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                for (cb in activeApi34Callbacks) {
                    try {
                        nsdManager.unregisterServiceInfoCallback(cb)
                    } catch (_: Exception) {
                    }
                }
                activeApi34Callbacks.clear()
            }

            if (notifyFinished) {
                val count = synchronized(seenUrls) { seenUrls.size }
                mainHandler.post { onFinished(count, errorMessage) }
            }
        }

        fun emitResolved(
            serviceName: String,
            hostAddress: String?,
            port: Int,
            forceSkylightMatch: Boolean = false
        ) {
            if (finished.get()) return
            val cleanHost = hostAddress?.trim()?.removePrefix("/") ?: return
            if (cleanHost.isBlank() || port <= 0) return

            val formattedHost = if (cleanHost.contains(":")) "[$cleanHost]" else cleanHost
            val url = "http://$formattedHost:$port"
            if (PiControlClient.isExcludedUrl(url)) return

            val isNew = synchronized(seenUrls) { seenUrls.add(url) }
            if (!isNew) return

            val lowerName = serviceName.lowercase(Locale.US)
            val isMatch = forceSkylightMatch || lowerName.contains("skylight") || port == SKYLIGHT_PORT
            val discovered = DiscoveredPiService(
                name = serviceName.ifBlank { formattedHost },
                url = url,
                isSkylightMatch = isMatch
            )
            mainHandler.post {
                if (!finished.get()) {
                    onServiceFound(discovered)
                }
            }
        }

        fun resolveServiceCompat(serviceInfo: NsdServiceInfo) {
            if (finished.get() || nsdManager == null) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val callback = object : NsdManager.ServiceInfoCallback {
                    override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) = Unit
                    override fun onServiceUpdated(info: NsdServiceInfo) {
                        val addresses = info.hostAddresses
                        val preferred = addresses.firstOrNull { it is Inet4Address } ?: addresses.firstOrNull()
                        emitResolved(info.serviceName, preferred?.hostAddress, info.port)
                        try {
                            nsdManager.unregisterServiceInfoCallback(this)
                        } catch (_: Exception) {
                        }
                        activeApi34Callbacks.remove(this)
                    }

                    override fun onServiceLost() = Unit
                    override fun onServiceInfoCallbackUnregistered() = Unit
                }
                activeApi34Callbacks.add(callback)
                try {
                    nsdManager.registerServiceInfoCallback(
                        serviceInfo,
                        { runnable -> mainHandler.post(runnable) },
                        callback
                    )
                } catch (_: Exception) {
                    activeApi34Callbacks.remove(callback)
                }
            } else {
                @Suppress("DEPRECATION")
                try {
                    nsdManager.resolveService(
                        serviceInfo,
                        object : NsdManager.ResolveListener {
                            override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) = Unit
                            override fun onServiceResolved(info: NsdServiceInfo) {
                                @Suppress("DEPRECATION")
                                val host: InetAddress? = info.host
                                emitResolved(info.serviceName, host?.hostAddress, info.port)
                            }
                        }
                    )
                } catch (_: Exception) {
                }
            }
        }

        val timeout = Runnable {
            stopAll(notifyFinished = true, errorMessage = null)
        }
        timeoutRunnable = timeout
        mainHandler.postDelayed(timeout, timeoutMillis)

        // 1. Start mDNS discovery when available; permission denials fall through to HTTP probes.
        if (nsdManager != null) {
            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String) {
                    discoveryActive.set(true)
                }

                override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                    if (finished.get()) return
                    val type = serviceInfo.serviceType ?: ""
                    if (!type.contains("_http._tcp")) return
                    resolveServiceCompat(serviceInfo)
                }

                override fun onServiceLost(serviceInfo: NsdServiceInfo) = Unit

                override fun onDiscoveryStopped(serviceType: String) {
                    discoveryActive.set(false)
                }

                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                    discoveryActive.set(false)
                }

                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                    discoveryActive.set(false)
                }
            }
            discoveryListener = listener
            try {
                nsdManager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
            } catch (_: SecurityException) {
                discoveryActive.set(false)
            } catch (_: Exception) {
                discoveryActive.set(false)
            }
        }

        // 2. Direct probes for default mDNS hostnames (works without _http._tcp. ads).
        for (host in DIRECT_HOSTS) {
            try {
                executor.execute {
                    if (finished.get()) return@execute
                    if (probeSkylightHttp(host, SKYLIGHT_PORT)) {
                        emitResolved("Skylight Pi", host, SKYLIGHT_PORT, forceSkylightMatch = true)
                    }
                }
            } catch (_: Exception) {
            }
        }

        // 3. Fast local /24 subnet sweep on port 3000.
        try {
            executor.execute {
                val localIps = findLocalLanIpv4Addresses()
                val prefixes = extractSubnetTargets(localIps)
                for ((prefix, selfOctet) in prefixes) {
                    for (hostOctet in 1..254) {
                        if (hostOctet == selfOctet || finished.get()) continue
                        val candidateIp = "$prefix.$hostOctet"
                        try {
                            executor.execute {
                                if (finished.get()) return@execute
                                if (isTcpPortOpen(candidateIp, SKYLIGHT_PORT, TCP_CONNECT_TIMEOUT_MS) &&
                                    probeSkylightHttp(candidateIp, SKYLIGHT_PORT)
                                ) {
                                    emitResolved(
                                        serviceName = "Skylight Pi",
                                        hostAddress = candidateIp,
                                        port = SKYLIGHT_PORT,
                                        forceSkylightMatch = true
                                    )
                                }
                            }
                        } catch (_: Exception) {
                            break
                        }
                    }
                }
            }
        } catch (_: Exception) {
        }

        return {
            stopAll(notifyFinished = false)
        }
    }

    private fun isTcpPortOpen(host: String, port: Int, timeoutMs: Int): Boolean {
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), timeoutMs)
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun probeSkylightHttp(host: String, port: Int): Boolean {
        val statusBody = httpGet("http://$host:$port/api/status", HTTP_PROBE_TIMEOUT_MS)
        if (statusBody != null && isSkylightStatusJson(statusBody)) return true
        val configBody = httpGet("http://$host:$port/api/config", HTTP_PROBE_TIMEOUT_MS)
        return configBody != null && isSkylightConfigJson(configBody)
    }

    private fun httpGet(urlStr: String, timeoutMs: Int): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                instanceFollowRedirects = false
            }
            if (conn.responseCode !in 200..299) return null
            conn.inputStream.bufferedReader().use { it.readText() }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun findLocalLanIpv4Addresses(): List<Inet4Address> {
        val preferred = mutableListOf<Inet4Address>()
        val fallback = mutableListOf<Inet4Address>()
        try {
            val ifaces = NetworkInterface.getNetworkInterfaces() ?: return emptyList()
            while (ifaces.hasMoreElements()) {
                val iface = ifaces.nextElement()
                if (!iface.isUp || iface.isLoopback || iface.isVirtual) continue
                val name = iface.name.orEmpty().lowercase(Locale.US)
                val isWifiOrEth = name.startsWith("wlan") || name.startsWith("eth") || name.startsWith("en")
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                        if (isWifiOrEth) preferred.add(addr) else fallback.add(addr)
                    }
                }
            }
        } catch (_: Exception) {
        }
        return if (preferred.isNotEmpty()) preferred else fallback
    }

    internal fun extractSubnetTargets(addresses: Iterable<Inet4Address>): List<Pair<String, Int>> {
        val seen = LinkedHashSet<String>()
        val out = mutableListOf<Pair<String, Int>>()
        for (addr in addresses) {
            val parts = addr.hostAddress?.split('.') ?: continue
            if (parts.size != 4) continue
            val selfOctet = parts[3].toIntOrNull() ?: continue
            val prefix = "${parts[0]}.${parts[1]}.${parts[2]}"
            if (seen.add(prefix)) {
                out.add(prefix to selfOctet)
            }
        }
        return out
    }

    internal fun isSkylightStatusJson(body: String): Boolean {
        return try {
            val obj = JSONObject(body)
            obj.has("source") || obj.has("ok") || obj.has("provider") || obj.has("count")
        } catch (_: Exception) {
            false
        }
    }

    internal fun isSkylightConfigJson(body: String): Boolean {
        return try {
            val obj = JSONObject(body)
            obj.has("brightness") || obj.has("projectionMode") || obj.has("centerLat")
        } catch (_: Exception) {
            false
        }
    }
}
