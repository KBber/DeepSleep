package com.deepsleep.recorder.audio

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import android.content.Context
import java.nio.FloatBuffer
import java.nio.LongBuffer

interface VadInferenceEngine : AutoCloseable {
    fun processFrame(pcm512: ShortArray): Float
    fun resetState()
}

/**
 * End-side ONNX Runtime wrapper for Silero VAD v5 (16kHz).
 *
 * Silero VAD v5 tensor contract @ 16kHz:
 * - input  : float32[1, 576] = 64 context samples from end of previous frame + 512 current frame samples
 * - state  : float32[2, 1, 128] = combined RNN hidden state
 * - sr     : int64[] (0-D scalar) or int64[1], auto-detected from model metadata
 * - output : float32[1, 1] -> voice probability in [0.0, 1.0]
 * - stateN : float32[2, 1, 128] -> updated RNN hidden state
 */
class SileroVadEngine(
    context: Context,
    assetPath: String = "models/silero_vad.onnx"
) : VadInferenceEngine {

    companion object {
        const val SAMPLE_RATE = 16_000L
        const val FRAME_SAMPLES = 512
        const val CONTEXT_SAMPLES = 64
        const val WINDOW_SAMPLES = CONTEXT_SAMPLES + FRAME_SAMPLES // 576
        const val STATE_ELEMENTS = 2 * 1 * 128 // 256
        private const val SILENCE_DRIFT_RESET_FRAMES = 312 // ~10s of continuous deep silence (312 * 32ms)
    }

    private val ortEnv: OrtEnvironment = OrtEnvironment.getEnvironment()
    private val ortSession: OrtSession
    private val srTensor: OnnxTensor

    private val contextWindow = FloatArray(CONTEXT_SAMPLES)
    private val inputWindow = FloatArray(WINDOW_SAMPLES)
    private val inputBuffer: FloatBuffer = FloatBuffer.wrap(inputWindow)

    private val stateArray = FloatArray(STATE_ELEMENTS)
    private val stateBuffer: FloatBuffer = FloatBuffer.wrap(stateArray)

    private val inputShape = longArrayOf(1L, WINDOW_SAMPLES.toLong())
    private val stateShape = longArrayOf(2L, 1L, 128L)

    private var continuousQuietFrames = 0
    private var closed = false

    init {
        val modelBytes = context.assets.open(assetPath).use { it.readBytes() }
        val opts = OrtSession.SessionOptions().apply {
            setIntraOpNumThreads(1)
            setInterOpNumThreads(1)
            setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
        }
        ortSession = ortEnv.createSession(modelBytes, opts)

        // Inspect 'sr' input tensor rank (0-D scalar in official Silero VAD v5.1+, or 1-D [1] in custom exports)
        val srInfo = ortSession.inputInfo["sr"]?.info as? TensorInfo
        val srShape = if (srInfo != null && srInfo.shape.isNotEmpty()) {
            longArrayOf(1L)
        } else {
            longArrayOf()
        }
        srTensor = OnnxTensor.createTensor(
            ortEnv,
            LongBuffer.wrap(longArrayOf(SAMPLE_RATE)),
            srShape
        )
    }

    override fun processFrame(pcm512: ShortArray): Float {
        if (closed) return 0f
        require(pcm512.size >= FRAME_SAMPLES) {
            "Silero VAD v5 @ 16kHz requires $FRAME_SAMPLES samples per frame, got ${pcm512.size}"
        }

        // 1. Prepend 64-sample context from previous frame
        System.arraycopy(contextWindow, 0, inputWindow, 0, CONTEXT_SAMPLES)

        // 2. Normalize current 512 PCM16 samples to [-1.0, 1.0]
        for (i in 0 until FRAME_SAMPLES) {
            inputWindow[CONTEXT_SAMPLES + i] = pcm512[i] / 32768.0f
        }

        // 3. Save tail 64 samples as context for next frame
        System.arraycopy(
            inputWindow,
            WINDOW_SAMPLES - CONTEXT_SAMPLES,
            contextWindow,
            0,
            CONTEXT_SAMPLES
        )

        inputBuffer.rewind()
        stateBuffer.rewind()

        var prob = 0f
        OnnxTensor.createTensor(ortEnv, inputBuffer, inputShape).use { inputTensor ->
            OnnxTensor.createTensor(ortEnv, stateBuffer, stateShape).use { stateTensor ->
                val inputs = mapOf(
                    "input" to inputTensor,
                    "state" to stateTensor,
                    "sr" to srTensor
                )
                ortSession.run(inputs).use { result ->
                    val outTensor = result[0] as OnnxTensor
                    val outBuf = outTensor.floatBuffer
                    prob = if (outBuf.remaining() > 0) outBuf.get(0).coerceIn(0f, 1f) else 0f

                    val nextStateTensor = result[1] as OnnxTensor
                    val nextStateBuf = nextStateTensor.floatBuffer
                    if (nextStateBuf.remaining() >= STATE_ELEMENTS) {
                        nextStateBuf.get(stateArray, 0, STATE_ELEMENTS)
                    }
                }
            }
        }

        // Periodically reset hidden state during prolonged deep silence (>10s) to avoid multi-hour FP drift
        if (prob < 0.12f) {
            continuousQuietFrames++
            if (continuousQuietFrames >= SILENCE_DRIFT_RESET_FRAMES) {
                resetState()
            }
        } else {
            continuousQuietFrames = 0
        }

        return prob
    }

    override fun resetState() {
        contextWindow.fill(0f)
        stateArray.fill(0f)
        continuousQuietFrames = 0
    }

    override fun close() {
        if (!closed) {
            closed = true
            runCatching { srTensor.close() }
            runCatching { ortSession.close() }
        }
    }
}
