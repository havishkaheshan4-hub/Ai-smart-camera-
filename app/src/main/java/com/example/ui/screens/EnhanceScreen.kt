package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.EnhanceSuccessResult
import com.example.ui.components.BeforeAfterSlider
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkSurfaceElevated
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.LensGreen
import com.example.utils.M02MemoryOptimizer
import com.example.viewmodel.AppScreen
import com.example.viewmodel.EnhanceUiState
import com.example.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EnhanceScreen(
    viewModel: MainViewModel,
    enhanceState: EnhanceUiState
) {
    val context = LocalContext.current

    // Handle back button to return to Camera
    BackHandler {
        viewModel.navigateTo(AppScreen.CAMERA)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "camera.ai@HH Studio",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        Text(
                            text = "Neural Deblur, Denoise & 4K Super-Resolution",
                            color = CyanPrimary,
                            fontSize = 11.sp
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = { viewModel.navigateTo(AppScreen.CAMERA) },
                        modifier = Modifier.testTag("enhance_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
                            contentDescription = "Return to camera viewfinder",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkSurface)
            )
        },
        containerColor = DarkBackground
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .testTag("enhance_screen_content")
        ) {
            when (enhanceState) {
                is EnhanceUiState.Processing -> {
                    ProcessingView(
                        stage = enhanceState.stage,
                        progress = enhanceState.progress,
                        elapsedSeconds = enhanceState.elapsedSeconds,
                        onCancel = { viewModel.cancelEnhancement() }
                    )
                }

                is EnhanceUiState.Success -> {
                    SuccessResultView(
                        result = enhanceState.result,
                        onSaveAgain = { viewModel.saveOriginalPhoto() },
                        onShare = {
                            val uri = enhanceState.result.savedGalleryUri
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "image/jpeg"
                                if (uri != null) {
                                    putExtra(Intent.EXTRA_STREAM, Uri.parse(uri))
                                }
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share UltraShot Enhanced Photo"))
                        },
                        onNewShot = { viewModel.navigateTo(AppScreen.CAMERA) },
                        onReEnhance = { viewModel.startEnhancement() }
                    )
                }

                is EnhanceUiState.Error -> {
                    ErrorStateView(
                        message = enhanceState.message,
                        canRetry = enhanceState.canRetry,
                        onRetry = { viewModel.startEnhancement() },
                        onLocalFallback = { viewModel.runLocalFallbackEnhancement() },
                        onSaveOriginal = {
                            viewModel.saveOriginalPhoto()
                            viewModel.navigateTo(AppScreen.CAMERA)
                        },
                        onBack = { viewModel.navigateTo(AppScreen.CAMERA) }
                    )
                }

                is EnhanceUiState.Cancelled -> {
                    CancelledStateView(
                        onRetry = { viewModel.startEnhancement() },
                        onSaveOriginal = {
                            viewModel.saveOriginalPhoto()
                            viewModel.navigateTo(AppScreen.CAMERA)
                        },
                        onBack = { viewModel.navigateTo(AppScreen.CAMERA) }
                    )
                }

                is EnhanceUiState.Idle -> {
                    // Ready to enhance manual capture
                    IdleCapturePreview(
                        onStartEnhance = { viewModel.startEnhancement() },
                        onBack = { viewModel.navigateTo(AppScreen.CAMERA) }
                    )
                }
            }
        }
    }
}

/**
 * Animated Progress View during active AI Enhancement
 */
