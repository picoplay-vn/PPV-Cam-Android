package com.picoplay.ppvphoto.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.exifinterface.exifinterface.ExifInterface
import com.picoplay.ppvphoto.data.Suggestions
import com.picoplay.ppvphoto.model.OverlayFields
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Bộ đóng dấu chữ + logo gốc bằng Android Canvas 2D (WYSIWYG 100% giống bản web).
 * Dùng chung cho: khung ngắm trực tiếp, ảnh chụp từ CameraX và ảnh tải từ album.
 */
object PhotoStampEngine {
    private const val MAX_OUTPUT_SIDE = 2400
    private const val JPEG_QUALITY = 95

    private val COLOR_ITEM = Color.parseColor("#FF2D2D")
    private val COLOR_TEAM = Color.parseColor("#FFC800")
    private val COLOR_STAGE = Color.parseColor("#FF8000")
    private val COLOR_PROGRESS = Color.parseColor("#3AAAFF")
    private val COLOR_PROJECT = Color.parseColor("#FF8000")
    private val COLOR_TIME = Color.parseColor("#3AAAFF")
    private val COLOR_VALUE = Color.WHITE
    private val COLOR_SHADOW = Color.argb(204, 0, 0, 0)

    private data class TextPart(val text: String, val color: Int)

    fun currentTimeString(nowMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        return String.format(
            Locale.US,
            "%02d:%02d-%02d/%02d",
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE),
            cal.get(Calendar.DAY_OF_MONTH),
            cal.get(Calendar.MONTH) + 1
        )
    }

    /**
     * Vẽ 6 trường thông tin "Nhãn : giá trị" ở đáy ảnh (2 cột trái/phải), tự xuống dòng khi dài.
     * Bố cục, màu sắc, cỡ chữ và đổ bóng khớp 100% với canvasEngine.ts của bản web.
     */
    fun drawOverlayText(
        canvas: Canvas,
        w: Float,
        h: Float,
        fields: OverlayFields,
        timeStr: String = currentTimeString()
    ) {
        if (w <= 1f || h <= 1f) return

        val item = fields.item.trim()
        val project = fields.project.trim()
        val team = fields.team.trim()
        val stage = Suggestions.stageForPhoto(fields.stage.trim())
        val progress = "${fields.progress}%"

        val fontSize = max(9f, (w * 0.026f).roundToInt().toFloat())
        val lineHeight = fontSize * 1.3f

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = fontSize
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
            setShadowLayer(fontSize * 0.26f, 0f, fontSize * 0.05f, COLOR_SHADOW)
        }

        val leftX = w * 0.035f
        val rightEdgeX = w * 0.965f
        val colDivider = w * 0.46f
        val colGap = w * 0.02f
        val maxWidthLeft = max(fontSize * 3f, colDivider - leftX - colGap)
        val maxWidthRight = max(fontSize * 3f, rightEdgeX - colDivider - colGap)

        fun wrapVarying(text: String, firstMax: Float, restMax: Float): List<String> {
            val lines = mutableListOf<String>()
            var currentMax = firstMax

            fun hardBreak(str: String): String {
                var chunk = ""
                for (ch in str) {
                    val test = chunk + ch
                    if (chunk.isNotEmpty() && paint.measureText(test) > currentMax) {
                        lines.add(chunk)
                        chunk = ch.toString()
                        currentMax = restMax
                    } else {
                        chunk = test
                    }
                }
                return chunk
            }

            val words = text.split(" ")
            var line = ""
            for (word in words) {
                if (paint.measureText(word) > currentMax) {
                    if (line.isNotEmpty()) {
                        lines.add(line)
                        line = ""
                        currentMax = restMax
                    }
                    line = hardBreak(word)
                    continue
                }
                val test = if (line.isNotEmpty()) "$line $word" else word
                if (paint.measureText(test) > currentMax) {
                    lines.add(line)
                    line = word
                    currentMax = restMax
                } else {
                    line = test
                }
            }
            if (line.isNotEmpty()) lines.add(line)
            return lines
        }

        fun buildFieldLines(
            label: String,
            value: String,
            maxWidth: Float,
            labelColor: Int
        ): List<List<TextPart>> {
            if (value.isEmpty()) return emptyList()
            val labelText = "$label : "
            val labelWidth = paint.measureText(labelText)
            val firstMax = max(fontSize * 2f, maxWidth - labelWidth)
            val valueLines = wrapVarying(value, firstMax, maxWidth)
            return valueLines.mapIndexed { idx, lineText ->
                if (idx == 0) {
                    listOf(
                        TextPart(labelText, labelColor),
                        TextPart(lineText, COLOR_VALUE)
                    )
                } else {
                    listOf(TextPart(lineText, COLOR_VALUE))
                }
            }
        }

        fun drawParts(parts: List<TextPart>, xRef: Float, y: Float) {
            var cx = xRef
            for (p in parts) {
                paint.color = p.color
                canvas.drawText(p.text, cx, y, paint)
                cx += paint.measureText(p.text)
            }
        }

        val itemLines = buildFieldLines("Item", item, maxWidthLeft, COLOR_ITEM)
        val stageLines = buildFieldLines("Stage", stage, maxWidthLeft, COLOR_STAGE)
        val progressLines = buildFieldLines("Progress", progress, maxWidthLeft, COLOR_PROGRESS)

        val teamLines = buildFieldLines("Team", team, maxWidthRight, COLOR_TEAM)
        val projectLines = buildFieldLines("Project", project, maxWidthRight, COLOR_PROJECT)
        val timeLines = buildFieldLines("Time", timeStr, maxWidthRight, COLOR_TIME)

        val leftLineCount = itemLines.size + stageLines.size + progressLines.size
        val rightLineCount = teamLines.size + projectLines.size + timeLines.size
        val maxLineCount = max(max(leftLineCount, rightLineCount), 1)

        val bottomPad = fontSize * 0.9f
        val startY = h - bottomPad - (maxLineCount - 1) * lineHeight

        fun drawColumn(x: Float, groups: List<List<List<TextPart>>>) {
            var y = startY
            for (group in groups) {
                for (lineParts in group) {
                    drawParts(lineParts, x, y)
                    y += lineHeight
                }
            }
        }

        drawColumn(leftX, listOf(itemLines, stageLines, progressLines))

        // Cột phải: căn TRÁI các dòng theo dòng dài nhất và dồn sát lề phải 96.5%
        val rightGroups = listOf(teamLines, projectLines, timeLines)
        var rightBlockWidth = 0f
        for (group in rightGroups) {
            for (parts in group) {
                var wLine = 0f
                for (p in parts) wLine += paint.measureText(p.text)
                if (wLine > rightBlockWidth) rightBlockWidth = wLine
            }
        }
        drawColumn(rightEdgeX - rightBlockWidth, rightGroups)
    }

    /**
     * Vẽ logo công ty ở góc trên-phải (chiếm 22% chiều rộng ảnh).
     */
    fun drawLogo(canvas: Canvas, w: Float, h: Float, logo: Bitmap?) {
        if (logo == null || logo.isRecycled || logo.width <= 0 || logo.height <= 0) return
        val logoW = w * 0.22f
        val logoH = logoW * (logo.height.toFloat() / logo.width.toFloat())
        val marginX = w * 0.03f
        val marginY = h * 0.025f
        val dst = RectF(w - logoW - marginX, marginY, w - marginX, marginY + logoH)
        val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(logo, null, dst, bmpPaint)
    }

    /**
     * Xử lý ảnh chụp từ CameraX: xoay đúng EXIF, cắt cover đúng tỉ lệ khung ngắm,
     * đóng dấu chữ + logo và xuất file JPEG chất lượng 95%.
     */
    suspend fun stampCapturedFile(
        rawFile: File,
        outFile: File,
        viewfinderWidth: Int,
        viewfinderHeight: Int,
        fields: OverlayFields,
        logo: Bitmap?
    ): Boolean = withContext(Dispatchers.Default) {
        try {
            val oriented = decodeOrientedBitmap(rawFile.absolutePath, MAX_OUTPUT_SIDE) ?: return@withContext false
            val cropped = try {
                if (viewfinderWidth > 0 && viewfinderHeight > 0) {
                    cropCoverAndScale(oriented, viewfinderWidth, viewfinderHeight, MAX_OUTPUT_SIDE)
                } else {
                    scaleDownIfNeeded(oriented, MAX_OUTPUT_SIDE)
                }
            } finally {
                // Nếu tạo bitmap mới thì giải phóng bitmap cũ bên dưới
            }
            if (cropped !== oriented) oriented.recycle()

            val mutable = if (cropped.isMutable && cropped.config == Bitmap.Config.ARGB_8888) {
                cropped
            } else {
                val copy = cropped.copy(Bitmap.Config.ARGB_8888, true)
                cropped.recycle()
                copy
            }

            try {
                val canvas = Canvas(mutable)
                drawOverlayText(canvas, mutable.width.toFloat(), mutable.height.toFloat(), fields)
                drawLogo(canvas, mutable.width.toFloat(), mutable.height.toFloat(), logo)
                outFile.parentFile?.mkdirs()
                FileOutputStream(outFile).use { fos ->
                    mutable.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, fos)
                }
                true
            } finally {
                mutable.recycle()
            }
        } catch (_: Exception) {
            false
        } finally {
            runCatching { rawFile.delete() }
        }
    }

    /**
     * Xử lý ảnh tải lên từ album (giữ nguyên tỉ lệ gốc, cạnh dài tối đa 2400px, JPEG 95%).
     */
    suspend fun stampUploadedUri(
        context: Context,
        uri: Uri,
        outFile: File,
        fields: OverlayFields,
        logo: Bitmap?
    ): Boolean = withContext(Dispatchers.Default) {
        try {
            val oriented = decodeOrientedUri(context, uri, MAX_OUTPUT_SIDE) ?: return@withContext false
            val scaled = scaleDownIfNeeded(oriented, MAX_OUTPUT_SIDE)
            if (scaled !== oriented) oriented.recycle()

            val mutable = if (scaled.isMutable && scaled.config == Bitmap.Config.ARGB_8888) {
                scaled
            } else {
                val copy = scaled.copy(Bitmap.Config.ARGB_8888, true)
                scaled.recycle()
                copy
            }

            try {
                val canvas = Canvas(mutable)
                drawOverlayText(canvas, mutable.width.toFloat(), mutable.height.toFloat(), fields)
                drawLogo(canvas, mutable.width.toFloat(), mutable.height.toFloat(), logo)
                outFile.parentFile?.mkdirs()
                FileOutputStream(outFile).use { fos ->
                    mutable.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, fos)
                }
                true
            } finally {
                mutable.recycle()
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun computeSampleSize(srcW: Int, srcH: Int, maxSide: Int): Int {
        var sample = 1
        var longest = max(srcW, srcH)
        while (longest / 2 >= maxSide) {
            sample *= 2
            longest /= 2
        }
        return sample
    }

    private fun decodeOrientedBitmap(path: String, maxSide: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val opts = BitmapFactory.Options().apply {
            inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, maxSide)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(path, opts) ?: return null
        val exif = runCatching { ExifInterface(path) }.getOrNull()
        return applyExifOrientation(decoded, exif)
    }

    private fun decodeOrientedUri(context: Context, uri: Uri, maxSide: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val opts = BitmapFactory.Options().apply {
            inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, maxSide)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return null

        val exif = runCatching {
            context.contentResolver.openInputStream(uri)?.use { ExifInterface(it) }
        }.getOrNull()

        return applyExifOrientation(decoded, exif)
    }

    private fun applyExifOrientation(bitmap: Bitmap, exif: ExifInterface?): Bitmap {
        val orientation = exif?.getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
        ) ?: ExifInterface.ORIENTATION_NORMAL

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }

        val transformed = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (transformed !== bitmap) bitmap.recycle()
        return transformed
    }

    private fun cropCoverAndScale(src: Bitmap, dstW: Int, dstH: Int, maxSide: Int): Bitmap {
        val srcW = src.width.toFloat()
        val srcH = src.height.toFloat()
        val srcRatio = srcW / srcH
        val dstRatio = dstW.toFloat() / dstH.toFloat()

        val cropW: Float
        val cropH: Float
        val cropX: Float
        val cropY: Float
        if (srcRatio > dstRatio) {
            cropH = srcH
            cropW = srcH * dstRatio
            cropX = (srcW - cropW) / 2f
            cropY = 0f
        } else {
            cropW = srcW
            cropH = srcW / dstRatio
            cropX = 0f
            cropY = (srcH - cropH) / 2f
        }

        val scale = min(1f, maxSide.toFloat() / max(cropW, cropH))
        val outW = max(1, (cropW * scale).roundToInt())
        val outH = max(1, (cropH * scale).roundToInt())

        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val srcRect = android.graphics.Rect(
            cropX.roundToInt().coerceIn(0, src.width - 1),
            cropY.roundToInt().coerceIn(0, src.height - 1),
            (cropX + cropW).roundToInt().coerceIn(1, src.width),
            (cropY + cropH).roundToInt().coerceIn(1, src.height)
        )
        val dstRect = RectF(0f, 0f, outW.toFloat(), outH.toFloat())
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        c.drawBitmap(src, srcRect, dstRect, paint)
        return out
    }

    private fun scaleDownIfNeeded(src: Bitmap, maxSide: Int): Bitmap {
        val longest = max(src.width, src.height)
        if (longest <= maxSide) return src
        val scale = maxSide.toFloat() / longest.toFloat()
        val outW = max(1, (src.width * scale).roundToInt())
        val outH = max(1, (src.height * scale).roundToInt())
        return Bitmap.createScaledBitmap(src, outW, outH, true)
    }
}
