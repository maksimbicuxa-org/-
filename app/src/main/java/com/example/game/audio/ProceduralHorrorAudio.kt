package com.example.game.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * 100% offline procedural survival-horror audio engine (Alien: Isolation style).
 * Synthesizes factory turbine drone, proximity heartbeat, motion tracker pings,
 * heavy foreman boots, flashlight click, locker creak, siren alarm, sparks, and stingers.
 */
class ProceduralHorrorAudio {
    private val sampleRate = 22050
    private val running = AtomicBoolean(false)
    private var thread: Thread? = null

    @Volatile private var masterVolume = 0.8f
    @Volatile private var tension = 0f
    @Volatile private var denisProximity = 0f
    @Volatile private var sirenActive = 0f
    @Volatile private var ambientActive = false

    private data class OneShot(
        val type: SoundType,
        var age: Float = 0f,
        val gain: Float = 1f,
        val pitch: Float = 1f
    )

    enum class SoundType {
        PLAYER_STEP,
        DENIS_STEP,
        TRACKER_PING,
        FLASH_CLICK,
        LOCKER_CREAK,
        FUSE_PICKUP,
        POWER_UP,
        SHOUT_ECHO,
        JUMPSCARE,
        HEARTBEAT,
        SPARK
    }

    private val queue = AtomicReference<List<OneShot>>(emptyList())
    private val activeSounds = ArrayList<OneShot>(24)

