package lt.cekiukas.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ScheduleSend
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import lt.cekiukas.app.ui.components.ForestCard
import lt.cekiukas.app.ui.theme.ForestColors
import lt.cekiukas.app.ui.theme.LocalAppStrings
import java.io.File

private const val MAX_RECEIPT_PARTS = 4

@Composable
fun ScanScreen(
    isAnalyzing: Boolean,
    hasApiKey: Boolean,
    onImageSelected: (Uri) -> Unit,
    onImagesSelected: (List<Uri>) -> Unit = { uris -> uris.firstOrNull()?.let(onImageSelected) },
    onEnqueueForLater: (Uri) -> Unit,
    onManualEntry: () -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val strings = LocalAppStrings.current
    var queueNextPick by remember { mutableStateOf(false) }
    var capturedParts by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var showMultiPhotoPrompt by remember { mutableStateOf(false) }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            if (queueNextPick) {
                queueNextPick = false
                onEnqueueForLater(uri)
            } else {
                onImageSelected(uri)
            }
        } else {
            queueNextPick = false
        }
    }

    var flashEnabled by remember { mutableStateOf(false) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ForestColors.Background)
    ) {
        if (hasCameraPermission) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val previewView = PreviewView(ctx).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                    }
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                    cameraProviderFuture.addListener({
                        try {
                            val cameraProvider = cameraProviderFuture.get()
                            val preview = Preview.Builder().build().also {
                                it.surfaceProvider = previewView.surfaceProvider
                            }
                            val capture = ImageCapture.Builder()
                                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                                .setFlashMode(
                                    if (flashEnabled) ImageCapture.FLASH_MODE_ON
                                    else ImageCapture.FLASH_MODE_OFF
                                )
                                .build()
                            imageCapture = capture

                            cameraProvider.unbindAll()
                            cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_BACK_CAMERA,
                                preview,
                                capture
                            )
                        } catch (e: Exception) {
                            cameraError = "Nepavyko paleisti kameros: ${e.localizedMessage ?: "nežinoma klaida"}"
                        }
                    }, ContextCompat.getMainExecutor(ctx))
                    previewView
                }
            )

            DisposableEffect(lifecycleOwner) {
                onDispose {
                    runCatching {
                        ProcessCameraProvider.getInstance(context).get().unbindAll()
                    }
                }
            }

            // Receipt framing guide overlay
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(start = 28.dp, end = 28.dp, top = 80.dp, bottom = 128.dp)
                    .border(
                        width = 2.dp,
                        color = ForestColors.Mint.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(20.dp)
                    )
            )

            // Top controls overlay
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalIconButton(
                        onClick = onBack,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = Color.Black.copy(alpha = 0.55f),
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Uždaryti kamerą"
                        )
                    }

                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = Color.Black.copy(alpha = 0.55f)
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = if (capturedParts.isNotEmpty()) {
                                "Dalis ${capturedParts.size + 1}/$MAX_RECEIPT_PARTS · fotografuokite tęsinį"
                            } else {
                                strings.pointCameraHint
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }

                    FilledTonalIconButton(
                        onClick = {
                            flashEnabled = !flashEnabled
                            imageCapture?.flashMode = if (flashEnabled) {
                                ImageCapture.FLASH_MODE_ON
                            } else {
                                ImageCapture.FLASH_MODE_OFF
                            }
                        },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = Color.Black.copy(alpha = 0.55f),
                            contentColor = if (flashEnabled) ForestColors.Amber else Color.White
                        )
                    ) {
                        Icon(
                            imageVector = if (flashEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                            contentDescription = "Blykstė"
                        )
                    }
                }

                if (!hasApiKey) {
                    Card(
                        onClick = onOpenSettings,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.noApiKeyBanner,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }

            // Bottom camera controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(ForestColors.BottomBar.copy(alpha = 0.92f))
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    FilledTonalIconButton(
                        onClick = {
                            queueNextPick = false
                            runCatching { photoPickerLauncher.launch("image/*") }
                                .onFailure { err ->
                                    cameraError = "Nepavyko atidaryti galerijos: ${err.localizedMessage ?: "nežinoma klaida"}"
                                }
                        },
                        enabled = !isAnalyzing,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = ForestColors.Card,
                            contentColor = ForestColors.TextPrimary
                        ),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = strings.galleryBtn)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(strings.galleryBtn, style = MaterialTheme.typography.labelSmall, color = ForestColors.TextPrimary)
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    FilledTonalIconButton(
                        onClick = {
                            val capture = imageCapture
                            if (capture == null) {
                                queueNextPick = true
                                runCatching { photoPickerLauncher.launch("image/*") }
                                return@FilledTonalIconButton
                            }
                            try {
                                val photoFile = File(context.cacheDir, "queue_cap_${System.currentTimeMillis()}.jpg")
                                val outputOptions = ImageCapture.OutputFileOptions.Builder(photoFile).build()
                                capture.takePicture(
                                    outputOptions,
                                    ContextCompat.getMainExecutor(context),
                                    object : ImageCapture.OnImageSavedCallback {
                                        override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                            onEnqueueForLater(Uri.fromFile(photoFile))
                                        }

                                        override fun onError(exception: ImageCaptureException) {
                                            cameraError = "Nepavyko nufotografuoti į eilę: ${exception.localizedMessage ?: "klaida"}"
                                        }
                                    }
                                )
                            } catch (t: Throwable) {
                                cameraError = "Nepavyko nufotografuoti į eilę: ${t.localizedMessage ?: t.javaClass.simpleName}"
                            }
                        },
                        enabled = !isAnalyzing,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = ForestColors.AmberDark,
                            contentColor = ForestColors.Amber
                        ),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ScheduleSend, contentDescription = "Įdėti į eilę vėliau")
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Į eilę", style = MaterialTheme.typography.labelSmall, color = ForestColors.Amber)
                }

                Button(
                    onClick = {
                        val capture = imageCapture
                        if (capture == null) {
                            cameraError = "Kamera dar ruošiama – palaukite akimirką ir bandykite dar kartą."
                            return@Button
                        }
                        try {
                            val photoFile = File(context.cacheDir, "capture_${System.currentTimeMillis()}.jpg")
                            val outputOptions = ImageCapture.OutputFileOptions.Builder(photoFile).build()
                            capture.takePicture(
                                outputOptions,
                                ContextCompat.getMainExecutor(context),
                                object : ImageCapture.OnImageSavedCallback {
                                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                        val nextParts = (capturedParts + Uri.fromFile(photoFile)).take(MAX_RECEIPT_PARTS)
                                        capturedParts = nextParts
                                        showMultiPhotoPrompt = true
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        cameraError = "Nepavyko nufotografuoti: ${exception.localizedMessage ?: "kameros klaida"}"
                                    }
                                }
                            )
                        } catch (t: Throwable) {
                            cameraError = "Nepavyko nufotografuoti: ${t.localizedMessage ?: t.javaClass.simpleName}"
                        }
                    },
                    enabled = !isAnalyzing && capturedParts.size < MAX_RECEIPT_PARTS,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ForestColors.Mint,
                        contentColor = ForestColors.OnAccent
                    ),
                    modifier = Modifier
                        .size(74.dp)
                        .border(3.dp, Color.White, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = strings.takePhotoDesc,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (capturedParts.isNotEmpty() && !showMultiPhotoPrompt) {
                        FilledTonalIconButton(
                            onClick = {
                                val toSend = capturedParts
                                capturedParts = emptyList()
                                onImagesSelected(toSend)
                            },
                            enabled = !isAnalyzing,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = ForestColors.Mint,
                                contentColor = ForestColors.OnAccent
                            ),
                            modifier = Modifier.size(52.dp)
                        ) {
                            Icon(Icons.Default.Check, contentDescription = "Analizuoti")
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Analizuoti (${capturedParts.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = ForestColors.Mint
                        )
                    } else {
                        FilledTonalIconButton(
                            onClick = onManualEntry,
                            enabled = !isAnalyzing,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = ForestColors.Card,
                                contentColor = ForestColors.TextPrimary
                            ),
                            modifier = Modifier.size(52.dp)
                        ) {
                            Icon(Icons.Default.EditNote, contentDescription = strings.manualBtn)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(strings.manualBtn, style = MaterialTheme.typography.labelSmall, color = ForestColors.TextPrimary)
                    }
                }
            }

            // Kelių nuotraukų pasirinkimo kortelė po fotografavimo („Analizuoti“ arba „+ Pridėti dar dalį“)
            if (showMultiPhotoPrompt && capturedParts.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.72f))
                        .navigationBarsPadding()
                        .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 24.dp),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    ForestCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(18.dp)
                    ) {
                        Text(
                            text = if (capturedParts.size == 1) {
                                "Nuotrauka paruošta (1/$MAX_RECEIPT_PARTS)"
                            } else {
                                "Surinktos ${capturedParts.size} čekio dalys (maks. $MAX_RECEIPT_PARTS)"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = ForestColors.TextPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Jei čekis ilgas, galite nufotografuoti jo tęsinį – DI sujungs visas dalis į vieną čekį be dublikatų.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ForestColors.TextSecondary
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            itemsIndexed(capturedParts) { idx, partUri ->
                                Box(
                                    modifier = Modifier
                                        .size(width = 72.dp, height = 94.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(1.dp, ForestColors.Mint.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                                ) {
                                    AsyncImage(
                                        model = partUri,
                                        contentDescription = "Čekio dalis ${idx + 1}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(bottomEnd = 8.dp),
                                        color = ForestColors.Mint,
                                        modifier = Modifier.align(Alignment.TopStart)
                                    ) {
                                        Text(
                                            text = "${idx + 1}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = ForestColors.OnAccent,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(3.dp)
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.65f))
                                            .clickable {
                                                val updated = capturedParts.toMutableList().also { it.removeAt(idx) }
                                                capturedParts = updated
                                                if (updated.isEmpty()) showMultiPhotoPrompt = false
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Pašalinti dalį",
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (capturedParts.size < MAX_RECEIPT_PARTS) {
                                OutlinedButton(
                                    onClick = { showMultiPhotoPrompt = false },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AddAPhoto,
                                        contentDescription = null,
                                        tint = ForestColors.Amber,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "+ Pridėti dar dalį",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ForestColors.TextPrimary
                                    )
                                }
                            }
                            Button(
                                onClick = {
                                    val toAnalyze = capturedParts
                                    showMultiPhotoPrompt = false
                                    capturedParts = emptyList()
                                    onImagesSelected(toAnalyze)
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ForestColors.Mint,
                                    contentColor = ForestColors.OnAccent
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Analizuoti", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        } else {
            // Permission not granted fallback UI
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                FilledTonalIconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(16.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Atgal")
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                        tint = ForestColors.Mint
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = strings.cameraPermTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        color = ForestColors.TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = strings.cameraPermDesc,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ForestColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Button(
                        onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.grantCameraPerm)
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    FilledTonalButton(
                        onClick = {
                            runCatching { photoPickerLauncher.launch("image/*") }
                                .onFailure { err ->
                                    cameraError = "Nepavyko atidaryti galerijos: ${err.localizedMessage ?: "nežinoma klaida"}"
                                }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.pickFromGallery)
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = onManualEntry,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.EditNote, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.enterManually)
                    }
                }
            }
        }
    }

    cameraError?.let { errorText ->
        AlertDialog(
            onDismissRequest = { cameraError = null },
            title = { Text(strings.cameraErrorTitle) },
            text = { Text(errorText) },
            confirmButton = {
                TextButton(onClick = { cameraError = null }) {
                    Text(strings.ok)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        cameraError = null
                        onManualEntry()
                    }
                ) {
                    Text(strings.enterManually)
                }
            }
        )
    }
}
