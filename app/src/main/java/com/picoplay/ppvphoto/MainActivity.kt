package com.picoplay.ppvphoto

import android.Manifest
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.picoplay.ppvphoto.data.I18n
import com.picoplay.ppvphoto.data.PhotoStorage
import com.picoplay.ppvphoto.data.Suggestions
import com.picoplay.ppvphoto.engine.LogoRepository
import com.picoplay.ppvphoto.engine.PhotoStampEngine
import com.picoplay.ppvphoto.model.AppThemeMode
import com.picoplay.ppvphoto.model.FieldKey
import com.picoplay.ppvphoto.model.GalleryItem
import com.picoplay.ppvphoto.model.Lang
import com.picoplay.ppvphoto.model.OverlayFields
import com.picoplay.ppvphoto.model.PendingPreview
import com.picoplay.ppvphoto.model.UploadBatchItem
import com.picoplay.ppvphoto.ui.AppPalette
import com.picoplay.ppvphoto.ui.BigEditOverlay
import com.picoplay.ppvphoto.ui.BigProgressOverlay
import com.picoplay.ppvphoto.ui.CameraSessionController
import com.picoplay.ppvphoto.ui.CameraViewfinder
import com.picoplay.ppvphoto.ui.FieldColors
import com.picoplay.ppvphoto.ui.FlagUSIcon
import com.picoplay.ppvphoto.ui.FlagVNIcon
import com.picoplay.ppvphoto.ui.GalleryModal
import com.picoplay.ppvphoto.ui.GalleryStackIcon
import com.picoplay.ppvphoto.ui.PreviewModal
import com.picoplay.ppvphoto.ui.ReloadCameraIcon
import com.picoplay.ppvphoto.ui.UploadAlbumIcon
import com.picoplay.ppvphoto.ui.UploadReviewModal
import com.picoplay.ppvphoto.ui.paletteFor
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            PPVPhotoApp(activity = this)
        }
    }
}

