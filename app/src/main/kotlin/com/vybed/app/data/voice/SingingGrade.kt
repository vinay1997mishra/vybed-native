package com.vybed.app.data.voice

import io.livekit.android.audio.AudioProcessorInterface
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Singing grade indicator (Mr. Wrong, 2026-12-13) — StarMaker jaisa
 * grade, lekin sirf apni VOICE par: analysis mic capture stream par
 * hota hai ([SingingCaptureProcessor] = capture post-processor), BGM /
 * music player ki stream analysis me kabhi nahi aati. Music speaker se
 * baj raha ho to echo-canceller ke baad wali voice hi yahan aati hai.
 *
 * Sach note: gaane ki reference pitch line app ke paas nahi hai, isliye
 * grade sur ki safai par hai — pitch kitni saaf (confidence) aur kitni
 * sthir (stability) hai. Chup / shor par grade nahi banta.
 */

/** Ek analysis frame ka result. */
data class PitchFrame(
    /** Pitch Hz me, 0 = voiced nahi. */
    val pitchHz: Double,
    /** 0..1 — pitch kitni saaf mili. */
    val confidence: Double,
    /** 0..1 RMS level. */
    val level: Double,
) {
    val voiced: Boolean get() = pitchHz > 0.0 && confidence >= MIN_VOICED_CONFIDENCE

    companion object {
        const val MIN_VOICED_CONFIDENCE: Double = 0.62
    }
}

/** UI ko dikhne wala grade state. */
data class SingingGradeState(
    /** "S" / "A" / "B" / "C". */
    val grade: String,
    /** 0..100. */
    val score: Int,
    /** Abhi ki pitch ka note naam, jaise "A4". */
    val note: String,
    /** Lagatar kitni der se voiced singing chal rahi hai (ms). */
    val voicedMs: Long,
)

/** Pitch (Hz) -> note naam ("A4"). Pitch <= 0 par khaali. */
fun noteNameForPitch(pitchHz: Double): String {
    if (pitchHz <= 0.0) return ""
    val names = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    val midi = (69 + 12 * log2(pitchHz / 440.0)).roundToInt()
    val name = names[((midi % 12) + 12) % 12]
    val octave = midi / 12 - 1
    return "$name$octave"
}

/** Score (0..100) -> grade letter. */
fun gradeLetterForScore(score: Int): String = when {
    score >= 85 -> "S"
    score >= 70 -> "A"
    score >= 55 -> "B"
    else -> "C"
}

/**
 * Normalized autocorrelation pitch detector — pure, JVM testable.
 * [samples] -1..1 float, [sampleRateHz] usi ki rate. Chup / shor /
 * bahut halki awaz par pitch 0 aata hai (grade nahi banta).
 */
