package com.example.engine

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

class EngineAudioPlayer(private val assets:android.content.res.AssetManager) {
    @Volatile var style=1
    @Volatile var pitch=1f
    @Volatile var gain=1f
    @Volatile private var previewUntil=0L
    fun preview(){previewUntil=android.os.SystemClock.elapsedRealtime()+2600}

    @Volatile var boostBass=false
    private var low=0f
    private var audioTrack: AudioTrack? = null
    private var thread: Thread? = null
    @Volatile private var running = false
    @Volatile private var rpm = 850f
    @Volatile private var maxRpm = 6800f
    @Volatile private var throttle = 0f
    @Volatile private var engineVol = 0.7f
    @Volatile private var sfxVol = 0.75f
    @Volatile private var drifting = false
    @Volatile private var hornOn = false
    @Volatile private var turboBoost = 0f
    @Volatile private var crashPulse = 0f
    @Volatile private var activeDriving = false

    fun start() {
        if (running) return
        val sampleRate = 22050
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(2048)

        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrNull() ?: return

        audioTrack = track
        running = true
        track.play()

        thread = Thread({
            val chunk = ShortArray(512)
            val loops=listOf("idle","street","r8").map{name->
                val bytes=assets.open("engines/$name.pcm").use{it.readBytes()}
                ShortArray(bytes.size/2).also{java.nio.ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(it)}
            }
            var cursor=0.0
            var phase1 = 0.0
            var phase2 = 0.0
            var phaseTurbo = 0.0
            var phaseHorn = 0.0
            val twoPi = 2.0 * PI
            val rng = Random(123)
            var lastNoise = 0f

            while (running) {
                val isDrv = activeDriving
                val left=previewUntil-android.os.SystemClock.elapsedRealtime()
                val preview=!isDrv && left>0
                val wave=loops[style.coerceIn(0,2)]
                val eVol = gain*(if(isDrv)engineVol else if(preview).62f*minOf(1f,left/150f,(2600-left)/80f) else 0f)
                val sVol = if (isDrv) sfxVol else 0f
                val rpmVal = if(preview) 900f+3600f*sin(PI*left/2600).toFloat() else rpm.coerceIn(700f, maxRpm)
                val rate=pitch*(.78+rpmVal/4350.0)
                val thr = if(preview).55f else throttle.coerceIn(0f, 1f)
                val baseFreq = 42.0 + (rpmVal / 1000.0) * 32.0
                val drft = drifting
                val horn = hornOn
                val tb = turboBoost
                var cp = crashPulse

                for (i in chunk.indices) {
                    var sample = 0f
                    if (eVol > 0.01f) {
                        phase1 += twoPi * baseFreq / sampleRate
                        phase2 += twoPi * (baseFreq * 2.01) / sampleRate
                        if (phase1 > twoPi) phase1 -= twoPi
                        if (phase2 > twoPi) phase2 -= twoPi
                        val osc = (sin(phase1) * 0.60 + sin(phase2) * 0.28 + sin(phase1 * 3.0) * 0.14).toFloat()
                        val amp = (0.12f + thr * 0.20f) * eVol
                        val ix=cursor.toInt()
                        val a=wave[ix].toFloat()
                        val b=wave[(ix+1)%wave.size].toFloat()
                        sample += (a+(b-a)*(cursor-ix).toFloat())/32768f*(.65f+.76f*thr)*eVol + osc*amp*.21f
                        cursor=(cursor+rate)%wave.size

                        if (tb > 0.05f) {
                            phaseTurbo += twoPi * (1100.0 + tb * 1800.0) / sampleRate
                            if (phaseTurbo > twoPi) phaseTurbo -= twoPi
                            sample += sin(phaseTurbo).toFloat() * tb * 0.05f * eVol
                        }
                    }

                    if (sVol > 0.01f) {
                        if (drft) {
                            val raw = rng.nextFloat() * 2f - 1f
                            lastNoise = lastNoise * 0.72f + raw * 0.28f
                            sample += lastNoise * 0.11f * sVol
                        }
                        if (horn) {
                            phaseHorn += twoPi * 415.0 / sampleRate
                            if (phaseHorn > twoPi) phaseHorn -= twoPi
                            val h = (sin(phaseHorn) + sin(phaseHorn * 1.25)) * 0.5
                            sample += h.toFloat() * 0.20f * sVol
                        }
                        if (cp > 0.005f) {
                            val thud = (rng.nextFloat() * 2f - 1f) * cp
                            sample += thud * 0.42f * sVol
                            cp *= 0.992f
                        }
                    }

                    low+=(sample-low)*0.061f
                    if(boostBass) sample+=low*0.7f
                    chunk[i] = (sample.coerceIn(-0.95f, 0.95f) * 32767f).toInt().toShort()
                }
                crashPulse = cp
                runCatching { track.write(chunk, 0, chunk.size) }
            }
        }, "EngineAudio").apply { isDaemon = true; start() }
    }

    fun update(
        driving: Boolean,
        rpm: Float,
        maxRpm: Float,
        throttle: Float,
        drifting: Boolean,
        horn: Boolean,
        turbo: Float,
        engineVol: Float,
        sfxVol: Float,
    ) {
        this.activeDriving = driving
        this.rpm = rpm
        this.maxRpm = maxRpm
        this.throttle = throttle
        this.drifting = drifting
        this.hornOn = horn
        this.turboBoost = turbo
        this.engineVol = engineVol
        this.sfxVol = sfxVol
    }

    fun triggerCrash(intensity: Float) {
        crashPulse = intensity.coerceIn(0.25f, 1.0f)
    }

    fun stop() {
        running = false
        thread?.join(250)
        thread = null
        runCatching {
            audioTrack?.stop()
            audioTrack?.release()
        }
        audioTrack = null
    }
}
