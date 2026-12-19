package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.os.Build
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.core.EthioHaptics
import com.example.core.LocalizedStrings
import com.example.model.EffectiveSubscriptionInfo
import com.example.model.FoodAnalysisResult
import com.example.model.PlanTier
import com.example.model.SubscriptionStatus
import com.example.ui.FoodScannerUiState
import com.example.ui.components.CameraFramingOverlay
import com.example.ui.components.ETHIOPIAN_DISH_HINTS
import com.example.ui.components.MacroSplitProgressBar
import com.example.ui.components.ScanningMealPreviewBox
import kotlin.math.roundToInt

@Composable
fun FoodScannerScreen(
    strings: LocalizedStrings,
    subscriptionInfo: EffectiveSubscriptionInfo,
    scannerState: FoodScannerUiState,
    isLoggingMeal: Boolean,
    onAnalyzeBitmap: (Bitmap, String) -> Unit,
    onResetScanner: () -> Unit,
    onLogMeal: (FoodAnalysisResult, String) -> Unit,
    onOpenUpgradeModal: (PlanTier) -> Unit,
    onScannerError: (String) -> Unit = {},
    onOpenApiTokenModal: () -> Unit = {},
    activeEngineLabel: String = "Gemini AI Vision"
) {
    val context = LocalContext.current
    var selectedDishHint by remember { mutableStateOf(ETHIOPIAN_DISH_HINTS.first()) }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            try {
                val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val source = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        decoder.isMutableRequired = true
                        val maxSide = maxOf(info.size.width, info.size.height)
                        if (maxSide > 1600) {
                            val scale = 1600f / maxSide.toFloat()
                            decoder.setTargetSize(
                                (info.size.width * scale).toInt().coerceAtLeast(1),
                                (info.size.height * scale).toInt().coerceAtLeast(1)
                            )
                        }
                    }
                } else {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, bounds)
                    }
                    var sample = 1
                    while ((bounds.outWidth / sample) > 1600 || (bounds.outHeight / sample) > 1600) {
                        sample *= 2
                    }
                    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, opts)
                    }
                }
                if (bitmap != null) {
                    onAnalyzeBitmap(bitmap, selectedDishHint.promptHint)
                } else {
                    onScannerError("Could not decode the selected photo. Try another image.")
                }
            } catch (e: Exception) {
                Log.e("FoodScanner", "Failed to load selected gallery photo", e)
                onScannerError("Unable to open gallery photo: ${e.localizedMessage ?: "Unsupported image"}")
            }
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.scannerTitle,
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "Snap a dish for real AI calories, macros & micronutrients.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (subscriptionInfo.canUseFoodScanner) {
                                Surface(
                                    color = if (subscriptionInfo.canUseUnlimitedScans) {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.primaryContainer
                                    },
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = if (subscriptionInfo.canUseUnlimitedScans) {
                                            strings.unlimitedScans
                                        } else {
                                            "${subscriptionInfo.scansRemainingToday}/${subscriptionInfo.dailyScanLimit}"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (subscriptionInfo.canUseUnlimitedScans) {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        },
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = onOpenApiTokenModal,
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)),
                                modifier = Modifier.testTag("scanner_ai_engine_badge")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Key,
                                        contentDescription = "Configure AI engine key",
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = activeEngineLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!subscriptionInfo.canUseFoodScanner) {
                item {
                    PremiumFeatureLockedCard(
                        title = strings.scannerTitle,
                        description = if (subscriptionInfo.status == SubscriptionStatus.PENDING_VERIFICATION) {
                            strings.pendingBannerDesc
                        } else {
                            strings.freeBannerDesc
                        },
                        imageResId = R.drawable.img_scanner_hero,
                        isPending = subscriptionInfo.status == SubscriptionStatus.PENDING_VERIFICATION,
                        ctaLabel = strings.upgradeNow,
                        onUpgradeClick = { onOpenUpgradeModal(PlanTier.ECONOMY) }
                    )
                }
            } else if (!subscriptionInfo.canUseUnlimitedScans && subscriptionInfo.scansRemainingToday <= 0 &&
                scannerState is FoodScannerUiState.Idle
            ) {
                item {
                    PremiumFeatureLockedCard(
                        title = strings.economyLimitReachedTitle,
                        description = strings.economyLimitReachedDesc,
                        imageResId = R.drawable.img_scanner_hero,
                        isPending = false,
                        ctaLabel = strings.upgradeToPremium,
                        onUpgradeClick = { onOpenUpgradeModal(PlanTier.PREMIUM) }
                    )
                }
            } else {
                item {
                    AnimatedContent(
                        targetState = scannerState,
                        contentKey = { it::class },
                        transitionSpec = {
                            (fadeIn(tween(240)) + scaleIn(initialScale = 0.97f, animationSpec = tween(240))) togetherWith
                                fadeOut(tween(160))
                        },
                        label = "scanner_state_transition"
                    ) { state ->
                        when (state) {
                            is FoodScannerUiState.Idle -> {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    // Optional Ethiopian Dish Hint chips
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = "Dish Hint (Optional)",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        val chipView = LocalView.current
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            ETHIOPIAN_DISH_HINTS.forEach { hint ->
                                                FilterChip(
                                                    selected = selectedDishHint.id == hint.id,
                                                    onClick = {
                                                        EthioHaptics.tap(chipView)
                                                        selectedDishHint = hint
                                                    },
                                                    label = { Text(hint.label) },
                                                    modifier = Modifier
                                                        .height(48.dp)
                                                        .testTag("dish_hint_${hint.id}")
                                                )
                                            }
                                        }
                                    }

                                    LiveCameraCaptureCard(
                                        strings = strings,
                                        hasCameraPermission = hasCameraPermission,
                                        framingHintLabel = if (selectedDishHint.id == "auto") {
                                            "Center your Injera, Wat, or plate"
                                        } else {
                                            "Framing: ${selectedDishHint.label}"
                                        },
                                        onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                                        onCapturedBitmap = { bmp ->
                                            onAnalyzeBitmap(bmp, selectedDishHint.promptHint)
                                        },
                                        onCaptureError = onScannerError,
                                        onPickFromGallery = {
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        }
                                    )
                                }
                            }
                            is FoodScannerUiState.Analyzing -> {
                                Card(
                                    shape = RoundedCornerShape(22.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    ScanningMealPreviewBox(
                                        bitmap = state.previewBitmap,
                                        statusLabel = strings.analyzingMeal,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            }
                            is FoodScannerUiState.ResultReady -> {
                                NutritionBreakdownResultCard(
                                    strings = strings,
                                    previewBitmap = state.previewBitmap,
                                    result = state.result,
                                    showFullNutrientsByGram = subscriptionInfo.canUseFullNutrientGramBreakdown,
                                    isLogging = isLoggingMeal,
                                    onRetake = onResetScanner,
                                    onUpgradeEconomyOrPremium = { onOpenUpgradeModal(PlanTier.ECONOMY) },
                                    onLogMeal = { mealType -> onLogMeal(state.result, mealType) }
                                )
                            }
                            is FoodScannerUiState.Error -> {
                                val isTokenError = state.message.contains("App Check", ignoreCase = true) ||
                                    state.message.contains("API", ignoreCase = true) ||
                                    state.message.contains("403", ignoreCase = true) ||
                                    state.message.contains("401", ignoreCase = true)
                                Card(
                                    shape = RoundedCornerShape(20.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text(
                                            text = state.message,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            style = MaterialTheme.typography.bodyLarge
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Button(
                                                onClick = onResetScanner,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.height(48.dp)
                                            ) {
                                                Icon(Icons.Rounded.Refresh, contentDescription = null)
                                                Spacer(Modifier.width(8.dp))
                                                Text(strings.retakeBtn)
                                            }
                                            if (isTokenError) {
                                                OutlinedButton(
                                                    onClick = onOpenApiTokenModal,
                                                    shape = RoundedCornerShape(12.dp),
                                                    modifier = Modifier
                                                        .height(48.dp)
                                                        .testTag("scanner_add_api_token_button")
                                                ) {
                                                    Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("Add API Token", fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(76.dp)) }
        }
    }
}

@Composable
private fun LiveCameraCaptureCard(
    strings: LocalizedStrings,
    hasCameraPermission: Boolean,
    framingHintLabel: String,
    onRequestPermission: () -> Unit,
    onCapturedBitmap: (Bitmap) -> Unit,
    onCaptureError: (String) -> Unit,
    onPickFromGallery: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var useFrontCamera by remember { mutableStateOf(false) }
    var torchEnabled by remember { mutableStateOf(false) }
    var zoomRatio by remember { mutableFloatStateOf(1f) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }

    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    if (hasCameraPermission) {
        DisposableEffect(lifecycleOwner, useFrontCamera) {
            val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
            val executor = ContextCompat.getMainExecutor(context)
            var provider: ProcessCameraProvider? = null
            cameraProviderFuture.addListener({
                try {
                    provider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val selector = if (useFrontCamera) {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    } else {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }
                    provider?.unbindAll()
                    val cam = provider?.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
                    boundCamera = cam
                    torchEnabled = false
                    zoomRatio = 1f
                    cam?.cameraControl?.setZoomRatio(1f)
                } catch (e: Exception) {
                    Log.e("FoodScanner", "CameraX bind failed", e)
                    boundCamera = null
                    onCaptureError("Camera unavailable on this device. Please use Gallery to scan a meal photo.")
                }
            }, executor)
            onDispose {
                boundCamera?.cameraControl?.enableTorch(false)
                boundCamera = null
                provider?.unbindAll()
            }
        }
    }

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (hasCameraPermission) {
                val cameraView = LocalView.current
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(330.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.Black)
                ) {
                    AndroidView(
                        factory = { previewView },
                        modifier = Modifier.fillMaxSize()
                    )
                    CameraFramingOverlay(hintLabel = framingHintLabel)

                    // Top overlay controls: Torch & Zoom
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0x99101417)
                        ) {
                            IconButton(
                                onClick = {
                                    EthioHaptics.tap(cameraView)
                                    val next = !torchEnabled
                                    torchEnabled = next
                                    boundCamera?.cameraControl?.enableTorch(next)
                                },
                                enabled = !useFrontCamera && boundCamera?.cameraInfo?.hasFlashUnit() == true,
                                modifier = Modifier.testTag("toggle_torch_button")
                            ) {
                                Icon(
                                    imageVector = if (torchEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                                    contentDescription = if (torchEnabled) "Turn flash off" else "Turn flash on",
                                    tint = if (torchEnabled) MaterialTheme.colorScheme.secondary else Color.White
                                )
                            }
                        }

                        Surface(
                            onClick = {
                                EthioHaptics.tap(cameraView)
                                val nextZoom = when {
                                    zoomRatio < 1.3f -> 1.5f
                                    zoomRatio < 1.8f -> 2.0f
                                    else -> 1.0f
                                }
                                zoomRatio = nextZoom
                                boundCamera?.cameraControl?.setZoomRatio(nextZoom)
                            },
                            shape = RoundedCornerShape(50),
                            color = Color(0x99101417),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("zoom_cycle_button")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            ) {
                                Text(
                                    text = if (zoomRatio == 1.5f) "1.5x" else "${zoomRatio.toInt()}x",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            EthioHaptics.tap(cameraView)
                            imageCapture.takePicture(
                                ContextCompat.getMainExecutor(context),
                                object : ImageCapture.OnImageCapturedCallback() {
                                    override fun onCaptureSuccess(image: ImageProxy) {
                                        try {
                                            val raw = image.toBitmap()
                                            val degrees = image.imageInfo.rotationDegrees.toFloat()
                                            val rotated = if (degrees != 0f) {
                                                val matrix = Matrix().apply { postRotate(degrees) }
                                                Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
                                            } else {
                                                raw
                                            }
                                            onCapturedBitmap(rotated)
                                        } finally {
                                            image.close()
                                        }
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        Log.e("FoodScanner", "Photo capture failed", exception)
                                        onCaptureError("Camera capture failed: ${exception.message ?: "Try picking a photo from Gallery."}")
                                    }
                                }
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.4f)
                            .height(50.dp)
                            .testTag("capture_meal_photo_button")
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(strings.takePhotoBtn)
                    }
                    OutlinedButton(
                        onClick = {
                            EthioHaptics.tap(cameraView)
                            useFrontCamera = !useFrontCamera
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(0.9f)
                            .height(50.dp)
                            .testTag("flip_camera_button")
                    ) {
                        Icon(Icons.Rounded.Cameraswitch, contentDescription = strings.flipCameraBtn)
                    }
                    OutlinedButton(
                        onClick = {
                            EthioHaptics.tap(cameraView)
                            onPickFromGallery()
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("pick_gallery_button")
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(strings.pickGalleryBtn)
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(18.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_scanner_hero),
                        contentDescription = "Food Scanner Preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0x99121212))
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = strings.cameraPermissionTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = strings.cameraPermissionDesc,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFE5E7EB)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onRequestPermission,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                    ) {
                        Text(strings.grantCameraBtn)
                    }
                    OutlinedButton(
                        onClick = onPickFromGallery,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("pick_gallery_button")
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(strings.pickGalleryBtn)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NutritionBreakdownResultCard(
    strings: LocalizedStrings,
    previewBitmap: Bitmap,
    result: FoodAnalysisResult,
    showFullNutrientsByGram: Boolean,
    isLogging: Boolean,
    onRetake: () -> Unit,
    onUpgradeEconomyOrPremium: () -> Unit,
    onLogMeal: (String) -> Unit
) {
    val mealTypes = listOf("Breakfast", "Lunch", "Dinner", "Snack")
    var selectedMealType by remember { mutableStateOf("Lunch") }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                bitmap = previewBitmap.asImageBitmap(),
                contentDescription = result.foodName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .clip(RoundedCornerShape(16.dp))
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(result.foodName, style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = result.portionSize,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = "${result.calories} kcal",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            // Primary Macros by Gram
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ScannerMacroPill(strings.proteinLabel, "${result.proteinGrams.roundToInt()}g", Modifier.weight(1f))
                ScannerMacroPill(strings.carbsLabel, "${result.carbsGrams.roundToInt()}g", Modifier.weight(1f))
                ScannerMacroPill(strings.fatsLabel, "${result.fatsGrams.roundToInt()}g", Modifier.weight(1f))
                ScannerMacroPill(strings.fiberLabel, "${result.fiberGrams.roundToInt()}g", Modifier.weight(1f))
            }

            MacroSplitProgressBar(
                proteinGrams = result.proteinGrams,
                carbsGrams = result.carbsGrams,
                fatsGrams = result.fatsGrams
            )

            // 2.1 Full Nutrients & Minerals Breakdown by Gram/mg (Included in BOTH Economy & Premium)
            if (showFullNutrientsByGram) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ScannerMacroPill(strings.sugarLabel, "${result.sugarGrams.roundToInt()}g", Modifier.weight(1f))
                    ScannerMacroPill(strings.sodiumLabel, "${result.sodiumMg.roundToInt()}mg", Modifier.weight(1f))
                    ScannerMacroPill("Score", "${result.healthScore}/10", Modifier.weight(1f))
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${strings.micronutrientsTitle} • Score ${result.healthScore}/10",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    if (showFullNutrientsByGram) {
                        if (result.mineralsDetail.isNotBlank()) {
                            Text(
                                text = "${strings.mineralsTitle}: ${result.mineralsDetail}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        if (result.vitaminsDetail.isNotBlank()) {
                            Text(
                                text = "${strings.vitaminsTitle}: ${result.vitaminsDetail}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        if (result.mineralsDetail.isBlank() && result.vitaminsDetail.isBlank()) {
                            Text(
                                text = result.micronutrients,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = strings.micronutrientsLockedHint,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = onUpgradeEconomyOrPremium,
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text(strings.upgradeNow)
                            }
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            ) {
                Text(
                    text = result.dietaryAdvice,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(12.dp)
                )
            }

            val resultView = LocalView.current
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                mealTypes.forEach { type ->
                    FilterChip(
                        selected = selectedMealType == type,
                        onClick = {
                            EthioHaptics.tap(resultView)
                            selectedMealType = type
                        },
                        label = { Text(type) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        EthioHaptics.tap(resultView)
                        onRetake()
                    },
                    enabled = !isLogging,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Text(strings.retakeBtn)
                }
                Button(
                    onClick = {
                        EthioHaptics.success(resultView)
                        onLogMeal(selectedMealType)
                    },
                    enabled = !isLogging,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(50.dp)
                        .testTag("log_analyzed_meal_button")
                ) {
                    if (isLogging) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(strings.logMealBtn)
                    }
                }
            }
        }
    }
}

@Composable
private fun ScannerMacroPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun PremiumFeatureLockedCard(
    title: String,
    description: String,
    imageResId: Int,
    isPending: Boolean,
    ctaLabel: String = "Upgrade",
    onUpgradeClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
            ) {
                Image(
                    painter = painterResource(id = imageResId),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0x55121212), Color(0xDD121212))
                            )
                        )
                )
                Surface(
                    color = MaterialTheme.colorScheme.secondary,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Locked",
                            tint = Color(0xFF1F1300),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (isPending) "PENDING" else "LOCKED",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF1F1300),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                )
            }

            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onUpgradeClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = Color(0xFF1F1300)
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("locked_feature_upgrade_button")
                ) {
                    Icon(Icons.Rounded.WorkspacePremium, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(ctaLabel, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
