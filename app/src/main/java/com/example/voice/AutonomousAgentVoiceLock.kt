package com.example.voice

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.speech.tts.TextToSpeech
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class RecordedVoiceClip(
    val pcmSamples: ShortArray,
    val wavBytes: ByteArray,
    val durationMs: Long,
    val voicedRms: Float
)

data class VoiceVerificationResult(
    val matched: Boolean,
    val score: Float,
    val reason: String,
    val wavBytes: ByteArray
)

/**
 * Pure Kotlin acoustic voiceprint DSP engine for on-device Voice Lock speaker verification.
 * Extracts an 18-dimensional speaker signature vector combining:
 * - Mean fundamental pitch F0 (normalized autocorrelation 70Hz..420Hz) & F0 stability
 * - Mean Zero-Crossing Rate & ZCR variance
 * - 12-band log-spectral envelope (vocal tract formant shape, normalized per-clip)
 * - Spectral centroid & rolloff
 */
object VoiceBiometricsEngine {
    const val SAMPLE_RATE = 16_000
    private const val FRAME_SIZE = 400 // 25ms
    private const val HOP_SIZE = 160   // 10ms
    private val BAND_FREQS_HZ = floatArrayOf(
        130f, 210f, 320f, 460f, 650f, 920f,
        1300f, 1850f, 2600f, 3600f, 4900f, 6500f
    )
    const val VECTOR_DIM = 18

    fun extractSignature(samples: ShortArray, sampleRate: Int = SAMPLE_RATE): FloatArray? {
        if (samples.size < FRAME_SIZE * 4) return null

        // Convert to normalized floats (-1..1) and compute per-frame energies
        val totalFrames = (samples.size - FRAME_SIZE) / HOP_SIZE + 1
        if (totalFrames < 6) return null

        val frameRms = FloatArray(totalFrames)
        var maxRms = 0f
        for (f in 0 until totalFrames) {
            val start = f * HOP_SIZE
            var sumSq = 0.0
            for (i in 0 until FRAME_SIZE) {
                val v = samples[start + i] / 32768.0
                sumSq += v * v
            }
            val rms = sqrt(sumSq / FRAME_SIZE).toFloat()
            frameRms[f] = rms
            if (rms > maxRms) maxRms = rms
        }

        // Reject silence / ambient noise
        if (maxRms < 0.015f) return null
        val energyThreshold = max(0.010f, maxRms * 0.22f)

        val window = FloatArray(FRAME_SIZE) { i ->
            (0.54 - 0.46 * cos(2.0 * PI * i / (FRAME_SIZE - 1))).toFloat()
        }

        val bandMeans = DoubleArray(BAND_FREQS_HZ.size)
        val pitchValues = mutableListOf<Double>()
        val zcrValues = mutableListOf<Double>()
        var centroidSum = 0.0
        var rolloffSum = 0.0
        var voicedCount = 0

        val frameFloats = FloatArray(FRAME_SIZE)
        for (f in 0 until totalFrames) {
            if (frameRms[f] < energyThreshold) continue
            voicedCount++
            val start = f * HOP_SIZE

            var zcr = 0
            var prevSign = samples[start] >= 0
            for (i in 0 until FRAME_SIZE) {
                val s = samples[start + i] / 32768f
                frameFloats[i] = s * window[i]
                val sign = samples[start + i] >= 0
                if (sign != prevSign) zcr++
                prevSign = sign
            }
            zcrValues.add(zcr.toDouble() / FRAME_SIZE)

            // Fundamental pitch via autocorrelation (70Hz..420Hz)
            val f0 = estimateFramePitchHz(frameFloats, sampleRate)
            if (f0 in 70.0..420.0) {
                pitchValues.add(f0)
            }

            // 12 Goertzel spectral bands
            val bandEnergies = DoubleArray(BAND_FREQS_HZ.size)
            var bandSum = 1e-9
            var weightedFreq = 0.0
            for (b in BAND_FREQS_HZ.indices) {
                val mag = goertzelMagnitude(frameFloats, BAND_FREQS_HZ[b], sampleRate)
                val logEnergy = ln(1.0 + mag * 100.0)
                bandEnergies[b] = logEnergy
                bandSum += mag
                weightedFreq += mag * BAND_FREQS_HZ[b]
            }

            // Normalize frame spectrum mean so mic gain doesn't shift profile
            val meanBand = bandEnergies.average()
            for (b in BAND_FREQS_HZ.indices) {
                bandMeans[b] += (bandEnergies[b] - meanBand)
            }

            centroidSum += (weightedFreq / bandSum) / 6500.0
            var cumEnergy = 0.0
            var rolloffBand = BAND_FREQS_HZ.last()
            for (b in BAND_FREQS_HZ.indices) {
                cumEnergy += kotlin.math.exp(bandEnergies[b]) - 1.0
                if (cumEnergy >= 0.85 * bandSum * 100.0) {
                    rolloffBand = BAND_FREQS_HZ[b]
                    break
                }
            }
            rolloffSum += rolloffBand / 6500.0
        }

        if (voicedCount < 8) return null

        val meanF0 = if (pitchValues.isNotEmpty()) pitchValues.average() else 145.0
        val stdF0 = if (pitchValues.size > 1) {
            sqrt(pitchValues.sumOf { (it - meanF0) * (it - meanF0) } / pitchValues.size)
        } else {
            15.0
        }
        val meanZcr = zcrValues.average()
        val stdZcr = if (zcrValues.size > 1) {
            sqrt(zcrValues.sumOf { (it - meanZcr) * (it - meanZcr) } / zcrValues.size)
        } else {
            0.02
        }

        val vec = FloatArray(VECTOR_DIM)
        // Pitch features (strongly speaker-distinctive, weighted cleanly)
        vec[0] = ((meanF0 - 70.0) / 350.0).toFloat() * 1.4f
        vec[1] = (stdF0 / 120.0).toFloat() * 0.7f
        vec[2] = (meanZcr * 4.0).toFloat()
        vec[3] = (stdZcr * 8.0).toFloat()
        vec[4] = (centroidSum / voicedCount).toFloat()
        vec[5] = (rolloffSum / voicedCount).toFloat()
        for (b in BAND_FREQS_HZ.indices) {
            vec[6 + b] = (bandMeans[b] / voicedCount).toFloat()
        }

        return l2Normalize(vec)
    }