fun detectPitch(samples: FloatArray, sampleRateHz: Int): PitchFrame {
    if (samples.size < 256 || sampleRateHz <= 0) return PitchFrame(0.0, 0.0, 0.0)
    var sumSquares = 0.0
    for (s in samples) sumSquares += s.toDouble() * s
    val rms = sqrt(sumSquares / samples.size)
    // Bahut halki awaz = singing nahi (background / music bleed gate).
    if (rms < 0.012) return PitchFrame(0.0, 0.0, rms)

    val minPeriod = (sampleRateHz / MAX_PITCH_HZ).toInt().coerceAtLeast(2)
    val maxPeriod = (sampleRateHz / MIN_PITCH_HZ).toInt()
        .coerceAtMost(samples.size / 2)
    if (maxPeriod <= minPeriod) return PitchFrame(0.0, 0.0, rms)

    // Mean hatao taaki DC offset autocorrelation na bigade.
    var mean = 0.0
    for (s in samples) mean += s
    mean /= samples.size

    var bestPeriod = -1
    var bestCorrelation = 0.0
    val correlations = DoubleArray(maxPeriod + 1)
    for (period in minPeriod..maxPeriod) {
        var numerator = 0.0
        var energyA = 0.0
        var energyB = 0.0
        val limit = samples.size - period
        for (i in 0 until limit) {
            val a = samples[i] - mean
            val b = samples[i + period] - mean
            numerator += a * b
            energyA += a * a
            energyB += b * b
        }
        val denominator = sqrt(energyA * energyB)
        val correlation = if (denominator > 0.0) numerator / denominator else 0.0
        correlations[period] = correlation
        if (correlation > bestCorrelation) {
            bestCorrelation = correlation
            bestPeriod = period
        }
    }
    if (bestPeriod < 0 || bestCorrelation < PitchFrame.MIN_VOICED_CONFIDENCE) {
        return PitchFrame(0.0, bestCorrelation.coerceIn(0.0, 1.0), rms)
    }
    // Octave galti roko: saaf sur par bade period (neeche octave) ki
    // correlation bhi ~1 hoti hai, isliye sabse chhota local peak jo
    // best ke lagbhag barabar ho wahi asal period hai.
    var period = bestPeriod
    val peakThreshold = maxOf(0.85, bestCorrelation - 0.03)
    for (candidate in (minPeriod + 1) until maxPeriod) {
        if (correlations[candidate] >= peakThreshold &&
            correlations[candidate] >= correlations[candidate - 1] &&
            correlations[candidate] >= correlations[candidate + 1]
        ) {
            period = candidate
            break
        }
    }
    // Parabolic interpolation — period ko fractional karke pitch saaf.
    var refinedPeriod = period.toDouble()
    if (period in (minPeriod + 1) until maxPeriod) {
        val alpha = correlations[period - 1]
        val beta = correlations[period]
        val gamma = correlations[period + 1]
        val shiftDenominator = alpha - 2 * beta + gamma
        if (abs(shiftDenominator) > 1e-9) {
            refinedPeriod += 0.5 * (alpha - gamma) / shiftDenominator
        }
    }
    val pitchHz = sampleRateHz / refinedPeriod
    if (pitchHz < MIN_PITCH_HZ || pitchHz > MAX_PITCH_HZ) {
        return PitchFrame(0.0, bestCorrelation.coerceIn(0.0, 1.0), rms)
    }
    return PitchFrame(pitchHz, bestCorrelation.coerceIn(0.0, 1.0), rms)
}

private const val MIN_PITCH_HZ: Double = 70.0
private const val MAX_PITCH_HZ: Double = 1000.0

/**
 * Rolling grade tracker — pure, JVM testable. Har analysis frame
 * [onFrame] ko do; voiced singing lagatar chale tabhi grade state
 * banta hai, chup hote hi state gayab (null).
 *
 * Score = pitch confidence (60%) + sur ki sthirta (40%). Note badalna
 * (melody) sthirta nahi girata — sirf chhota jitter (sur ka kaanpna)
 * girata hai.
 */
