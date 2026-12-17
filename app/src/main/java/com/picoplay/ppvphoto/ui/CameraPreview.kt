package com.picoplay.ppvphoto.ui

import android.content.Context
import android.graphics.Bitmap
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.picoplay.ppvphoto.engine.PhotoStampEngine
import com.picoplay.ppvphoto.model.OverlayFields
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Bộ điều khiển CameraX phần cứng (Camera2 pipeline, SurfaceView zero-copy 60fps+).
 * Hỗ trợ: chụp ảnh siêu tốc độ phân giải gốc, chuyển camera sau/trước, chạm lấy nét và pinch zoom.
 */
class CameraSessionController {
    internal var imageCapture: ImageCapture? = null
    internal var camera: Camera? = null
    internal var viewfinderSize: IntSize = IntSize.Zero
    internal var hasBackCamera: Boolean = true
    internal var hasFrontCamera: Boolean = false
    internal var isUsingBack: Boolean = true

    val cameraCount: Int
        get() = (if (hasBackCamera) 1 else 0) + (if (hasFrontCamera) 1 else 0)

    val isReady: Boolean
        get() = imageCapture != null

    fun takePicture(
        context: Context,
        outputFile: File,
        onSaved: (File) -> Unit,
        onError: (Throwable) -> Unit
    ) {
        val capture = imageCapture
        if (capture == null) {
            onError(IllegalStateException("Camera not ready"))
            return
        }
        val outputOptions = ImageCapture.OutputFileOptions.Builder(outputFile).build()
        capture.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    onSaved(outputFile)
                }

                override fun onError(exception: ImageCaptureException) {
                    onError(exception)
                }
            }
        )
    }
}

@Composable
fun CameraViewfinder(
    controller: CameraSessionController,
    hasCameraPermission: Boolean,
    useBackCamera: Boolean,
    reloadTrigger: Int,
    fields: OverlayFields,
    timeStr: String,
    logo: Bitmap?,
    onCameraStateChange: (loading: Boolean, error: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
    var bindNonce by remember { mutableIntStateOf(0) }

    // Khi đổi camera hoặc bấm tải lại camera
    LaunchedEffect(hasCameraPermission, useBackCamera, reloadTrigger, previewViewRef, bindNonce) {
        val pv = previewViewRef ?: return@LaunchedEffect
        if (!hasCameraPermission) {
            controller.imageCapture = null
            controller.camera = null
            return@LaunchedEffect
        }

        onCameraStateChange(true, false)
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            try {
                val provider = providerFuture.get()
                controller.hasBackCamera = provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
                controller.hasFrontCamera = provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)

                val selector = when {
                    useBackCamera && controller.hasBackCamera -> {
                        controller.isUsingBack = true
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }
                    !useBackCamera && controller.hasFrontCamera -> {
                        controller.isUsingBack = false
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    }
                    controller.hasBackCamera -> {
                        controller.isUsingBack = true
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }
                    controller.hasFrontCamera -> {
                        controller.isUsingBack = false
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    }
                    else -> {
                        onCameraStateChange(false, true)
                        return@addListener
                    }
                }

                val preview = Preview.Builder()
                    .build()
                    .also { it.surfaceProvider = pv.surfaceProvider }

                val imageCapture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .setJpegQuality(95)
                    .build()

                provider.unbindAll()
                val boundCamera = provider.bindToLifecycle(
                    lifecycleOwner,
                    selector,
                    preview,
                    imageCapture
                )
                controller.camera = boundCamera
                controller.imageCapture = imageCapture
                onCameraStateChange(false, false)
            } catch (_: Exception) {
                controller.imageCapture = null
                controller.camera = null
                onCameraStateChange(false, true)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    DisposableEffect(Unit) {
        onDispose {
            controller.imageCapture = null
            controller.camera = null
        }
    }

    Box(
        modifier = modifier
            .background(Color.Black)
            .onSizeChanged { controller.viewfinderSize = it }
    ) {
        if (hasCameraPermission) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    PreviewView(ctx).apply {
                        // PERFORMANCE dùng SurfaceView phần cứng zero-copy, mượt 60fps+ không lag
                        implementationMode = PreviewView.ImplementationMode.PERFORMANCE
                        scaleType = PreviewView.ScaleType.FILL_CENTER

                        val scaleDetector = ScaleGestureDetector(
                            ctx,
                            object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                                override fun onScale(detector: ScaleGestureDetector): Boolean {
                                    val cam = controller.camera ?: return false
                                    val zoomState = cam.cameraInfo.zoomState.value ?: return false
                                    val nextRatio = (zoomState.zoomRatio * detector.scaleFactor)
                                        .coerceIn(zoomState.minZoomRatio, zoomState.maxZoomRatio)
                                    cam.cameraControl.setZoomRatio(nextRatio)
                                    return true
                                }
                            }
                        )

                        setOnTouchListener { v, event ->
                            scaleDetector.onTouchEvent(event)
                            if (event.action == MotionEvent.ACTION_UP && !scaleDetector.isInProgress) {
                                val cam = controller.camera
                                if (cam != null) {
                                    val point = meteringPointFactory.createPoint(event.x, event.y)
                                    val action = FocusMeteringAction.Builder(
                                        point,
                                        FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
                                    )
                                        .setAutoCancelDuration(3, TimeUnit.SECONDS)
                                        .build()
                                    cam.cameraControl.startFocusAndMetering(action)
                                }
                                v.performClick()
                            }
                            true
                        }
                    }.also { created ->
                        previewViewRef = created
                        bindNonce += 1
                    }
                }
            )
        }

        // Lớp chữ màu 2 cột + Logo vẽ trực tiếp lên khung ngắm (WYSIWYG 100%, chỉ vẽ lại khi dữ liệu đổi)
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawIntoCanvas { canvas ->
                val native = canvas.nativeCanvas
                PhotoStampEngine.drawOverlayText(native, size.width, size.height, fields, timeStr)
                PhotoStampEngine.drawLogo(native, size.width, size.height, logo)
            }
        }
    }
}
