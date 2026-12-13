package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.camera.CameraManager
import com.example.camera.FlashMode
import com.example.data.model.BackendInfo
import com.example.data.model.EnhanceSettings
import com.example.data.model.EnhanceSuccessResult
import com.example.data.model.SavedPhotoItem
import com.example.data.network.NetworkClient
import com.example.data.repository.EnhancementRepository
import com.example.data.repository.GalleryRepository
import com.example.utils.M02MemoryOptimizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

enum class AppScreen {
    CAMERA,
    ENHANCE,
    SAVED_GALLERY
}

sealed interface EnhanceUiState {
    data object Idle : EnhanceUiState
    data class Processing(
        val stage: String,
        val progress: Float,
        val elapsedSeconds: Int
    ) : EnhanceUiState
    data class Success(val result: EnhanceSuccessResult) : EnhanceUiState
    data class Error(
        val message: String,
        val originalFile: File?,
        val canRetry: Boolean = true
    ) : EnhanceUiState
    data class Cancelled(val originalFile: File?) : EnhanceUiState
}

data class CameraScreenState(
    val lensFacing: Int = CameraSelector.LENS_FACING_BACK,
    val flashMode: FlashMode = FlashMode.AUTO,
    val zoomRatio: Float = 0f,
    val isCapturing: Boolean = false,
    val hasFlash: Boolean = true,
    val hasCameraPermission: Boolean = false,
    val settings: EnhanceSettings = EnhanceSettings(),
    val isPrivacySheetVisible: Boolean = false,
    val isSettingsDialogVisible: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val tag = "MainViewModel"

    private val enhancementRepository = EnhancementRepository(application)
    private val galleryRepository = GalleryRepository(application)
    val cameraManager = CameraManager(application)

    private val _currentScreen = MutableStateFlow(AppScreen.CAMERA)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _cameraState = MutableStateFlow(CameraScreenState())
    val cameraState: StateFlow<CameraScreenState> = _cameraState.asStateFlow()

    private val _enhanceState = MutableStateFlow<EnhanceUiState>(EnhanceUiState.Idle)
    val enhanceState: StateFlow<EnhanceUiState> = _enhanceState.asStateFlow()

    private val _savedPhotos = MutableStateFlow<List<SavedPhotoItem>>(emptyList())
    val savedPhotos: StateFlow<List<SavedPhotoItem>> = _savedPhotos.asStateFlow()

    private val _backendInfo = MutableStateFlow<BackendInfo?>(null)
    val backendInfo: StateFlow<BackendInfo?> = _backendInfo.asStateFlow()

    private var activeEnhancementJob: Job? = null
    private var activeOriginalFile: File? = null

    init {
        NetworkClient.initialize(application)
        // Clean up any stale temp files from previous sessions
        M02MemoryOptimizer.cleanTempFiles(application)
        checkBackendConnectivity()
    }

    fun navigateTo(screen: AppScreen) {
        _currentScreen.value = screen
        if (screen == AppScreen.SAVED_GALLERY) {
            refreshSavedPhotos()
        }
    }

    fun setCameraPermissionGranted(granted: Boolean) {
        _cameraState.update { it.copy(hasCameraPermission = granted) }
    }

    fun setFlashMode(flashMode: FlashMode) {
        cameraManager.setFlashMode(flashMode)
        _cameraState.update { it.copy(flashMode = flashMode) }
    }

    fun onUserZoomChanged(zoom: Float) {
        val clamped = zoom.coerceIn(0f, 1f)
        if (kotlin.math.abs(_cameraState.value.zoomRatio - clamped) > 0.005f) {
            cameraManager.setLinearZoom(clamped)
            _cameraState.update { it.copy(zoomRatio = clamped) }
        }
    }

    fun onCameraZoomReported(zoom: Float) {
        val clamped = zoom.coerceIn(0f, 1f)
        if (kotlin.math.abs(_cameraState.value.zoomRatio - clamped) > 0.02f) {
            _cameraState.update { it.copy(zoomRatio = clamped) }
        }
    }

    fun setZoom(zoom: Float) {
        onUserZoomChanged(zoom)
    }

    fun toggle4kMode() {
        _cameraState.update { state ->
            val updated = state.settings.copy(upscale4k = !state.settings.upscale4k)
            state.copy(settings = updated)
        }
    }

    fun toggleFaceRestore() {
        _cameraState.update { state ->
            val updated = state.settings.copy(faceRestore = !state.settings.faceRestore)
            state.copy(settings = updated)
        }
    }

    fun toggleAutoEnhance() {
        _cameraState.update { state ->
            val updated = state.settings.copy(autoEnhanceAfterCapture = !state.settings.autoEnhanceAfterCapture)
            state.copy(settings = updated)
        }
    }

    fun updateSettings(settings: EnhanceSettings) {
        _cameraState.update { it.copy(settings = settings) }
    }

    fun showPrivacySheet(show: Boolean) {
        _cameraState.update { it.copy(isPrivacySheetVisible = show) }
    }

    fun showSettingsDialog(show: Boolean) {
        _cameraState.update { it.copy(isSettingsDialogVisible = show) }
    }

    fun capturePhoto() {
        if (_cameraState.value.isCapturing) return

        viewModelScope.launch {
            _cameraState.update { it.copy(isCapturing = true) }
            try {
                val tempFile = File(
                    getApplication<Application>().cacheDir,
                    "capture_${System.currentTimeMillis()}.jpg"
                )
                val capturedFile = cameraManager.capturePhoto(tempFile)
                activeOriginalFile = capturedFile

                _cameraState.update { it.copy(isCapturing = false) }
                _currentScreen.value = AppScreen.ENHANCE

                if (_cameraState.value.settings.autoEnhanceAfterCapture) {
                    startEnhancement(capturedFile)
                } else {
                    // Show capture in preview ready for manual enhancement
                    _enhanceState.value = EnhanceUiState.Idle
                }
            } catch (e: Exception) {
                Log.e(tag, "Capture error", e)
                _cameraState.update { it.copy(isCapturing = false) }
                _enhanceState.value = EnhanceUiState.Error(
                    message = "Photo capture failed: ${e.message}",
                    originalFile = null,
                    canRetry = false
                )
            }
        }
    }

    fun handlePickedImage(uri: Uri) {
        viewModelScope.launch {
            try {
                val context = getApplication<Application>()
                val tempFile = File(context.cacheDir, "picked_${System.currentTimeMillis()}.jpg")
                val inputStream: InputStream? = context.contentResolver.openInputStream(uri)

                if (inputStream != null) {
                    inputStream.use { input ->
                        FileOutputStream(tempFile).use { output ->
                            input.copyTo(output)
                        }
                    }
                    activeOriginalFile = tempFile
                    _currentScreen.value = AppScreen.ENHANCE
                    startEnhancement(tempFile)
                } else {
                    _enhanceState.value = EnhanceUiState.Error("Could not open selected image", null)
                }
            } catch (e: Exception) {
                Log.e(tag, "Failed to copy picked image", e)
                _enhanceState.value = EnhanceUiState.Error("Failed to import photo: ${e.message}", null)
            }
        }
    }

    fun startEnhancement(sourceFile: File? = activeOriginalFile) {
        val fileToEnhance = sourceFile ?: activeOriginalFile ?: return
        activeOriginalFile = fileToEnhance

        activeEnhancementJob?.cancel()
        activeEnhancementJob = viewModelScope.launch {
            var elapsed = 0
            val timerJob = launch {
                while (isActive) {
                    delay(1000L)
                    elapsed++
                    val current = _enhanceState.value
                    if (current is EnhanceUiState.Processing) {
                        _enhanceState.value = current.copy(elapsedSeconds = elapsed)
                    }
                }
            }

            try {
                _enhanceState.value = EnhanceUiState.Processing(
                    stage = "Connecting to AI Enhancement Engine...",
                    progress = 0.1f,
                    elapsedSeconds = 0
                )

                val result = enhancementRepository.enhanceImage(
                    originalFile = fileToEnhance,
                    settings = _cameraState.value.settings
                ) { stage, progress ->
                    _enhanceState.value = EnhanceUiState.Processing(
                        stage = stage,
                        progress = progress,
                        elapsedSeconds = elapsed
                    )
                }

                timerJob.cancel()

                result.onSuccess { successData ->
                    // Automatically save enhanced photo to Pictures/UltraShotAI/ per requirements
                    val saveResult = galleryRepository.saveToUltraShotGallery(
                        sourceFile = successData.enhancedFile,
                        isEnhanced = true
                    )

                    val updatedSuccess = if (saveResult.isSuccess) {
                        successData.copy(
                            isSavedToGallery = true,
                            savedGalleryUri = saveResult.getOrNull()?.toString()
                        )
                    } else {
                        successData.copy(isSavedToGallery = false)
                    }

                    _enhanceState.value = EnhanceUiState.Success(updatedSuccess)
                }.onFailure { error ->
                    Log.w(tag, "Remote enhancement failed, offering retry or fallback: ${error.message}")
                    _enhanceState.value = EnhanceUiState.Error(
                        message = error.message ?: "AI Enhancement failed.",
                        originalFile = fileToEnhance,
                        canRetry = true
                    )
                }
            } catch (ce: CancellationException) {
                timerJob.cancel()
                Log.i(tag, "Enhancement cancelled by user.")
                _enhanceState.value = EnhanceUiState.Cancelled(fileToEnhance)
            } catch (e: Exception) {
                timerJob.cancel()
                _enhanceState.value = EnhanceUiState.Error(
                    message = e.localizedMessage ?: "Unknown error occurred.",
                    originalFile = fileToEnhance,
                    canRetry = true
                )
            }
        }
    }

    fun runLocalFallbackEnhancement() {
        val file = activeOriginalFile ?: return
        activeEnhancementJob?.cancel()
        activeEnhancementJob = viewModelScope.launch {
            _enhanceState.value = EnhanceUiState.Processing("Local Engine: Processing...", 0.2f, 0)
            val result = enhancementRepository.enhanceLocalFallback(file, _cameraState.value.settings) { stage, progress ->
                _enhanceState.value = EnhanceUiState.Processing(stage, progress, 0)
            }
            result.onSuccess { successData ->
                val saveResult = galleryRepository.saveToUltraShotGallery(successData.enhancedFile, isEnhanced = true)
                _enhanceState.value = EnhanceUiState.Success(
                    successData.copy(
                        isSavedToGallery = saveResult.isSuccess,
                        savedGalleryUri = saveResult.getOrNull()?.toString()
                    )
                )
            }.onFailure { err ->
                _enhanceState.value = EnhanceUiState.Error(err.message ?: "Local enhancement failed", file)
            }
        }
    }

    fun cancelEnhancement() {
        activeEnhancementJob?.cancel()
        activeEnhancementJob = null
        _enhanceState.value = EnhanceUiState.Cancelled(activeOriginalFile)
    }

    fun saveOriginalPhoto() {
        val original = activeOriginalFile ?: return
        viewModelScope.launch {
            galleryRepository.saveToUltraShotGallery(original, isEnhanced = false)
        }
    }

    fun refreshSavedPhotos() {
        viewModelScope.launch {
            _savedPhotos.value = galleryRepository.getSavedPhotos()
        }
    }

    fun updateBackendUrl(context: Context, newUrl: String) {
        NetworkClient.setBaseUrl(context, newUrl)
        checkBackendConnectivity()
    }

    fun checkBackendConnectivity() {
        viewModelScope.launch {
            _backendInfo.value = NetworkClient.testConnection()
        }
    }

    override fun onCleared() {
        super.onCleared()
        activeEnhancementJob?.cancel()
    }
}
