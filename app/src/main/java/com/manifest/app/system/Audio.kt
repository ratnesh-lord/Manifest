package com.manifest.app.system

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** Text-to-speech wrapper. Create on a screen and call release() when it goes away. */
class Speaker(context: Context, private val onDone: () -> Unit = {}) {
    private var ready = false
    private var pending: Pair<String, Float>? = null
    private val main = Handler(Looper.getMainLooper())
    private var engine: TextToSpeech? = null

    init {
        engine = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale.getDefault()
                engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) {}
                    override fun onDone(id: String?) { main.post { onDone() } }
                    @Deprecated("Deprecated in Java")
                    override fun onError(id: String?) {}
                })
                ready = true
                pending?.let { speak(it.first, it.second) }
                pending = null
            }
        }
    }

    fun speak(text: String, rate: Float) {
        if (!ready) { pending = text to rate; return }
        engine?.setSpeechRate(rate)
        engine?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "manifest")
    }

    fun stop() { pending = null; engine?.stop() }
    fun release() { stop(); engine?.shutdown(); engine = null }
}

/** Ambient sound synthesised on the device, so no audio files or licences are needed. */
class Ambient {
    @Volatile private var running: String? = null
    private var worker: Thread? = null

    fun play(kind: String) {
        stop()
        if (kind == "Off") return
        running = kind
        worker = thread(name = "ambient") {
            val rate = 22050
            val track = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(rate)
                .build()
            val buffer = ShortArray(2048)
            var n = 0L
            var brown = 0.0
            val me = Thread.currentThread()
            track.play()
            while (running == kind && !me.isInterrupted) {
                for (i in buffer.indices) {
                    val t = n++.toDouble() / rate
                    val white = Random.nextDouble(-1.0, 1.0)
                    brown = (brown + 0.02 * white) / 1.02
                    val v = when (kind) {
                        "Rain" -> white * 0.08 + brown * 0.6
                        "Ocean" -> brown * 3.0 * (0.55 + 0.45 * sin(2 * PI * t / 9))
                        else -> 0.12 * sin(2 * PI * 110 * t) + 0.08 * sin(2 * PI * 164.81 * t) + 0.06 * sin(2 * PI * 220.5 * t)
                    }
                    buffer[i] = (v.coerceIn(-1.0, 1.0) * 14000).toInt().toShort()
                }
                track.write(buffer, 0, buffer.size)
            }
            track.stop()
            track.release()
        }
    }

    fun stop() {
        running = null
        worker?.interrupt()
        worker = null
    }

    companion object { val kinds = listOf("Off", "Rain", "Ocean", "Drone") }
}
