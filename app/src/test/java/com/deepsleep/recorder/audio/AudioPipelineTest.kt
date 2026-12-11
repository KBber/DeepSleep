package com.deepsleep.recorder.audio

import com.deepsleep.recorder.data.AcousticTag
import com.deepsleep.recorder.data.SleepClip
import com.deepsleep.recorder.data.SleepSession
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files

class AudioPipelineTest {

    @Test
    fun `ringAudioBuffer preserves chronological order across wrap-around`() {
        val ring = RingAudioBuffer(capacitySamples = 10)
        ring.write(shortArrayOf(1, 2, 3, 4, 5, 6))
        assertArrayEquals(shortArrayOf(1, 2, 3, 4, 5, 6), ring.snapshot())

        // Wrap around capacity 10 -> total written 13 -> should retain 4..13
        ring.write(shortArrayOf(7, 8, 9, 10, 11, 12, 13))
        assertEquals(10, ring.size)
        assertArrayEquals(shortArrayOf(4, 5, 6, 7, 8, 9, 10, 11, 12, 13), ring.snapshot())

        ring.clear()
        assertEquals(0, ring.size)
        assertEquals(0, ring.snapshot().size)
    }

    @Test
    fun `wavFileWriter writes valid 44-byte RIFF header and round-trips PCM16`() {
        val tempDir = Files.createTempDirectory("deepsleep_wav_test").toFile()
        try {
            val wavFile = File(tempDir, "sample.wav")
            val samples = ShortArray(16_000) { idx -> ((idx % 200) - 100).times(120).toShort() }

            val summary = WavFileWriter(wavFile, sampleRate = 16_000).use { writer ->
                writer.writeSamples(samples)
                writer.finish(targetBars = 48)
            }

            assertEquals(16_000L, summary.totalSamples)
            assertEquals(1_000L, summary.durationMs)
            assertEquals(48, summary.waveformBars.size)
            assertEquals(44L + samples.size * 2L, wavFile.length())

            val raw = wavFile.readBytes()
            val header = ByteBuffer.wrap(raw, 0, 44).order(ByteOrder.LITTLE_ENDIAN)
            assertEquals("RIFF", String(raw, 0, 4))
            assertEquals(36 + samples.size * 2, header.getInt(4))
            assertEquals("WAVE", String(raw, 8, 4))
            assertEquals("data", String(raw, 36, 4))
            assertEquals(samples.size * 2, header.getInt(40))

            val roundTripped = WavFileWriter.readPcm16Mono(wavFile)
            assertArrayEquals(samples, roundTripped)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `speechSegmenter rejects short transient noise and preserves pre-roll on real speech`() {
        val tempDir = Files.createTempDirectory("deepsleep_seg_test").toFile()
        try {
            var fakeClock = 1_700_000_000_000L
            val savedClips = ArrayList<Pair<SleepClip, File>>()

            val config = SegmenterConfig(
                sampleRate = 16_000,
                frameSamples = 512,
                preBufferMs = 640, // 20 frames (10,240 samples) pre-buffer
                startThreshold = 0.55f,
                hysteresisMargin = 0.20f, // endThreshold = 0.35f
                minSpeechFrames = 8,
                trailingSilenceFrames = 10,
                minRmsGate = 200f
            )

            val segmenter = SpeechSegmenter(
                sessionDir = tempDir,
                initialConfig = config,
                clockMs = { fakeClock },
                onClipCompleted = { clip, file -> savedClips.add(clip to file) }
            )

            val quietFrame = ShortArray(512) { 40 }
            val loudVoiceFrame = ShortArray(512) { idx -> if (idx % 2 == 0) 3200 else -3200 }

            // 1. Feed 15 quiet frames -> fills pre-buffer
            repeat(15) {
                segmenter.processFrame(quietFrame, vadProb = 0.05f)
                fakeClock += 32L
            }
            assertEquals(SpeechSegmenter.State.IDLE, segmenter.state)

            // 2. Feed 4 loud frames (< minSpeechFrames=8) -> transient cough/tap should NOT record
            repeat(4) {
                segmenter.processFrame(loudVoiceFrame, vadProb = 0.80f)
                fakeClock += 32L
            }
            assertEquals(SpeechSegmenter.State.CANDIDATE, segmenter.state)

            // Drop back to quiet -> resets to IDLE without saving any file
            repeat(12) {
                segmenter.processFrame(quietFrame, vadProb = 0.04f)
                fakeClock += 32L
            }
            assertEquals(SpeechSegmenter.State.IDLE, segmenter.state)
            assertTrue(savedClips.isEmpty())

            // 3. Feed 25 sustained speech frames -> triggers RECORDING on frame 8 and continues
            repeat(25) {
                segmenter.processFrame(loudVoiceFrame, vadProb = 0.86f)
                fakeClock += 32L
            }
            assertEquals(SpeechSegmenter.State.RECORDING, segmenter.state)

            // 4. Hysteresis hold: probability dips to 0.42 (>= endThreshold 0.35) -> still RECORDING
            repeat(5) {
                segmenter.processFrame(loudVoiceFrame, vadProb = 0.42f)
                fakeClock += 32L
            }
            assertEquals(SpeechSegmenter.State.RECORDING, segmenter.state)

            // 5. Trailing silence for 10 frames (< 0.35) -> finalizes clip
            repeat(10) {
                segmenter.processFrame(quietFrame, vadProb = 0.03f)
                fakeClock += 32L
            }
            assertEquals(SpeechSegmenter.State.IDLE, segmenter.state)
            assertEquals(1, savedClips.size)

            val (clip, file) = savedClips.single()
            assertTrue(file.exists())
            assertEquals(AcousticTag.DREAM_TALK, clip.tag)
            // Expected total frames = 20 pre-roll (12 quiet + 8 candidate) + 17 remaining speech + 5 hysteresis + 10 trailing = 52 frames
            val recordedPcm = WavFileWriter.readPcm16Mono(file)
            assertEquals(52 * 512, recordedPcm.size)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `offlineAsrTextCleaner compacts Chinese spaces while keeping Latin word spacing`() {
        assertEquals(
            "今天晚上不要关灯",
            OfflineAsrEngine.cleanTranscriptText("  今 天   晚 上 不 要 关 灯 ")
        )
        assertEquals(
            "打开 AI 模式 hello world 测试",
            OfflineAsrEngine.cleanTranscriptText("打 开 AI 模 式 hello   world 测 试")
        )
        val quietScore = SleepSession.computeQuietnessScore(
            monitoredMinutes = 480,
            avgAmbientDbfs = -56f,
            clips = emptyList()
        )
        assertEquals(100, quietScore)
    }

    @Test
    fun `audioGainProcessor amplifies far-field whispers cleanly and soft-limits loud peaks`() {
        val processor = AudioGainProcessor()
        // Quiet bedside whisper (~80 PCM amplitude, -52 dBFS)
        val whisper = ShortArray(512) { 80 }
        val boosted = ShortArray(512)
        processor.applyGain(whisper, boosted, gainDb = 12f) // ~3.98x
        // 80 * 3.981 ≈ 318
        assertTrue("Expected boosted whisper >= 300, got ${boosted[0]}", boosted[0] in 305..330)

        // Sudden loud cough / door slam should soft-limit smoothly without wrapping/overflow
        val loud = ShortArray(512) { 25_000 }
        processor.applyGain(loud, boosted, gainDb = 24f)
        assertTrue("Soft-limited peak should stay in valid positive range", boosted[0] in 28_000..32_767)
    }
}