class SingingGradeTracker(
    /** Ek frame kitne ms ka hai (analysis cadence). */
    private val frameMs: Long = 80L,
) {
    private var voicedMs: Long = 0L
    private var silentMs: Long = 0L
    private var confidenceEma: Double = 0.0
    private var stabilityEma: Double = 1.0
    private var lastPitchHz: Double = 0.0
    private var scoreEma: Double = 0.0

    /** Sab saaf karke shuru se (mute / seat chhoda / room chhoda). */
    fun reset() {
        voicedMs = 0L
        silentMs = 0L
        confidenceEma = 0.0
        stabilityEma = 1.0
        lastPitchHz = 0.0
        scoreEma = 0.0
    }

    /**
     * Frame do, grade state lo. Grade tabhi milta hai jab voiced
     * singing kam se kam [MIN_VOICED_MS] lagatar chali ho; usse pehle
     * aur chup hone par null.
     */
    fun onFrame(frame: PitchFrame): SingingGradeState? {
        if (!frame.voiced) {
            silentMs += frameMs
            if (silentMs >= SILENCE_RESET_MS) reset()
            return if (voicedMs >= MIN_VOICED_MS && silentMs < SILENCE_RESET_MS) {
                currentState(frame)
            } else {
                null
            }
        }
        silentMs = 0L
        voicedMs += frameMs
        confidenceEma = if (confidenceEma == 0.0) {
            frame.confidence
        } else {
            confidenceEma * 0.8 + frame.confidence * 0.2
        }
        if (lastPitchHz > 0.0) {
            val cents = abs(1200.0 * log2(frame.pitchHz / lastPitchHz))
            // 150 cents se bada jump = note badla (melody), jitter nahi.
            if (cents <= 150.0) {
                val stability = (1.0 - (cents / 100.0)).coerceIn(0.0, 1.0)
                stabilityEma = stabilityEma * 0.8 + stability * 0.2
            }
        }
        lastPitchHz = frame.pitchHz
        val rawScore = (confidenceEma * 0.6 + stabilityEma * 0.4) * 100.0
        scoreEma = if (scoreEma == 0.0) rawScore else scoreEma * 0.7 + rawScore * 0.3
        if (voicedMs < MIN_VOICED_MS) return null
        return currentState(frame)
    }

    private fun currentState(frame: PitchFrame): SingingGradeState {
        val score = scoreEma.roundToInt().coerceIn(0, 100)
        return SingingGradeState(
            grade = gradeLetterForScore(score),
            score = score,
            note = noteNameForPitch(if (frame.pitchHz > 0) frame.pitchHz else lastPitchHz),
            voicedMs = voicedMs,
        )
    }

    companion object {
        /** Grade dikhne se pehle itni lagatar voiced singing chahiye. */
        const val MIN_VOICED_MS: Long = 640L

        /** Itni der chup = grade gayab, tracker reset. */
        const val SILENCE_RESET_MS: Long = 1200L
    }
}

/**
 * Mic capture stream par chalne wala processor. Buffer ko kabhi
 * badalta nahi — sirf padhta hai, isliye bheji jaane wali voice par
 * koi asar nahi. BGM/music is stream me hai hi nahi, isliye indicator
 * sirf voice par lagta hai.
 *
 * Buffer layout (WebRTC APM): int16 samples, pehla band pehle —
 * pehle [numFrames] samples sabse neeche wala band (voice ka
 * fundamental wahi hota hai), uski rate sampleRate/numBands.
 */
