package com.example.ui.camera

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.view.MotionEvent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.UseCase
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashAuto
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.GridOff
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.DarkAmber400
import com.example.ui.theme.DarkAmber500
import com.example.ui.theme.DarkNavy700
import com.example.ui.theme.DarkNavy800
import com.example.ui.theme.DarkNavy900
import com.example.ui.theme.DarkNavy950
import com.example.ui.theme.DarkPaperWhite
import com.example.ui.theme.DarkPureWhite
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.ImageUtils
import kotlinx.coroutines.delay
import java.util.Locale
import java.util.concurrent.Executors

@Composable
fun CameraCaptureScreen(
    onPhotoCaptured: (Uri) -> Unit,
    onUseGalleryInstead: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionRequested by rememberSaveable { mutableStateOf(false) }
    var capturedUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var pendingSystemCameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var systemCameraError by remember { mutableStateOf<String?>(null) }

    val systemCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        val pendingUri = pendingSystemCameraUri
        pendingSystemCameraUri = null
        if (success && pendingUri != null) {
            systemCameraError = null
            capturedUri = pendingUri
        } else if (pendingUri != null) {
            ImageUtils.deleteTempCameraFileIfOwned(context, pendingUri)
        }
    }

    val launchSystemCamera = {
        try {
            val outputUri = ImageUtils.createCameraImageUri(context)
            pendingSystemCameraUri = outputUri
            systemCameraError = null
            systemCameraLauncher.launch(outputUri)
        } catch (_: Exception) {
            pendingSystemCameraUri = null
            systemCameraError = context.getString(R.string.camera_system_unavailable)
        }
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasCameraPermission = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA,
                ) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
        permissionRequested = true
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission && !permissionRequested) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    BackHandler {
        val activeCaptured = capturedUri
        if (activeCaptured != null) {
            ImageUtils.deleteTempCameraFileIfOwned(context, activeCaptured)
            capturedUri = null
        } else {
            onClose()
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = if (!hasCameraPermission) MaterialTheme.colorScheme.background else DarkNavy950,
    ) {
        if (!hasCameraPermission) {
            CameraPermissionPrompt(
                permissionRequested = permissionRequested,
                onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                onOpenSettings = {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    runCatching { context.startActivity(intent) }
                },
                onUseGallery = onUseGalleryInstead,
                onClose = onClose,
            )
        } else if (capturedUri != null) {
            val reviewUri = capturedUri!!
            CapturedPhotoReview(
                photoUri = reviewUri,
                onRetake = {
                    ImageUtils.deleteTempCameraFileIfOwned(context, reviewUri)
                    capturedUri = null
                },
                onConfirm = { onPhotoCaptured(reviewUri) },
                onClose = {
                    ImageUtils.deleteTempCameraFileIfOwned(context, reviewUri)
                    capturedUri = null
                    onClose()
                },
            )
        } else {
            CameraXViewfinderContent(
                systemCameraError = systemCameraError,
                onClearSystemCameraError = { systemCameraError = null },
                onImageSaved = { uri ->
                    systemCameraError = null
                    capturedUri = uri
                },
                onLaunchSystemCamera = launchSystemCamera,
                onUseGalleryInstead = onUseGalleryInstead,
                onClose = onClose,
            )
        }
    }
}