    private fun estimateFramePitchHz(frame: FloatArray, sampleRate: Int): Double {
        val minLag = (sampleRate / 420.0).toInt().coerceAtLeast(16)
        val maxLag = (sampleRate / 70.0).toInt().coerceAtMost(frame.size - 2)
        if (maxLag <= minLag) return -1.0

        var energy0 = 0.0
        for (s in frame) energy0 += s * s
        if (energy0 < 1e-6) return -1.0

        var bestLag = -1
        var bestCorr = 0.35 // minimum periodicity threshold
        for (lag in minLag..maxLag) {
            var cross = 0.0
            var energyLag = 0.0
            val limit = frame.size - lag
            for (i in 0 until limit) {
                val a = frame[i].toDouble()
                val b = frame[i + lag].toDouble()
                cross += a * b
                energyLag += b * b
            }
            val norm = sqrt(energy0 * energyLag + 1e-12)
            val corr = cross / norm
            if (corr > bestCorr) {
                bestCorr = corr
                bestLag = lag
            }
        }
        return if (bestLag > 0) sampleRate.toDouble() / bestLag else -1.0
    }

    private fun goertzelMagnitude(frame: FloatArray, targetHz: Float, sampleRate: Int): Double {
        val omega = 2.0 * PI * targetHz / sampleRate
        val coeff = 2.0 * cos(omega)
        var sPrev = 0.0
        var sPrev2 = 0.0
        for (sample in frame) {
            val s = sample + coeff * sPrev - sPrev2
            sPrev2 = sPrev
            sPrev = s
        }
        val power = sPrev2 * sPrev2 + sPrev * sPrev - coeff * sPrev * sPrev2
        return sqrt(max(0.0, power)) / frame.size
    }

