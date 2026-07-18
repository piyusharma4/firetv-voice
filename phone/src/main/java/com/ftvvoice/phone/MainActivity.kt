package com.ftvvoice.phone

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.MotionEvent
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import java.io.File
import java.util.concurrent.Executors

class MainActivity : Activity() {

    private lateinit var tvStatus: TextView
    private lateinit var transcriptText: TextView
    private lateinit var resultText: TextView
    private lateinit var manualIp: EditText
    private lateinit var openaiKey: EditText
    private lateinit var anthropicKey: EditText

    private val recorder = AudioRecorder()
    private lateinit var bridge: TvBridge
    private val worker = Executors.newSingleThreadExecutor()

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvStatus = findViewById(R.id.tvStatus)
        transcriptText = findViewById(R.id.transcriptText)
        resultText = findViewById(R.id.resultText)
        manualIp = findViewById(R.id.manualIp)
        openaiKey = findViewById(R.id.openaiKey)
        anthropicKey = findViewById(R.id.anthropicKey)

        bridge = TvBridge(this)
        restorePrefs()

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1)
        }

        findViewById<Button>(R.id.talkButton).setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> { onTalkDown(); true }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { onTalkUp(); true }
                else -> false
            }
        }
    }

    override fun onStart() {
        super.onStart()
        bridge.startDiscovery { host ->
            runOnUiThread { tvStatus.text = "Fire TV found: $host" }
        }
    }

    override fun onStop() {
        bridge.stopDiscovery()
        savePrefs()
        super.onStop()
    }

    private fun onTalkDown() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            resultText.text = "Microphone permission required."
            return
        }
        transcriptText.text = "Listening…"
        resultText.text = ""
        recorder.start()
    }

    private fun onTalkUp() {
        transcriptText.text = "Processing…"
        val wav = recorder.stop(File(cacheDir, "speech.wav"))
        if (wav == null) {
            transcriptText.text = "Too short — hold the button while speaking."
            return
        }

        manualIp.text.toString().takeIf { it.isNotBlank() }?.let { bridge.setManualHost(it) }
        val sttKey = openaiKey.text.toString().trim()
        val claudeKey = anthropicKey.text.toString().trim()

        if (sttKey.isEmpty()) {
            transcriptText.text = "Enter your OpenAI API key first."
            return
        }

        worker.execute {
            try {
                val transcript = SttClient(sttKey).transcribe(wav)
                runOnUiThread { transcriptText.text = "“$transcript”" }
                if (transcript.isEmpty()) return@execute

                val command = IntentParser(claudeKey.ifEmpty { null }).parse(transcript)
                runOnUiThread {
                    resultText.text = "-> ${command.action} ${command.app} ${command.query}".trim()
                }

                val status = bridge.send(command)
                runOnUiThread { resultText.append("  [$status]") }
            } catch (e: Exception) {
                runOnUiThread { resultText.text = "Error: ${e.message}" }
            }
        }
    }

    private fun savePrefs() {
        getSharedPreferences("ftv", Context.MODE_PRIVATE).edit()
            .putString("ip", manualIp.text.toString())
            .putString("openai", openaiKey.text.toString())
            .putString("anthropic", anthropicKey.text.toString())
            .apply()
    }

    private fun restorePrefs() {
        val p = getSharedPreferences("ftv", Context.MODE_PRIVATE)
        manualIp.setText(p.getString("ip", ""))
        openaiKey.setText(p.getString("openai", ""))
        anthropicKey.setText(p.getString("anthropic", ""))
    }
}
