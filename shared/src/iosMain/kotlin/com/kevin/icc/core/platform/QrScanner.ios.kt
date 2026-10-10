package com.kevin.icc.core.platform

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.interop.UIKitView
import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVCaptureDeviceInput
import platform.AVFoundation.AVCaptureMetadataOutput
import platform.AVFoundation.AVCaptureMetadataOutputObjectsDelegateProtocol
import platform.AVFoundation.AVCaptureOutput
import platform.AVFoundation.AVCaptureConnection
import platform.AVFoundation.AVCaptureSession
import platform.AVFoundation.AVCaptureVideoPreviewLayer
import platform.AVFoundation.AVLayerVideoGravityResizeAspectFill
import platform.AVFoundation.AVCaptureTorchModeOn
import platform.AVFoundation.AVCaptureTorchModeOff
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.AVMetadataMachineReadableCodeObject
import platform.AVFoundation.AVMetadataObjectTypeQRCode
import platform.AVFoundation.requestAccessForMediaType
import platform.AVFoundation.torchMode
import platform.AVFoundation.hasTorch
import platform.AVFoundation.isTorchModeSupported
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSProcessInfo
import platform.QuartzCore.CATransaction
import platform.UIKit.UIView
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

/** AVFoundation QR scanner embedded via UIKitView. */
@OptIn(ExperimentalForeignApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
actual fun QrScannerView(
    onResult: (String) -> Unit,
    onError: (String) -> Unit,
    torchEnabled: Boolean,
    modifier: Modifier
) {
    UIKitView(
        factory = { QrCameraView(onResult, onError) },
        update = { it.setTorch(torchEnabled) },
        // Stop the capture session when the scanner leaves the screen (camera indicator off,
        // no phantom scans into the previous service).
        onRelease = { it.stop() },
        modifier = modifier.fillMaxSize()
    )
}

@OptIn(ExperimentalForeignApi::class)
private class QrCameraView(
    private val onResult: (String) -> Unit,
    private val onError: (String) -> Unit
) : UIView(frame = CGRectMake(0.0, 0.0, 0.0, 0.0)), AVCaptureMetadataOutputObjectsDelegateProtocol {

    private val session = AVCaptureSession()
    private var previewLayer: AVCaptureVideoPreviewLayer? = null
    private var lastEmitMs: Long = 0
    private var released = false

    fun stop() {
        released = true
        if (session.running) session.stopRunning()
        setTorch(false)
    }

    init {
        AVCaptureDevice.requestAccessForMediaType(AVMediaTypeVideo) { granted ->
            // The callback arrives on a background queue: UIKit/layer and Compose state must be
            // touched on the main thread.
            dispatch_async(dispatch_get_main_queue()) {
                if (released) return@dispatch_async
                if (granted) setupSession() else onError("Caméra refusée")
            }
        }
    }

    fun setTorch(on: Boolean) {
        // On the simulator there is no camera, so this device is null and torch is a no-op.
        val device = AVCaptureDevice.defaultDeviceWithMediaType(AVMediaTypeVideo) ?: return
        val mode = if (on) AVCaptureTorchModeOn else AVCaptureTorchModeOff
        // Devices without a flash (most iPads) raise an ObjC exception — not catchable from
        // Kotlin — when torchMode is set: check support and the config lock first.
        if (!device.hasTorch || !device.isTorchModeSupported(mode)) return
        if (device.torchMode == mode) return
        if (!device.lockForConfiguration(null)) return
        device.torchMode = mode
        device.unlockForConfiguration()
    }

    private fun setupSession() {
        val device = AVCaptureDevice.defaultDeviceWithMediaType(AVMediaTypeVideo)
            ?: return onError("Caméra indisponible")
        val input = AVCaptureDeviceInput.deviceInputWithDevice(device, null)
            ?: return onError("Entrée caméra indisponible")
        if (session.canAddInput(input)) session.addInput(input)

        val output = AVCaptureMetadataOutput()
        if (session.canAddOutput(output)) session.addOutput(output)
        output.setMetadataObjectsDelegate(this, dispatch_get_main_queue())
        output.metadataObjectTypes = listOf(AVMetadataObjectTypeQRCode)

        val preview = AVCaptureVideoPreviewLayer(session = session)
        preview.videoGravity = AVLayerVideoGravityResizeAspectFill
        preview.setFrame(bounds)
        layer.addSublayer(preview)
        previewLayer = preview

        session.startRunning()
    }

    override fun layoutSubviews() {
        super.layoutSubviews()
        // Resize the preview layer without an implicit animation.
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        previewLayer?.setFrame(bounds)
        CATransaction.commit()
    }

    override fun captureOutput(
        output: AVCaptureOutput,
        didOutputMetadataObjects: List<*>,
        fromConnection: AVCaptureConnection
    ) {
        val code = didOutputMetadataObjects.firstOrNull() as? AVMetadataMachineReadableCodeObject ?: return
        val value = code.stringValue ?: return
        val now = (NSProcessInfo.processInfo.systemUptime * 1000).toLong()
        if (now - lastEmitMs > 2_000) {
            lastEmitMs = now
            onResult(value)
        }
    }
}