@SuppressLint("ClickableViewAccessibility")
@Composable
private fun CameraXViewfinderContent(
    systemCameraError: String?,
    onClearSystemCameraError: () -> Unit,
    onImageSaved: (Uri) -> Unit,
    onLaunchSystemCamera: () -> Unit,
    onUseGalleryInstead: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var lensFacing by rememberSaveable { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var flashMode by rememberSaveable { mutableIntStateOf(ImageCapture.FLASH_MODE_AUTO) }
    var showGridOverlay by rememberSaveable { mutableStateOf(true) }
    var isCapturing by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var captureError by remember { mutableStateOf<String?>(null) }
    var hasMultipleCameras by remember { mutableStateOf(false) }
    var hasFlashUnit by remember { mutableStateOf(false) }
    var retryCount by remember { mutableIntStateOf(0) }
    var maxZoomRatio by remember { mutableFloatStateOf(1f) }
    var zoomRatio by remember { mutableFloatStateOf(1f) }
    var focusTapOffset by remember { mutableStateOf<Offset?>(null) }

    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }

    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    val previewView = remember(context) {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            cameraExecutor.shutdown()
        }
    }

    LaunchedEffect(flashMode, imageCapture, hasFlashUnit) {
        imageCapture?.flashMode = if (hasFlashUnit) flashMode else ImageCapture.FLASH_MODE_OFF
    }

    DisposableEffect(lifecycleOwner, previewView, lensFacing, retryCount) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        var activeProvider: ProcessCameraProvider? = null
        var boundUseCases: List<UseCase> = emptyList()
        var isDisposed = false

        val listener = Runnable {
            if (isDisposed) return@Runnable
            try {
                val provider = cameraProviderFuture.get()
                if (isDisposed) return@Runnable

                val hasBack = runCatching {
                    provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
                }.getOrDefault(false)
                val hasFront = runCatching {
                    provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
                }.getOrDefault(false)
                val selector = when {
                    lensFacing == CameraSelector.LENS_FACING_FRONT && hasFront ->
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    hasBack -> CameraSelector.DEFAULT_BACK_CAMERA
                    hasFront -> CameraSelector.DEFAULT_FRONT_CAMERA
                    else -> provider.availableCameraInfos.firstOrNull()?.cameraSelector
                }

                mainExecutor.execute {
                    if (isDisposed) return@execute
                    try {
                        activeProvider = provider
                        hasMultipleCameras = hasBack && hasFront

                        if (selector == null) {
                            cameraError = context.getString(R.string.camera_init_error)
                            return@execute
                        }

                        val preview = Preview.Builder().build().apply {
                            surfaceProvider = previewView.surfaceProvider
                        }
                        val capture = ImageCapture.Builder()
                            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                            .setFlashMode(ImageCapture.FLASH_MODE_OFF)
                            .build()

                        provider.unbindAll()
                        val camera = provider.bindToLifecycle(
                            lifecycleOwner,
                            selector,
                            preview,
                            capture,
                        )
                        boundUseCases = listOf(preview, capture)
                        val supportsFlash = camera.cameraInfo.hasFlashUnit()
                        hasFlashUnit = supportsFlash
                        val zoomState = camera.cameraInfo.zoomState.value
                        maxZoomRatio = zoomState?.maxZoomRatio ?: 1f
                        zoomRatio = 1f
                        capture.flashMode = if (supportsFlash) flashMode else ImageCapture.FLASH_MODE_OFF
                        imageCapture = capture
                        boundCamera = camera
                        cameraError = null
                        captureError = null
                        onClearSystemCameraError()
                    } catch (e: Exception) {
                        cameraError = e.localizedMessage ?: context.getString(R.string.camera_init_error)
                    }
                }
            } catch (e: Exception) {
                mainExecutor.execute {
                    if (!isDisposed) {
                        cameraError = e.localizedMessage ?: context.getString(R.string.camera_init_error)
                    }
                }
            }
        }

        cameraProviderFuture.addListener(listener, cameraExecutor)

        onDispose {
            isDisposed = true
            imageCapture = null
            boundCamera = null
            val providerToUnbind = activeProvider
            val useCasesToUnbind = boundUseCases
            if (providerToUnbind != null && useCasesToUnbind.isNotEmpty()) {
                mainExecutor.execute {
                    runCatching { providerToUnbind.unbind(*useCasesToUnbind.toTypedArray()) }
                }
            }
        }
    }

    LaunchedEffect(focusTapOffset) {
        if (focusTapOffset != null) {
            delay(950L)
            focusTapOffset = null
        }
    }

    LaunchedEffect(lensFacing, cameraError) {
        focusTapOffset = null
    }

    LaunchedEffect(previewView, boundCamera) {
        previewView.setOnTouchListener { view, event ->
            if (event.action == MotionEvent.ACTION_UP) {
                val camera = boundCamera ?: return@setOnTouchListener false
                focusTapOffset = Offset(event.x, event.y)
                val point = previewView.meteringPointFactory.createPoint(event.x, event.y)
                val action = FocusMeteringAction.Builder(point).build()
                camera.cameraControl.startFocusAndMetering(action)
                view.performClick()
            }
            true
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        if (cameraError == null) {
            AndroidView(
                factory = { previewView },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("camerax_preview_view"),
            )
            AnimatedVisibility(
                visible = showGridOverlay,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                CameraGridOverlay(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("camera_grid_overlay"),
                )
            }
            focusTapOffset?.let { tapPoint ->
                FocusReticleIndicator(
                    center = tapPoint,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(DarkNavy950)
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkNavy900),
                    border = BorderStroke(1.dp, DarkNavy700),
                    modifier = Modifier.widthIn(max = 400.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = systemCameraError ?: cameraError ?: stringResource(R.string.camera_init_error),
                            style = MaterialTheme.typography.bodyMedium,
                            color = DarkPaperWhite,
                            textAlign = TextAlign.Center,
                        )
                        Button(
                            onClick = {
                                cameraError = null
                                onClearSystemCameraError()
                                retryCount += 1
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DarkAmber500,
                                contentColor = DarkNavy950,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("camera_retry_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.camera_retry),
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        OutlinedButton(
                            onClick = onLaunchSystemCamera,
                            border = BorderStroke(1.dp, DarkNavy700),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = DarkNavy800,
                                contentColor = DarkPaperWhite,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("camera_system_fallback_button"),
                        ) {
                            Text(stringResource(R.string.camera_open_system))
                        }
                        OutlinedButton(
                            onClick = onUseGalleryInstead,
                            border = BorderStroke(1.dp, DarkNavy700),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = DarkNavy800,
                                contentColor = DarkPaperWhite,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("camera_error_gallery_button"),
                        ) {
                            Text(stringResource(R.string.camera_use_gallery))
                        }
                    }
                }
            }
        }

        // Top Camera Controls Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(DarkNavy950.copy(alpha = 0.65f))
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("camera_close_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.camera_close_cd),
                    tint = DarkPureWhite,
                )
            }

            Text(
                text = stringResource(R.string.camera_title).uppercase(),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    color = DarkAmber400,
                    letterSpacing = 1.4.sp,
                ),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (hasFlashUnit) {
                    IconButton(
                        onClick = {
                            flashMode = when (flashMode) {
                                ImageCapture.FLASH_MODE_AUTO -> ImageCapture.FLASH_MODE_ON
                                ImageCapture.FLASH_MODE_ON -> ImageCapture.FLASH_MODE_OFF
                                else -> ImageCapture.FLASH_MODE_AUTO
                            }
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("camera_flash_button"),
                    ) {
                        val flashIcon = when (flashMode) {
                            ImageCapture.FLASH_MODE_ON -> Icons.Filled.FlashOn
                            ImageCapture.FLASH_MODE_OFF -> Icons.Filled.FlashOff
                            else -> Icons.Filled.FlashAuto
                        }
                        Icon(
                            imageVector = flashIcon,
                            contentDescription = stringResource(R.string.camera_flash_cd),
                            tint = if (flashMode == ImageCapture.FLASH_MODE_ON) DarkAmber500 else DarkPureWhite,
                        )
                    }
                }

                if (hasMultipleCameras) {
                    IconButton(
                        onClick = {
                            lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                                CameraSelector.LENS_FACING_FRONT
                            } else {
                                CameraSelector.LENS_FACING_BACK
                            }
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("camera_switch_lens_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Cameraswitch,
                            contentDescription = stringResource(R.string.camera_switch_lens_cd),
                            tint = DarkPureWhite,
                        )
                    }
                }
            }
        }

        if (captureError != null && cameraError == null) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = DarkNavy900.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, DarkAmber500.copy(alpha = 0.6f)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 68.dp, start = 16.dp, end = 16.dp)
                    .testTag("camera_capture_error_banner"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = captureError ?: stringResource(R.string.camera_capture_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = DarkPaperWhite,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    IconButton(
                        onClick = { captureError = null },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.action_cancel),
                            tint = DarkPureWhite,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }

        // Zoom preset pill when camera supports optical/digital zoom
        if (cameraError == null && maxZoomRatio >= 1.5f) {
            val zoomCd = stringResource(R.string.camera_zoom_toggle_cd)
            Surface(
                onClick = {
                    val camera = boundCamera ?: return@Surface
                    val nextZoom = when {
                        zoomRatio < 1.5f -> 2f.coerceAtMost(maxZoomRatio)
                        else -> 1f
                    }
                    zoomRatio = nextZoom
                    camera.cameraControl.setZoomRatio(nextZoom)
                },
                shape = CircleShape,
                color = DarkNavy900.copy(alpha = 0.78f),
                border = BorderStroke(
                    1.dp,
                    if (zoomRatio > 1.05f) DarkAmber500 else DarkNavy700,
                ),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 128.dp)
                    .minimumInteractiveComponentSize()
                    .semantics(mergeDescendants = true) {
                        contentDescription = zoomCd
                    }
                    .testTag("camera_zoom_toggle_button"),
            ) {
                Text(
                    text = String.format(Locale.US, "%.1fx", zoomRatio),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = if (zoomRatio > 1.05f) DarkAmber400 else DarkPureWhite,
                    ),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
        }

        // Bottom Shutter & Gallery Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(DarkNavy950.copy(alpha = 0.72f))
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(
                onClick = onUseGalleryInstead,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(DarkNavy800.copy(alpha = 0.85f))
                    .testTag("camera_gallery_fallback_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.PhotoLibrary,
                    contentDescription = stringResource(R.string.action_gallery),
                    tint = DarkPureWhite,
                )
            }

            // Shutter Button
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .border(4.dp, DarkAmber500, CircleShape)
                    .padding(6.dp)
                    .clip(CircleShape)
                    .background(if (isCapturing) DarkNavy700 else DarkPureWhite)
                    .clickable(enabled = !isCapturing && imageCapture != null && cameraError == null) {
                        val capture = imageCapture ?: return@clickable
                        captureError = null
                        isCapturing = true
                        val photoFile = try {
                            ImageUtils.createCameraImageFile(context)
                        } catch (e: Exception) {
                            isCapturing = false
                            captureError = e.localizedMessage ?: context.getString(R.string.camera_capture_error)
                            return@clickable
                        }
                        val outputOptions = ImageCapture.OutputFileOptions.Builder(photoFile).build()
                        capture.takePicture(
                            outputOptions,
                            cameraExecutor,
                            object : ImageCapture.OnImageSavedCallback {
                                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                    val resultUri = outputFileResults.savedUri ?: runCatching {
                                        ImageUtils.getCameraFileUri(context, photoFile)
                                    }.getOrElse { Uri.fromFile(photoFile) }
                                    mainExecutor.execute {
                                        isCapturing = false
                                        onImageSaved(resultUri)
                                    }
                                }

                                override fun onError(exception: ImageCaptureException) {
                                    photoFile.delete()
                                    mainExecutor.execute {
                                        isCapturing = false
                                        captureError = exception.localizedMessage
                                            ?: context.getString(R.string.camera_capture_error)
                                    }
                                }
                            },
                        )
                    }
                    .testTag("camera_shutter_button"),
                contentAlignment = Alignment.Center,
            ) {
                if (isCapturing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        color = DarkAmber500,
                        strokeWidth = 3.dp,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.CameraAlt,
                        contentDescription = stringResource(R.string.camera_capture_cd),
                        tint = DarkNavy950,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }

            IconButton(
                onClick = { showGridOverlay = !showGridOverlay },
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (showGridOverlay) {
                            DarkAmber500.copy(alpha = 0.22f)
                        } else {
                            DarkNavy800.copy(alpha = 0.85f)
                        },
                    )
                    .border(
                        width = 1.dp,
                        color = if (showGridOverlay) {
                            DarkAmber500.copy(alpha = 0.7f)
                        } else {
                            Color.Transparent
                        },
                        shape = CircleShape,
                    )
                    .testTag("camera_grid_toggle_button"),
            ) {
                Icon(
                    imageVector = if (showGridOverlay) Icons.Filled.GridOn else Icons.Filled.GridOff,
                    contentDescription = stringResource(R.string.camera_grid_toggle_cd),
                    tint = if (showGridOverlay) DarkAmber400 else DarkPureWhite,
                )
            }
        }
    }
}

