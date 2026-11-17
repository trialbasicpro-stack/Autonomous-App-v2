package com.example

import com.example.voice.VoiceBiometricsEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class VoiceBiometricsTest {

    private fun synthesizeVoice(
        fundamentalHz: Double,
        formantBoostHz: Double,
        durationSec: Double = 1.2
    ): ShortArray {
        val sr = VoiceBiometricsEngine.SAMPLE_RATE
        val n = (sr * durationSec).toInt()
        return ShortArray(n) { i ->
            val t = i.toDouble() / sr
            val s = 0.45 * sin(2.0 * PI * fundamentalHz * t) +
                0.30 * sin(2.0 * PI * (fundamentalHz * 2.0) * t) +
                0.25 * sin(2.0 * PI * formantBoostHz * t)
            (s * 14000.0).toInt().toShort()
        }
    }

    @Test
    fun `extractSignature rejects silent input`() {
        val silence = ShortArray(VoiceBiometricsEngine.SAMPLE_RATE)
        assertNull(VoiceBiometricsEngine.extractSignature(silence))
    }

    @Test
    fun `same speaker matches higher than different speaker`() {
        val ownerSample1 = synthesizeVoice(125.0, 620.0)
        val ownerSample2 = synthesizeVoice(127.0, 635.0)
        val strangerSample = synthesizeVoice(245.0, 1950.0)

        val enrolled = VoiceBiometricsEngine.averageVectors(
            listOfNotNull(
                VoiceBiometricsEngine.extractSignature(ownerSample1),
                VoiceBiometricsEngine.extractSignature(ownerSample2)
            )
        )
        assertNotNull(enrolled)

        val probeOwner = VoiceBiometricsEngine.extractSignature(synthesizeVoice(126.0, 628.0))
        val probeStranger = VoiceBiometricsEngine.extractSignature(strangerSample)
        assertNotNull(probeOwner)
        assertNotNull(probeStranger)

        val ownerScore = VoiceBiometricsEngine.compareSignatures(enrolled!!, probeOwner!!)
        val strangerScore = VoiceBiometricsEngine.compareSignatures(enrolled, probeStranger!!)

        assertTrue("Owner score ($ownerScore) should exceed 0.85", ownerScore > 0.85f)
        assertTrue(
            "Owner score ($ownerScore) must exceed stranger score ($strangerScore)",
            ownerScore > strangerScore
        )
    }

    @Test
    fun `encodeWavBytes writes valid RIFF WAVE header`() {
        val pcm = ShortArray(800) { 1000 }
        val wav = VoiceBiometricsEngine.encodeWavBytes(pcm)
        assertEquals(44 + pcm.size * 2, wav.size)
        assertEquals('R', wav[0].toInt().toChar())
        assertEquals('I', wav[1].toInt().toChar())
        assertEquals('F', wav[2].toInt().toChar())
        assertEquals('F', wav[3].toInt().toChar())
        assertEquals('W', wav[8].toInt().toChar())
        assertEquals('A', wav[9].toInt().toChar())
        assertEquals('V', wav[10].toInt().toChar())
        assertEquals('E', wav[11].toInt().toChar())
    }
}
