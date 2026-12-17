package com.picoplay.ppvphoto.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Tải và lưu bộ nhớ đệm ngoại tuyến logo công ty Pico Play.
 * Thứ tự ưu tiên:
 * 1. File đã đóng gói sẵn trong APK (assets/ppv_logo.png)
 * 2. File đã tải và lưu đệm trên máy (filesDir/ppv_logo.png)
 * 3. Tải từ LOGO_URL rồi lưu đệm cho các lần dùng ngoại tuyến sau
 */
object LogoRepository {
    const val LOGO_URL = "https://i.ibb.co/SwW8gKJK/Pico-Play-We-Create-Fun-Colour-White.png"
    private const val ASSET_NAME = "ppv_logo.png"
    private const val CACHE_FILE_NAME = "ppv_logo.png"

    suspend fun loadLogo(context: Context): Bitmap? = withContext(Dispatchers.IO) {
        // 1. Thử đọc từ assets (được GitHub Actions nhúng sẵn vào APK)
        try {
            context.assets.open(ASSET_NAME).use { input ->
                val bmp = BitmapFactory.decodeStream(input)
                if (bmp != null) return@withContext bmp
            }
        } catch (_: Exception) {
            // Chưa có trong assets -> thử bộ nhớ đệm
        }

        val cacheFile = File(context.filesDir, CACHE_FILE_NAME)

        // 2. Thử đọc từ bộ nhớ đệm trên máy
        if (cacheFile.exists() && cacheFile.length() > 0) {
            BitmapFactory.decodeFile(cacheFile.absolutePath)?.let { return@withContext it }
        }

        // 3. Tải từ mạng và lưu đệm ngoại tuyến
        try {
            val conn = (URL(LOGO_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                instanceFollowRedirects = true
            }
            if (conn.responseCode in 200..299) {
                val bytes = conn.inputStream.use { it.readBytes() }
                conn.disconnect()
                if (bytes.isNotEmpty()) {
                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    if (bmp != null) {
                        runCatching { cacheFile.writeBytes(bytes) }
                        return@withContext bmp
                    }
                }
            } else {
                conn.disconnect()
            }
        } catch (_: Exception) {
            // Mất mạng -> trả về null để vẫn chụp ảnh bình thường không bị treo
        }
        null
    }
}
