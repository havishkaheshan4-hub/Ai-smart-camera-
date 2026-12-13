package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.BackendSettingsDialog
import com.example.ui.components.PrivacyDisclosureSheet
import com.example.ui.screens.CameraScreen
import com.example.ui.screens.EnhanceScreen
import com.example.ui.screens.SavedGalleryScreen
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.UltraShotTheme
import com.example.viewmodel.AppScreen
import com.example.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            UltraShotTheme {
                MainContent(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun MainContent(viewModel: MainViewModel) {
    val context = LocalContext.current
    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val cameraState by viewModel.cameraState.collectAsStateWithLifecycle()
    val enhanceState by viewModel.enhanceState.collectAsStateWithLifecycle()
    val savedPhotos by viewModel.savedPhotos.collectAsStateWithLifecycle()
    val backendInfo by viewModel.backendInfo.collectAsStateWithLifecycle()

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        viewModel.setCameraPermissionGranted(isGranted)
    }

    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.setCameraPermissionGranted(true)
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = DarkBackground
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (!cameraState.hasCameraPermission && currentScreen == AppScreen.CAMERA) {
                CameraPermissionRationale(
                    onRequestPermission = {
                        permissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                )
            } else {
                when (currentScreen) {
                    AppScreen.CAMERA -> {
                        CameraScreen(
                            viewModel = viewModel,
                            state = cameraState
                        )
                    }
                    AppScreen.ENHANCE -> {
                        EnhanceScreen(
                            viewModel = viewModel,
                            enhanceState = enhanceState
                        )
                    }
                    AppScreen.SAVED_GALLERY -> {
                        SavedGalleryScreen(
                            viewModel = viewModel,
                            savedPhotos = savedPhotos
                        )
                    }
                }
            }

            // Privacy & Retention Bottom Sheet
            if (cameraState.isPrivacySheetVisible) {
                PrivacyDisclosureSheet(
                    autoEnhanceEnabled = cameraState.settings.autoEnhanceAfterCapture,
                    onAutoEnhanceToggle = { viewModel.toggleAutoEnhance() },
                    onDismiss = { viewModel.showPrivacySheet(false) }
                )
            }

            // Backend Settings Dialog
            if (cameraState.isSettingsDialogVisible) {
                BackendSettingsDialog(
                    currentUrl = com.example.data.network.NetworkClient.getBaseUrl(),
                    backendInfo = backendInfo,
                    onSaveUrl = { newUrl ->
                        viewModel.updateBackendUrl(context, newUrl)
                    },
                    onTestPing = { viewModel.checkBackendConnectivity() },
                    onDismiss = { viewModel.showSettingsDialog(false) }
                )
            }
        }
    }
}

@Composable
fun CameraPermissionRationale(onRequestPermission: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.CameraAlt,
            contentDescription = null,
            tint = CyanPrimary,
            modifier = Modifier.size(64.dp)
        )

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "Camera Permission Required",
            style = MaterialTheme.typography.headlineSmall,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "UltraShot AI Enhance needs access to your device camera to capture raw photos for remote neural enhancement, deblurring, and 4K super-resolution.",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.75f),
            textAlign = TextAlign.Center,
            lineHeight = 20.sp
        )

        Spacer(modifier = Modifier.height(28.dp))

        Button(
            onClick = onRequestPermission,
            colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .height(48.dp)
                .testTag("request_camera_permission_button")
        ) {
            Text("Grant Permission", color = Color.Black, fontWeight = FontWeight.Bold)
        }
    }
}
