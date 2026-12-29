package com.example.engine

import android.content.Context
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.example.data.EyeAttentionStatus
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Fully offline face-attention & double eye-blink detector powered by
 * CameraX + bundled Google ML Kit Face Detection (CLASSIFICATION_MODE_ALL).
 * Processes low-resolution frames in RAM only — no photos are ever saved or sent.
 */
class EyePauseDetector(
    private val context: Context,
    private val onStatusChanged: (EyeAttentionStatus) -> Unit,
    private val onDoubleBlink: () -> Unit,
) {
    private var cameraProvider: ProcessCameraProvider? = null
    private var analysisExecutor: ExecutorService? = null
    private var faceDetector: FaceDetector? = null
    private var isRunning = false
    private val isProcessingFrame = AtomicBoolean(false)
    private val lastAnalyzedMs = AtomicLong(0L)
    private val blinkDetector = BlinkActionDetector()

    private var lastFaceSeenMs = 0L
    private var currentStatus: EyeAttentionStatus = EyeAttentionStatus.OFF

    private var eyePauseEnabled: Boolean = false
    private var doubleBlinkEnabled: Boolean = false
    private var delayAwayMs: Long = 3_000L
    private var autoSleepEnabled: Boolean = true
    private val sleepThresholdMs: Long = 30_000L

    fun updateConfig(
        eyePauseEnabled: Boolean,
        doubleBlinkEnabled: Boolean,
        delaySec: Int,
        autoSleep: Boolean,
    ) {
        this.eyePauseEnabled = eyePauseEnabled
        this.doubleBlinkEnabled = doubleBlinkEnabled
        this.delayAwayMs = delaySec.coerceIn(2, 8) * 1_000L
        this.autoSleepEnabled = autoSleep
        if (!doubleBlinkEnabled) {
            blinkDetector.reset()
        }
    }

    fun start(lifecycleOwner: LifecycleOwner) {
        if (isRunning) return
        isRunning = true
        lastFaceSeenMs = System.currentTimeMillis()
        blinkDetector.reset()
        emitStatus(EyeAttentionStatus.SEARCHING)

        val options = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_NONE)
            .setContourMode(FaceDetectorOptions.CONTOUR_MODE_NONE)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
            .setMinFaceSize(0.2f)
            .build()
        faceDetector = FaceDetection.getClient(options)

        val executor = Executors.newSingleThreadExecutor()
        analysisExecutor = executor

        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener(
            {
                if (!isRunning) {
                    executor.shutdown()
                    return@addListener
                }
                runCatching {
                    val provider = providerFuture.get()
                    cameraProvider = provider

                    val resolutionSelector = ResolutionSelector.Builder()
                        .setResolutionStrategy(
                            ResolutionStrategy(
                                android.util.Size(320, 240),
                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER,
                            ),
                        )
                        .build()

                    val analysis = ImageAnalysis.Builder()
                        .setResolutionSelector(resolutionSelector)
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()

                    analysis.setAnalyzer(executor) { imageProxy ->
                        analyzeFrame(imageProxy)
                    }

                    val selector = if (provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    } else {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }

                    provider.unbindAll()
                    provider.bindToLifecycle(lifecycleOwner, selector, analysis)
                }.onFailure {
                    emitStatus(EyeAttentionStatus.OFF)
                    stop()
                }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    fun stop() {
        isRunning = false
        blinkDetector.reset()
        isProcessingFrame.set(false)
        runCatching { cameraProvider?.unbindAll() }
        cameraProvider = null
        runCatching { faceDetector?.close() }
        faceDetector = null
        analysisExecutor?.shutdown()
        analysisExecutor = null
        emitStatus(EyeAttentionStatus.OFF)
    }

    @OptIn(ExperimentalGetImage::class)
    private fun analyzeFrame(imageProxy: ImageProxy) {
        val detector = faceDetector
        val mediaImage = imageProxy.image
        if (!isRunning || detector == null || mediaImage == null) {
            imageProxy.close()
            return
        }

        val now = System.currentTimeMillis()
        // Use fast ~9 fps sampling when double-blink control is on; otherwise low-power ~1.5 fps
        val minIntervalMs = if (doubleBlinkEnabled) 110L else 650L
        if (now - lastAnalyzedMs.get() < minIntervalMs || !isProcessingFrame.compareAndSet(false, true)) {
            imageProxy.close()
            return
        }
        lastAnalyzedMs.set(now)

        val inputImage = try {
            InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
        } catch (_: Throwable) {
            isProcessingFrame.set(false)
            imageProxy.close()
            return
        }

        detector.process(inputImage)
            .addOnSuccessListener { faces ->
                if (!isRunning) return@addOnSuccessListener
                val frameTime = System.currentTimeMillis()
                val primaryFace = faces.firstOrNull()
                if (primaryFace != null) {
                    lastFaceSeenMs = frameTime
                    emitStatus(EyeAttentionStatus.WATCHING)

                    if (doubleBlinkEnabled) {
                        val triggered = blinkDetector.onEyeProbabilities(
                            leftOpenProb = primaryFace.leftEyeOpenProbability,
                            rightOpenProb = primaryFace.rightEyeOpenProbability,
                            nowMs = frameTime,
                        )
                        if (triggered) {
                            ContextCompat.getMainExecutor(context).execute {
                                if (isRunning && doubleBlinkEnabled) {
                                    onDoubleBlink()
                                }
                            }
                        }
                    }
                } else {
                    blinkDetector.reset()
                    if (eyePauseEnabled) {
                        val awayFor = frameTime - lastFaceSeenMs
                        when {
                            autoSleepEnabled && awayFor >= sleepThresholdMs -> emitStatus(EyeAttentionStatus.AUTO_SLEEP)
                            awayFor >= delayAwayMs -> emitStatus(EyeAttentionStatus.PAUSED_AWAY)
                            else -> emitStatus(EyeAttentionStatus.SEARCHING)
                        }
                    } else {
                        emitStatus(EyeAttentionStatus.SEARCHING)
                    }
                }
            }
            .addOnCompleteListener {
                isProcessingFrame.set(false)
                imageProxy.close()
            }
    }

    private fun emitStatus(status: EyeAttentionStatus) {
        if (currentStatus == status) return
        currentStatus = status
        ContextCompat.getMainExecutor(context).execute {
            onStatusChanged(status)
        }
    }
}
