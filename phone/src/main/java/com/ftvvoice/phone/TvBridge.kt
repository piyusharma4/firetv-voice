package com.ftvvoice.phone

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Finds the Fire TV on the LAN (mDNS/NSD, with manual-IP override) and posts commands to it.
 */
class TvBridge(context: Context) {

    @Volatile var tvHost: String? = null
        private set

    private val nsdManager = context.getSystemService(Context.NSD_SERVICE) as NsdManager
    private var discoveryListener: NsdManager.DiscoveryListener? = null

    private val http = OkHttpClient.Builder()
        .callTimeout(8, TimeUnit.SECONDS)
        .build()

    fun startDiscovery(onFound: (String) -> Unit) {
        stopDiscovery()
        val listener = object : NsdManager.DiscoveryListener {
            override fun onServiceFound(service: NsdServiceInfo) {
                if (!service.serviceType.startsWith("_ftvvoice._tcp")) return
                @Suppress("DEPRECATION")
                nsdManager.resolveService(service, object : NsdManager.ResolveListener {
                    override fun onServiceResolved(resolved: NsdServiceInfo) {
                        resolved.host?.hostAddress?.let { host ->
                            tvHost = host
                            onFound(host)
                        }
                    }
                    override fun onResolveFailed(s: NsdServiceInfo, err: Int) {}
                })
            }
            override fun onServiceLost(service: NsdServiceInfo) {}
            override fun onDiscoveryStarted(t: String) {}
            override fun onDiscoveryStopped(t: String) {}
            override fun onStartDiscoveryFailed(t: String, err: Int) { nsdManager.stopServiceDiscovery(this) }
            override fun onStopDiscoveryFailed(t: String, err: Int) {}
        }
        discoveryListener = listener
        nsdManager.discoverServices("_ftvvoice._tcp.", NsdManager.PROTOCOL_DNS_SD, listener)
    }

    fun stopDiscovery() {
        discoveryListener?.let { try { nsdManager.stopServiceDiscovery(it) } catch (_: Exception) {} }
        discoveryListener = null
    }

    fun setManualHost(host: String) {
        tvHost = host.trim().ifEmpty { null }
    }

    /** Blocking — call off the main thread. Returns the TV's response status. */
    fun send(command: TvCommand): String {
        val host = tvHost ?: throw IllegalStateException("No Fire TV found — set the IP manually.")
        val payload = JSONObject()
            .put("action", command.action)
            .put("app", command.app)
            .put("query", command.query)
            .toString()

        val request = Request.Builder()
            .url("http://$host:8765/command")
            .post(payload.toRequestBody("application/json".toMediaType()))
            .build()

        http.newCall(request).execute().use { resp ->
            val body = resp.body?.string() ?: ""
            if (!resp.isSuccessful) throw RuntimeException("TV rejected command (${resp.code})")
            return JSONObject(body).optString("status", "unknown")
        }
    }
}