    fun start() {
        if (running.getAndSet(true)) return
        thread = Thread({
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(1024)
            val track = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            } catch (_: Throwable) {
                running.set(false)
                return@Thread
            }

            try {
                track.play()
                val chunk = ShortArray(512)
                var time = 0.0
                var heartTimer = 0f
                val dtChunk = 512f / sampleRate

                while (running.get()) {
                    // Drain queued sound events
                    val pending = queue.getAndSet(emptyList())
                    if (pending.isNotEmpty()) {
                        activeSounds.addAll(pending)
                    }

                    // Dynamic heartbeat synced to Denis's proximity
                    if (ambientActive && (denisProximity > 0.25f || tension > 0.35f)) {
                        val intensity = maxOf(denisProximity, tension)
                        heartTimer -= dtChunk
                        if (heartTimer <= 0f) {
                            activeSounds.add(OneShot(SoundType.HEARTBEAT, gain = (0.35f + intensity * 0.65f).coerceAtMost(1f)))
                            heartTimer = (1.15f - intensity * 0.68f).coerceAtLeast(0.36f)
                        }
                    } else {
                        heartTimer = 0.2f
                    }

                    val vol = masterVolume.coerceIn(0f, 1f)
                    val amb = if (ambientActive) 1f else 0.15f
                    val sr = sampleRate.toDouble()
                    val dt = 1.0 / sr

                    for (i in chunk.indices) {
                        val t = time
                        // Deep Soviet industrial factory turbine sub-drone
                        var sample = (
                            sin(2.0 * PI * 43.0 * t) * 0.11 +
                            sin(2.0 * PI * 86.4 * t) * 0.045 +
                            sin(2.0 * PI * 64.5 * t + sin(t * 0.35) * 0.8) * 0.035 +
                            sin(2.0 * PI * 129.0 * t) * (0.015 + tension * 0.035)
                        ) * amb

                        // Subtle howling metallic vent air
                        sample += (Random.nextFloat() * 2f - 1f) * (0.012 + tension * 0.025) * amb

                        // Emergency distant siren during chase / intro cutscene
                        val sir = sirenActive
                        if (sir > 0.02f) {
                            val freq = 420.0 + sin(t * 3.1) * 165.0
                            sample += sin(2.0 * PI * freq * t) * 0.065 * sir
                        }

                        // Mix active procedural one-shots
                        var idx = activeSounds.size - 1
                        while (idx >= 0) {
                            val s = activeSounds[idx]
                            val a = s.age
                            val (valOut, done) = synthOneShot(s.type, a, s.pitch)
                            sample += valOut * s.gain
                            s.age += dt.toFloat()
                            if (done) {
                                activeSounds.removeAt(idx)
                            }
                            idx--
                        }

                        val clamped = (sample * vol).coerceIn(-0.98, 0.98)
                        chunk[i] = (clamped * 32767.0).toInt().toShort()
                        time += dt
                    }

                    track.write(chunk, 0, chunk.size)
                }
            } catch (_: Throwable) {
                // Ignore cleanly on shutdown
            } finally {
                try {
                    track.stop()
                    track.release()
                } catch (_: Throwable) {
                }
            }
        }, "FactoryAudioThread").apply { isDaemon = true; start() }
    }

    private fun synthOneShot(type: SoundType, a: Float, pitch: Float): Pair<Double, Boolean> {
        return when (type) {
            SoundType.PLAYER_STEP -> {
                if (a > 0.14f) return 0.0 to true
                val env = exp(-a * 28f)
                val noise = (Random.nextFloat() * 2f - 1f) * 0.18
                val thud = sin(2.0 * PI * (95.0 * pitch) * a) * 0.22
                (thud + noise) * env to false
            }
            SoundType.DENIS_STEP -> {
                if (a > 0.30f) return 0.0 to true
                val env = exp(-a * 11f)
                val boom = sin(2.0 * PI * 54.0 * a) * 0.48
                val clank = sin(2.0 * PI * 420.0 * pitch * a) * exp(-a * 32f) * 0.16
                val grit = (Random.nextFloat() * 2f - 1f) * 0.16
                (boom + clank + grit) * env to false
            }
            SoundType.TRACKER_PING -> {
                if (a > 0.16f) return 0.0 to true
                val env = exp(-a * 22f)
                val freq = 1480.0 * pitch
                sin(2.0 * PI * freq * a) * 0.24 * env to false
            }
            SoundType.FLASH_CLICK -> {
                if (a > 0.055f) return 0.0 to true
                val env = exp(-a * 90f)
                val click = sin(2.0 * PI * 2100.0 * a) * 0.22 + (Random.nextFloat() * 2f - 1f) * 0.2
                click * env to false
            }
            SoundType.LOCKER_CREAK -> {
                if (a > 0.45f) return 0.0 to true
                val env = sin(PI * (a / 0.45f)).coerceAtLeast(0.0)
                val f = 220.0 + sin(a * 26.0) * 60.0 + a * 180.0
                (sin(2.0 * PI * f * a) * 0.16 + sin(2.0 * PI * f * 2.1 * a) * 0.08) * env to false
            }
            SoundType.FUSE_PICKUP -> {
                if (a > 0.55f) return 0.0 to true
                val env = exp(-a * 4.5f)
                val f = if (a < 0.14f) 520.0 else if (a < 0.28f) 690.0 else 920.0
                (sin(2.0 * PI * f * a) * 0.25 + sin(2.0 * PI * f * 0.5 * a) * 0.1) * env to false
            }
            SoundType.POWER_UP -> {
                if (a > 1.8f) return 0.0 to true
                val rise = 55.0 + a * 145.0
                val env = sin(PI * (a / 1.8f).coerceIn(0f, 1f)).coerceAtLeast(0.0)
                (sin(2.0 * PI * rise * a) * 0.34 + sin(2.0 * PI * rise * 1.5 * a) * 0.14) * env to false
            }
            SoundType.SHOUT_ECHO -> {
                if (a > 0.9f) return 0.0 to true
                val env = exp(-a * 2.8f)
                val echo = if (a > 0.35f) 0.45 else 1.0
                val f = 240.0 + sin(a * 14.0) * 45.0
                (sin(2.0 * PI * f * a) + sin(2.0 * PI * f * 1.98 * a) * 0.4) * 0.18 * env * echo to false
            }
            SoundType.JUMPSCARE -> {
                if (a > 1.25f) return 0.0 to true
                val env = exp(-a * 2.2f)
                val screech = sin(2.0 * PI * (185.0 + sin(a * 70.0) * 95.0) * a) * 0.42 +
                    sin(2.0 * PI * 740.0 * a) * 0.25 +
                    (Random.nextFloat() * 2f - 1f) * 0.38
                screech * env to false
            }
            SoundType.HEARTBEAT -> {
                if (a > 0.34f) return 0.0 to true
                val lub = exp(-((a - 0.03f) * 32f).let { it * it }) * sin(2.0 * PI * 52.0 * a)
                val dub = exp(-((a - 0.19f) * 28f).let { it * it }) * sin(2.0 * PI * 44.0 * a) * 0.72
                (lub + dub) * 0.62 to false
            }
            SoundType.SPARK -> {
                if (a > 0.22f) return 0.0 to true
                val env = exp(-a * 16f)
                (Random.nextFloat() * 2f - 1f) * 0.18 * env to false
            }
        }
    }

    fun updateState(volume: Float, tensionLevel: Float, denisProx: Float, siren: Float, active: Boolean) {
        masterVolume = volume
        tension = tensionLevel.coerceIn(0f, 1f)
        denisProximity = denisProx.coerceIn(0f, 1f)
        sirenActive = siren.coerceIn(0f, 1f)
        ambientActive = active
    }

    fun play(type: SoundType, gain: Float = 1f, pitch: Float = 1f) {
        if (!running.get() || masterVolume <= 0.01f) return
        val shot = OneShot(type, gain = gain, pitch = pitch)
        while (true) {
            val cur = queue.get()
            if (cur.size > 20) return
            if (queue.compareAndSet(cur, cur + shot)) break
        }
    }

    fun stop() {
        running.set(false)
        thread?.interrupt()
        thread = null
    }
}