@Composable
fun PPVPhotoApp(activity: ComponentActivity) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val systemDark = isSystemInDarkTheme()
    val storage = remember { PhotoStorage(context.applicationContext) }
    val cameraController = remember { CameraSessionController() }

    // Trạng thái Theme, Ngôn ngữ, 5 trường thông tin
    var themeMode by remember { mutableStateOf(storage.loadTheme(systemDark)) }
    var lang by remember { mutableStateOf(storage.loadLang()) }
    var fields by remember { mutableStateOf(storage.loadFields()) }
    val palette = paletteFor(themeMode)
    val strings = I18n.of(lang)

    // Cập nhật màu chữ thanh trạng thái theo theme sáng/tối
    LaunchedEffect(themeMode) {
        storage.saveTheme(themeMode)
        if (themeMode == AppThemeMode.DARK) {
            activity.enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
                navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            )
        } else {
            activity.enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.light(
                    android.graphics.Color.TRANSPARENT,
                    android.graphics.Color.TRANSPARENT
                ),
                navigationBarStyle = SystemBarStyle.light(
                    android.graphics.Color.TRANSPARENT,
                    android.graphics.Color.TRANSPARENT
                )
            )
        }
    }

    LaunchedEffect(lang) { storage.saveLang(lang) }
    LaunchedEffect(fields.item, fields.project, fields.team, fields.stage) {
        storage.saveFields(fields)
    }

    // Logo công ty (đọc từ APK assets -> cache nội bộ -> tải mạng)
    var logoBitmap by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(Unit) {
        logoBitmap = LogoRepository.loadLogo(context.applicationContext)
    }

    // Đồng hồ thời gian thực trên khung ngắm (cập nhật mỗi giây khi phút thay đổi)
    var currentTimeStr by remember { mutableStateOf(PhotoStampEngine.currentTimeString()) }
    LaunchedEffect(Unit) {
        while (true) {
            val next = PhotoStampEngine.currentTimeString()
            if (next != currentTimeStr) currentTimeStr = next
            delay(1000L)
        }
    }

    // Quyền Camera & trạng thái CameraX
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var useBackCamera by remember { mutableStateOf(true) }
    var cameraReloadTrigger by remember { mutableIntStateOf(0) }
    var cameraLoading by remember { mutableStateOf(true) }
    var cameraError by remember { mutableStateOf(false) }
    var isCapturing by remember { mutableStateOf(false) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) {
            cameraLoading = false
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Quyền ghi bộ nhớ chỉ dùng cho Android 8-9 (API <= 28)
    val legacyWriteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Sẽ lưu tiếp ở lần bấm sau */ }

    // Toast & Flash
    var toastMsg by remember { mutableStateOf("") }
    var toastVisible by remember { mutableStateOf(false) }
    var toastJob by remember { mutableStateOf<Job?>(null) }
    var flashOn by remember { mutableStateOf(false) }

    fun showToast(msg: String, durationMs: Long = 1800L) {
        toastMsg = msg
        toastVisible = true
        toastJob?.cancel()
        toastJob = scope.launch {
            delay(durationMs)
            toastVisible = false
        }
    }

    fun hideToast() {
        toastJob?.cancel()
        toastVisible = false
    }

    // BigEdit & BigProgress overlays
    var activeField by remember { mutableStateOf<FieldKey?>(null) }
    var bigEditOrig by remember { mutableStateOf("") }
    var progressOverlayOpen by remember { mutableStateOf(false) }
    var bigProgressOrig by remember { mutableIntStateOf(0) }

    // Thư viện ảnh trong ngày + Lightbox
    var gallery by remember { mutableStateOf<List<GalleryItem>>(emptyList()) }
    var galleryOpen by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var lightboxId by remember { mutableStateOf<String?>(null) }

    // Preview 1 ảnh & duyệt nhiều ảnh tải lên từ album
    var pendingPreview by remember { mutableStateOf<PendingPreview?>(null) }
    var uploadBatch by remember { mutableStateOf<List<UploadBatchItem>>(emptyList()) }
    var uploadViewerIdx by remember { mutableStateOf<Int?>(null) }
    var uploadBusy by remember { mutableStateOf(false) }

    // Tải thư viện hôm nay + tự xoá ảnh ngày cũ lúc 00:00:01 & khi mở lại app
    LaunchedEffect(Unit) {
        gallery = storage.loadTodayGallery()
        while (true) {
            val now = Calendar.getInstance()
            val nextMidnight = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 1)
                set(Calendar.MILLISECOND, 0)
            }
            val waitMs = (nextMidnight.timeInMillis - now.timeInMillis).coerceAtLeast(1000L)
            delay(waitMs)
            gallery = storage.loadTodayGallery()
            selectedIds = emptySet()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                scope.launch {
                    gallery = storage.loadTodayGallery()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Hỗ trợ nút Back vật lý của Android
    BackHandler(
        enabled = uploadViewerIdx != null ||
            uploadBatch.isNotEmpty() ||
            lightboxId != null ||
            galleryOpen ||
            pendingPreview != null ||
            activeField != null ||
            progressOverlayOpen
    ) {
        when {
            uploadViewerIdx != null -> uploadViewerIdx = null
            uploadBatch.isNotEmpty() -> {
                uploadBatch.forEach { runCatching { it.file.delete() } }
                uploadBatch = emptyList()
                uploadBusy = false
            }
            lightboxId != null -> lightboxId = null
            galleryOpen -> galleryOpen = false
            pendingPreview != null -> {
                val p = pendingPreview
                if (p != null && p.deferred && p.item == null) {
                    runCatching { p.file.delete() }
                }
                pendingPreview = null
                uploadBusy = false
            }
            activeField != null -> activeField = null
            progressOverlayOpen -> progressOverlayOpen = false
        }
    }

    // Xử lý chọn 1 hoặc nhiều ảnh từ album điện thoại
    fun processUploadedUris(uris: List<Uri>) {
        if (uris.isEmpty() || uploadBusy) return
        val capped = if (uris.size > PhotoStorage.MAX_GALLERY_ITEMS) {
            showToast(strings.toastTooMany.replace("{max}", PhotoStorage.MAX_GALLERY_ITEMS.toString()))
            uris.take(PhotoStorage.MAX_GALLERY_ITEMS)
        } else {
            uris
        }

        uploadBusy = true
        val fieldsSnapshot = fields
        val logoSnapshot = logoBitmap

        scope.launch {
            if (capped.size == 1) {
                val outFile = storage.createTempFile("upload_single")
                val ok = PhotoStampEngine.stampUploadedUri(
                    context = context,
                    uri = capped[0],
                    outFile = outFile,
                    fields = fieldsSnapshot,
                    logo = logoSnapshot
                )
                if (!ok) {
                    runCatching { outFile.delete() }
                    uploadBusy = false
                    showToast(strings.toastImgError)
                    return@launch
                }
                pendingPreview = PendingPreview(
                    file = outFile,
                    deferred = true,
                    item = null,
                    fileName = null,
                    index = 1,
                    total = 1
                )
                return@launch
            }

            val stamped = mutableListOf<UploadBatchItem>()
            for (i in capped.indices) {
                showToast(
                    strings.toastProcessing
                        .replace("{cur}", (i + 1).toString())
                        .replace("{total}", capped.size.toString()),
                    durationMs = 60000L
                )
                val outFile = storage.createTempFile("upload_batch_$i")
                val ok = PhotoStampEngine.stampUploadedUri(
                    context = context,
                    uri = capped[i],
                    outFile = outFile,
                    fields = fieldsSnapshot,
                    logo = logoSnapshot
                )
                if (ok) {
                    stamped.add(UploadBatchItem(id = "u_${System.currentTimeMillis()}_$i", file = outFile))
                } else {
                    runCatching { outFile.delete() }
                }
            }
            hideToast()

            if (stamped.isEmpty()) {
                uploadBusy = false
                showToast(strings.toastImgError)
                return@launch
            }
            if (stamped.size < capped.size) {
                showToast(strings.toastImgError)
            }
            uploadBatch = stamped
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(PhotoStorage.MAX_GALLERY_ITEMS)
    ) { uris ->
        processUploadedUris(uris)
    }

    // Chụp ảnh từ CameraX phần cứng
    fun handleCapture() {
        if (isCapturing) return
        if (!hasCameraPermission) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            return
        }
        if (!cameraController.isReady) {
            showToast(strings.toastCamNotReady)
            return
        }

        isCapturing = true
        flashOn = true
        scope.launch {
            delay(180L)
            flashOn = false
        }

        val rawFile = storage.createTempFile("raw_cam")
        val fieldsSnapshot = fields
        val logoSnapshot = logoBitmap
        val vfSize = cameraController.viewfinderSize

        cameraController.takePicture(
            context = context,
            outputFile = rawFile,
            onSaved = { savedRaw ->
                scope.launch {
                    val stampedTemp = storage.createTempFile("stamped_cam")
                    val ok = PhotoStampEngine.stampCapturedFile(
                        rawFile = savedRaw,
                        outFile = stampedTemp,
                        viewfinderWidth = vfSize.width,
                        viewfinderHeight = vfSize.height,
                        fields = fieldsSnapshot,
                        logo = logoSnapshot
                    )
                    if (!ok) {
                        runCatching { stampedTemp.delete() }
                        isCapturing = false
                        showToast(strings.toastImgError)
                        return@launch
                    }

                    // Ảnh chụp từ camera TỰ ĐỘNG lưu vào thư viện ngay khi mở xem trước (giống bản web 100%)
                    val (addedItem, updatedGallery) = storage.addPhotoToGallery(stampedTemp, gallery)
                    runCatching { stampedTemp.delete() }
                    gallery = updatedGallery
                    pendingPreview = PendingPreview(
                        file = addedItem.file,
                        deferred = false,
                        item = addedItem,
                        fileName = PhotoStorage.galleryFileName(addedItem)
                    )
                    isCapturing = false
                }
            },
            onError = {
                runCatching { rawFile.delete() }
                isCapturing = false
                showToast(strings.toastCamNotReady)
            }
        )
    }

    fun ensureLegacyWritePermissionIfNeeded(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) return true
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            legacyWriteLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
        return granted
    }

    suspend fun commitDeferredPreview(preview: PendingPreview): Pair<GalleryItem, String> {
        if (preview.item != null && preview.fileName != null) {
            return preview.item to preview.fileName
        }
        val (added, updated) = storage.addPhotoToGallery(preview.file, gallery)
        runCatching { preview.file.delete() }
        gallery = updated
        val fn = PhotoStorage.galleryFileName(added)
        pendingPreview = preview.copy(file = added.file, item = added, fileName = fn)
        return added to fn
    }

    // Xoay màn hình thật của Android (Dọc / Ngang)
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    fun handleToggleOrientation() {
        activity.requestedOrientation = if (isLandscape) {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        } else {
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }
    }

    fun handleSwitchCamera() {
        if (cameraController.cameraCount < 2) {
            cameraReloadTrigger += 1
            showToast(strings.toastOneCam)
            return
        }
        val nextBack = !useBackCamera
        useBackCamera = nextBack
        showToast(if (nextBack) strings.backCameraLabel else strings.frontCameraLabel)
    }

    fun handleToggleLang() {
        val nextLang = if (lang == Lang.VI) Lang.EN else Lang.VI
        lang = nextLang
        if (fields.stage.isNotEmpty()) {
            fields = fields.copy(stage = Suggestions.translateStage(fields.stage, nextLang))
        }
    }

    fun handleOpenBigEdit(key: FieldKey) {
        bigEditOrig = when (key) {
            FieldKey.ITEM -> fields.item
            FieldKey.PROJECT -> fields.project
            FieldKey.TEAM -> fields.team
            FieldKey.STAGE -> fields.stage
        }
        activeField = key
    }

    fun handleBigEditChange(nextVal: String) {
        val field = activeField ?: return
        fields = when (field) {
            FieldKey.ITEM -> fields.copy(item = nextVal)
            FieldKey.PROJECT -> fields.copy(project = nextVal)
            FieldKey.STAGE -> fields.copy(stage = nextVal)
            FieldKey.TEAM -> {
                val autoStage = Suggestions.resolveTeamAutoStage(nextVal, fields.stage, lang)
                if (autoStage != null) {
                    fields.copy(team = nextVal, stage = autoStage)
                } else {
                    fields.copy(team = nextVal)
                }
            }
        }
    }

    fun handleBigEditCancel() {
        val field = activeField
        if (field != null) {
            fields = when (field) {
                FieldKey.ITEM -> fields.copy(item = bigEditOrig)
                FieldKey.PROJECT -> fields.copy(project = bigEditOrig)
                FieldKey.TEAM -> fields.copy(team = bigEditOrig)
                FieldKey.STAGE -> fields.copy(stage = bigEditOrig)
            }
        }
        activeField = null
    }

    // Hiệu ứng nhấp nháy viền cho các ô trống (gợi ý thị giác, KHÔNG chặn chụp)
    val infiniteTransition = rememberInfiniteTransition(label = "emptyBlink")
    val blinkAlpha by infiniteTransition.animateFloat(
        initialValue = 0.16f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "blinkAlpha"
    )

    val bgBrush = Brush.verticalGradient(listOf(palette.bgGradA, palette.bg1, palette.bgGradB))

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
    ) {
        // Nội dung chính: Dọc (Column) hoặc Ngang (Row)
        if (!isLandscape) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                // Khu vực Camera trên cùng
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 12.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val maxCamHeight = minOf(maxHeight, maxWidth * 1.5f)
                    val isCompactTop = maxWidth < 420.dp

                    CameraContainer(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(maxCamHeight),
                        controller = cameraController,
                        hasCameraPermission = hasCameraPermission,
                        cameraLoading = cameraLoading,
                        cameraError = cameraError,
                        useBackCamera = useBackCamera,
                        reloadTrigger = cameraReloadTrigger,
                        fields = fields,
                        timeStr = currentTimeStr,
                        logo = logoBitmap,
                        themeMode = themeMode,
                        lang = lang,
                        isLandscape = false,
                        isCompactTop = isCompactTop,
                        palette = palette,
                        activeField = activeField,
                        progressOverlayOpen = progressOverlayOpen,
                        onCameraStateChange = { loading, err ->
                            cameraLoading = loading
                            cameraError = err
                        },
                        onRequestPermission = {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        },
                        onToggleTheme = {
                            themeMode = if (themeMode == AppThemeMode.DARK) AppThemeMode.LIGHT else AppThemeMode.DARK
                        },
                        onToggleLang = ::handleToggleLang,
                        onToggleOrientation = ::handleToggleOrientation,
                        onSwitchCamera = ::handleSwitchCamera,
                        onBigEditChange = ::handleBigEditChange,
                        onBigEditCancel = ::handleBigEditCancel,
                        onBigEditConfirm = { activeField = null },
                        onProgressChange = { pct -> fields = fields.copy(progress = pct) },
                        onProgressCancel = {
                            fields = fields.copy(progress = bigProgressOrig)
                            progressOverlayOpen = false
                        },
                        onProgressConfirm = { progressOverlayOpen = false }
                    )
                }

                // Panel kính mờ bo góc trên 26dp
                ControlPanelPortrait(
                    fields = fields,
                    lang = lang,
                    palette = palette,
                    galleryCount = gallery.size,
                    blinkAlpha = blinkAlpha,
                    onOpenField = ::handleOpenBigEdit,
                    onOpenProgress = {
                        bigProgressOrig = fields.progress
                        progressOverlayOpen = true
                    },
                    onUploadClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onGalleryClick = {
                        scope.launch {
                            gallery = storage.loadTodayGallery()
                            selectedIds = emptySet()
                            galleryOpen = true
                        }
                    },
                    onCaptureClick = ::handleCapture
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Khu vực Camera bên trái (tỉ lệ 4:3)
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val isCompactTop = maxWidth < 420.dp
                    CameraContainer(
                        modifier = Modifier
                            .fillMaxHeight()
                            .aspectRatio(4f / 3f, matchHeightConstraintsFirst = true),
                        controller = cameraController,
                        hasCameraPermission = hasCameraPermission,
                        cameraLoading = cameraLoading,
                        cameraError = cameraError,
                        useBackCamera = useBackCamera,
                        reloadTrigger = cameraReloadTrigger,
                        fields = fields,
                        timeStr = currentTimeStr,
                        logo = logoBitmap,
                        themeMode = themeMode,
                        lang = lang,
                        isLandscape = true,
                        isCompactTop = isCompactTop,
                        palette = palette,
                        activeField = activeField,
                        progressOverlayOpen = progressOverlayOpen,
                        onCameraStateChange = { loading, err ->
                            cameraLoading = loading
                            cameraError = err
                        },
                        onRequestPermission = {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        },
                        onToggleTheme = {
                            themeMode = if (themeMode == AppThemeMode.DARK) AppThemeMode.LIGHT else AppThemeMode.DARK
                        },
                        onToggleLang = ::handleToggleLang,
                        onToggleOrientation = ::handleToggleOrientation,
                        onSwitchCamera = ::handleSwitchCamera,
                        onBigEditChange = ::handleBigEditChange,
                        onBigEditCancel = ::handleBigEditCancel,
                        onBigEditConfirm = { activeField = null },
                        onProgressChange = { pct -> fields = fields.copy(progress = pct) },
                        onProgressCancel = {
                            fields = fields.copy(progress = bigProgressOrig)
                            progressOverlayOpen = false
                        },
                        onProgressConfirm = { progressOverlayOpen = false }
                    )
                }

                // Panel kính mờ bên phải bo góc trái 26dp
                ControlPanelLandscape(
                    fields = fields,
                    lang = lang,
                    palette = palette,
                    galleryCount = gallery.size,
                    blinkAlpha = blinkAlpha,
                    onOpenField = ::handleOpenBigEdit,
                    onOpenProgress = {
                        bigProgressOrig = fields.progress
                        progressOverlayOpen = true
                    },
                    onUploadClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onGalleryClick = {
                        scope.launch {
                            gallery = storage.loadTodayGallery()
                            selectedIds = emptySet()
                            galleryOpen = true
                        }
                    },
                    onCaptureClick = ::handleCapture
                )
            }
        }

        // Hiệu ứng flash trắng khi chụp
        if (flashOn) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = 0.85f))
            )
        }

        // Modal Xem trước ảnh (sau chụp hoặc tải lên 1 ảnh)
        PreviewModal(
            pending = pendingPreview,
            lang = lang,
            palette = palette,
            onShootAgain = {
                val p = pendingPreview
                if (p != null && p.deferred && p.item == null) {
                    runCatching { p.file.delete() }
                }
                pendingPreview = null
                uploadBusy = false
            },
            onSave = {
                val p = pendingPreview ?: return@PreviewModal
                if (!ensureLegacyWritePermissionIfNeeded()) return@PreviewModal
                scope.launch {
                    val (item, fileName) = commitDeferredPreview(p)
                    storage.saveToDeviceGallery(item.file, fileName)
                    showToast(strings.toastSaved)
                    pendingPreview = null
                    uploadBusy = false
                }
            },
            onShare = {
                val p = pendingPreview ?: return@PreviewModal
                scope.launch {
                    val (item, fileName) = commitDeferredPreview(p)
                    val ok = storage.sharePhotos(listOf(item.file to fileName))
                    if (!ok) showToast(strings.toastShareUnsupported)
                }
            }
        )

        // Modal Thư viện "Ảnh đã chụp" & Lightbox
        val lightboxItem = lightboxId?.let { id -> gallery.firstOrNull { it.id == id } }
        GalleryModal(
            open = galleryOpen,
            items = gallery,
            selectedIds = selectedIds,
            lightboxItem = lightboxItem,
            lang = lang,
            palette = palette,
            onClose = { galleryOpen = false },
            onToggleSelect = { id ->
                selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
            },
            onToggleSelectAll = {
                selectedIds = if (gallery.isNotEmpty() && selectedIds.size == gallery.size) {
                    emptySet()
                } else {
                    gallery.map { it.id }.toSet()
                }
            },
            onDeleteOne = { id ->
                scope.launch {
                    gallery = storage.deleteGalleryItems(setOf(id), gallery)
                    selectedIds = selectedIds - id
                    if (lightboxId == id) lightboxId = null
                }
            },
            onDeleteSelected = {
                val ids = selectedIds
                if (ids.isNotEmpty()) {
                    scope.launch {
                        gallery = storage.deleteGalleryItems(ids, gallery)
                        selectedIds = emptySet()
                        if (lightboxId in ids) lightboxId = null
                    }
                }
            },
            onDownloadSelected = {
                val chosen = gallery.filter { it.id in selectedIds }
                if (chosen.isNotEmpty() && ensureLegacyWritePermissionIfNeeded()) {
                    scope.launch {
                        chosen.forEach { item ->
                            storage.saveToDeviceGallery(item.file, PhotoStorage.galleryFileName(item))
                        }
                        showToast(strings.toastSaved)
                    }
                }
            },
            onShareSelected = {
                val chosen = gallery.filter { it.id in selectedIds }
                if (chosen.isNotEmpty()) {
                    val ok = storage.sharePhotos(
                        chosen.map { it.file to PhotoStorage.galleryFileName(it) }
                    )
                    if (!ok) showToast(strings.toastShareUnsupported)
                }
            },
            onOpenLightbox = { id -> lightboxId = id },
            onCloseLightbox = { lightboxId = null },
            onLightboxDelete = { id ->
                scope.launch {
                    gallery = storage.deleteGalleryItems(setOf(id), gallery)
                    selectedIds = selectedIds - id
                    lightboxId = null
                }
            },
            onLightboxDownload = { item ->
                if (ensureLegacyWritePermissionIfNeeded()) {
                    scope.launch {
                        storage.saveToDeviceGallery(item.file, PhotoStorage.galleryFileName(item))
                        showToast(strings.toastSaved)
                    }
                }
            },
            onLightboxShare = { item ->
                val ok = storage.sharePhotos(listOf(item.file to PhotoStorage.galleryFileName(item)))
                if (!ok) showToast(strings.toastShareUnsupported)
            }
        )

        // Modal duyệt nhiều ảnh tải lên & Trình xem vuốt ngang
        UploadReviewModal(
            items = uploadBatch,
            viewerIndex = uploadViewerIdx,
            lang = lang,
            palette = palette,
            onOpenViewer = { idx -> uploadViewerIdx = idx },
            onCloseViewer = { uploadViewerIdx = null },
            onChangeViewerIndex = { idx -> uploadViewerIdx = idx },
            onRemoveItem = { idx ->
                val target = uploadBatch.getOrNull(idx) ?: return@UploadReviewModal
                runCatching { target.file.delete() }
                val remaining = uploadBatch.filterIndexed { i, _ -> i != idx }
                if (remaining.isEmpty()) {
                    uploadBatch = emptyList()
                    uploadViewerIdx = null
                    uploadBusy = false
                } else {
                    uploadBatch = remaining
                    if (uploadViewerIdx != null) {
                        uploadViewerIdx = idx.coerceAtMost(remaining.lastIndex)
                    }
                }
            },
            onDiscard = {
                uploadBatch.forEach { runCatching { it.file.delete() } }
                uploadBatch = emptyList()
                uploadViewerIdx = null
                uploadBusy = false
            },
            onConfirm = {
                val batch = uploadBatch
                if (batch.isEmpty()) return@UploadReviewModal
                if (!ensureLegacyWritePermissionIfNeeded()) return@UploadReviewModal
                scope.launch {
                    var current = gallery
                    val savedItems = mutableListOf<GalleryItem>()
                    for (b in batch) {
                        val (added, updated) = storage.addPhotoToGallery(b.file, current)
                        current = updated
                        savedItems.add(added)
                        storage.saveToDeviceGallery(added.file, PhotoStorage.galleryFileName(added))
                        runCatching { b.file.delete() }
                    }
                    gallery = current
                    uploadBatch = emptyList()
                    uploadViewerIdx = null
                    uploadBusy = false
                    showToast(strings.toastBatchDone.replace("{n}", savedItems.size.toString()))
                }
            },
            onShare = {
                val batch = uploadBatch
                if (batch.isEmpty()) return@UploadReviewModal
                scope.launch {
                    var current = gallery
                    val savedItems = mutableListOf<GalleryItem>()
                    for (b in batch) {
                        val (added, updated) = storage.addPhotoToGallery(b.file, current)
                        current = updated
                        savedItems.add(added)
                        runCatching { b.file.delete() }
                    }
                    gallery = current
                    uploadBatch = emptyList()
                    uploadViewerIdx = null
                    uploadBusy = false
                    val ok = storage.sharePhotos(
                        savedItems.map { it.file to PhotoStorage.galleryFileName(it) }
                    )
                    if (!ok) showToast(strings.toastShareUnsupported)
                }
            }
        )

        // Toast thông báo kính mờ nổi
        if (toastVisible && toastMsg.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (isLandscape) 20.dp else 255.dp, start = 20.dp, end = 20.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(palette.toastBg)
                    .border(1.dp, palette.toastBorder, RoundedCornerShape(999.dp))
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
                Text(
                    text = toastMsg,
                    color = palette.toastText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CameraContainer(
    modifier: Modifier,
    controller: CameraSessionController,
    hasCameraPermission: Boolean,
    cameraLoading: Boolean,
    cameraError: Boolean,
    useBackCamera: Boolean,
    reloadTrigger: Int,
    fields: OverlayFields,
    timeStr: String,
    logo: Bitmap?,
    themeMode: AppThemeMode,
    lang: Lang,
    isLandscape: Boolean,
    isCompactTop: Boolean,
    palette: AppPalette,
    activeField: FieldKey?,
    progressOverlayOpen: Boolean,
    onCameraStateChange: (Boolean, Boolean) -> Unit,
    onRequestPermission: () -> Unit,
    onToggleTheme: () -> Unit,
    onToggleLang: () -> Unit,
    onToggleOrientation: () -> Unit,
    onSwitchCamera: () -> Unit,
    onBigEditChange: (String) -> Unit,
    onBigEditCancel: () -> Unit,
    onBigEditConfirm: () -> Unit,
    onProgressChange: (Int) -> Unit,
    onProgressCancel: () -> Unit,
    onProgressConfirm: () -> Unit
) {
    val strings = I18n.of(lang)
    val topBtnHeight: Dp = if (isLandscape || isCompactTop) 34.dp else 40.dp

    // Khung camera góc vuông (KHÔNG bo góc — đúng phong cách đã chốt)
    Box(
        modifier = modifier
            .background(Color.Black)
            .border(1.dp, palette.glassBorder)
    ) {
        CameraViewfinder(
            controller = controller,
            hasCameraPermission = hasCameraPermission,
            useBackCamera = useBackCamera,
            reloadTrigger = reloadTrigger,
            fields = fields,
            timeStr = timeStr,
            logo = logo,
            onCameraStateChange = onCameraStateChange,
            modifier = Modifier.fillMaxSize()
        )

        // Trạng thái camera / xin quyền
        if (!hasCameraPermission) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = strings.camPermissionNeeded,
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(FieldColors.shareBtnBrush)
                        .clickable(onClick = onRequestPermission)
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = strings.grantPermission,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        } else if (cameraLoading || cameraError) {
            Text(
                text = if (cameraError) strings.camError else strings.camLoading,
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
            )
        }

        // Ô nhập phóng to đè lên camera
        val activeValue = when (activeField) {
            FieldKey.ITEM -> fields.item
            FieldKey.PROJECT -> fields.project
            FieldKey.TEAM -> fields.team
            FieldKey.STAGE -> fields.stage
            null -> ""
        }
        BigEditOverlay(
            activeField = activeField,
            value = activeValue,
            lang = lang,
            onChange = onBigEditChange,
            onCancel = onBigEditCancel,
            onConfirm = onBigEditConfirm
        )

        // Khối phóng to cho Progress (%)
        BigProgressOverlay(
            open = progressOverlayOpen,
            value = fields.progress,
            lang = lang,
            palette = palette,
            onChange = onProgressChange,
            onCancel = onProgressCancel,
            onConfirm = onProgressConfirm
        )

        // Thanh nút trên mép camera (đặt trên lớp overlay giống z-index: 50 để đổi Theme/Ngôn ngữ ngay khi đang mở ô nhập)
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth(0.74f)
                .padding(start = 10.dp, top = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Nút đổi Theme tròn
            Box(
                modifier = Modifier
                    .size(topBtnHeight)
                    .clip(CircleShape)
                    .background(palette.topBtnBg)
                    .border(1.dp, palette.btnBorder, CircleShape)
                    .clickable(onClick = onToggleTheme),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (themeMode == AppThemeMode.DARK) "🌙" else "☀️",
                    fontSize = if (isCompactTop) 15.sp else 17.sp
                )
            }

            // Nút cờ ngôn ngữ VN / US
            Box(
                modifier = Modifier
                    .height(topBtnHeight)
                    .clip(RoundedCornerShape(999.dp))
                    .background(palette.topBtnBg)
                    .border(1.dp, palette.btnBorder, RoundedCornerShape(999.dp))
                    .clickable(onClick = onToggleLang)
                    .padding(horizontal = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                if (lang == Lang.VI) {
                    FlagVNIcon(width = if (isCompactTop) 22.dp else 26.dp, height = if (isCompactTop) 15.dp else 18.dp)
                } else {
                    FlagUSIcon(width = if (isCompactTop) 22.dp else 26.dp, height = if (isCompactTop) 15.dp else 18.dp)
                }
            }

            // Nút Dọc / Ngang
            Box(
                modifier = Modifier
                    .height(topBtnHeight)
                    .clip(RoundedCornerShape(999.dp))
                    .background(palette.topBtnBg)
                    .border(1.dp, palette.btnBorder, RoundedCornerShape(999.dp))
                    .clickable(onClick = onToggleOrientation)
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isLandscape) strings.orientLandscape else strings.orientPortrait,
                    color = palette.text,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }

            // Nút Tải lại / Đổi camera
            Box(
                modifier = Modifier
                    .height(topBtnHeight)
                    .clip(RoundedCornerShape(999.dp))
                    .background(palette.topBtnBg)
                    .border(1.dp, palette.btnBorder, RoundedCornerShape(999.dp))
                    .clickable(onClick = onSwitchCamera)
                    .padding(horizontal = if (isCompactTop) 10.dp else 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    ReloadCameraIcon(color = palette.text, size = 14.dp)
                    if (!isCompactTop) {
                        Text(
                            text = strings.reloadCamera,
                            color = palette.text,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ControlPanelPortrait(
    fields: OverlayFields,
    lang: Lang,
    palette: AppPalette,
    galleryCount: Int,
    blinkAlpha: Float,
    onOpenField: (FieldKey) -> Unit,
    onOpenProgress: () -> Unit,
    onUploadClick: () -> Unit,
    onGalleryClick: () -> Unit,
    onCaptureClick: () -> Unit
) {
    val strings = I18n.of(lang)
    val panelShape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(panelShape)
            .background(palette.panelBg)
            .border(1.dp, palette.glassBorder, panelShape)
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Hàng 1: Item | Project
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SolidFieldButton(
                value = fields.item,
                placeholder = strings.phItem,
                brush = FieldColors.itemBrush,
                palette = palette,
                blinkAlpha = blinkAlpha,
                modifier = Modifier.weight(1f),
                onClick = { onOpenField(FieldKey.ITEM) }
            )
            SolidFieldButton(
                value = fields.project,
                placeholder = strings.phProject,
                brush = FieldColors.projectBrush,
                palette = palette,
                blinkAlpha = blinkAlpha,
                modifier = Modifier.weight(1f),
                onClick = { onOpenField(FieldKey.PROJECT) }
            )
        }

        // Hàng 2: Team | Stage
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SolidFieldButton(
                value = fields.team,
                placeholder = strings.phTeam,
                brush = FieldColors.teamBrush,
                palette = palette,
                blinkAlpha = blinkAlpha,
                modifier = Modifier.weight(1f),
                onClick = { onOpenField(FieldKey.TEAM) }
            )
            SolidFieldButton(
                value = fields.stage,
                placeholder = strings.phStage,
                brush = FieldColors.stageBrush,
                palette = palette,
                blinkAlpha = blinkAlpha,
                modifier = Modifier.weight(1f),
                onClick = { onOpenField(FieldKey.STAGE) }
            )
        }

        // Hàng 3: [Upload + Gallery] [SHUTTER] [Progress NN%]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.Start),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircleControlButton(
                    label = strings.uploadLabel,
                    palette = palette,
                    badgeCount = 0,
                    onClick = onUploadClick
                ) {
                    UploadAlbumIcon(color = palette.btnIcon, size = 26.dp)
                }

                CircleControlButton(
                    label = strings.galleryLabel,
                    palette = palette,
                    badgeCount = galleryCount,
                    onClick = onGalleryClick
                ) {
                    GalleryStackIcon(color = palette.btnIcon, size = 25.dp)
                }
            }

            ShutterButton(size = 62.dp, palette = palette, onClick = onCaptureClick)

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterEnd
            ) {
                ProgressPillButton(
                    label = strings.phProgress,
                    progress = fields.progress,
                    palette = palette,
                    blinkAlpha = blinkAlpha,
                    fullWidth = false,
                    onClick = onOpenProgress
                )
            }
        }
    }
}

