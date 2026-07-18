package com.ftvvoice.tv

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.TextView
import java.net.Inet4Address
import java.net.NetworkInterface

/**
 * Status screen only — the actual server runs in [BridgeService] so it keeps
 * listening while YouTube/Netflix are in the foreground.
 */
class MainActivity : Activity() {

    private lateinit var statusText: TextView
    private lateinit var lastCommandText: TextView
    private val handler = Handler(Looper.getMainLooper())

    private val refresh = object : Runnable {
        override fun run() {
            lastCommandText.text = "Last command: ${BridgeService.lastCommand}"
            handler.postDelayed(this, 2000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        statusText = findViewById(R.id.statusText)
        lastCommandText = findViewById(R.id.lastCommandText)

        BridgeService.start(this)
        statusText.text =
            "Listening on ${localIp() ?: "?"}:${BridgeService.PORT} — runs in background, you can leave this screen."
    }

    override fun onResume() {
        super.onResume()
        handler.post(refresh)
    }

    override fun onPause() {
        handler.removeCallbacks(refresh)
        super.onPause()
    }

    private fun localIp(): String? =
        NetworkInterface.getNetworkInterfaces().asSequence()
            .flatMap { it.inetAddresses.asSequence() }
            .firstOrNull { !it.isLoopbackAddress && it is Inet4Address }
            ?.hostAddress
}
