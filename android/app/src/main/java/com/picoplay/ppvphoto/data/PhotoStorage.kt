package com.picoplay.ppvphoto.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.picoplay.ppvphoto.model.AppThemeMode
import com.picoplay.ppvphoto.model.GalleryItem
import com.picoplay.ppvphoto.model.Lang
import com.picoplay.ppvphoto.model.OverlayFields
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Calendar
import java.util.Locale

/**
 * Lưu cài đặt (SharedPreferences), quản lý thư viện ảnh trong ngày (tự xoá ảnh ngày hôm trước, tối đa 24 ảnh),
 * lưu vào Album máy (MediaStore Pictures/PPV Photo) và chia sẻ gốc qua FileProvider.
 */
class PhotoStorage(private val context: Context) {

    companion object {
        const val MAX_GALLERY_ITEMS = 24
        private const val PREFS_NAME = "ppv_photo_prefs_v1"
        private const val KEY_THEME = "cam_theme"
        private const val KEY_LANG = "cam_lang"
        private const val KEY_ITEM = "field_item"
        private const val KEY_PROJECT = "field_project"
        private const val KEY_TEAM = "field_team"
        private const val KEY_STAGE = "field_stage"
        private const val KEY_COUNTER_DATE = "img_counter_date"
        private const val KEY_COUNTER_NUM = "img_counter_num"
        private const val KEY_GALLERY_INDEX = "daily_gallery_index"
        private const val GALLERY_DIR_NAME = "ppv_daily_gallery"
        private const val TEMP_DIR_NAME = "ppv_temp"

        fun todayKey(ts: Long = System.currentTimeMillis()): String {
            val cal = Calendar.getInstance().apply { timeInMillis = ts }
            return String.format(
                Locale.US,
                "%04d-%02d-%02d",
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH)
            )
        }