@Composable
private fun ControlPanelLandscape(
    fields: OverlayFields,
    lang: Lang,
    palette: AppPalette,
    galleryCount: Int,
    blinkAlpha: Float,
    onOpenField: (FieldKey) -> Unit,
    onOpenProgress: () -> Unit,
    onUploadClick: () -> Unit,
    onGalleryClick: () -> Unit,
    onCaptureClick: () -> Unit
) {
    val strings = I18n.of(lang)
    val panelShape = RoundedCornerShape(topStart = 26.dp, bottomStart = 26.dp)

    Column(
        modifier = Modifier
            .width(305.dp)
            .fillMaxHeight()
            .clip(panelShape)
            .background(palette.panelBg)
            .border(1.dp, palette.glassBorder, panelShape)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
    ) {
        SolidFieldButton(
            value = fields.item,
            placeholder = strings.phItem,
            brush = FieldColors.itemBrush,
            palette = palette,
            blinkAlpha = blinkAlpha,
            modifier = Modifier.fillMaxWidth(),
            onClick = { onOpenField(FieldKey.ITEM) }
        )
        SolidFieldButton(
            value = fields.project,
            placeholder = strings.phProject,
            brush = FieldColors.projectBrush,
            palette = palette,
            blinkAlpha = blinkAlpha,
            modifier = Modifier.fillMaxWidth(),
            onClick = { onOpenField(FieldKey.PROJECT) }
        )
        SolidFieldButton(
            value = fields.team,
            placeholder = strings.phTeam,
            brush = FieldColors.teamBrush,
            palette = palette,
            blinkAlpha = blinkAlpha,
            modifier = Modifier.fillMaxWidth(),
            onClick = { onOpenField(FieldKey.TEAM) }
        )
        SolidFieldButton(
            value = fields.stage,
            placeholder = strings.phStage,
            brush = FieldColors.stageBrush,
            palette = palette,
            blinkAlpha = blinkAlpha,
            modifier = Modifier.fillMaxWidth(),
            onClick = { onOpenField(FieldKey.STAGE) }
        )

        ProgressPillButton(
            label = strings.phProgress,
            progress = fields.progress,
            palette = palette,
            blinkAlpha = blinkAlpha,
            fullWidth = true,
            onClick = onOpenProgress
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            CircleControlButton(
                label = strings.uploadLabel,
                palette = palette,
                badgeCount = 0,
                onClick = onUploadClick
            ) {
                UploadAlbumIcon(color = palette.btnIcon, size = 26.dp)
            }

            ShutterButton(size = 64.dp, palette = palette, onClick = onCaptureClick)

            CircleControlButton(
                label = strings.galleryLabel,
                palette = palette,
                badgeCount = galleryCount,
                onClick = onGalleryClick
            ) {
                GalleryStackIcon(color = palette.btnIcon, size = 25.dp)
            }
        }
    }
}

