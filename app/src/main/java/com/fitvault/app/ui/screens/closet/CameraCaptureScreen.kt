package com.fitvault.app.ui.screens.closet

import android.Manifest
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.compose.AsyncImage
import com.fitvault.app.data.local.storage.ImageStorageManager
import com.fitvault.app.ui.components.BrutalButton
import com.fitvault.app.ui.components.BrutalCard
import com.fitvault.app.ui.components.BrutalTopBar
import com.fitvault.app.ui.theme.BrutalColors
import com.fitvault.app.util.PermissionHelper

@Composable
fun CameraCaptureScreen(
    mode: String,
    imageStorage: ImageStorageManager,
    onCaptured: (Uri) -> Unit,
    onMultiCaptured: (List<Uri>) -> Unit = { uris -> uris.firstOrNull()?.let(onCaptured) },
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isMultiCapture = mode == "hair" || mode == "profile"
    val maxShots = 3

    var hasPermission by remember { mutableStateOf(PermissionHelper.hasCameraPermission(context)) }
    var lensFacing by remember {
        mutableIntStateOf(
            if (mode == "mirror" || mode == "hair") CameraSelector.LENS_FACING_FRONT else CameraSelector.LENS_FACING_BACK
        )
    }
    var isCapturing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val snappedUris = remember { mutableStateListOf<Uri>() }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val title = when (mode) {
        "profile" -> "Reference Photo"
        "mirror" -> "Mirror Check"
        "hair" -> "Hairstyle Angles"
        else -> "Snap Garment"
    }
    val subtitle = when {
        mode == "profile" -> "Snap 1–3 clear photos (Face + Standing) • ${snappedUris.size}/$maxShots"
        isMultiCapture -> "Snap 1–3 angles (Front, Side, Top) • ${snappedUris.size}/$maxShots"
        else -> "On-device capture • Stored privately"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BrutalColors.Cream)
    ) {
        BrutalTopBar(
            title = title,
            subtitle = subtitle,
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = BrutalColors.Black)
                }
            },
            actions = {
                if (hasPermission) {
                    BrutalButton(
                        text = "Flip",
                        icon = Icons.Default.Cameraswitch,
                        compact = true,
                        containerColor = BrutalColors.Yellow,
                        onClick = {
                            lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                                CameraSelector.LENS_FACING_FRONT
                            } else {
                                CameraSelector.LENS_FACING_BACK
                            }
                        }
                    )
                }
            }
        )

        if (!hasPermission) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                BrutalCard(containerColor = BrutalColors.Yellow) {
                    Text("CAMERA PERMISSION NEEDED", style = MaterialTheme.typography.headlineSmall)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "Crinkle uses your camera locally to snap clothes, mirror checks, hairstyle angles, and reference photos.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BrutalButton(
                            text = "Grant Camera",
                            onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                            containerColor = BrutalColors.Lime
                        )
                        BrutalButton(
                            text = "Go Back",
                            onClick = onBack,
                            containerColor = BrutalColors.White
                        )
                    }
                }
            }
            return
        }

        val previewView = remember { PreviewView(context) }
        val imageCapture = remember {
            ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .build()
        }

        DisposableEffect(lensFacing) {
            val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
            val executor = ContextCompat.getMainExecutor(context)
            var providerRef: ProcessCameraProvider? = null
            cameraProviderFuture.addListener({
                runCatching {
                    val provider = cameraProviderFuture.get()
                    providerRef = provider
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val selector = CameraSelector.Builder().requireLensFacing(lensFacing).build()
                    provider.unbindAll()
                    provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
                }.onFailure { err ->
                    errorMessage = err.message ?: "Camera unavailable on this device."
                }
            }, executor)

            onDispose {
                runCatching { providerRef?.unbindAll() }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(16.dp)
                .clip(RoundedCornerShape(8.dp))
                .border(3.dp, BrutalColors.Black, RoundedCornerShape(8.dp))
        ) {
            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize()
            )
            if (mode == "closet" || mode == "garment") {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(10.dp)
                        .background(BrutalColors.Cream.copy(alpha = 0.90f), RoundedCornerShape(20.dp))
                        .border(1.dp, BrutalColors.Hairline, RoundedCornerShape(20.dp))
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text(
                        "Bright even light • Plain surface • Lay garment flat",
                        style = MaterialTheme.typography.labelSmall,
                        color = BrutalColors.Black
                    )
                }
            }
            if (errorMessage != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(12.dp)
                ) {
                    BrutalCard(containerColor = BrutalColors.Coral) {
                        Text(errorMessage.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        if (isMultiCapture && snappedUris.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                snappedUris.forEachIndexed { idx, uri ->
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .border(2.dp, BrutalColors.Black, RoundedCornerShape(6.dp))
                    ) {
                        AsyncImage(
                            model = uri,
                            contentDescription = "Angle ${idx + 1}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(2.dp)
                                .size(18.dp)
                                .background(BrutalColors.Coral, RoundedCornerShape(3.dp))
                                .border(1.dp, BrutalColors.Black, RoundedCornerShape(3.dp))
                                .clickable { snappedUris.removeAt(idx) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Remove", tint = BrutalColors.Black, modifier = Modifier.size(11.dp))
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val canSnapMore = !isMultiCapture || snappedUris.size < maxShots
                BrutalButton(
                    text = when {
                        isCapturing -> "Capturing..."
                        mode == "profile" -> "Snap (${snappedUris.size}/$maxShots)"
                        isMultiCapture -> "Snap Angle (${snappedUris.size}/$maxShots)"
                        else -> "Snap Photo"
                    },
                    icon = Icons.Default.CameraAlt,
                    enabled = !isCapturing && canSnapMore,
                    containerColor = if (isMultiCapture) BrutalColors.Yellow else BrutalColors.Lime,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        isCapturing = true
                        val tempFile = imageStorage.createTempCameraFile()
                        val outputOptions = ImageCapture.OutputFileOptions.Builder(tempFile).build()
                        imageCapture.takePicture(
                            outputOptions,
                            ContextCompat.getMainExecutor(context),
                            object : ImageCapture.OnImageSavedCallback {
                                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                    isCapturing = false
                                    val uri = FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        tempFile
                                    )
                                    if (isMultiCapture) {
                                        snappedUris.add(uri)
                                    } else {
                                        onCaptured(uri)
                                    }
                                }

                                override fun onError(exception: ImageCaptureException) {
                                    isCapturing = false
                                    errorMessage = exception.message ?: "Capture failed"
                                }
                            }
                        )
                    }
                )
                if (isMultiCapture && snappedUris.isNotEmpty()) {
                    BrutalButton(
                        text = if (mode == "profile") "Use (${snappedUris.size})" else "Analyze (${snappedUris.size})",
                        icon = Icons.Default.Check,
                        containerColor = BrutalColors.Lime,
                        modifier = Modifier.weight(1f),
                        onClick = { onMultiCaptured(snappedUris.toList()) }
                    )
                }
            }
        }
    }
}