        fun imageFileName(no: Int, ts: Long): String {
            val cal = Calendar.getInstance().apply { timeInMillis = ts }
            return String.format(
                Locale.US,
                "img_%d_%02d_%02d_%02d.jpg",
                no,
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH),
                cal.get(Calendar.YEAR) % 100
            )
        }

        fun galleryFileName(item: GalleryItem): String = imageFileName(item.no, item.ts)
    }

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val galleryDir: File
        get() = File(context.filesDir, GALLERY_DIR_NAME).apply { mkdirs() }

    val tempDir: File
        get() = File(context.cacheDir, TEMP_DIR_NAME).apply { mkdirs() }

    fun createTempFile(prefix: String): File =
        File(tempDir, "${prefix}_${System.currentTimeMillis()}_${(1000..9999).random()}.jpg")

    fun loadTheme(systemIsDark: Boolean): AppThemeMode {
        val saved = AppThemeMode.fromCode(prefs.getString(KEY_THEME, null))
        return saved ?: if (systemIsDark) AppThemeMode.DARK else AppThemeMode.LIGHT
    }

    fun saveTheme(theme: AppThemeMode) {
        prefs.edit().putString(KEY_THEME, theme.code).apply()
    }

    fun loadLang(): Lang = Lang.fromCode(prefs.getString(KEY_LANG, null))

    fun saveLang(lang: Lang) {
        prefs.edit().putString(KEY_LANG, lang.code).apply()
    }

    /**
     * Tải 4 ô văn bản đã lưu (KHÔNG lưu Progress — mỗi lần mở app bắt đầu từ 0%).
     */
    fun loadFields(): OverlayFields = OverlayFields(
        item = prefs.getString(KEY_ITEM, "") ?: "",
        project = prefs.getString(KEY_PROJECT, "") ?: "",
        team = prefs.getString(KEY_TEAM, "") ?: "",
        stage = prefs.getString(KEY_STAGE, "") ?: "",
        progress = 0
    )

    fun saveFields(fields: OverlayFields) {
        prefs.edit()
            .putString(KEY_ITEM, fields.item)
            .putString(KEY_PROJECT, fields.project)
            .putString(KEY_TEAM, fields.team)
            .putString(KEY_STAGE, fields.stage)
            .apply()
    }

    /**
     * Số thứ tự ảnh tăng dần trong ngày, sang ngày mới đếm lại từ 1.
     */
    @Synchronized
    fun nextImageNumber(): Int {
        val today = todayKey()
        val savedDate = prefs.getString(KEY_COUNTER_DATE, null)
        val current = if (savedDate == today) prefs.getInt(KEY_COUNTER_NUM, 0) else 0
        val next = current + 1
        prefs.edit()
            .putString(KEY_COUNTER_DATE, today)
            .putInt(KEY_COUNTER_NUM, next)
            .apply()
        return next
    }

    /**
     * Đọc danh sách ảnh của NGÀY HÔM NAY và tự xoá mọi file thuộc ngày cũ.
     */
    suspend fun loadTodayGallery(): List<GalleryItem> = withContext(Dispatchers.IO) {
        val today = todayKey()
        val raw = prefs.getString(KEY_GALLERY_INDEX, null)
        val valid = mutableListOf<GalleryItem>()

        if (!raw.isNullOrBlank()) {
            try {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val id = obj.optString("id")
                    val name = obj.optString("fileName")
                    val ts = obj.optLong("ts", 0L)
                    val no = obj.optInt("no", 1)
                    if (id.isBlank() || name.isBlank() || ts <= 0L) continue
                    val file = File(galleryDir, name)
                    if (todayKey(ts) == today && file.exists() && file.length() > 0L) {
                        valid.add(GalleryItem(id = id, file = file, ts = ts, no = no))
                    } else {
                        runCatching { file.delete() }
                    }
                }
            } catch (_: Exception) {
                // Dữ liệu lỗi -> bỏ qua
            }
        }

        val sorted = valid.sortedByDescending { it.ts }
        val kept = sorted.take(MAX_GALLERY_ITEMS)
        val overflow = sorted.drop(MAX_GALLERY_ITEMS)
        overflow.forEach { runCatching { it.file.delete() } }

        // Dọn dẹp file mồ côi còn sót trong thư mục
        val keptNames = kept.map { it.file.name }.toSet()
        galleryDir.listFiles()?.forEach { f ->
            if (f.name !in keptNames) runCatching { f.delete() }
        }

        persistGalleryIndex(kept)
        kept
    }

    /**
     * Thêm ảnh đã đóng dấu vào thư viện trong ngày (tối đa 24 ảnh).
     */
    suspend fun addPhotoToGallery(sourceFile: File, currentItems: List<GalleryItem>): Pair<GalleryItem, List<GalleryItem>> =
        withContext(Dispatchers.IO) {
            val today = todayKey()
            val ts = System.currentTimeMillis()
            val no = nextImageNumber()
            val id = "${ts}_${(100000..999999).random()}"
            val destFile = File(galleryDir, "$id.jpg")

            sourceFile.copyTo(destFile, overwrite = true)

            val newItem = GalleryItem(id = id, file = destFile, ts = ts, no = no)

            val todayExisting = currentItems.filter { item ->
                val ok = todayKey(item.ts) == today && item.file.exists()
                if (!ok) runCatching { item.file.delete() }
                ok
            }

            val combined = listOf(newItem) + todayExisting
            val kept = combined.take(MAX_GALLERY_ITEMS)
            combined.drop(MAX_GALLERY_ITEMS).forEach { runCatching { it.file.delete() } }

            persistGalleryIndex(kept)
            newItem to kept
        }

    suspend fun deleteGalleryItems(ids: Set<String>, currentItems: List<GalleryItem>): List<GalleryItem> =
        withContext(Dispatchers.IO) {
            val remaining = mutableListOf<GalleryItem>()
            for (item in currentItems) {
                if (item.id in ids) {
                    runCatching { item.file.delete() }
                } else {
                    remaining.add(item)
                }
            }
            persistGalleryIndex(remaining)
            remaining
        }

    private fun persistGalleryIndex(items: List<GalleryItem>) {
        val arr = JSONArray()
        for (item in items) {
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("fileName", item.file.name)
                    put("ts", item.ts)
                    put("no", item.no)
                }
            )
        }
        prefs.edit().putString(KEY_GALLERY_INDEX, arr.toString()).apply()
    }

    /**
     * Lưu ảnh vào thư viện ảnh hệ thống (Pictures/PPV Photo) để hiển thị ngay trong Bộ sưu tập / Google Photos.
     */
    suspend fun saveToDeviceGallery(file: File, displayName: String): Boolean =
        withContext(Dispatchers.IO) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                        put(
                            MediaStore.Images.Media.RELATIVE_PATH,
                            "${Environment.DIRECTORY_PICTURES}/PPV Photo"
                        )
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                    val resolver = context.contentResolver
                    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                        ?: return@withContext false
                    resolver.openOutputStream(uri)?.use { out ->
                        FileInputStream(file).use { input -> input.copyTo(out) }
                    } ?: return@withContext false
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    true
                } else {
                    @Suppress("DEPRECATION")
                    val picturesDir = File(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                        "PPV Photo"
                    ).apply { mkdirs() }
                    val target = File(picturesDir, displayName)
                    FileInputStream(file).use { input ->
                        FileOutputStream(target).use { out -> input.copyTo(out) }
                    }
                    MediaScannerConnection.scanFile(
                        context,
                        arrayOf(target.absolutePath),
                        arrayOf("image/jpeg"),
                        null
                    )
                    true
                }
            } catch (_: Exception) {
                false
            }
        }

    /**
     * Mở menu chia sẻ gốc của Android (Zalo, Messenger, Drive...) cho 1 hoặc nhiều ảnh.
     */
    fun sharePhotos(files: List<Pair<File, String>>): Boolean {
        if (files.isEmpty()) return false
        return try {
            val authority = "${context.packageName}.fileprovider"
            val uris = ArrayList<Uri>(files.size)
            for ((file, shareName) in files) {
                // Tạo bản sao có tên file chuẩn img_no_mm_dd_yy.jpg trong thư mục tạm để app nhận đúng tên file
                val namedCopy = File(tempDir, shareName)
                file.copyTo(namedCopy, overwrite = true)
                uris.add(FileProvider.getUriForFile(context, authority, namedCopy))
            }

            val intent = if (uris.size == 1) {
                Intent(Intent.ACTION_SEND).apply {
                    type = "image/jpeg"
                    putExtra(Intent.EXTRA_STREAM, uris[0])
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            } else {
                Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = "image/jpeg"
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }

            val chooser = Intent.createChooser(intent, null).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }
}
