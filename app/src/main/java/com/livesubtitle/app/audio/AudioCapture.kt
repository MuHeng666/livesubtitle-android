package com.livesubtitle.app.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.os.Build
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 音频采集器。
 * MIC: 麦克风采集外放声音，所有设备可用。
 * INTERNAL: 通过 MediaProjection 捕获系统媒体音频。
 *            受目标 App 的 allowAudioPlaybackCapture 与 DRM 限制，可能拿不到数据。
 */
class AudioCapture(
    private val onPcm: (ShortArray) -> Unit
) {
    private var recorder: AudioRecord? = null
    @Volatile private var running = false

    companion object {
        private const val TAG = "AudioCapture"
        private const val SAMPLE_RATE = 16000
    }

    @SuppressLint("MissingPermission")
    fun startMic() {
        stop()
        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val bufferSize = maxOf(minBuf, SAMPLE_RATE * 2)
        recorder = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufferSize
        )
        recorder?.startRecording()
        loop(bufferSize)
    }

    @SuppressLint("MissingPermission")
    fun startInternal(projection: MediaProjection) {
        stop()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            Log.w(TAG, "internal audio requires API 29+")
            return
        }
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(SAMPLE_RATE)
            .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
            .build()
        val config = android.media.AudioPlaybackCaptureConfiguration.Builder(projection)
            .addMatchingUsage(android.media.AudioAttributes.USAGE_MEDIA)
            .addMatchingUsage(android.media.AudioAttributes.USAGE_GAME)
            .addMatchingUsage(android.media.AudioAttributes.USAGE_UNKNOWN)
            .build()
        val bufferSize = maxOf(
            AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT),
            SAMPLE_RATE * 2
        )
        recorder = AudioRecord.Builder()
            .setAudioFormat(format)
            .setAudioPlaybackCaptureConfig(config)
            .setBufferSizeInBytes(bufferSize)
            .build()
        recorder?.startRecording()
        loop(bufferSize)
    }

    private fun loop(bufferSize: Int) {
        running = true
        val buf = ShortArray(bufferSize)
        Thread {
            while (running) {
                val read = recorder?.read(buf, 0, buf.size) ?: -1
                if (read > 0) {
                    onPcm(buf.copyOf(read))
                } else if (read < 0) {
                    Log.w(TAG, "AudioRecord read error: $read")
                    break
                }
            }
        }.apply { isDaemon = true; name = "audio-capture" }.start()
    }

    fun stop() {
        running = false
        recorder?.let {
            try { it.stop() } catch (_: Exception) {}
            it.release()
        }
        recorder = null
    }
}
