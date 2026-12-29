package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.media.FaceDetector
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.example.data.EyeAttentionStatus
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong

/**
 * Lightweight, fully offline face-attention detector powered by CameraX + android.media.FaceDetector.
 * Processes tiny low-res grayscale frames in RAM only — no photos are ever saved or transmitted.
 */
class EyePauseDetector(
    private val context: Context,
    private val onStatusChanged: (EyeAttentionStatus) -> Unit,
) {
    private var cameraProvider: ProcessCameraProvider? = null
    private var analysisExecutor: ExecutorService? = null
    private var isRunning = false
    private val lastAnalyzedMs = AtomicLong(0L)
    private var lastFaceSeenMs = 0L
    private var currentStatus: EyeAttentionStatus = EyeAttentionStatus.OFF

    private var delayAwayMs: Long = 3_000L
    private var autoSleepEnabled: Boolean = true
    private val sleepThresholdMs: Long = 30_000L

    fun updateConfig(delaySec: Int, autoSleep: Boolean) {
        delayAwayMs = delaySec.coerceIn(2, 8) * 1_000L
        autoSleepEnabled = autoSleep
    }

    fun start(lifecycleOwner: LifecycleOwner) {
        if (isRunning) return
        isRunning = true
        lastFaceSeenMs = System.currentTimeMillis()
        emitStatus(EyeAttentionStatus.SEARCHING)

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
        runCatching { cameraProvider?.unbindAll() }
        cameraProvider = null
        analysisExecutor?.shutdown()
        analysisExecutor = null
        emitStatus(EyeAttentionStatus.OFF)
    }

    private fun analyzeFrame(imageProxy: ImageProxy) {
        try {
            val now = System.currentTimeMillis()
            // Sample ~1.5x per second to keep battery usage minimal
            if (now - lastAnalyzedMs.get() < 650L) return
            lastAnalyzedMs.set(now)

            val bitmap = yPlaneToGrayscaleRgb565(imageProxy)
            val faceFound = if (bitmap != null) {
                try {
                    detectFace(bitmap)
                } finally {
                    bitmap.recycle()
                }
            } else {
                false
            }

            if (faceFound) {
                lastFaceSeenMs = now
                emitStatus(EyeAttentionStatus.WATCHING)
            } else {
                val awayFor = now - lastFaceSeenMs
                when {
                    autoSleepEnabled && awayFor >= sleepThresholdMs -> emitStatus(EyeAttentionStatus.AUTO_SLEEP)
                    awayFor >= delayAwayMs -> emitStatus(EyeAttentionStatus.PAUSED_AWAY)
                    else -> emitStatus(EyeAttentionStatus.SEARCHING)
                }
            }
        } catch (_: Throwable) {
            // Safely ignore occasional frame decoding errors
        } finally {
            imageProxy.close()
        }
    }

    private fun detectFace(bitmap: Bitmap): Boolean {
        // FaceDetector requires even width
        val safeBitmap = if (bitmap.width % 2 != 0) {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width - 1, bitmap.height)
        } else {
            bitmap
        }
        return try {
            val detector = FaceDetector(safeBitmap.width, safeBitmap.height, 1)
            val faces = arrayOfNulls<FaceDetector.Face>(1)
            val count = detector.findFaces(safeBitmap, faces)
            count > 0 && (faces[0]?.confidence() ?: 0f) >= 0.3f
        } finally {
            if (safeBitmap !== bitmap) safeBitmap.recycle()
        }
    }

    private fun yPlaneToGrayscaleRgb565(imageProxy: ImageProxy): Bitmap? {
        val plane = imageProxy.planes.firstOrNull() ?: return null
        val buffer = plane.buffer
        val width = imageProxy.width
        val height = imageProxy.height
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride

        // Downscale by 2 for faster detection & minimal RAM
        val step = if (width > 240) 2 else 1
        val outW = (width / step).let { if (it % 2 == 0) it else it - 1 }
        val outH = height / step
        if (outW < 32 || outH < 32) return null

        val pixels = IntArray(outW * outH)
        buffer.rewind()
        val limit = buffer.limit()
        var outIndex = 0
        for (y in 0 until outH) {
            val rowOffset = (y * step) * rowStride
            for (x in 0 until outW) {
                val idx = rowOffset + (x * step) * pixelStride
                val luma = if (idx in 0 until limit) buffer.get(idx).toInt() and 0xFF else 0
                pixels[outIndex++] = (0xFF shl 24) or (luma shl 16) or (luma shl 8) or luma
            }
        }

        val raw = Bitmap.createBitmap(pixels, outW, outH, Bitmap.Config.RGB_565)
        val rotation = imageProxy.imageInfo.rotationDegrees.toFloat()
        if (rotation == 0f) return raw

        val matrix = Matrix().apply {
            postRotate(rotation)
        }
        val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        if (rotated !== raw) raw.recycle()
        return rotated
    }

    private fun emitStatus(status: EyeAttentionStatus) {
        if (currentStatus == status) return
        currentStatus = status
        ContextCompat.getMainExecutor(context).execute {
            onStatusChanged(status)
        }
    }
}
