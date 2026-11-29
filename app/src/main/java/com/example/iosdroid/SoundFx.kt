package com.example.iosdroid

import android.content.Context
import android.media.*
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Original synthesized chimes (not Apple's recordings, which are copyrighted).
 * To use your own sounds, add res/raw/tone_charge.ogg, tone_earbuds.ogg, tone_unplug.ogg.
 */
object SoundFx {
    private const val SR = 44100

    private val notes = mapOf(
        "charge" to listOf(1046.5 to 0.0, 1568.0 to 0.11),
        "earbuds" to listOf(784.0 to 0.0, 1175.0 to 0.09, 1568.0 to 0.18),
        "unplug" to listOf(1318.5 to 0.0, 880.0 to 0.11),
    )

    fun play(ctx: Context, name: String) {
        val id = ctx.resources.getIdentifier("tone_$name", "raw", ctx.packageName)
        if (id != 0) {
            MediaPlayer.create(ctx, id)?.apply { setOnCompletionListener { it.release() }; start() }
            return
        }
        val seq = notes[name] ?: return
        Thread {
            val total = (seq.last().second + 0.6)
            val pcm = ShortArray((total * SR).toInt())
            for ((freq, start) in seq) {
                val s0 = (start * SR).toInt()
                var i = 0
                while (s0 + i < pcm.size) {
                    val t = i / SR.toDouble()
                    val env = exp(-t * 6.5)
                    val v = (sin(2 * PI * freq * t) * 0.55 + sin(2 * PI * freq * 2 * t) * 0.18 * exp(-t * 11)) * env * 0.5
                    pcm[s0 + i] = (pcm[s0 + i] + (v * Short.MAX_VALUE).toInt()).coerceIn(-32768, 32767).toShort()
                    i++
                }
            }
            val track = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(SR)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(pcm.size * 2).setTransferMode(AudioTrack.MODE_STATIC).build()
            track.write(pcm, 0, pcm.size)
            track.play()
            Thread.sleep((total * 1000).toLong() + 100)
            track.release()
        }.start()
    }
}
