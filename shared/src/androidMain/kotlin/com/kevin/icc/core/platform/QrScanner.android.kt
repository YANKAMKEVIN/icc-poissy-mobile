package com.kevin.icc.core.platform

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors

@Composable
actual fun QrScannerView(
    onResult: (String) -> Unit,
    onError: (String) -> Unit,
    torchEnabled: Boolean,
    modifier: Modifier
) {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted = it }

    if (!granted) {
        Column(
            modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Autorisation caméra nécessaire pour scanner les badges.", textAlign = TextAlign.Center)
            Button(
                onClick = { launcher.launch(Manifest.permission.CAMERA) },
                modifier = Modifier.padding(top = 12.dp)
            ) { Text("Autoriser la caméra") }
        }
        return
    }

    CameraPreview(onResult = onResult, onError = onError, torchEnabled = torchEnabled, modifier = modifier)
}

@Composable
private fun CameraPreview(
    onResult: (String) -> Unit,
    onError: (String) -> Unit,
    torchEnabled: Boolean,
    modifier: Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val lastEmit = remember { LongArray(1) }
    val scanner = remember {
        BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
        )
    }
    // Latest callback (the analyzer outlives recompositions).
    val currentOnResult by androidx.compose.runtime.rememberUpdatedState(onResult)
    // Use cases bound to the Activity lifecycle: they must be unbound when this composable leaves,
    // otherwise the camera keeps running (and scanning into the previous service) off-screen.
    val bound = remember { mutableListOf<androidx.camera.core.UseCase>() }
    val providerRef = remember { arrayOfNulls<ProcessCameraProvider>(1) }
    val disposed = remember { BooleanArray(1) }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose {
            disposed[0] = true
            providerRef[0]?.unbind(*bound.toTypedArray())
            bound.clear()
            analysisExecutor.shutdown()
            scanner.close()
        }
    }
    
    // We need the camera instance to toggle the torch.
    var camera by remember { mutableStateOf<androidx.camera.core.Camera?>(null) }
    
    // Watch for torch changes
    androidx.compose.runtime.LaunchedEffect(torchEnabled) {
        camera?.cameraControl?.enableTorch(torchEnabled)
    }

    Box(modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val previewView = PreviewView(ctx)
                // COMPATIBLE = TextureView (in the normal view hierarchy) instead of the default
                // PERFORMANCE SurfaceView, whose separate compositing layer overdraws adjacent
                // Compose UI (the feedback banner above was getting clipped/half-hidden).
                previewView.implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                val providerFuture = ProcessCameraProvider.getInstance(ctx)
                providerFuture.addListener({
                    if (disposed[0]) return@addListener
                    runCatching {
                        val provider = providerFuture.get()
                        providerRef[0] = provider
                        val preview = Preview.Builder().build().also {
                            it.setSurfaceProvider(previewView.surfaceProvider)
                        }
                        val analysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                            .also { it.setAnalyzer(analysisExecutor, QrAnalyzer(scanner) { value ->
                                val now = System.currentTimeMillis()
                                if (now - lastEmit[0] > 2_000) {
                                    lastEmit[0] = now
                                    currentOnResult(value)
                                }
                            }) }

                        provider.unbindAll()
                        bound.clear()
                        bound += listOf(preview, analysis)
                        camera = provider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            analysis
                        )
                        camera?.cameraControl?.enableTorch(torchEnabled)
                    }.onFailure { onError(it.message ?: "Erreur caméra") }
                }, ContextCompat.getMainExecutor(ctx))
                previewView
            }
        )
    }
}

private class QrAnalyzer(
    private val scanner: com.google.mlkit.vision.barcode.BarcodeScanner,
    private val onQr: (String) -> Unit
) : ImageAnalysis.Analyzer {
    @OptIn(ExperimentalGetImage::class)
    private var lastFrameMs = 0L

    override fun analyze(imageProxy: ImageProxy) {
        val mediaImage = imageProxy.image
        // ~6 inferences/s are plenty to catch a badge; running ML Kit on all ~30 fps for an
        // hour at the door drains the usher's battery.
        val now = System.currentTimeMillis()
        if (mediaImage == null || now - lastFrameMs < FRAME_INTERVAL_MS) {
            imageProxy.close()
            return
        }
        lastFrameMs = now
        val input = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
        scanner.process(input)
            .addOnSuccessListener { barcodes ->
                barcodes.firstNotNullOfOrNull { it.rawValue }?.let(onQr)
            }
            .addOnCompleteListener { imageProxy.close() }
    }

    private companion object {
        const val FRAME_INTERVAL_MS = 150L
    }
}
