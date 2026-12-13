package com.example.camera

import android.content.Context
import android.util.Log
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraControl
import androidx.camera.core.CameraInfo
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.MeteringPointFactory
import androidx.camera.core.Preview
import androidx.camera.core.TorchState
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.io.File
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

enum class FlashMode {
    OFF,
    ON,
    AUTO,
    TORCH
}

class CameraManager(private val context: Context) {
    private val tag = "CameraManager"
    private val executor = Executors.newSingleThreadExecutor()

    private var cameraProvider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var imageCapture: ImageCapture? = null
    private var preview: Preview? = null

    var lensFacing: Int = CameraSelector.LENS_FACING_BACK
        private set
    var currentFlashMode: FlashMode = FlashMode.AUTO
        private set
    var currentAspectRatio: Int = AspectRatio.RATIO_4_3
        private set

    suspend fun getCameraProvider(): ProcessCameraProvider =
        suspendCancellableCoroutine { continuation ->
            val future = ProcessCameraProvider.getInstance(context)
            future.addListener({
                try {
                    val provider = future.get()
                    cameraProvider = provider
                    continuation.resume(provider)
                } catch (e: Exception) {
                    continuation.resumeWithException(e)
                }
            }, ContextCompat.getMainExecutor(context))
        }

    fun startCamera(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        onZoomRatioChanged: ((Float) -> Unit)? = null
    ) {
        val provider = cameraProvider ?: return
        provider.unbindAll()

        val cameraSelector = CameraSelector.Builder()
            .requireLensFacing(lensFacing)
            .build()

        preview = Preview.Builder()
            .setTargetAspectRatio(currentAspectRatio)
            .build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }

        val flashSetting = when (currentFlashMode) {
            FlashMode.AUTO -> ImageCapture.FLASH_MODE_AUTO
            FlashMode.ON -> ImageCapture.FLASH_MODE_ON
            FlashMode.OFF, FlashMode.TORCH -> ImageCapture.FLASH_MODE_OFF
        }

        imageCapture = ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .setTargetAspectRatio(currentAspectRatio)
            .setFlashMode(flashSetting)
            .build()

        try {
            camera = provider.bindToLifecycle(
                lifecycleOwner,
                cameraSelector,
                preview,
                imageCapture
            )

            // Setup torch if mode was TORCH
            if (currentFlashMode == FlashMode.TORCH) {
                camera?.cameraControl?.enableTorch(true)
            }

            camera?.cameraInfo?.zoomState?.removeObservers(lifecycleOwner)
            camera?.cameraInfo?.zoomState?.observe(lifecycleOwner) { zoomState ->
                onZoomRatioChanged?.invoke(zoomState.linearZoom)
            }

            Log.i(tag, "Camera successfully bound to lifecycle.")
        } catch (e: Exception) {
            Log.e(tag, "Failed to bind camera use cases", e)
        }
    }

    fun switchCamera(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        onZoomRatioChanged: ((Float) -> Unit)? = null
    ) {
        lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
            CameraSelector.LENS_FACING_FRONT
        } else {
            CameraSelector.LENS_FACING_BACK
        }
        startCamera(lifecycleOwner, previewView, onZoomRatioChanged)
    }

    fun setFlashMode(mode: FlashMode) {
        currentFlashMode = mode
        val cameraControl = camera?.cameraControl
        val hasFlash = camera?.cameraInfo?.hasFlashUnit() == true

        if (mode == FlashMode.TORCH) {
            if (hasFlash) {
                cameraControl?.enableTorch(true)
            }
            imageCapture?.flashMode = ImageCapture.FLASH_MODE_OFF
        } else {
            cameraControl?.enableTorch(false)
            imageCapture?.flashMode = when (mode) {
                FlashMode.AUTO -> ImageCapture.FLASH_MODE_AUTO
                FlashMode.ON -> ImageCapture.FLASH_MODE_ON
                else -> ImageCapture.FLASH_MODE_OFF
            }
        }
    }

    fun setLinearZoom(zoom: Float) {
        val clamped = zoom.coerceIn(0f, 1f)
        val currentZoom = camera?.cameraInfo?.zoomState?.value?.linearZoom ?: -1f
        if (kotlin.math.abs(currentZoom - clamped) > 0.005f) {
            camera?.cameraControl?.setLinearZoom(clamped)
        }
    }

    fun tapToFocus(meteringPointFactory: MeteringPointFactory, x: Float, y: Float) {
        val point = meteringPointFactory.createPoint(x, y)
        val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE)
            .setAutoCancelDuration(3, java.util.concurrent.TimeUnit.SECONDS)
            .build()
        camera?.cameraControl?.startFocusAndMetering(action)
    }

    suspend fun capturePhoto(targetFile: File): File =
        suspendCancellableCoroutine { continuation ->
            val capture = imageCapture
            if (capture == null) {
                continuation.resumeWithException(IllegalStateException("ImageCapture is not initialized"))
                return@suspendCancellableCoroutine
            }

            val metadata = ImageCapture.Metadata().apply {
                isReversedHorizontal = (lensFacing == CameraSelector.LENS_FACING_FRONT)
            }

            val outputOptions = ImageCapture.OutputFileOptions.Builder(targetFile)
                .setMetadata(metadata)
                .build()

            capture.takePicture(
                outputOptions,
                executor,
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                        Log.i(tag, "Photo captured successfully: ${targetFile.absolutePath}")
                        continuation.resume(targetFile)
                    }

                    override fun onError(exception: ImageCaptureException) {
                        Log.e(tag, "Photo capture failed: ${exception.message}", exception)
                        continuation.resumeWithException(exception)
                    }
                }
            )
        }

    fun hasFlashUnit(): Boolean {
        return camera?.cameraInfo?.hasFlashUnit() == true
    }
}
