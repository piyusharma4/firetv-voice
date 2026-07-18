package com.ftvvoice.phone

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Records 16 kHz mono 16-bit PCM and writes it out as a WAV file for Whisper. */
class AudioRecorder {

    private var record: AudioRecord? = null
    @Volatile private var recording = false
    private var thread: Thread? = null
    private val pcm = ByteArrayOutputStream()

    @SuppressLint("MissingPermission") // caller checks RECORD_AUDIO
    fun start() {
        val minBuf = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL, ENCODING)
        record = AudioRecord(MediaRecorder.AudioSource.MIC, SAMPLE_RATE, CHANNEL, ENCODING, minBuf * 2)
        pcm.reset()
        recording = true
        record?.startRecording()
        thread = Thread {
            val buf = ByteArray(minBuf)
            while (recording) {
                val n = record?.read(buf, 0, buf.size) ?: -1
                if (n > 0) pcm.write(buf, 0, n)
            }
        }.also { it.start() }
    }

    /** Stops recording and returns a WAV file, or null if nothing useful was captured. */
    fun stop(outFile: File): File? {
        recording = false
        thread?.join(1000)
        record?.let { it.stop(); it.release() }
        record = null

        val data = pcm.toByteArray()
        if (data.size < SAMPLE_RATE / 2) return null // < 0.25s of audio — ignore

        FileOutputStream(outFile).use { out ->
            out.write(wavHeader(data.size))
            out.write(data)
        }
        return outFile
    }

    private fun wavHeader(dataLen: Int): ByteArray {
        val byteRate = SAMPLE_RATE * 2
        return ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray()); putInt(36 + dataLen); put("WAVE".toByteArray())
            put("fmt ".toByteArray()); putInt(16)
            putShort(1)               // PCM
            putShort(1)               // mono
            putInt(SAMPLE_RATE)
            putInt(byteRate)
            putShort(2)               // block align
            putShort(16)              // bits per sample
            put("data".toByteArray()); putInt(dataLen)
        }.array()
    }

    companion object {
        const val SAMPLE_RATE = 16000
        const val CHANNEL = AudioFormat.CHANNEL_IN_MONO
        const val ENCODING = AudioFormat.ENCODING_PCM_16BIT
    }
}
