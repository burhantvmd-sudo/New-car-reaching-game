package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.PlaybackParams
import com.example.R
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * High-fidelity racing audio engine combining:
 *  - User's real recorded engine loop (res/raw/engine_loop.mp3) with smooth real-time
 *    pitch & volume modulation synced to RPM, throttle load, and Nitro boost.
 *  - Crisp 44.1 kHz SFX loop for nitro afterburner roar, dual-band tire screech, curb rumble,
 *    and turbo blow-off flutter.
 *  - High-sample-rate (44.1 kHz) studio-filtered one-shots for gear shifts, lift-off pops,
 *    metallic collisions, countdown tones, lap chimes, and victory fanfare.
 */
class RaceAudioEngine(private val appContext: Context? = null) {
    @Volatile var sfxEnabled: Boolean = true
    @Volatile var engineEnabled: Boolean = true

    @Volatile private var contextRef: Context? = appContext?.applicationContext
    @Volatile private var targetRpm: Float = 0.08f
    @Volatile private var targetThrottleLoad: Float = 0.15f
    @Volatile private var nitroActive: Boolean = false
    @Volatile private var targetDrift: Float = 0f
    @Volatile private var curbActive: Boolean = false
    @Volatile private var shiftDip: Float = 0f
    @Volatile private var running: Boolean = false

    private var prevThrottleLoad: Float = 0.15f
    private var mediaPlayer: MediaPlayer? = null
    private var usingMp3Engine: Boolean = false
    private var sfxThread: Thread? = null
    private val sampleRate = 44100

    fun attachContext(context: Context) {
        contextRef = context.applicationContext
    }

