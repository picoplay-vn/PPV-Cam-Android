package com.picoplay.ppvphoto.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Các biểu tượng vector tự vẽ bằng Compose Canvas (khớp 100% với Icons.tsx của bản web).
 */

@Composable
fun FlagVNIcon(width: Dp = 26.dp, height: Dp = 18.dp) {
    Canvas(
        modifier = Modifier
            .size(width = width, height = height)
            .clip(RoundedCornerShape(3.dp))
    ) {
        val w = size.width
        val h = size.height
        drawRect(color = Color(0xFFDA251D), size = size)

        val sx = w / 30f
        val sy = h / 20f
        val star = Path().apply {
            moveTo(15.00f * sx, 3.80f * sy)
            lineTo(16.62f * sx, 8.78f * sy)
            lineTo(21.85f * sx, 8.78f * sy)
            lineTo(17.62f * sx, 11.85f * sy)
            lineTo(19.23f * sx, 16.82f * sy)
            lineTo(15.00f * sx, 13.75f * sy)
            lineTo(10.77f * sx, 16.82f * sy)
            lineTo(12.38f * sx, 11.85f * sy)
            lineTo(8.15f * sx, 8.78f * sy)
            lineTo(13.38f * sx, 8.78f * sy)
            close()
        }
        drawPath(star, color = Color(0xFFFFFF00))
    }
}

@Composable
fun FlagUSIcon(width: Dp = 26.dp, height: Dp = 18.dp) {
    Canvas(
        modifier = Modifier
            .size(width = width, height = height)
            .clip(RoundedCornerShape(3.dp))
    ) {
        val w = size.width
        val h = size.height
        val sx = w / 30f
        val sy = h / 20f

        val stripeH = 2.86f * sy
        for (i in 0 until 7) {
            drawRect(
                color = if (i % 2 == 0) Color(0xFFB22234) else Color.White,
                topLeft = Offset(0f, i * 2.857f * sy),
                size = Size(w, stripeH)
            )
        }
        drawRect(
            color = Color(0xFF3C3B6E),
            topLeft = Offset.Zero,
            size = Size(13f * sx, 11f * sy)
        )
        val xs = floatArrayOf(1.6f, 3.9f, 6.2f, 8.5f, 10.8f)
        val ys = floatArrayOf(1.8f, 4.3f, 6.8f, 9.2f)
        for (cy in ys) {
            for (cx in xs) {
                drawCircle(
                    color = Color.White,
                    radius = 0.6f * sx,
                    center = Offset(cx * sx, cy * sy)
                )
            }
        }
    }
}

@Composable
fun ReloadCameraIcon(color: Color, size: Dp = 15.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val sw = this.size.width * (2.2f / 24f)
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val pad = this.size.width * (3f / 24f)
        val arcSize = Size(this.size.width - pad * 2f, this.size.height - pad * 2f)

        drawArc(
            color = color,
            startAngle = -140f,
            sweepAngle = 290f,
            useCenter = false,
            topLeft = Offset(pad, pad),
            size = arcSize,
            style = stroke
        )
        val arrow = Path().apply {
            moveTo(this@Canvas.size.width * (3f / 24f), this@Canvas.size.height * (3f / 24f))
            lineTo(this@Canvas.size.width * (3f / 24f), this@Canvas.size.height * (9f / 24f))
            lineTo(this@Canvas.size.width * (9f / 24f), this@Canvas.size.height * (9f / 24f))
        }
        drawPath(arrow, color = color, style = stroke)
    }
}

@Composable
fun UploadAlbumIcon(color: Color, size: Dp = 27.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val s = this.size.width / 24f
        val stroke = Stroke(width = 2f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)

        drawRoundRect(
            color = color,
            topLeft = Offset(3f * s, 3f * s),
            size = Size(18f * s, 18f * s),
            cornerRadius = CornerRadius(3f * s, 3f * s),
            style = stroke
        )
        drawCircle(
            color = color,
            radius = 1.6f * s,
            center = Offset(8.5f * s, 8.5f * s),
            style = stroke
        )
        val mountain = Path().apply {
            moveTo(21f * s, 15f * s)
            lineTo(16f * s, 10f * s)
            lineTo(5f * s, 21f * s)
        }
        drawPath(mountain, color = color, style = stroke)
    }
}

@Composable
fun GalleryStackIcon(color: Color, size: Dp = 26.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val s = this.size.width / 24f
        val stroke = Stroke(width = 2f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)

        drawRoundRect(
            color = color,
            topLeft = Offset(3f * s, 5f * s),
            size = Size(15f * s, 15f * s),
            cornerRadius = CornerRadius(2f * s, 2f * s),
            style = stroke
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(6f * s, 2f * s),
            size = Size(15f * s, 15f * s),
            cornerRadius = CornerRadius(2f * s, 2f * s),
            style = stroke
        )
    }
}