@Composable
private fun CameraGridOverlay(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val shadowStroke = 2.dp.toPx()
        val lineStroke = 1.dp.toPx()
        val shadowColor = Color.Black.copy(alpha = 0.30f)
        val gridLineColor = DarkPureWhite.copy(alpha = 0.48f)
        val accentColor = DarkAmber400.copy(alpha = 0.78f)

        val xThirds = floatArrayOf(w / 3f, (w * 2f) / 3f)
        val yThirds = floatArrayOf(h / 3f, (h * 2f) / 3f)

        // Vertical rule-of-thirds lines
        xThirds.forEach { x ->
            drawLine(
                color = shadowColor,
                start = Offset(x, 0f),
                end = Offset(x, h),
                strokeWidth = shadowStroke,
            )
            drawLine(
                color = gridLineColor,
                start = Offset(x, 0f),
                end = Offset(x, h),
                strokeWidth = lineStroke,
            )
        }

        // Horizontal rule-of-thirds lines
        yThirds.forEach { y ->
            drawLine(
                color = shadowColor,
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = shadowStroke,
            )
            drawLine(
                color = gridLineColor,
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = lineStroke,
            )
        }

        // Center alignment crosshair reticle
        val centerX = w / 2f
        val centerY = h / 2f
        val arm = 12.dp.toPx()
        val reticleStroke = 1.5.dp.toPx()
        drawLine(
            color = shadowColor,
            start = Offset(centerX - arm, centerY),
            end = Offset(centerX + arm, centerY),
            strokeWidth = reticleStroke + 1.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawLine(
            color = shadowColor,
            start = Offset(centerX, centerY - arm),
            end = Offset(centerX, centerY + arm),
            strokeWidth = reticleStroke + 1.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawLine(
            color = accentColor,
            start = Offset(centerX - arm, centerY),
            end = Offset(centerX + arm, centerY),
            strokeWidth = reticleStroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = accentColor,
            start = Offset(centerX, centerY - arm),
            end = Offset(centerX, centerY + arm),
            strokeWidth = reticleStroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun FocusReticleIndicator(
    center: Offset,
    modifier: Modifier = Modifier,
) {
    val scale = remember(center) { Animatable(1.35f) }
    LaunchedEffect(center) {
        scale.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 180),
        )
    }
    Canvas(modifier = modifier) {
        val radius = 26.dp.toPx() * scale.value
        drawCircle(
            color = Color.Black.copy(alpha = 0.35f),
            radius = radius,
            center = center,
            style = Stroke(width = 3.5.dp.toPx()),
        )
        drawCircle(
            color = DarkAmber400,
            radius = radius,
            center = center,
            style = Stroke(width = 2.dp.toPx()),
        )
    }
}

@Composable
private fun CapturedPhotoReview(
    photoUri: Uri,
    onRetake: () -> Unit,
    onConfirm: () -> Unit,
    onClose: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AsyncImage(
            model = photoUri,
            contentDescription = stringResource(R.string.cd_finding_photo),
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .testTag("camerax_captured_preview"),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(DarkNavy950.copy(alpha = 0.72f))
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.camera_close_cd),
                    tint = DarkPureWhite,
                )
            }
            Text(
                text = stringResource(R.string.camera_title).uppercase(),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    color = DarkAmber400,
                    letterSpacing = 1.4.sp,
                ),
            )
            Spacer(modifier = Modifier.size(48.dp))
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(DarkNavy950.copy(alpha = 0.85f))
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton(
                onClick = onRetake,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, DarkNavy700),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = DarkNavy800,
                    contentColor = DarkPaperWhite,
                ),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .height(50.dp)
                    .semantics(mergeDescendants = true) {}
                    .testTag("camera_retake_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.camera_retake))
            }

            Button(
                onClick = onConfirm,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = DarkAmber500,
                    contentColor = DarkNavy950,
                ),
                modifier = Modifier
                    .weight(1.2f)
                    .minimumInteractiveComponentSize()
                    .height(50.dp)
                    .semantics(mergeDescendants = true) {}
                    .testTag("camera_use_photo_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.camera_use_photo),
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun CameraPermissionPrompt(
    permissionRequested: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onUseGallery: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context.findActivity()
    val shouldShowRationale = activity?.let {
        ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.CAMERA)
    } ?: true
    val isPermanentlyDenied = permissionRequested && !shouldShowRationale
    val colorScheme = MaterialTheme.colorScheme

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp),
    ) {
        IconButton(
            onClick = onClose,
            modifier = Modifier
                .align(Alignment.TopStart)
                .minimumInteractiveComponentSize()
                .testTag("camera_permission_close_button"),
        ) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = stringResource(R.string.camera_close_cd),
                tint = colorScheme.onSurface,
            )
        }

        Card(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .widthIn(max = 420.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
            border = BorderStroke(1.dp, colorScheme.outline),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, colorScheme.outline),
                    modifier = Modifier.size(54.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.CameraAlt,
                            contentDescription = null,
                            tint = colorScheme.primary,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.camera_permission_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )

                Text(
                    text = stringResource(R.string.camera_permission_rationale),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                if (isPermanentlyDenied) {
                    Text(
                        text = stringResource(R.string.camera_permission_permanently_denied),
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.error,
                        textAlign = TextAlign.Center,
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Button(
                    onClick = if (isPermanentlyDenied) onOpenSettings else onRequestPermission,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorScheme.primary,
                        contentColor = colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .height(50.dp)
                        .testTag("camera_grant_permission_button"),
                ) {
                    Text(
                        text = if (isPermanentlyDenied) {
                            stringResource(R.string.camera_open_settings)
                        } else {
                            stringResource(R.string.camera_grant_permission)
                        },
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                OutlinedButton(
                    onClick = onUseGallery,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, colorScheme.outline),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = colorScheme.surfaceVariant,
                        contentColor = colorScheme.onSurfaceVariant,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .height(48.dp)
                        .testTag("camera_permission_gallery_button"),
                ) {
                    Text(stringResource(R.string.camera_use_gallery))
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
