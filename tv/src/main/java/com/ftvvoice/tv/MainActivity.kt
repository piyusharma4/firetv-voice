package com.ftvvoice.tv

import android.app.Activity
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Bundle
import android.widget.TextView
import java.net.Inet4Address
import java.net.NetworkInterface

class MainActivity : Activity() {

    private lateinit var statusText: TextView
    private lateinit var lastCommandText: TextView
    private var server: CommandServer? = null
    private var nsdManager: NsdManager? = null
    private var registrationListener: NsdManager.RegistrationListener? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        statusText = findViewById(R.id.statusText)
        lastCommandText = findViewById(R.id.lastCommandText)
    }

    override fun onStart() {
        super.onStart()
        startServer()
    }

    override fun onStop() {
        stopServer()
        super.onStop()
    }

    private fun startServer() {
        val executor = CommandExecutor(this)
        server = CommandServer(PORT, executor) { summary ->
            runOnUiThread { lastCommandText.text = "Last command: $summary" }
        }.also { it.start() }

        registerNsdService()
        statusText.text = "Listening on ${localIp() ?: "?"}:$PORT  (service: $SERVICE_TYPE)"
    }

    private fun stopServer() {
        registrationListener?.let { listener ->
            try { nsdManager?.unregisterService(listener) } catch (_: Exception) {}
        }
        registrationListener = null
        server?.stop()
        server = null
    }

    private fun registerNsdService() {
        val info = NsdServiceInfo().apply {
            serviceName = "FTV Voice Bridge"
            serviceType = SERVICE_TYPE
            port = PORT
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(i: NsdServiceInfo) {}
            override fun onRegistrationFailed(i: NsdServiceInfo, err: Int) {
                runOnUiThread { statusText.append("\nNSD registration failed ($err) — use manual IP on the phone app.") }
            }
            override fun onServiceUnregistered(i: NsdServiceInfo) {}
            override fun onUnregistrationFailed(i: NsdServiceInfo, err: Int) {}
        }
        registrationListener = listener
        nsdManager = (getSystemService(NSD_SERVICE) as NsdManager).also {
            it.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    private fun localIp(): String? =
        NetworkInterface.getNetworkInterfaces().asSequence()
            .flatMap { it.inetAddresses.asSequence() }
            .firstOrNull { !it.isLoopbackAddress && it is Inet4Address }
            ?.hostAddress

    companion object {
        const val PORT = 8765
        const val SERVICE_TYPE = "_ftvvoice._tcp."
    }
}