@Composable
private fun ProcessingView(
    stage: String,
    progress: Float,
    elapsedSeconds: Int,
    onCancel: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Glowing animated radar ring
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(130.dp)
        ) {
            CircularProgressIndicator(
                progress = { progress },
                modifier = Modifier.size(120.dp),
                color = CyanPrimary,
                trackColor = Color.White.copy(alpha = 0.15f),
                strokeWidth = 6.dp
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = AmberAccent,
                    modifier = Modifier.size(32.dp)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${(progress * 100).toInt()}%",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        Text(
            text = "AI Neural Processing",
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = stage,
            color = CyanPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Timer badge
        Surface(
            color = DarkSurfaceElevated,
            shape = RoundedCornerShape(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Timer,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.7f),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Elapsed: ${elapsedSeconds}s (Remote synthesis typically takes 15-35s)",
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.8f)
                )
            }
        }

        Spacer(modifier = Modifier.height(36.dp))

        // Cancel Button
        Button(
            onClick = onCancel,
            colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.15f)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .width(160.dp)
                .height(44.dp)
                .testTag("cancel_enhancement_button")
        ) {
            Icon(imageVector = Icons.Default.Close, contentDescription = null, tint = Color.White)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Cancel", color = Color.White, fontWeight = FontWeight.SemiBold)
        }
    }
}

/**
 * Success Result View with Interactive Before & After Slider and 4K Specs
 */