class SingingCaptureProcessor(
    private val onGrade: (SingingGradeState?) -> Unit,
) : AudioProcessorInterface {

    private val tracker = SingingGradeTracker()
    private var sampleRateHz: Int = 48000
    private var numChannels: Int = 1

    // Ring buffer: aakhri ~256ms ke samples (16kHz par 4096).
    private val ring = FloatArray(RING_SIZE)
    private var ringWrite: Int = 0
    private var ringFilled: Int = 0
    private var framesSinceAnalysis: Int = 0

    @Volatile
    var enabled: Boolean = false

    // Singing effects (Mr. Wrong: bass aur sab ka option) — 0 = band.
    // Bheji jaane wali voice par lagte hain; grade analysis hamesha
    // asal (bina effect wali) voice par hota hai.
    @Volatile var bassBoost: Float = 0f
    @Volatile var trebleBoost: Float = 0f
    @Volatile var echoMix: Float = 0f

    private var lowpassState: Float = 0f
    private val echoRing = FloatArray(ECHO_RING_SIZE)
    private var echoWrite: Int = 0

    override fun isEnabled(): Boolean = enabled

    override fun getName(): String = "singing-grade"

    override fun initializeAudioProcessing(sampleRateHz: Int, numChannels: Int) {
        this.sampleRateHz = sampleRateHz
        this.numChannels = numChannels.coerceAtLeast(1)
        resetBuffers()
    }

    override fun resetAudioProcessing(newRate: Int) {
        sampleRateHz = newRate
        resetBuffers()
    }

    /** Grade saaf karo (mute / seat chhoda) — UI ko null jayega. */
    fun resetGrade() {
        tracker.reset()
        resetBuffers()
        onGrade(null)
    }

    private fun resetBuffers() {
        ringWrite = 0
        ringFilled = 0
        framesSinceAnalysis = 0
    }

    override fun processAudio(numBands: Int, numFrames: Int, buffer: ByteBuffer) {
        if (numFrames <= 0) return
        val effectsOn = bassBoost > 0f || trebleBoost > 0f || echoMix > 0f
        if (!enabled && !effectsOn) return
        runCatching {
            val duplicate = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
            val shorts = duplicate.asShortBuffer()
            val available = minOf(numFrames, shorts.remaining())
            for (i in 0 until available) {
                ring[ringWrite] = shorts.get(i) / 32768f
                ringWrite = (ringWrite + 1) % RING_SIZE
                if (ringFilled < RING_SIZE) ringFilled++
            }
            if (effectsOn) applyEffects(shorts)
            if (!enabled) return
            framesSinceAnalysis++
            // Har ~80ms analysis (10ms ke 8 frame) — CPU halka rahe.
            if (framesSinceAnalysis < ANALYSIS_EVERY_FRAMES) return
            framesSinceAnalysis = 0
            if (ringFilled < WINDOW_SIZE) return
            val window = FloatArray(WINDOW_SIZE)
            val start = (ringWrite - WINDOW_SIZE + RING_SIZE) % RING_SIZE
            for (i in 0 until WINDOW_SIZE) {
                window[i] = ring[(start + i) % RING_SIZE]
            }
            val bandRate = (sampleRateHz / numBands.coerceAtLeast(1))
                .coerceAtLeast(8000)
            onGrade(tracker.onFrame(detectPitch(window, bandRate)))
        }
    }

    /**
     * Bass / treble / echo bheji jaane wali voice par. Halka DSP hai —
     * bass = neeche wali awaz badhao, treble = upar wali, echo =
     * ~180ms peeche wali awaz halki si mila do.
     */
    private fun applyEffects(shorts: java.nio.ShortBuffer) {
        val total = shorts.remaining()
        val echoDelay = (sampleRateHz * 180 / 1000).coerceIn(1, ECHO_RING_SIZE - 1)
        for (i in 0 until total) {
            val input = shorts.get(i) / 32768f
            // One-pole lowpass (~200Hz ke aas-paas ka hissa).
            lowpassState += 0.08f * (input - lowpassState)
            var output = input +
                bassBoost * 1.2f * lowpassState +
                trebleBoost * 0.8f * (input - lowpassState)
            if (echoMix > 0f) {
                val delayed = echoRing[(echoWrite - echoDelay + ECHO_RING_SIZE) % ECHO_RING_SIZE]
                output += echoMix * 0.45f * delayed
                echoRing[echoWrite] = output.coerceIn(-1f, 1f)
                echoWrite = (echoWrite + 1) % ECHO_RING_SIZE
            }
            shorts.put(i, (output.coerceIn(-1f, 1f) * 32767f).toInt().toShort())
        }
    }

    private companion object {
        const val ECHO_RING_SIZE: Int = 16384
        const val RING_SIZE: Int = 4096
        const val WINDOW_SIZE: Int = 1024
        const val ANALYSIS_EVERY_FRAMES: Int = 8
    }
}

/** Cents me do pitch ka farq (test / debug ke liye). */
internal fun centsBetween(aHz: Double, bHz: Double): Double =
    if (aHz <= 0.0 || bHz <= 0.0) 0.0 else 1200.0 * log2(bHz / aHz)

/** Note number se pitch (test ke liye). */
internal fun pitchForMidi(midi: Int): Double = 440.0 * 2.0.pow((midi - 69) / 12.0)