    fun startEngineLoop(context: Context? = null) {
        if (context != null) contextRef = context.applicationContext
        if (running) return
        running = true

        startMp3EngineIfAvailable()

        sfxThread = thread(isDaemon = true, name = "RaceAudioSfx") {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

            val track = runCatching {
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
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: return@thread

            val buf = ShortArray(1024)
            var phase1 = 0.0
            var phase15 = 0.0
            var phase2 = 0.0
            var phaseSub = 0.0
            var phaseTurbo = 0.0
            var phaseScreechA = 0.0
            var phaseScreechB = 0.0
            var phaseCurb = 0.0
            var smoothedRpm = 0.08f
            var smoothedLoad = 0.15f
            var smoothedDrift = 0f
            var smoothedNitro = 0f
            var lpNoise = 0f
            var lpJet = 0f
            var hpPrev = 0f
            var lastRaw = 0f
            var mp3PitchCur = 0.85f
            var mp3VolCur = 0.45f
            var mp3UpdateCounter = 0

            val twoPi = 2.0 * PI
            runCatching { track.play() }

            while (running) {
                smoothedRpm += (targetRpm - smoothedRpm) * 0.12f
                smoothedLoad += (targetThrottleLoad - smoothedLoad) * 0.15f
                smoothedDrift += (targetDrift - smoothedDrift) * 0.14f
                val targetNitroF = if (nitroActive) 1f else 0f
                smoothedNitro += (targetNitroF - smoothedNitro) * 0.12f
                shiftDip *= 0.84f

                // Smoothly drive user's real MP3 engine loop pitch & volume on ~40 Hz cadence
                mp3UpdateCounter++
                if (usingMp3Engine && mp3UpdateCounter >= 2) {
                    mp3UpdateCounter = 0
                    updateMp3EngineParams(
                        rpmEff = (smoothedRpm - shiftDip * 0.14f).coerceIn(0.08f, 1.38f),
                        load = smoothedLoad,
                        nitro = smoothedNitro,
                        curPitch = mp3PitchCur,
                        curVol = mp3VolCur
                    ) { nextP, nextV ->
                        mp3PitchCur = nextP
                        mp3VolCur = nextV
                    }
                }

                val fallbackEngineOn = !usingMp3Engine && engineEnabled && smoothedRpm > 0.01f
                val sfxLoopOn = sfxEnabled && (smoothedDrift > 0.03f || curbActive || smoothedNitro > 0.03f || (engineEnabled && smoothedRpm > 0.48f && smoothedLoad > 0.4f))
                if (!fallbackEngineOn && !sfxLoopOn) {
                    buf.fill(0)
                    runCatching { track.write(buf, 0, buf.size) }
                    Thread.sleep(16)
                    continue
                }

                val rpmEff = (smoothedRpm - shiftDip * 0.18f).coerceIn(0.08f, 1.38f)
                val baseFreq = 48.0 + rpmEff * 180.0 + smoothedNitro * 42.0
                val stepSub = (twoPi * baseFreq * 0.5) / sampleRate
                val step1 = (twoPi * baseFreq) / sampleRate
                val step15 = (twoPi * baseFreq * 1.498) / sampleRate
                val step2 = (twoPi * baseFreq * 1.996) / sampleRate
                val turboFreq = 1080.0 + rpmEff * 1550.0 + smoothedNitro * 760.0
                val stepTurbo = (twoPi * turboFreq) / sampleRate
                val stepScreechA = (twoPi * (1520.0 + smoothedDrift * 420.0)) / sampleRate
                val stepScreechB = (twoPi * (1890.0 + smoothedDrift * 380.0)) / sampleRate
                val stepCurb = (twoPi * 26.0) / sampleRate

                for (i in buf.indices) {
                    phaseSub += stepSub
                    phase1 += step1
                    phase15 += step15
                    phase2 += step2
                    phaseTurbo += stepTurbo
                    phaseScreechA += stepScreechA
                    phaseScreechB += stepScreechB
                    phaseCurb += stepCurb

                    if (phaseSub > twoPi) phaseSub -= twoPi
                    if (phase1 > twoPi) phase1 -= twoPi
                    if (phase15 > twoPi) phase15 -= twoPi
                    if (phase2 > twoPi) phase2 -= twoPi
                    if (phaseTurbo > twoPi) phaseTurbo -= twoPi
                    if (phaseScreechA > twoPi) phaseScreechA -= twoPi
                    if (phaseScreechB > twoPi) phaseScreechB -= twoPi
                    if (phaseCurb > twoPi) phaseCurb -= twoPi

                    val rawNoise = Random.nextFloat() * 2f - 1f
                    lpNoise += (rawNoise - lpNoise) * 0.085f
                    lpJet += (rawNoise - lpJet) * 0.19f
                    val hpNoise = rawNoise - lastRaw + 0.94f * hpPrev
                    lastRaw = rawNoise
                    hpPrev = hpNoise.coerceIn(-2f, 2f)

                    var sample = 0.0

                    // Fallback procedural engine ONLY if MP3 failed to initialize
                    if (fallbackEngineOn) {
                        val pulse = 0.80 + 0.20 * sin(phaseSub * 2.0)
                        val rawEng = (
                            sin(phaseSub) * 0.34 +
                                sin(phase1) * 0.56 +
                                sin(phase15) * (0.20 + smoothedLoad * 0.14) +
                                sin(phase2) * 0.30
                            ) * pulse + lpNoise * 0.14
                        sample += tanh(rawEng * 1.45) * (0.18 + rpmEff * 0.16)
                    }

                    // Subtle turbo spool whine layered smoothly on top of the real MP3 engine!
                    if (sfxEnabled && engineEnabled && ((rpmEff > 0.48f && smoothedLoad > 0.40f) || smoothedNitro > 0.05f)) {
                        val turboAmt = (((rpmEff - 0.48f) / 0.62f).coerceIn(0f, 1f) * smoothedLoad * 0.036 + smoothedNitro * 0.055)
                        sample += (sin(phaseTurbo) * 0.78 + sin(phaseTurbo * 1.5) * 0.22) * turboAmt
                    }

                    // Rich Nitro afterburner jet roar + sub punch
                    if (sfxEnabled && smoothedNitro > 0.02f) {
                        val subBoom = sin(phaseSub * 0.65) * 0.18
                        sample += (lpJet * 0.34 + lpNoise * 0.32 + subBoom) * smoothedNitro * 0.34
                    }

                    // Dual-resonant tire screech during drift or hard braking
                    if (sfxEnabled && smoothedDrift > 0.03f) {
                        val warble = 0.91 + 0.09 * sin(phaseCurb * 1.6)
                        val squeal = sin(phaseScreechA * warble) * 0.36 + sin(phaseScreechB * warble) * 0.24 + hpPrev * 0.15
                        sample += squeal * smoothedDrift * 0.14
                    }

                    // Tactile curb rumble thump
                    if (sfxEnabled && curbActive) {
                        val pulse = if (sin(phaseCurb) > 0.0) 0.9 else -0.6
                        sample += (pulse * 0.50 + lpNoise * 0.50) * 0.18
                    }

                    val clamped = sample.coerceIn(-0.96, 0.96)
                    buf[i] = (clamped * Short.MAX_VALUE).toInt().toShort()
                }
                runCatching { track.write(buf, 0, buf.size) }
            }

            runCatching {
                track.stop()
                track.release()
            }
        }
    }

    private fun startMp3EngineIfAvailable() {
        val ctx = contextRef ?: run {
            usingMp3Engine = false
            return
        }
        runCatching {
            mediaPlayer?.release()
            val mp = MediaPlayer.create(ctx, R.raw.engine_loop) ?: throw IllegalStateException("MediaPlayer.create returned null")
            mp.isLooping = true
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            val initVol = if (engineEnabled) 0.45f else 0f
            mp.setVolume(initVol, initVol)
            mp.playbackParams = PlaybackParams().setPitch(0.85f).setSpeed(1.0f)
            mp.start()
            mediaPlayer = mp
            usingMp3Engine = true
        }.onFailure {
            usingMp3Engine = false
        }
    }

    private fun updateMp3EngineParams(
        rpmEff: Float,
        load: Float,
        nitro: Float,
        curPitch: Float,
        curVol: Float,
        onUpdated: (Float, Float) -> Unit
    ) {
        val mp = mediaPlayer ?: return
        val targetPitch = (0.76f + rpmEff * 0.92f + nitro * 0.22f).coerceIn(0.65f, 2.0f)
        val targetVol = if (engineEnabled) {
            (0.32f + load * 0.44f + rpmEff * 0.18f + nitro * 0.14f).coerceIn(0.18f, 1.0f)
        } else 0f

        val nextPitch = curPitch + (targetPitch - curPitch) * 0.26f
        val nextVol = curVol + (targetVol - curVol) * 0.30f

        runCatching {
            mp.setVolume(nextVol, nextVol)
            if (kotlin.math.abs(nextPitch - curPitch) > 0.015f) {
                mp.playbackParams = PlaybackParams()
                    .setPitch(nextPitch)
                    .setSpeed((0.88f + rpmEff * 0.26f).coerceIn(0.80f, 1.28f))
            }
            if (!mp.isPlaying && running) {
                mp.start()
            }
        }
        onUpdated(nextPitch, nextVol)
    }

    fun updateEngine(
        rpmNormalized: Float,
        isNitro: Boolean,
        driftIntensity: Float = 0f,
        onCurb: Boolean = false,
        throttleLoad: Float = 0.7f
    ) {
        if (prevThrottleLoad > 0.65f && throttleLoad < 0.25f && rpmNormalized > 0.50f) {
            playLiftOffPop()
        }
        prevThrottleLoad = throttleLoad
        targetRpm = rpmNormalized.coerceIn(0f, 1.42f)
        targetThrottleLoad = throttleLoad.coerceIn(0.05f, 1.2f)
        nitroActive = isNitro
        targetDrift = driftIntensity.coerceIn(0f, 1f)
        curbActive = onCurb
    }

    fun stopEngineLoop() {
        running = false
        sfxThread = null
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        usingMp3Engine = false
    }

    private fun playLiftOffPop() {
        if (!sfxEnabled || !engineEnabled) return
        thread(isDaemon = true) {
            val count = (sampleRate * 0.085f).toInt()
            val pcm = ShortArray(count)
            var lp = 0f
            for (i in 0 until count) {
                val t = i.toFloat() / count
                val env = exp(-t * 28f)
                val n = Random.nextFloat() * 2f - 1f
                lp += (n - lp) * 0.16f
                val pop = (sin(2.0 * PI * 92.0 * i / sampleRate).toFloat() * 0.55f + lp * 0.72f) * env
                pcm[i] = (pop * 0.28f * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            writeOneShot(pcm)
        }
    }

    /** Crisp exhaust upshift pop + turbo blow-off chirp (44.1 kHz) */
    fun playGearShift() {
        shiftDip = 0.92f
        if (!sfxEnabled) return
        thread(isDaemon = true) {
            val count = (sampleRate * 0.11f).toInt()
            val pcm = ShortArray(count)
            var lp = 0f
            for (i in 0 until count) {
                val t = i.toFloat() / count
                val n = Random.nextFloat() * 2f - 1f
                lp += (n - lp) * 0.22f
                val popEnv = exp(-t * 24f)
                val pop = (sin(2.0 * PI * 108.0 * i / sampleRate).toFloat() * 0.65f + lp * 0.55f) * popEnv
                val chirpEnv = exp(-((t - 0.16f).coerceAtLeast(0f)) * 16f) * (if (t > 0.07f) 1f else 0f)
                val chirp = sin(2.0 * PI * (1900.0 - t * 720.0) * i / sampleRate).toFloat() * chirpEnv * 0.18f
                val out = ((pop * 0.34f + chirp) * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                pcm[i] = out.toShort()
            }
            writeOneShot(pcm)
        }
    }

    fun playCountdownBeep(isGo: Boolean) {
        if (!sfxEnabled) return
        if (isGo) {
            playChordSyncAsync(listOf(523.25, 659.25, 987.77, 1318.51), 360, 0.34f)
        } else {
            playToneLayered(520.0, 260.0, 165, 0.30f)
        }
    }

    fun playClick() {
        if (!sfxEnabled) return
        playTone(760.0, 44, 0.18f)
    }

    fun playCoin() {
        if (!sfxEnabled) return
        thread(isDaemon = true) {
            playToneSync(987.77, 62, 0.25f)
            playToneSync(1479.98, 135, 0.26f)
        }
    }

    fun playLapChime() {
        if (!sfxEnabled) return
        thread(isDaemon = true) {
            playToneSync(698.46, 85, 0.26f)
            playToneSync(880.0, 90, 0.28f)
            playChordSync(listOf(1046.50, 1318.51, 1567.98), 240, 0.29f)
        }
    }

    /** Studio-filtered metallic guardrail thud + brief scraping crunch (44.1 kHz) */
    fun playCollision() {
        if (!sfxEnabled) return
        thread(isDaemon = true) {
            val count = (sampleRate * 0.22f).toInt()
            val pcm = ShortArray(count)
            var lp = 0f
            for (i in 0 until count) {
                val t = i.toFloat() / count
                val thudEnv = exp(-t * 14f)
                val scrapeEnv = (1f - t) * exp(-t * 4.8f)
                val noise = Random.nextFloat() * 2f - 1f
                lp += (noise - lp) * 0.18f
                val thudFreq = 115.0 - t * 62.0
                val thud = sin(2.0 * PI * thudFreq * i / sampleRate).toFloat() * thudEnv * 0.90f
                val metalRing = sin(2.0 * PI * 390.0 * i / sampleRate).toFloat() * exp(-t * 18f) * 0.20f
                val scrape = lp * scrapeEnv * 0.65f
                val sample = tanh(((thud + metalRing + scrape) * 0.72f).toDouble()).toFloat()
                pcm[i] = (sample * 0.56f * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            writeOneShot(pcm)
        }
    }

    fun playVictoryFanfare() {
        if (!sfxEnabled) return
        thread(isDaemon = true) {
            playToneSync(523.25, 110, 0.28f)
            playToneSync(659.25, 110, 0.29f)
            playToneSync(783.99, 120, 0.30f)
            playChordSync(listOf(523.25, 659.25, 783.99, 1046.50), 500, 0.35f)
        }
    }

    fun playFinishChime() {
        if (!sfxEnabled) return
        thread(isDaemon = true) {
            playToneSync(659.25, 130, 0.26f)
            playChordSync(listOf(523.25, 659.25, 783.99), 320, 0.28f)
        }
    }

    private fun playTone(freq: Double, durationMs: Int, volume: Float) {
        thread(isDaemon = true) { playToneSync(freq, durationMs, volume) }
    }

    private fun playToneLayered(freq1: Double, freq2: Double, durationMs: Int, volume: Float) {
        thread(isDaemon = true) { playChordSync(listOf(freq1, freq2), durationMs, volume) }
    }

    private fun playChordSyncAsync(freqs: List<Double>, durationMs: Int, volume: Float) {
        thread(isDaemon = true) { playChordSync(freqs, durationMs, volume) }
    }

    private fun playToneSync(freq: Double, durationMs: Int, volume: Float) {
        val count = ((sampleRate * durationMs) / 1000).coerceAtLeast(256)
        val pcm = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val attack = (t * 20f).coerceAtMost(1f)
            val env = attack * exp(-t * 1.8f)
            val s = sin(2.0 * PI * freq * i / sampleRate) * 0.82 +
                sin(4.0 * PI * freq * i / sampleRate) * 0.18
            pcm[i] = (s * env * volume * Short.MAX_VALUE).toInt().toShort()
        }
        writeOneShot(pcm)
    }

    private fun playChordSync(freqs: List<Double>, durationMs: Int, volume: Float) {
        val count = ((sampleRate * durationMs) / 1000).coerceAtLeast(256)
        val pcm = ShortArray(count)
        val inv = 1.0 / freqs.size.coerceAtLeast(1)
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val attack = (t * 22f).coerceAtMost(1f)
            val env = attack * exp(-t * 2.1f)
            var sum = 0.0
            for (f in freqs) {
                sum += sin(2.0 * PI * f * i / sampleRate) * 0.88 +
                    sin(4.0 * PI * f * i / sampleRate) * 0.12
            }
            pcm[i] = (sum * inv * env * volume * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        writeOneShot(pcm)
    }

    private fun writeOneShot(pcm: ShortArray) {
        runCatching {
            val track = AudioTrack.Builder()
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
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(pcm, 0, pcm.size)
            track.play()
            Thread.sleep((pcm.size * 1000L / sampleRate) + 40L)
            track.stop()
            track.release()
        }
    }
}