@Composable
private fun SolidFieldButton(
    value: String,
    placeholder: String,
    brush: Brush,
    palette: AppPalette,
    blinkAlpha: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val isEmpty = value.isEmpty()
    val shape = RoundedCornerShape(16.dp)
    val borderColor = if (isEmpty) palette.blinkColor.copy(alpha = blinkAlpha) else palette.glassBorder
    val borderWidth = if (isEmpty) 2.dp else 1.dp

    Box(
        modifier = modifier
            .height(50.dp)
            .clip(shape)
            .background(brush)
            .border(borderWidth, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = if (isEmpty) placeholder else value,
            color = if (isEmpty) palette.fieldPlaceholder else palette.fieldText,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ProgressPillButton(
    label: String,
    progress: Int,
    palette: AppPalette,
    blinkAlpha: Float,
    fullWidth: Boolean,
    onClick: () -> Unit
) {
    val needs = progress == 0
    val shape = RoundedCornerShape(999.dp)
    val borderColor = if (needs) palette.blinkColor.copy(alpha = blinkAlpha) else palette.glassBorder
    val borderWidth = if (needs) 2.dp else 1.dp

    Box(
        modifier = Modifier
            .then(if (fullWidth) Modifier.fillMaxWidth() else Modifier)
            .height(50.dp)
            .clip(shape)
            .background(FieldColors.progressBrush)
            .border(borderWidth, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label,
                color = palette.fieldText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                text = "$progress%",
                color = palette.fieldText.copy(alpha = 0.92f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CircleControlButton(
    label: String,
    palette: AppPalette,
    badgeCount: Int,
    onClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(palette.btnBg)
                    .border(1.dp, palette.btnBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                icon()
            }

            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 3.dp, y = (-3).dp)
                        .defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
                        .clip(CircleShape)
                        .background(FieldColors.badgeRed)
                        .border(2.dp, palette.bg1, CircleShape)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            color = palette.text.copy(alpha = 0.85f),
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ShutterButton(
    size: Dp,
    palette: AppPalette,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(palette.captureTrack)
            .border(3.dp, palette.captureRing, CircleShape)
            .clickable(onClick = onClick)
            .padding(6.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(palette.captureFill)
        )
    }
}
