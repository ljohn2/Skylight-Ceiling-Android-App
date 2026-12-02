package com.example.skylight.util

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.example.skylight.data.PiControlClient
import java.net.Inet4Address
import java.net.InetAddress
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean

data class DiscoveredPiService(
    val name: String,
    val url: String,
    val isSkylightMatch: Boolean
)

/**
 * Leak-free local Wi-Fi mDNS (NsdManager) scanner for discovering Skylight Raspberry Pi
 * servers on the local network (_http._tcp.). Always uses applicationContext and automatically
 * stops discovery after [timeoutMillis] or when the returned cancel callback is invoked.
 */
object PiDiscoveryHelper {

    private const val SERVICE_TYPE = "_http._tcp."
    private const val DEFAULT_TIMEOUT_MS = 6_000L

    fun startDiscovery(
        context: Context,
        timeoutMillis: Long = DEFAULT_TIMEOUT_MS,
        onServiceFound: (DiscoveredPiService) -> Unit,
        onFinished: (foundCount: Int, errorMessage: String?) -> Unit
    ): () -> Unit {
        val appContext = context.applicationContext
        val nsdManager = appContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
        val mainHandler = Handler(Looper.getMainLooper())

        if (nsdManager == null) {
            mainHandler.post { onFinished(0, "Wi-Fi service discovery is unavailable on this device.") }
            return {}
        }

        val finished = AtomicBoolean(false)
        val discoveryActive = AtomicBoolean(false)
        val seenUrls = LinkedHashSet<String>()
        val activeApi34Callbacks = CopyOnWriteArrayList<NsdManager.ServiceInfoCallback>()

        var discoveryListener: NsdManager.DiscoveryListener? = null
        var timeoutRunnable: Runnable? = null

        fun stopAll(notifyFinished: Boolean, errorMessage: String? = null) {
            if (!finished.compareAndSet(false, true)) return
            timeoutRunnable?.let { mainHandler.removeCallbacks(it) }
            timeoutRunnable = null

            if (discoveryActive.compareAndSet(true, false)) {
                discoveryListener?.let { listener ->
                    try {
                        nsdManager.stopServiceDiscovery(listener)
                    } catch (_: Exception) {
                    }
                }
            }
            discoveryListener = null

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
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

        fun emitResolved(serviceName: String, hostAddress: String?, port: Int) {
            if (finished.get()) return
            val cleanHost = hostAddress?.trim()?.removePrefix("/") ?: return
            if (cleanHost.isBlank() || port <= 0) return

            val formattedHost = if (cleanHost.contains(":")) "[$cleanHost]" else cleanHost
            val url = "http://$formattedHost:$port"
            if (PiControlClient.isExcludedUrl(url)) return

            val isNew = synchronized(seenUrls) { seenUrls.add(url) }
            if (!isNew) return

            val lowerName = serviceName.lowercase(Locale.US)
            val isMatch = lowerName.contains("skylight") || port == 3000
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
            if (finished.get()) return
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
                stopAll(notifyFinished = true, errorMessage = "Could not start Wi-Fi scan (code $errorCode).")
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                discoveryActive.set(false)
            }
        }
        discoveryListener = listener

        val timeout = Runnable {
            stopAll(notifyFinished = true, errorMessage = null)
        }
        timeoutRunnable = timeout
        mainHandler.postDelayed(timeout, timeoutMillis)

        try {
            nsdManager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (e: SecurityException) {
            stopAll(notifyFinished = true, errorMessage = "Allow Nearby Wi-Fi permission to scan for your Pi.")
        } catch (e: Exception) {
            stopAll(notifyFinished = true, errorMessage = "Wi-Fi scan failed: ${e.localizedMessage ?: "error"}")
        }

        return {
            stopAll(notifyFinished = false)
        }
    }
}