    fun l2Normalize(vec: FloatArray): FloatArray {
        var norm = 0.0
        for (v in vec) norm += v * v
        val denom = sqrt(norm).toFloat().coerceAtLeast(1e-6f)
        return FloatArray(vec.size) { i -> vec[i] / denom }
    }

    fun averageVectors(vectors: List<FloatArray>): FloatArray? {
        if (vectors.isEmpty()) return null
        val dim = vectors.first().size
        val sum = FloatArray(dim)
        for (v in vectors) {
            if (v.size != dim) continue
            for (i in 0 until dim) sum[i] += v[i]
        }
        return l2Normalize(sum)
    }

    fun compareSignatures(enrolled: FloatArray, probe: FloatArray): Float {
        if (enrolled.size != probe.size || enrolled.isEmpty()) return 0f
        var dot = 0.0
        var distSq = 0.0
        for (i in enrolled.indices) {
            dot += enrolled[i] * probe[i]
            val d = enrolled[i] - probe[i]
            distSq += d * d
        }
        val cosine = ((dot + 1.0) / 2.0).coerceIn(0.0, 1.0)
        val distScore = (1.0 / (1.0 + sqrt(distSq) * 1.15)).coerceIn(0.0, 1.0)
        // Focus mostly on cosine similarity in [-1..1] mapped cleanly
        val rawCosine = dot.coerceIn(0.0, 1.0)
        return ((rawCosine * 0.72) + (distScore * 0.28)).toFloat().coerceIn(0f, 1f)
    }

    fun encodeWavBytes(pcm: ShortArray, sampleRate: Int = SAMPLE_RATE): ByteArray {
        val dataSize = pcm.size * 2
        val byteRate = sampleRate * 2
        val out = ByteArrayOutputStream(44 + dataSize)

        fun writeAscii(s: String) = out.write(s.toByteArray(Charsets.US_ASCII))
        fun writeIntLE(v: Int) {
            out.write(v and 0xFF)
            out.write((v shr 8) and 0xFF)
            out.write((v shr 16) and 0xFF)
            out.write((v shr 24) and 0xFF)
        }
        fun writeShortLE(v: Int) {
            out.write(v and 0xFF)
            out.write((v shr 8) and 0xFF)
        }

        writeAscii("RIFF")
        writeIntLE(36 + dataSize)
        writeAscii("WAVE")
        writeAscii("fmt ")
        writeIntLE(16)          // PCM chunk size
        writeShortLE(1)         // AudioFormat = PCM
        writeShortLE(1)         // NumChannels = Mono
        writeIntLE(sampleRate)  // SampleRate
        writeIntLE(byteRate)    // ByteRate
        writeShortLE(2)         // BlockAlign
        writeShortLE(16)        // BitsPerSample
        writeAscii("data")
        writeIntLE(dataSize)
        for (s in pcm) {
            val v = s.toInt()
            out.write(v and 0xFF)
            out.write((v shr 8) and 0xFF)
        }
        return out.toByteArray()
    }
}

/**
 * Manages Owner Voice Lock enrollment, audio capture via AudioRecord,
 * acoustic voiceprint verification, and gated TextToSpeech answers.
 */
