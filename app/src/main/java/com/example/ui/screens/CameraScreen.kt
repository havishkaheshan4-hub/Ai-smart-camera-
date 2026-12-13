package com.example.ui.screens

import android.view.MotionEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.FlashAuto
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.PhotoAlbum
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.camera.FlashMode
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.LensGreen
import com.example.viewmodel.AppScreen
import com.example.viewmodel.CameraScreenState
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun CameraScreen(
    viewModel: MainViewModel,
    state: CameraScreenState
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
    var focusTapPosition by remember { mutableStateOf<Offset?>(null) }
    var isFocusRingVisible by remember { mutableStateOf(false) }

    // Android Photo Picker (zero-permission media import)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { viewModel.handlePickedImage(it) }
    }

    // Start camera when permission is granted
    LaunchedEffect(state.hasCameraPermission, previewViewRef) {
        val pView = previewViewRef
        if (state.hasCameraPermission && pView != null) {
            viewModel.cameraManager.getCameraProvider()
            viewModel.cameraManager.startCamera(lifecycleOwner, pView) { zoomRatio ->
                viewModel.onCameraZoomReported(zoomRatio)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .testTag("camera_screen_container")
    ) {
        // 1. CameraX Viewfinder
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        focusTapPosition = offset
                        isFocusRingVisible = true
                        val pView = previewViewRef
                        if (pView != null) {
                            val factory = pView.meteringPointFactory
                            viewModel.cameraManager.tapToFocus(factory, offset.x, offset.y)
                        }
                        scope.launch {
                            delay(1800L)
                            isFocusRingVisible = false
                        }
                    }
                }
        ) {
            AndroidView(
                factory = { ctx ->
                    PreviewView(ctx).apply {
                        implementationMode = PreviewView.ImplementationMode.PERFORMANCE
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                        previewViewRef = this
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("camerax_preview_view")
            )

            // Animated Tap-to-Focus Ring
            if (isFocusRingVisible && focusTapPosition != null) {
                val pos = focusTapPosition!!
                Box(
                    modifier = Modifier
                        .offset { IntOffset((pos.x - 30.dp.toPx()).toInt(), (pos.y - 30.dp.toPx()).toInt()) }
                        .size(60.dp)
                        .border(1.5.dp, CyanPrimary, CircleShape)
                )
            }
        }

        // 2. Top HUD Controls
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.5f))
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Flash selector button
                IconButton(
                    onClick = {
                        val nextMode = when (state.flashMode) {
                            FlashMode.AUTO -> FlashMode.ON
                            FlashMode.ON -> FlashMode.TORCH
                            FlashMode.TORCH -> FlashMode.OFF
                            FlashMode.OFF -> FlashMode.AUTO
                        }
                        viewModel.setFlashMode(nextMode)
                    },
                    modifier = Modifier.testTag("flash_toggle_button")
                ) {
                    val icon = when (state.flashMode) {
                        FlashMode.AUTO -> Icons.Default.FlashAuto
                        FlashMode.ON -> Icons.Default.FlashOn
                        FlashMode.TORCH -> Icons.Default.Highlight
                        FlashMode.OFF -> Icons.Default.FlashOff
                    }
                    val tint = if (state.flashMode == FlashMode.OFF) Color.White.copy(alpha = 0.6f) else AmberAccent
                    Icon(imageVector = icon, contentDescription = "Flash mode: ${state.flashMode}", tint = tint)
                }

                // AI 4K Super-Resolution Toggle Chip
                Surface(
                    color = if (state.settings.upscale4k) CyanPrimary.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.15f),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (state.settings.upscale4k) CyanPrimary else Color.Transparent
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .clickable { viewModel.toggle4kMode() }
                        .testTag("toggle_4k_chip")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = if (state.settings.upscale4k) CyanPrimary else Color.White.copy(alpha = 0.7f),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (state.settings.upscale4k) "4K ULTRA" else "STANDARD",
                            color = if (state.settings.upscale4k) CyanPrimary else Color.White.copy(alpha = 0.7f),
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                }

                // Face Restore Toggle Chip
                Surface(
                    color = if (state.settings.faceRestore) AmberAccent.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.15f),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (state.settings.faceRestore) AmberAccent else Color.Transparent
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .clickable { viewModel.toggleFaceRestore() }
                        .testTag("toggle_face_restore_chip")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Face,
                            contentDescription = null,
                            tint = if (state.settings.faceRestore) AmberAccent else Color.White.copy(alpha = 0.7f),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "PORTRAIT",
                            color = if (state.settings.faceRestore) AmberAccent else Color.White.copy(alpha = 0.7f),
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                }

                // Privacy Disclosure Icon Button
                IconButton(
                    onClick = { viewModel.showPrivacySheet(true) },
                    modifier = Modifier.testTag("privacy_info_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Security,
                        contentDescription = "Privacy and zero-retention disclosure",
                        tint = Color.White.copy(alpha = 0.85f)
                    )
                }

                // Backend Settings Button
                IconButton(
                    onClick = { viewModel.showSettingsDialog(true) },
                    modifier = Modifier.testTag("backend_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Backend server settings",
                        tint = Color.White.copy(alpha = 0.85f)
                    )
                }
            }
        }

        // 3. Zoom Control Slider Pill
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 120.dp)
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.6f),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "1.0x",
                        fontSize = 11.sp,
                        fontWeight = if (state.zoomRatio < 0.2f) FontWeight.Bold else FontWeight.Normal,
                        color = if (state.zoomRatio < 0.2f) CyanPrimary else Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.clickable { viewModel.setZoom(0f) }
                    )
                    Slider(
                        value = state.zoomRatio,
                        onValueChange = { viewModel.setZoom(it) },
                        modifier = Modifier
                            .width(140.dp)
                            .testTag("zoom_slider"),
                        colors = SliderDefaults.colors(
                            thumbColor = CyanPrimary,
                            activeTrackColor = CyanPrimary,
                            inactiveTrackColor = Color.White.copy(alpha = 0.3f)
                        )
                    )
                    Text(
                        text = "5.0x",
                        fontSize = 11.sp,
                        fontWeight = if (state.zoomRatio > 0.8f) FontWeight.Bold else FontWeight.Normal,
                        color = if (state.zoomRatio > 0.8f) CyanPrimary else Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.clickable { viewModel.setZoom(1f) }
                    )
                }
            }
        }

        // 4. Bottom Controls: Gallery Picker, Shutter Button, Camera Flip
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.7f))
                .padding(horizontal = 24.dp, vertical = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Left: Saved Gallery or Pick from device
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = { viewModel.navigateTo(AppScreen.SAVED_GALLERY) },
                        modifier = Modifier
                            .size(50.dp)
                            .border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape)
                            .testTag("saved_gallery_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoAlbum,
                            contentDescription = "Browse saved AI photos",
                            tint = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "UltraShot",
                        fontSize = 10.sp,
                        color = Color.White.copy(alpha = 0.75f)
                    )
                }

                // Import Existing Photo
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .size(50.dp)
                            .border(1.dp, CyanPrimary.copy(alpha = 0.5f), CircleShape)
                            .testTag("import_photo_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Photo,
                            contentDescription = "Pick photo from gallery for AI enhancement",
                            tint = CyanPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Import",
                        fontSize = 10.sp,
                        color = CyanPrimary
                    )
                }

                // Center: Big Shutter Button
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.testTag("shutter_button_container")
                ) {
                    // Outer glow ring
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .border(3.dp, CyanPrimary, CircleShape)
                    )

                    // Inner Shutter Action
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(if (state.isCapturing) AmberAccent else Color.White)
                            .clickable(enabled = !state.isCapturing) {
                                viewModel.capturePhoto()
                            }
                            .testTag("camera_shutter_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (state.isCapturing) {
                            CircularProgressIndicator(
                                color = Color.Black,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(28.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "Capture and AI Enhance",
                                tint = Color.Black,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }

                // Right: Camera Lens Switch (Back / Front)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = {
                            val pView = previewViewRef
                            if (pView != null) {
                                viewModel.cameraManager.switchCamera(lifecycleOwner, pView)
                            }
                        },
                        modifier = Modifier
                            .size(50.dp)
                            .border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape)
                            .testTag("flip_camera_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Cameraswitch,
                            contentDescription = "Switch between front and rear camera",
                            tint = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (state.lensFacing == CameraSelector.LENS_FACING_FRONT) "Front" else "Rear",
                        fontSize = 10.sp,
                        color = Color.White.copy(alpha = 0.75f)
                    )
                }
            }
        }
    }
}