@Composable
private fun SuccessResultView(
    result: EnhanceSuccessResult,
    onSaveAgain: () -> Unit,
    onShare: () -> Unit,
    onNewShot: () -> Unit,
    onReEnhance: () -> Unit
) {
    // Decoded preview bitmaps sampled safely for Samsung Galaxy M02 4GB RAM
    var origBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var enhBitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(result.originalFile, result.enhancedFile) {
        origBitmap = M02MemoryOptimizer.decodeSampledBitmap(result.originalFile, 1600, 1600)
        enhBitmap = M02MemoryOptimizer.decodeSampledBitmap(result.enhancedFile, 1600, 1600)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        // Saved status badge banner
        if (result.isSavedToGallery) {
            Surface(
                color = LensGreen.copy(alpha = 0.15f),
                border = androidx.compose.foundation.BorderStroke(1.dp, LensGreen),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = LensGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Saved to Pictures/UltraShotAI/ (Original preserved)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = LensGreen
                    )
                }
            }
        }

        // 1. Interactive Before/After Comparison Slider (Fixed height 380dp for phone screen)
        BeforeAfterSlider(
            originalBitmap = origBitmap,
            enhancedBitmap = enhBitmap,
            modifier = Modifier
                .fillMaxWidth()
                .height(380.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        // 2. Technical Quality & Dimension Specifications Card
        Card(
            colors = CardDefaults.cardColors(containerColor = DarkSurfaceElevated),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "ENHANCEMENT METRICS",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = CyanPrimary,
                        letterSpacing = 1.sp
                    )
                    Surface(
                        color = AmberAccent.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "${result.processingTimeMs / 1000.0}s",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = AmberAccent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Original Capture", fontSize = 11.sp, color = Color.White.copy(alpha = 0.6f))
                        Text(
                            text = "${result.originalDimensions.width} × ${result.originalDimensions.height}",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "${result.originalDimensions.megaPixels} • ${result.originalDimensions.aspectRatioString}",
                            fontSize = 11.sp,
                            color = Color.White.copy(alpha = 0.75f)
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text("AI Enhanced Output", fontSize = 11.sp, color = CyanPrimary)
                        Text(
                            text = "${result.enhancedDimensions.width} × ${result.enhancedDimensions.height}",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (result.is4k) AmberAccent else CyanPrimary
                        )
                        Text(
                            text = "${result.enhancedDimensions.megaPixels} • ${if (result.is4k) "4K UHD" else "2K HD"}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (result.is4k) AmberAccent else CyanPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Provider: ${result.providerUsed}",
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.7f)
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Transparent disclosure notice
                Text(
                    text = "Notice: AI Super-Resolution synthesizes realistic high-frequency detail. Output dimensions reflect generative upscaled resolution.",
                    fontSize = 10.5.sp,
                    color = Color.White.copy(alpha = 0.5f),
                    lineHeight = 14.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // 3. Action Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onShare,
                colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("share_enhanced_button")
            ) {
                Icon(imageVector = Icons.Default.Share, contentDescription = null, tint = Color.Black)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Share", color = Color.Black, fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = onNewShot,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("new_capture_button")
            ) {
                Icon(imageVector = Icons.Default.CameraAlt, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.width(6.dp))
                Text("New Shot", color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Option to save original explicitly
        OutlinedButton(
            onClick = onSaveAgain,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = AmberAccent),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .testTag("save_original_only_button")
        ) {
            Icon(imageVector = Icons.Default.Save, contentDescription = null, tint = AmberAccent)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Also Save Original Photo Separately", color = AmberAccent, fontSize = 12.sp)
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

/**
 * Error state view when internet or provider fails
 */
@Composable
private fun ErrorStateView(
    message: String,
    canRetry: Boolean,
    onRetry: () -> Unit,
    onLocalFallback: () -> Unit,
    onSaveOriginal: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.ErrorOutline,
            contentDescription = null,
            tint = ErrorRed,
            modifier = Modifier.size(54.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Enhancement Encountered an Issue",
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = message,
            color = Color.White.copy(alpha = 0.75f),
            fontSize = 13.sp,
            lineHeight = 18.sp,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(modifier = Modifier.height(14.dp))

        Surface(
            color = LensGreen.copy(alpha = 0.15f),
            shape = RoundedCornerShape(10.dp)
        ) {
            Text(
                text = "✓ Your original photo is safely preserved in memory/storage.",
                fontSize = 12.sp,
                color = LensGreen,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }

        Spacer(modifier = Modifier.height(28.dp))

        if (canRetry) {
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("retry_enhancement_button")
            ) {
                Icon(imageVector = Icons.Default.Refresh, contentDescription = null, tint = Color.Black)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Retry Remote AI Enhancement", color = Color.Black, fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Button(
                onClick = onLocalFallback,
                colors = ButtonDefaults.buttonColors(containerColor = AmberAccent),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("local_fallback_button")
            ) {
                Icon(imageVector = Icons.Default.AutoAwesome, contentDescription = null, tint = Color.Black)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Run On-Device Offline Engine", color = Color.Black, fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(10.dp))
        }

        OutlinedButton(
            onClick = onSaveOriginal,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .testTag("save_original_error_button")
        ) {
            Icon(imageVector = Icons.Default.Save, contentDescription = null, tint = Color.White)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Save Original to Gallery", color = Color.White)
        }

        Spacer(modifier = Modifier.height(10.dp))

        TextButton(onClick = onBack) {
            Text("Back to Camera", color = Color.White.copy(alpha = 0.7f))
        }
    }
}

@Composable
private fun CancelledStateView(
    onRetry: () -> Unit,
    onSaveOriginal: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Cancel,
            contentDescription = null,
            tint = AmberAccent,
            modifier = Modifier.size(50.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "AI Enhancement Cancelled",
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "The remote processing job was halted. The original photo was not modified.",
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 13.sp
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = onRetry,
            colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Text("Resume / Start Enhancement", color = Color.Black, fontWeight = FontWeight.Bold)
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedButton(
            onClick = onSaveOriginal,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
        ) {
            Text("Save Original Photo Only", color = Color.White)
        }

        Spacer(modifier = Modifier.height(10.dp))

        TextButton(onClick = onBack) {
            Text("Back to Camera", color = Color.White.copy(alpha = 0.7f))
        }
    }
}

@Composable
private fun IdleCapturePreview(
    onStartEnhance: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.AutoAwesome,
            contentDescription = null,
            tint = CyanPrimary,
            modifier = Modifier.size(54.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Photo Captured",
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Ready to send to remote AI enhancement service for denoising, face restoration, and 4K super-resolution.",
            color = Color.White.copy(alpha = 0.75f),
            fontSize = 13.sp,
            lineHeight = 18.sp,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(modifier = Modifier.height(28.dp))

        Button(
            onClick = onStartEnhance,
            colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("manual_start_enhance_button")
        ) {
            Icon(imageVector = Icons.Default.AutoAwesome, contentDescription = null, tint = Color.Black)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Enhance Photo Now (4K)", color = Color.Black, fontWeight = FontWeight.Bold)
        }

        Spacer(modifier = Modifier.height(12.dp))

        TextButton(onClick = onBack) {
            Text("Retake Photo", color = Color.White.copy(alpha = 0.7f))
        }
    }
}