class VoiceLockManager(
    context: Context,
    private val userId: String
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Volatile
    private var stopCaptureRequested = false

    @Volatile
    private var ttsReady = false

    private val tts: TextToSpeech = TextToSpeech(appContext) { status ->
        ttsReady = status == TextToSpeech.SUCCESS
        if (ttsReady) {
            runCatching { tts.setLanguage(Locale.getDefault()) }
        }
    }

    private fun keyPrefix(suffix: String) = "voice_${userId}_$suffix"

    fun hasEnrolledVoiceprint(): Boolean = loadVoiceprint() != null

    fun isVoiceLockEnabled(): Boolean =
        hasEnrolledVoiceprint() && prefs.getBoolean(keyPrefix("enabled"), false)

    fun setVoiceLockEnabled(enabled: Boolean) {
        if (enabled && !hasEnrolledVoiceprint()) return
        prefs.edit().putBoolean(keyPrefix("enabled"), enabled).apply()
    }

    fun isRequireVoiceForText(): Boolean =
        prefs.getBoolean(keyPrefix("require_for_text"), true)

    fun setRequireVoiceForText(required: Boolean) {
        prefs.edit().putBoolean(keyPrefix("require_for_text"), required).apply()
    }

    fun isSpeakRepliesAloud(): Boolean =
        prefs.getBoolean(keyPrefix("speak_aloud"), true)

    fun setSpeakRepliesAloud(speak: Boolean) {
        prefs.edit().putBoolean(keyPrefix("speak_aloud"), speak).apply()
    }

    fun getThreshold(): Float =
        prefs.getFloat(keyPrefix("threshold"), 0.80f).coerceIn(0.65f, 0.94f)

    fun setThreshold(value: Float) {
        prefs.edit().putFloat(keyPrefix("threshold"), value.coerceIn(0.65f, 0.94f)).apply()
    }

    fun getEnrolledSampleCount(): Int =
        loadEnrollmentSamples().size

    fun clearEnrollment() {
        prefs.edit()
            .remove(keyPrefix("vector"))
            .remove(keyPrefix("samples"))
            .putBoolean(keyPrefix("enabled"), false)
            .apply()
    }

    fun requestStopCapture() {
        stopCaptureRequested = true
    }

    @SuppressLint("MissingPermission")
    suspend fun captureVoiceClip(
        maxDurationMs: Long = 3800L,
        onRmsLevel: (Float) -> Unit
    ): RecordedVoiceClip? = withContext(Dispatchers.IO) {
        stopCaptureRequested = false
        val sampleRate = VoiceBiometricsEngine.SAMPLE_RATE
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(sampleRate / 2)

        val recorder = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2
            )
        }.getOrNull() ?: return@withContext null

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { recorder.release() }
            return@withContext null
        }

        val collected = ArrayList<Short>(sampleRate * 4)
        val chunk = ShortArray(1024)
        val startMs = System.currentTimeMillis()
        var peakRms = 0f

        try {
            recorder.startRecording()
            while (!stopCaptureRequested && (System.currentTimeMillis() - startMs) < maxDurationMs) {
                val read = recorder.read(chunk, 0, chunk.size)
                if (read > 0) {
                    var sumSq = 0.0
                    for (i in 0 until read) {
                        val s = chunk[i]
                        collected.add(s)
                        val norm = s / 32768.0
                        sumSq += norm * norm
                    }
                    val rms = sqrt(sumSq / read).toFloat()
                    if (rms > peakRms) peakRms = rms
                    onRmsLevel((rms * 5f).coerceIn(0f, 1f))
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Audio capture error", e)
        } finally {
            runCatching { recorder.stop() }
            runCatching { recorder.release() }
            onRmsLevel(0f)
        }

        if (collected.isEmpty()) return@withContext null
        val pcm = collected.toShortArray()
        val wav = VoiceBiometricsEngine.encodeWavBytes(pcm, sampleRate)
        RecordedVoiceClip(
            pcmSamples = pcm,
            wavBytes = wav,
            durationMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L),
            voicedRms = peakRms
        )
    }

    fun addEnrollmentClip(clip: RecordedVoiceClip): Pair<Boolean, String> {
        val signature = VoiceBiometricsEngine.extractSignature(clip.pcmSamples)
            ?: return false to "Could not hear clear speech. Please speak closer to the mic for 2–3 seconds."

        val currentSamples = loadEnrollmentSamples().toMutableList()
        currentSamples.add(signature)
        saveEnrollmentSamples(currentSamples)

        if (currentSamples.size >= REQUIRED_SAMPLES) {
            val master = VoiceBiometricsEngine.averageVectors(currentSamples)
                ?: return false to "Could not compute voiceprint."
            saveVoiceprint(master)
            prefs.edit().putBoolean(keyPrefix("enabled"), true).apply()
            return true to "Owner Voiceprint saved (${currentSamples.size}/$REQUIRED_SAMPLES samples). Voice Lock is now ACTIVE!"
        }
        return true to "Recorded sample ${currentSamples.size}/$REQUIRED_SAMPLES. Speak again to complete enrollment."
    }

    fun verifyClip(clip: RecordedVoiceClip): VoiceVerificationResult {
        val enrolled = loadVoiceprint()
            ?: return VoiceVerificationResult(
                matched = true,
                score = 1f,
                reason = "No Voice Lock enrolled — open mode",
                wavBytes = clip.wavBytes
            )

        val probe = VoiceBiometricsEngine.extractSignature(clip.pcmSamples)
            ?: return VoiceVerificationResult(
                matched = false,
                score = 0f,
                reason = "No clear speech detected. Speak loudly and clearly.",
                wavBytes = clip.wavBytes
            )

        val score = VoiceBiometricsEngine.compareSignatures(enrolled, probe)
        val threshold = getThreshold()
        val matched = score >= threshold
        val pct = (score * 100f).toInt()
        val reqPct = (threshold * 100f).toInt()

        val reason = if (matched) {
            "Owner voice verified ($pct% match • threshold $reqPct%)"
        } else {
            "Voice Lock blocked speaker ($pct% match • needs $reqPct%+)"
        }

        return VoiceVerificationResult(
            matched = matched,
            score = score,
            reason = reason,
            wavBytes = clip.wavBytes
        )
    }

    fun speakAnswerIfPermitted(text: String, isOwnerVerified: Boolean) {
        if (!isSpeakRepliesAloud() || text.isBlank()) return
        if (isVoiceLockEnabled() && !isOwnerVerified) return
        if (!ttsReady) return
        runCatching {
            tts.speak(text.take(260), TextToSpeech.QUEUE_FLUSH, null, "autonomous_reply_${System.currentTimeMillis()}")
        }
    }

    fun stopSpeaking() {
        runCatching { tts.stop() }
    }

    fun shutdown() {
        runCatching {
            tts.stop()
            tts.shutdown()
        }
    }

    private fun saveVoiceprint(vector: FloatArray) {
        val arr = JSONArray()
        vector.forEach { arr.put(it.toDouble()) }
        prefs.edit().putString(keyPrefix("vector"), arr.toString()).apply()
    }

    private fun loadVoiceprint(): FloatArray? {
        val raw = prefs.getString(keyPrefix("vector"), null) ?: return null
        return runCatching {
            val arr = JSONArray(raw)
            FloatArray(arr.length()) { i -> arr.getDouble(i).toFloat() }
        }.getOrNull()
    }

    private fun saveEnrollmentSamples(samples: List<FloatArray>) {
        val outer = JSONArray()
        samples.takeLast(REQUIRED_SAMPLES).forEach { vec ->
            val inner = JSONArray()
            vec.forEach { inner.put(it.toDouble()) }
            outer.put(inner)
        }
        prefs.edit().putString(keyPrefix("samples"), outer.toString()).apply()
    }

    private fun loadEnrollmentSamples(): List<FloatArray> {
        val raw = prefs.getString(keyPrefix("samples"), null) ?: return emptyList()
        return runCatching {
            val outer = JSONArray(raw)
            (0 until outer.length()).map { i ->
                val inner = outer.getJSONArray(i)
                FloatArray(inner.length()) { j -> inner.getDouble(j).toFloat() }
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        private const val TAG = "VoiceLockManager"
        private const val PREFS_NAME = "autonomous_voice_lock_prefs"
        const val REQUIRED_SAMPLES = 3
    }
}
